package com.example.data.ai

import com.example.data.model.AppLanguage
import com.example.data.model.AudioRecording
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

sealed interface GeminiAiUiState {
    data object Idle : GeminiAiUiState
    data object Loading : GeminiAiUiState
    data class Streaming(val text: String, val modelUsed: String) : GeminiAiUiState
    data class Success(val text: String, val modelUsed: String) : GeminiAiUiState
    data class Error(val message: String) : GeminiAiUiState
}

data class GeminiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

interface AiRepository {
    fun analyzeRecordingStream(
        recording: AudioRecording,
        customPrompt: String?,
        language: AppLanguage
    ): Flow<GeminiAiUiState>

    fun sendChatMessageStream(
        historyMessages: List<GeminiChatMessage>,
        userMessage: String,
        contextRecording: AudioRecording?
    ): Flow<GeminiAiUiState>
}

/**
 * Placeholder implementation used when Firebase setup is declined.
 * Returns clearly labeled sample responses without calling any remote AI endpoint.
 */
class GeminiAudioAiService : AiRepository {

    companion object {
        private const val PLACEHOLDER_MODEL_LABEL = "sample-offline"
    }

    override fun analyzeRecordingStream(
        recording: AudioRecording,
        customPrompt: String?,
        language: AppLanguage
    ): Flow<GeminiAiUiState> = flow {
        emit(GeminiAiUiState.Loading)
        val promptNote = customPrompt?.trim().takeIf { !it.isNullOrEmpty() }
        val response = if (language == AppLanguage.FR) {
            buildString {
                appendLine("[Réponse d'exemple — Firebase requis pour Gemini AI]")
                appendLine()
                appendLine("Enregistrement : ${recording.title} (${recording.fileName})")
                appendLine("Durée : ${recording.durationSeconds} s • Taille : ${recording.fileSizeMb} MB • Source : ${recording.sourceStream}")
                if (promptNote != null) {
                    appendLine("Instruction reçue : \"$promptNote\"")
                }
                appendLine()
                appendLine("1) Résumé (exemple) : Capture locale indexée avec succès. Activez Firebase pour obtenir une transcription et une analyse réelles via Gemini.")
                appendLine("2) Post-traitement suggéré (Termux/FFmpeg) :")
                appendLine("   ffmpeg -i \"${recording.fileName}\" -af loudnorm=I=-16:TP=-1.5:LRA=11 \"norm_${recording.fileName}\"")
            }
        } else {
            buildString {
                appendLine("[Sample response — Firebase required for Gemini AI]")
                appendLine()
                appendLine("Recording: ${recording.title} (${recording.fileName})")
                appendLine("Duration: ${recording.durationSeconds} s • Size: ${recording.fileSizeMb} MB • Source: ${recording.sourceStream}")
                if (promptNote != null) {
                    appendLine("Prompt received: \"$promptNote\"")
                }
                appendLine()
                appendLine("1) Summary (sample): Local recording indexed successfully. Enable Firebase to get real Gemini transcription and audio analysis.")
                appendLine("2) Suggested post-processing (Termux/FFmpeg):")
                appendLine("   ffmpeg -i \"${recording.fileName}\" -af loudnorm=I=-16:TP=-1.5:LRA=11 \"norm_${recording.fileName}\"")
            }
        }
        emit(GeminiAiUiState.Success(response, PLACEHOLDER_MODEL_LABEL))
    }

    override fun sendChatMessageStream(
        historyMessages: List<GeminiChatMessage>,
        userMessage: String,
        contextRecording: AudioRecording?
    ): Flow<GeminiAiUiState> = flow {
        emit(GeminiAiUiState.Loading)
        val contextLine = contextRecording?.let {
            "\nContext: ${it.title} (${it.fileName}, ${it.durationSeconds}s)"
        }.orEmpty()
        val response = "[Sample response — Firebase required for Gemini AI]$contextLine\n\n" +
            "Received message: \"${userMessage.trim()}\".\n" +
            "Live AI responses are disabled because Firebase is not configured for this app. Enable Firebase to connect to Gemini via Firebase AI Logic."
        emit(GeminiAiUiState.Success(response, PLACEHOLDER_MODEL_LABEL))
    }
}
