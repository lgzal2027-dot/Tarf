package com.example.model

import java.util.Locale

enum class SocialPlatform(val displayNameAr: String) {
  WHATSAPP("واتساب"),
  INSTAGRAM("إنستغرام"),
  SNAPCHAT("سناب شات"),
  TIKTOK("تيك توك"),
  TELEGRAM("تيليغرام"),
  FACEBOOK("فيسبوك"),
  X("إكس"),
  YOUTUBE("يوتيوب"),
  LINKEDIN("لينكدإن"),
  OTHER("موقع إلكتروني"),
}

data class SocialLink(
  val platform: SocialPlatform,
  val url: String,
)

enum class CardGlowTheme(val displayNameAr: String) {
  PURPLE("بنفسجي"),
  CYAN("سماوي"),
  GOLD("ذهبي"),
  PINK("وردي"),
  EMERALD("زمردي"),
  SUNSET("برتقالي ناري"),
}

enum class CardFrameStyle(val displayNameAr: String) {
  GLOW("متوهج كلاسيكي"),
  DOUBLE("إطار مزدوج"),
  CUT_CORNER("زوايا مشطوفة"),
  SOFT_ROUNDED("زوايا ناعمة"),
  NEON_BOLD("نيون بارز"),
}

enum class AdPlacement(val key: String, val displayNameAr: String) {
  FEED("FEED", "القائمة الرئيسية"),
  TOP_FEATURED("TOP_FEATURED", "قسم مميز بالأعلى"),
  BOTH("BOTH", "الأعلى والقائمة الرئيسية"),
  ;

  companion object {
    fun fromKey(raw: String?): AdPlacement =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: FEED
  }
}

data class AdvertiserAd(
  val id: String,
  val ownerUid: String = "",
  val name: String,
  val country: String,
  val countryFlag: String,
  val isVerified: Boolean = false,
  val glowTheme: CardGlowTheme = CardGlowTheme.PURPLE,
  val frameStyle: CardFrameStyle = CardFrameStyle.GLOW,
  val photoPath: String? = null,
  val customPhotoUri: String? = null,
  val socialLinks: List<SocialLink>,
  val description: String = "",
  val placement: AdPlacement = AdPlacement.FEED,
  val isActive: Boolean = true,
  val displayOrder: Int = 0,
  val startsAtIso: String? = null,
  val endsAtIso: String? = null,
) {
  fun isOwnedBy(uid: String?): Boolean = !uid.isNullOrBlank() && ownerUid == uid

  fun isVisibleAt(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (!isActive) return false
    val startMs = parseIsoDateMillis(startsAtIso, endOfDay = false)
    if (startMs != null && nowMs < startMs) return false
    val endMs = parseIsoDateMillis(endsAtIso, endOfDay = true)
    if (endMs != null && nowMs > endMs) return false
    return true
  }
}

fun parseIsoDateMillis(raw: String?, endOfDay: Boolean = false): Long? {
  val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
  val datePart = trimmed.take(10)
  val parts = datePart.split('-')
  if (parts.size != 3) return null
  val year = parts[0].toIntOrNull() ?: return null
  val month = parts[1].toIntOrNull() ?: return null
  val day = parts[2].toIntOrNull() ?: return null
  if (year !in 2000..2100 || month !in 1..12 || day !in 1..31) return null
  val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
    isLenient = false
    set(java.util.Calendar.YEAR, year)
    set(java.util.Calendar.MONTH, month - 1)
    set(java.util.Calendar.DAY_OF_MONTH, day)
    if (endOfDay) {
      set(java.util.Calendar.HOUR_OF_DAY, 23)
      set(java.util.Calendar.MINUTE, 59)
      set(java.util.Calendar.SECOND, 59)
      set(java.util.Calendar.MILLISECOND, 999)
    } else {
      set(java.util.Calendar.HOUR_OF_DAY, 0)
      set(java.util.Calendar.MINUTE, 0)
      set(java.util.Calendar.SECOND, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
  }
  return runCatching { cal.timeInMillis }.getOrNull()
}

/**
 * Automatically detects the social platform from a typed URL or domain.
 */
fun detectSocialPlatform(rawUrl: String): SocialPlatform? {
  val trimmed = rawUrl.trim()
  if (trimmed.isEmpty()) return null

  val lower = trimmed.lowercase(Locale.US)
  val withoutScheme =
    lower
      .removePrefix("https://")
      .removePrefix("http://")
      .removePrefix("www.")
      .removePrefix("m.")
  val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')

  return when {
    host == "wa.me" || host.endsWith(".wa.me") || host == "whatsapp.com" || host.endsWith(".whatsapp.com") ->
      SocialPlatform.WHATSAPP
    host == "instagram.com" || host.endsWith(".instagram.com") || host == "instagr.am" || host.endsWith(".instagr.am") ->
      SocialPlatform.INSTAGRAM
    host == "snapchat.com" || host.endsWith(".snapchat.com") ->
      SocialPlatform.SNAPCHAT
    host == "tiktok.com" || host.endsWith(".tiktok.com") ->
      SocialPlatform.TIKTOK
    host == "t.me" || host.endsWith(".t.me") || host == "telegram.me" || host.endsWith(".telegram.me") || host == "telegram.org" ->
      SocialPlatform.TELEGRAM
    host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.com" || host.endsWith(".fb.com") || host == "fb.me" ->
      SocialPlatform.FACEBOOK
    host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com") ->
      SocialPlatform.X
    host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ->
      SocialPlatform.YOUTUBE
    host == "linkedin.com" || host.endsWith(".linkedin.com") ->
      SocialPlatform.LINKEDIN
    lower.startsWith("http://") || lower.startsWith("https://") ->
      SocialPlatform.OTHER
    host.contains('.') && !host.contains(' ') && host.substringBefore('.').isNotEmpty() && host.substringAfterLast('.').length >= 2 ->
      SocialPlatform.OTHER
    else -> null
  }
}

/**
 * Validates and normalizes an external URL, prepending https:// when no scheme is supplied.
 * Rejects whitespace, unsafe schemes (e.g., javascript:, file:), and invalid hostnames.
 */
fun normalizeExternalUrl(rawUrl: String): String? {
  val trimmed = rawUrl.trim()
  if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) return null

  val lower = trimmed.lowercase(Locale.US)
  val candidate =
    when {
      lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
      "://" in lower -> return null
      lower.startsWith("javascript:") ||
        lower.startsWith("file:") ||
        lower.startsWith("data:") ||
        lower.startsWith("content:") ||
        lower.startsWith("intent:") ||
        lower.startsWith("mailto:") ||
        lower.startsWith("tel:") -> return null
      else -> "https://$trimmed"
    }

  val withoutScheme =
    candidate.lowercase(Locale.US)
      .removePrefix("https://")
      .removePrefix("http://")
  val authority = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
  if (authority.isEmpty() || '@' in authority) return null
  val host = authority.substringBefore(':')
  if (host.isEmpty() || !host.contains('.') || host.startsWith('.') || host.endsWith('.') || ".." in host) {
    return null
  }
  val labels = host.split('.')
  if (labels.any { it.isEmpty() } || labels.last().length < 2) return null
  val validHostChars = host.all { it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '-' }
  if (!validHostChars) return null
  return candidate
}

/**
 * Converts a local phone number + country dial code into a clean https://wa.me/{dial}{local} link.
 * Strips whitespace, Arabic-Indic numerals, leading zeros, and duplicated country dial code prefixes.
 */
fun buildWhatsAppLink(localPhoneInput: String, dialCode: String): SocialLink? {
  val trimmed = localPhoneInput.trim()
  if (trimmed.isEmpty()) return null

  val lower = trimmed.lowercase(Locale.US)
  if (lower.startsWith("http://") || lower.startsWith("https://")) {
    val normalized = normalizeExternalUrl(trimmed) ?: return null
    return if (detectSocialPlatform(normalized) == SocialPlatform.WHATSAPP) {
      SocialLink(SocialPlatform.WHATSAPP, normalized)
    } else {
      null
    }
  }

  val normalizedInput = normalizeAsciiDigits(trimmed)
  val dialDigits = normalizeAsciiDigits(dialCode).filter { it in '0'..'9' }
  var digits = normalizedInput.filter { it in '0'..'9' }
  if (digits.isEmpty()) return null

  if (digits.startsWith("00")) {
    digits = digits.drop(2)
  }
  if (dialDigits.isNotEmpty() && digits.startsWith(dialDigits) && digits.length > dialDigits.length) {
    digits = digits.removePrefix(dialDigits)
  }
  digits = digits.trimStart('0')
  if (digits.isEmpty()) return null

  val fullNumber = if (dialDigits.isNotEmpty()) "$dialDigits$digits" else digits
  return SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/$fullNumber")
}

/**
 * Extracts the local phone portion from a saved https://wa.me/... URL for editing.
 */
fun extractLocalWhatsAppNumber(whatsAppUrl: String?, dialCode: String): String {
  if (whatsAppUrl.isNullOrBlank()) return ""
  val trimmed = whatsAppUrl.trim()
  val afterWaMe =
    if (trimmed.contains("wa.me/", ignoreCase = true)) {
      trimmed.substringAfter("wa.me/", "").substringBefore('?').substringBefore('/')
    } else {
      trimmed
    }
  val digits = normalizeAsciiDigits(afterWaMe).filter { it in '0'..'9' }
  val dialDigits = normalizeAsciiDigits(dialCode).filter { it in '0'..'9' }
  return if (dialDigits.isNotEmpty() && digits.startsWith(dialDigits) && digits.length > dialDigits.length) {
    digits.removePrefix(dialDigits)
  } else {
    digits
  }
}

private fun normalizeAsciiDigits(input: String): String =
  buildString(input.length) {
    for (ch in input) {
      when (ch) {
        in '\u0660'..'\u0669' -> append(('0'.code + (ch.code - '\u0660'.code)).toChar())
        in '\u06F0'..'\u06F9' -> append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
        else -> append(ch)
      }
    }
  }
