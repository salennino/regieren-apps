package com.example.data.remote

import android.graphics.BitmapFactory
import com.example.data.model.AiModel
import com.example.data.model.ChatStreamEvent
import com.example.data.model.WorkerHealth
import com.example.data.model.WorkerMessagePayload
import com.squareup.moshi.JsonReader
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import okio.buffer
import okio.source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class CloudflareWorkerClient {

  companion object {
    const val BASE_URL = "https://api.ninosalen00.workers.dev"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun pickDefaultLiveModel(models: List<AiModel>): String {
      if (models.isEmpty()) return ""
      val interactive = models.filter { !it.id.contains(":batch") && !it.id.startsWith("~") }
      val pool = interactive.ifEmpty { models }
      return pool.firstOrNull { it.id == "openrouter/auto" }?.id
        ?: pool.firstOrNull { it.id.startsWith("anthropic/claude-sonnet") }?.id
        ?: pool.firstOrNull { it.id.startsWith("google/gemini") }?.id
        ?: pool.firstOrNull { it.id.startsWith("openai/gpt") }?.id
        ?: pool.firstOrNull { it.id == "openrouter/free" }?.id
        ?: pool.first().id
    }
  }

  private val client =
    OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req =
          chain.request().newBuilder().header("User-Agent", "Regieren-Android/1.0").build()
        chain.proceed(req)
      }
      .connectTimeout(25, TimeUnit.SECONDS)
      .readTimeout(120, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build()

  suspend fun fetchHealth(): WorkerHealth =
    withContext(Dispatchers.IO) {
      val startedAt = System.currentTimeMillis()
      val request =
        Request.Builder()
          .url("$BASE_URL/api/health")
          .header("Accept", "application/json")
          .get()
          .build()
      try {
        client.newCall(request).execute().use { response ->
          val latency = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
          val bodyText = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            return@withContext WorkerHealth(
              isOnline = false,
              statusText = "HTTP ${response.code}",
              latencyMs = latency,
              checkedAt = System.currentTimeMillis(),
              errorDetail = extractErrorMessage(bodyText) ?: "Health check returned ${response.code}",
            )
          }
          parseHealthResponse(bodyText, latency)
        }
      } catch (e: Exception) {
        WorkerHealth(
          isOnline = false,
          statusText = "Offline",
          latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
          checkedAt = System.currentTimeMillis(),
          errorDetail = e.message ?: "Unable to reach Cloudflare Worker",
        )
      }
    }

  private fun parseHealthResponse(bodyText: String, latencyMs: Long): WorkerHealth {
    return try {
      val json = JSONObject(bodyText)
      val ok = json.optBoolean("ok", true)
      val openrouterKeys = json.optInt("openrouterKeys", 0)
      val groqKeys = json.optInt("groqKeys", 0)
      val pollinationsKeys = json.optInt("pollinationsKeys", 0)
      val imageModelsArray = json.optJSONArray("imageModels")
      val imageModels =
        buildList {
          if (imageModelsArray != null) {
            for (i in 0 until imageModelsArray.length()) {
              imageModelsArray.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
          }
        }
      WorkerHealth(
        isOnline = ok,
        openrouterKeys = openrouterKeys,
        groqKeys = groqKeys,
        pollinationsKeys = pollinationsKeys,
        imageModels = imageModels,
        statusText = if (ok) "Operational" else "Degraded",
        latencyMs = latencyMs,
        checkedAt = System.currentTimeMillis(),
      )
    } catch (_: Exception) {
      WorkerHealth(
        isOnline = true,
        statusText = "Online",
        latencyMs = latencyMs,
        checkedAt = System.currentTimeMillis(),
      )
    }
  }

  suspend fun fetchModels(
    forceRefresh: Boolean = false
  ): Result<com.example.data.model.ModelScanResult> =
    withContext(Dispatchers.IO) {
      val endpoint =
        if (forceRefresh) "$BASE_URL/api/models?refresh=1" else "$BASE_URL/api/models"
      var lastException: Exception? = null
      repeat(2) { attempt ->
        val request =
          Request.Builder()
            .url(endpoint)
            .header("Accept", "application/json")
            .header("User-Agent", "Regieren-Android/1.0")
            .get()
            .build()
        try {
          client.newCall(request).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null) {
              val errRaw = body?.string().orEmpty()
              lastException =
                IOException(
                  extractErrorMessage(errRaw) ?: "Models request failed (HTTP ${response.code})"
                )
              if (attempt == 0 && response.code >= 500) {
                kotlinx.coroutines.delay(500)
                return@repeat
              }
              return@withContext Result.failure(lastException!!)
            }
            val scanResult = parseModelsStream(body.byteStream())
            if (scanResult.models.isEmpty()) {
              return@withContext Result.failure(IOException("Worker returned an empty model catalog"))
            }
            return@withContext Result.success(scanResult)
          }
        } catch (e: Exception) {
          lastException = e
          if (attempt == 0) kotlinx.coroutines.delay(500)
        }
      }
      Result.failure(lastException ?: IOException("Unable to load models from worker"))
    }

  internal fun parseModelsStream(
    inputStream: java.io.InputStream
  ): com.example.data.model.ModelScanResult {
    val parsed =
      JsonReader.of(inputStream.source().buffer()).use { reader ->
        reader.isLenient = true
        parseModelsStreaming(reader)
      }
    return parsed.copy(models = sortModels(parsed.models))
  }

  private fun parseModelsStreaming(
    reader: JsonReader
  ): com.example.data.model.ModelScanResult {
    val models = mutableListOf<AiModel>()
    val imageModels = mutableListOf<String>()
    var scannedKeys: com.example.data.model.ScannedKeyStats? = null

    when (reader.peek()) {
      JsonReader.Token.BEGIN_ARRAY -> readModelArray(reader, models)
      JsonReader.Token.BEGIN_OBJECT -> {
        reader.beginObject()
        while (reader.hasNext()) {
          when (reader.nextName()) {
            "data", "models", "items" -> {
              if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                readModelArray(reader, models)
              } else {
                reader.skipValue()
              }
            }
            "imageModels" -> {
              if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                readStringArray(reader, imageModels)
              } else {
                reader.skipValue()
              }
            }
            "scannedKeys" -> {
              if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                scannedKeys = readScannedKeys(reader)
              } else {
                reader.skipValue()
              }
            }
            "error" -> {
              if (reader.peek() != JsonReader.Token.NULL) {
                val errMsg = readErrorObjectOrString(reader)
                throw IOException(errMsg)
              } else {
                reader.skipValue()
              }
            }
            else -> reader.skipValue()
          }
        }
        reader.endObject()
      }
      else -> reader.skipValue()
    }
    return com.example.data.model.ModelScanResult(
      models = models,
      imageModels = imageModels.distinct(),
      scannedKeys = scannedKeys,
    )
  }

  private fun readStringArray(reader: JsonReader, out: MutableList<String>) {
    reader.beginArray()
    while (reader.hasNext()) {
      if (reader.peek() == JsonReader.Token.STRING) {
        val value = reader.nextString().trim()
        if (value.isNotEmpty()) out.add(value)
      } else {
        reader.skipValue()
      }
    }
    reader.endArray()
  }

  private fun readScannedKeys(reader: JsonReader): com.example.data.model.ScannedKeyStats {
    var orConfigured = 0
    var orSucceeded = 0
    var gqConfigured = 0
    var gqSucceeded = 0
    var plConfigured = 0
    var plImageFound = 0

    reader.beginObject()
    while (reader.hasNext()) {
      when (reader.nextName()) {
        "openrouter" -> {
          if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
            reader.beginObject()
            while (reader.hasNext()) {
              when (reader.nextName()) {
                "configured" ->
                  if (reader.peek() == JsonReader.Token.NUMBER) orConfigured = reader.nextInt()
                  else reader.skipValue()
                "succeeded" ->
                  if (reader.peek() == JsonReader.Token.NUMBER) orSucceeded = reader.nextInt()
                  else reader.skipValue()
                else -> reader.skipValue()
              }
            }
            reader.endObject()
          } else reader.skipValue()
        }
        "groq" -> {
          if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
            reader.beginObject()
            while (reader.hasNext()) {
              when (reader.nextName()) {
                "configured" ->
                  if (reader.peek() == JsonReader.Token.NUMBER) gqConfigured = reader.nextInt()
                  else reader.skipValue()
                "succeeded" ->
                  if (reader.peek() == JsonReader.Token.NUMBER) gqSucceeded = reader.nextInt()
                  else reader.skipValue()
                else -> reader.skipValue()
              }
            }
            reader.endObject()
          } else reader.skipValue()
        }
        "pollinations" -> {
          if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
            reader.beginObject()
            while (reader.hasNext()) {
              when (reader.nextName()) {
                "configured" ->
                  if (reader.peek() == JsonReader.Token.NUMBER) plConfigured = reader.nextInt()
                  else reader.skipValue()
                "imageModelsFound" ->
                  if (reader.peek() == JsonReader.Token.NUMBER) plImageFound = reader.nextInt()
                  else reader.skipValue()
                else -> reader.skipValue()
              }
            }
            reader.endObject()
          } else reader.skipValue()
        }
        else -> reader.skipValue()
      }
    }
    reader.endObject()

    return com.example.data.model.ScannedKeyStats(
      openrouterConfigured = orConfigured,
      openrouterSucceeded = orSucceeded,
      groqConfigured = gqConfigured,
      groqSucceeded = gqSucceeded,
      pollinationsConfigured = plConfigured,
      pollinationsImageModelsFound = plImageFound,
    )
  }

  private fun readErrorObjectOrString(reader: JsonReader): String {
    return when (reader.peek()) {
      JsonReader.Token.STRING -> reader.nextString()
      JsonReader.Token.BEGIN_OBJECT -> {
        var msg = "Worker error"
        reader.beginObject()
        while (reader.hasNext()) {
          if (reader.nextName() == "message" && reader.peek() == JsonReader.Token.STRING) {
            msg = reader.nextString()
          } else {
            reader.skipValue()
          }
        }
        reader.endObject()
        msg
      }
      else -> {
        reader.skipValue()
        "Worker error"
      }
    }
  }

  private fun readModelArray(reader: JsonReader, out: MutableList<AiModel>) {
    reader.beginArray()
    while (reader.hasNext()) {
      if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
        reader.skipValue()
        continue
      }
      var id = ""
      var name = ""
      var explicitProvider = ""
      val providersList = mutableListOf<String>()
      var contextLength: Int? = null
      var description = ""
      var archVision = false
      var explicitVision = false

      reader.beginObject()
      while (reader.hasNext()) {
        when (reader.nextName()) {
          "id", "model" -> {
            if (reader.peek() == JsonReader.Token.STRING) id = reader.nextString()
            else reader.skipValue()
          }
          "name" -> {
            if (reader.peek() == JsonReader.Token.STRING) name = reader.nextString()
            else reader.skipValue()
          }
          "provider" -> {
            if (reader.peek() == JsonReader.Token.STRING) explicitProvider = reader.nextString()
            else reader.skipValue()
          }
          "providers" -> {
            if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
              readStringArray(reader, providersList)
            } else reader.skipValue()
          }
          "context_length", "contextLength" -> {
            if (reader.peek() == JsonReader.Token.NUMBER) {
              contextLength = runCatching { reader.nextDouble().toInt() }.getOrNull()?.takeIf { it > 0 }
            } else reader.skipValue()
          }
          "description" -> {
            if (reader.peek() == JsonReader.Token.STRING) description = reader.nextString().take(160)
            else reader.skipValue()
          }
          "vision" -> {
            if (reader.peek() == JsonReader.Token.BOOLEAN) explicitVision = reader.nextBoolean()
            else reader.skipValue()
          }
          "architecture" -> {
            if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
              archVision = readArchitectureVision(reader)
            } else {
              reader.skipValue()
            }
          }
          else -> reader.skipValue()
        }
      }
      reader.endObject()

      if (id.isNotBlank()) {
        val inferredProvider =
          if (id.contains("/")) id.substringBefore("/") else "OpenRouter"
        val provider =
          explicitProvider
            .trim()
            .ifBlank { inferredProvider }
            .replaceFirstChar { it.uppercase() }
        val normalizedProviders =
          providersList
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty {
              listOf(if (provider.equals("Groq", ignoreCase = true)) "groq" else "openrouter")
            }
        val displayName =
          name.ifBlank { id.substringAfter("/").replace("-", " ").replaceFirstChar { it.uppercase() } }
        val idLower = id.lowercase()
        val supportsVision =
          explicitVision ||
            archVision ||
            idLower.contains("vision") ||
            idLower.contains("claude-3") ||
            idLower.contains("claude-sonnet-4") ||
            idLower.contains("claude-opus-4") ||
            idLower.contains("gpt-4o") ||
            idLower.contains("gpt-4.1") ||
            idLower.contains("gemini") ||
            idLower.contains("pixtral") ||
            idLower.contains("qwen2.5-vl") ||
            idLower.contains("qwen-vl") ||
            idLower.contains("llama-4")

        out.add(
          AiModel(
            id = id,
            name = displayName,
            provider = provider,
            providers = normalizedProviders,
            contextLength = contextLength,
            supportsVision = supportsVision,
            description = description.trim(),
            isFallbackPreset = false,
          )
        )
      }
    }
    reader.endArray()
  }

  private fun readArchitectureVision(reader: JsonReader): Boolean {
    var hasImage = false
    reader.beginObject()
    while (reader.hasNext()) {
      when (reader.nextName()) {
        "modality" -> {
          if (reader.peek() == JsonReader.Token.STRING) {
            if (reader.nextString().lowercase().contains("image")) hasImage = true
          } else reader.skipValue()
        }
        "input_modalities" -> {
          if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
            reader.beginArray()
            while (reader.hasNext()) {
              if (reader.peek() == JsonReader.Token.STRING) {
                if (reader.nextString().lowercase().contains("image")) {
                  hasImage = true
                }
              } else {
                reader.skipValue()
              }
            }
            reader.endArray()
          } else reader.skipValue()
        }
        else -> reader.skipValue()
      }
    }
    reader.endObject()
    return hasImage
  }

  private fun sortModels(models: List<AiModel>): List<AiModel> {
    val priorityOrder = listOf("openrouter", "anthropic", "google", "openai", "deepseek", "qwen", "meta-llama")
    return models.distinctBy { it.id }.sortedWith(
      compareBy<AiModel>(
        { model -> if (model.id.contains(":batch") || model.id.startsWith("~")) 1 else 0 },
        { model ->
          val idx = priorityOrder.indexOfFirst { model.id.lowercase().startsWith("$it/") }
          if (idx == -1) 99 else idx
        },
        { it.name.lowercase() },
      )
    )
  }

  fun streamChat(
    model: String,
    messages: List<WorkerMessagePayload>,
    hasImage: Boolean,
    temperature: Float? = null,
    maxTokens: Int? = null,
  ): Flow<ChatStreamEvent> =
    flow {
        val jsonMessages = JSONArray()
        messages.forEach { msg ->
          val msgObj = JSONObject()
          msgObj.put("role", msg.role)
          if (msg.imageDataUrl != null) {
            val parts = JSONArray()
            parts.put(
              JSONObject().put("type", "text").put("text", msg.text.ifBlank { "Analyze this image." })
            )
            parts.put(
              JSONObject()
                .put("type", "image_url")
                .put("image_url", JSONObject().put("url", msg.imageDataUrl))
            )
            msgObj.put("content", parts)
          } else {
            msgObj.put("content", msg.text)
          }
          jsonMessages.put(msgObj)
        }

        val payload =
          JSONObject()
            .put("model", model)
            .put("messages", jsonMessages)
            .put("hasImage", hasImage)
            .put("stream", true)
        if (temperature != null) {
          val cleanTemp = kotlin.math.round(temperature * 100.0) / 100.0
          payload.put("temperature", cleanTemp)
        }
        if (maxTokens != null && maxTokens > 0) payload.put("max_tokens", maxTokens)

        val request =
          Request.Builder()
            .url("$BASE_URL/api/chat")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var emittedAnyDelta = false
        try {
          client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              val errBody = response.body?.string().orEmpty()
              val parsedErr =
                extractErrorMessage(errBody) ?: "Request failed (HTTP ${response.code})"
              emit(ChatStreamEvent.Error(parsedErr))
              return@flow
            }

            val actualProvider = response.header("x-provider").orEmpty()
            val actualModel = response.header("x-model").orEmpty()
            if (actualProvider.isNotBlank() || actualModel.isNotBlank()) {
              emit(ChatStreamEvent.Meta(provider = actualProvider, model = actualModel))
            }

            val body = response.body
            if (body == null) {
              emit(ChatStreamEvent.Error("Empty response from worker"))
              return@flow
            }

            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (contentType.contains("application/json") &&
              !contentType.contains("text/event-stream")
            ) {
              val raw = body.string()
              val fallbackText = extractNonStreamContent(raw)
              if (fallbackText != null) {
                emit(ChatStreamEvent.Delta(contentDelta = fallbackText))
                emit(ChatStreamEvent.Completed)
              } else {
                emit(
                  ChatStreamEvent.Error(extractErrorMessage(raw) ?: "Unexpected JSON response")
                )
              }
              return@flow
            }

            val source = body.source()
            while (currentCoroutineContext().isActive && !source.exhausted()) {
              val line = source.readUtf8Line() ?: break
              val trimmed = line.trim()
              if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
              if (!trimmed.startsWith("data:")) continue

              val data = trimmed.removePrefix("data:").trim()
              if (data.isEmpty()) continue
              if (data == "[DONE]") {
                emit(ChatStreamEvent.Completed)
                return@flow
              }

              val chunkEvent = parseSseChunk(data)
              if (chunkEvent != null) {
                if (chunkEvent is ChatStreamEvent.Delta) emittedAnyDelta = true
                emit(chunkEvent)
                if (chunkEvent is ChatStreamEvent.Error) return@flow
              }
            }
            emit(ChatStreamEvent.Completed)
          }
        } catch (e: Exception) {
          if (currentCoroutineContext().isActive) {
            if (emittedAnyDelta && e is java.io.EOFException) {
              emit(ChatStreamEvent.Completed)
            } else {
              emit(ChatStreamEvent.Error(e.message ?: "Streaming connection interrupted"))
            }
          }
        }
      }
      .flowOn(Dispatchers.IO)

  internal fun parseSseChunk(jsonText: String): ChatStreamEvent? {
    return try {
      JsonReader.of(okio.Buffer().writeUtf8(jsonText)).use { reader ->
        reader.isLenient = true
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) return null
        var errorMessage: String? = null
        var content = ""
        var reasoning = ""

        reader.beginObject()
        while (reader.hasNext()) {
          when (reader.nextName()) {
            "error" -> {
              if (reader.peek() != JsonReader.Token.NULL) {
                errorMessage = readErrorObjectOrString(reader)
              } else {
                reader.skipValue()
              }
            }
            "choices" -> {
              if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                reader.beginArray()
                var firstHandled = false
                while (reader.hasNext()) {
                  if (!firstHandled && reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                    firstHandled = true
                    val (c, r) = readChoiceDelta(reader)
                    content = c
                    reasoning = r
                  } else {
                    reader.skipValue()
                  }
                }
                reader.endArray()
              } else {
                reader.skipValue()
              }
            }
            else -> reader.skipValue()
          }
        }
        reader.endObject()

        if (errorMessage != null) {
          return ChatStreamEvent.Error(errorMessage.ifBlank { "Worker returned an error" })
        }
        if (content.isEmpty() && reasoning.isEmpty()) null
        else ChatStreamEvent.Delta(contentDelta = content, reasoningDelta = reasoning)
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun readChoiceDelta(reader: JsonReader): Pair<String, String> {
    var content = ""
    var reasoning = ""
    var fallbackText = ""
    reader.beginObject()
    while (reader.hasNext()) {
      when (reader.nextName()) {
        "delta", "message" -> {
          if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
            reader.beginObject()
            while (reader.hasNext()) {
              when (reader.nextName()) {
                "content" -> {
                  if (reader.peek() == JsonReader.Token.STRING) {
                    content = reader.nextString()
                  } else {
                    reader.skipValue()
                  }
                }
                "reasoning_content", "reasoning", "thinking" -> {
                  if (reader.peek() == JsonReader.Token.STRING) {
                    val r = reader.nextString()
                    if (reasoning.isEmpty()) reasoning = r
                  } else {
                    reader.skipValue()
                  }
                }
                else -> reader.skipValue()
              }
            }
            reader.endObject()
          } else {
            reader.skipValue()
          }
        }
        "text" -> {
          if (reader.peek() == JsonReader.Token.STRING) {
            fallbackText = reader.nextString()
          } else {
            reader.skipValue()
          }
        }
        else -> reader.skipValue()
      }
    }
    reader.endObject()
    return content.ifEmpty { fallbackText } to reasoning
  }

  private fun extractNonStreamContent(raw: String): String? {
    if (raw.isBlank()) return null
    return try {
      JsonReader.of(okio.Buffer().writeUtf8(raw)).use { reader ->
        reader.isLenient = true
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) return null
        var hasError = false
        var choiceContent = ""
        var topContent = ""
        var topResponse = ""

        reader.beginObject()
        while (reader.hasNext()) {
          when (reader.nextName()) {
            "error" -> {
              if (reader.peek() != JsonReader.Token.NULL) hasError = true
              reader.skipValue()
            }
            "choices" -> {
              if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                reader.beginArray()
                var firstHandled = false
                while (reader.hasNext()) {
                  if (!firstHandled && reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                    firstHandled = true
                    choiceContent = readChoiceDelta(reader).first
                  } else {
                    reader.skipValue()
                  }
                }
                reader.endArray()
              } else {
                reader.skipValue()
              }
            }
            "content" -> {
              if (reader.peek() == JsonReader.Token.STRING) topContent = reader.nextString()
              else reader.skipValue()
            }
            "response" -> {
              if (reader.peek() == JsonReader.Token.STRING) topResponse = reader.nextString()
              else reader.skipValue()
            }
            else -> reader.skipValue()
          }
        }
        reader.endObject()

        if (hasError) return null
        choiceContent.ifEmpty { topContent }.ifEmpty { topResponse }.takeIf { it.isNotEmpty() }
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun extractErrorMessage(raw: String): String? {
    if (raw.isBlank()) return null
    return try {
      JsonReader.of(okio.Buffer().writeUtf8(raw)).use { reader ->
        reader.isLenient = true
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) return raw.take(200)
        var errMsg: String? = null
        var topMsg: String? = null
        reader.beginObject()
        while (reader.hasNext()) {
          when (reader.nextName()) {
            "error" -> {
              if (reader.peek() != JsonReader.Token.NULL) {
                errMsg = readErrorObjectOrString(reader)
              } else {
                reader.skipValue()
              }
            }
            "message" -> {
              if (reader.peek() == JsonReader.Token.STRING) topMsg = reader.nextString()
              else reader.skipValue()
            }
            else -> reader.skipValue()
          }
        }
        reader.endObject()
        errMsg?.ifBlank { null } ?: topMsg?.ifBlank { null }
      }
    } catch (_: Exception) {
      raw.take(200)
    }
  }

  data class GeneratedImageResult(
    val file: File,
    val provider: String,
    val model: String,
  )

  suspend fun generateImage(
    prompt: String,
    aspectRatio: String,
    refine: Boolean,
    outputFile: File,
  ): Result<GeneratedImageResult> =
    withContext(Dispatchers.IO) {
      val payload =
        JSONObject()
          .put("prompt", prompt)
          .put("aspect_ratio", aspectRatio)
          .put("refine", refine)

      val request =
        Request.Builder()
          .url("$BASE_URL/api/image")
          .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
          .build()

      try {
        client.newCall(request).execute().use { response ->
          val contentType = response.header("Content-Type").orEmpty().lowercase()
          val provider = response.header("x-provider").orEmpty()
          val model = response.header("x-model").orEmpty()
          val bytes = response.body?.bytes()
          if (!response.isSuccessful || bytes == null || bytes.isEmpty()) {
            val errMsg =
              bytes?.decodeToString()?.let(::extractErrorMessage)
                ?: "Image generation failed (HTTP ${response.code})"
            return@withContext Result.failure(IOException(errMsg))
          }
          if (contentType.contains("application/json")) {
            val errMsg =
              extractErrorMessage(bytes.decodeToString()) ?: "Image endpoint returned JSON error"
            return@withContext Result.failure(IOException(errMsg))
          }
          val decoded =
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
              ?: return@withContext Result.failure(
                IOException("Received invalid image bytes from worker")
              )
          decoded.recycle()

          outputFile.parentFile?.mkdirs()
          outputFile.writeBytes(bytes)
          Result.success(GeneratedImageResult(outputFile, provider, model))
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }
}
