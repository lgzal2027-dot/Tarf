package com.example.ui.components

import com.example.ui.theme.TarfIcons
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.AuthUiState
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PromoPurpleGlow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.auth.AuthBannerNotification
import com.example.auth.AuthBannerType
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountAuthModal(
  uiState: AuthUiState,
  promptMessage: String? = null,
  onDismiss: () -> Unit,
  onSignInWithGoogle: (Activity) -> Unit,
  onSignInWithEmail: (String, String) -> Unit,
  onRegisterWithEmail: (String, String, String) -> Unit,
  onSendPasswordReset: (String) -> Unit,
  onOpenAdminHeaderSettings: () -> Unit = {},
  onClearMessages: () -> Unit = {},
  onDismissTopBanner: (Long) -> Unit = {},
  onSignOut: (Context) -> Unit,
) {
  val currentIsBusy by rememberUpdatedState(uiState.isAuthBusy)
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { !currentIsBusy },
    )
  val context = LocalContext.current
  val activity = remember(context) { context.findActivity() }
  var localError by remember { mutableStateOf<String?>(null) }
  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedTextColor = Color.White,
      unfocusedTextColor = Color.White,
      disabledTextColor = Color.White.copy(alpha = 0.55f),
      focusedBorderColor = CyanFrameStart,
      unfocusedBorderColor = GlassBorder,
      disabledBorderColor = GlassBorder.copy(alpha = 0.45f),
      focusedLabelColor = CyanFrameStart,
      unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
      disabledLabelColor = Color.White.copy(alpha = 0.45f),
      cursorColor = CyanFrameStart,
    )

  ModalBottomSheet(
    onDismissRequest = { if (!uiState.isAuthBusy) onDismiss() },
    sheetState = sheetState,
    containerColor = MidnightBottom,
    contentColor = Color.White,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    AuthTopNotificationPopup(
      banner = uiState.topBanner,
      onDismiss = onDismissTopBanner,
    )

    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .imePadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
          .testTag("account_auth_modal"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector =
              if (uiState.currentUser != null) TarfIcons.VerifiedUser else Icons.Filled.AccountCircle,
            contentDescription = null,
            tint = if (uiState.currentUser != null) CyanFrameStart else PromoPurpleGlow,
            modifier = Modifier.size(26.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (uiState.currentUser != null) "حسابي" else "تسجيل الدخول وحسابك",
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              ),
          )
        }
        IconButton(
          onClick = onDismiss,
          enabled = !uiState.isAuthBusy,
          modifier = Modifier.testTag("close_account_modal"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "إغلاق",
            tint = Color.White.copy(alpha = 0.75f),
          )
        }
      }

      if (promptMessage != null && uiState.currentUser == null) {
        Spacer(modifier = Modifier.height(10.dp))
        StatusBanner(
          text = promptMessage,
          isError = false,
          testTag = "auth_prompt_banner",
        )
      }

      if (uiState.statusMessage != null) {
        Spacer(modifier = Modifier.height(10.dp))
        StatusBanner(
          text = uiState.statusMessage,
          isError = false,
          testTag = "auth_status_banner",
        )
      }

      val displayedError = uiState.errorMessage ?: localError
      if (displayedError != null) {
        Spacer(modifier = Modifier.height(10.dp))
        StatusBanner(
          text = displayedError,
          isError = true,
          testTag = "auth_error_banner",
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      val session = uiState.currentUser
      if (session == null) {
        SignedOutAuthContent(
          isBusy = uiState.isAuthBusy,
          fieldColors = fieldColors,
          onGoogleClick = {
            if (activity != null) {
              localError = null
              onSignInWithGoogle(activity)
            } else {
              localError = "تعذر فتح نافذة تسجيل الدخول بحساب Google من هذه الشاشة. أعد المحاولة."
            }
          },
          onSignInWithEmail = { email, password ->
            localError = null
            onSignInWithEmail(email, password)
          },
          onRegisterWithEmail = { name, email, password ->
            localError = null
            onRegisterWithEmail(name, email, password)
          },
          onSendPasswordReset = { email ->
            localError = null
            onSendPasswordReset(email)
          },
          onClearMessages = {
            localError = null
            onClearMessages()
          },
        )
      } else {
        SignedInAccountContent(
          session = session,
          profileState = uiState.profileState,
          isBusy = uiState.isAuthBusy,
          onOpenAdminHeaderSettings = onOpenAdminHeaderSettings,
          onSignOut = { onSignOut(context) },
        )
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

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
