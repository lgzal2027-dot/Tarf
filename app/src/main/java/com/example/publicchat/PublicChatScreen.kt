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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import com.example.ui.theme.EmeraldFrameMid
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
  onOpenOnlineMembers: () -> Unit = {},
  onCloseOnlineMembers: () -> Unit = {},
  onOpenPrivateInbox: () -> Unit = {},
  onClosePrivateInbox: () -> Unit = {},
  onRefreshPrivateInbox: () -> Unit = {},
  onDismissMemberAction: () -> Unit = {},
  onRequestPrivateChatWithSelected: () -> Unit = {},
  onRespondPrivateRequest: (PrivateChatRequest, Boolean) -> Unit = { _, _ -> },
  onOpenAuthorizedConversation: (PrivateMemberConversation) -> Unit = {},
  onOpenMemberSettings: () -> Unit = {},
  onDismissMemberSettings: () -> Unit = {},
  onClearMemberSettingsError: () -> Unit = {},
  onSaveMemberSettings: (String, ChatColorOption) -> Unit = { _, _ -> },
  onDismissGuestReminder: () -> Unit = {},
  onDismissIncomingNotification: () -> Unit = {},
) {
  Dialog(
    onDismissRequest = {
      when {
        uiState.isPrivateChatOpen -> onClosePrivateChat()
        uiState.isMemberSettingsDialogOpen -> onDismissMemberSettings()
        uiState.selectedMemberForAction != null -> onDismissMemberAction()
        uiState.isOnlineMembersSheetOpen -> onCloseOnlineMembers()
        uiState.isPrivateInboxOpen -> onClosePrivateInbox()
        else -> onClosePublicChat()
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
        // Keep PublicChatScreen mounted underneath overlays & private chat to preserve scroll state
        PublicChatScreenContent(
          uiState = uiState,
          onSendPublicMessage = onSendPublicMessage,
          onLoadOlderPublic = onLoadOlderPublic,
          onRetryPublic = onRetryPublic,
          onParticipantClick = onParticipantClick,
          onClearPublicBanner = onClearPublicBanner,
          onClose = onClosePublicChat,
          onOpenOnlineMembers = onOpenOnlineMembers,
          onOpenPrivateInbox = onOpenPrivateInbox,
          onOpenMemberSettings = onOpenMemberSettings,
          onDismissGuestReminder = onDismissGuestReminder,
          onDismissIncomingNotification = onDismissIncomingNotification,
          onRespondPrivateRequest = onRespondPrivateRequest,
          onOpenAuthorizedConversation = onOpenAuthorizedConversation,
        )

        if (uiState.isOnlineMembersSheetOpen) {
          OnlineMembersSheet(
            members = uiState.onlineMembers,
            currentUid = uiState.registeredIdentity?.uid,
            currentGuestSessionId = uiState.guestSession?.sessionId,
            onMemberClick = { member -> onParticipantClick(member.toParticipant()) },
            onClose = onCloseOnlineMembers,
          )
        }

        if (uiState.isPrivateInboxOpen && uiState.isRegisteredUser) {
          PrivateInboxSheet(
            incomingRequests = uiState.pendingIncomingRequests,
            outgoingRequests = uiState.pendingOutgoingRequests,
            conversations = uiState.privateConversations,
            isLoading = uiState.isLoadingInbox,
            respondingRequestIds = uiState.respondingRequestIds,
            onRefresh = onRefreshPrivateInbox,
            onRespondRequest = onRespondPrivateRequest,
            onOpenConversation = onOpenAuthorizedConversation,
            onClose = onClosePrivateInbox,
          )
        }

        val memberActionTarget = uiState.selectedMemberForAction
        if (memberActionTarget != null) {
          val existingConversation =
            uiState.privateConversations.firstOrNull { it.partnerUid == memberActionTarget.senderUid }
          val pendingOutgoing =
            uiState.pendingOutgoingRequests.any { it.recipientUid == memberActionTarget.senderUid }
          MemberActionPopup(
            member = memberActionTarget,
            isViewerRegistered = uiState.isRegisteredUser,
            hasExistingConversation = existingConversation != null,
            hasPendingOutgoingRequest = pendingOutgoing,
            isBusy = uiState.isSendingPrivateRequest,
            onRequestPrivateChat = onRequestPrivateChatWithSelected,
            onDismiss = onDismissMemberAction,
          )
        }

        if (uiState.isMemberSettingsDialogOpen && uiState.isRegisteredUser) {
          MemberIdentitySettingsDialog(
            initialDisplayName =
              uiState.activeDisplayName.ifBlank { uiState.registeredIdentity?.displayName.orEmpty() },
            avatarUrl = uiState.registeredIdentity?.avatarUrl,
            initialColorKey = uiState.memberColorKey,
            errorMessage = uiState.memberSettingsError,
            isSaving = uiState.isSavingMemberSettings,
            onClearError = onClearMemberSettingsError,
            onSave = onSaveMemberSettings,
            onDismiss = onDismissMemberSettings,
          )
        }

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
  onOpenOnlineMembers: () -> Unit,
  onOpenPrivateInbox: () -> Unit,
  onOpenMemberSettings: () -> Unit,
  onDismissGuestReminder: () -> Unit,
  onDismissIncomingNotification: () -> Unit,
  onRespondPrivateRequest: (PrivateChatRequest, Boolean) -> Unit,
  onOpenAuthorizedConversation: (PrivateMemberConversation) -> Unit,
) {
  BackHandler(
    enabled =
      !uiState.isPrivateChatOpen &&
        !uiState.isOnlineMembersSheetOpen &&
        !uiState.isPrivateInboxOpen &&
        uiState.selectedMemberForAction == null &&
        !uiState.isMemberSettingsDialogOpen,
    onBack = onClose,
  )

  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  var draftMessage by remember { mutableStateOf("") }
  var isEmojiPickerOpen by remember { mutableStateOf(false) }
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
      isEmojiPickerOpen = false
      onSendPublicMessage(trimmed) {
        draftMessage = ""
      }
    }
  }

  val activeColor = Color(uiState.activeColorOption.argbHex)
  val connectedOnlineCount = uiState.onlineMembers.size.takeIf { it > 0 } ?: (uiState.onlineCount ?: 0)

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .testTag("public_chat_screen"),
  ) {
    // Modern Reference-Inspired Top Bar: Back + Title/Identity + Color Settings + Online Members + Private Inbox
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(Color(0xFF0D1224))
          .border(width = 0.7.dp, color = GlassBorder, shape = RoundedCornerShape(0.dp)),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          IconButton(
            onClick = onClose,
            modifier = Modifier.size(38.dp).testTag("close_public_chat_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "العودة للشاشة الرئيسية",
              tint = Color.White,
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "الدردشة العامة",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                  ),
              )
              LivePulseBadge(connectionState = uiState.connectionState)
            }
            val identityLabel =
              if (uiState.isRegisteredUser) {
                uiState.activeDisplayName.ifBlank { uiState.registeredIdentity?.displayName.orEmpty() }
              } else {
                "${uiState.activeDisplayName} (زائر)"
              }
            Text(
              text = identityLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
              color = activeColor,
            )
          }
        }

        // Right/End Action Cluster: Unified Name+Color Settings (registered) + Online Members + Private Inbox
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (uiState.isRegisteredUser) {
            Box(
              modifier =
                Modifier
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(activeColor.copy(alpha = 0.16f))
                  .border(1.dp, activeColor.copy(alpha = 0.65f), CircleShape)
                  .clickable(role = Role.Button, onClick = onOpenMemberSettings)
                  .testTag("member_identity_settings_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = PublicChatIcons.EditIdentity,
                contentDescription = "تعديل الاسم واللون",
                tint = activeColor,
                modifier = Modifier.size(19.dp),
              )
            }
          }

          // Online Members Button
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(CyanFrameStart.copy(alpha = 0.14f))
                .border(1.dp, CyanFrameStart.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onOpenOnlineMembers)
                .padding(horizontal = 9.dp, vertical = 6.dp)
                .testTag("online_members_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = PublicChatIcons.Group,
              contentDescription = "قائمة المتواجدين",
              tint = CyanFrameStart,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "$connectedOnlineCount",
              style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
              color = Color.White,
              modifier = Modifier.testTag("online_members_button_count"),
            )
          }

          // Private Messages Inbox Button with live red badge
          Box(
            modifier = Modifier.testTag("private_inbox_button_container"),
          ) {
            Row(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .background(PromoPurpleGlow.copy(alpha = 0.18f))
                  .border(1.dp, PromoPurpleGlow.copy(alpha = 0.48f), RoundedCornerShape(12.dp))
                  .clickable(role = Role.Button, onClick = onOpenPrivateInbox)
                  .padding(horizontal = 9.dp, vertical = 6.dp)
                  .testTag("private_inbox_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = PublicChatIcons.Mail,
                contentDescription = "الرسائل الخاصة",
                tint = Color(0xFFE9D5FF),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "الخاص",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
              )
            }

            if (uiState.totalPrivateBadgeCount > 0) {
              Box(
                modifier =
                  Modifier
                    .align(Alignment.TopEnd)
                    .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                    .clip(CircleShape)
                    .background(LiveRed)
                    .border(1.dp, Color(0xFF0D1224), CircleShape)
                    .padding(horizontal = 4.dp)
                    .testTag("private_inbox_badge"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = if (uiState.totalPrivateBadgeCount > 99) "99+" else "${uiState.totalPrivateBadgeCount}",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                )
              }
            }
          }
        }
      }
    }

    // Non-intrusive dismissible Guest Reminder Banner
    if (!uiState.isRegisteredUser && uiState.isGuestReminderVisible) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(CyanFrameStart.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("guest_reminder_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = TarfIcons.PersonAddAlt1,
          contentDescription = null,
          tint = CyanFrameStart,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = PublicChatViewModel.GUEST_REGISTER_REMINDER,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
          color = Color.White.copy(alpha = 0.88f),
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = onDismissGuestReminder,
          modifier = Modifier.size(24.dp).testTag("dismiss_guest_reminder_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "إخفاء التنبيه",
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }

    // Live Incoming Private Request / Status Notification Banner
    val liveNotification = uiState.incomingLiveNotification
    if (liveNotification != null) {
      val matchingPendingReq =
        liveNotification.requestId?.let { reqId ->
          uiState.pendingIncomingRequests.firstOrNull { it.id == reqId }
        }
      val matchingAcceptedConv =
        liveNotification.conversationId?.let { convId ->
          uiState.privateConversations.firstOrNull { it.id == convId }
        }

      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
              Brush.horizontalGradient(
                listOf(Color(0xFF2E1065).copy(alpha = 0.92f), Color(0xFF1E1B4B).copy(alpha = 0.95f)),
              ),
            )
            .border(1.dp, PromoPurpleGlow.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("live_chat_notification_banner"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = PublicChatIcons.Mail,
            contentDescription = null,
            tint = CyanFrameStart,
            modifier = Modifier.size(17.dp),
          )
          Text(
            text = liveNotification.body,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = onDismissIncomingNotification,
            modifier = Modifier.size(24.dp).testTag("dismiss_live_notification_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق الإشعار",
              tint = Color.White.copy(alpha = 0.7f),
              modifier = Modifier.size(15.dp),
            )
          }
        }

        if (matchingPendingReq != null) {
          val busy = matchingPendingReq.id in uiState.respondingRequestIds
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(CircleShape)
                  .background(EmeraldFrameMid)
                  .clickable(enabled = !busy, role = Role.Button) {
                    onRespondPrivateRequest(matchingPendingReq, true)
                  }
                  .padding(vertical = 7.dp)
                  .testTag("banner_accept_request_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Text(
                text = if (busy) "جارٍ القبول..." else "موافقة",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
              )
            }
            Row(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(CircleShape)
                  .background(LiveRed.copy(alpha = 0.22f))
                  .border(1.dp, LiveRed.copy(alpha = 0.6f), CircleShape)
                  .clickable(enabled = !busy, role = Role.Button) {
                    onRespondPrivateRequest(matchingPendingReq, false)
                  }
                  .padding(vertical = 7.dp)
                  .testTag("banner_reject_request_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Text(
                text = "رفض",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
            }
          }
        } else if (matchingAcceptedConv != null) {
          Row(
            modifier =
              Modifier
                .clip(CircleShape)
                .background(CyanFrameStart.copy(alpha = 0.20f))
                .border(1.dp, CyanFrameStart.copy(alpha = 0.6f), CircleShape)
                .clickable(role = Role.Button) {
                  onDismissIncomingNotification()
                  onOpenAuthorizedConversation(matchingAcceptedConv)
                }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = "فتح المحادثة الخاصة",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = CyanFrameStart,
            )
          }
        }
      }
    }

    // Connection status strip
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

    // Info / Error banner
    val bannerText = uiState.publicErrorMessage ?: uiState.publicInfoBanner
    val isBannerError = uiState.publicErrorMessage != null
    if (!bannerText.isNullOrBlank()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (isBannerError) LiveRed.copy(alpha = 0.18f) else CyanFrameStart.copy(alpha = 0.15f),
            )
            .border(
              1.dp,
              if (isBannerError) LiveRed.copy(alpha = 0.5f) else CyanFrameStart.copy(alpha = 0.45f),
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
          tint = if (isBannerError) LiveRed else CyanFrameStart,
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

    // Public Messages List — Compact modern rows separated by subtle dividers
    Box(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth(),
    ) {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("public_chat_messages_list"),
        contentPadding = PaddingValues(vertical = 6.dp),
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
              modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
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
          PublicChatCompactRow(
            message = msg,
            isMine = isMine,
            onSenderClick = {
              if (!isMine) {
                onParticipantClick(msg.toParticipant())
              }
            },
          )
          HorizontalDivider(
            color = Color.White.copy(alpha = 0.06f),
            thickness = 0.6.dp,
            modifier = Modifier.padding(horizontal = 14.dp),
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

    // Fixed Bottom Composer Bar: Collapsible Emoji Picker + Emoji Button + Rounded Input + Paper-Plane Send
    // (Attachment button intentionally hidden because full attachment delivery is not enabled)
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
            if (draftMessage.length + emoji.length <= PublicChatValidators.MAX_PUBLIC_MESSAGE_LENGTH) {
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
        // Emoji toggle button
        Box(
          modifier =
            Modifier
              .size(42.dp)
              .clip(CircleShape)
              .background(if (isEmojiPickerOpen) activeColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f))
              .border(
                1.dp,
                if (isEmojiPickerOpen) activeColor.copy(alpha = 0.65f) else GlassBorder,
                CircleShape,
              )
              .clickable(role = Role.Button) { isEmojiPickerOpen = !isEmojiPickerOpen }
              .testTag("public_chat_emoji_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = PublicChatIcons.Mood,
            contentDescription = "الإيموجي",
            tint = if (isEmojiPickerOpen) activeColor else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(21.dp),
          )
        }

        // Rounded message input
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
              text = "اكتب رسالة...",
              color = Color.White.copy(alpha = 0.45f),
            )
          },
          maxLines = 3,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { submit() }),
          shape = RoundedCornerShape(26.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = activeColor,
              unfocusedTextColor = activeColor,
              focusedBorderColor = activeColor,
              unfocusedBorderColor = GlassBorder,
              cursorColor = activeColor,
              focusedContainerColor = Color.White.copy(alpha = 0.05f),
              unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
            ),
          modifier = Modifier.weight(1f).testTag("public_chat_input"),
        )

        // Paper-plane Send button
        val canSend = draftMessage.trim().isNotEmpty() && !uiState.isSendingPublic
        Box(
          modifier =
            Modifier
              .size(46.dp)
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

/**
 * Compact reference-inspired message row:
 * Avatar beside message, colored sender name + role chip + timestamp, colored message body,
 * subtle highlight for current user's own messages (no oversized cards).
 */
@Composable
private fun PublicChatCompactRow(
  message: PublicChatMessage,
  isMine: Boolean,
  onSenderClick: () -> Unit,
) {
  val isRegisteredSender = message.senderType == PublicChatSenderType.REGISTERED
  val memberColor = Color(message.colorOption.argbHex)
  val rowBackground = if (isMine) memberColor.copy(alpha = 0.08f) else Color.Transparent

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(rowBackground)
        .padding(horizontal = 12.dp, vertical = 9.dp)
        .testTag("public_chat_message_row_${message.id}"),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    ChatAvatarCircle(
      displayName = message.displayName,
      avatarUrl = message.avatarUrl,
      isRegistered = isRegisteredSender,
      size = 38.dp,
      accentColor = memberColor,
      modifier =
        Modifier
          .then(
            if (!isMine) {
              Modifier
                .clickable(role = Role.Button, onClick = onSenderClick)
                .testTag("public_chat_avatar_${message.id}")
            } else {
              Modifier
            },
          ),
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(6.dp))
              .then(
                if (!isMine) {
                  Modifier
                    .clickable(role = Role.Button, onClick = onSenderClick)
                    .testTag("public_chat_sender_${message.id}")
                } else {
                  Modifier
                },
              ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = if (isMine) "${message.displayName} (أنت)" else message.displayName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style =
              MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = memberColor,
              ),
          )
          if (isRegisteredSender) {
            Text(
              text = "عضو",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = CyanFrameStart,
                ),
              modifier =
                Modifier
                  .clip(CircleShape)
                  .background(CyanFrameStart.copy(alpha = 0.14f))
                  .padding(horizontal = 6.dp, vertical = 1.dp),
            )
          } else {
            Text(
              text = "زائر",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontSize = 9.sp,
                  color = Color.White.copy(alpha = 0.55f),
                ),
              modifier =
                Modifier
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.08f))
                  .padding(horizontal = 6.dp, vertical = 1.dp),
            )
          }
        }

        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = ChatTimeFormatter.formatShortTime(message.createdAt),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color = Color.White.copy(alpha = 0.45f),
        )
      }

      Text(
        text = message.body,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
        color = memberColor.copy(alpha = 0.95f),
      )
    }
  }
}

/**
 * Online Members List sheet/modal.
 * Clicking X closes ONLY this list and NEVER exits the user's chat session.
 */
@Composable
private fun OnlineMembersSheet(
  members: List<OnlineChatMember>,
  currentUid: String?,
  currentGuestSessionId: String?,
  onMemberClick: (OnlineChatMember) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(onBack = onClose)

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.62f))
        .clickable(onClick = onClose)
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 14.dp, vertical = 22.dp)
        .testTag("online_members_sheet"),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .fillMaxHeight(0.78f)
          .clip(RoundedCornerShape(22.dp))
          .border(1.2.dp, CyanFrameStart.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
          .clickable(enabled = false) {},
      color = MidnightBottom,
      shape = RoundedCornerShape(22.dp),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header with clear X button closing ONLY the members list
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(Color.Black.copy(alpha = 0.28f))
              .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = PublicChatIcons.Group,
              contentDescription = null,
              tint = CyanFrameStart,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "الأعضاء المتواجدون الآن (${members.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          }

          IconButton(
            onClick = onClose,
            modifier =
              Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .testTag("close_online_members_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق قائمة المتواجدين",
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        if (members.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "لا يوجد أعضاء متصلون داخل الغرفة حالياً.",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.7f),
              textAlign = TextAlign.Center,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("online_members_list"),
            contentPadding = PaddingValues(vertical = 8.dp),
          ) {
            items(items = members, key = { it.presenceKey }) { member ->
              val isSelf =
                (currentUid != null && member.senderUid == currentUid) ||
                  (currentUid == null && currentGuestSessionId != null && member.guestSessionId == currentGuestSessionId)
              val memberColor = Color(member.colorOption.argbHex)
              val isRegistered = member.senderType == PublicChatSenderType.REGISTERED

              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .then(
                      if (!isSelf) {
                        Modifier.clickable(role = Role.Button) { onMemberClick(member) }
                      } else {
                        Modifier
                      },
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("online_member_row_${member.presenceKey}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box {
                  ChatAvatarCircle(
                    displayName = member.displayName,
                    avatarUrl = member.avatarUrl,
                    isRegistered = isRegistered,
                    size = 42.dp,
                    accentColor = memberColor,
                  )
                  Box(
                    modifier =
                      Modifier
                        .align(Alignment.BottomEnd)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(LiveGreen)
                        .border(1.5.dp, MidnightBottom, CircleShape),
                  )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = if (isSelf) "${member.displayName} (أنت)" else member.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style =
                      MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = memberColor,
                      ),
                  )
                  Text(
                    text = if (isRegistered) "عضو مسجل • متصل الآن" else "زائر • متصل الآن",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f),
                  )
                }

                if (!isSelf && isRegistered) {
                  Text(
                    text = "مراسلة",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = CyanFrameStart,
                    modifier =
                      Modifier
                        .clip(CircleShape)
                        .background(CyanFrameStart.copy(alpha = 0.14f))
                        .border(1.dp, CyanFrameStart.copy(alpha = 0.4f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
              HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 0.6.dp)
            }
          }
        }
      }
    }
  }
}

/**
 * Member Action Popup shown before initiating private chat.
 * Never opens private chat directly without an explicit request & recipient approval (unless already authorized).
 */
@Composable
private fun MemberActionPopup(
  member: PublicChatParticipant,
  isViewerRegistered: Boolean,
  hasExistingConversation: Boolean,
  hasPendingOutgoingRequest: Boolean,
  isBusy: Boolean,
  onRequestPrivateChat: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(enabled = !isBusy, onBack = onDismiss)
  val memberColor = Color(member.colorOption.argbHex)
  val isTargetRegistered = member.canReceivePrivateChat

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.65f))
        .clickable(enabled = !isBusy, onClick = onDismiss)
        .padding(horizontal = 24.dp)
        .testTag("member_action_dialog"),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(24.dp))
          .border(1.2.dp, memberColor.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
          .clickable(enabled = false) {},
      color = MidnightBottom,
      shape = RoundedCornerShape(24.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        ChatAvatarCircle(
          displayName = member.displayName,
          avatarUrl = member.avatarUrl,
          isRegistered = isTargetRegistered,
          size = 66.dp,
          accentColor = memberColor,
        )

        Text(
          text = member.displayName,
          style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
          color = memberColor,
          textAlign = TextAlign.Center,
        )

        Text(
          text = if (isTargetRegistered) "عضو مسجل في تعارف" else "زائر في الدردشة العامة",
          style = MaterialTheme.typography.labelMedium,
          color = if (isTargetRegistered) CyanFrameStart else Color.White.copy(alpha = 0.68f),
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (isTargetRegistered) CyanFrameStart.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.08f))
              .padding(horizontal = 12.dp, vertical = 4.dp),
        )

        val helperNote =
          when {
            !isTargetRegistered -> "المراسلة الخاصة متاحة بين الأعضاء المسجلين فقط."
            !isViewerRegistered -> "سجّل الدخول بحسابك لتتمكن من إرسال طلب مراسلة خاصة."
            hasExistingConversation -> "لديك محادثة خاصة مفعّلة مع هذا العضو."
            hasPendingOutgoingRequest -> "تم إرسال طلب مراسلة لهذا العضو وبانتظار موافقته."
            else -> "سيتم إرسال طلب مراسلة خاصة أولاً، ولا تبدأ المحادثة إلا بعد موافقة الطرف الآخر."
          }

        Text(
          text = helperNote,
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.75f),
          textAlign = TextAlign.Center,
        )

        if (isTargetRegistered) {
          val ctaEnabled = !isBusy && !hasPendingOutgoingRequest
          val ctaLabel =
            when {
              isBusy -> "جارٍ الإرسال..."
              hasExistingConversation -> "فتح المحادثة الخاصة"
              hasPendingOutgoingRequest -> "الطلب قيد الانتظار"
              else -> "طلب مراسلة خاصة"
            }
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp)
                .alpha(if (ctaEnabled) 1f else 0.55f)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF7C3AED), PromoPurpleGlow, CyanFrameStart)))
                .clickable(enabled = ctaEnabled, role = Role.Button, onClick = onRequestPrivateChat)
                .padding(horizontal = 16.dp, vertical = 11.dp)
                .testTag("request_private_chat_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            if (isBusy) {
              CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
            } else {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
              text = ctaLabel,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          }
        }

        Text(
          text = "إغلاق",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = Color.White.copy(alpha = 0.78f),
          modifier =
            Modifier
              .clip(CircleShape)
              .clickable(enabled = !isBusy, role = Role.Button, onClick = onDismiss)
              .padding(horizontal = 24.dp, vertical = 8.dp)
              .testTag("close_member_action_button"),
        )
      }
    }
  }
}

/**
 * Private Messages Inbox Sheet with 2 tabs:
 * 1) طلبات المراسلة (Incoming pending with Approve/Reject + Outgoing pending)
 * 2) المحادثات الخاصة (Active conversations with avatar, colored name, preview, time, unread count)
 */
@Composable
private fun PrivateInboxSheet(
  incomingRequests: List<PrivateChatRequest>,
  outgoingRequests: List<PrivateChatRequest>,
  conversations: List<PrivateMemberConversation>,
  isLoading: Boolean,
  respondingRequestIds: Set<String>,
  onRefresh: () -> Unit,
  onRespondRequest: (PrivateChatRequest, Boolean) -> Unit,
  onOpenConversation: (PrivateMemberConversation) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(onBack = onClose)
  var selectedTab by remember { mutableIntStateOf(if (incomingRequests.isNotEmpty()) 0 else 1) }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.62f))
        .clickable(onClick = onClose)
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 20.dp)
        .testTag("private_inbox_sheet"),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .fillMaxHeight(0.82f)
          .clip(RoundedCornerShape(22.dp))
          .border(1.2.dp, PromoPurpleGlow.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
          .clickable(enabled = false) {},
      color = MidnightBottom,
      shape = RoundedCornerShape(22.dp),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(Color.Black.copy(alpha = 0.28f))
              .padding(horizontal = 14.dp, vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = PublicChatIcons.Mail,
              contentDescription = null,
              tint = PromoPurpleGlow,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "صندوق الرسائل الخاصة",
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
              onClick = onRefresh,
              modifier = Modifier.size(34.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "تحديث",
                tint = CyanFrameStart,
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = onClose,
              modifier =
                Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.10f))
                  .testTag("close_private_inbox_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "إغلاق صندوق الرسائل",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        // Two Tabs: طلبات المراسلة | المحادثات الخاصة
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(Color.White.copy(alpha = 0.06f))
              .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          InboxTabButton(
            title = "طلبات المراسلة",
            badgeCount = incomingRequests.size,
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            modifier = Modifier.weight(1f).testTag("inbox_tab_requests"),
          )
          val unreadSum = conversations.sumOf { it.unreadCount.coerceAtLeast(0) }
          InboxTabButton(
            title = "المحادثات الخاصة",
            badgeCount = unreadSum,
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            modifier = Modifier.weight(1f).testTag("inbox_tab_conversations"),
          )
        }

        if (isLoading && incomingRequests.isEmpty() && conversations.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = PromoPurpleGlow, strokeWidth = 2.5.dp)
          }
        } else if (selectedTab == 0) {
          // Tab 1: Private Chat Requests
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("inbox_requests_list"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (incomingRequests.isEmpty() && outgoingRequests.isEmpty()) {
              item(key = "requests_empty") {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "لا توجد طلبات مراسلة خاصة معلّقة حالياً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }

            if (incomingRequests.isNotEmpty()) {
              item(key = "incoming_header") {
                Text(
                  text = "طلبات واردة (${incomingRequests.size})",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = CyanFrameStart,
                )
              }
              items(items = incomingRequests, key = { it.id }) { req ->
                val busy = req.id in respondingRequestIds
                val senderColor = Color(ChatColorOption.fromKey(req.senderColorKey).argbHex)
                Column(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(16.dp))
                      .background(Color.White.copy(alpha = 0.06f))
                      .border(1.dp, senderColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                      .padding(12.dp)
                      .testTag("incoming_request_card_${req.id}"),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    ChatAvatarCircle(
                      displayName = req.senderName,
                      avatarUrl = req.senderAvatarUrl,
                      isRegistered = true,
                      size = 42.dp,
                      accentColor = senderColor,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = req.senderName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = senderColor,
                      )
                      Text(
                        text = "لديك طلب مراسلة خاصة من ${req.senderName}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                      )
                    }
                    Text(
                      text = ChatTimeFormatter.formatShortTime(req.createdAt),
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                      color = Color.White.copy(alpha = 0.5f),
                    )
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Row(
                      modifier =
                        Modifier
                          .weight(1f)
                          .clip(CircleShape)
                          .background(EmeraldFrameMid)
                          .clickable(enabled = !busy, role = Role.Button) { onRespondRequest(req, true) }
                          .padding(vertical = 8.dp)
                          .testTag("accept_request_${req.id}"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.Center,
                    ) {
                      Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = if (busy) "جارٍ القبول..." else "موافقة",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                      )
                    }

                    Row(
                      modifier =
                        Modifier
                          .weight(1f)
                          .clip(CircleShape)
                          .background(LiveRed.copy(alpha = 0.22f))
                          .border(1.dp, LiveRed.copy(alpha = 0.55f), CircleShape)
                          .clickable(enabled = !busy, role = Role.Button) { onRespondRequest(req, false) }
                          .padding(vertical = 8.dp)
                          .testTag("reject_request_${req.id}"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.Center,
                    ) {
                      Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = "رفض",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                      )
                    }
                  }
                }
              }
            }

            if (outgoingRequests.isNotEmpty()) {
              item(key = "outgoing_header") {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "طلبات أرسلتها بانتظار الموافقة (${outgoingRequests.size})",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White.copy(alpha = 0.7f),
                )
              }
              items(items = outgoingRequests, key = { it.id }) { req ->
                val recipientColor = Color(ChatColorOption.fromKey(req.recipientColorKey).argbHex)
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .background(Color.White.copy(alpha = 0.04f))
                      .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  ChatAvatarCircle(
                    displayName = req.recipientName,
                    avatarUrl = req.recipientAvatarUrl,
                    isRegistered = true,
                    size = 38.dp,
                    accentColor = recipientColor,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = req.recipientName,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                      color = recipientColor,
                    )
                    Text(
                      text = "بانتظار رد العضو على طلبك",
                      style = MaterialTheme.typography.labelSmall,
                      color = WarmAmber,
                    )
                  }
                }
              }
            }
          }
        } else {
          // Tab 2: Active Private Conversations
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("inbox_conversations_list"),
            contentPadding = PaddingValues(vertical = 4.dp),
          ) {
            if (conversations.isEmpty()) {
              item(key = "conversations_empty") {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 24.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "لا توجد محادثات خاصة مفعّلة بعد — اضغط على أي عضو مسجل لإرسال طلب مراسلة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }

            items(items = conversations, key = { it.id }) { conv ->
              val partnerColor = Color(conv.partnerColorOption.argbHex)
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpenConversation(conv) }
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .testTag("private_conversation_row_${conv.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                ChatAvatarCircle(
                  displayName = conv.partnerName,
                  avatarUrl = conv.partnerAvatarUrl,
                  isRegistered = true,
                  size = 44.dp,
                  accentColor = partnerColor,
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = conv.partnerName,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
                      color = partnerColor,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = ChatTimeFormatter.formatShortTime(conv.lastMessageAt),
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                      color = Color.White.copy(alpha = 0.5f),
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = conv.lastMessagePreview.ifBlank { "بدأت المحادثة الخاصة — اكتب أول رسالة" },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      style = MaterialTheme.typography.bodySmall,
                      color = if (conv.unreadCount > 0) Color.White else Color.White.copy(alpha = 0.65f),
                      modifier = Modifier.weight(1f),
                    )
                    if (conv.unreadCount > 0) {
                      Spacer(modifier = Modifier.width(8.dp))
                      Box(
                        modifier =
                          Modifier
                            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                            .clip(CircleShape)
                            .background(LiveRed)
                            .padding(horizontal = 5.dp)
                            .testTag("conversation_unread_${conv.id}"),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = "${conv.unreadCount}",
                          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                          color = Color.White,
                        )
                      }
                    }
                  }
                }
              }
              HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 0.6.dp)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun InboxTabButton(
  title: String,
  badgeCount: Int,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .background(if (selected) PromoPurpleGlow.copy(alpha = 0.35f) else Color.Transparent)
        .border(
          width = if (selected) 1.dp else 0.dp,
          color = if (selected) PromoPurpleGlow.copy(alpha = 0.7f) else Color.Transparent,
          shape = RoundedCornerShape(10.dp),
        )
        .clickable(role = Role.Tab, onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Text(
      text = title,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium),
      color = if (selected) Color.White else Color.White.copy(alpha = 0.70f),
    )
    if (badgeCount > 0) {
      Spacer(modifier = Modifier.width(5.dp))
      Box(
        modifier =
          Modifier
            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
            .clip(CircleShape)
            .background(LiveRed)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "$badgeCount",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold),
          color = Color.White,
        )
      }
    }
  }
}

/**
 * Unified Registered Member Identity Settings Dialog:
 * edits chat display name + curated 10-color palette with real-time live preview
 * and saves both atomically to Supabase (without touching Firebase Auth credentials).
 */
@Composable
internal fun MemberIdentitySettingsDialog(
  initialDisplayName: String,
  avatarUrl: String?,
  initialColorKey: String,
  errorMessage: String?,
  isSaving: Boolean,
  onClearError: () -> Unit,
  onSave: (String, ChatColorOption) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(enabled = !isSaving, onBack = onDismiss)
  var nameInput by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }
  var selectedOption by remember(initialColorKey) { mutableStateOf(ChatColorOption.fromKey(initialColorKey)) }
  val previewColor = Color(selectedOption.argbHex)
  val livePreviewName = nameInput.trim().ifBlank { "عضو" }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .padding(horizontal = 0.dp)
        .testTag("member_identity_settings_dialog"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .background(Color.Black.copy(alpha = 0.68f))
          .clickable(enabled = !isSaving, onClick = onDismiss),
    )
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 24.dp)
          .clip(RoundedCornerShape(24.dp))
          .border(1.2.dp, previewColor.copy(alpha = 0.65f), RoundedCornerShape(24.dp)),
      color = MidnightBottom,
      shape = RoundedCornerShape(24.dp),
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "تعديل الاسم واللون",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
            Text(
              text = "يُحفظ لحسابك في الدردشة العامة فقط",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.62f),
            )
          }
          IconButton(
            onClick = onDismiss,
            enabled = !isSaving,
            modifier = Modifier.size(36.dp).testTag("close_member_settings_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White.copy(alpha = 0.78f))
          }
        }

        // Display name input field
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "الاسم المعروض في الدردشة",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White.copy(alpha = 0.88f),
            )
            Text(
              text = "${nameInput.trim().length}/${PublicChatValidators.MAX_NICKNAME_LENGTH}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.55f),
            )
          }

          OutlinedTextField(
            value = nameInput,
            onValueChange = { next ->
              if (next.length <= PublicChatValidators.MAX_NICKNAME_LENGTH) {
                nameInput = next
                if (errorMessage != null) onClearError()
              }
            },
            enabled = !isSaving,
            singleLine = true,
            isError = !errorMessage.isNullOrBlank(),
            placeholder = {
              Text(
                text = "اكتب الاسم المعروض...",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.42f),
              )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(nameInput, selectedOption) }),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = previewColor,
                unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                errorBorderColor = LiveRed,
                focusedContainerColor = Color.White.copy(alpha = 0.05f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                cursorColor = previewColor,
              ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("member_settings_name_input"),
          )
        }

        if (!errorMessage.isNullOrBlank()) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LiveRed.copy(alpha = 0.16f))
                .border(1.dp, LiveRed.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .testTag("member_settings_error"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
              color = Color(0xFFFECACA),
            )
          }
        }

        // Color palette selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "لون الاسم والرسائل",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White.copy(alpha = 0.88f),
            )
            Text(
              text = selectedOption.labelAr,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = previewColor,
              modifier = Modifier.testTag("member_settings_selected_color_label"),
            )
          }

          ChatColorPaletteRow(
            selectedKey = selectedOption.key,
            onSelect = {
              selectedOption = it
              if (errorMessage != null) onClearError()
            },
            enabled = !isSaving,
          )
        }

        // Real-time live preview
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "معاينة مباشرة",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White.copy(alpha = 0.65f),
          )
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.34f))
                .border(1.dp, previewColor.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                .padding(12.dp)
                .testTag("member_settings_live_preview"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ChatAvatarCircle(
              displayName = livePreviewName,
              avatarUrl = avatarUrl,
              isRegistered = true,
              size = 40.dp,
              accentColor = previewColor,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = livePreviewName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = previewColor,
                modifier = Modifier.testTag("member_settings_preview_name"),
              )
              Text(
                text = "سيظهر اسمك وجميع رسائلك الجديدة بهذا الشكل.",
                style = MaterialTheme.typography.bodySmall,
                color = previewColor.copy(alpha = 0.94f),
              )
            }
          }
        }

        // Single Save Button
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 48.dp)
              .clip(CircleShape)
              .background(Brush.horizontalGradient(listOf(Color(0xFF7C3AED), PromoPurpleGlow, VibrantPink)))
              .clickable(enabled = !isSaving, role = Role.Button) { onSave(nameInput, selectedOption) }
              .padding(vertical = 12.dp)
              .testTag("save_member_settings_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          if (isSaving) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(
            text = if (isSaving) "جارٍ الحفظ..." else "حفظ التعديلات",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        }
      }
    }
  }
}
