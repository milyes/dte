package com.example.data.zcore

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

enum class ProofIntegrityStatus {
    SEALED,
    VERIFIED,
    TAMPERED,
    MISSING
}

data class ZCoreProofRecord(
    val id: String,
    val fileName: String,
    val filePath: String,
    val sha256: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val createdAtMs: Long,
    val formatLabel: String = "M4A / AAC-128k",
    val status: ProofIntegrityStatus = ProofIntegrityStatus.SEALED
)

data class ZCoreLogEntry(
    val id: Long,
    val text: String,
    val level: LogLevel = LogLevel.INFO
) {
    enum class LogLevel {
        INFO,
        CYAN,
        SUCCESS,
        ERROR,
        MUTED
    }
}

data class ZCoreLabUiState(
    val isRecording: Boolean = false,
    val isAuditing: Boolean = false,
    val elapsedMs: Long = 0L,
    val activeFileName: String? = null,
    val amplitudeHistory: List<Float> = List(36) { 0.08f },
    val logEntries: List<ZCoreLogEntry> = emptyList(),
    val proofs: List<ZCoreProofRecord> = emptyList(),
    val playingProofId: String? = null,
    val permissionDenied: Boolean = false,
    val vaultDirectoryPath: String = ""
)

object ZCoreCryptoUtils {
    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        FileInputStream(file).use { fis ->
            var read = fis.read(buffer)
            while (read != -1) {
                digest.update(buffer, 0, read)
                read = fis.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun formatDuration(ms: Long): String {
        val totalTenths = (ms / 100L).coerceAtLeast(0L)
        val tenths = totalTenths % 10L
        val totalSeconds = totalTenths / 10L
        val seconds = totalSeconds % 60L
        val minutes = totalSeconds / 60L
        return "%02d:%02d.%d".format(minutes, seconds, tenths)
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
            else -> "%.2f MB".format(bytes / (1024.0 * 1024.0))
        }
    }
}
