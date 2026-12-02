package com.example

import com.example.ui.components.LiveChatMessage
import com.example.ui.components.LiveChatViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveChatOverlayUnitTest {

  @Test
  fun `live chat viewmodel tracks unread count while minimized and resets on expand with optional mention`() {
    val vm = LiveChatViewModel(firestoreInstance = null)

    assertFalse(vm.isExpanded.value)
    assertEquals(0, vm.unreadCount.value)
    assertEquals("", vm.draftText.value)

    // Initial snapshot load does not increment unread count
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
    vm.onMessagesUpdated(
      vm.messages.value + LiveChatMessage(id = "m4", senderId = "u4", senderName = "نورة", text = "أهلاً"),
    )
    assertEquals(0, vm.unreadCount.value)

    // Minimizing collapses overlay
    vm.minimizeChat()
    assertFalse(vm.isExpanded.value)

    // Updating draft and formatting timestamp
    vm.updateDraft("مساء الخير")
    assertEquals("مساء الخير", vm.draftText.value)
    assertTrue(vm.messages.value.first().formattedTime().isNotBlank())
  }
}
