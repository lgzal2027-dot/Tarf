package com.example.publicchat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.MidnightTop
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.TarfIcons
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.launch

@Composable
fun PublicChatFullScreenOverlay(
  uiState: PublicChatUiState,
  onSendPublicMessage: (String, onSent: () -> Unit) -> Unit,
  onLoadOlderPublic: () -> Unit,
  onRetryPublic: () -> Unit,
  onParticipantClick: (PublicChatParticipant) -> Unit,
  onClearPublicBanner: () -> Unit,
  onClosePublicChat: () -> Unit,
  onSendPrivateMessage: (String, onSent: () -> Unit) -> Unit,
  onLoadOlderPrivate: () -> Unit,
  onClearPrivateError: () -> Unit,
  onClosePrivateChat: () -> Unit,
) {
  Dialog(
    onDismissRequest = {
      if (uiState.isPrivateChatOpen) {
        onClosePrivateChat()
      } else {
        onClosePublicChat()
      }
    },
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightTop, MidnightBottom))),
      ) {
        // Keep PublicChatScreen mounted underneath PrivateMemberChatScreen so scroll state is preserved!
        PublicChatScreenContent(
          uiState = uiState,
          onSendPublicMessage = onSendPublicMessage,
          onLoadOlderPublic = onLoadOlderPublic,
          onRetryPublic = onRetryPublic,
          onParticipantClick = onParticipantClick,
          onClearPublicBanner = onClearPublicBanner,
          onClose = onClosePublicChat,
        )

        if (uiState.isPrivateChatOpen && uiState.activePrivatePartner != null) {
          PrivateMemberChatContent(
            partner = uiState.activePrivatePartner,
            conversation = uiState.activePrivateConversation,
            messages = uiState.privateMessages,
            isLoading = uiState.isLoadingPrivate,
            isLoadingOlder = uiState.isLoadingOlderPrivate,
            hasMoreOlder = uiState.hasMoreOlderPrivate,
            isSending = uiState.isSendingPrivate,
            connectionState = uiState.privateConnectionState,
            errorMessage = uiState.privateErrorMessage,
            onSendMessage = onSendPrivateMessage,
            onLoadOlder = onLoadOlderPrivate,
            onClearError = onClearPrivateError,
            onBack = onClosePrivateChat,
          )
        }
      }
    }
  }
}

@Composable
private fun PublicChatScreenContent(
  uiState: PublicChatUiState,
  onSendPublicMessage: (String, onSent: () -> Unit) -> Unit,
  onLoadOlderPublic: () -> Unit,
  onRetryPublic: () -> Unit,
  onParticipantClick: (PublicChatParticipant) -> Unit,
  onClearPublicBanner: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(enabled = !uiState.isPrivateChatOpen, onBack = onClose)

  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  var draftMessage by remember { mutableStateOf("") }
  var hasScrolledInitially by remember { mutableStateOf(false) }
  var previousMessageCount by remember { mutableIntStateOf(0) }
  var hasUnreadBelow by remember { mutableStateOf(false) }

  val isNearBottom by remember {
    derivedStateOf {
      val layoutInfo = listState.layoutInfo
      val total = layoutInfo.totalItemsCount
      if (total == 0) {
        true
      } else {
        val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        lastVisible >= total - 3
      }
    }
  }

  val isAtTop by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 24
    }
  }

  // Trigger progressive older loading when scrolling near top
  LaunchedEffect(isAtTop, uiState.messages.size, uiState.hasMoreOlderMessages, uiState.isLoadingOlder) {
    if (isAtTop && hasScrolledInitially && uiState.messages.isNotEmpty() && uiState.hasMoreOlderMessages && !uiState.isLoadingOlder) {
      onLoadOlderPublic()
    }
  }

  // Smart auto-scroll: initial jump to bottom, or animate on new incoming messages ONLY when near bottom
  LaunchedEffect(uiState.messages.lastOrNull()?.id, uiState.messages.size) {
    val size = uiState.messages.size
    if (size == 0) return@LaunchedEffect
    if (!hasScrolledInitially) {
      listState.scrollToItem(size - 1)
      hasScrolledInitially = true
      previousMessageCount = size
      hasUnreadBelow = false
      return@LaunchedEffect
    }
    if (size > previousMessageCount) {
      val lastMsg = uiState.messages.last()
      val isMine = lastMsg.isOwnedBy(uiState.registeredIdentity?.uid, uiState.guestSession?.sessionId)
      if (isNearBottom || isMine) {
        listState.animateScrollToItem(size - 1)
        hasUnreadBelow = false
      } else {
        hasUnreadBelow = true
      }
    }
    previousMessageCount = size
  }

  LaunchedEffect(isNearBottom) {
    if (isNearBottom) hasUnreadBelow = false
  }

  val submit = {
    val trimmed = draftMessage.trim()
    if (trimmed.isNotEmpty() && !uiState.isSendingPublic) {
      onSendPublicMessage(trimmed) {
        draftMessage = ""
      }
    }
  }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .testTag("public_chat_screen"),
  ) {
    // Top bar
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(Color.Black.copy(alpha = 0.25f))
          .padding(horizontal = 10.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("close_public_chat_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "العودة للشاشة الرئيسية",
            tint = Color.White,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "الدردشة العامة",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              ),
          )
          val identitySubtitle =
            if (uiState.isRegisteredUser) {
              "مسجل باسم: ${uiState.activeDisplayName.ifBlank { uiState.registeredIdentity?.displayName.orEmpty() }}"
            } else {
              "زائر باسم: ${uiState.activeDisplayName}"
            }
          Text(
            text = identitySubtitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = CyanFrameStart.copy(alpha = 0.85f),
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

    // Connection / Info / Error status strip
    if (uiState.connectionState == RealtimeConnectionState.RECONNECTING ||
      uiState.connectionState == RealtimeConnectionState.ERROR
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(WarmAmber.copy(alpha = 0.16f))
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("public_chat_connection_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = TarfIcons.CloudOff,
            contentDescription = null,
            tint = WarmAmber,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text =
              if (uiState.connectionState == RealtimeConnectionState.RECONNECTING) {
                "جارٍ إعادة الاتصال بالدردشة المباشرة..."
              } else {
                "انقطع الاتصال الفوري — يمكنك التحديث يدوياً"
              },
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }
        IconButton(
          onClick = onRetryPublic,
          modifier = Modifier.size(28.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "تحديث",
            tint = WarmAmber,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    val bannerText = uiState.publicErrorMessage ?: uiState.publicInfoBanner
    val isBannerError = uiState.publicErrorMessage != null
    if (!bannerText.isNullOrBlank()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (isBannerError) Color(0xFFEF4444).copy(alpha = 0.18f) else CyanFrameStart.copy(alpha = 0.15f),
            )
            .border(
              1.dp,
              if (isBannerError) Color(0xFFEF4444).copy(alpha = 0.5f) else CyanFrameStart.copy(alpha = 0.45f),
              RoundedCornerShape(12.dp),
            )
            .clickable { onClearPublicBanner() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(if (isBannerError) "public_chat_error_banner" else "public_chat_info_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = if (isBannerError) TarfIcons.WarningAmber else TarfIcons.Chat,
          contentDescription = null,
          tint = if (isBannerError) Color(0xFFEF4444) else CyanFrameStart,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = bannerText,
          style = MaterialTheme.typography.bodySmall,
          color = Color.White,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Messages area
    Box(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth(),
    ) {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("public_chat_messages_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (uiState.isLoadingOlder) {
          item(key = "loading_older_indicator") {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(
                color = CyanFrameStart,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        } else if (uiState.hasMoreOlderMessages && uiState.messages.size >= 30) {
          item(key = "load_older_button") {
            Box(
              modifier = Modifier.fillMaxWidth(),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "تحميل الرسائل الأقدم",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = CyanFrameStart,
                modifier =
                  Modifier
                    .clip(CircleShape)
                    .background(GlassSurface)
                    .border(1.dp, CyanFrameStart.copy(alpha = 0.35f), CircleShape)
                    .clickable(role = Role.Button, onClick = onLoadOlderPublic)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("load_older_public_messages_button"),
              )
            }
          }
        }

        if (uiState.isInitialLoading && uiState.messages.isEmpty()) {
          item(key = "public_loading_initial") {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 80.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = PromoPurpleGlow, strokeWidth = 2.5.dp)
            }
          }
        } else if (uiState.messages.isEmpty()) {
          item(key = "public_empty") {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp, horizontal = 24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = TarfIcons.Chat,
                contentDescription = null,
                tint = PromoPurpleGlow.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = "لا توجد رسائل في الدردشة العامة بعد",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "اكتب أول رسالة لتبدأ الحوار المباشر مع الجميع!",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
              )
            }
          }
        }

        items(items = uiState.messages, key = { it.id }) { msg ->
          val isMine =
            msg.isOwnedBy(
              currentUid = uiState.registeredIdentity?.uid,
              currentGuestSessionId = uiState.guestSession?.sessionId,
            )
          PublicChatMessageBubble(
            message = msg,
            isMine = isMine,
            onSenderClick = {
              if (!isMine) {
                onParticipantClick(msg.toParticipant())
              }
            },
          )
        }
      }

      // Floating "New messages" pill when user scrolled up
      androidx.compose.animation.AnimatedVisibility(
        visible = hasUnreadBelow,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
      ) {
        Row(
          modifier =
            Modifier
              .shadow(10.dp, CircleShape)
              .clip(CircleShape)
              .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
              .clickable(role = Role.Button) {
                hasUnreadBelow = false
                scope.launch {
                  if (uiState.messages.isNotEmpty()) {
                    listState.animateScrollToItem(uiState.messages.lastIndex)
                  }
                }
              }
              .padding(horizontal = 14.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "رسائل جديدة",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
      }
    }

    // Composer bar
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(Color.Black.copy(alpha = 0.30f))
          .border(width = 0.8.dp, color = GlassBorder, shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
          .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = draftMessage,
          onValueChange = {
            if (it.length <= PublicChatValidators.MAX_PUBLIC_MESSAGE_LENGTH) {
              draftMessage = it
              if (uiState.publicErrorMessage != null) onClearPublicBanner()
            }
          },
          enabled = !uiState.isSendingPublic,
          placeholder = {
            Text(
              text = "اكتب رسالتك في الدردشة العامة...",
              color = Color.White.copy(alpha = 0.45f),
            )
          },
          maxLines = 3,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { submit() }),
          shape = RoundedCornerShape(24.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedBorderColor = CyanFrameStart,
              unfocusedBorderColor = GlassBorder,
              cursorColor = CyanFrameStart,
            ),
          modifier = Modifier.weight(1f).testTag("public_chat_input"),
        )

        val canSend = draftMessage.trim().isNotEmpty() && !uiState.isSendingPublic
        Box(
          modifier =
            Modifier
              .size(48.dp)
              .alpha(if (canSend) 1f else 0.45f)
              .shadow(
                elevation = if (canSend) 10.dp else 0.dp,
                shape = CircleShape,
                ambientColor = PromoPurpleGlow.copy(alpha = 0.6f),
                spotColor = PromoPurpleGlow.copy(alpha = 0.6f),
              )
              .clip(CircleShape)
              .background(
                Brush.horizontalGradient(listOf(Color(0xFF7C3AED), PromoPurpleGlow, VibrantPink)),
              )
              .clickable(enabled = canSend, role = Role.Button, onClick = submit)
              .testTag("public_chat_send_button"),
          contentAlignment = Alignment.Center,
        ) {
          if (uiState.isSendingPublic) {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier.size(20.dp),
            )
          } else {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = "إرسال",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
      if (draftMessage.length >= 420) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "${draftMessage.length}/${PublicChatValidators.MAX_PUBLIC_MESSAGE_LENGTH}",
          style = MaterialTheme.typography.labelSmall,
          color = if (draftMessage.length >= 490) WarmAmber else Color.White.copy(alpha = 0.5f),
          modifier = Modifier.align(Alignment.End),
        )
      }
    }
  }
}

@Composable
private fun PublicChatMessageBubble(
  message: PublicChatMessage,
  isMine: Boolean,
  onSenderClick: () -> Unit,
) {
  val isRegisteredSender = message.senderType == PublicChatSenderType.REGISTERED

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
    verticalAlignment = Alignment.Bottom,
  ) {
    if (!isMine) {
      ChatAvatarCircle(
        displayName = message.displayName,
        avatarUrl = message.avatarUrl,
        isRegistered = isRegisteredSender,
        size = 34.dp,
        modifier =
          Modifier
            .clickable(role = Role.Button, onClick = onSenderClick)
            .testTag("public_chat_avatar_${message.id}"),
      )
      Spacer(modifier = Modifier.width(8.dp))
    }

    Column(
      modifier = Modifier.widthIn(max = 290.dp),
      horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
      // Sender name row (tappable on other members to start 1-on-1 private chat)
      Row(
        modifier =
          Modifier
            .clip(RoundedCornerShape(8.dp))
            .then(
              if (!isMine) {
                Modifier
                  .clickable(role = Role.Button, onClick = onSenderClick)
                  .padding(horizontal = 4.dp, vertical = 2.dp)
                  .testTag("public_chat_sender_${message.id}")
              } else {
                Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
              },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = if (isMine) "${message.displayName} (أنت)" else message.displayName,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          style =
            MaterialTheme.typography.labelMedium.copy(
              fontSize = 12.sp,
              fontWeight = FontWeight.ExtraBold,
              color = if (isRegisteredSender) CyanFrameStart else Color(0xFFE9D5FF),
            ),
        )
        if (!isMine && isRegisteredSender) {
          Text(
            text = "عضو",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = CyanFrameStart,
              ),
            modifier =
              Modifier
                .clip(CircleShape)
                .background(CyanFrameStart.copy(alpha = 0.14f))
                .padding(horizontal = 6.dp, vertical = 1.dp),
          )
        } else if (!isMine) {
          Text(
            text = "زائر",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                color = Color.White.copy(alpha = 0.55f),
              ),
          )
        }
      }

      Spacer(modifier = Modifier.height(2.dp))

      val bubbleShape =
        RoundedCornerShape(
          topStart = 16.dp,
          topEnd = 16.dp,
          bottomStart = if (isMine) 16.dp else 4.dp,
          bottomEnd = if (isMine) 4.dp else 16.dp,
        )

      Column(
        modifier =
          Modifier
            .clip(bubbleShape)
            .background(
              if (isMine) {
                Brush.horizontalGradient(listOf(Color(0xFF7C3AED), Color(0xFFC026D3), VibrantPink))
              } else {
                Brush.horizontalGradient(listOf(Color(0xFF1A213C), Color(0xFF21294A)))
              },
            )
            .border(
              width = 0.8.dp,
              color = if (isMine) Color.White.copy(alpha = 0.22f) else GlassBorder,
              shape = bubbleShape,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
      ) {
        Text(
          text = message.body,
          style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
          color = Color.White,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = ChatTimeFormatter.formatShortTime(message.createdAt),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
          color = Color.White.copy(alpha = 0.62f),
          modifier = Modifier.align(Alignment.End),
        )
      }
    }
  }
}
