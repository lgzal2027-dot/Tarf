package com.example

import com.example.ui.components.LiveChatMessage
import com.example.ui.components.LiveChatViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class LiveChatOverlayUnitTest {

  @Test
  fun `live chat viewmodel tracks unread count while minimized and resets on expand with optional mention`() {
    val vm =
      LiveChatViewModel(
        supabaseUrl = "",
        supabaseAnonKey = "",
        autoStartSync = false,
      )

    assertFalse(vm.isExpanded.value)
    assertEquals(0, vm.unreadCount.value)
    assertEquals("", vm.draftText.value)

    // Initial load does not increment unread count
    vm.onMessagesUpdated(
      listOf(
        LiveChatMessage(id = "m1", senderId = "u1", senderName = "أحمد", text = "السلام عليكم"),
      ),
    )
    assertEquals(1, vm.messages.value.size)
    assertEquals(0, vm.unreadCount.value)

    // New messages arriving while minimized increment unread count
    vm.onMessagesUpdated(
      listOf(
        LiveChatMessage(id = "m1", senderId = "u1", senderName = "أحمد", text = "السلام عليكم"),
        LiveChatMessage(id = "m2", senderId = "u2", senderName = "سارة", text = "وعليكم السلام"),
        LiveChatMessage(id = "m3", senderId = "u3", senderName = "خالد", text = "منورين"),
      ),
    )
    assertEquals(3, vm.messages.value.size)
    assertEquals(2, vm.unreadCount.value)

    // Expanding with a mention resets unread count and prefills draft
    vm.openFullScreen(prefillMention = "سارة")
    assertTrue(vm.isExpanded.value)
    assertEquals(0, vm.unreadCount.value)
    assertTrue(vm.draftText.value.startsWith("@سارة"))

    // New messages arriving while expanded do NOT increment unread count
    vm.mergeIncomingMessage(
      LiveChatMessage(id = "m4", senderId = "u4", senderName = "نورة", text = "أهلاً"),
    )
    assertEquals(4, vm.messages.value.size)
    assertEquals(0, vm.unreadCount.value)

    // Duplicate message id is deduplicated cleanly
    vm.mergeIncomingMessage(
      LiveChatMessage(id = "m4", senderId = "u4", senderName = "نورة", text = "أهلاً"),
    )
    assertEquals(4, vm.messages.value.size)

    // Minimizing collapses overlay
    vm.minimizeChat()
    assertFalse(vm.isExpanded.value)

    // Updating draft and formatting timestamp
    vm.updateDraft("مساء الخير")
    assertEquals("مساء الخير", vm.draftText.value)
    assertTrue(vm.messages.value.first().formattedTime().isNotBlank())

    // Missing config surfaces clear error instead of silent failure
    vm.sendMessage("رسالة اختبار", currentUserId = "u1", currentUserName = "أحمد")
    assertTrue(!vm.errorMessage.value.isNullOrBlank())
    vm.clearError()
    assertNull(vm.errorMessage.value)
  }

  @Test
  fun `live chat syncs messages with Supabase REST for both sb_publishable and legacy JWT keys`() =
    runTest {
      val receivedMethods = mutableListOf<String>()
      val receivedPaths = mutableListOf<String>()
      val receivedApiKeys = mutableListOf<String?>()
      val receivedAuthHeaders = mutableListOf<String?>()
      val receivedBodies = mutableListOf<String>()

      val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      server.createContext("/") { exchange ->
        val method = exchange.requestMethod
        val path = exchange.requestURI.path
        receivedMethods += method
        receivedPaths += path
        receivedApiKeys += exchange.requestHeaders.getFirst("apikey")
        receivedAuthHeaders += exchange.requestHeaders.getFirst("Authorization")
        receivedBodies += exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()

        val (status, respBody) =
          when {
            method == "GET" && path == "/rest/v1/live_chat_messages" ->
              200 to """[{"id":"id_1","sender_id":"u1","sender_name":"أحمد","sender_flag":"🇸🇦","text":"مرحبا","created_at":"2026-12-03T10:00:00Z"}]"""
            method == "POST" && path == "/rest/v1/live_chat_messages" ->
              201 to """[{"id":"id_2","sender_id":"u2","sender_name":"سارة","sender_flag":"","text":"أهلاً بالجميع","created_at":"2026-12-03T10:01:00Z"}]"""
            method == "POST" && path == "/rest/v1/live_chat_theme" ->
              201 to """[{"id":"global","bg_type":"color","bg_color_key":"purple","bg_image_url":null}]"""
            else ->
              404 to """{"message":"Not found"}"""
          }

        val bytes = respBody.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
      }
      server.start()

      try {
        val baseUrl = "http://127.0.0.1:${server.address.port}"

        // 1. Modern sb_publishable_... key: sends apikey ONLY (no non-JWT Authorization header)
        val pubKey = "sb_publishable_live_chat_test_key"
        val vmPub =
          LiveChatViewModel(
            supabaseUrl = baseUrl,
            supabaseAnonKey = pubKey,
            ioDispatcher = Dispatchers.IO,
            autoStartSync = false,
          )
        assertTrue(vmPub.fetchMessagesNow())
        assertEquals("GET", receivedMethods.last())
        assertEquals("/rest/v1/live_chat_messages", receivedPaths.last())
        assertEquals(pubKey, receivedApiKeys.last())
        assertNull(receivedAuthHeaders.last())

        vmPub.openSettingsDialog()
        assertTrue(vmPub.isSettingsDialogOpen.value)
        vmPub.saveChatPreferences(displayName = "سارة المطيري", colorKey = "gold", bubbleColorKey = "emerald")
        assertFalse(vmPub.isSettingsDialogOpen.value)
        assertEquals("سارة المطيري", vmPub.customDisplayName.value)
        assertEquals("gold", vmPub.selectedTextColorKey.value)
        assertEquals("emerald", vmPub.selectedBubbleColorKey.value)

        assertTrue(
          vmPub.sendMessageNow(
            cleanText = "أهلاً بالجميع",
            cleanSenderId = "u2",
            cleanSenderName = "سارة المطيري",
          ),
        )
        val postIdx = receivedMethods.indexOf("POST")
        assertTrue(postIdx >= 0)
        assertEquals("/rest/v1/live_chat_messages", receivedPaths[postIdx])
        assertEquals(pubKey, receivedApiKeys[postIdx])
        assertNull(receivedAuthHeaders[postIdx])
        assertTrue(receivedBodies[postIdx].contains("\"text\":\"أهلاً بالجميع\""))
        assertTrue(receivedBodies[postIdx].contains("\"text_color\":\"gold\""))
        assertTrue(receivedBodies[postIdx].contains("\"bubble_color\":\"emerald\""))
        assertNull(vmPub.errorMessage.value)

        // 2. Legacy JWT anon key: sends BOTH apikey and Authorization: Bearer <jwt>
        val jwtKey = "eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoiYW5vbiJ9.sig123"
        val vmJwt =
          LiveChatViewModel(
            supabaseUrl = baseUrl,
            supabaseAnonKey = jwtKey,
            ioDispatcher = Dispatchers.IO,
            autoStartSync = false,
          )
        assertTrue(vmJwt.fetchMessagesNow())
        assertEquals(jwtKey, receivedApiKeys.last())
        assertEquals("Bearer $jwtKey", receivedAuthHeaders.last())

        // 3. Admin background theme update posts to /rest/v1/live_chat_theme with Firebase JWT
        assertTrue(
          vmPub.persistAdminBackgroundTheme(
            bgType = "color",
            bgColorKey = "purple",
            bgImageUrl = null,
            preResolvedAuth = "admin_uid_1" to "firebase.admin.jwt",
          ),
        )
        assertEquals("/rest/v1/live_chat_theme", receivedPaths.last())
        assertEquals("Bearer firebase.admin.jwt", receivedAuthHeaders.last())
        assertTrue(receivedBodies.last().contains("\"bg_color_key\":\"purple\""))
        assertEquals("color", vmPub.backgroundTheme.value.bgType)
        assertEquals("purple", vmPub.backgroundTheme.value.bgColorKey)
      } finally {
        server.stop(0)
      }
    }
}
