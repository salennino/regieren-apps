package com.example.data.model

enum class AssistantMode(val label: String, val subtitle: String) {
  CHAT("Chat", "General Assistant"),
  CODE("Code", "Regieren Code"),
  IMAGINE("Image", "Image Studio"),
}

enum class ResponseStyle(
  val label: String,
  val summary: String,
  val defaultTemperature: Float,
  val systemDirective: String,
) {
  PRECISE(
    label = "Precise",
    summary = "Concise, structured, and execution-focused.",
    defaultTemperature = 0.3f,
    systemDirective = "Keep answers crisp, rigorous, and strictly technical without filler.",
  ),
  BALANCED(
    label = "Balanced",
    summary = "Clear reasoning with practical detail.",
    defaultTemperature = 0.7f,
    systemDirective = "Provide clear, balanced explanations with structured formatting.",
  ),
  CREATIVE(
    label = "Creative",
    summary = "Exploratory ideation and expressive output.",
    defaultTemperature = 1.0f,
    systemDirective = "Explore inventive approaches and rich architectural variations.",
  ),
}

enum class AspectRatioOption(val apiValue: String, val displayLabel: String) {
  SQUARE("1:1", "1:1"),
  LANDSCAPE("16:9", "16:9"),
  PORTRAIT("9:16", "9:16"),
  CLASSIC("4:3", "4:3"),
  TALL("3:4", "3:4"),
}

data class AiModel(
  val id: String,
  val name: String,
  val provider: String,
  val providers: List<String> = emptyList(),
  val contextLength: Int? = null,
  val supportsVision: Boolean = false,
  val description: String = "",
  val isFallbackPreset: Boolean = false,
)

data class ScannedKeyStats(
  val openrouterConfigured: Int = 0,
  val openrouterSucceeded: Int = 0,
  val groqConfigured: Int = 0,
  val groqSucceeded: Int = 0,
  val pollinationsConfigured: Int = 0,
  val pollinationsImageModelsFound: Int = 0,
)

data class ModelScanResult(
  val models: List<AiModel>,
  val imageModels: List<String> = emptyList(),
  val scannedKeys: ScannedKeyStats? = null,
)

data class WorkerHealth(
  val isOnline: Boolean = false,
  val openrouterKeys: Int = 0,
  val groqKeys: Int = 0,
  val pollinationsKeys: Int = 0,
  val imageModels: List<String> = emptyList(),
  val statusText: String = "Checking...",
  val latencyMs: Long = 0L,
  val checkedAt: Long = 0L,
  val errorDetail: String? = null,
) {
  val totalKeys: Int
    get() = openrouterKeys + groqKeys + pollinationsKeys
}

data class SessionSummary(
  val id: String,
  val title: String,
  val mode: AssistantMode,
  val modelId: String,
  val createdAt: Long,
  val updatedAt: Long,
  val previewSnippet: String = "",
)

data class ChatMessageUi(
  val id: String,
  val sessionId: String,
  val role: String,
  val mode: AssistantMode,
  val content: String,
  val thinkingTrace: String = "",
  val attachmentPath: String? = null,
  val generatedImagePath: String? = null,
  val modelId: String = "",
  val timestamp: Long = System.currentTimeMillis(),
  val isStreaming: Boolean = false,
  val isError: Boolean = false,
)

data class WorkerMessagePayload(
  val role: String,
  val text: String,
  val imageDataUrl: String? = null,
)

sealed interface ChatStreamEvent {
  data class Meta(val provider: String, val model: String) : ChatStreamEvent

  data class Delta(val contentDelta: String = "", val reasoningDelta: String = "") : ChatStreamEvent

  data object Completed : ChatStreamEvent

  data class Error(val message: String) : ChatStreamEvent
}
