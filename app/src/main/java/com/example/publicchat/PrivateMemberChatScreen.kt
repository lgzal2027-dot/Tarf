package com.example.publicchat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.MidnightTop
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.TarfIcons

@Composable
fun PrivateMemberChatContent(
  partner: PublicChatParticipant,
  conversation: PrivateMemberConversation?,
  messages: List<PrivateMemberMessage>,
  isLoading: Boolean,
  isLoadingOlder: Boolean,
  hasMoreOlder: Boolean,
  isSending: Boolean,
  connectionState: RealtimeConnectionState,
  errorMessage: String?,
  onSendMessage: (String, onSent: () -> Unit) -> Unit,
  onLoadOlder: () -> Unit,
  onClearError: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val partnerDisplayName =
    conversation?.partnerName?.takeIf { it.isNotBlank() } ?: partner.displayName.ifBlank { "عضو" }
  val partnerAvatar = conversation?.partnerAvatarUrl ?: partner.avatarUrl
  val partnerColor =
    Color(
      (conversation?.partnerColorOption ?: partner.colorOption).argbHex,
    )

  val listState = rememberLazyListState()
  var draftMessage by remember(partner.senderUid) { mutableStateOf("") }
  var isEmojiPickerOpen by remember(partner.senderUid) { mutableStateOf(false) }
  var hasScrolledInitially by remember(partner.senderUid) { mutableStateOf(false) }
  var previousCount by remember(partner.senderUid) { mutableIntStateOf(0) }

  val isNearBottom by remember {
    derivedStateOf {
      val info = listState.layoutInfo
      if (info.totalItemsCount == 0) {
        true
      } else {
        val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
        lastVisible >= info.totalItemsCount - 3
      }
    }
  }

  LaunchedEffect(messages.lastOrNull()?.id, messages.size) {
    val size = messages.size
    if (size == 0) return@LaunchedEffect
    if (!hasScrolledInitially) {
      listState.scrollToItem(size - 1)
      hasScrolledInitially = true
      previousCount = size
      return@LaunchedEffect
    }
    if (size > previousCount && (isNearBottom || messages.last().isFromCurrentUser)) {
      listState.animateScrollToItem(size - 1)
    }
    previousCount = size
  }

  val submit = {
    val trimmed = draftMessage.trim()
    if (trimmed.isNotEmpty() && !isSending && conversation != null) {
      isEmojiPickerOpen = false
      onSendMessage(trimmed) {
        draftMessage = ""
      }
    }
  }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Brush.verticalGradient(listOf(MidnightTop, MidnightBottom)))
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .testTag("private_member_chat_screen"),
  ) {
    // Top bar
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(Color(0xFF0D1224))
          .border(width = 0.7.dp, color = GlassBorder, shape = RoundedCornerShape(0.dp))
          .padding(horizontal = 10.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("private_member_chat_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "العودة إلى الدردشة العامة",
            tint = Color.White,
          )
        }

        ChatAvatarCircle(
          displayName = partnerDisplayName,
          avatarUrl = partnerAvatar,
          isRegistered = true,
          size = 40.dp,
          accentColor = partnerColor,
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = partnerDisplayName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = partnerColor,
              ),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = CyanFrameStart,
              modifier = Modifier.size(11.dp),
            )
            Text(
              text = "محادثة خاصة بينكما فقط",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
              color = CyanFrameStart.copy(alpha = 0.85f),
            )
          }
        }
      }

      LivePulseBadge(connectionState = connectionState)
    }

    if (!errorMessage.isNullOrBlank()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LiveRed.copy(alpha = 0.18f))
            .border(1.dp, LiveRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .clickable { onClearError() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("private_member_chat_error"),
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

    // Messages list
    LazyColumn(
      state = listState,
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("private_member_chat_list"),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
      if (isLoadingOlder) {
        item(key = "private_loading_older") {
          Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = CyanFrameStart, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
          }
        }
      } else if (hasMoreOlder && messages.size >= 30) {
        item(key = "private_load_older_btn") {
          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
              text = "تحميل الرسائل الأقدم",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = CyanFrameStart,
              modifier =
                Modifier
                  .clip(CircleShape)
                  .background(GlassSurface)
                  .border(1.dp, CyanFrameStart.copy(alpha = 0.35f), CircleShape)
                  .clickable(role = Role.Button, onClick = onLoadOlder)
                  .padding(horizontal = 14.dp, vertical = 6.dp),
            )
          }
        }
      }

      if (isLoading && messages.isEmpty()) {
        item(key = "private_initial_loading") {
          Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 80.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = PromoPurpleGlow, strokeWidth = 2.5.dp)
          }
        }
      } else if (messages.isEmpty()) {
        item(key = "private_empty") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = CyanFrameStart.copy(alpha = 0.8f),
              modifier = Modifier.size(34.dp),
            )
            Text(
              text = "محادثة خاصة مع $partnerDisplayName",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = partnerColor,
              textAlign = TextAlign.Center,
            )
            Text(
              text = "الرسائل هنا محصورة بينكما فقط ولا تظهر في الدردشة العامة.",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.65f),
              textAlign = TextAlign.Center,
            )
          }
        }
      }

      items(items = messages, key = { it.id }) { msg ->
        val senderColor = Color(msg.senderColorOption.argbHex)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = if (msg.isFromCurrentUser) Arrangement.End else Arrangement.Start,
        ) {
          val shape =
            RoundedCornerShape(
              topStart = 16.dp,
              topEnd = 16.dp,
              bottomStart = if (msg.isFromCurrentUser) 16.dp else 4.dp,
              bottomEnd = if (msg.isFromCurrentUser) 4.dp else 16.dp,
            )
          Column(
            modifier =
              Modifier
                .widthIn(max = 290.dp)
                .clip(shape)
                .background(
                  if (msg.isFromCurrentUser) {
                    Color(0xFF1F163D)
                  } else {
                    Color(0xFF171E36)
                  },
                )
                .border(
                  width = 1.dp,
                  color = senderColor.copy(alpha = if (msg.isFromCurrentUser) 0.55f else 0.35f),
                  shape = shape,
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
          ) {
            Text(
              text = msg.body,
              style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
              color = senderColor,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
              modifier = Modifier.align(Alignment.End),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = ChatTimeFormatter.formatShortTime(msg.createdAt),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = Color.White.copy(alpha = 0.58f),
              )
              if (msg.isFromCurrentUser) {
                Icon(
                  imageVector = if (msg.isRead) PublicChatIcons.DoneAll else Icons.Filled.Check,
                  contentDescription = if (msg.isRead) "مقروءة" else "تم الإرسال",
                  tint = if (msg.isRead) CyanFrameStart else Color.White.copy(alpha = 0.55f),
                  modifier =
                    Modifier
                      .size(13.dp)
                      .testTag(if (msg.isRead) "private_msg_read_${msg.id}" else "private_msg_sent_${msg.id}"),
                )
              }
            }
          }
        }
      }
    }

    // Composer bar with emoji toggle + rounded input + paper-plane send
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(Color(0xFF0D1224))
          .border(width = 0.8.dp, color = GlassBorder, shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
          .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AnimatedVisibility(visible = isEmojiPickerOpen) {
        ChatEmojiPickerBar(
          onEmojiSelected = { emoji ->
            if (draftMessage.length + emoji.length <= PublicChatValidators.MAX_PRIVATE_MESSAGE_LENGTH) {
              draftMessage += emoji
            }
          },
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(42.dp)
              .clip(CircleShape)
              .background(if (isEmojiPickerOpen) CyanFrameStart.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.07f))
              .border(1.dp, if (isEmojiPickerOpen) CyanFrameStart.copy(alpha = 0.6f) else GlassBorder, CircleShape)
              .clickable(role = Role.Button) { isEmojiPickerOpen = !isEmojiPickerOpen }
              .testTag("private_chat_emoji_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = PublicChatIcons.Mood,
            contentDescription = "الإيموجي",
            tint = if (isEmojiPickerOpen) CyanFrameStart else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(21.dp),
          )
        }

        OutlinedTextField(
          value = draftMessage,
          onValueChange = {
            if (it.length <= PublicChatValidators.MAX_PRIVATE_MESSAGE_LENGTH) {
              draftMessage = it
              if (errorMessage != null) onClearError()
            }
          },
          enabled = !isSending && conversation != null,
          placeholder = {
            Text(
              text = "اكتب رسالة خاصة إلى $partnerDisplayName...",
              color = Color.White.copy(alpha = 0.45f),
            )
          },
          maxLines = 3,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { submit() }),
          shape = RoundedCornerShape(26.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedBorderColor = CyanFrameStart,
              unfocusedBorderColor = GlassBorder,
              cursorColor = CyanFrameStart,
              focusedContainerColor = Color.White.copy(alpha = 0.05f),
              unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
            ),
          modifier = Modifier.weight(1f).testTag("private_member_chat_input"),
        )

        val canSend = draftMessage.trim().isNotEmpty() && !isSending && conversation != null
        Box(
          modifier =
            Modifier
              .size(46.dp)
              .alpha(if (canSend) 1f else 0.45f)
              .shadow(
                elevation = if (canSend) 10.dp else 0.dp,
                shape = CircleShape,
                ambientColor = CyanFrameStart.copy(alpha = 0.55f),
                spotColor = PromoPurpleGlow.copy(alpha = 0.55f),
              )
              .clip(CircleShape)
              .background(
                Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)),
              )
              .clickable(enabled = canSend, role = Role.Button, onClick = submit)
              .testTag("private_member_chat_send_button"),
          contentAlignment = Alignment.Center,
        ) {
          if (isSending) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
          } else {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = "إرسال رسالة خاصة",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}
