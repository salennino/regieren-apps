package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AssistantMode
import com.example.data.model.SessionSummary
import com.example.data.remote.CloudflareWorkerClient
import com.example.ui.ActiveToolSheet
import com.example.ui.RegierenUiState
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
import java.util.Calendar
import java.util.Locale

@Composable
fun RegierenSidebarDrawerContent(
  uiState: RegierenUiState,
  onNewChat: () -> Unit,
  onSelectMode: (AssistantMode) -> Unit,
  onOpenToolSheet: (ActiveToolSheet) -> Unit,
  onReopenSetup: () -> Unit,
  onOpenSession: (String) -> Unit,
  onDeleteSession: (String) -> Unit,
  onClearAllHistory: () -> Unit,
  onCloseDrawer: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var showClearConfirm by remember { mutableStateOf(false) }

  val filteredSessions =
    remember(uiState.sessions, searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) uiState.sessions
      else
        uiState.sessions.filter {
          it.title.lowercase().contains(q) ||
            it.previewSnippet.lowercase().contains(q) ||
            it.modelId.lowercase().contains(q)
        }
    }

  val groupedSessions =
    remember(filteredSessions) {
      val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
      val todayStart = cal.timeInMillis
      val yesterdayStart = todayStart - 24L * 60L * 60L * 1000L
      buildList {
        val today = filteredSessions.filter { it.updatedAt >= todayStart }
        val yesterday = filteredSessions.filter { it.updatedAt in yesterdayStart until todayStart }
        val earlier = filteredSessions.filter { it.updatedAt < yesterdayStart }
        if (today.isNotEmpty()) add("Today" to today)
        if (yesterday.isNotEmpty()) add("Yesterday" to yesterday)
        if (earlier.isNotEmpty()) add("Earlier" to earlier)
      }
    }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      containerColor = CarbonBase,
      titleContentColor = PureWhite,
      textContentColor = AshMuted,
      title = { Text("Clear all conversations?") },
      text = { Text("This deletes all saved chats and code snippets from this device.") },
      confirmButton = {
        TextButton(
          onClick = {
            showClearConfirm = false
            onClearAllHistory()
          }
        ) {
          Text("Clear All", color = AlertMuted)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel", color = AshMuted) }
      },
    )
  }

  Column(
    modifier =
      Modifier.fillMaxHeight()
        .width(310.dp)
        .background(VoidBlack)
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 14.dp, vertical = 12.dp)
  ) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
          painter = painterResource(id = R.drawable.ic_regieren_logo),
          contentDescription = "Regieren",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(34.dp)
              .clip(RoundedCornerShape(9.dp))
              .border(1.dp, HairlineStrong, RoundedCornerShape(9.dp)),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = "Regieren",
            style = MaterialTheme.typography.titleLarge,
            color = PureWhite,
          )
          val profileSub =
            uiState.userName.takeIf { it.isNotBlank() }?.let { "$it • ${uiState.responseStyle.label}" }
              ?: "${uiState.responseStyle.label} Profile"
          Text(
            text = profileSub,
            style = MaterialTheme.typography.labelSmall,
            color = ZincDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(onClick = onCloseDrawer, modifier = Modifier.size(40.dp)) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Close sidebar",
          tint = AshMuted,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // New Chat Primary Action
    Surface(
      modifier =
        Modifier.fillMaxWidth()
          .height(44.dp)
          .clip(RoundedCornerShape(10.dp))
          .clickable {
            onNewChat()
            onCloseDrawer()
          }
          .testTag("drawer_new_chat_button"),
      shape = RoundedCornerShape(10.dp),
      color = PureWhite,
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = "New Chat",
          tint = VoidBlack,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "New Chat",
          style = MaterialTheme.typography.labelLarge,
          color = VoidBlack,
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      placeholder = { Text("Search chats...", color = ZincDim, style = MaterialTheme.typography.bodySmall) },
      leadingIcon = {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = "Search history",
          tint = AshMuted,
          modifier = Modifier.size(18.dp),
        )
      },
      singleLine = true,
      shape = RoundedCornerShape(10.dp),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = HairlineStrong,
          unfocusedBorderColor = HairlineSubtle,
          focusedContainerColor = CarbonBase,
          unfocusedContainerColor = CarbonBase,
          focusedTextColor = PureWhite,
          unfocusedTextColor = PureWhite,
        ),
      modifier = Modifier.fillMaxWidth().testTag("drawer_search_input"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      item {
        Text(
          text = "TOOLS",
          style = MaterialTheme.typography.labelSmall,
          color = ZincDim,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        )
      }

      item {
        DrawerToolItem(
          icon = Icons.Rounded.ChatBubbleOutline,
          title = "Chat",
          badge = if (uiState.activeMode == AssistantMode.CHAT) "Active" else null,
          isSelected = uiState.activeMode == AssistantMode.CHAT,
          onClick = {
            onSelectMode(AssistantMode.CHAT)
            onCloseDrawer()
          },
          tag = "drawer_tool_chat",
        )
      }
      item {
        DrawerToolItem(
          icon = Icons.Rounded.Code,
          title = "Regieren Code",
          badge = if (uiState.activeMode == AssistantMode.CODE) "Active" else "Preview",
          isSelected = uiState.activeMode == AssistantMode.CODE,
          onClick = {
            onSelectMode(AssistantMode.CODE)
            onCloseDrawer()
          },
          tag = "drawer_tool_code",
        )
      }
      item {
        DrawerToolItem(
          icon = Icons.Rounded.Image,
          title = "Image Studio",
          badge = if (uiState.activeMode == AssistantMode.IMAGINE) "Active" else null,
          isSelected = uiState.activeMode == AssistantMode.IMAGINE,
          onClick = {
            onSelectMode(AssistantMode.IMAGINE)
            onCloseDrawer()
          },
          tag = "drawer_tool_image",
        )
      }
      item {
        DrawerToolItem(
          icon = Icons.Rounded.Tune,
          title = "Model Parameters",
          badge = String.format(Locale.US, "%.1f", uiState.temperature),
          isSelected = false,
          onClick = {
            onCloseDrawer()
            onOpenToolSheet(ActiveToolSheet.PARAMETERS)
          },
          tag = "drawer_tool_params",
        )
      }
      item {
        val health = uiState.workerHealth
        DrawerToolItem(
          icon = Icons.Rounded.Hub,
          title = "Worker & API Keys",
          badge = if (health.isOnline) "${health.totalKeys} keys" else "Offline",
          isSelected = false,
          onClick = {
            onCloseDrawer()
            onOpenToolSheet(ActiveToolSheet.WORKER_STATUS)
          },
          tag = "drawer_tool_worker",
        )
      }
      item {
        DrawerToolItem(
          icon = Icons.Rounded.Info,
          title = "TerX Official",
          badge = null,
          isSelected = false,
          onClick = {
            onCloseDrawer()
            onOpenToolSheet(ActiveToolSheet.TERX_ABOUT)
          },
          tag = "drawer_tool_terx",
        )
      }
      item {
        DrawerToolItem(
          icon = Icons.Rounded.Tune,
          title = "Workspace Setup",
          badge = "Wizard",
          isSelected = false,
          onClick = {
            onCloseDrawer()
            onReopenSetup()
          },
          tag = "drawer_tool_setup",
        )
      }

      item {
        HorizontalDivider(
          color = HairlineSubtle,
          modifier = Modifier.padding(vertical = 10.dp),
        )
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "CHATS (${uiState.sessions.size})",
            style = MaterialTheme.typography.labelSmall,
            color = ZincDim,
          )
          if (uiState.sessions.isNotEmpty()) {
            Icon(
              imageVector = Icons.Rounded.DeleteSweep,
              contentDescription = "Clear all chats",
              tint = AshMuted,
              modifier =
                Modifier.size(16.dp)
                  .clickable { showClearConfirm = true }
                  .testTag("drawer_clear_all"),
            )
          }
        }
      }

      if (groupedSessions.isEmpty()) {
        item {
          Text(
            text = if (uiState.sessions.isEmpty()) "No saved conversations yet." else "No matching chats.",
            style = MaterialTheme.typography.bodySmall,
            color = ZincDim,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
          )
        }
      } else {
        groupedSessions.forEach { (groupLabel, list) ->
          item(key = "group_$groupLabel") {
            Text(
              text = groupLabel,
              style = MaterialTheme.typography.labelSmall,
              color = AshMuted,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          items(list, key = { it.id }) { session ->
            DrawerHistoryRow(
              session = session,
              isActive = session.id == uiState.activeSessionId,
              onOpen = {
                onOpenSession(session.id)
                onCloseDrawer()
              },
              onDelete = { onDeleteSession(session.id) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DrawerToolItem(
  icon: ImageVector,
  title: String,
  badge: String?,
  isSelected: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .height(42.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(if (isSelected) CarbonCard else Color.Transparent)
        .border(1.dp, if (isSelected) HairlineStrong else Color.Transparent, RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp)
        .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = title,
      tint = if (isSelected) PureWhite else AshMuted,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(10.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.bodyMedium,
      color = if (isSelected) PureWhite else SilverText,
      modifier = Modifier.weight(1f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (badge != null) {
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) PureWhite else CarbonBase)
            .border(1.dp, HairlineSubtle, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(
          text = badge,
          style = MaterialTheme.typography.labelSmall,
          color = if (isSelected) VoidBlack else AshMuted,
        )
      }
    }
  }
}

@Composable
private fun DrawerHistoryRow(
  session: SessionSummary,
  isActive: Boolean,
  onOpen: () -> Unit,
  onDelete: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .height(42.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(if (isActive) CarbonCard else Color.Transparent)
        .clickable(onClick = onOpen)
        .padding(start = 10.dp, end = 4.dp)
        .testTag("drawer_session_${session.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector =
        when (session.mode) {
          AssistantMode.CHAT -> Icons.Rounded.ChatBubbleOutline
          AssistantMode.CODE -> Icons.Rounded.Code
          AssistantMode.IMAGINE -> Icons.Rounded.Image
        },
      contentDescription = session.mode.label,
      tint = if (isActive) PureWhite else ZincDim,
      modifier = Modifier.size(15.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = session.title,
      style = MaterialTheme.typography.bodySmall,
      color = if (isActive) PureWhite else SilverText,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
      Icon(
        imageVector = Icons.Rounded.DeleteOutline,
        contentDescription = "Delete chat",
        tint = ZincDim,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickToolsSheet(
  activeMode: AssistantMode,
  onPickPhoto: () -> Unit,
  onSelectMode: (AssistantMode) -> Unit,
  onOpenSubSheet: (ActiveToolSheet) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
          .padding(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(text = "Tools", style = MaterialTheme.typography.titleLarge, color = PureWhite)
          Text(
            text = "Single-tap workspace tools",
            style = MaterialTheme.typography.bodySmall,
            color = AshMuted,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close tools", tint = AshMuted)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ToolGridCard(
          icon = Icons.Rounded.AddPhotoAlternate,
          title = "Upload Photo",
          subtitle = "Vision input",
          isActive = false,
          onClick = {
            onDismiss()
            onPickPhoto()
          },
          modifier = Modifier.weight(1f).testTag("quick_tool_photo"),
        )
        ToolGridCard(
          icon = Icons.Rounded.ChatBubbleOutline,
          title = "Chat Mode",
          subtitle = "General assistant",
          isActive = activeMode == AssistantMode.CHAT,
          onClick = {
            onSelectMode(AssistantMode.CHAT)
            onDismiss()
          },
          modifier = Modifier.weight(1f).testTag("quick_tool_chat"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ToolGridCard(
          icon = Icons.Rounded.Code,
          title = "Regieren Code",
          subtitle = "Think & HTML preview",
          isActive = activeMode == AssistantMode.CODE,
          onClick = {
            onSelectMode(AssistantMode.CODE)
            onDismiss()
          },
          modifier = Modifier.weight(1f).testTag("quick_tool_code"),
        )
        ToolGridCard(
          icon = Icons.Rounded.Image,
          title = "Image Studio",
          subtitle = "Generate artwork",
          isActive = activeMode == AssistantMode.IMAGINE,
          onClick = {
            onSelectMode(AssistantMode.IMAGINE)
            onDismiss()
          },
          modifier = Modifier.weight(1f).testTag("quick_tool_image"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ToolGridCard(
          icon = Icons.Rounded.Tune,
          title = "Parameters",
          subtitle = "Temp & max tokens",
          isActive = false,
          onClick = { onOpenSubSheet(ActiveToolSheet.PARAMETERS) },
          modifier = Modifier.weight(1f).testTag("quick_tool_params"),
        )
        ToolGridCard(
          icon = Icons.Rounded.Hub,
          title = "Worker Status",
          subtitle = "Keys & endpoints",
          isActive = false,
          onClick = { onOpenSubSheet(ActiveToolSheet.WORKER_STATUS) },
          modifier = Modifier.weight(1f).testTag("quick_tool_worker"),
        )
      }

      Surface(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onOpenSubSheet(ActiveToolSheet.TERX_ABOUT) }
            .testTag("quick_tool_terx"),
        shape = RoundedCornerShape(12.dp),
        color = CarbonCard,
        border = BorderStroke(1.dp, HairlineSubtle),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Rounded.Info,
              contentDescription = "TerX Official",
              tint = PureWhite,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("TerX Official", style = MaterialTheme.typography.titleSmall, color = PureWhite)
              Text(
                "Creator info, repositories & architecture",
                style = MaterialTheme.typography.bodySmall,
                color = AshMuted,
              )
            }
          }
          Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = ZincDim,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ToolGridCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  isActive: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.height(86.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
    shape = RoundedCornerShape(12.dp),
    color = if (isActive) PureWhite else CarbonCard,
    border = BorderStroke(1.dp, if (isActive) PureWhite else HairlineStrong),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = if (isActive) VoidBlack else PureWhite,
        modifier = Modifier.size(20.dp),
      )
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = if (isActive) VoidBlack else PureWhite,
          maxLines = 1,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = if (isActive) VoidBlack.copy(alpha = 0.72f) else AshMuted,
          maxLines = 1,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParametersToolSheet(
  temperature: Float,
  maxTokens: Int,
  onUpdateTemperature: (Float) -> Unit,
  onUpdateMaxTokens: (Int) -> Unit,
  onTestAndSync: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
          .padding(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text("Model Parameters", style = MaterialTheme.typography.titleLarge, color = PureWhite)
          Text(
            "Forwarded directly to /api/chat",
            style = MaterialTheme.typography.bodySmall,
            color = AshMuted,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close parameters", tint = AshMuted)
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Temperature", style = MaterialTheme.typography.titleSmall, color = PureWhite)
          Text(
            String.format(Locale.US, "%.2f", temperature),
            style = MaterialTheme.typography.labelMedium,
            color = PureWhite,
          )
        }
        Slider(
          value = temperature,
          onValueChange = onUpdateTemperature,
          valueRange = 0f..1.5f,
          colors =
            SliderDefaults.colors(
              thumbColor = PureWhite,
              activeTrackColor = PureWhite,
              inactiveTrackColor = CarbonCard,
            ),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Max Tokens", style = MaterialTheme.typography.titleSmall, color = PureWhite)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(1024, 2048, 4096, 8192).forEach { count ->
            val selected = maxTokens == count
            Surface(
              modifier =
                Modifier.weight(1f)
                  .height(38.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onUpdateMaxTokens(count) },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) PureWhite else CarbonCard,
              border = BorderStroke(1.dp, if (selected) PureWhite else HairlineSubtle),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = "$count",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) VoidBlack else AshMuted,
                )
              }
            }
          }
        }
      }

      Surface(
        modifier =
          Modifier.fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable {
              onTestAndSync()
              onDismiss()
            },
        shape = RoundedCornerShape(10.dp),
        color = PureWhite,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = "Apply & Sync Worker",
            style = MaterialTheme.typography.labelLarge,
            color = VoidBlack,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerStatusToolSheet(
  uiState: RegierenUiState,
  onRefreshDiagnostics: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val health = uiState.workerHealth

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
          .padding(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Worker & API Keys", style = MaterialTheme.typography.titleLarge, color = PureWhite)
          Text(
            text = CloudflareWorkerClient.BASE_URL,
            style = MaterialTheme.typography.labelSmall,
            color = AshMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !uiState.isHealthRefreshing, onClick = onRefreshDiagnostics)
                .testTag("sheet_refresh_health"),
            shape = RoundedCornerShape(8.dp),
            color = PureWhite,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (uiState.isHealthRefreshing) {
                CircularProgressIndicator(
                  color = VoidBlack,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(14.dp),
                )
              } else {
                Icon(
                  Icons.Rounded.Refresh,
                  contentDescription = "Ping worker",
                  tint = VoidBlack,
                  modifier = Modifier.size(15.dp),
                )
              }
              Spacer(modifier = Modifier.width(5.dp))
              Text("Ping", style = MaterialTheme.typography.labelMedium, color = VoidBlack)
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = AshMuted)
          }
        }
      }

      // Key breakdown grid matching worker.js /api/health output
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SheetMetricTile(
          label = "STATUS",
          value = health.statusText,
          modifier = Modifier.weight(1f),
        )
        SheetMetricTile(
          label = "LATENCY",
          value = if (health.latencyMs > 0) "${health.latencyMs}ms" else "--",
          modifier = Modifier.weight(1f),
        )
        SheetMetricTile(
          label = "CATALOG",
          value =
            when {
              uiState.isLiveCatalogLoaded -> "${uiState.models.size} live"
              uiState.isModelsLoading -> "Scanning..."
              else -> "Not loaded"
            },
          modifier = Modifier.weight(1f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SheetMetricTile(
          label = "OPENROUTER",
          value = "${health.openrouterKeys} keys",
          modifier = Modifier.weight(1f),
        )
        SheetMetricTile(
          label = "GROQ",
          value = "${health.groqKeys} keys",
          modifier = Modifier.weight(1f),
        )
        SheetMetricTile(
          label = "POLLINATIONS",
          value = "${health.pollinationsKeys} keys",
          modifier = Modifier.weight(1f),
        )
      }

      if (uiState.scannedKeysStats != null) {
        val st = uiState.scannedKeysStats
        Text(
          text =
            "Scanned keys: OR ${st.openrouterSucceeded}/${st.openrouterConfigured} • Groq ${st.groqSucceeded}/${st.groqConfigured} • Pollinations ${st.pollinationsImageModelsFound} image models",
          style = MaterialTheme.typography.labelSmall,
          color = SilverText,
        )
      }

      if (health.imageModels.isNotEmpty()) {
        Text(
          text = "Live image models (${health.imageModels.size}): ${health.imageModels.joinToString(", ")}",
          style = MaterialTheme.typography.labelSmall,
          color = AshMuted,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (health.errorDetail != null || uiState.modelsError != null) {
        Text(
          text = health.errorDetail ?: uiState.modelsError.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = AlertMuted,
        )
      }
    }
  }
}

@Composable
private fun SheetMetricTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = CarbonCard,
    border = BorderStroke(1.dp, HairlineSubtle),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = ZincDim)
      Text(
        value,
        style = MaterialTheme.typography.titleSmall,
        color = PureWhite,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerXAboutToolSheet(onDismiss: () -> Unit) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val context = LocalContext.current

  fun openExternalUrl(url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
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
          .padding(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GlassCarbonElevated,
        border = BorderStroke(1.dp, HairlineStrong),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Box(modifier = Modifier.fillMaxWidth().height(118.dp)) {
            Image(
              painter = painterResource(id = R.drawable.img_terx_mono_banner_1796599682518),
              contentDescription = "TerX Official monochrome banner",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(Color.Transparent, VoidBlack.copy(alpha = 0.90f))
                    )
                  )
            )
            Row(
              modifier =
                Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_terx_emblem_mono),
                contentDescription = "TerX Official emblem",
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier.size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, HairlineStrong, RoundedCornerShape(10.dp)),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text("TerX Official", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                Text(
                  "Creator of Regieren • TerX AI & Galaxy",
                  style = MaterialTheme.typography.labelSmall,
                  color = AshMuted,
                )
              }
              IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PureWhite)
              }
            }
          }

          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text =
                "TerX Official (terx000) builds mobile system optimizers, SoC-aware performance modules, and Android developer utilities. Regieren pairs that engineering mindset with Cloudflare Workers failover across OpenRouter, Groq, and Pollinations.",
              style = MaterialTheme.typography.bodySmall,
              color = SilverText,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SheetLinkButton(
                label = "GitHub",
                icon = Icons.Rounded.Code,
                onClick = { openExternalUrl("https://github.com/terx000") },
                modifier = Modifier.weight(1f),
              )
              SheetLinkButton(
                label = "Telegram",
                icon = Icons.AutoMirrored.Rounded.Send,
                onClick = { openExternalUrl("https://t.me/terxofficial") },
                modifier = Modifier.weight(1f),
              )
              SheetLinkButton(
                label = "Email",
                icon = Icons.Rounded.Email,
                onClick = { openExternalUrl("mailto:terxofficialdev@gmail.com") },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SheetLinkButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.height(42.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
    shape = RoundedCornerShape(10.dp),
    color = CarbonCard,
    border = BorderStroke(1.dp, HairlineStrong),
  ) {
    Row(
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(icon, contentDescription = label, tint = PureWhite, modifier = Modifier.size(15.dp))
      Spacer(modifier = Modifier.width(5.dp))
      Text(label, style = MaterialTheme.typography.labelLarge, color = PureWhite)
    }
  }
}
