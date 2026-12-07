package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AspectRatioOption
import com.example.data.model.AssistantMode
import com.example.data.model.ChatMessageUi
import com.example.ui.RegierenUiState
import com.example.ui.components.GlassSegmentedModeBar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MarkdownProseView
import com.example.ui.components.StatusPulseDot
import com.example.ui.components.SyntaxCodeBlockCard
import com.example.ui.components.ThinkingAccordionCard
import com.example.ui.theme.AlertMuted
import com.example.ui.theme.AshMuted
import com.example.ui.theme.CarbonBase
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.GlassCarbon
import com.example.ui.theme.GlassCarbonElevated
import com.example.ui.theme.HairlineStrong
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.ZincDim
import com.example.util.MessageSegment
import com.example.util.ResponseParser
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private data class StarterPrompt(val title: String, val subtitle: String, val prompt: String)

@Composable
fun WorkspaceScreen(
  uiState: RegierenUiState,
  onOpenDrawer: () -> Unit,
  onOpenToolsSheet: () -> Unit,
  onSelectMode: (AssistantMode) -> Unit,
  onOpenModelSheet: () -> Unit,
  onSelectModel: (String) -> Unit,
  onRescanModels: () -> Unit,
  onNewSession: () -> Unit,
  onUpdateComposer: (String) -> Unit,
  onAttachPhoto: (android.net.Uri) -> Unit,
  onClearAttachment: () -> Unit,
  onSend: () -> Unit,
  onStop: () -> Unit,
  onSelectAspectRatio: (AspectRatioOption) -> Unit,
  onToggleRefine: () -> Unit,
  onApplyStarter: (String) -> Unit,
  onPreviewHtml: (language: String, code: String) -> Unit,
  onSaveGeneratedImage: (String) -> Unit,
  onDismissError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri -> if (uri != null) onAttachPhoto(uri) },
    )

  LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()?.content?.length) {
    if (uiState.messages.isNotEmpty()) {
      if (uiState.isStreaming) {
        listState.scrollToItem(uiState.messages.lastIndex)
      } else {
        listState.animateScrollToItem(uiState.messages.lastIndex)
      }
    }
  }

  Column(
    modifier = modifier.fillMaxSize().widthIn(max = 780.dp).padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // ChatGPT-style Top Bar: Menu | Model Pill | New Chat
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Surface(
        modifier =
          Modifier.size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenDrawer)
            .testTag("open_sidebar_drawer_button"),
        shape = RoundedCornerShape(12.dp),
        color = GlassCarbonElevated,
        border = BorderStroke(1.dp, HairlineStrong),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Menu,
            contentDescription = "Open sidebar drawer",
            tint = PureWhite,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      Surface(
        modifier =
          Modifier.clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenModelSheet)
            .testTag("model_selector_chip"),
        shape = RoundedCornerShape(14.dp),
        color = GlassCarbonElevated,
        border = BorderStroke(1.dp, HairlineStrong),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StatusPulseDot(
            color = if (uiState.isStreaming || uiState.isGeneratingImage) PureWhite else AshMuted,
            isPulsing = uiState.isStreaming || uiState.isGeneratingImage,
          )
          val shortModel =
            when {
              uiState.activeMode == AssistantMode.IMAGINE -> "Image Studio"
              uiState.isModelsLoading && uiState.selectedModelId.isBlank() -> "Scanning models..."
              else -> uiState.selectedModelId.substringAfter("/").ifBlank { "Select Model" }
            }
          Text(
            text = shortModel,
            style = MaterialTheme.typography.labelLarge,
            color = PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 152.dp),
          )
          if (uiState.activeMode != AssistantMode.IMAGINE && uiState.models.isNotEmpty()) {
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .background(CarbonBase)
                  .border(1.dp, HairlineSubtle, RoundedCornerShape(6.dp))
                  .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
              Text(
                text = "${uiState.models.size}",
                style = MaterialTheme.typography.labelSmall,
                color = AshMuted,
              )
            }
          }
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Select model",
            tint = AshMuted,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Surface(
        modifier =
          Modifier.size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onNewSession)
            .testTag("new_session_button"),
        shape = RoundedCornerShape(12.dp),
        color = GlassCarbonElevated,
        border = BorderStroke(1.dp, HairlineStrong),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.EditNote,
            contentDescription = "New chat",
            tint = PureWhite,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    // Aligned Segmented Mode Bar (Chat | Code | Image)
    GlassSegmentedModeBar(
      selectedMode = uiState.activeMode,
      onSelectMode = onSelectMode,
    )

    HorizontalDivider(color = HairlineSubtle)

    AnimatedVisibility(visible = uiState.errorBanner != null) {
      uiState.errorBanner?.let { err ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          color = CarbonCard,
          border = BorderStroke(1.dp, AlertMuted.copy(alpha = 0.6f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = err,
              style = MaterialTheme.typography.bodySmall,
              color = AlertMuted,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismissError, modifier = Modifier.size(32.dp)) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss error",
                tint = AlertMuted,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      if (uiState.messages.isEmpty() && !uiState.isGeneratingImage) {
        EmptyWorkspaceHero(
          uiState = uiState,
          onSelectModel = onSelectModel,
          onOpenModelSheet = onOpenModelSheet,
          onRescanModels = onRescanModels,
          onApplyStarter = onApplyStarter,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(uiState.messages, key = { it.id }) { message ->
            MessageGlassCard(
              message = message,
              userLabel = uiState.userName,
              onPreviewHtml = onPreviewHtml,
              onSaveGeneratedImage = onSaveGeneratedImage,
            )
          }
          if (uiState.isGeneratingImage) {
            item(key = "image_generating_indicator") {
              LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = PureWhite,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  CircularProgressIndicator(
                    color = PureWhite,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                  )
                  Column {
                    Text(
                      text = "Generating image...",
                      style = MaterialTheme.typography.titleSmall,
                      color = PureWhite,
                    )
                    Text(
                      text = "Aspect ratio ${uiState.selectedAspectRatio.apiValue}",
                      style = MaterialTheme.typography.labelSmall,
                      color = AshMuted,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Bottom ChatGPT-style Composer Dock
    Column(
      modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (uiState.activeMode == AssistantMode.IMAGINE) {
        ImagineControlsRow(
          selectedRatio = uiState.selectedAspectRatio,
          refineEnabled = uiState.refineImagePrompt,
          onSelectRatio = onSelectAspectRatio,
          onToggleRefine = onToggleRefine,
        )
      } else if (uiState.pendingAttachmentPath != null) {
        AttachmentPreviewChip(
          localPath = uiState.pendingAttachmentPath,
          onRemove = onClearAttachment,
        )
      }

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = GlassCarbonElevated,
        border = BorderStroke(1.dp, HairlineStrong),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          // ChatGPT-style '+' Tools Drawer Trigger
          IconButton(
            onClick = onOpenToolsSheet,
            modifier = Modifier.size(46.dp).testTag("open_tools_sheet_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Open tools drawer",
              tint = PureWhite,
            )
          }

          if (uiState.activeMode != AssistantMode.IMAGINE) {
            IconButton(
              onClick = {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              modifier = Modifier.size(46.dp).testTag("attach_photo_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AddPhotoAlternate,
                contentDescription = "Attach photo for vision",
                tint = if (uiState.pendingAttachmentPath != null) PureWhite else AshMuted,
              )
            }
          }

          val placeholderText =
            when (uiState.activeMode) {
              AssistantMode.CHAT -> "Message Regieren..."
              AssistantMode.CODE -> "Ask Regieren Code..."
              AssistantMode.IMAGINE -> "Describe image to generate..."
            }

          OutlinedTextField(
            value = uiState.composerText,
            onValueChange = onUpdateComposer,
            placeholder = {
              Text(
                text = placeholderText,
                style = MaterialTheme.typography.bodyMedium,
                color = ZincDim,
              )
            },
            maxLines = 4,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedTextColor = PureWhite,
                unfocusedTextColor = PureWhite,
                cursorColor = PureWhite,
              ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.weight(1f).testTag("composer_input"),
          )

          Spacer(modifier = Modifier.width(4.dp))

          val isBusy = uiState.isStreaming || uiState.isGeneratingImage
          val canSend = uiState.composerText.isNotBlank() || uiState.pendingAttachmentPath != null
          Box(
            modifier =
              Modifier.size(46.dp)
                .clip(CircleShape)
                .background(
                  when {
                    isBusy -> CarbonCard
                    canSend -> PureWhite
                    else -> CarbonBase
                  }
                )
                .border(
                  1.dp,
                  if (isBusy || canSend) PureWhite else HairlineSubtle,
                  CircleShape,
                )
                .clickable(enabled = isBusy || canSend) {
                  if (isBusy) onStop() else onSend()
                }
                .testTag(if (isBusy) "stop_generation_button" else "send_prompt_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isBusy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
              contentDescription = if (isBusy) "Stop generation" else "Send prompt",
              tint =
                when {
                  isBusy -> PureWhite
                  canSend -> VoidBlack
                  else -> ZincDim
                },
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun EmptyWorkspaceHero(
  uiState: RegierenUiState,
  onSelectModel: (String) -> Unit,
  onOpenModelSheet: () -> Unit,
  onRescanModels: () -> Unit,
  onApplyStarter: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val mode = uiState.activeMode
  val userName = uiState.userName
  val styleLabel = uiState.responseStyle.label
  val featuredModels =
    remember(uiState.models) {
      uiState.models.filter { !it.id.contains(":batch") && !it.id.startsWith("~") }.take(10)
    }
  val starters =
    remember(mode) {
      when (mode) {
        AssistantMode.CHAT ->
          listOf(
            StarterPrompt(
              "System Architecture",
              "Engineering",
              "Compare local-first Room persistence against cloud-synced mobile architectures.",
            ),
            StarterPrompt(
              "API Retry Strategy",
              "Networking",
              "Design an exponential backoff and request cancellation strategy for mobile clients.",
            ),
            StarterPrompt(
              "SSE Streaming",
              "Protocol",
              "Explain how Server-Sent Events handle incremental token delivery over HTTP.",
            ),
            StarterPrompt(
              "Thermal Diagnostics",
              "Performance",
              "Outline safe diagnostic methods for monitoring SoC thermal throttling and frame pacing.",
            ),
          )
        AssistantMode.CODE ->
          listOf(
            StarterPrompt(
              "HTML System Monitor",
              "Live Preview",
              "Create a single-file monochrome black and white HTML/CSS/JS system telemetry dashboard with CPU/memory meters and interactive controls.",
            ),
            StarterPrompt(
              "Minimal Clock Widget",
              "Live Preview",
              "Build a clean Swiss-grid black and white HTML/CSS/JS digital clock and stopwatch web widget.",
            ),
            StarterPrompt(
              "Kotlin SSE Client",
              "Production",
              "Write a Kotlin coroutine Flow wrapper for OkHttp that parses OpenAI-format SSE streams cleanly.",
            ),
            StarterPrompt(
              "Compose Optimization",
              "UI Tuning",
              "Explain how to prevent unnecessary recompositions in Jetpack Compose LazyColumn feeds.",
            ),
          )
        AssistantMode.IMAGINE ->
          listOf(
            StarterPrompt(
              "Architectural Glass",
              "Monochrome",
              "Minimalist black and white architectural photograph of frosted glass panels and concrete geometry, dramatic studio contrast",
            ),
            StarterPrompt(
              "Industrial Desk",
              "Editorial",
              "Monochrome black and white overhead shot of a clean aluminum laptop, mechanical keyboard, and matte black desk",
            ),
            StarterPrompt(
              "Geometric Relief",
              "Sculpture",
              "Stark black and white 3D matte architectural cube relief with crisp directional studio lighting",
            ),
            StarterPrompt(
              "Urban Geometry",
              "Brutalist",
              "High-contrast black and white architectural photography of a modern glass skyscraper facade",
            ),
          )
      }
    }

  LazyColumn(
    modifier = modifier,
    contentPadding = PaddingValues(vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_regieren_logo),
          contentDescription = "Regieren",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(58.dp)
              .clip(RoundedCornerShape(14.dp))
              .border(1.dp, HairlineStrong, RoundedCornerShape(14.dp)),
        )
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .background(CarbonCard)
              .border(1.dp, HairlineSubtle, RoundedCornerShape(6.dp))
              .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
          Text(
            text = "REGIEREN • ${mode.subtitle.uppercase()} • ${styleLabel.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = AshMuted,
          )
        }
        val cleanName = userName.trim()
        Text(
          text =
            when (mode) {
              AssistantMode.CHAT ->
                if (cleanName.isNotEmpty()) "How can I help, $cleanName?" else "How can I help today?"
              AssistantMode.CODE -> "Regieren Code"
              AssistantMode.IMAGINE -> "Image Studio"
            },
          style = MaterialTheme.typography.displaySmall,
          color = PureWhite,
          textAlign = TextAlign.Center,
        )
        Text(
          text =
            when (mode) {
              AssistantMode.CHAT ->
                "Structured responses, reasoning traces, and multimodal photo input."
              AssistantMode.CODE ->
                "Step-by-step engineering, syntax highlighting, and live HTML preview."
              AssistantMode.IMAGINE ->
                "Generate monochrome or full-color renders across 5 aspect ratios."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = AshMuted,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 12.dp),
        )
      }
    }

    if (mode != AssistantMode.IMAGINE) {
      item(key = "live_models_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            StatusPulseDot(
              color = if (uiState.models.isNotEmpty()) PureWhite else AshMuted,
              isPulsing = uiState.isModelsLoading,
            )
            Text(
              text =
                when {
                  uiState.models.isNotEmpty() -> "AVAILABLE AI MODELS (${uiState.models.size})"
                  uiState.isModelsLoading -> "SCANNING AI MODELS..."
                  else -> "WORKER AI MODELS"
                },
              style = MaterialTheme.typography.labelSmall,
              color = ZincDim,
            )
          }

          if (uiState.models.isNotEmpty()) {
            Text(
              text = "All ${uiState.models.size}",
              style = MaterialTheme.typography.labelMedium,
              color = PureWhite,
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .clickable(onClick = onOpenModelSheet)
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("dashboard_view_all_models"),
            )
          }
        }
      }

      item(key = "live_models_strip") {
        if (featuredModels.isEmpty()) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = CarbonCard,
            border = BorderStroke(1.dp, HairlineSubtle),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (uiState.isModelsLoading) {
                  CircularProgressIndicator(
                    color = PureWhite,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                  )
                }
                Text(
                  text =
                    when {
                      uiState.isModelsLoading -> "Scanning /api/models from worker..."
                      uiState.modelsError != null -> uiState.modelsError
                      else -> "No models loaded yet."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = SilverText,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (!uiState.isModelsLoading) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                  modifier =
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onRescanModels),
                  shape = RoundedCornerShape(8.dp),
                  color = PureWhite,
                ) {
                  Text(
                    text = "Scan",
                    style = MaterialTheme.typography.labelMedium,
                    color = VoidBlack,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                  )
                }
              }
            }
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            featuredModels.forEach { model ->
              val isSelected = model.id == uiState.selectedModelId
              val hasGroq = model.providers.any { it.equals("groq", ignoreCase = true) }
              Surface(
                modifier =
                  Modifier.widthIn(min = 136.dp, max = 210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectModel(model.id) }
                    .testTag("dashboard_model_chip_${model.id}"),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) PureWhite else GlassCarbonElevated,
                border = BorderStroke(1.dp, if (isSelected) PureWhite else HairlineStrong),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = model.name,
                      style = MaterialTheme.typography.labelLarge,
                      color = if (isSelected) VoidBlack else PureWhite,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    if (hasGroq) {
                      Box(
                        modifier =
                          Modifier.clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) VoidBlack else PureWhite)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                      ) {
                        Text(
                          text = "Groq",
                          style = MaterialTheme.typography.labelSmall,
                          color = if (isSelected) PureWhite else VoidBlack,
                        )
                      }
                    }
                  }
                  Text(
                    text = model.id,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) VoidBlack.copy(alpha = 0.72f) else ZincDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }

    item(key = "starter_prompts_header") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "STARTER PROMPTS",
          style = MaterialTheme.typography.labelSmall,
          color = ZincDim,
        )
        HorizontalDivider(color = HairlineSubtle, modifier = Modifier.weight(1f))
      }
    }

    items(starters.chunked(2).withIndex().toList(), key = { it.index }) { (rowIdx, rowItems) ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowItems.forEachIndexed { colIdx, starter ->
          val indexNumber = (rowIdx * 2 + colIdx + 1).toString().padStart(2, '0')
          LiquidGlassCard(
            modifier = Modifier.weight(1f).height(114.dp).testTag("starter_card_${starter.title}"),
            onClick = { onApplyStarter(starter.prompt) },
            contentPadding = 12.dp,
          ) {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = starter.subtitle.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  color = AshMuted,
                  maxLines = 1,
                )
                Text(
                  text = indexNumber,
                  style = MaterialTheme.typography.labelSmall,
                  color = ZincDim,
                )
              }
              Text(
                text = starter.title,
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = starter.prompt,
                style = MaterialTheme.typography.bodySmall,
                color = ZincDim,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ImagineControlsRow(
  selectedRatio: AspectRatioOption,
  refineEnabled: Boolean,
  onSelectRatio: (AspectRatioOption) -> Unit,
  onToggleRefine: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AspectRatioOption.entries.forEach { ratio ->
      val selected = ratio == selectedRatio
      Surface(
        modifier =
          Modifier.height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onSelectRatio(ratio) }
            .testTag("ratio_chip_${ratio.apiValue}"),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) PureWhite else GlassCarbon,
        border = BorderStroke(1.dp, if (selected) PureWhite else HairlineSubtle),
      ) {
        Box(
          modifier = Modifier.padding(horizontal = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = ratio.displayLabel,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) VoidBlack else AshMuted,
          )
        }
      }
    }

    Surface(
      modifier =
        Modifier.height(34.dp)
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onToggleRefine)
          .testTag("refine_toggle_chip"),
      shape = RoundedCornerShape(10.dp),
      color = if (refineEnabled) PureWhite else GlassCarbon,
      border = BorderStroke(1.dp, if (refineEnabled) PureWhite else HairlineSubtle),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Tune,
          contentDescription = "Toggle prompt refine",
          tint = if (refineEnabled) VoidBlack else AshMuted,
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "Refine",
          style = MaterialTheme.typography.labelMedium,
          color = if (refineEnabled) VoidBlack else AshMuted,
        )
      }
    }
  }
}

@Composable
private fun AttachmentPreviewChip(localPath: String, onRemove: () -> Unit) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = GlassCarbonElevated,
    border = BorderStroke(1.dp, HairlineStrong),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AsyncImage(
        model = File(localPath),
        contentDescription = "Attached photo preview",
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Image attached",
          style = MaterialTheme.typography.titleSmall,
          color = PureWhite,
        )
        Text(
          text = "Multimodal input enabled",
          style = MaterialTheme.typography.labelSmall,
          color = AshMuted,
        )
      }
      IconButton(onClick = onRemove, modifier = Modifier.testTag("remove_attachment_button")) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Remove attached photo",
          tint = AshMuted,
        )
      }
    }
  }
}

@Composable
private fun MessageGlassCard(
  message: ChatMessageUi,
  userLabel: String,
  onPreviewHtml: (language: String, code: String) -> Unit,
  onSaveGeneratedImage: (String) -> Unit,
) {
  val isUser = message.role == "user"
  val clipboard = LocalClipboardManager.current
  var copiedAll by remember { mutableStateOf(false) }

  LaunchedEffect(copiedAll) {
    if (copiedAll) {
      delay(1600)
      copiedAll = false
    }
  }

  val parsed =
    remember(message.content, message.thinkingTrace) {
      ResponseParser.parse(message.content, message.thinkingTrace)
    }

  val timeLabel =
    remember(message.timestamp) {
      SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    }

  val accent =
    when {
      message.isError -> AlertMuted
      isUser -> PureWhite
      else -> null
    }

  LiquidGlassCard(
    modifier = Modifier.fillMaxWidth(),
    elevated = !isUser,
    accentColor = accent,
    contentPadding = 15.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          if (!isUser) {
            Image(
              painter = painterResource(id = R.drawable.ic_regieren_logo),
              contentDescription = "Regieren",
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(20.dp)
                  .clip(RoundedCornerShape(5.dp))
                  .border(0.75.dp, HairlineStrong, RoundedCornerShape(5.dp)),
            )
            Spacer(modifier = Modifier.width(6.dp))
          }
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(5.dp))
                .background(if (isUser) PureWhite else CarbonBase)
                .border(1.dp, if (isUser) PureWhite else HairlineStrong, RoundedCornerShape(5.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp)
          ) {
            val senderLabel =
              if (isUser) userLabel.trim().uppercase().take(16).ifBlank { "USER" } else "REGIEREN"
            Text(
              text = senderLabel,
              style = MaterialTheme.typography.labelSmall,
              color =
                when {
                  message.isError -> AlertMuted
                  isUser -> VoidBlack
                  else -> PureWhite
                },
            )
          }
          if (!isUser && message.modelId.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = message.modelId.substringAfter("/"),
              style = MaterialTheme.typography.labelSmall,
              color = ZincDim,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (message.isStreaming) {
            StatusPulseDot(color = PureWhite, isPulsing = true)
          } else {
            Text(
              text = timeLabel,
              style = MaterialTheme.typography.labelSmall,
              color = ZincDim,
            )
          }
        }
      }

      if (message.attachmentPath != null) {
        AsyncImage(
          model = File(message.attachmentPath),
          contentDescription = "User uploaded image",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.fillMaxWidth()
              .height(190.dp)
              .clip(RoundedCornerShape(10.dp))
              .border(1.dp, HairlineStrong, RoundedCornerShape(10.dp)),
        )
      }

      if (message.generatedImagePath != null) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          AsyncImage(
            model = File(message.generatedImagePath),
            contentDescription = "Generated artwork",
            contentScale = ContentScale.Fit,
            modifier =
              Modifier.fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, HairlineStrong, RoundedCornerShape(12.dp)),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = message.content,
              style = MaterialTheme.typography.labelMedium,
              color = AshMuted,
            )
            Surface(
              modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                  .clickable { onSaveGeneratedImage(message.generatedImagePath) }
                  .testTag("save_generated_image_button"),
              shape = RoundedCornerShape(8.dp),
              color = PureWhite,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Download,
                  contentDescription = "Save image to gallery",
                  tint = VoidBlack,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Save",
                  style = MaterialTheme.typography.labelMedium,
                  color = VoidBlack,
                )
              }
            }
          }
        }
      } else {
        if (!isUser && parsed.thinkingTrace.isNotBlank()) {
          ThinkingAccordionCard(
            thinkingTrace = parsed.thinkingTrace,
            isStreaming = message.isStreaming,
            isThinkingOpen = parsed.isThinkingOpen,
          )
        }

        if (message.isError) {
          Text(
            text = message.content,
            style = MaterialTheme.typography.bodyMedium,
            color = AlertMuted,
          )
        } else if (isUser) {
          Text(
            text = message.content,
            style = MaterialTheme.typography.bodyLarge,
            color = PureWhite,
          )
        } else {
          if (parsed.segments.isEmpty() && message.isStreaming && parsed.thinkingTrace.isBlank()) {
            Text(
              text = "Generating response...",
              style = MaterialTheme.typography.bodyMedium,
              color = AshMuted,
            )
          } else {
            parsed.segments.forEach { segment ->
              when (segment) {
                is MessageSegment.Prose -> MarkdownProseView(text = segment.text)
                is MessageSegment.CodeBlock ->
                  SyntaxCodeBlockCard(
                    segment = segment,
                    onPreviewHtml = onPreviewHtml,
                  )
              }
            }
          }

          if (!message.isStreaming && message.content.isNotBlank()) {
            HorizontalDivider(color = HairlineSubtle)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
            ) {
              Row(
                modifier =
                  Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable {
                      clipboard.setText(AnnotatedString(message.content))
                      copiedAll = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = if (copiedAll) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                  contentDescription = "Copy full response",
                  tint = if (copiedAll) PureWhite else ZincDim,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = if (copiedAll) "Copied" else "Copy response",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (copiedAll) PureWhite else ZincDim,
                )
              }
            }
          }
        }
      }
    }
  }
}
