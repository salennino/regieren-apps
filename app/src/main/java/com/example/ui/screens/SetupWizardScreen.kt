package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AiModel
import com.example.data.model.AssistantMode
import com.example.data.model.ResponseStyle
import com.example.data.model.WorkerHealth
import com.example.data.remote.CloudflareWorkerClient
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StatusPulseDot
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

@Composable
fun SetupWizardScreen(
  initialUserName: String,
  initialMode: AssistantMode,
  initialStyle: ResponseStyle,
  initialModelId: String,
  availableModels: List<AiModel>,
  isModelsLoading: Boolean,
  modelsError: String?,
  workerHealth: WorkerHealth,
  onRescanModels: () -> Unit,
  onOpenModelSheet: () -> Unit,
  onCompleteSetup: (userName: String, mode: AssistantMode, style: ResponseStyle, modelId: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var currentStep by remember { mutableIntStateOf(0) }
  var userName by remember(initialUserName) { mutableStateOf(initialUserName) }
  var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
  var selectedStyle by remember(initialStyle) { mutableStateOf(initialStyle) }
  var selectedModelId by remember(initialModelId) { mutableStateOf(initialModelId) }

  LaunchedEffect(availableModels) {
    if (availableModels.isNotEmpty() && availableModels.none { it.id == selectedModelId }) {
      selectedModelId = CloudflareWorkerClient.pickDefaultLiveModel(availableModels)
    }
  }

  BackHandler(enabled = currentStep > 0) {
    currentStep -= 1
  }

  Column(
    modifier = modifier.fillMaxSize().widthIn(max = 700.dp).padding(horizontal = 20.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    // Top Brand Header + Progress Rail
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.ic_regieren_logo),
            contentDescription = "Regieren Logo",
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .border(1.dp, HairlineStrong, RoundedCornerShape(9.dp)),
          )
          Column {
            Text(
              text = "REGIEREN",
              style = MaterialTheme.typography.titleMedium,
              color = PureWhite,
            )
            Text(
              text = "INITIAL WORKSPACE SETUP",
              style = MaterialTheme.typography.labelSmall,
              color = ZincDim,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(7.dp))
                .background(CarbonCard)
                .border(1.dp, HairlineSubtle, RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Text(
              text = "0${currentStep + 1} / 03",
              style = MaterialTheme.typography.labelSmall,
              color = AshMuted,
            )
          }
          Surface(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .clickable {
                  onCompleteSetup(userName, selectedMode, selectedStyle, selectedModelId)
                }
                .testTag("setup_skip_button"),
            shape = RoundedCornerShape(8.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, HairlineSubtle),
          ) {
            Text(
              text = "Skip",
              style = MaterialTheme.typography.labelMedium,
              color = AshMuted,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        repeat(3) { stepIdx ->
          Box(
            modifier =
              Modifier.weight(1f)
                .height(3.dp)
                .clip(CircleShape)
                .background(if (stepIdx <= currentStep) PureWhite else HairlineSubtle)
          )
        }
      }
    }

    // Main Question Content
    AnimatedContent(
      targetState = currentStep,
      transitionSpec = {
        fadeIn(tween(220)) togetherWith fadeOut(tween(180))
      },
      modifier = Modifier.weight(1f).fillMaxWidth(),
      label = "setup_step_content",
    ) { step ->
      when (step) {
        0 ->
          IdentitySetupStep(
            userName = userName,
            onNameChange = { userName = it },
            availableModelsCount = availableModels.size,
            isModelsLoading = isModelsLoading,
            modelsError = modelsError,
            onRescanModels = onRescanModels,
            onOpenModelSheet = onOpenModelSheet,
            onNext = { currentStep = 1 },
          )
        1 ->
          WorkflowSetupStep(
            selectedMode = selectedMode,
            onSelectMode = { selectedMode = it },
          )
        else ->
          IntelligenceSetupStep(
            selectedStyle = selectedStyle,
            onSelectStyle = { selectedStyle = it },
            selectedModelId = selectedModelId,
            onSelectModel = { selectedModelId = it },
            availableModels = availableModels,
            isModelsLoading = isModelsLoading,
            modelsError = modelsError,
            onRescanModels = onRescanModels,
            onOpenModelSheet = onOpenModelSheet,
            workerHealth = workerHealth,
          )
      }
    }

    // Bottom Navigation Footer
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      HorizontalDivider(color = HairlineSubtle)
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (currentStep > 0) {
          Surface(
            modifier =
              Modifier.height(50.dp)
                .clip(RoundedCornerShape(12.dp))
                .minimumInteractiveComponentSize()
                .clickable { currentStep -= 1 }
                .testTag("setup_back_button"),
            shape = RoundedCornerShape(12.dp),
            color = CarbonCard,
            border = BorderStroke(1.dp, HairlineStrong),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Previous step",
                tint = PureWhite,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Back",
                style = MaterialTheme.typography.labelLarge,
                color = PureWhite,
              )
            }
          }
        }

        Surface(
          modifier =
            Modifier.weight(1f)
              .height(50.dp)
              .clip(RoundedCornerShape(12.dp))
              .minimumInteractiveComponentSize()
              .clickable {
                if (currentStep < 2) {
                  currentStep += 1
                } else {
                  onCompleteSetup(userName, selectedMode, selectedStyle, selectedModelId)
                }
              }
              .testTag(if (currentStep < 2) "setup_continue_button" else "setup_finish_button"),
          shape = RoundedCornerShape(12.dp),
          color = PureWhite,
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Text(
              text = if (currentStep < 2) "Continue" else "Enter Dashboard",
              style = MaterialTheme.typography.labelLarge,
              color = VoidBlack,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
              imageVector =
                if (currentStep < 2) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check,
              contentDescription = null,
              tint = VoidBlack,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdentitySetupStep(
  userName: String,
  onNameChange: (String) -> Unit,
  availableModelsCount: Int,
  isModelsLoading: Boolean,
  modelsError: String?,
  onRescanModels: () -> Unit,
  onOpenModelSheet: () -> Unit,
  onNext: () -> Unit,
) {
  val roleSuggestions = remember { listOf("Developer", "Engineer", "Designer", "Founder") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        accentColor = PureWhite,
        contentPadding = 20.dp,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.ic_regieren_logo),
              contentDescription = "Regieren Emblem",
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(64.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .border(1.dp, HairlineStrong, RoundedCornerShape(16.dp)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "TERX OFFICIAL",
                style = MaterialTheme.typography.labelSmall,
                color = ZincDim,
              )
              Text(
                text = "Welcome to Regieren.",
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite,
              )
            }
          }
          Text(
            text =
              "Before opening your workspace dashboard, let’s configure how Regieren addresses you, your primary mode, and your default reasoning style.",
            style = MaterialTheme.typography.bodyMedium,
            color = SilverText,
          )

          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                  if (availableModelsCount > 0) onOpenModelSheet() else onRescanModels()
                }
                .testTag("setup_live_models_banner"),
            shape = RoundedCornerShape(10.dp),
            color = CarbonBase,
            border = BorderStroke(1.dp, HairlineStrong),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                StatusPulseDot(
                  color = if (availableModelsCount > 0) PureWhite else AshMuted,
                  isPulsing = isModelsLoading,
                )
                Text(
                  text =
                    when {
                      isModelsLoading && availableModelsCount == 0 -> "Scanning worker AI models..."
                      availableModelsCount > 0 -> "$availableModelsCount live AI models ready"
                      modelsError != null -> "Scan failed • Tap to retry"
                      else -> "Tap to scan worker models"
                    },
                  style = MaterialTheme.typography.labelMedium,
                  color = if (availableModelsCount > 0) PureWhite else AshMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text =
                  when {
                    availableModelsCount > 0 -> "View All"
                    isModelsLoading -> "..."
                    else -> "Retry"
                  },
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite,
              )
            }
          }
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "QUESTION 01",
          style = MaterialTheme.typography.labelSmall,
          color = ZincDim,
        )
        Text(
          text = "What should Regieren call you?",
          style = MaterialTheme.typography.titleLarge,
          color = PureWhite,
        )
        Text(
          text = "Used to personalize your dashboard greeting and assistant context.",
          style = MaterialTheme.typography.bodySmall,
          color = AshMuted,
        )

        Spacer(modifier = Modifier.height(2.dp))

        OutlinedTextField(
          value = userName,
          onValueChange = onNameChange,
          placeholder = {
            Text(
              text = "Enter your name or handle (optional)",
              style = MaterialTheme.typography.bodyMedium,
              color = ZincDim,
            )
          },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = PureWhite,
              unfocusedBorderColor = HairlineStrong,
              focusedContainerColor = GlassCarbonElevated,
              unfocusedContainerColor = GlassCarbon,
              focusedTextColor = PureWhite,
              unfocusedTextColor = PureWhite,
              cursorColor = PureWhite,
            ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          keyboardActions = KeyboardActions(onNext = { onNext() }),
          modifier = Modifier.fillMaxWidth().testTag("setup_name_input"),
        )

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          roleSuggestions.forEach { preset ->
            val selected = userName.equals(preset, ignoreCase = true)
            Surface(
              modifier =
                Modifier.clip(RoundedCornerShape(9.dp))
                  .clickable { onNameChange(preset) },
              shape = RoundedCornerShape(9.dp),
              color = if (selected) PureWhite else CarbonCard,
              border = BorderStroke(1.dp, if (selected) PureWhite else HairlineSubtle),
            ) {
              Text(
                text = preset,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) VoidBlack else AshMuted,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun WorkflowSetupStep(
  selectedMode: AssistantMode,
  onSelectMode: (AssistantMode) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "QUESTION 02",
          style = MaterialTheme.typography.labelSmall,
          color = ZincDim,
        )
        Text(
          text = "What will you build or explore first?",
          style = MaterialTheme.typography.headlineSmall,
          color = PureWhite,
        )
        Text(
          text = "Select your starting dashboard mode. You can switch anytime at the top.",
          style = MaterialTheme.typography.bodySmall,
          color = AshMuted,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
    }

    item {
      SetupChoiceCard(
        index = "01",
        icon = Icons.Rounded.ChatBubbleOutline,
        title = "General Assistant (Chat)",
        description = "Fast technical Q&A, structured analysis, and multimodal photo input.",
        isSelected = selectedMode == AssistantMode.CHAT,
        onClick = { onSelectMode(AssistantMode.CHAT) },
        testTag = "setup_mode_chat",
      )
    }

    item {
      SetupChoiceCard(
        index = "02",
        icon = Icons.Rounded.Code,
        title = "Engineering & UI (Regieren Code)",
        description = "Step-by-step reasoning traces, clean syntax blocks, and Live HTML preview.",
        isSelected = selectedMode == AssistantMode.CODE,
        onClick = { onSelectMode(AssistantMode.CODE) },
        testTag = "setup_mode_code",
      )
    }

    item {
      SetupChoiceCard(
        index = "03",
        icon = Icons.Rounded.Image,
        title = "Visual Studio (Image Studio)",
        description = "Prompt-refined image synthesis across 5 aspect ratios with gallery export.",
        isSelected = selectedMode == AssistantMode.IMAGINE,
        onClick = { onSelectMode(AssistantMode.IMAGINE) },
        testTag = "setup_mode_imagine",
      )
    }
  }
}

@Composable
private fun IntelligenceSetupStep(
  selectedStyle: ResponseStyle,
  onSelectStyle: (ResponseStyle) -> Unit,
  selectedModelId: String,
  onSelectModel: (String) -> Unit,
  availableModels: List<AiModel>,
  isModelsLoading: Boolean,
  modelsError: String?,
  onRescanModels: () -> Unit,
  onOpenModelSheet: () -> Unit,
  workerHealth: WorkerHealth,
) {
  val topModels =
    remember(availableModels) {
      availableModels.filter { !it.id.contains(":batch") && !it.id.startsWith("~") }.take(6)
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "QUESTION 03",
          style = MaterialTheme.typography.labelSmall,
          color = ZincDim,
        )
        Text(
          text = "Choose your response style & engine",
          style = MaterialTheme.typography.headlineSmall,
          color = PureWhite,
        )
        Text(
          text = "Live models scanned directly from ${CloudflareWorkerClient.BASE_URL}.",
          style = MaterialTheme.typography.bodySmall,
          color = AshMuted,
        )
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ResponseStyle.entries.forEach { style ->
          val selected = style == selectedStyle
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .minimumInteractiveComponentSize()
                .clickable { onSelectStyle(style) }
                .testTag("setup_style_${style.name.lowercase()}"),
            shape = RoundedCornerShape(12.dp),
            color = if (selected) PureWhite else GlassCarbonElevated,
            border = BorderStroke(1.dp, if (selected) PureWhite else HairlineStrong),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = style.label,
                  style = MaterialTheme.typography.titleSmall,
                  color = if (selected) VoidBlack else PureWhite,
                )
                Text(
                  text = style.summary,
                  style = MaterialTheme.typography.bodySmall,
                  color = if (selected) VoidBlack.copy(alpha = 0.72f) else AshMuted,
                )
              }
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(6.dp))
                    .background(if (selected) VoidBlack else CarbonBase)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
              ) {
                Text(
                  text = "T ${style.defaultTemperature}",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) PureWhite else AshMuted,
                )
              }
            }
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text =
            if (availableModels.isNotEmpty()) "SCANNED MODELS (${availableModels.size})"
            else "WORKER MODELS",
          style = MaterialTheme.typography.labelSmall,
          color = ZincDim,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StatusPulseDot(
            color = if (workerHealth.isOnline) PureWhite else AshMuted,
            isPulsing = !workerHealth.isOnline || isModelsLoading,
          )
          Text(
            text =
              if (workerHealth.isOnline) "Worker Online • ${workerHealth.totalKeys} keys"
              else workerHealth.statusText,
            style = MaterialTheme.typography.labelSmall,
            color = AshMuted,
          )
        }
      }
    }

    item {
      if (topModels.isEmpty()) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          color = CarbonCard,
          border = BorderStroke(1.dp, HairlineSubtle),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (isModelsLoading) {
                CircularProgressIndicator(
                  color = PureWhite,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
              }
              Text(
                text =
                  when {
                    isModelsLoading -> "Scanning /api/models from worker..."
                    modelsError != null -> modelsError
                    else -> "No models loaded yet."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = SilverText,
              )
            }
            if (!isModelsLoading) {
              Spacer(modifier = Modifier.width(8.dp))
              Surface(
                modifier =
                  Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onRescanModels),
                shape = RoundedCornerShape(8.dp),
                color = PureWhite,
              ) {
                Text(
                  text = "Rescan",
                  style = MaterialTheme.typography.labelMedium,
                  color = VoidBlack,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
              }
            }
          }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          topModels.forEach { model ->
            val selected = model.id == selectedModelId
            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .minimumInteractiveComponentSize()
                  .clickable { onSelectModel(model.id) },
              shape = RoundedCornerShape(12.dp),
              color = if (selected) CarbonCard else GlassCarbon,
              border = BorderStroke(1.dp, if (selected) PureWhite else HairlineSubtle),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = model.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = model.id,
                    style = MaterialTheme.typography.labelSmall,
                    color = ZincDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (selected) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected model",
                    tint = PureWhite,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }

          if (availableModels.size > topModels.size) {
            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .minimumInteractiveComponentSize()
                  .clickable(onClick = onOpenModelSheet)
                  .testTag("setup_browse_all_models"),
              shape = RoundedCornerShape(12.dp),
              color = CarbonCard,
              border = BorderStroke(1.dp, HairlineStrong),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Browse all ${availableModels.size} scanned models",
                  style = MaterialTheme.typography.labelLarge,
                  color = PureWhite,
                )
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                  contentDescription = "Open full model selector",
                  tint = AshMuted,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SetupChoiceCard(
  index: String,
  icon: ImageVector,
  title: String,
  description: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(14.dp),
    color = if (isSelected) PureWhite else GlassCarbonElevated,
    border = BorderStroke(1.dp, if (isSelected) PureWhite else HairlineStrong),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier =
          Modifier.size(42.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (isSelected) VoidBlack else CarbonBase)
            .border(1.dp, if (isSelected) VoidBlack else HairlineSubtle, RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = PureWhite,
          modifier = Modifier.size(20.dp),
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isSelected) VoidBlack else PureWhite,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = index,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) VoidBlack.copy(alpha = 0.65f) else ZincDim,
          )
        }
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = if (isSelected) VoidBlack.copy(alpha = 0.78f) else AshMuted,
        )
      }
    }
  }
}
