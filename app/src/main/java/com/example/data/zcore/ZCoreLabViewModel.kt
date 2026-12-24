package com.example.data.zcore

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class ZCoreLabViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "ZCoreLabViewModel"
        private const val VAULT_DIR_NAME = "zcore_proofs"
        private const val MANIFEST_FILE_NAME = "zcore_manifest.json"
        private const val WAVEFORM_BARS = 36
    }

    private val vaultDir: File = run {
        val base = application.getExternalFilesDir(null) ?: application.filesDir
        File(base, VAULT_DIR_NAME).apply { mkdirs() }
    }
    private val manifestFile = File(vaultDir, MANIFEST_FILE_NAME)

    private var recorder: MediaRecorder? = null
    private var activeFile: File? = null
    private var recordingStartRealtimeMs: Long = 0L
    private var meterJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var nextLogId = 1L

    private val _uiState = MutableStateFlow(
        ZCoreLabUiState(
            vaultDirectoryPath = vaultDir.absolutePath,
            logEntries = listOf(
                makeLog("> Z-CORE LABORATOIRE v1.0", ZCoreLogEntry.LogLevel.CYAN),
                makeLog("> ZERO TRUST - 100% LOCAL (PAS DE FIREBASE)", ZCoreLogEntry.LogLevel.SUCCESS),
                makeLog("> COFFRE: ${vaultDir.name}/", ZCoreLogEntry.LogLevel.MUTED),
                makeLog("> Prêt.", ZCoreLogEntry.LogLevel.INFO)
            )
        )
    )
    val uiState: StateFlow<ZCoreLabUiState> = _uiState.asStateFlow()

    init {
        loadManifest()
    }

    private fun makeLog(text: String, level: ZCoreLogEntry.LogLevel): ZCoreLogEntry {
        val id = nextLogId++
        return ZCoreLogEntry(id = id, text = text, level = level)
    }

    private fun appendLog(text: String, level: ZCoreLogEntry.LogLevel = ZCoreLogEntry.LogLevel.INFO) {
        val entry = makeLog(text, level)
        _uiState.update { state ->
            state.copy(logEntries = (state.logEntries + entry).takeLast(120))
        }
    }

    fun onPermissionDenied() {
        _uiState.update { it.copy(permissionDenied = true) }
        appendLog("> [REFUS] Permission RECORD_AUDIO refusée par l'utilisateur.", ZCoreLogEntry.LogLevel.ERROR)
    }

    fun onPermissionGranted() {
        _uiState.update { it.copy(permissionDenied = false) }
    }

    @Suppress("DEPRECATION")
    private fun createMediaRecorder(): MediaRecorder {
        val ctx = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(ctx)
        } else {
            MediaRecorder()
        }
    }

    fun startCapture() {
        if (_uiState.value.isRecording || _uiState.value.isAuditing) return
        stopPlayback()
        _uiState.update { it.copy(permissionDenied = false) }

        val timestamp = System.currentTimeMillis()
        val targetFile = File(vaultDir, "preuve_${timestamp}.m4a")

        try {
            val mediaRecorder = createMediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(targetFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            activeFile = targetFile
            recordingStartRealtimeMs = SystemClock.elapsedRealtime()

            _uiState.update {
                it.copy(
                    isRecording = true,
                    elapsedMs = 0L,
                    activeFileName = targetFile.name,
                    amplitudeHistory = List(WAVEFORM_BARS) { 0.08f }
                )
            }
            appendLog("> CAPTURE EN COURS: ${targetFile.name}", ZCoreLogEntry.LogLevel.CYAN)
            startMeterLoop()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaRecorder capture", e)
            runCatching { recorder?.release() }
            recorder = null
            activeFile = null
            runCatching { if (targetFile.exists()) targetFile.delete() }
            appendLog("> [ERREUR] Échec capture: ${e.message ?: "microphone indisponible"}", ZCoreLogEntry.LogLevel.ERROR)
        }
    }

    private fun startMeterLoop() {
        meterJob?.cancel()
        meterJob = viewModelScope.launch {
            while (isActive && _uiState.value.isRecording) {
                val elapsed = SystemClock.elapsedRealtime() - recordingStartRealtimeMs
                val rawAmp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (rawAmp / 18000f).coerceIn(0.06f, 1.0f)
                _uiState.update { state ->
                    val shifted = if (state.amplitudeHistory.size >= WAVEFORM_BARS) {
                        state.amplitudeHistory.drop(1) + normalized
                    } else {
                        state.amplitudeHistory + normalized
                    }
                    state.copy(elapsedMs = elapsed, amplitudeHistory = shifted)
                }
                delay(100L)
            }
        }
    }

    fun stopAndAudit() {
        val currentRecorder = recorder ?: return
        val targetFile = activeFile ?: return
        val durationMs = (SystemClock.elapsedRealtime() - recordingStartRealtimeMs).coerceAtLeast(0L)

        meterJob?.cancel()
        meterJob = null
        recorder = null
        activeFile = null

        _uiState.update {
            it.copy(
                isRecording = false,
                isAuditing = true,
                activeFileName = null,
                amplitudeHistory = List(WAVEFORM_BARS) { 0.08f }
            )
        }

        viewModelScope.launch {
            val stopResult = withContext(Dispatchers.IO) {
                runCatching {
                    currentRecorder.stop()
                }.also {
                    runCatching { currentRecorder.release() }
                }
            }

            if (stopResult.isFailure || !targetFile.exists() || targetFile.length() == 0L) {
                runCatching { if (targetFile.exists()) targetFile.delete() }
                _uiState.update { it.copy(isAuditing = false) }
                appendLog(
                    "> [ERREUR] Capture trop courte ou interrompue (${stopResult.exceptionOrNull()?.message ?: "0 B"}).",
                    ZCoreLogEntry.LogLevel.ERROR
                )
                return@launch
            }

            val auditResult = withContext(Dispatchers.IO) {
                runCatching {
                    val hash = ZCoreCryptoUtils.sha256Hex(targetFile)
                    ZCoreProofRecord(
                        id = UUID.randomUUID().toString(),
                        fileName = targetFile.name,
                        filePath = targetFile.absolutePath,
                        sha256 = hash,
                        sizeBytes = targetFile.length(),
                        durationMs = durationMs,
                        createdAtMs = System.currentTimeMillis(),
                        status = ProofIntegrityStatus.SEALED
                    )
                }
            }

            auditResult.onSuccess { record ->
                val updatedList = listOf(record) + _uiState.value.proofs
                persistManifest(updatedList)
                _uiState.update {
                    it.copy(
                        isAuditing = false,
                        proofs = updatedList
                    )
                }
                appendLog("> AUDIT TERMINÉ", ZCoreLogEntry.LogLevel.SUCCESS)
                appendLog("> FICHIER: ${record.fileName} (${ZCoreCryptoUtils.formatBytes(record.sizeBytes)})", ZCoreLogEntry.LogLevel.INFO)
                appendLog("> SHA-256: ${record.sha256}", ZCoreLogEntry.LogLevel.CYAN)
                appendLog("> PREUVE SCELLÉE", ZCoreLogEntry.LogLevel.SUCCESS)
            }.onFailure { err ->
                Log.e(TAG, "SHA-256 audit failed", err)
                _uiState.update { it.copy(isAuditing = false) }
                appendLog("> [ERREUR] Audit SHA-256 impossible: ${err.message}", ZCoreLogEntry.LogLevel.ERROR)
            }
        }
    }

    fun verifyProofIntegrity(proof: ZCoreProofRecord) {
        viewModelScope.launch {
            val file = File(proof.filePath)
            val newStatus = withContext(Dispatchers.IO) {
                if (!file.exists()) {
                    ProofIntegrityStatus.MISSING
                } else {
                    val currentHash = ZCoreCryptoUtils.sha256Hex(file)
                    if (currentHash.equals(proof.sha256, ignoreCase = true)) {
                        ProofIntegrityStatus.VERIFIED
                    } else {
                        ProofIntegrityStatus.TAMPERED
                    }
                }
            }
            val updated = _uiState.value.proofs.map { item ->
                if (item.id == proof.id) item.copy(status = newStatus) else item
            }
            persistManifest(updated)
            _uiState.update { it.copy(proofs = updated) }
            when (newStatus) {
                ProofIntegrityStatus.VERIFIED -> appendLog(
                    "> [OK] Intégrité confirmée pour ${proof.fileName} (${proof.sha256.take(12)}…).",
                    ZCoreLogEntry.LogLevel.SUCCESS
                )
                ProofIntegrityStatus.TAMPERED -> appendLog(
                    "> [ALERTE] Altération détectée sur ${proof.fileName} !",
                    ZCoreLogEntry.LogLevel.ERROR
                )
                ProofIntegrityStatus.MISSING -> appendLog(
                    "> [MANQUANT] Fichier introuvable: ${proof.fileName}",
                    ZCoreLogEntry.LogLevel.ERROR
                )
                ProofIntegrityStatus.SEALED -> Unit
            }
        }
    }

    fun togglePlayProof(proof: ZCoreProofRecord) {
        val currentPlayingId = _uiState.value.playingProofId
        if (currentPlayingId == proof.id) {
            stopPlayback()
            return
        }
        stopPlayback()
        val file = File(proof.filePath)
        if (!file.exists()) {
            appendLog("> [ERREUR] Fichier introuvable pour lecture: ${proof.fileName}", ZCoreLogEntry.LogLevel.ERROR)
            return
        }
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    true
                }
                prepare()
                start()
            }
            _uiState.update { it.copy(playingProofId = proof.id) }
            appendLog("> LECTURE LOCALE: ${proof.fileName}", ZCoreLogEntry.LogLevel.CYAN)
        } catch (e: Exception) {
            Log.e(TAG, "Playback error", e)
            stopPlayback()
            appendLog("> [ERREUR] Lecture impossible: ${e.message}", ZCoreLogEntry.LogLevel.ERROR)
        }
    }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
        _uiState.update { it.copy(playingProofId = null) }
    }

    fun deleteProof(proof: ZCoreProofRecord) {
        if (_uiState.value.playingProofId == proof.id) {
            stopPlayback()
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(proof.filePath)
                    if (file.exists()) file.delete()
                }
            }
            val updated = _uiState.value.proofs.filterNot { it.id == proof.id }
            persistManifest(updated)
            _uiState.update { it.copy(proofs = updated) }
            appendLog("> SUPPRIMÉ: ${proof.fileName}", ZCoreLogEntry.LogLevel.MUTED)
        }
    }

    fun copyToClipboard(label: String, text: String, logMessage: String) {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        appendLog(logMessage, ZCoreLogEntry.LogLevel.CYAN)
    }

    fun exportAuditReport() {
        val state = _uiState.value
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val reportFile = File(vaultDir, "zcore_audit_$ts.txt")
                val body = buildString {
                    appendLine("========================================")
                    appendLine("Z-CORE LABORATOIRE v1.0 — RAPPORT LOCAL")
                    appendLine("MODE: ZERO TRUST - 100% LOCAL (NO FIREBASE)")
                    appendLine("========================================")
                    appendLine("Preuves scellées: ${state.proofs.size}")
                    appendLine()
                    state.proofs.forEachIndexed { idx, p ->
                        appendLine("${idx + 1}. ${p.fileName} [${p.status.name}]")
                        appendLine("   Taille: ${p.sizeBytes} bytes | Durée: ${ZCoreCryptoUtils.formatDuration(p.durationMs)}")
                        appendLine("   SHA-256: ${p.sha256}")
                    }
                    appendLine()
                    appendLine("--- JOURNAL D'AUDIT ---")
                    state.logEntries.forEach { appendLine(it.text) }
                }
                reportFile.writeText(body)
                reportFile
            }
            appendLog("> RAPPORT EXPORTÉ: ${file.name}", ZCoreLogEntry.LogLevel.SUCCESS)
        }
    }

    fun clearLogs() {
        _uiState.update {
            it.copy(
                logEntries = listOf(
                    makeLog("> Z-CORE LABORATOIRE v1.0", ZCoreLogEntry.LogLevel.CYAN),
                    makeLog("> ZERO TRUST - 100% LOCAL", ZCoreLogEntry.LogLevel.SUCCESS),
                    makeLog("> Journal réinitialisé. Prêt.", ZCoreLogEntry.LogLevel.INFO)
                )
            )
        }
    }

    private fun loadManifest() {
        viewModelScope.launch {
            val records = withContext(Dispatchers.IO) {
                if (!manifestFile.exists()) return@withContext emptyList()
                runCatching {
                    val arr = JSONArray(manifestFile.readText())
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val path = obj.getString("filePath")
                            val exists = File(path).exists()
                            val savedStatus = runCatching {
                                ProofIntegrityStatus.valueOf(obj.optString("status", "SEALED"))
                            }.getOrDefault(ProofIntegrityStatus.SEALED)
                            add(
                                ZCoreProofRecord(
                                    id = obj.getString("id"),
                                    fileName = obj.getString("fileName"),
                                    filePath = path,
                                    sha256 = obj.getString("sha256"),
                                    sizeBytes = obj.getLong("sizeBytes"),
                                    durationMs = obj.optLong("durationMs", 0L),
                                    createdAtMs = obj.optLong("createdAtMs", 0L),
                                    formatLabel = obj.optString("formatLabel", "M4A / AAC-128k"),
                                    status = if (exists) savedStatus else ProofIntegrityStatus.MISSING
                                )
                            )
                        }
                    }
                }.getOrDefault(emptyList())
            }
            if (records.isNotEmpty()) {
                _uiState.update { it.copy(proofs = records) }
                appendLog("> ${records.size} preuve(s) locale(s) chargée(s).", ZCoreLogEntry.LogLevel.MUTED)
            }
        }
    }

    private fun persistManifest(records: List<ZCoreProofRecord>) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray()
                records.forEach { rec ->
                    arr.put(
                        JSONObject().apply {
                            put("id", rec.id)
                            put("fileName", rec.fileName)
                            put("filePath", rec.filePath)
                            put("sha256", rec.sha256)
                            put("sizeBytes", rec.sizeBytes)
                            put("durationMs", rec.durationMs)
                            put("createdAtMs", rec.createdAtMs)
                            put("formatLabel", rec.formatLabel)
                            put("status", rec.status.name)
                        }
                    )
                }
                manifestFile.writeText(arr.toString(2))
            }
        }
    }

    override fun onCleared() {
        meterJob?.cancel()
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        stopPlayback()
        super.onCleared()
    }
}
