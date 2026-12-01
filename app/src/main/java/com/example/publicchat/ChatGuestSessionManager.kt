package com.example.publicchat

import android.content.Context
import java.security.SecureRandom
import java.util.UUID

interface GuestSessionStore {
  fun loadGuestSession(): GuestChatSession?
  fun saveGuestSession(session: GuestChatSession)
  fun createDraftSession(nickname: String): GuestChatSession
  fun clearGuestSession()
}

class ChatGuestSessionManager(
  context: Context,
) : GuestSessionStore {

  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val secureRandom = SecureRandom()

  override fun loadGuestSession(): GuestChatSession? {
    val sessionId = prefs.getString(KEY_SESSION_ID, null)?.trim().orEmpty()
    val sessionToken = prefs.getString(KEY_SESSION_TOKEN, null)?.trim().orEmpty()
    val nickname = prefs.getString(KEY_NICKNAME, null)?.trim().orEmpty()
    val createdAt = prefs.getString(KEY_CREATED_AT, null)?.trim().orEmpty()
    if (sessionId.isEmpty() || sessionToken.length < 24 || nickname.isEmpty()) {
      return null
    }
    return GuestChatSession(
      sessionId = sessionId,
      sessionToken = sessionToken,
      nickname = nickname,
      createdAtIso = createdAt,
    )
  }

  override fun saveGuestSession(session: GuestChatSession) {
    prefs
      .edit()
      .putString(KEY_SESSION_ID, session.sessionId)
      .putString(KEY_SESSION_TOKEN, session.sessionToken)
      .putString(KEY_NICKNAME, session.nickname)
      .putString(KEY_CREATED_AT, session.createdAtIso)
      .apply()
  }

  override fun createDraftSession(nickname: String): GuestChatSession {
    val existing = loadGuestSession()
    val sessionId = existing?.sessionId ?: UUID.randomUUID().toString()
    val sessionToken = existing?.sessionToken ?: generateSecureTokenHex()
    return GuestChatSession(
      sessionId = sessionId,
      sessionToken = sessionToken,
      nickname = PublicChatValidators.normalizeNickname(nickname),
      createdAtIso = existing?.createdAtIso.orEmpty(),
    )
  }

  override fun clearGuestSession() {
    prefs.edit().clear().apply()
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
    private const val PREFS_NAME = "taaruf_public_chat_guest_v1"
    private const val KEY_SESSION_ID = "guest_session_id"
    private const val KEY_SESSION_TOKEN = "guest_session_token"
    private const val KEY_NICKNAME = "guest_nickname"
    private const val KEY_CREATED_AT = "guest_created_at"
    private const val HEX_CHARS = "0123456789abcdef"
  }
}
