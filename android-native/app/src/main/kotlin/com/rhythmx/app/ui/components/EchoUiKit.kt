package com.rhythmx.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.ui.theme.RhythmTheme

data class EchoSettingsItem(
  val icon: ImageVector? = null,
  val customIcon: (@Composable () -> Unit)? = null,
  val title: String,
  val description: String? = null,
  val descriptionColor: Color? = null,
  val trailingContent: (@Composable () -> Unit)? = null,
  val showBadge: Boolean = false,
  val isHighlighted: Boolean = false,
  val enabled: Boolean = true,
  val iconTint: Color? = null,
  val onClick: (() -> Unit)? = null,
)

/**
 * Exact Material 3 Expressive segmented settings card stack from Echo-Music:
 * - Single card: 24.dp all corners
 * - First card: 24.dp top, 4.dp bottom
 * - Middle card: 4.dp all corners
 * - Last card: 4.dp top, 24.dp bottom
 */
@Composable
fun EchoSettingsGroup(
  title: String? = null,
  accentColor: Color,
  items: List<EchoSettingsItem>,
  compact: Boolean = false,
) {
  if (items.isEmpty()) return
  Column(modifier = Modifier.fillMaxWidth()) {
    if (!title.isNullOrBlank()) {
      Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelLarge.copy(
          fontWeight = FontWeight.Bold,
          fontSize = 11.5.sp,
          letterSpacing = 0.7.sp,
        ),
        color = accentColor.copy(alpha = 0.85f),
        modifier = Modifier.padding(
          bottom = if (compact) 4.dp else 8.dp,
          top = if (compact) 4.dp else 8.dp,
          start = 8.dp,
        ),
      )
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      items.forEachIndexed { index, item ->
        val shape = when {
          items.size == 1 -> RoundedCornerShape(24.dp)
          index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
          index == items.lastIndex -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
          else -> RoundedCornerShape(4.dp)
        }

        val palette = RhythmTheme
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .border(
              0.75.dp,
              if (item.isHighlighted) accentColor.copy(alpha = 0.55f) else palette.rowBorder,
              shape,
            ),
          shape = shape,
          colors = CardDefaults.cardColors(
            containerColor = if (item.isHighlighted) {
              accentColor.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
            } else {
              palette.cardContainer
            },
          ),
          elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
          EchoSettingsItemRow(item = item, compact = compact, accentColor = accentColor)
        }
      }
    }
  }
}

@Composable
private fun EchoSettingsItemRow(
  item: EchoSettingsItem,
  compact: Boolean,
  accentColor: Color,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(
        enabled = item.enabled && item.onClick != null,
        onClick = { item.onClick?.invoke() },
      )
      .padding(
        horizontal = if (compact) 14.dp else 18.dp,
        vertical = if (compact) 11.dp else 15.dp,
      ),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (item.customIcon != null) {
      Box(
        modifier = Modifier
          .size(if (compact) 34.dp else 40.dp)
          .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        item.customIcon.invoke()
      }
      Spacer(modifier = Modifier.width(if (compact) 12.dp else 16.dp))
    } else if (item.icon != null) {
      val palette = RhythmTheme
      val tint = when {
        !item.enabled -> palette.textMuted
        item.iconTint != null -> item.iconTint
        item.isHighlighted -> accentColor
        else -> palette.textPrimary.copy(alpha = 0.85f)
      }
      Box(
        modifier = Modifier
          .size(if (compact) 34.dp else 40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(palette.wellSurface),
        contentAlignment = Alignment.Center,
      ) {
        if (item.showBadge) {
          BadgedBox(badge = { Badge(containerColor = accentColor) }) {
            Icon(
              imageVector = item.icon,
              contentDescription = null,
              tint = tint,
              modifier = Modifier.size(if (compact) 19.dp else 22.dp),
            )
          }
        } else {
          Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (compact) 19.dp else 22.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(if (compact) 12.dp else 15.dp))
    }

    val palette = RhythmTheme
    Column(modifier = Modifier.weight(1f)) {
      ProvideTextStyle(
        MaterialTheme.typography.titleMedium.copy(
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          color = if (!item.enabled) palette.textMuted else palette.textPrimary,
        ),
      ) {
        Text(text = item.title)
      }
      if (!item.description.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = item.description,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          color = item.descriptionColor ?: if (!item.enabled) palette.textMuted else palette.textSecondary,
        )
      }
    }

    item.trailingContent?.let { trailing ->
      Spacer(modifier = Modifier.width(8.dp))
      trailing()
    }
  }
}

@Composable
fun EchoSwitch(
  checked: Boolean,
  accentColor: Color,
  enabled: Boolean = true,
  onCheckedChange: (Boolean) -> Unit,
) {
  val palette = RhythmTheme
  Switch(
    checked = checked,
    onCheckedChange = onCheckedChange,
    enabled = enabled,
    colors = SwitchDefaults.colors(
      checkedThumbColor = if (palette.isDark) Color(0xFF0A0508) else palette.onAccent,
      checkedTrackColor = accentColor,
      checkedIconColor = if (palette.isDark) Color(0xFF0A0508) else accentColor,
      uncheckedThumbColor = if (palette.isDark) Color.White.copy(alpha = 0.75f) else palette.textSecondary,
      uncheckedTrackColor = palette.inactiveButtonFill,
      uncheckedBorderColor = palette.chipBorder,
    ),
    thumbContent = {
      Icon(
        imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
        contentDescription = null,
        modifier = Modifier.size(SwitchDefaults.IconSize),
      )
    },
  )
}

@Composable
fun EchoScreenTopBar(
  title: String,
  onBack: () -> Unit,
  actions: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    val palette = RhythmTheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(palette.wellSurface),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = palette.textPrimary,
        )
      }
      Spacer(Modifier.width(12.dp))
      Text(
        text = title,
        color = palette.textPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
      )
    }
    if (actions != null) {
      actions()
    }
  }
}
