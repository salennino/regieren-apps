package com.example

import com.example.data.remote.CloudflareWorkerClient
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkerJsonParserTest {

  @Test
  fun `parses multi-key worker models payload including text-only input_modalities and null provider`() {
    val sampleWorkerResponse =
      """
      {
        "object": "list",
        "error": null,
        "data": [
          {
            "id": "openrouter/auto",
            "name": "Auto Router",
            "provider": null,
            "providers": ["openrouter"],
            "context_length": 200000,
            "description": "Automatic router",
            "architecture": {
              "modality": "text->text",
              "input_modalities": ["text"]
            }
          },
          {
            "id": "llama-3.3-70b-versatile",
            "name": "Llama 3.3 70B Versatile",
            "provider": null,
            "providers": ["openrouter", "groq"],
            "context_length": 131072,
            "vision": false,
            "architecture": {
              "modality": "text->text",
              "input_modalities": ["text"]
            }
          },
          {
            "id": "anthropic/claude-sonnet-4.5",
            "name": "Claude Sonnet 4.5",
            "provider": "openrouter",
            "providers": ["openrouter"],
            "context_length": 200000.0,
            "architecture": {
              "modality": "text+image->text",
              "input_modalities": ["text", "image"]
            }
          }
        ],
        "imageModels": ["flux", "turbo", "kontext"],
        "scannedKeys": {
          "openrouter": { "configured": 2, "succeeded": 2 },
          "groq": { "configured": 1, "succeeded": 1 },
          "pollinations": { "configured": 1, "imageModelsFound": 3 }
        }
      }
      """
        .trimIndent()

    val client = CloudflareWorkerClient()
    val result =
      client.parseModelsStream(
        ByteArrayInputStream(sampleWorkerResponse.toByteArray(StandardCharsets.UTF_8))
      )

    assertEquals(3, result.models.size)
    assertEquals(listOf("flux", "turbo", "kontext"), result.imageModels)
    assertNotNull(result.scannedKeys)
    assertEquals(2, result.scannedKeys?.openrouterSucceeded)
    assertEquals(1, result.scannedKeys?.groqSucceeded)
    assertEquals(3, result.scannedKeys?.pollinationsImageModelsFound)

    val autoModel = result.models.first { it.id == "openrouter/auto" }
    assertFalse(autoModel.supportsVision)
    assertEquals(listOf("openrouter"), autoModel.providers)

    val llamaModel = result.models.first { it.id == "llama-3.3-70b-versatile" }
    assertEquals(listOf("openrouter", "groq"), llamaModel.providers)
    assertEquals(131072, llamaModel.contextLength)

    val claudeModel = result.models.first { it.id == "anthropic/claude-sonnet-4.5" }
    assertTrue(claudeModel.supportsVision)
    assertEquals(200000, claudeModel.contextLength)

    assertEquals("openrouter/auto", CloudflareWorkerClient.pickDefaultLiveModel(result.models))
  }

  @Test
  fun `parseSseChunk ignores null error and null content or reasoning fields`() {
    val client = CloudflareWorkerClient()

    val chunkWithNullError =
      """{"id":"1","choices":[{"index":0,"delta":{"content":"Hello"}}],"error":null}"""
    val ev1 = client.parseSseChunk(chunkWithNullError)
    assertTrue(ev1 is com.example.data.model.ChatStreamEvent.Delta)
    val delta1 = ev1 as com.example.data.model.ChatStreamEvent.Delta
    assertEquals("Hello", delta1.contentDelta)
    assertEquals("", delta1.reasoningDelta)

    val chunkWithNullContent =
      """{"id":"2","choices":[{"index":0,"delta":{"content":null,"reasoning":"Step 1"}}]}"""
    val ev2 = client.parseSseChunk(chunkWithNullContent)
    assertTrue(ev2 is com.example.data.model.ChatStreamEvent.Delta)
    val delta2 = ev2 as com.example.data.model.ChatStreamEvent.Delta
    assertEquals("", delta2.contentDelta)
    assertEquals("Step 1", delta2.reasoningDelta)

    val chunkWithError =
      """{"error":{"message":"Provider rate limited"}}"""
    val ev3 = client.parseSseChunk(chunkWithError)
    assertTrue(ev3 is com.example.data.model.ChatStreamEvent.Error)
    assertEquals("Provider rate limited", (ev3 as com.example.data.model.ChatStreamEvent.Error).message)
  }
}
