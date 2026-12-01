package com.example.publicchat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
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
import com.example.ui.theme.PinkFrameEnd
import com.example.ui.theme.PromoBgEnd
import com.example.ui.theme.PromoBgMid
import com.example.ui.theme.PromoBgStart
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.TarfIcons
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import kotlin.math.abs

internal val LiveGreen = Color(0xFF22C55E)
internal val LiveRed = Color(0xFFEF4444)

/**
 * Lightweight self-contained Material vector icons used exclusively inside the publicchat module
 * so we never require material-icons-extended or modify shared theme files.
 */
internal object PublicChatIcons {
  private fun vector(
    name: String,
    pathData: String,
    autoMirror: Boolean = false,
  ): ImageVector =
    ImageVector.Builder(
      name = name,
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = autoMirror,
    ).addPath(
      pathData = PathParser().parsePathString(pathData).toNodes(),
      pathFillType = PathFillType.NonZero,
      fill = SolidColor(Color.Black),
      strokeLineCap = StrokeCap.Butt,
      strokeLineJoin = StrokeJoin.Bevel,
    ).build()

  val Group: ImageVector by lazy {
    vector(
      "Group",
      "M16,11c1.66,0 2.99,-1.34 2.99,-3S17.66,5 16,5c-1.66,0 -3,1.34 -3,3s1.34,3 3,3zM8,11c1.66,0 2.99,-1.34 2.99,-3S9.66,5 8,5C6.34,5 5,6.34 5,8s1.34,3 3,3zM8,13c-2.33,0 -7,1.17 -7,3.5V19h14v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5zM16,13c-0.29,0 -0.62,0.02 -0.97,0.05c1.16,0.84 1.97,1.97 1.97,3.45V19h6v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5z",
    )
  }

  val Mail: ImageVector by lazy {
    vector(
      "Mail",
      "M20,4H4C2.9,4 2.01,4.9 2.01,6L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6C22,4.9 21.1,4 20,4zM20,8l-8,5L4,8V6l8,5l8,-5V8z",
    )
  }

  val Palette: ImageVector by lazy {
    vector(
      "Palette",
      "M12,3c-4.97,0 -9,4.03 -9,9s4.03,9 9,9c0.83,0 1.5,-0.67 1.5,-1.5c0,-0.39 -0.15,-0.74 -0.39,-1.01c-0.23,-0.26 -0.38,-0.61 -0.38,-0.99c0,-0.83 0.67,-1.5 1.5,-1.5H16c2.76,0 5,-2.24 5,-5C21,6.58 16.97,3 12,3zM6.5,12C5.67,12 5,11.33 5,10.5S5.67,9 6.5,9S8,9.67 8,10.5S7.33,12 6.5,12zM9.5,8C8.67,8 8,7.33 8,6.5S8.67,5 9.5,5S11,5.67 11,6.5S10.33,8 9.5,8zM14.5,8C13.67,8 13,7.33 13,6.5S13.67,5 14.5,5S16,5.67 16,6.5S15.33,8 14.5,8zM17.5,12C16.67,12 16,11.33 16,10.5S16.67,9 17.5,9S19,9.67 19,10.5S18.33,12 17.5,12z",
    )
  }

  val Mood: ImageVector by lazy {
    vector(
      "Mood",
      "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8s8,3.58 8,8S16.42,20 12,20zM15.5,11c0.83,0 1.5,-0.67 1.5,-1.5S16.33,8 15.5,8S14,8.67 14,9.5S14.67,11 15.5,11zM8.5,11C9.33,11 10,10.33 10,9.5S9.33,8 8.5,8S7,8.67 7,9.5S7.67,11 8.5,11zM12,17.5c2.33,0 4.31,-1.46 5.11,-3.5H6.89C7.69,16.04 9.67,17.5 12,17.5z",
    )
  }

  val DoneAll: ImageVector by lazy {
    vector(
      "DoneAll",
      "M18,7l-1.41,-1.41l-6.34,6.34l1.41,1.41L18,7zM22.24,5.59L11.66,16.17L7.48,12l-1.41,1.41L11.66,19l12,-12L22.24,5.59zM0.41,13.41L6,19l1.41,-1.41L1.83,12L0.41,13.41z",
    )
  }

  val EditIdentity: ImageVector by lazy {
    vector(
      "EditIdentity",
      "M15,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4s-4,1.79 -4,4S12.79,12 15,12zM6,10V7H4v3H1v2h3v3h2v-3h3v-2H6zM15,14c-2.67,0 -8,1.34 -8,4v2h16v-2C23,15.34 17.67,14 15,14z",
    )
  }
}

internal val CHAT_QUICK_EMOJIS =
  listOf(
    "😊", "😂", "❤️", "🌹", "👋", "🔥", "👍", "🎉", "😍",
    "🙏", "✨", "🤝", "💐", "🥰", "😎", "👏", "🤍", "🌙",
  )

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
      // Top bar: Title + LIVE indicator + Accurate active-in-room online count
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
            .height(126.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.30f))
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
  val memberColor = Color(message.colorOption.argbHex)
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
      accentColor = memberColor,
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
                fontWeight = FontWeight.ExtraBold,
                color = memberColor,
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
        color = memberColor.copy(alpha = 0.94f),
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
  guestAvatarLocalUri: String? = null,
  selectedColorKey: String = ChatColorOption.Default.key,
  onAvatarSelected: (String?) -> Unit = {},
  onColorSelected: (ChatColorOption) -> Unit = {},
) {
  val selectedColorOption = ChatColorOption.fromKey(selectedColorKey)
  val selectedColor = Color(selectedColorOption.argbHex)
  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
      if (uri != null) {
        onAvatarSelected(uri.toString())
      }
    }

  Dialog(
    onDismissRequest = { if (!isConfirming) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth(0.92f)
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
        modifier =
          Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Header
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
            Column {
              Text(
                text = "أهلاً بك في الدردشة العامة",
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                  ),
              )
              Text(
                text = if (isRegisteredUser) "إعدادات العرض" else "إعداد ملف الزائر لهذه الجلسة",
                style = MaterialTheme.typography.labelSmall,
                color = CyanFrameStart.copy(alpha = 0.85f),
              )
            }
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

        // Guest required avatar picker
        if (!isRegisteredUser) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(
                  width = 1.dp,
                  color = if (guestAvatarLocalUri.isNullOrBlank()) WarmAmber.copy(alpha = 0.45f) else selectedColor.copy(alpha = 0.6f),
                  shape = RoundedCornerShape(16.dp),
                )
                .clickable(enabled = !isConfirming, role = Role.Button) {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                  )
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("guest_avatar_picker_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(60.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.08f))
                  .border(2.dp, selectedColor, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              if (!guestAvatarLocalUri.isNullOrBlank()) {
                AsyncImage(
                  model = guestAvatarLocalUri,
                  contentDescription = "الصورة الرمزية المختارة",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
              } else {
                Icon(
                  imageVector = TarfIcons.AddAPhoto,
                  contentDescription = "اختيار صورة رمزية",
                  tint = CyanFrameStart,
                  modifier = Modifier.size(26.dp),
                )
              }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = if (guestAvatarLocalUri.isNullOrBlank()) "اختر صورتك الرمزية من الهاتف" else "تم اختيار الصورة الرمزية",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
                if (guestAvatarLocalUri.isNullOrBlank()) {
                  Text(
                    text = "مطلوب",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = WarmAmber,
                    modifier =
                      Modifier
                        .clip(CircleShape)
                        .background(WarmAmber.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                  )
                }
              }
              Text(
                text =
                  if (guestAvatarLocalUri.isNullOrBlank()) {
                    "اضغط هنا لاختيار صورة من جهازك — يتم ضغطها تلقائياً للجلسة الحالية فقط."
                  } else {
                    "اضغط لتغيير الصورة قبل الدخول إلى الدردشة."
                  },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
              )
            }
          }
        }

        // Nickname input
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
                  "تشارك بحسابك المسجل — يتم حفظ إعداداتك تلقائياً."
                } else {
                  "اسم مستعار مؤقت لهذه الجلسة (${nicknameInput.trim().length}/${PublicChatValidators.MAX_NICKNAME_LENGTH})."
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
              focusedBorderColor = selectedColor,
              unfocusedBorderColor = GlassBorder,
              errorBorderColor = LiveRed,
              focusedLabelColor = selectedColor,
              unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
              cursorColor = selectedColor,
            ),
          modifier = Modifier.fillMaxWidth().testTag("public_chat_nickname_input"),
        )

        // Curated color selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "اختر لون اسمك ورسائلك",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
            Text(
              text = selectedColorOption.labelAr,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = selectedColor,
            )
          }

          ChatColorPaletteRow(
            selectedKey = selectedColorOption.key,
            onSelect = onColorSelected,
            enabled = !isConfirming,
          )
        }

        // Live preview of chosen avatar + name + color
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(Color.Black.copy(alpha = 0.32f))
              .border(1.dp, selectedColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("chat_color_live_preview"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ChatAvatarCircle(
            displayName = nicknameInput.trim().ifBlank { "زائر" },
            avatarUrl = guestAvatarLocalUri,
            isRegistered = isRegisteredUser,
            size = 36.dp,
            accentColor = selectedColor,
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = nicknameInput.trim().ifBlank { "اسمك المستعار" },
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style =
                MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.ExtraBold,
                  color = selectedColor,
                ),
            )
            Text(
              text = "معاينة: مرحباً بالجميع في الدردشة العامة!",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.bodySmall,
              color = selectedColor.copy(alpha = 0.94f),
            )
          }
        }

        // Non-intrusive reminder for guests
        if (!isRegisteredUser) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CyanFrameStart.copy(alpha = 0.10f))
                .border(1.dp, CyanFrameStart.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("guest_register_reminder_dialog"),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = TarfIcons.PersonAddAlt1,
              contentDescription = null,
              tint = CyanFrameStart,
              modifier = Modifier.size(16.dp).padding(top = 2.dp),
            )
            Text(
              text = PublicChatViewModel.GUEST_REGISTER_REMINDER,
              style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
              color = Color.White.copy(alpha = 0.84f),
            )
          }
        }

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

        // Confirm button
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
              text = "جارٍ تجهيز الجلسة...",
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
internal fun ChatColorPaletteRow(
  selectedKey: String,
  onSelect: (ChatColorOption) -> Unit,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ChatColorOption.entries.forEach { option ->
      val isSelected = option.key == selectedKey
      val swatchColor = Color(option.argbHex)
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(swatchColor)
              .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                shape = CircleShape,
              )
              .clickable(enabled = enabled, role = Role.Button) { onSelect(option) }
              .testTag("chat_color_option_${option.key}"),
          contentAlignment = Alignment.Center,
        ) {
          if (isSelected) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = option.labelAr,
              tint = Color(0xFF080B14),
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Text(
          text = option.labelAr,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
          color = if (isSelected) swatchColor else Color.White.copy(alpha = 0.62f),
        )
      }
    }
  }
}

@Composable
internal fun ChatEmojiPickerBar(
  onEmojiSelected: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(Color.White.copy(alpha = 0.06f))
        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .testTag("chat_emoji_picker_bar"),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CHAT_QUICK_EMOJIS.forEach { emoji ->
      Box(
        modifier =
          Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button) { onEmojiSelected(emoji) },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = emoji,
          fontSize = 19.sp,
        )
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
  accentColor: Color? = null,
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
  val borderColor =
    accentColor?.copy(alpha = 0.90f)
      ?: if (isRegistered) CyanFrameStart.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f)

  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(Brush.linearGradient(colors = chosen))
        .border(
          width = if (isRegistered || accentColor != null) 1.5.dp else 0.9.dp,
          color = borderColor,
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
