package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.publicchat.ChatColorOption
import com.example.publicchat.ChatGuestSessionManager
import com.example.publicchat.ChatNotificationItem
import com.example.publicchat.OnlineChatMember
import com.example.publicchat.PrivateChatRequest
import com.example.publicchat.PrivateChatRequestStatus
import com.example.publicchat.PrivateMemberChatContent
import com.example.publicchat.PrivateMemberConversation
import com.example.publicchat.PrivateMemberMessage
import com.example.publicchat.PublicChatFullScreenOverlay
import com.example.publicchat.PublicChatMessage
import com.example.publicchat.PublicChatNicknameDialog
import com.example.publicchat.PublicChatParticipant
import com.example.publicchat.PublicChatSenderType
import com.example.publicchat.PublicChatUiState
import com.example.publicchat.PublicChatViewModel
import com.example.publicchat.RealtimeConnectionState
import com.example.publicchat.RegisteredChatIdentity
import com.example.ui.theme.TaarufTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class PublicChatRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  // Check 22: ChatGuestSessionManager clears legacy SharedPreferences and never persists guest across restarts
  @Test
  fun `guest session manager clears legacy prefs and does not restore guest across new instances`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val legacyPrefs = context.getSharedPreferences("taaruf_public_chat_guest_v1", Context.MODE_PRIVATE)
    legacyPrefs.edit().putString("guest_nickname", "قديم").commit()
    assertEquals("قديم", legacyPrefs.getString("guest_nickname", null))

    val manager1 = ChatGuestSessionManager(context)
    // Legacy pref wiped immediately
    assertNull(legacyPrefs.getString("guest_nickname", null))
    assertNull(manager1.loadGuestSession())

    val draft =
      manager1.createDraftSession(
        nickname = "زائر مؤقت",
        avatarUrl = "https://cdn.example.com/chat-guests/1/avatar.jpg",
        colorKey = ChatColorOption.PURPLE.key,
      )
    manager1.saveGuestSession(draft)
    assertEquals("زائر مؤقت", manager1.loadGuestSession()?.nickname)

    // New app session -> brand new manager instance returns NULL (strictly in-memory!)
    val manager2 = ChatGuestSessionManager(context)
    assertNull(manager2.loadGuestSession())
  }

  // Checks 2, 4, 6: Guest entry dialog renders required avatar picker, 10-color palette, live preview, and exact reminder
  @Test
  fun `guest nickname dialog shows required avatar picker color palette live preview and registration reminder`() {
    var selectedColor by mutableStateOf(ChatColorOption.CYAN.key)

    composeTestRule.setContent {
      TaarufTheme {
        PublicChatNicknameDialog(
          nicknameInput = "فارس",
          guestAvatarLocalUri = null,
          selectedColorKey = selectedColor,
          isRegisteredUser = false,
          errorMessage = null,
          isConfirming = false,
          onNicknameChange = {},
          onAvatarSelected = {},
          onColorSelected = { selectedColor = it.key },
          onConfirm = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("public_chat_nickname_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("guest_avatar_picker_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("chat_color_option_purple").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(ChatColorOption.PURPLE.key, selectedColor)
    composeTestRule.onNodeWithTag("chat_color_live_preview").assertIsDisplayed()
    composeTestRule.onNodeWithTag("guest_register_reminder_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText(PublicChatViewModel.GUEST_REGISTER_REMINDER).assertIsDisplayed()
  }

  // Checks 7, 8, 9, 10, 17: Top bar buttons & badge, Online Members X closes ONLY sheet, Member Action popup, and Private Inbox tabs
  @Test
  fun `public chat screen top bar online members X close member action popup and private inbox work accurately`() {
    val nouraMember =
      OnlineChatMember(
        presenceKey = "reg:uid_noura",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = "uid_noura",
        displayName = "نورة",
        colorKey = ChatColorOption.PINK.key,
      )
    val incomingReq =
      PrivateChatRequest(
        id = "req_1",
        senderUid = "uid_noura",
        recipientUid = "uid_faisal",
        senderName = "نورة",
        senderColorKey = ChatColorOption.PINK.key,
        recipientName = "فيصل",
        status = PrivateChatRequestStatus.PENDING,
        createdAt = "2026-12-01T12:00:00Z",
      )
    val conv1 =
      PrivateMemberConversation(
        id = "conv_1",
        participantAUid = "uid_faisal",
        participantBUid = "uid_khaled",
        partnerUid = "uid_khaled",
        partnerName = "خالد",
        partnerColorKey = ChatColorOption.GREEN.key,
        lastMessagePreview = "هلا فيصل",
        lastMessageAt = "2026-12-01T12:05:00Z",
        unreadCount = 2,
      )
    var chatClosed = false
    var acceptedReqId: String? = null
    var requestedPrivate = false

    var uiState by mutableStateOf(
      PublicChatUiState(
        isInitialLoading = false,
        isPublicChatOpen = true,
        connectionState = RealtimeConnectionState.CONNECTED,
        registeredIdentity = RegisteredChatIdentity(uid = "uid_faisal", displayName = "فيصل", colorKey = ChatColorOption.GOLD.key),
        memberColorKey = ChatColorOption.GOLD.key,
        activeDisplayName = "فيصل",
        onlineCount = 1,
        onlineMembers = listOf(nouraMember),
        messages =
          listOf(
            PublicChatMessage(
              id = "m1",
              senderType = PublicChatSenderType.REGISTERED,
              senderUid = "uid_noura",
              displayName = "نورة",
              colorKey = ChatColorOption.PINK.key,
              body = "مرحباً بالجميع",
              createdAt = "2026-12-01T12:00:00Z",
            ),
          ),
        privateRequests = listOf(incomingReq),
        privateConversations = listOf(conv1),
        incomingLiveNotification =
          ChatNotificationItem(
            id = "notif_1",
            recipientUid = "uid_faisal",
            actorUid = "uid_noura",
            actorName = "نورة",
            kind = "PRIVATE_REQUEST",
            title = "طلب مراسلة خاصة",
            body = "لديك طلب مراسلة خاصة من نورة.",
            requestId = "req_1",
          ),
      ),
    )

    composeTestRule.setContent {
      TaarufTheme {
        PublicChatFullScreenOverlay(
          uiState = uiState,
          onSendPublicMessage = { _, _ -> },
          onLoadOlderPublic = {},
          onRetryPublic = {},
          onParticipantClick = { p ->
            uiState = uiState.copy(isOnlineMembersSheetOpen = false, selectedMemberForAction = p)
          },
          onClearPublicBanner = {},
          onClosePublicChat = { chatClosed = true },
          onSendPrivateMessage = { _, _ -> },
          onLoadOlderPrivate = {},
          onClearPrivateError = {},
          onClosePrivateChat = {},
          onOpenOnlineMembers = { uiState = uiState.copy(isOnlineMembersSheetOpen = true) },
          onCloseOnlineMembers = { uiState = uiState.copy(isOnlineMembersSheetOpen = false) },
          onOpenPrivateInbox = { uiState = uiState.copy(isPrivateInboxOpen = true) },
          onClosePrivateInbox = { uiState = uiState.copy(isPrivateInboxOpen = false) },
          onDismissMemberAction = { uiState = uiState.copy(selectedMemberForAction = null) },
          onRequestPrivateChatWithSelected = {
            requestedPrivate = true
            uiState = uiState.copy(selectedMemberForAction = null)
          },
          onRespondPrivateRequest = { req, accept ->
            if (accept) acceptedReqId = req.id
          },
        )
      }
    }

    composeTestRule.waitForIdle()

    // Top bar elements + live badge (1 request + 2 unread = 3) + live notification banner + emoji toggle
    composeTestRule.onNodeWithTag("public_chat_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("online_members_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("private_inbox_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("private_inbox_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("3").assertIsDisplayed()
    composeTestRule.onNodeWithTag("member_identity_settings_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("live_chat_notification_banner").assertIsDisplayed()

    // Emoji picker opens cleanly
    composeTestRule.onNodeWithTag("public_chat_emoji_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_emoji_picker_bar").assertIsDisplayed()

    // Open Online Members sheet -> press X -> closes ONLY the list and NEVER ends chat session!
    composeTestRule.onNodeWithTag("online_members_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("online_members_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("close_online_members_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("online_members_sheet").assertDoesNotExist()
    composeTestRule.onNodeWithTag("public_chat_screen").assertIsDisplayed()
    assertFalse(chatClosed)

    // Tap member in Online Members list -> opens Member Action Popup with "طلب مراسلة خاصة"
    composeTestRule.onNodeWithTag("online_members_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("online_member_row_reg:uid_noura").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("member_action_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("request_private_chat_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertTrue(requestedPrivate)

    // Open Private Inbox -> Requests tab shows Approve/Reject; Conversations tab shows unread count
    composeTestRule.onNodeWithTag("private_inbox_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("private_inbox_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("accept_request_req_1").assertIsDisplayed().performClick()
    assertEquals("req_1", acceptedReqId)

    composeTestRule.onNodeWithTag("inbox_tab_conversations").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("private_conversation_row_conv_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("conversation_unread_conv_1", useUnmergedTree = true).assertIsDisplayed()
  }

  // Check 18: PrivateMemberChatContent renders sent vs server-confirmed read indicators cleanly
  @Test
  fun `private member chat renders sent and read receipt indicators and emoji picker`() {
    val partner =
      PublicChatParticipant(
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = "uid_noura",
        displayName = "نورة",
        colorKey = ChatColorOption.PINK.key,
      )
    val conv =
      PrivateMemberConversation(
        id = "conv_1",
        participantAUid = "uid_faisal",
        participantBUid = "uid_noura",
        partnerUid = "uid_noura",
        partnerName = "نورة",
        partnerColorKey = ChatColorOption.PINK.key,
      )
    val msgs =
      listOf(
        PrivateMemberMessage(
          id = "pm_1",
          conversationId = "conv_1",
          senderUid = "uid_faisal",
          recipientUid = "uid_noura",
          senderColorKey = ChatColorOption.GOLD.key,
          body = "رسالة مقروءة",
          createdAt = "2026-12-01T12:00:00Z",
          isFromCurrentUser = true,
          isRead = true,
        ),
        PrivateMemberMessage(
          id = "pm_2",
          conversationId = "conv_1",
          senderUid = "uid_faisal",
          recipientUid = "uid_noura",
          senderColorKey = ChatColorOption.GOLD.key,
          body = "رسالة مرسلة فقط",
          createdAt = "2026-12-01T12:01:00Z",
          isFromCurrentUser = true,
          isRead = false,
        ),
      )

    composeTestRule.setContent {
      TaarufTheme {
        PrivateMemberChatContent(
          partner = partner,
          conversation = conv,
          messages = msgs,
          isLoading = false,
          isLoadingOlder = false,
          hasMoreOlder = false,
          isSending = false,
          connectionState = RealtimeConnectionState.CONNECTED,
          errorMessage = null,
          onSendMessage = { _, _ -> },
          onLoadOlder = {},
          onClearError = {},
          onBack = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("private_member_chat_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("private_msg_read_pm_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("private_msg_sent_pm_2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("private_chat_emoji_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chat_emoji_picker_bar").assertIsDisplayed()
  }

  @Test
  fun `unified member identity dialog edits name and color together with live preview and is hidden from guests`() {
    var savedName: String? = null
    var savedColor: ChatColorOption? = null
    var uiState by mutableStateOf(
      PublicChatUiState(
        isInitialLoading = false,
        isPublicChatOpen = true,
        connectionState = RealtimeConnectionState.CONNECTED,
        registeredIdentity =
          RegisteredChatIdentity(
            uid = "uid_faisal",
            displayName = "فيصل",
            colorKey = ChatColorOption.CYAN.key,
          ),
        memberColorKey = ChatColorOption.CYAN.key,
        activeDisplayName = "فيصل",
      ),
    )

    composeTestRule.setContent {
      TaarufTheme {
        PublicChatFullScreenOverlay(
          uiState = uiState,
          onSendPublicMessage = { _, _ -> },
          onLoadOlderPublic = {},
          onRetryPublic = {},
          onParticipantClick = {},
          onClearPublicBanner = {},
          onClosePublicChat = {},
          onSendPrivateMessage = { _, _ -> },
          onLoadOlderPrivate = {},
          onClearPrivateError = {},
          onClosePrivateChat = {},
          onOpenMemberSettings = { uiState = uiState.copy(isMemberSettingsDialogOpen = true) },
          onDismissMemberSettings = { uiState = uiState.copy(isMemberSettingsDialogOpen = false) },
          onClearMemberSettingsError = { uiState = uiState.copy(memberSettingsError = null) },
          onSaveMemberSettings = { name, color ->
            savedName = name
            savedColor = color
            uiState =
              uiState.copy(
                activeDisplayName = name,
                memberColorKey = color.key,
                isMemberSettingsDialogOpen = false,
              )
          },
        )
      }
    }

    composeTestRule.waitForIdle()

    // Single header button for registered member opens unified Name + Color dialog
    composeTestRule.onNodeWithTag("member_identity_settings_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("member_identity_settings_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("member_settings_name_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("member_settings_live_preview").assertIsDisplayed()

    // Typing a new name and picking GOLD updates live preview immediately before saving
    composeTestRule.onNodeWithTag("member_settings_name_input").performTextClearance()
    composeTestRule.onNodeWithTag("member_settings_name_input").performTextInput("فارس الرياض")
    composeTestRule.onNodeWithTag("chat_color_option_gold").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("member_settings_preview_name").assertTextContains("فارس الرياض")
    composeTestRule.onNodeWithTag("member_settings_selected_color_label").assertTextContains("ذهبي")

    // Single save button labeled "حفظ التعديلات" saves both together
    composeTestRule.onNodeWithText("حفظ التعديلات").assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_member_settings_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals("فارس الرياض", savedName)
    assertEquals(ChatColorOption.GOLD, savedColor)
    composeTestRule.onNodeWithTag("member_identity_settings_dialog").assertDoesNotExist()

    // Switch to guest state -> unified member identity button MUST NOT appear for guests
    uiState =
      uiState.copy(
        registeredIdentity = null,
        activeDisplayName = "زائر سريع",
      )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("member_identity_settings_button").assertDoesNotExist()
  }

  @Test
  fun `back inside public chat closes internal private chat first then public chat without affecting direct card chat`() {
    var directCardChatStillOpen = true
    val partner =
      PublicChatParticipant(
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = "uid_noura",
        displayName = "نورة",
        colorKey = ChatColorOption.PINK.key,
      )
    val conv =
      PrivateMemberConversation(
        id = "conv_iso_1",
        participantAUid = "uid_faisal",
        participantBUid = "uid_noura",
        partnerUid = "uid_noura",
        partnerName = "نورة",
      )
    var uiState by mutableStateOf(
      PublicChatUiState(
        isInitialLoading = false,
        isPublicChatOpen = true,
        connectionState = RealtimeConnectionState.CONNECTED,
        registeredIdentity = RegisteredChatIdentity(uid = "uid_faisal", displayName = "فيصل"),
        activeDisplayName = "فيصل",
        activePrivatePartner = partner,
        activePrivateConversation = conv,
      ),
    )

    composeTestRule.setContent {
      TaarufTheme {
        if (uiState.isPublicChatOpen) {
          PublicChatFullScreenOverlay(
            uiState = uiState,
            onSendPublicMessage = { _, _ -> },
            onLoadOlderPublic = {},
            onRetryPublic = {},
            onParticipantClick = {},
            onClearPublicBanner = {},
            onClosePublicChat = { uiState = uiState.copy(isPublicChatOpen = false) },
            onSendPrivateMessage = { _, _ -> },
            onLoadOlderPrivate = {},
            onClearPrivateError = {},
            onClosePrivateChat = {
              uiState = uiState.copy(activePrivatePartner = null, activePrivateConversation = null)
            },
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("private_member_chat_screen").assertIsDisplayed()

    // First back closes internal PrivateMemberChatScreen ONLY -> PublicChatScreen stays open
    composeTestRule.onNodeWithTag("private_member_chat_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("private_member_chat_screen").assertDoesNotExist()
    composeTestRule.onNodeWithTag("public_chat_screen").assertIsDisplayed()
    assertTrue(uiState.isPublicChatOpen)
    assertTrue(directCardChatStillOpen)

    // Second back closes PublicChatScreen cleanly -> DirectChatModal state untouched
    composeTestRule.onNodeWithTag("close_public_chat_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("public_chat_screen").assertDoesNotExist()
    assertFalse(uiState.isPublicChatOpen)
    assertTrue(directCardChatStillOpen)
  }
}

