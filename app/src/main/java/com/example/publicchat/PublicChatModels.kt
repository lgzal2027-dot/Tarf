package com.example.publicchat

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

enum class PublicChatSenderType(val raw: String) {
  GUEST("guest"),
  REGISTERED("registered"),
  ;

  companion object {
    fun fromRaw(value: String?): PublicChatSenderType =
      if (value.equals("registered", ignoreCase = true)) REGISTERED else GUEST
  }
}

enum class RealtimeConnectionState {
  DISCONNECTED,
  CONNECTING,
  CONNECTED,
  RECONNECTING,
  ERROR,
}

/**
 * Curated high-contrast color palette for chat names and message text.
 * Arbitrary hex strings are strictly rejected both client-side and server-side.
 */
enum class ChatColorOption(
  val key: String,
  val labelAr: String,
  val argbHex: Long,
) {
  PURPLE("purple", "بنفسجي", 0xFFC084FC),
  BLUE("blue", "أزرق", 0xFF60A5FA),
  GREEN("green", "أخضر", 0xFF34D399),
  PINK("pink", "وردي", 0xFFF472B6),
  ORANGE("orange", "برتقالي", 0xFFFB923C),
  RED("red", "أحمر", 0xFFF87171),
  CYAN("cyan", "سماوي", 0xFF22D3EE),
  GOLD("gold", "ذهبي", 0xFFFBBF24),
  INDIGO("indigo", "نيلي", 0xFFA5B4FC),
  TEAL("teal", "فيروزي", 0xFF2DD4BF),
  ;

  companion object {
    val Default: ChatColorOption = CYAN

    fun fromKey(raw: String?): ChatColorOption {
      val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
      return entries.firstOrNull { it.key == clean } ?: Default
    }

    fun isAllowedKey(raw: String?): Boolean {
      val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
      return entries.any { it.key == clean }
    }
  }
}

enum class PrivateChatRequestStatus(val raw: String) {
  PENDING("PENDING"),
  ACCEPTED("ACCEPTED"),
  REJECTED("REJECTED"),
  ;

  companion object {
    fun fromRaw(value: String?): PrivateChatRequestStatus =
      entries.firstOrNull { it.raw.equals(value?.trim(), ignoreCase = true) } ?: PENDING
  }
}

data class PublicChatMessage(
  val id: String,
  val senderType: PublicChatSenderType,
  val senderUid: String? = null,
  val guestSessionId: String? = null,
  val displayName: String,
  val avatarUrl: String? = null,
  val colorKey: String = ChatColorOption.Default.key,
  val body: String,
  val createdAt: String,
  val clientNonce: String? = null,
) {
  val colorOption: ChatColorOption
    get() = ChatColorOption.fromKey(colorKey)

  fun isOwnedBy(currentUid: String?, currentGuestSessionId: String?): Boolean =
    when (senderType) {
      PublicChatSenderType.REGISTERED -> !currentUid.isNullOrBlank() && senderUid == currentUid
      PublicChatSenderType.GUEST ->
        currentUid.isNullOrBlank() &&
          !currentGuestSessionId.isNullOrBlank() &&
          guestSessionId == currentGuestSessionId
    }

  fun toParticipant(): PublicChatParticipant =
    PublicChatParticipant(
      senderType = senderType,
      senderUid = senderUid,
      guestSessionId = guestSessionId,
      displayName = displayName,
      avatarUrl = avatarUrl,
      colorKey = colorKey,
    )
}

data class PublicChatParticipant(
  val senderType: PublicChatSenderType,
  val senderUid: String? = null,
  val guestSessionId: String? = null,
  val displayName: String,
  val avatarUrl: String? = null,
  val colorKey: String = ChatColorOption.Default.key,
) {
  val colorOption: ChatColorOption
    get() = ChatColorOption.fromKey(colorKey)

  val canReceivePrivateChat: Boolean
    get() = senderType == PublicChatSenderType.REGISTERED && !senderUid.isNullOrBlank()
}

data class OnlineChatMember(
  val presenceKey: String,
  val senderType: PublicChatSenderType,
  val senderUid: String? = null,
  val guestSessionId: String? = null,
  val displayName: String,
  val avatarUrl: String? = null,
  val colorKey: String = ChatColorOption.Default.key,
  val onlineAtMs: Long = 0L,
) {
  val colorOption: ChatColorOption
    get() = ChatColorOption.fromKey(colorKey)

  fun toParticipant(): PublicChatParticipant =
    PublicChatParticipant(
      senderType = senderType,
      senderUid = senderUid,
      guestSessionId = guestSessionId,
      displayName = displayName,
      avatarUrl = avatarUrl,
      colorKey = colorKey,
    )
}

data class GuestChatSession(
  val sessionId: String,
  val sessionToken: String,
  val nickname: String,
  val avatarUrl: String? = null,
  val avatarStoragePath: String? = null,
  val colorKey: String = ChatColorOption.Default.key,
  val createdAtIso: String = "",
)

data class MemberChatSettings(
  val userUid: String,
  val displayName: String? = null,
  val colorKey: String = ChatColorOption.Default.key,
  val avatarUrl: String? = null,
)

data class RegisteredChatIdentity(
  val uid: String,
  val displayName: String,
  val avatarUrl: String? = null,
  val colorKey: String = ChatColorOption.Default.key,
  val isAdmin: Boolean = false,
)

data class PrivateChatRequest(
  val id: String,
  val senderUid: String,
  val recipientUid: String,
  val senderName: String,
  val senderAvatarUrl: String? = null,
  val senderColorKey: String = ChatColorOption.Default.key,
  val recipientName: String,
  val recipientAvatarUrl: String? = null,
  val recipientColorKey: String = ChatColorOption.Default.key,
  val status: PrivateChatRequestStatus = PrivateChatRequestStatus.PENDING,
  val conversationId: String? = null,
  val createdAt: String = "",
  val respondedAt: String? = null,
)

data class ChatNotificationItem(
  val id: String,
  val recipientUid: String,
  val actorUid: String,
  val actorName: String,
  val kind: String,
  val title: String,
  val body: String,
  val requestId: String? = null,
  val conversationId: String? = null,
  val isRead: Boolean = false,
  val createdAt: String = "",
)

data class PrivateMemberConversation(
  val id: String,
  val participantAUid: String,
  val participantBUid: String,
  val partnerUid: String,
  val partnerName: String,
  val partnerAvatarUrl: String? = null,
  val partnerColorKey: String = ChatColorOption.Default.key,
  val lastMessagePreview: String = "",
  val lastMessageAt: String = "",
  val unreadCount: Int = 0,
) {
  val partnerColorOption: ChatColorOption
    get() = ChatColorOption.fromKey(partnerColorKey)
}

data class PrivateMemberMessage(
  val id: String,
  val conversationId: String,
  val senderUid: String,
  val recipientUid: String,
  val senderColorKey: String = ChatColorOption.Default.key,
  val body: String,
  val createdAt: String,
  val isFromCurrentUser: Boolean,
  val isRead: Boolean = false,
  val readAt: String? = null,
  val clientNonce: String? = null,
) {
  val senderColorOption: ChatColorOption
    get() = ChatColorOption.fromKey(senderColorKey)
}

sealed interface NicknameValidationResult {
  data class Valid(val normalized: String) : NicknameValidationResult
  data class Invalid(val reasonAr: String) : NicknameValidationResult
}

object PublicChatValidators {
  const val MIN_NICKNAME_LENGTH = 2
  const val MAX_NICKNAME_LENGTH = 24
  const val MAX_PUBLIC_MESSAGE_LENGTH = 500
  const val MAX_PRIVATE_MESSAGE_LENGTH = 1000
  const val MAX_RETENTION_MESSAGES = 40

  private val CONTROL_CHARS_REGEX = Regex("[\\u0000-\\u001F\\u007F]")
  private val MULTI_SPACE_REGEX = Regex("\\s+")
  private val CONTACT_OR_URL_REGEX = Regex("(https?://|www\\.|@|\\d{7,})", RegexOption.IGNORE_CASE)
  private val SAFE_HTTP_URL_REGEX = Regex("^https?://\\S+$", RegexOption.IGNORE_CASE)

  private val RESERVED_NAMES =
    setOf(
      "admin",
      "administrator",
      "moderator",
      "mod",
      "support",
      "system",
      "official",
      "staff",
      "owner",
      "taaruf",
      "أدمن",
      "ادمن",
      "الأدمن",
      "الادمن",
      "الإدارة",
      "الادارة",
      "مشرف",
      "المشرف",
      "مدير",
      "المدير",
      "الدعم",
      "الدعم الفني",
      "النظام",
      "تعارف",
    )

  private val BLOCKED_ABUSIVE_TOKENS =
    setOf(
      "كسمك",
      "شرموط",
      "قحبة",
      "عرص",
      "خول",
      "منيك",
      "زبي",
      "fuck",
      "bitch",
      "porn",
      "sex",
    )

  fun normalizeNickname(raw: String): String =
    raw.trim().replace(MULTI_SPACE_REGEX, " ")

  fun validateNickname(
    raw: String,
    existingOtherNames: Collection<String> = emptyList(),
    allowReservedForAdmin: Boolean = false,
  ): NicknameValidationResult {
    val cleaned = normalizeNickname(raw)
    if (cleaned.isEmpty()) {
      return NicknameValidationResult.Invalid("يرجى إدخال اسم مستعار قبل الدخول.")
    }
    if (cleaned.length < MIN_NICKNAME_LENGTH || cleaned.length > MAX_NICKNAME_LENGTH) {
      return NicknameValidationResult.Invalid(
        "يجب أن يكون الاسم بين $MIN_NICKNAME_LENGTH و$MAX_NICKNAME_LENGTH حرفاً.",
      )
    }
    if (CONTROL_CHARS_REGEX.containsMatchIn(cleaned)) {
      return NicknameValidationResult.Invalid("الاسم يحتوي على رموز غير مسموح بها.")
    }
    if (CONTACT_OR_URL_REGEX.containsMatchIn(cleaned)) {
      return NicknameValidationResult.Invalid("يُمنع وضع روابط أو بريد إلكتروني أو أرقام هواتف في الاسم.")
    }

    val lowered = cleaned.lowercase(Locale.ROOT)
    if (!allowReservedForAdmin &&
      (lowered in RESERVED_NAMES || lowered.split(' ').any { it in RESERVED_NAMES })
    ) {
      return NicknameValidationResult.Invalid("هذا الاسم محجوز للإدارة ولا يمكن استخدامه.")
    }
    if (BLOCKED_ABUSIVE_TOKENS.any { token -> lowered.contains(token) }) {
      return NicknameValidationResult.Invalid("الاسم غير مناسب، يرجى اختيار اسم لائق.")
    }

    val normalizedExisting = existingOtherNames.mapTo(HashSet()) { normalizeNickname(it).lowercase(Locale.ROOT) }
    if (lowered in normalizedExisting) {
      return NicknameValidationResult.Invalid("هذا الاسم مستخدم حالياً في الدردشة، اختر اسماً مختلفاً لتجنب الالتباس.")
    }

    return NicknameValidationResult.Valid(cleaned)
  }

  fun sanitizeMessageBody(raw: String, maxLength: Int = MAX_PUBLIC_MESSAGE_LENGTH): Result<String> {
    val cleaned =
      raw
        .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]"), "")
        .trim()
    if (cleaned.isEmpty()) {
      return Result.failure(IllegalArgumentException("لا يمكن إرسال رسالة فارغة."))
    }
    if (cleaned.length > maxLength) {
      return Result.failure(IllegalArgumentException("الرسالة طويلة جداً (الحد الأقصى $maxLength حرفاً)."))
    }
    return Result.success(cleaned)
  }

  fun sanitizeAvatarUrl(raw: String?): String? {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return clean.takeIf { SAFE_HTTP_URL_REGEX.matches(it) }
  }
}

object ChatTimeFormatter {
  private val ISO_PATTERNS =
    listOf(
      "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
      "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
      "yyyy-MM-dd'T'HH:mm:ssXXX",
      "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
      "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
      "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )

  fun formatShortTime(isoTimestamp: String): String {
    val trimmed = isoTimestamp.trim()
    if (trimmed.isEmpty()) return "الآن"
    for (pattern in ISO_PATTERNS) {
      val parsed =
        runCatching {
          SimpleDateFormat(pattern, Locale.US).apply {
            if (pattern.endsWith("'Z'")) {
              timeZone = TimeZone.getTimeZone("UTC")
            }
          }.parse(trimmed)
        }.getOrNull()
      if (parsed != null) {
        return runCatching {
          SimpleDateFormat("HH:mm", Locale.getDefault()).format(parsed)
        }.getOrDefault("الآن")
      }
    }
    // Lightweight fallback extracting HH:mm from ISO string
    val tIndex = trimmed.indexOf('T')
    if (tIndex >= 0 && trimmed.length >= tIndex + 6) {
      return trimmed.substring(tIndex + 1, tIndex + 6)
    }
    return "الآن"
  }
}
