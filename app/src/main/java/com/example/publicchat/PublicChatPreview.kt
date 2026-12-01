package com.example.publicchat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.EmeraldFrameMid
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.MidnightTop
import com.example.ui.theme.PinkFrameEnd
import com.example.ui.theme.PromoBgEnd
import com.example.ui.theme.PromoBgMid
import com.example.ui.theme.PromoBgStart
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.TarfIcons
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import kotlin.math.abs

private val LiveGreen = Color(0xFF22C55E)
private val LiveRed = Color(0xFFEF4444)

@Composable
fun PublicChatPreview(
  uiState: PublicChatUiState,
  onEnterChatClick: () -> Unit,
  onRetryLoad: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardShape = RoundedCornerShape(20.dp)
  val borderBrush =
    Brush.linearGradient(
      colors =
        listOf(
          PromoPurpleGlow.copy(alpha = 0.80f),
          CyanFrameStart.copy(alpha = 0.55f),
          PinkFrameEnd.copy(alpha = 0.70f),
        ),
    )
  val bgBrush =
    Brush.linearGradient(
      colors = listOf(PromoBgStart, PromoBgMid, PromoBgEnd),
    )

  val previewMessages = uiState.previewMessages
  val previewListState = rememberLazyListState()

  LaunchedEffect(previewMessages.lastOrNull()?.id) {
    if (previewMessages.isNotEmpty()) {
      previewListState.animateScrollToItem(previewMessages.lastIndex)
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .shadow(
          elevation = 18.dp,
          shape = cardShape,
          ambientColor = PromoPurpleGlow.copy(alpha = 0.42f),
          spotColor = CyanFrameStart.copy(alpha = 0.35f),
        )
        .clip(cardShape)
        .background(bgBrush)
        .border(width = 1.2.dp, brush = borderBrush, shape = cardShape)
        .testTag("public_chat_preview"),
  ) {
    // Ambient radial glass lighting
    Canvas(modifier = Modifier.matchParentSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                PromoPurpleGlow.copy(alpha = 0.24f),
                CyanFrameStart.copy(alpha = 0.08f),
                Color.Transparent,
              ),
            center = Offset(size.width * 0.85f, size.height * 0.18f),
            radius = size.width * 0.55f,
          ),
        radius = size.width * 0.55f,
        center = Offset(size.width * 0.85f, size.height * 0.18f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                CyanFrameStart.copy(alpha = 0.18f),
                Color.Transparent,
              ),
            center = Offset(size.width * 0.14f, size.height * 0.86f),
            radius = size.width * 0.48f,
          ),
        radius = size.width * 0.48f,
        center = Offset(size.width * 0.14f, size.height * 0.86f),
      )
    }

    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top bar: Title + LIVE indicator + Accurate online count (when available)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(listOf(PromoPurpleGlow, CyanFrameStart)),
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = TarfIcons.Chat,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(16.dp),
            )
          }

          Column {
            Text(
              text = "الدردشة العامة",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 15.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
              modifier = Modifier.testTag("public_chat_preview_title"),
            )
            Text(
              text = "تواصل مباشر مع الأعضاء والزوار الآن",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
              color = Color.White.copy(alpha = 0.65f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          LivePulseBadge(connectionState = uiState.connectionState)
          val count = uiState.onlineCount
          if (count != null && count > 0) {
            OnlineCountChip(count = count)
          }
        }
      }

      // Bounded live read-only messages preview
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(122.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
      ) {
        when {
          uiState.isInitialLoading && previewMessages.isEmpty() -> {
            Box(
              modifier = Modifier.fillMaxSize(),
              contentAlignment = Alignment.Center,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CircularProgressIndicator(
                  color = CyanFrameStart,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "جارٍ تحميل أحدث الرسائل...",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.7f),
                )
              }
            }
          }

          uiState.publicErrorMessage != null && previewMessages.isEmpty() -> {
            Column(
              modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = uiState.publicErrorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                modifier =
                  Modifier
                    .clip(CircleShape)
                    .background(GlassSurface)
                    .border(1.dp, CyanFrameStart.copy(alpha = 0.45f), CircleShape)
                    .clickable(role = Role.Button, onClick = onRetryLoad)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = "إعادة المحاولة",
                  tint = CyanFrameStart,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = "إعادة المحاولة",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = CyanFrameStart,
                )
              }
            }
          }

          previewMessages.isEmpty() -> {
            Box(
              modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "لا توجد رسائل بعد — اضغط «دخول الدردشة» وابدأ أول محادثة!",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
              )
            }
          }

          else -> {
            LazyColumn(
              state = previewListState,
              modifier = Modifier.fillMaxSize().testTag("public_chat_preview_list"),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
              items(items = previewMessages, key = { it.id }) { msg ->
                PublicChatPreviewRow(message = msg)
              }
            }
          }
        }
      }

      // Enter Chat CTA button
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .shadow(
              elevation = 10.dp,
              shape = CircleShape,
              ambientColor = PromoPurpleGlow.copy(alpha = 0.55f),
              spotColor = VibrantPink.copy(alpha = 0.45f),
            )
            .clip(CircleShape)
            .background(
              Brush.horizontalGradient(
                colors = listOf(Color(0xFF7C3AED), PromoPurpleGlow, VibrantPink),
              ),
            )
            .border(
              width = 1.dp,
              brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.35f), CyanFrameStart.copy(alpha = 0.6f))),
              shape = CircleShape,
            )
            .clickable(role = Role.Button, onClick = onEnterChatClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("enter_public_chat_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = TarfIcons.Chat,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "دخول الدردشة",
          style =
            MaterialTheme.typography.labelLarge.copy(
              fontSize = 13.5.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            ),
        )
      }
    }
  }
}

@Composable
private fun PublicChatPreviewRow(message: PublicChatMessage) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ChatAvatarCircle(
      displayName = message.displayName,
      avatarUrl = message.avatarUrl,
      isRegistered = message.senderType == PublicChatSenderType.REGISTERED,
      size = 28.dp,
    )
    Column(modifier = Modifier.weight(1f)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = message.displayName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style =
              MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color =
                  if (message.senderType == PublicChatSenderType.REGISTERED) {
                    CyanFrameStart
                  } else {
                    Color(0xFFE9D5FF)
                  },
              ),
          )
          if (message.senderType == PublicChatSenderType.REGISTERED) {
            Box(
              modifier =
                Modifier
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(CyanFrameStart),
            )
          }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = ChatTimeFormatter.formatShortTime(message.createdAt),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
          color = Color.White.copy(alpha = 0.45f),
        )
      }
      Text(
        text = message.body,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
        color = Color.White.copy(alpha = 0.90f),
      )
    }
  }
}

@Composable
fun PublicChatNicknameDialog(
  nicknameInput: String,
  isRegisteredUser: Boolean,
  errorMessage: String?,
  isConfirming: Boolean,
  onNicknameChange: (String) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = { if (!isConfirming) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth(0.90f)
          .clip(RoundedCornerShape(24.dp))
          .border(
            width = 1.2.dp,
            brush = Brush.linearGradient(listOf(PromoPurpleGlow, CyanFrameStart)),
            shape = RoundedCornerShape(24.dp),
          )
          .testTag("public_chat_nickname_dialog"),
      color = MidnightBottom,
      shape = RoundedCornerShape(24.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier =
                Modifier
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(Brush.linearGradient(listOf(PromoPurpleGlow, VibrantPink))),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = TarfIcons.Chat,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
              )
            }
            Text(
              text = "أهلاً بك في الدردشة العامة",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 16.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
            )
          }

          IconButton(
            onClick = onDismiss,
            enabled = !isConfirming,
            modifier = Modifier.testTag("close_nickname_dialog_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق",
              tint = Color.White.copy(alpha = 0.75f),
            )
          }
        }

        Text(
          text = "اختر اسماً مستعاراً ليظهر للأعضاء عند مشاركتك.",
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.78f),
        )

        OutlinedTextField(
          value = nicknameInput,
          onValueChange = { if (it.length <= PublicChatValidators.MAX_NICKNAME_LENGTH + 4) onNicknameChange(it) },
          enabled = !isConfirming,
          singleLine = true,
          label = { Text(if (isRegisteredUser) "اسم العرض في الدردشة" else "الاسم المستعار") },
          placeholder = {
            Text(
              text = "مثال: فارس، نورة، أبو خالد...",
              color = Color.White.copy(alpha = 0.42f),
            )
          },
          supportingText = {
            Text(
              text =
                if (isRegisteredUser) {
                  "تشارك بحسابك المسجل — يمكنك الإبقاء على اسم حسابك أو اختيار اسم عرض مناسب."
                } else {
                  "تشارك كزائر دون بريد إلكتروني أو كلمة مرور (${nicknameInput.trim().length}/${PublicChatValidators.MAX_NICKNAME_LENGTH})."
                },
              color = Color.White.copy(alpha = 0.58f),
            )
          },
          isError = !errorMessage.isNullOrBlank(),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { onConfirm() }),
          shape = RoundedCornerShape(16.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedBorderColor = CyanFrameStart,
              unfocusedBorderColor = GlassBorder,
              errorBorderColor = LiveRed,
              focusedLabelColor = CyanFrameStart,
              unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
              cursorColor = CyanFrameStart,
            ),
          modifier = Modifier.fillMaxWidth().testTag("public_chat_nickname_input"),
        )

        if (!errorMessage.isNullOrBlank()) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LiveRed.copy(alpha = 0.16f))
                .border(1.dp, LiveRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("public_chat_nickname_error"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = TarfIcons.WarningAmber,
              contentDescription = null,
              tint = LiveRed,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = Color.White,
            )
          }
        }

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 48.dp)
              .clip(CircleShape)
              .background(
                Brush.horizontalGradient(listOf(Color(0xFF7C3AED), PromoPurpleGlow, VibrantPink)),
              )
              .clickable(enabled = !isConfirming, role = Role.Button, onClick = onConfirm)
              .padding(horizontal = 16.dp, vertical = 12.dp)
              .testTag("confirm_nickname_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          if (isConfirming) {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "جارٍ الدخول...",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
          } else {
            Text(
              text = "دخول الدردشة العامة",
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontSize = 14.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun LivePulseBadge(
  connectionState: RealtimeConnectionState,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
  val pulseAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.35f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_alpha",
    )

  val (dotColor, label) =
    when (connectionState) {
      RealtimeConnectionState.CONNECTED -> LiveGreen to "LIVE"
      RealtimeConnectionState.CONNECTING,
      RealtimeConnectionState.RECONNECTING,
      -> WarmAmber to "LIVE"
      RealtimeConnectionState.ERROR,
      RealtimeConnectionState.DISCONNECTED,
      -> LiveRed to "LIVE"
    }

  Row(
    modifier =
      modifier
        .clip(CircleShape)
        .background(dotColor.copy(alpha = 0.16f))
        .border(1.dp, dotColor.copy(alpha = 0.55f), CircleShape)
        .padding(horizontal = 8.dp, vertical = 3.dp)
        .testTag("public_chat_live_badge"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(7.dp)
          .alpha(if (connectionState == RealtimeConnectionState.CONNECTED) pulseAlpha else 0.85f)
          .clip(CircleShape)
          .background(dotColor),
    )
    Text(
      text = label,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 0.6.sp,
          color = Color.White,
        ),
    )
  }
}

@Composable
internal fun OnlineCountChip(
  count: Int,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .clip(CircleShape)
        .background(CyanFrameStart.copy(alpha = 0.14f))
        .border(1.dp, CyanFrameStart.copy(alpha = 0.40f), CircleShape)
        .padding(horizontal = 8.dp, vertical = 3.dp)
        .testTag("public_chat_online_count"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = Icons.Filled.Person,
      contentDescription = null,
      tint = CyanFrameStart,
      modifier = Modifier.size(11.dp),
    )
    Text(
      text = "$count",
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        ),
    )
  }
}

@Composable
internal fun ChatAvatarCircle(
  displayName: String,
  avatarUrl: String?,
  isRegistered: Boolean,
  size: Dp,
  modifier: Modifier = Modifier,
) {
  val palettes =
    listOf(
      listOf(PromoPurpleGlow, VibrantPink),
      listOf(CyanFrameStart, Color(0xFF4F46E5)),
      listOf(EmeraldFrameMid, Color(0xFF0284C7)),
      listOf(WarmAmber, VibrantPink),
      listOf(Color(0xFF8B5CF6), CyanFrameStart),
    )
  val chosen = palettes[abs(displayName.hashCode()) % palettes.size]
  val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString()

  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(Brush.linearGradient(colors = chosen))
        .border(
          width = if (isRegistered) 1.4.dp else 0.9.dp,
          color = if (isRegistered) CyanFrameStart.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
          shape = CircleShape,
        ),
    contentAlignment = Alignment.Center,
  ) {
    if (!initial.isNullOrBlank()) {
      Text(
        text = initial,
        style =
          MaterialTheme.typography.labelMedium.copy(
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          ),
      )
    } else {
      Icon(
        imageVector = Icons.Filled.Person,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(size * 0.55f),
      )
    }

    if (!avatarUrl.isNullOrBlank()) {
      AsyncImage(
        model = avatarUrl,
        contentDescription = "صورة $displayName",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    }
  }
}
