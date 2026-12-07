package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AssistantMode
import com.example.ui.theme.AshMuted
import com.example.ui.theme.CarbonBase
import com.example.ui.theme.GlassCarbon
import com.example.ui.theme.GlassCarbonElevated
import com.example.ui.theme.HairlineStrong
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack

@Composable
fun AuroraGlassBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier =
      modifier.fillMaxSize().drawBehind {
        drawRect(
          brush = Brush.verticalGradient(colors = listOf(VoidBlack, CarbonBase, VoidBlack))
        )

        val topSheen = Offset(x = size.width * 0.5f, y = -size.height * 0.08f)
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(Color.White.copy(alpha = 0.065f), Color.Transparent),
              center = topSheen,
              radius = size.width * 0.92f,
            ),
          radius = size.width * 0.92f,
          center = topSheen,
        )

        val bottomSheen = Offset(x = size.width * 0.5f, y = size.height * 1.04f)
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(Color.White.copy(alpha = 0.03f), Color.Transparent),
              center = bottomSheen,
              radius = size.width * 0.85f,
            ),
          radius = size.width * 0.85f,
          center = bottomSheen,
        )
      },
    content = content,
  )
}

@Composable
fun LiquidGlassCard(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(15.dp),
  elevated: Boolean = false,
  accentColor: Color? = null,
  onClick: (() -> Unit)? = null,
  contentPadding: Dp = 16.dp,
  content: @Composable BoxScope.() -> Unit,
) {
  val fillTop = if (elevated) GlassCarbonElevated else GlassCarbon
  val fillBottom =
    if (elevated) GlassCarbon.copy(alpha = 0.94f) else GlassCarbon.copy(alpha = 0.78f)
  val borderBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          accentColor?.copy(alpha = 0.45f) ?: HairlineStrong,
          HairlineSubtle,
          HairlineSubtle,
        )
    )

  val baseModifier =
    modifier
      .clip(shape)
      .background(Brush.verticalGradient(colors = listOf(fillTop, fillBottom)))
      .border(width = 0.9.dp, brush = borderBrush, shape = shape)
      .let { m ->
        if (onClick != null) m.minimumInteractiveComponentSize().clickable(onClick = onClick) else m
      }
      .padding(contentPadding)

  Box(modifier = baseModifier, content = content)
}

@Composable
fun StatusPulseDot(
  color: Color,
  isPulsing: Boolean,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "status_pulse")
  val scaleAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.35f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_alpha",
    )
  Box(
    modifier =
      modifier
        .size(7.dp)
        .clip(CircleShape)
        .background(if (isPulsing) color.copy(alpha = scaleAlpha) else color)
  )
}

@Composable
fun GlassSegmentedModeBar(
  selectedMode: AssistantMode,
  onSelectMode: (AssistantMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = GlassCarbon,
    border = BorderStroke(1.dp, HairlineStrong),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AssistantMode.entries.forEach { mode ->
        val isSelected = mode == selectedMode
        val bgColor by
          animateColorAsState(
            targetValue = if (isSelected) PureWhite else Color.Transparent,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "mode_bg",
          )
        val contentColor by
          animateColorAsState(
            targetValue = if (isSelected) VoidBlack else AshMuted,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "mode_fg",
          )
        val icon =
          when (mode) {
            AssistantMode.CHAT -> Icons.Rounded.ChatBubbleOutline
            AssistantMode.CODE -> Icons.Rounded.Code
            AssistantMode.IMAGINE -> Icons.Rounded.Image
          }

        Row(
          modifier =
            Modifier.weight(1f)
              .height(40.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(bgColor)
              .clickable { onSelectMode(mode) }
              .testTag("mode_tab_${mode.name.lowercase()}"),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = mode.label,
            tint = contentColor,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = mode.label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
