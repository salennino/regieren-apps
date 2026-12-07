package com.example.ui

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.RegierenApp
import com.example.data.model.AiModel
import com.example.data.model.AspectRatioOption
import com.example.data.model.AssistantMode
import com.example.data.model.ChatMessageUi
import com.example.data.model.ChatStreamEvent
import com.example.data.model.ResponseStyle
import com.example.data.model.ScannedKeyStats
import com.example.data.model.SessionSummary
import com.example.data.model.WorkerHealth
import com.example.data.remote.CloudflareWorkerClient
import com.example.util.ImageEncodingUtil
import com.example.util.ResponseParser
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ActiveToolSheet {
  NONE,
  TOOLS_MENU,
  PARAMETERS,
  WORKER_STATUS,
  TERX_ABOUT,
}

data class HtmlPreviewPayload(
  val language: String,
  val code: String,
)

data class RegierenUiState(
  val hasCompletedSetup: Boolean = false,
  val userName: String = "",
  val responseStyle: ResponseStyle = ResponseStyle.BALANCED,
  val activeSessionId: String = "",
  val activeMode: AssistantMode = AssistantMode.CHAT,
  val selectedModelId: String = "",
  val models: List<AiModel> = emptyList(),
  val scannedImageModels: List<String> = emptyList(),
  val scannedKeysStats: ScannedKeyStats? = null,
  val isLiveCatalogLoaded: Boolean = false,
  val isModelsLoading: Boolean = true,
  val modelsError: String? = null,
  val workerHealth: WorkerHealth = WorkerHealth(),
  val isHealthRefreshing: Boolean = true,
  val messages: List<ChatMessageUi> = emptyList(),
  val sessions: List<SessionSummary> = emptyList(),
  val composerText: String = "",
  val pendingAttachmentPath: String? = null,
  val isStreaming: Boolean = false,
  val isGeneratingImage: Boolean = false,
  val selectedAspectRatio: AspectRatioOption = AspectRatioOption.SQUARE,
  val refineImagePrompt: Boolean = true,
  val temperature: Float = 0.7f,
  val maxTokens: Int = 2048,
  val errorBanner: String? = null,
  val statusToast: String? = null,
  val htmlPreview: HtmlPreviewPayload? = null,
  val isModelSheetOpen: Boolean = false,
  val activeToolSheet: ActiveToolSheet = ActiveToolSheet.NONE,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RegierenViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as RegierenApp
  private val repository = app.repository
  private val prefs = app.getSharedPreferences("regieren_settings", Context.MODE_PRIVATE)

  private val activeSessionIdFlow = MutableStateFlow(UUID.randomUUID().toString())
  private val streamingMessageFlow = MutableStateFlow<ChatMessageUi?>(null)
  private val internalState =
    MutableStateFlow(
      RegierenUiState(
        hasCompletedSetup = prefs.getBoolean("has_completed_setup", false),
        userName = prefs.getString("user_name", "").orEmpty(),
        responseStyle =
          runCatching {
            ResponseStyle.valueOf(
              prefs.getString("response_style", ResponseStyle.BALANCED.name)
                ?: ResponseStyle.BALANCED.name
            )
          }.getOrDefault(ResponseStyle.BALANCED),
        activeMode =
          runCatching {
            AssistantMode.valueOf(
              prefs.getString("default_mode", AssistantMode.CHAT.name) ?: AssistantMode.CHAT.name
            )
          }.getOrDefault(AssistantMode.CHAT),
        selectedModelId = prefs.getString("selected_model_id", "").orEmpty(),
        temperature = prefs.getFloat("temperature", 0.7f),
        maxTokens = prefs.getInt("max_tokens", 2048),
      )
    )

  private var activeStreamJob: Job? = null
  private var diagnosticsJob: Job? = null

  private val persistedMessagesFlow =
    activeSessionIdFlow.flatMapLatest { sessionId -> repository.observeMessages(sessionId) }

  private val sessionsFlow = repository.observeSessions()

  val uiState: StateFlow<RegierenUiState> =
    combine(
        internalState,
        activeSessionIdFlow,
        persistedMessagesFlow,
        streamingMessageFlow,
        sessionsFlow,
      ) { base, sessionId, persisted, streaming, sessions ->
        val mergedMessages =
          (if (streaming != null &&
              streaming.sessionId == sessionId &&
              persisted.none { it.id == streaming.id }
            ) {
              persisted + streaming
            } else {
              persisted
            })
            .distinctBy { it.id }
        base.copy(
          activeSessionId = sessionId,
          messages = mergedMessages,
          sessions = sessions.distinctBy { it.id },
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = internalState.value.copy(activeSessionId = activeSessionIdFlow.value),
      )

  init {
    refreshDiagnostics()
  }

  fun refreshDiagnostics(forceRefresh: Boolean = false) {
    if (!forceRefresh && diagnosticsJob?.isActive == true) return
    diagnosticsJob?.cancel()
    diagnosticsJob =
      viewModelScope.launch {
        internalState.update {
          it.copy(isHealthRefreshing = true, isModelsLoading = true, modelsError = null)
        }
        val healthDeferred = async { repository.fetchHealth() }
        val modelsDeferred = async { repository.fetchModels(forceRefresh) }

        val health = healthDeferred.await()
        val modelsResult = modelsDeferred.await()

      internalState.update { state ->
        val scanResult = modelsResult.getOrNull()
        val liveModels = scanResult?.models
        val combinedModels =
          if (liveModels != null && liveModels.isNotEmpty()) {
            liveModels
          } else {
            state.models
          }
        val mergedImageModels =
          (scanResult?.imageModels.orEmpty() + health.imageModels).distinct()

        val currentExists =
          state.selectedModelId.isNotBlank() &&
            combinedModels.any { it.id == state.selectedModelId }

        val resolvedModel =
          when {
            currentExists -> state.selectedModelId
            combinedModels.isNotEmpty() -> {
              val picked = CloudflareWorkerClient.pickDefaultLiveModel(combinedModels)
              prefs.edit().putString("selected_model_id", picked).apply()
              picked
            }
            else -> ""
          }

        state.copy(
          workerHealth =
            if (mergedImageModels.isNotEmpty()) health.copy(imageModels = mergedImageModels)
            else health,
          isHealthRefreshing = false,
          models = combinedModels,
          scannedImageModels =
            if (mergedImageModels.isNotEmpty()) mergedImageModels else state.scannedImageModels,
          scannedKeysStats = scanResult?.scannedKeys ?: state.scannedKeysStats,
          isLiveCatalogLoaded = liveModels != null && liveModels.isNotEmpty(),
          selectedModelId = resolvedModel,
          isModelsLoading = false,
          modelsError = modelsResult.exceptionOrNull()?.message,
        )
      }
    }
  }

  fun selectMode(mode: AssistantMode) {
    internalState.update { it.copy(activeMode = mode, errorBanner = null) }
  }

  fun updateComposerText(text: String) {
    internalState.update { it.copy(composerText = text) }
  }

  fun openModelSheet() {
    internalState.update { it.copy(isModelSheetOpen = true, activeToolSheet = ActiveToolSheet.NONE) }
    if (!internalState.value.isLiveCatalogLoaded && !internalState.value.isModelsLoading) {
      refreshDiagnostics(forceRefresh = true)
    }
  }

  fun dismissModelSheet() {
    internalState.update { it.copy(isModelSheetOpen = false) }
  }

  fun selectModel(modelId: String) {
    val clean = modelId.trim()
    if (clean.isEmpty()) return
    prefs.edit().putString("selected_model_id", clean).apply()
    internalState.update { it.copy(selectedModelId = clean, isModelSheetOpen = false) }
  }

  fun openToolSheet(sheet: ActiveToolSheet) {
    internalState.update { it.copy(activeToolSheet = sheet, isModelSheetOpen = false) }
    if (sheet == ActiveToolSheet.WORKER_STATUS && !internalState.value.isHealthRefreshing) {
      refreshDiagnostics(forceRefresh = true)
    }
  }

  fun dismissToolSheet() {
    internalState.update { it.copy(activeToolSheet = ActiveToolSheet.NONE) }
  }

  fun updateTemperature(value: Float) {
    val clamped = value.coerceIn(0f, 1.5f)
    prefs.edit().putFloat("temperature", clamped).apply()
    internalState.update { it.copy(temperature = clamped) }
  }

  fun updateMaxTokens(tokens: Int) {
    val clamped = tokens.coerceIn(256, 8192)
    prefs.edit().putInt("max_tokens", clamped).apply()
    internalState.update { it.copy(maxTokens = clamped) }
  }

  fun completeSetup(
    userName: String,
    defaultMode: AssistantMode,
    responseStyle: ResponseStyle,
    modelId: String,
  ) {
    val cleanName = userName.trim()
    val validModel =
      modelId.trim().takeIf { id ->
        id.isNotBlank() && internalState.value.models.any { it.id == id }
      } ?: CloudflareWorkerClient.pickDefaultLiveModel(internalState.value.models)
    val targetTemp = responseStyle.defaultTemperature
    prefs.edit()
      .putBoolean("has_completed_setup", true)
      .putString("user_name", cleanName)
      .putString("default_mode", defaultMode.name)
      .putString("response_style", responseStyle.name)
      .apply {
        if (validModel.isNotBlank()) putString("selected_model_id", validModel)
      }
      .putFloat("temperature", targetTemp)
      .apply()
    internalState.update {
      it.copy(
        hasCompletedSetup = true,
        userName = cleanName,
        activeMode = defaultMode,
        responseStyle = responseStyle,
        selectedModelId = validModel,
        temperature = targetTemp,
        errorBanner = null,
      )
    }
  }

  fun reopenSetup() {
    internalState.update { it.copy(hasCompletedSetup = false) }
  }

  fun selectAspectRatio(ratio: AspectRatioOption) {
    internalState.update { it.copy(selectedAspectRatio = ratio) }
  }

  fun toggleRefineImagePrompt() {
    internalState.update { it.copy(refineImagePrompt = !it.refineImagePrompt) }
  }

  fun attachImageUri(uri: Uri) {
    viewModelScope.launch {
      val localPath = ImageEncodingUtil.copyPickerImageToLocalFile(app, uri)
      if (localPath != null) {
        internalState.update { state ->
          val nextMode =
            if (state.activeMode == AssistantMode.IMAGINE) AssistantMode.CHAT else state.activeMode
          state.copy(
            activeMode = nextMode,
            pendingAttachmentPath = localPath,
            errorBanner = null,
          )
        }
      } else {
        internalState.update { it.copy(errorBanner = "Unable to read the selected image.") }
      }
    }
  }

  fun clearPendingAttachment() {
    internalState.update { it.copy(pendingAttachmentPath = null) }
  }

  fun openHtmlPreview(language: String, code: String) {
    internalState.update { it.copy(htmlPreview = HtmlPreviewPayload(language, code)) }
  }

  fun dismissHtmlPreview() {
    internalState.update { it.copy(htmlPreview = null) }
  }

  fun dismissError() {
    internalState.update { it.copy(errorBanner = null) }
  }

  fun clearStatusToast() {
    internalState.update { it.copy(statusToast = null) }
  }

  fun startNewSession(mode: AssistantMode = internalState.value.activeMode) {
    stopStreaming()
    activeSessionIdFlow.value = UUID.randomUUID().toString()
    internalState.update {
      it.copy(
        activeMode = mode,
        composerText = "",
        pendingAttachmentPath = null,
        errorBanner = null,
      )
    }
  }

  fun openSession(sessionId: String) {
    stopStreaming()
    viewModelScope.launch {
      val session = repository.getSession(sessionId)
      activeSessionIdFlow.value = sessionId
      if (session != null) {
        internalState.update { state ->
          state.copy(
            activeMode = session.mode,
            selectedModelId =
              session.modelId.takeIf { it.isNotBlank() && !it.startsWith("image-studio") }
                ?: state.selectedModelId,
            errorBanner = null,
          )
        }
      }
    }
  }

  fun deleteSession(sessionId: String) {
    viewModelScope.launch {
      repository.deleteSession(sessionId)
      if (activeSessionIdFlow.value == sessionId) {
        startNewSession()
      }
    }
  }

  fun clearAllHistory() {
    viewModelScope.launch {
      repository.clearAllSessions()
      startNewSession()
      internalState.update { it.copy(statusToast = "All local sessions cleared") }
    }
  }

  fun applyStarterPrompt(prompt: String) {
    internalState.update { it.copy(composerText = prompt) }
  }

  fun stopStreaming() {
    activeStreamJob?.cancel()
    activeStreamJob = null
    val currentStream = streamingMessageFlow.value
    if (currentStream != null &&
      (currentStream.content.isNotBlank() || currentStream.thinkingTrace.isNotBlank())
    ) {
      viewModelScope.launch { repository.saveMessage(currentStream.copy(isStreaming = false)) }
    }
    streamingMessageFlow.value = null
    internalState.update { it.copy(isStreaming = false, isGeneratingImage = false) }
  }

  fun sendPrompt() {
    val state = uiState.value
    val trimmedPrompt = state.composerText.trim()
    val attachmentPath = state.pendingAttachmentPath
    if (trimmedPrompt.isEmpty() && attachmentPath == null) return
    if (state.isStreaming || state.isGeneratingImage) return

    if (state.activeMode == AssistantMode.IMAGINE) {
      if (trimmedPrompt.isEmpty()) {
        internalState.update { it.copy(errorBanner = "Enter a prompt to generate an image.") }
        return
      }
      launchImageGeneration(trimmedPrompt)
      return
    }

    val modelId =
      state.selectedModelId.takeIf { id ->
        id.isNotBlank() && state.models.any { it.id == id }
      } ?: CloudflareWorkerClient.pickDefaultLiveModel(state.models)

    if (modelId.isBlank()) {
      if (!state.isModelsLoading) refreshDiagnostics()
      internalState.update {
        it.copy(
          errorBanner =
            "Waiting for live model scan from worker. Please retry in a moment."
        )
      }
      return
    }
    val sessionId = state.activeSessionId
    val mode = state.activeMode
    val userText = trimmedPrompt.ifBlank { "Analyze this attached image." }
    val sessionTitle = userText.take(46)
    val temperature = state.temperature
    val maxTokens = state.maxTokens

    internalState.update {
      it.copy(
        composerText = "",
        pendingAttachmentPath = null,
        isStreaming = true,
        errorBanner = null,
      )
    }

    activeStreamJob =
      viewModelScope.launch {
        val now = System.currentTimeMillis()
        val userMsg =
          ChatMessageUi(
            id = UUID.randomUUID().toString(),
            sessionId = sessionId,
            role = "user",
            mode = mode,
            content = userText,
            attachmentPath = attachmentPath,
            modelId = modelId,
            timestamp = now,
          )

        val assistantId = UUID.randomUUID().toString()
        val assistantTimestamp = now + 1L
        val rawContentBuilder = StringBuilder()
        val explicitReasoningBuilder = StringBuilder()
        var resolvedModelLabel = modelId

        try {
          repository.upsertSession(
            sessionId = sessionId,
            title = sessionTitle,
            mode = mode,
            modelId = modelId,
            previewSnippet = userText,
          )
          repository.saveMessage(userMsg)

          streamingMessageFlow.value =
            ChatMessageUi(
              id = assistantId,
              sessionId = sessionId,
              role = "assistant",
              mode = mode,
              content = "",
              thinkingTrace = "",
              modelId = resolvedModelLabel,
              timestamp = assistantTimestamp,
              isStreaming = true,
            )

          val (payloadMessages, hasImage) =
            repository.buildConversationPayload(
              sessionId = sessionId,
              mode = mode,
              userName = state.userName,
              responseStyle = state.responseStyle,
            )

          repository
            .streamChat(
              model = modelId,
              messages = payloadMessages,
              hasImage = hasImage,
              temperature = temperature,
              maxTokens = maxTokens,
            )
            .collect { event ->
              when (event) {
                is ChatStreamEvent.Meta -> {
                  if (event.model.isNotBlank()) {
                    resolvedModelLabel =
                      if (event.provider.isNotBlank()) "${event.provider} • ${event.model}"
                      else event.model
                    streamingMessageFlow.value =
                      streamingMessageFlow.value?.copy(modelId = resolvedModelLabel)
                  }
                }

                is ChatStreamEvent.Delta -> {
                  if (event.contentDelta.isNotEmpty()) rawContentBuilder.append(event.contentDelta)
                  if (event.reasoningDelta.isNotEmpty()) {
                    explicitReasoningBuilder.append(event.reasoningDelta)
                  }

                  val parsed =
                    ResponseParser.parse(
                      rawContent = rawContentBuilder.toString(),
                      explicitReasoning = explicitReasoningBuilder.toString(),
                    )
                  streamingMessageFlow.value =
                    streamingMessageFlow.value?.copy(
                      content = rawContentBuilder.toString(),
                      thinkingTrace = parsed.thinkingTrace,
                    )
                }

                is ChatStreamEvent.Completed -> {
                  val rawFinal = rawContentBuilder.toString()
                  val parsed =
                    ResponseParser.parse(
                      rawContent = rawFinal,
                      explicitReasoning = explicitReasoningBuilder.toString(),
                    )
                  if (rawFinal.isNotBlank() || parsed.thinkingTrace.isNotBlank()) {
                    val finalMessage =
                      ChatMessageUi(
                        id = assistantId,
                        sessionId = sessionId,
                        role = "assistant",
                        mode = mode,
                        content = rawFinal,
                        thinkingTrace = parsed.thinkingTrace,
                        modelId = resolvedModelLabel,
                        timestamp = maxOf(System.currentTimeMillis(), assistantTimestamp),
                        isStreaming = false,
                      )
                    repository.saveMessage(finalMessage)
                    repository.upsertSession(
                      sessionId = sessionId,
                      title = sessionTitle,
                      mode = mode,
                      modelId = modelId,
                      previewSnippet =
                        rawFinal.replace(Regex("<thinking>[\\s\\S]*?</thinking>"), "").trim(),
                    )
                  } else {
                    val emptyMsg = "No response content returned by $resolvedModelLabel. Please retry or switch models."
                    repository.saveMessage(
                      ChatMessageUi(
                        id = assistantId,
                        sessionId = sessionId,
                        role = "assistant",
                        mode = mode,
                        content = emptyMsg,
                        modelId = resolvedModelLabel,
                        timestamp = maxOf(System.currentTimeMillis(), assistantTimestamp),
                        isError = true,
                      )
                    )
                    internalState.update { it.copy(errorBanner = emptyMsg) }
                  }
                  streamingMessageFlow.value = null
                  internalState.update { it.copy(isStreaming = false) }
                }

                is ChatStreamEvent.Error -> {
                  val partial = rawContentBuilder.toString()
                  if (partial.isNotBlank()) {
                    repository.saveMessage(
                      ChatMessageUi(
                        id = assistantId,
                        sessionId = sessionId,
                        role = "assistant",
                        mode = mode,
                        content = partial,
                        thinkingTrace = explicitReasoningBuilder.toString(),
                        modelId = resolvedModelLabel,
                        timestamp = maxOf(System.currentTimeMillis(), assistantTimestamp),
                      )
                    )
                  } else {
                    repository.saveMessage(
                      ChatMessageUi(
                        id = assistantId,
                        sessionId = sessionId,
                        role = "assistant",
                        mode = mode,
                        content = event.message,
                        modelId = resolvedModelLabel,
                        timestamp = maxOf(System.currentTimeMillis(), assistantTimestamp),
                        isError = true,
                      )
                    )
                  }
                  streamingMessageFlow.value = null
                  internalState.update {
                    it.copy(isStreaming = false, errorBanner = event.message)
                  }
                }
              }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
          throw ce
        } catch (e: Exception) {
          val msg = e.message ?: "Chat request failed"
          val partial = rawContentBuilder.toString()
          repository.saveMessage(
            ChatMessageUi(
              id = assistantId,
              sessionId = sessionId,
              role = "assistant",
              mode = mode,
              content = partial.ifBlank { msg },
              thinkingTrace = explicitReasoningBuilder.toString(),
              modelId = resolvedModelLabel,
              timestamp = maxOf(System.currentTimeMillis(), assistantTimestamp),
              isError = partial.isBlank(),
            )
          )
          streamingMessageFlow.value = null
          internalState.update { it.copy(isStreaming = false, errorBanner = msg) }
        } finally {
          streamingMessageFlow.value = null
          internalState.update { it.copy(isStreaming = false) }
        }
      }
  }

  private fun launchImageGeneration(prompt: String) {
    val state = uiState.value
    val sessionId = state.activeSessionId
    val ratio = state.selectedAspectRatio
    val refine = state.refineImagePrompt

    internalState.update {
      it.copy(composerText = "", isGeneratingImage = true, errorBanner = null)
    }

    activeStreamJob =
      viewModelScope.launch {
        repository.upsertSession(
          sessionId = sessionId,
          title = prompt.take(46),
          mode = AssistantMode.IMAGINE,
          modelId = "image-studio (${ratio.apiValue})",
          previewSnippet = prompt,
        )

        repository.saveMessage(
          ChatMessageUi(
            id = UUID.randomUUID().toString(),
            sessionId = sessionId,
            role = "user",
            mode = AssistantMode.IMAGINE,
            content = prompt,
            modelId = "${ratio.apiValue} • ${if (refine) "Refined" else "Direct"}",
            timestamp = System.currentTimeMillis(),
          )
        )

        val result = repository.generateImage(prompt, ratio.apiValue, refine)
        result.fold(
          onSuccess = { generated ->
            val providerBadge =
              listOfNotNull(
                  generated.provider.takeIf { it.isNotBlank() },
                  generated.model.takeIf { it.isNotBlank() },
                )
                .joinToString(" • ")
                .ifBlank { "Image Studio" }

            repository.saveMessage(
              ChatMessageUi(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                role = "assistant",
                mode = AssistantMode.IMAGINE,
                content = "Generated (${ratio.apiValue})",
                generatedImagePath = generated.file.absolutePath,
                modelId = providerBadge,
                timestamp = System.currentTimeMillis(),
              )
            )
            repository.upsertSession(
              sessionId = sessionId,
              title = prompt.take(46),
              mode = AssistantMode.IMAGINE,
              modelId = providerBadge,
              previewSnippet = "Generated ${ratio.apiValue} image",
            )
            internalState.update { it.copy(isGeneratingImage = false) }
          },
          onFailure = { error ->
            val msg = error.message ?: "Image generation failed"
            repository.saveMessage(
              ChatMessageUi(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                role = "assistant",
                mode = AssistantMode.IMAGINE,
                content = msg,
                modelId = "Image Studio",
                timestamp = System.currentTimeMillis(),
                isError = true,
              )
            )
            internalState.update {
              it.copy(isGeneratingImage = false, errorBanner = msg)
            }
          },
        )
      }
  }

  fun saveGeneratedImageToGallery(localPath: String) {
    viewModelScope.launch {
      val saved =
        withContext(Dispatchers.IO) {
          try {
            val file = File(localPath)
            if (!file.exists()) return@withContext false
            val fileName = "Regieren_${System.currentTimeMillis()}.png"
            val resolver = app.contentResolver
            val values =
              ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                  put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/Regieren",
                  )
                  put(MediaStore.Images.Media.IS_PENDING, 1)
                }
              }
            val uri =
              resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              values.clear()
              values.put(MediaStore.Images.Media.IS_PENDING, 0)
              resolver.update(uri, values, null, null)
            }
            true
          } catch (_: Exception) {
            false
          }
        }
      internalState.update {
        it.copy(
          statusToast =
            if (saved) "Saved to Pictures/Regieren" else "Could not save image on this device"
        )
      }
    }
  }
}
