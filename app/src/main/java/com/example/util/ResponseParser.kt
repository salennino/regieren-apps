package com.example.util

sealed interface MessageSegment {
  data class Prose(val text: String) : MessageSegment

  data class CodeBlock(
    val language: String,
    val code: String,
    val isPreviewableHtml: Boolean,
  ) : MessageSegment
}

data class ParsedAssistantOutput(
  val thinkingTrace: String,
  val isThinkingOpen: Boolean,
  val segments: List<MessageSegment>,
)

object ResponseParser {

  private val thinkingBlockRegex = Regex("<thinking>([\\s\\S]*?)</thinking>", RegexOption.IGNORE_CASE)
  private val openThinkingRegex = Regex("<thinking>([\\s\\S]*)$", RegexOption.IGNORE_CASE)
  private val codeFenceRegex = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*?)```")
  private val unclosedFenceRegex = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*)$")

  fun parse(rawContent: String, explicitReasoning: String = ""): ParsedAssistantOutput {
    val thinkingParts = mutableListOf<String>()
    if (explicitReasoning.isNotBlank()) {
      thinkingParts.add(explicitReasoning.trim())
    }

    var working = rawContent
    var isThinkingOpen = false

    thinkingBlockRegex.findAll(working).forEach { match ->
      val inner = match.groupValues[1].trim()
      if (inner.isNotEmpty()) thinkingParts.add(inner)
    }
    working = thinkingBlockRegex.replace(working, "").trimStart()

    val openMatch = openThinkingRegex.find(working)
    if (openMatch != null) {
      isThinkingOpen = true
      val inner = openMatch.groupValues[1].trim()
      if (inner.isNotEmpty()) thinkingParts.add(inner)
      working = working.substring(0, openMatch.range.first).trimEnd()
    }

    val segments = parseSegments(working)
    return ParsedAssistantOutput(
      thinkingTrace = thinkingParts.joinToString("\n\n").trim(),
      isThinkingOpen = isThinkingOpen,
      segments = segments,
    )
  }

  private fun parseSegments(markdown: String): List<MessageSegment> {
    if (markdown.isBlank()) return emptyList()

    val result = mutableListOf<MessageSegment>()
    var cursor = 0

    for (match in codeFenceRegex.findAll(markdown)) {
      if (match.range.first > cursor) {
        val prose = markdown.substring(cursor, match.range.first).trim()
        if (prose.isNotEmpty()) result.add(MessageSegment.Prose(prose))
      }
      val lang = match.groupValues[1].trim().ifBlank { "code" }
      val code = match.groupValues[2].trimEnd()
      result.add(
        MessageSegment.CodeBlock(
          language = lang,
          code = code,
          isPreviewableHtml = checkHtmlPreviewable(lang, code),
        )
      )
      cursor = match.range.last + 1
    }

    if (cursor < markdown.length) {
      val tail = markdown.substring(cursor)
      val unclosed = unclosedFenceRegex.find(tail)
      if (unclosed != null) {
        val beforeFence = tail.substring(0, unclosed.range.first).trim()
        if (beforeFence.isNotEmpty()) result.add(MessageSegment.Prose(beforeFence))
        val lang = unclosed.groupValues[1].trim().ifBlank { "code" }
        val code = unclosed.groupValues[2]
        result.add(
          MessageSegment.CodeBlock(
            language = lang,
            code = code,
            isPreviewableHtml = checkHtmlPreviewable(lang, code),
          )
        )
      } else {
        val prose = tail.trim()
        if (prose.isNotEmpty()) result.add(MessageSegment.Prose(prose))
      }
    }

    return result
  }

  private fun checkHtmlPreviewable(language: String, code: String): Boolean {
    val langLower = language.lowercase()
    val codeLower = code.lowercase()
    return langLower in setOf("html", "htm", "svg") ||
      codeLower.contains("<!doctype html") ||
      codeLower.contains("<html") ||
      (codeLower.contains("<svg") && codeLower.contains("</svg>"))
  }

  fun wrapHtmlForPreview(rawCode: String, language: String): String {
    val trimmed = rawCode.trim()
    val lower = trimmed.lowercase()
    return when {
      lower.contains("<html") || lower.contains("<!doctype") -> trimmed
      language.equals("svg", ignoreCase = true) || lower.startsWith("<svg") ->
        """
        <!DOCTYPE html>
        <html>
          <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0" />
            <style>
              body { margin: 0; min-height: 100vh; display: grid; place-items: center; background: #06080F; color: #F4F7FF; font-family: system-ui, sans-serif; }
              svg { max-width: 92vw; max-height: 85vh; }
            </style>
          </head>
          <body>$trimmed</body>
        </html>
        """.trimIndent()
      else ->
        """
        <!DOCTYPE html>
        <html>
          <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0" />
            <style>
              body { margin: 16px; background: #0B1020; color: #F4F7FF; font-family: system-ui, sans-serif; }
            </style>
          </head>
          <body>$trimmed</body>
        </html>
        """.trimIndent()
    }
  }
}
