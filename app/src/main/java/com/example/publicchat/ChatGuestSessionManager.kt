package com.example.publicchat

import android.content.Context
import java.security.SecureRandom
import java.util.UUID

interface GuestSessionStore {
  fun loadGuestSession(): GuestChatSession?
  fun saveGuestSession(session: GuestChatSession)
  fun createDraftSession(
    nickname: String,
    avatarUrl: String? = null,
    avatarStoragePath: String? = null,
    colorKey: String = ChatColorOption.Default.key,
  ): GuestChatSession
  fun clearGuestSession()
}

/**
 * Strictly in-memory guest session manager.
 * Per security & privacy policy, guest nickname, avatar, and chat color are NEVER persisted
 * to SharedPreferences or disk for restoration in a new session.
 */
class ChatGuestSessionManager(
  context: Context,
) : GuestSessionStore {

  private val secureRandom = SecureRandom()

  @Volatile
  private var activeInMemorySession: GuestChatSession? = null

  init {
    // Clean up any legacy persisted guest preferences from older app versions
    runCatching {
      context.applicationContext
        .getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply()
    }
  }

  override fun loadGuestSession(): GuestChatSession? = activeInMemorySession

  override fun saveGuestSession(session: GuestChatSession) {
    activeInMemorySession = session
  }

  override fun createDraftSession(
    nickname: String,
    avatarUrl: String?,
    avatarStoragePath: String?,
    colorKey: String,
  ): GuestChatSession {
    val sessionId = UUID.randomUUID().toString()
    val sessionToken = generateSecureTokenHex()
    return GuestChatSession(
      sessionId = sessionId,
      sessionToken = sessionToken,
      nickname = PublicChatValidators.normalizeNickname(nickname),
      avatarUrl = PublicChatValidators.sanitizeAvatarUrl(avatarUrl),
      avatarStoragePath = avatarStoragePath,
      colorKey = ChatColorOption.fromKey(colorKey).key,
      createdAtIso = "",
    )
  }

  override fun clearGuestSession() {
    activeInMemorySession = null
  }

  private fun generateSecureTokenHex(): String {
    val bytes = ByteArray(32)
    secureRandom.nextBytes(bytes)
    return buildString(bytes.size * 2) {
      bytes.forEach { b ->
        append(HEX_CHARS[(b.toInt() shr 4) and 0x0F])
        append(HEX_CHARS[b.toInt() and 0x0F])
      }
    }
  }

  companion object {
    private const val LEGACY_PREFS_NAME = "taaruf_public_chat_guest_v1"
    private const val HEX_CHARS = "0123456789abcdef"
  }
}
