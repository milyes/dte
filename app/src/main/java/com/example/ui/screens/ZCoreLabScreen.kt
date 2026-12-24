package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.zcore.ProofIntegrityStatus
import com.example.data.zcore.ZCoreCryptoUtils
import com.example.data.zcore.ZCoreLabUiState
import com.example.data.zcore.ZCoreLabViewModel
import com.example.data.zcore.ZCoreLogEntry
import com.example.data.zcore.ZCoreProofRecord
import com.example.ui.theme.AmberPending
import com.example.ui.theme.BorderCyanSubtle
import com.example.ui.theme.BorderNeutral
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldSynced
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.TerminalSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ZCoreLabScreen(
    modifier: Modifier = Modifier,
    viewModel: ZCoreLabViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onPermissionGranted()
            viewModel.startCapture()
        } else {
            viewModel.onPermissionDenied()
        }
    }

    val onStartClicked = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            viewModel.startCapture()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(SlateBackground),
        containerColor = SlateBackground,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyanPrimary.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = size.width * 0.9f
                        )
                    )
                }
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
                    .testTag("zcore_lab_root"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "header") {
                    ZCoreHeader(state = state)
                }

                if (state.permissionDenied) {
                    item(key = "permission_banner") {
                        PermissionWarningBanner(onGrantClick = onStartClicked)
                    }
                }

                item(key = "capture_console") {
                    CaptureControlCard(
                        state = state,
                        onStartCapture = onStartClicked,
                        onStopAndAudit = viewModel::stopAndAudit
                    )
                }

                item(key = "audit_log") {
                    AuditConsoleCard(
                        entries = state.logEntries,
                        onCopyAll = {
                            val text = state.logEntries.joinToString("\n") { it.text }
                            viewModel.copyToClipboard(
                                label = "Z-CORE Audit Log",
                                text = text,
                                logMessage = "> Journal copié dans le presse-papiers."
                            )
                        },
                        onExportReport = viewModel::exportAuditReport,
                        onClear = viewModel::clearLogs
                    )
                }

                item(key = "vault_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = CyanPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.zcore_vault_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = CyanPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SlateSurfaceVariant,
                            border = BorderStroke(1.dp, BorderNeutral)
                        ) {
                            Text(
                                text = "${state.proofs.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (state.proofs.isEmpty()) {
                    item(key = "vault_empty") {
                        EmptyVaultCard()
                    }
                } else {
                    items(items = state.proofs, key = { it.id }) { proof ->
                        ProofRecordCard(
                            proof = proof,
                            isPlaying = state.playingProofId == proof.id,
                            onTogglePlay = { viewModel.togglePlayProof(proof) },
                            onVerify = { viewModel.verifyProofIntegrity(proof) },
                            onCopyHash = {
                                viewModel.copyToClipboard(
                                    label = "SHA-256 ${proof.fileName}",
                                    text = proof.sha256,
                                    logMessage = "> SHA-256 copié: ${proof.sha256.take(16)}…"
                                )
                            },
                            onDelete = { viewModel.deleteProof(proof) }
                        )
                    }
                }

                item(key = "zero_trust_footer") {
                    ZeroTrustFooterStrip()
                }
            }
        }
    }
}

@Composable
private fun ZCoreHeader(state: ZCoreLabUiState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.zcore_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = CyanPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.zcore_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (state.isRecording) CrimsonError.copy(alpha = 0.14f) else EmeraldSynced.copy(alpha = 0.12f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (state.isRecording) CrimsonError.copy(alpha = 0.5f) else EmeraldSynced.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val pulse = if (state.isRecording) {
                        val transition = rememberInfiniteTransition(label = "rec_pulse")
                        val alpha by transition.animateFloat(
                            initialValue = 1f,
                            targetValue = 0.25f,
                            animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
                            label = "rec_alpha"
                        )
                        alpha
                    } else {
                        1f
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(pulse)
                            .clip(CircleShape)
                            .background(if (state.isRecording) CrimsonError else EmeraldSynced)
                    )
                    Text(
                        text = if (state.isRecording) "REC" else "LOCAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isRecording) CrimsonError else EmeraldSynced,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusChip(label = "PKG: ca.netsecurepro.zcore", accent = CyanPrimary, modifier = Modifier.weight(1f))
            StatusChip(label = stringResource(R.string.zcore_no_firebase), accent = EmeraldSynced)
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun PermissionWarningBanner(onGrantClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AmberPending.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, AmberPending.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = AmberPending
            )
            Text(
                text = stringResource(R.string.zcore_permission_needed),
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onGrantClick,
                border = BorderStroke(1.dp, AmberPending),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("AUTORISER", color = AmberPending, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun CaptureControlCard(
    state: ZCoreLabUiState,
    onStartCapture: () -> Unit,
    onStopAndAudit: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (state.isRecording) CrimsonError.copy(alpha = 0.65f) else BorderCyanSubtle,
        label = "capture_border"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = when {
                            state.isRecording -> "CAPTURE AUDIO ACTIVE"
                            state.isAuditing -> "CALCUL SHA-256 EN COURS"
                            else -> "CAPTEUR MICROPHONE PRÊT"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.isRecording) CrimsonError else TextSecondary
                    )
                    Text(
                        text = ZCoreCryptoUtils.formatDuration(state.elapsedMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isRecording) CrimsonError else CyanPrimary
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "AAC 128 kbps",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "44.1 kHz • M4A",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            LiveWaveformBar(
                amplitudes = state.amplitudeHistory,
                isActive = state.isRecording,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TerminalSurface)
                    .border(1.dp, BorderNeutral, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )

            Button(
                onClick = onStartCapture,
                enabled = !state.isRecording && !state.isAuditing,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanPrimary,
                    contentColor = Color.Black,
                    disabledContainerColor = SlateSurfaceVariant,
                    disabledContentColor = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("zcore_btn_start")
            ) {
                Icon(
                    imageVector = if (state.isRecording) Icons.Filled.FiberManualRecord else Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.zcore_btn_start),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Button(
                onClick = onStopAndAudit,
                enabled = state.isRecording && !state.isAuditing,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isRecording) CyanPrimary else SlateSurfaceVariant,
                    contentColor = if (state.isRecording) Color.Black else TextSecondary,
                    disabledContainerColor = SlateSurfaceVariant.copy(alpha = 0.65f),
                    disabledContentColor = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("zcore_btn_stop")
            ) {
                if (state.isAuditing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = CyanPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.zcore_btn_stop),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun LiveWaveformBar(
    amplitudes: List<Float>,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = amplitudes.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        val centerY = size.height / 2f

        amplitudes.forEachIndexed { idx, value ->
            val clamped = value.coerceIn(0.06f, 1f)
            val barHeight = (clamped * size.height).coerceAtLeast(4f)
            val left = idx * (barWidth + gap)
            val color = when {
                isActive && clamped > 0.72f -> CrimsonError
                isActive -> CyanPrimary
                else -> CyanPrimary.copy(alpha = 0.25f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(left, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun AuditConsoleCard(
    entries: List<ZCoreLogEntry>,
    onCopyAll: () -> Unit,
    onExportReport: () -> Unit,
    onClear: () -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) {
            listState.animateScrollToItem(entries.lastIndex)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("zcore_audit_console"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = TerminalSurface),
        border = BorderStroke(1.dp, BorderCyanSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateSurface)
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.zcore_console_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCopyAll,
                        modifier = Modifier.testTag("zcore_copy_log_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copier le journal",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onExportReport,
                        modifier = Modifier.testTag("zcore_export_report_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = "Exporter le rapport local",
                            tint = CyanPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("zcore_clear_log_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Effacer le journal",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderNeutral)

            SelectionContainer {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(items = entries, key = { it.id }) { entry ->
                        val color = when (entry.level) {
                            ZCoreLogEntry.LogLevel.CYAN -> CyanPrimary
                            ZCoreLogEntry.LogLevel.SUCCESS -> EmeraldSynced
                            ZCoreLogEntry.LogLevel.ERROR -> CrimsonError
                            ZCoreLogEntry.LogLevel.MUTED -> TextSecondary
                            ZCoreLogEntry.LogLevel.INFO -> TextPrimary
                        }
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = color
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, BorderNeutral)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 26.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = "Aucune preuve scellée en local.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            Text(
                text = "Appuyez sur « 1. DÉMARRER CAPTURE » puis arrêtez pour générer un hash SHA-256.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun ProofRecordCard(
    proof: ZCoreProofRecord,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onVerify: () -> Unit,
    onCopyHash: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (proof.status) {
        ProofIntegrityStatus.VERIFIED -> EmeraldSynced
        ProofIntegrityStatus.SEALED -> CyanPrimary
        ProofIntegrityStatus.TAMPERED,
        ProofIntegrityStatus.MISSING -> CrimsonError
    }
    val badgeLabel = when (proof.status) {
        ProofIntegrityStatus.VERIFIED -> "INTACT"
        ProofIntegrityStatus.SEALED -> "SCELLÉ"
        ProofIntegrityStatus.TAMPERED -> "ALTÉRÉ"
        ProofIntegrityStatus.MISSING -> "MANQUANT"
    }
    val formattedDate = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
        .format(Date(proof.createdAtMs))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("zcore_proof_card_${proof.fileName}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = proof.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$formattedDate • ${ZCoreCryptoUtils.formatDuration(proof.durationMs)} • ${ZCoreCryptoUtils.formatBytes(proof.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            SelectionContainer {
                Text(
                    text = "SHA-256: ${proof.sha256}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanPrimary.copy(alpha = 0.9f),
                    lineHeight = 15.sp
                )
            }

            HorizontalDivider(color = BorderNeutral)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onTogglePlay) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Arrêter la lecture" else "Écouter la preuve",
                            tint = if (isPlaying) CrimsonError else CyanPrimary
                        )
                    }
                    IconButton(onClick = onVerify) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "Vérifier l'intégrité SHA-256",
                            tint = EmeraldSynced
                        )
                    }
                    IconButton(onClick = onCopyHash) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copier l'empreinte SHA-256",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Supprimer la preuve",
                        tint = CrimsonError.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ZeroTrustFooterStrip() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 10.dp),
        shape = RoundedCornerShape(10.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, BorderNeutral)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = EmeraldSynced,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Firebase: DÉSACTIVÉ • Stockage: LOCAL PRIVÉ • Intégrité: SHA-256",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
