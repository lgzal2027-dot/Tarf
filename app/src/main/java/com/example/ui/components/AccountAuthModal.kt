package com.example.ui.components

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
import androidx.compose.material.icons.filled.VerifiedUser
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
              if (uiState.currentUser != null) Icons.Filled.VerifiedUser else Icons.Filled.AccountCircle,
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
