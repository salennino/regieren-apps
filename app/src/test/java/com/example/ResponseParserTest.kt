package com.example

import com.example.util.MessageSegment
import com.example.util.ResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponseParserTest {

  @Test
  fun `extracts closed thinking block and previewable html code block`() {
    val raw =
      """
      <thinking>
      1. Design obsidian glass card.
      2. Render responsive layout.
      </thinking>
      Here is your widget:
      ```html
      <!DOCTYPE html>
      <html><body><h1>Regieren</h1></body></html>
      ```
      """
        .trimIndent()

    val parsed = ResponseParser.parse(raw)
    assertFalse(parsed.isThinkingOpen)
    assertTrue(parsed.thinkingTrace.contains("1. Design obsidian glass card."))
    assertEquals(2, parsed.segments.size)
    assertTrue(parsed.segments[0] is MessageSegment.Prose)
    val codeSegment = parsed.segments[1] as MessageSegment.CodeBlock
    assertEquals("html", codeSegment.language)
    assertTrue(codeSegment.isPreviewableHtml)
  }

  @Test
  fun `handles open streaming thinking block`() {
    val raw = "<thinking>Analyzing Kotlin coroutine flow"
    val parsed = ResponseParser.parse(raw)
    assertTrue(parsed.isThinkingOpen)
    assertEquals("Analyzing Kotlin coroutine flow", parsed.thinkingTrace)
    assertTrue(parsed.segments.isEmpty())
  }
}
