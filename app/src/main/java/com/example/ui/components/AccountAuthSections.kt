package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.AuthUserSession
import com.example.auth.UserProfileUiState
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink

private val GoogleButtonBg = Color(0xFF141A2E)
private val LinkBlue = Color(0xFF60A5FA)
private val PrimaryAuthStart = Color(0xFF7C3AED)
private val PrimaryAuthMid = Color(0xFF5B5CE6)
private val PrimaryAuthEnd = Color(0xFF3B82F6)

@Composable
internal fun SignedOutAuthContent(
  isBusy: Boolean,
  fieldColors: TextFieldColors,
  onGoogleClick: () -> Unit,
  onSignInWithEmail: (String, String) -> Unit,
  onRegisterWithEmail: (String, String, String) -> Unit,
  onSendPasswordReset: (String) -> Unit,
  onClearMessages: () -> Unit = {},
) {
  var isRegisterMode by remember { mutableStateOf(false) }

  var loginEmail by remember { mutableStateOf("") }
  var loginPassword by remember { mutableStateOf("") }
  var showLoginPassword by remember { mutableStateOf(false) }
  var forgotPasswordHint by remember { mutableStateOf<String?>(null) }

  var registerName by remember { mutableStateOf("") }
  var registerEmail by remember { mutableStateOf("") }
  var registerPassword by remember { mutableStateOf("") }
  var showRegisterPassword by remember { mutableStateOf(false) }

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(GlassSurface)
        .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 1. Wide top Google Sign-In button with colorful Google G icon
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 52.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(GoogleButtonBg)
          .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
          .clickable(enabled = !isBusy, role = Role.Button, onClick = onGoogleClick)
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("google_sign_in_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (isBusy) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          color = Color.White,
          strokeWidth = 2.dp,
        )
      } else {
        GoogleLogoIcon(modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = "تسجيل الدخول الفوري بحساب Google",
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            ),
        )
      }
    }

    // 2. Horizontal divider with centered Arabic text
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(modifier = Modifier.weight(1f).height(1.dp).background(GlassBorder))
      Text(
        text = "أو عبر البريد الإلكتروني",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.65f),
      )
      Box(modifier = Modifier.weight(1f).height(1.dp).background(GlassBorder))
    }

    if (!isRegisterMode) {
      // 3. Login mode (default)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "البريد الإلكتروني *",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White.copy(alpha = 0.9f),
        )
        OutlinedTextField(
          value = loginEmail,
          onValueChange = {
            loginEmail = it
            if (it.isNotBlank()) forgotPasswordHint = null
          },
          placeholder = {
            Text(
              text = "name@domain.com",
              color = Color.White.copy(alpha = 0.38f),
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Email,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.7f),
            )
          },
          singleLine = true,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          shape = RoundedCornerShape(12.dp),
          colors = fieldColors,
          modifier = Modifier.fillMaxWidth().testTag("login_email_input"),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "كلمة المرور *",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.9f),
          )
          Box(
            modifier =
              Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !isBusy, role = Role.Button) {
                  val trimmedEmail = loginEmail.trim()
                  if (trimmedEmail.isNotEmpty()) {
                    forgotPasswordHint = null
                    onSendPasswordReset(trimmedEmail)
                  } else {
                    forgotPasswordHint = "يرجى إدخال البريد الإلكتروني أولاً لإرسال رابط الاستعادة."
                  }
                }
                .padding(horizontal = 6.dp)
                .testTag("forgot_password_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "نسيت كلمة المرور؟",
              style =
                MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.Bold,
                  color = LinkBlue,
                ),
            )
          }
        }
        OutlinedTextField(
          value = loginPassword,
          onValueChange = { loginPassword = it },
          placeholder = {
            Text(
              text = "••••••••",
              color = Color.White.copy(alpha = 0.38f),
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.7f),
            )
          },
          trailingIcon = {
            IconButton(
              onClick = { showLoginPassword = !showLoginPassword },
              modifier = Modifier.testTag("toggle_login_password_visibility"),
            ) {
              Icon(
                imageVector = if (showLoginPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (showLoginPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                tint = Color.White.copy(alpha = 0.72f),
              )
            }
          },
          singleLine = true,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          visualTransformation =
            if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
          shape = RoundedCornerShape(12.dp),
          colors = fieldColors,
          modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
        )
      }

      if (forgotPasswordHint != null) {
        StatusBanner(
          text = forgotPasswordHint.orEmpty(),
          isError = true,
          testTag = "forgot_password_hint_banner",
        )
      }

      AuthPrimaryButton(
        label = "دخول لحسابي",
        isBusy = isBusy,
        testTag = "email_sign_in_button",
        onClick = {
          forgotPasswordHint = null
          onSignInWithEmail(loginEmail, loginPassword)
        },
      )

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !isBusy, role = Role.Button) {
              forgotPasswordHint = null
              onClearMessages()
              isRegisterMode = true
            }
            .testTag("switch_to_register_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text =
            buildAnnotatedString {
              withStyle(SpanStyle(color = Color.White.copy(alpha = 0.75f))) {
                append("ليس لديك حساب؟ ")
              }
              withStyle(SpanStyle(color = LinkBlue, fontWeight = FontWeight.Bold)) {
                append("أنشئ حساباً جديداً الآن")
              }
            },
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.Center,
        )
      }
    } else {
      // 4. Register mode
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "الاسم المعروض *",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White.copy(alpha = 0.9f),
        )
        OutlinedTextField(
          value = registerName,
          onValueChange = { registerName = it },
          placeholder = {
            Text(
              text = "اكتب اسمك",
              color = Color.White.copy(alpha = 0.38f),
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Person,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.7f),
            )
          },
          singleLine = true,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          colors = fieldColors,
          modifier = Modifier.fillMaxWidth().testTag("auth_register_name_input"),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "البريد الإلكتروني *",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White.copy(alpha = 0.9f),
        )
        OutlinedTextField(
          value = registerEmail,
          onValueChange = { registerEmail = it },
          placeholder = {
            Text(
              text = "name@domain.com",
              color = Color.White.copy(alpha = 0.38f),
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Email,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.7f),
            )
          },
          singleLine = true,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          shape = RoundedCornerShape(12.dp),
          colors = fieldColors,
          modifier = Modifier.fillMaxWidth().testTag("register_email_input"),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "كلمة المرور *",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White.copy(alpha = 0.9f),
        )
        OutlinedTextField(
          value = registerPassword,
          onValueChange = { registerPassword = it },
          placeholder = {
            Text(
              text = "8 أحرف على الأقل (حروف وأرقام)",
              color = Color.White.copy(alpha = 0.38f),
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.7f),
            )
          },
          trailingIcon = {
            IconButton(
              onClick = { showRegisterPassword = !showRegisterPassword },
              modifier = Modifier.testTag("toggle_register_password_visibility"),
            ) {
              Icon(
                imageVector = if (showRegisterPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (showRegisterPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                tint = Color.White.copy(alpha = 0.72f),
              )
            }
          },
          singleLine = true,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          visualTransformation =
            if (showRegisterPassword) VisualTransformation.None else PasswordVisualTransformation(),
          shape = RoundedCornerShape(12.dp),
          colors = fieldColors,
          modifier = Modifier.fillMaxWidth().testTag("register_password_input"),
        )
      }

      AuthPrimaryButton(
        label = "إنشاء حساب جديد",
        isBusy = isBusy,
        testTag = "email_register_button",
        onClick = { onRegisterWithEmail(registerName, registerEmail, registerPassword) },
      )

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !isBusy, role = Role.Button) {
              forgotPasswordHint = null
              onClearMessages()
              isRegisterMode = false
            }
            .testTag("switch_to_login_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text =
            buildAnnotatedString {
              withStyle(SpanStyle(color = Color.White.copy(alpha = 0.75f))) {
                append("لديك حساب بالفعل؟ ")
              }
              withStyle(SpanStyle(color = LinkBlue, fontWeight = FontWeight.Bold)) {
                append("دخول لحسابي")
              }
            },
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
internal fun SignedInAccountContent(
  session: AuthUserSession,
  profileState: UserProfileUiState,
  isBusy: Boolean,
  onOpenAdminHeaderSettings: () -> Unit,
  onSignOut: () -> Unit,
) {
  val readyProfile = (profileState as? UserProfileUiState.Ready)?.profile
  val resolvedName =
    readyProfile?.displayName?.ifBlank { session.displayName } ?: session.displayName
  val resolvedEmail = readyProfile?.email?.ifBlank { session.email } ?: session.email

  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(GlassSurface)
          .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = resolvedName,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
        color = Color.White,
      )

      if (resolvedEmail.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Email,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = resolvedEmail,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.85f),
          )
        }
      }
    }

    if (profileState is UserProfileUiState.Error) {
      StatusBanner(
        text = profileState.message,
        isError = true,
        testTag = "profile_error_banner",
      )
    }

    if (session.isAdmin) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
            .clickable(enabled = !isBusy, role = Role.Button, onClick = onOpenAdminHeaderSettings)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("open_admin_header_settings_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Tune,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "إعدادات الترويسة",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = Color.White,
        )
      }
    }

    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
          .clip(CircleShape)
          .background(VibrantPink.copy(alpha = 0.15f))
          .border(1.dp, VibrantPink.copy(alpha = 0.5f), CircleShape)
          .clickable(enabled = !isBusy, role = Role.Button, onClick = onSignOut)
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("sign_out_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (isBusy) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          color = VibrantPink,
          strokeWidth = 2.dp,
        )
      } else {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Logout,
          contentDescription = null,
          tint = VibrantPink,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "تسجيل الخروج",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = VibrantPink,
        )
      }
    }
  }
}

@Composable
private fun AuthPrimaryButton(
  label: String,
  isBusy: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .shadow(
          elevation = 12.dp,
          shape = RoundedCornerShape(14.dp),
          ambientColor = PrimaryAuthStart.copy(alpha = 0.45f),
          spotColor = PrimaryAuthEnd.copy(alpha = 0.45f),
        )
        .clip(RoundedCornerShape(14.dp))
        .background(
          Brush.horizontalGradient(listOf(PrimaryAuthStart, PrimaryAuthMid, PrimaryAuthEnd)),
        )
        .clickable(enabled = !isBusy, role = Role.Button, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    if (isBusy) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        color = Color.White,
        strokeWidth = 2.dp,
      )
    } else {
      Text(
        text = label,
        style =
          MaterialTheme.typography.titleSmall.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          ),
      )
    }
  }
}

@Composable
private fun GoogleLogoIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val strokeWidth = size.minDimension * 0.21f
    val inset = strokeWidth / 2f
    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
    val topLeft = Offset(inset, inset)
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

    // Red top-left arc
    drawArc(
      color = Color(0xFFEA4335),
      startAngle = 215f,
      sweepAngle = 100f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = stroke,
    )
    // Yellow left arc
    drawArc(
      color = Color(0xFFFBBC05),
      startAngle = 145f,
      sweepAngle = 70f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = stroke,
    )
    // Green bottom arc
    drawArc(
      color = Color(0xFF34A853),
      startAngle = 45f,
      sweepAngle = 100f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = stroke,
    )
    // Blue right arc
    drawArc(
      color = Color(0xFF4285F4),
      startAngle = -5f,
      sweepAngle = 55f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = stroke,
    )
    // Blue horizontal bar
    val centerY = size.height / 2f
    drawLine(
      color = Color(0xFF4285F4),
      start = Offset(size.width * 0.52f, centerY),
      end = Offset(size.width - inset, centerY),
      strokeWidth = strokeWidth,
      cap = StrokeCap.Butt,
    )
  }
}

@Composable
internal fun StatusBanner(
  text: String,
  isError: Boolean,
  testTag: String,
) {
  val accent = if (isError) VibrantPink else CyanFrameStart
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(accent.copy(alpha = 0.15f))
        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag(testTag),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = Color.White,
    )
  }
}
