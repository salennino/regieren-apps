package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AshMuted
import com.example.ui.theme.CarbonBase
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.CodeSurface
import com.example.ui.theme.GlassCarbonElevated
import com.example.ui.theme.HairlineStrong
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.ZincDim
import com.example.util.MessageSegment
import com.example.util.ResponseParser
import kotlinx.coroutines.delay

@Composable
fun ThinkingAccordionCard(
  thinkingTrace: String,
  isStreaming: Boolean,
  isThinkingOpen: Boolean,
  modifier: Modifier = Modifier,
) {
  var expanded by remember(isThinkingOpen) { mutableStateOf(isThinkingOpen) }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(10.dp),
    color = CarbonCard,
    border = BorderStroke(1.dp, HairlineSubtle),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("thinking_accordion_toggle"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Terminal,
          contentDescription = "Reasoning steps",
          tint = AshMuted,
          modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (isThinkingOpen && isStreaming) "THINKING..." else "REASONING TRACE",
          style = MaterialTheme.typography.labelSmall,
          color = SilverText,
          modifier = Modifier.weight(1f),
        )
        if (isThinkingOpen && isStreaming) {
          StatusPulseDot(color = PureWhite, isPulsing = true)
          Spacer(modifier = Modifier.width(8.dp))
        }
        Icon(
          imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (expanded) "Collapse reasoning" else "Expand reasoning",
          tint = AshMuted,
          modifier = Modifier.size(18.dp),
        )
      }

      AnimatedVisibility(
        visible = expanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
      ) {
        Text(
          text = thinkingTrace,
          style =
            MaterialTheme.typography.bodySmall.copy(
              fontFamily = JetBrainsMonoFamily,
              lineHeight = 19.sp,
            ),
          color = AshMuted,
          modifier =
            Modifier.fillMaxWidth()
              .background(CodeSurface)
              .padding(horizontal = 12.dp, vertical = 10.dp),
        )
      }
    }
  }
}

private sealed interface ProseBlock {
  data class Heading(val level: Int, val text: String) : ProseBlock

  data class Paragraph(val text: String) : ProseBlock

  data class BulletItem(val text: String) : ProseBlock

  data class NumberedItem(val number: String, val text: String) : ProseBlock

  data class Quote(val text: String) : ProseBlock

  data class Table(val headers: List<String>, val rows: List<List<String>>) : ProseBlock

  data object Divider : ProseBlock
}

private val numberedListRegex = Regex("^(\\d+)\\.\\s+(.+)$")

private fun parseProseBlocks(markdown: String): List<ProseBlock> {
  val lines = markdown.lines()
  val blocks = mutableListOf<ProseBlock>()
  var i = 0
  while (i < lines.size) {
    val line = lines[i].trimEnd()
    val trimmed = line.trim()
    when {
      trimmed.isEmpty() -> i++
      trimmed == "---" || trimmed == "***" -> {
        blocks.add(ProseBlock.Divider)
        i++
      }
      trimmed.startsWith("|") && i + 1 < lines.size && lines[i + 1].trim().startsWith("|") &&
        lines[i + 1].contains("-") -> {
        val headers = trimmed.trim('|').split('|').map { it.trim() }
        i += 2
        val rows = mutableListOf<List<String>>()
        while (i < lines.size && lines[i].trim().startsWith("|")) {
          rows.add(lines[i].trim().trim('|').split('|').map { it.trim() })
          i++
        }
        blocks.add(ProseBlock.Table(headers, rows))
      }
      trimmed.startsWith("### ") -> {
        blocks.add(ProseBlock.Heading(3, trimmed.removePrefix("### ")))
        i++
      }
      trimmed.startsWith("## ") -> {
        blocks.add(ProseBlock.Heading(2, trimmed.removePrefix("## ")))
        i++
      }
      trimmed.startsWith("# ") -> {
        blocks.add(ProseBlock.Heading(1, trimmed.removePrefix("# ")))
        i++
      }
      trimmed.startsWith("> ") -> {
        val quoteLines = mutableListOf<String>()
        while (i < lines.size && lines[i].trim().startsWith("> ")) {
          quoteLines.add(lines[i].trim().removePrefix("> "))
          i++
        }
        blocks.add(ProseBlock.Quote(quoteLines.joinToString("\n")))
      }
      trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
        blocks.add(ProseBlock.BulletItem(trimmed.drop(2)))
        i++
      }
      numberedListRegex.matches(trimmed) -> {
        val match = numberedListRegex.matchEntire(trimmed)!!
        blocks.add(ProseBlock.NumberedItem(match.groupValues[1], match.groupValues[2]))
        i++
      }
      else -> {
        blocks.add(ProseBlock.Paragraph(line))
        i++
      }
    }
  }
  return blocks
}

@Composable
fun MarkdownProseView(text: String, modifier: Modifier = Modifier) {
  val blocks = remember(text) { parseProseBlocks(text) }

  SelectionContainer {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      blocks.forEach { block ->
        when (block) {
          is ProseBlock.Heading -> {
            Column(
              modifier = Modifier.fillMaxWidth().padding(top = if (block.level <= 2) 4.dp else 2.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (block.level <= 2) {
                  Box(
                    modifier =
                      Modifier.width(3.dp)
                        .height(if (block.level == 1) 18.dp else 15.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PureWhite)
                  )
                }
                Text(
                  text = formatInlineMarkdown(block.text),
                  style =
                    when (block.level) {
                      1 -> MaterialTheme.typography.titleLarge
                      2 -> MaterialTheme.typography.titleMedium
                      else -> MaterialTheme.typography.titleSmall
                    },
                  color = PureWhite,
                )
              }
              if (block.level == 1) {
                HorizontalDivider(color = HairlineSubtle)
              }
            }
          }

          is ProseBlock.Paragraph -> {
            Text(
              text = formatInlineMarkdown(block.text),
              style = MaterialTheme.typography.bodyLarge,
              color = SilverText,
            )
          }

          is ProseBlock.BulletItem -> {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 2.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Box(
                modifier =
                  Modifier.padding(top = 9.dp, end = 10.dp)
                    .size(5.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(PureWhite)
              )
              Text(
                text = formatInlineMarkdown(block.text),
                style = MaterialTheme.typography.bodyLarge,
                color = SilverText,
                modifier = Modifier.weight(1f),
              )
            }
          }

          is ProseBlock.NumberedItem -> {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 2.dp),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier.padding(top = 2.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(CarbonBase)
                    .border(1.dp, HairlineStrong, RoundedCornerShape(5.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
              ) {
                Text(
                  text = block.number.padStart(2, '0'),
                  style = MaterialTheme.typography.labelSmall,
                  color = PureWhite,
                )
              }
              Text(
                text = formatInlineMarkdown(block.text),
                style = MaterialTheme.typography.bodyLarge,
                color = SilverText,
                modifier = Modifier.weight(1f),
              )
            }
          }

          is ProseBlock.Quote -> {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              color = CarbonBase,
              border = BorderStroke(1.dp, HairlineSubtle),
            ) {
              Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(PureWhite))
                Text(
                  text = formatInlineMarkdown(block.text),
                  style =
                    MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                  color = AshMuted,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
              }
            }
          }

          is ProseBlock.Table -> {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              color = CarbonBase,
              border = BorderStroke(1.dp, HairlineStrong),
            ) {
              Column(
                modifier =
                  Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
              ) {
                Row(
                  modifier = Modifier.background(CarbonCard).padding(horizontal = 12.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                  block.headers.forEach { h ->
                    Text(
                      text = h.uppercase(),
                      style = MaterialTheme.typography.labelSmall,
                      color = PureWhite,
                      modifier = Modifier.width(110.dp),
                    )
                  }
                }
                HorizontalDivider(color = HairlineStrong)
                block.rows.forEachIndexed { idx, row ->
                  Row(
                    modifier =
                      Modifier.background(
                          if (idx % 2 == 1) CarbonCard.copy(alpha = 0.45f) else Color.Transparent
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                  ) {
                    block.headers.indices.forEach { colIdx ->
                      Text(
                        text = formatInlineMarkdown(row.getOrElse(colIdx) { "" }),
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText,
                        modifier = Modifier.width(110.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          ProseBlock.Divider -> {
            HorizontalDivider(color = HairlineSubtle, modifier = Modifier.padding(vertical = 4.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun formatInlineMarkdown(input: String): AnnotatedString {
  return buildAnnotatedString {
    var i = 0
    while (i < input.length) {
      when {
        input.startsWith("**", i) -> {
          val end = input.indexOf("**", i + 2)
          if (end != -1) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = PureWhite)) {
              append(input.substring(i + 2, end))
            }
            i = end + 2
          } else {
            append(input[i])
            i++
          }
        }
        input[i] == '`' -> {
          val end = input.indexOf('`', i + 1)
          if (end != -1) {
            withStyle(
              SpanStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 13.sp,
                color = PureWhite,
                background = CarbonCard,
              )
            ) {
              append(" ${input.substring(i + 1, end)} ")
            }
            i = end + 1
          } else {
            append(input[i])
            i++
          }
        }
        input[i] == '*' -> {
          val end = input.indexOf('*', i + 1)
          if (end != -1) {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = SilverText)) {
              append(input.substring(i + 1, end))
            }
            i = end + 1
          } else {
            append(input[i])
            i++
          }
        }
        else -> {
          append(input[i])
          i++
        }
      }
    }
  }
}

@Composable
fun SyntaxCodeBlockCard(
  segment: MessageSegment.CodeBlock,
  onPreviewHtml: (language: String, code: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  var copied by remember { mutableStateOf(false) }

  LaunchedEffect(copied) {
    if (copied) {
      delay(1600)
      copied = false
    }
  }

  val codeLines = remember(segment.code) { segment.code.lines() }
  val highlightedCode = remember(segment.code, segment.language) { highlightSyntax(segment.code) }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = CodeSurface,
    border = BorderStroke(1.dp, HairlineStrong),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(CarbonBase)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = segment.language.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = PureWhite,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "• ${codeLines.size}L",
            style = MaterialTheme.typography.labelSmall,
            color = ZincDim,
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (segment.isPreviewableHtml) {
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                  .background(PureWhite)
                  .clickable { onPreviewHtml(segment.language, segment.code) }
                  .padding(horizontal = 10.dp, vertical = 5.dp)
                  .testTag("live_preview_button"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Preview HTML",
                tint = VoidBlack,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Preview",
                style = MaterialTheme.typography.labelMedium,
                color = VoidBlack,
              )
            }
          }

          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .background(CarbonCard)
                .border(1.dp, HairlineSubtle, RoundedCornerShape(8.dp))
                .clickable {
                  clipboard.setText(AnnotatedString(segment.code))
                  copied = true
                }
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .testTag("copy_code_button"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
              contentDescription = "Copy code",
              tint = if (copied) PureWhite else AshMuted,
              modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (copied) "Copied" else "Copy",
              style = MaterialTheme.typography.labelMedium,
              color = if (copied) PureWhite else AshMuted,
            )
          }
        }
      }

      Row(
        modifier =
          Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp)
      ) {
        Column(
          modifier = Modifier.padding(end = 12.dp),
          horizontalAlignment = Alignment.End,
        ) {
          codeLines.indices.forEach { idx ->
            Text(
              text = "${idx + 1}",
              style =
                MaterialTheme.typography.bodySmall.copy(
                  fontFamily = JetBrainsMonoFamily,
                  lineHeight = 20.sp,
                ),
              color = ZincDim,
            )
          }
        }

        SelectionContainer {
          Text(
            text = highlightedCode,
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                lineHeight = 20.sp,
              ),
          )
        }
      }
    }
  }
}

private val codeTokenRegex =
  Regex(
    "(//[^\\n]*|/\\*[\\s\\S]*?\\*/|\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|\\b(?:fun|val|var|class|object|interface|data|sealed|enum|return|if|else|when|for|while|import|package|suspend|async|await|function|const|let|export|default|def|from|true|false|null|public|private|override|style|script|html|head|body|div|span|button)\\b|\\b\\d+(?:\\.\\d+)?\\b)"
  )

private fun highlightSyntax(code: String): AnnotatedString {
  return buildAnnotatedString {
    var cursor = 0
    for (match in codeTokenRegex.findAll(code)) {
      if (match.range.first > cursor) {
        withStyle(SpanStyle(color = SilverText)) { append(code.substring(cursor, match.range.first)) }
      }
      val token = match.value
      when {
        token.startsWith("//") || token.startsWith("/*") ->
          withStyle(SpanStyle(color = ZincDim, fontStyle = FontStyle.Italic)) { append(token) }
        token.startsWith("\"") || token.startsWith("'") ->
          withStyle(SpanStyle(color = Color(0xFFD4D4D8))) { append(token) }
        token.first().isDigit() ->
          withStyle(SpanStyle(color = AshMuted)) { append(token) }
        token in setOf("true", "false", "null") ->
          withStyle(SpanStyle(color = PureWhite, fontWeight = FontWeight.Medium)) { append(token) }
        else ->
          withStyle(SpanStyle(color = PureWhite, fontWeight = FontWeight.SemiBold)) { append(token) }
      }
      cursor = match.range.last + 1
    }
    if (cursor < code.length) {
      withStyle(SpanStyle(color = SilverText)) { append(code.substring(cursor)) }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlLivePreviewDialog(
  language: String,
  rawCode: String,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  var reloadCounter by remember { mutableIntStateOf(0) }
  val wrappedHtml = remember(rawCode, language) { ResponseParser.wrapHtmlForPreview(rawCode, language) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(VoidBlack)
          .safeDrawingPadding()
          .padding(12.dp)
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(GlassCarbonElevated)
            .border(1.dp, HairlineStrong, RoundedCornerShape(18.dp))
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(CarbonBase)
              .padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            StatusPulseDot(color = PureWhite, isPulsing = false)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "HTML Preview",
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite,
              )
              Text(
                text = language.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = AshMuted,
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { reloadCounter++ },
              modifier = Modifier.testTag("preview_reload_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Reload preview",
                tint = PureWhite,
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("preview_close_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close preview",
                tint = AshMuted,
              )
            }
          }
        }

        AndroidView(
          factory = { context ->
            WebView(context).apply {
              webViewClient = WebViewClient()
              settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_NO_CACHE
                useWideViewPort = true
                loadWithOverviewMode = true
              }
              setBackgroundColor(android.graphics.Color.parseColor("#08080A"))
              loadDataWithBaseURL(null, wrappedHtml, "text/html", "UTF-8", null)
            }
          },
          update = { webView ->
            if (reloadCounter >= 0) {
              webView.loadDataWithBaseURL(null, wrappedHtml, "text/html", "UTF-8", null)
            }
          },
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}
