package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiModel
import com.example.data.model.ScannedKeyStats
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectorSheet(
  models: List<AiModel>,
  selectedModelId: String,
  scannedImageCount: Int,
  scannedKeysStats: ScannedKeyStats?,
  isLiveCatalogLoaded: Boolean,
  isLoading: Boolean,
  errorMessage: String?,
  onSelectModel: (String) -> Unit,
  onRefresh: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }
  var activeProviderFilter by remember { mutableStateOf("All") }

  val providerChips =
    remember {
      listOf("All", "Openrouter", "Groq", "Anthropic", "Google", "Openai", "Deepseek", "Qwen", "Free", "Vision")
    }

  val filteredModels =
    remember(models, query, activeProviderFilter) {
      val q = query.trim().lowercase()
      models.filter { model ->
        val matchesProvider =
          when (activeProviderFilter) {
            "All" -> true
            "Vision" -> model.supportsVision
            "Free" -> model.id.contains(":free", ignoreCase = true)
            "Groq" ->
              model.provider.equals("Groq", ignoreCase = true) ||
                model.providers.any { it.equals("groq", ignoreCase = true) } ||
                model.name.contains("Groq", ignoreCase = true)
            "Openrouter" ->
              model.provider.equals("OpenRouter", ignoreCase = true) ||
                model.providers.any { it.equals("openrouter", ignoreCase = true) }
            else ->
              model.provider.equals(activeProviderFilter, ignoreCase = true) ||
                model.id.lowercase().startsWith("${activeProviderFilter.lowercase()}/")
          }
        val matchesQuery =
          q.isEmpty() ||
            model.name.lowercase().contains(q) ||
            model.id.lowercase().contains(q) ||
            model.provider.lowercase().contains(q) ||
            model.providers.any { it.lowercase().contains(q) }
        matchesProvider && matchesQuery
      }.distinctBy { it.id }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CarbonBase,
    contentColor = PureWhite,
    dragHandle = null,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = "Model Selection",
            style = MaterialTheme.typography.titleLarge,
            color = PureWhite,
          )
          val scanSubtitle =
            when {
              isLoading && models.isEmpty() -> "Scanning all API keys on worker..."
              isLiveCatalogLoaded -> {
                val statsPart =
                  scannedKeysStats?.let { st ->
                    " • OR ${st.openrouterSucceeded}/${st.openrouterConfigured} • Groq ${st.groqSucceeded}/${st.groqConfigured}"
                  }.orEmpty()
                val imgPart = if (scannedImageCount > 0) " • $scannedImageCount img" else ""
                "${models.size} scanned$imgPart$statsPart"
              }
              else -> "No live catalog loaded yet • Tap refresh to scan"
            }
          Text(
            text = scanSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AshMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("models_refresh_button"),
          ) {
            if (isLoading) {
              CircularProgressIndicator(
                color = PureWhite,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Refresh models",
                tint = PureWhite,
              )
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close model selector",
              tint = AshMuted,
            )
          }
        }
      }

      if (isLoading) {
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
          color = PureWhite,
          trackColor = CarbonCard,
          modifier = Modifier.fillMaxWidth().height(2.dp),
        )
      }

      if (errorMessage != null) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          color = CarbonCard,
          border = BorderStroke(1.dp, AlertMuted.copy(alpha = 0.5f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = AlertMuted,
              modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Retry",
              style = MaterialTheme.typography.labelLarge,
              color = PureWhite,
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .clickable(onClick = onRefresh)
                  .padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search scanned worker models...", color = ZincDim) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search models",
            tint = AshMuted,
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PureWhite.copy(alpha = 0.65f),
            unfocusedBorderColor = HairlineStrong,
            focusedContainerColor = GlassCarbon,
            unfocusedContainerColor = GlassCarbon,
            focusedTextColor = PureWhite,
            unfocusedTextColor = PureWhite,
          ),
        modifier = Modifier.fillMaxWidth().testTag("model_search_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        providerChips.forEach { chip ->
          val selected = chip == activeProviderFilter
          Surface(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp)).clickable { activeProviderFilter = chip },
            shape = RoundedCornerShape(8.dp),
            color = if (selected) PureWhite else CarbonCard,
            border = BorderStroke(1.dp, if (selected) PureWhite else HairlineSubtle),
          ) {
            Text(
              text = chip,
              style = MaterialTheme.typography.labelMedium,
              color = if (selected) VoidBlack else AshMuted,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 390.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (filteredModels.isEmpty()) {
          item(key = "models_empty_state") {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              color = CarbonCard,
              border = BorderStroke(1.dp, HairlineSubtle),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (isLoading && models.isEmpty()) {
                  CircularProgressIndicator(
                    color = PureWhite,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp),
                  )
                  Text(
                    text = "Scanning /api/models from worker...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverText,
                  )
                } else {
                  Text(
                    text =
                      if (models.isEmpty()) "No models loaded from worker API."
                      else "No scanned models match your filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverText,
                  )
                  Surface(
                    modifier =
                      Modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = onRefresh),
                    shape = RoundedCornerShape(9.dp),
                    color = PureWhite,
                  ) {
                    Text(
                      text = "Scan Worker Models",
                      style = MaterialTheme.typography.labelLarge,
                      color = VoidBlack,
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                  }
                }
              }
            }
          }
        }

        items(filteredModels, key = { it.id }) { model ->
          val isSelected = model.id == selectedModelId
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectModel(model.id) }
                .testTag("model_row_${model.id}"),
            shape = RoundedCornerShape(12.dp),
            color = if (isSelected) CarbonCard else GlassCarbonElevated,
            border =
              BorderStroke(
                1.dp,
                if (isSelected) PureWhite.copy(alpha = 0.75f) else HairlineSubtle,
              ),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = model.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  val hasGroqRoute = model.providers.any { it.equals("groq", ignoreCase = true) }
                  if (hasGroqRoute) {
                    Box(
                      modifier =
                        Modifier.clip(RoundedCornerShape(6.dp))
                          .background(PureWhite)
                          .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                      Text(
                        text = "Groq",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoidBlack,
                      )
                    }
                  }
                  if (model.supportsVision) {
                    Box(
                      modifier =
                        Modifier.clip(RoundedCornerShape(6.dp))
                          .background(CarbonBase)
                          .border(1.dp, HairlineStrong, RoundedCornerShape(6.dp))
                          .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                          imageVector = Icons.Rounded.Image,
                          contentDescription = "Supports vision",
                          tint = SilverText,
                          modifier = Modifier.size(11.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                          text = "Vision",
                          style = MaterialTheme.typography.labelSmall,
                          color = SilverText,
                        )
                      }
                    }
                  }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = buildString {
                    append(model.id)
                    model.contextLength?.let { ctx -> append(" • ${ctx / 1000}K ctx") }
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = AshMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = "Selected model",
                  tint = PureWhite,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
