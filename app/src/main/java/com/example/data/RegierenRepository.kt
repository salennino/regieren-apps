package com.example.data

import android.content.Context
import com.example.data.local.MessageEntity
import com.example.data.local.RegierenDao
import com.example.data.local.SessionEntity
import com.example.data.model.AiModel
import com.example.data.model.AssistantMode
import com.example.data.model.ChatMessageUi
import com.example.data.model.ChatStreamEvent
import com.example.data.model.ModelScanResult
import com.example.data.model.ResponseStyle
import com.example.data.model.SessionSummary
import com.example.data.model.WorkerHealth
import com.example.data.model.WorkerMessagePayload
import com.example.data.remote.CloudflareWorkerClient
import com.example.util.ImageEncodingUtil
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RegierenRepository(
  private val context: Context,
  private val dao: RegierenDao,
  private val workerClient: CloudflareWorkerClient,
) {

  fun observeSessions(): Flow<List<SessionSummary>> =
    dao.observeSessions().map { entities ->
      entities.map { entity ->
        SessionSummary(
          id = entity.id,
          title = entity.title,
          mode = parseMode(entity.mode),
          modelId = entity.modelId,
          createdAt = entity.createdAt,
          updatedAt = entity.updatedAt,
          previewSnippet = entity.previewSnippet,
        )
      }
    }

  fun observeMessages(sessionId: String): Flow<List<ChatMessageUi>> =
    dao.observeMessages(sessionId).map { entities ->
      entities.map { entity ->
        ChatMessageUi(
          id = entity.id,
          sessionId = entity.sessionId,
          role = entity.role,
          mode = parseMode(entity.mode),
          content = entity.content,
          thinkingTrace = entity.thinkingTrace,
          attachmentPath = entity.attachmentPath,
          generatedImagePath = entity.generatedImagePath,
          modelId = entity.modelId,
          timestamp = entity.timestamp,
          isStreaming = false,
          isError = entity.isError,
        )
      }
    }

  suspend fun getSession(sessionId: String): SessionSummary? =
    dao.getSession(sessionId)?.let {
      SessionSummary(
        id = it.id,
        title = it.title,
        mode = parseMode(it.mode),
        modelId = it.modelId,
        createdAt = it.createdAt,
        updatedAt = it.updatedAt,
        previewSnippet = it.previewSnippet,
      )
    }

  suspend fun upsertSession(
    sessionId: String,
    title: String,
    mode: AssistantMode,
    modelId: String,
    previewSnippet: String,
  ) {
    val existing = dao.getSession(sessionId)
    val now = System.currentTimeMillis()
    dao.upsertSession(
      SessionEntity(
        id = sessionId,
        title = existing?.title?.takeIf { it.isNotBlank() && it != "New Session" } ?: title,
        mode = mode.name,
        modelId = modelId,
        previewSnippet = previewSnippet.take(120),
        createdAt = existing?.createdAt ?: now,
        updatedAt = now,
      )
    )
  }

  suspend fun saveMessage(message: ChatMessageUi) {
    dao.insertMessage(
      MessageEntity(
        id = message.id,
        sessionId = message.sessionId,
        role = message.role,
        mode = message.mode.name,
        content = message.content,
        thinkingTrace = message.thinkingTrace,
        attachmentPath = message.attachmentPath,
        generatedImagePath = message.generatedImagePath,
        modelId = message.modelId,
        timestamp = message.timestamp,
        isError = message.isError,
      )
    )
  }

  suspend fun buildConversationPayload(
    sessionId: String,
    mode: AssistantMode,
    userName: String = "",
    responseStyle: ResponseStyle = ResponseStyle.BALANCED,
  ): Pair<List<WorkerMessagePayload>, Boolean> {
    val history = dao.getMessagesSnapshot(sessionId).filter { !it.isError && it.generatedImagePath == null }
    val payloads = mutableListOf<WorkerMessagePayload>()

    val userContext =
      userName.trim().takeIf { it.isNotEmpty() }?.let { " Address the user as $it when appropriate." }
        .orEmpty()

    val systemPrompt =
      when (mode) {
        AssistantMode.CODE ->
          """
          You are Regieren Code, an elite software engineering assistant styled after Claude Code.
          Always begin complex answers with a concise <thinking>...</thinking> block outlining your architecture and step-by-step plan.
          Then provide clean, production-ready code inside fenced markdown code blocks with explicit language tags (e.g., ```html, ```kotlin, ```python).
          When the user asks for a UI, page, widget, or web app, provide a complete self-contained ```html block (with inline CSS and JS) so the user can launch Live Preview directly.
          ${responseStyle.systemDirective}$userContext
          """
            .trimIndent()
        AssistantMode.CHAT ->
          """
          You are Regieren, a concise, accurate, and thoughtful AI assistant built by TerX Official.
          For complex or multi-step questions, optionally wrap your structured reasoning inside <thinking>...</thinking> before providing a clear, direct response.
          ${responseStyle.systemDirective}$userContext
          """
            .trimIndent()
        AssistantMode.IMAGINE -> ""
      }

    if (systemPrompt.isNotEmpty()) {
      payloads.add(WorkerMessagePayload(role = "system", text = systemPrompt))
    }

    var hasImage = false
    val recent = history.takeLast(14)
    for (msg in recent) {
      val imageUrl =
        if (msg.attachmentPath != null) {
          hasImage = true
          ImageEncodingUtil.encodeLocalFileToDataUrl(msg.attachmentPath)
        } else null
      payloads.add(
        WorkerMessagePayload(
          role = msg.role,
          text = msg.content,
          imageDataUrl = imageUrl,
        )
      )
    }

    return payloads to hasImage
  }

  fun streamChat(
    model: String,
    messages: List<WorkerMessagePayload>,
    hasImage: Boolean,
    temperature: Float? = null,
    maxTokens: Int? = null,
  ): Flow<ChatStreamEvent> =
    workerClient.streamChat(
      model = model,
      messages = messages,
      hasImage = hasImage,
      temperature = temperature,
      maxTokens = maxTokens,
    )

  suspend fun generateImage(
    prompt: String,
    aspectRatio: String,
    refine: Boolean,
  ): Result<CloudflareWorkerClient.GeneratedImageResult> {
    val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
    val targetFile = File(dir, "gen_${UUID.randomUUID()}.png")
    return workerClient.generateImage(prompt, aspectRatio, refine, targetFile)
  }

  suspend fun fetchHealth(): WorkerHealth = workerClient.fetchHealth()

  suspend fun fetchModels(forceRefresh: Boolean = false): Result<ModelScanResult> =
    workerClient.fetchModels(forceRefresh)

  suspend fun deleteSession(sessionId: String) = dao.deleteSession(sessionId)

  suspend fun clearAllSessions() = dao.clearAllSessions()

  private fun parseMode(raw: String): AssistantMode =
    runCatching { AssistantMode.valueOf(raw) }.getOrDefault(AssistantMode.CHAT)
}
