package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.auth.AuthBannerNotification
import com.example.auth.AuthBannerType
import kotlinx.coroutines.delay

internal const val AUTH_BANNER_DISPLAY_MS = 3_000L
internal const val AUTH_BANNER_FADE_OUT_MS = 550L

private val SuccessBannerBackground = Color(0xF2063B27)
private val SuccessBannerBorder = Color(0xFF22C55E)
private val SuccessIconContainer = Color(0xFF16A34A)

private val ErrorBannerBackground = Color(0xF24A1019)
private val ErrorBannerBorder = Color(0xFFEF4444)
private val ErrorIconContainer = Color(0xFFDC2626)

@Composable
fun AuthTopNotificationBanner(
  banner: AuthBannerNotification?,
  onDismiss: (Long) -> Unit,
  modifier: Modifier = Modifier,
  displayDurationMs: Long = AUTH_BANNER_DISPLAY_MS,
  fadeOutDurationMs: Long = AUTH_BANNER_FADE_OUT_MS,
) {
  var displayedBanner by remember { mutableStateOf<AuthBannerNotification?>(null) }
  var visible by remember { mutableStateOf(false) }

  LaunchedEffect(banner?.id) {
    if (banner != null) {
      displayedBanner = banner
      visible = true
      delay(displayDurationMs)
      visible = false
      delay(fadeOutDurationMs)
      displayedBanner = null
      onDismiss(banner.id)
    } else if (visible || displayedBanner != null) {
      visible = false
      delay(fadeOutDurationMs)
      displayedBanner = null
    }
  }

  AnimatedVisibility(
    visible = visible,
    enter =
      fadeIn(animationSpec = tween(durationMillis = 250)) +
        slideInVertically(animationSpec = tween(durationMillis = 250)) { -it / 2 },
    exit =
      fadeOut(animationSpec = tween(durationMillis = fadeOutDurationMs.toInt())) +
        slideOutVertically(animationSpec = tween(durationMillis = fadeOutDurationMs.toInt())) {
          -it / 3
        },
    modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    val activeBanner = displayedBanner ?: return@AnimatedVisibility
    val isSuccess = activeBanner.type == AuthBannerType.SUCCESS
    val backgroundColor = if (isSuccess) SuccessBannerBackground else ErrorBannerBackground
    val borderColor = if (isSuccess) SuccessBannerBorder else ErrorBannerBorder
    val iconContainerColor = if (isSuccess) SuccessIconContainer else ErrorIconContainer
    val iconVector = if (isSuccess) Icons.Filled.Check else Icons.Filled.Close
    val iconDescription = if (isSuccess) "نجاح" else "خطأ"
    val stateTag =
      if (isSuccess) "auth_top_notification_success" else "auth_top_notification_error"

    Row(
      modifier =
        Modifier
          .widthIn(max = 560.dp)
          .fillMaxWidth()
          .shadow(elevation = 12.dp, shape = RoundedCornerShape(16.dp))
          .clip(RoundedCornerShape(16.dp))
          .background(backgroundColor)
          .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
          .padding(horizontal = 14.dp, vertical = 12.dp)
          .testTag("auth_top_notification_banner"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(iconContainerColor)
            .testTag(stateTag),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = iconVector,
          contentDescription = iconDescription,
          tint = Color.White,
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = activeBanner.message,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 20.sp,
          ),
        color = Color.White,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
fun AuthTopNotificationPopup(
  banner: AuthBannerNotification?,
  onDismiss: (Long) -> Unit,
  displayDurationMs: Long = AUTH_BANNER_DISPLAY_MS,
  fadeOutDurationMs: Long = AUTH_BANNER_FADE_OUT_MS,
) {
  var keepMountedDuringExit by remember { mutableStateOf(false) }

  LaunchedEffect(banner?.id) {
    if (banner != null) {
      keepMountedDuringExit = true
    } else if (keepMountedDuringExit) {
      delay(fadeOutDurationMs + 50L)
      keepMountedDuringExit = false
    }
  }

  if (banner != null || keepMountedDuringExit) {
    Popup(
      alignment = Alignment.TopCenter,
      properties =
        PopupProperties(
          focusable = false,
          dismissOnBackPress = false,
          dismissOnClickOutside = false,
        ),
    ) {
      AuthTopNotificationBanner(
        banner = banner,
        onDismiss = onDismiss,
        displayDurationMs = displayDurationMs,
        fadeOutDurationMs = fadeOutDurationMs,
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
      )
    }
  }
}
