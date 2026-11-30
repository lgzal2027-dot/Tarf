package com.example.model

import java.util.Locale
import java.net.URI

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

data class CustomSocialPlatformRule(
  val key: String,
  val displayNameAr: String,
  val domain: String,
) {
  fun sanitized(): CustomSocialPlatformRule? {
    val cleanDomain =
      domain.trim().lowercase(Locale.US)
        .removePrefix("https://")
        .removePrefix("http://")
        .removePrefix("www.")
        .substringBefore('/')
        .trim()
    val cleanKey =
      key.trim().uppercase(Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' || it == '_' }
        .ifEmpty { cleanDomain.substringBefore('.').uppercase(Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' } }
    val cleanName = displayNameAr.trim().take(32)
    if (cleanDomain.isEmpty() || !cleanDomain.contains('.') || cleanKey.isEmpty() || cleanName.isEmpty()) {
      return null
    }
    return copy(key = cleanKey, displayNameAr = cleanName, domain = cleanDomain)
  }
}

data class ValidatedSocialLink(
  val platform: SocialPlatform,
  val platformKey: String,
  val platformDisplayNameAr: String,
  val canonicalAccountId: String,
  val normalizedUrl: String,
) {
  val accountSignature: String
    get() = "$platformKey:$canonicalAccountId"

  fun toSocialLink(): SocialLink = SocialLink(platform = platform, url = normalizedUrl)
}

sealed interface SocialLinkFieldState {
  data object Empty : SocialLinkFieldState
  data class Valid(val validated: ValidatedSocialLink) : SocialLinkFieldState
  data class Rejected(
    val title: String,
    val message: String,
    val detailReason: String,
  ) : SocialLinkFieldState
  data class Duplicate(
    val title: String,
    val message: String,
    val platformDisplayNameAr: String,
    val existingIndex: Int,
  ) : SocialLinkFieldState
}

data class SocialLinksBatchValidation(
  val fieldStates: List<SocialLinkFieldState>,
  val validLinks: List<ValidatedSocialLink>,
  val firstErrorMessage: String?,
) {
  val hasErrors: Boolean
    get() = fieldStates.any { it is SocialLinkFieldState.Rejected || it is SocialLinkFieldState.Duplicate }
}

data class LegacyCardAuditReport(
  val adId: String,
  val adName: String,
  val invalidLinks: List<SocialLink>,
  val duplicateLinks: List<SocialLink>,
) {
  val hasIssues: Boolean
    get() = invalidLinks.isNotEmpty() || duplicateLinks.isNotEmpty()
}

/**
 * Strict real-URI social media link validator, account identity normalizer,
 * duplicate platform/account detector, and legacy card auditor.
 * Never performs network requests or external URL fetching.
 */
object SocialLinkValidator {
  const val REJECTED_TITLE = "تعذر قبول الرابط"
  const val REJECTED_MESSAGE =
    "هذا الرابط لا ينتمي إلى منصات التواصل الاجتماعي المعتمدة.\nيرجى إدخال رابط حسابك الشخصي على إحدى منصات التواصل الاجتماعي المسموح بها."

  const val DUPLICATE_TITLE = "هذه المنصة مضافة مسبقاً!"
  const val DUPLICATE_MESSAGE =
    "لا يمكنك إضافة المنصة نفسها أكثر من مرة داخل بطاقة التعارف.\nيرجى حذف الرابط السابق إذا كنت ترغب في استبداله برابط آخر."

  private val SHORTENER_HOSTS =
    setOf(
      "bit.ly",
      "www.bit.ly",
      "tinyurl.com",
      "www.tinyurl.com",
      "t.co",
      "goo.gl",
      "ow.ly",
      "is.gd",
      "buff.ly",
      "cutt.ly",
      "rb.gy",
      "rebrand.ly",
      "shorturl.at",
      "tiny.cc",
      "lnkd.in",
      "bl.ink",
      "soo.gd",
      "s.id",
      "v.gd",
      "clck.ru",
      "youtu.be",
      "fb.me",
    )

  private val DANGEROUS_SCHEMES =
    setOf("javascript", "data", "file", "content", "intent", "mailto", "tel", "ftp", "vbscript", "blob")

  private val DISALLOWED_EXTENSIONS =
    setOf(".apk", ".exe", ".dmg", ".zip", ".rar", ".7z", ".msi", ".bat", ".sh", ".ipa", ".pdf", ".deb")

  private val IPV4_REGEX = Regex("^(\\d{1,3}\\.){3}\\d{1,3}$")
  private val DIGITS_ONLY_REGEX = Regex("^\\d+$")
  private val INSTAGRAM_HANDLE_REGEX = Regex("^[a-z0-9._]{1,30}$")
  private val TIKTOK_HANDLE_REGEX = Regex("^[a-z0-9._]{2,30}$")
  private val SNAPCHAT_HANDLE_REGEX = Regex("^[a-z0-9._-]{2,30}$")
  private val X_HANDLE_REGEX = Regex("^[a-z0-9_]{1,15}$")
  private val TELEGRAM_HANDLE_REGEX = Regex("^[a-z0-9_]{4,32}$")
  private val TELEGRAM_INVITE_REGEX = Regex("^\\+[a-z0-9_-]{6,64}$")
  private val YOUTUBE_HANDLE_REGEX = Regex("^@[a-z0-9._-]{2,40}$")
  private val YOUTUBE_SLUG_REGEX = Regex("^[a-z0-9._-]{2,64}$")
  private val LINKEDIN_SUBDOMAIN_REGEX = Regex("^[a-z]{2}\\.linkedin\\.com$")
  private val LINKEDIN_SLUG_REGEX = Regex("^[a-z0-9._%-]{2,100}$")
  private val FACEBOOK_SLUG_REGEX = Regex("^[a-z0-9._-]{2,80}$")

  private val INSTAGRAM_RESERVED =
    setOf("p", "reel", "reels", "stories", "explore", "accounts", "direct", "about", "legal", "developer", "tv", "download", "login", "signup")
  private val FACEBOOK_RESERVED =
    setOf("login", "signup", "reg", "help", "privacy", "terms", "settings", "watch", "marketplace", "sharer.php", "sharer", "home.php", "dialog", "plugins", "ads")
  private val X_RESERVED =
    setOf("home", "explore", "search", "login", "signup", "i", "intent", "share", "settings", "hashtag", "notifications", "messages", "compose", "tos", "privacy")
  private val TELEGRAM_RESERVED =
    setOf("share", "addstickers", "proxy", "socks", "login", "joinchat", "setlanguage", "addtheme", "iv")

  fun validateSingleSocialUrl(
    rawInput: String,
    extraPlatforms: List<CustomSocialPlatformRule> = emptyList(),
  ): SocialLinkFieldState {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return SocialLinkFieldState.Empty

    if (trimmed.any { it.isWhitespace() || it.isISOControl() }) {
      return rejected("الرابط يحتوي على مسافات أو أحرف غير صالحة.")
    }

    val lower = trimmed.lowercase(Locale.US)

    // Block dangerous schemes explicitly before prepending https://
    val schemeBeforeColon = lower.substringBefore(':', "")
    if (':' in lower && ("://" in lower || schemeBeforeColon in DANGEROUS_SCHEMES)) {
      if (schemeBeforeColon in DANGEROUS_SCHEMES) {
        return rejected("البروتوكول غير آمن وغير مسموح به.")
      }
      if (schemeBeforeColon != "https") {
        return rejected("يجب استخدام بروتوكول HTTPS الآمن فقط.")
      }
    }

    val candidate = if (lower.startsWith("https://")) trimmed else "https://$trimmed"
    val uri = runCatching { URI(candidate) }.getOrNull()
      ?: return rejected("صيغة الرابط غير صالحة.")

    if (!"https".equals(uri.scheme, ignoreCase = true)) {
      return rejected("يجب استخدام بروتوكول HTTPS الآمن فقط.")
    }
    if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) {
      return rejected("لا يُسمح بوجود بيانات دخول مضمنة داخل الرابط.")
    }
    if (uri.port != -1 && uri.port != 443) {
      return rejected("منافذ الاتصال المخصصة غير مسموح بها.")
    }

    val host = uri.host?.trim()?.lowercase(Locale.US)
      ?: return rejected("اسم النطاق غير صالح.")

    if (
      host.isEmpty() ||
      host.startsWith('.') ||
      host.endsWith('.') ||
      ".." in host ||
      host.contains('[') ||
      host.contains(']') ||
      IPV4_REGEX.matches(host) ||
      DIGITS_ONLY_REGEX.matches(host)
    ) {
      return rejected("عناوين IP أو النطاقات غير الصالحة مرفوضة.")
    }

    if (host in SHORTENER_HOSTS) {
      return rejected("روابط اختصار الروابط غير مسموح بها.")
    }

    val rawPath = uri.rawPath.orEmpty()
    val lowerPath = rawPath.lowercase(Locale.US)
    if (DISALLOWED_EXTENSIONS.any { ext -> lowerPath.endsWith(ext) }) {
      return rejected("روابط تحميل التطبيقات والملفات غير مسموح بها.")
    }

    val segments =
      rawPath
        .split('/')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    if (segments.isEmpty()) {
      return rejected("لا يُقبل رابط الصفحة الرئيسية للمنصة؛ يرجى إدخال رابط حسابك أو قناتك.")
    }

    val firstLower = segments[0].lowercase(Locale.US)
    val secondLower = segments.getOrNull(1)?.lowercase(Locale.US).orEmpty()
    val queryParams = parseQueryParams(uri.rawQuery)

    val validated: ValidatedSocialLink? =
      when {
        // 1. Instagram
        host in setOf("instagram.com", "www.instagram.com", "m.instagram.com", "instagr.am") -> {
          if (segments.size == 1 && firstLower !in INSTAGRAM_RESERVED && INSTAGRAM_HANDLE_REGEX.matches(firstLower)) {
            ValidatedSocialLink(
              platform = SocialPlatform.INSTAGRAM,
              platformKey = SocialPlatform.INSTAGRAM.name,
              platformDisplayNameAr = SocialPlatform.INSTAGRAM.displayNameAr,
              canonicalAccountId = firstLower,
              normalizedUrl = "https://instagram.com/${segments[0]}",
            )
          } else {
            null
          }
        }

        // 2. Facebook
        host in setOf("facebook.com", "www.facebook.com", "m.facebook.com", "web.facebook.com", "fb.com", "www.fb.com") -> {
          when {
            firstLower == "profile.php" -> {
              val profileId = queryParams["id"]?.takeIf { DIGITS_ONLY_REGEX.matches(it) && it.length in 4..30 }
              if (profileId != null) {
                ValidatedSocialLink(
                  platform = SocialPlatform.FACEBOOK,
                  platformKey = SocialPlatform.FACEBOOK.name,
                  platformDisplayNameAr = SocialPlatform.FACEBOOK.displayNameAr,
                  canonicalAccountId = "profile:$profileId",
                  normalizedUrl = "https://www.facebook.com/profile.php?id=$profileId",
                )
              } else {
                null
              }
            }
            firstLower in setOf("people", "pages", "p", "share", "groups") -> {
              if (secondLower.isNotEmpty()) {
                val tail = segments.drop(1).joinToString("/")
                val canonical =
                  if (firstLower in setOf("people", "pages") && segments.size >= 3) {
                    "$firstLower:${segments[2].lowercase(Locale.US)}"
                  } else {
                    "$firstLower:$secondLower"
                  }
                ValidatedSocialLink(
                  platform = SocialPlatform.FACEBOOK,
                  platformKey = SocialPlatform.FACEBOOK.name,
                  platformDisplayNameAr = SocialPlatform.FACEBOOK.displayNameAr,
                  canonicalAccountId = canonical,
                  normalizedUrl = "https://www.facebook.com/${segments[0]}/$tail",
                )
              } else {
                null
              }
            }
            segments.size == 1 && firstLower !in FACEBOOK_RESERVED && FACEBOOK_SLUG_REGEX.matches(firstLower) -> {
              ValidatedSocialLink(
                platform = SocialPlatform.FACEBOOK,
                platformKey = SocialPlatform.FACEBOOK.name,
                platformDisplayNameAr = SocialPlatform.FACEBOOK.displayNameAr,
                canonicalAccountId = firstLower,
                normalizedUrl = "https://www.facebook.com/${segments[0]}",
              )
            }
            else -> null
          }
        }

        // 3. TikTok
        host in setOf("tiktok.com", "www.tiktok.com", "m.tiktok.com") -> {
          val handle = firstLower.removePrefix("@")
          if (segments.size == 1 && firstLower.startsWith("@") && TIKTOK_HANDLE_REGEX.matches(handle)) {
            ValidatedSocialLink(
              platform = SocialPlatform.TIKTOK,
              platformKey = SocialPlatform.TIKTOK.name,
              platformDisplayNameAr = SocialPlatform.TIKTOK.displayNameAr,
              canonicalAccountId = handle,
              normalizedUrl = "https://www.tiktok.com/@${segments[0].removePrefix("@")}",
            )
          } else {
            null
          }
        }

        // 4. Snapchat
        host in setOf("snapchat.com", "www.snapchat.com", "t.snapchat.com") -> {
          when {
            firstLower in setOf("add", "u") && segments.size == 2 && SNAPCHAT_HANDLE_REGEX.matches(secondLower) -> {
              ValidatedSocialLink(
                platform = SocialPlatform.SNAPCHAT,
                platformKey = SocialPlatform.SNAPCHAT.name,
                platformDisplayNameAr = SocialPlatform.SNAPCHAT.displayNameAr,
                canonicalAccountId = secondLower,
                normalizedUrl = "https://www.snapchat.com/add/${segments[1]}",
              )
            }
            firstLower.startsWith("@") && segments.size == 1 && SNAPCHAT_HANDLE_REGEX.matches(firstLower.removePrefix("@")) -> {
              val handle = firstLower.removePrefix("@")
              ValidatedSocialLink(
                platform = SocialPlatform.SNAPCHAT,
                platformKey = SocialPlatform.SNAPCHAT.name,
                platformDisplayNameAr = SocialPlatform.SNAPCHAT.displayNameAr,
                canonicalAccountId = handle,
                normalizedUrl = "https://www.snapchat.com/add/${segments[0].removePrefix("@")}",
              )
            }
            else -> null
          }
        }

        // 5. X (Twitter)
        host in setOf("x.com", "www.x.com", "mobile.x.com", "twitter.com", "www.twitter.com", "mobile.twitter.com") -> {
          val handle = firstLower.removePrefix("@")
          if (segments.size == 1 && handle !in X_RESERVED && X_HANDLE_REGEX.matches(handle)) {
            ValidatedSocialLink(
              platform = SocialPlatform.X,
              platformKey = SocialPlatform.X.name,
              platformDisplayNameAr = SocialPlatform.X.displayNameAr,
              canonicalAccountId = handle,
              normalizedUrl = "https://x.com/${segments[0].removePrefix("@")}",
            )
          } else {
            null
          }
        }

        // 6. Telegram
        host in setOf("t.me", "www.t.me", "telegram.me", "www.telegram.me", "telegram.dog") -> {
          when {
            firstLower == "s" && segments.size == 2 && TELEGRAM_HANDLE_REGEX.matches(secondLower) -> {
              ValidatedSocialLink(
                platform = SocialPlatform.TELEGRAM,
                platformKey = SocialPlatform.TELEGRAM.name,
                platformDisplayNameAr = SocialPlatform.TELEGRAM.displayNameAr,
                canonicalAccountId = secondLower,
                normalizedUrl = "https://t.me/${segments[1]}",
              )
            }
            segments.size == 1 && TELEGRAM_INVITE_REGEX.matches(firstLower) -> {
              ValidatedSocialLink(
                platform = SocialPlatform.TELEGRAM,
                platformKey = SocialPlatform.TELEGRAM.name,
                platformDisplayNameAr = SocialPlatform.TELEGRAM.displayNameAr,
                canonicalAccountId = firstLower,
                normalizedUrl = "https://t.me/${segments[0]}",
              )
            }
            segments.size == 1 && firstLower !in TELEGRAM_RESERVED && TELEGRAM_HANDLE_REGEX.matches(firstLower) -> {
              ValidatedSocialLink(
                platform = SocialPlatform.TELEGRAM,
                platformKey = SocialPlatform.TELEGRAM.name,
                platformDisplayNameAr = SocialPlatform.TELEGRAM.displayNameAr,
                canonicalAccountId = firstLower,
                normalizedUrl = "https://t.me/${segments[0]}",
              )
            }
            else -> null
          }
        }

        // 7. YouTube
        host in setOf("youtube.com", "www.youtube.com", "m.youtube.com") -> {
          when {
            segments.size == 1 && YOUTUBE_HANDLE_REGEX.matches(firstLower) -> {
              ValidatedSocialLink(
                platform = SocialPlatform.YOUTUBE,
                platformKey = SocialPlatform.YOUTUBE.name,
                platformDisplayNameAr = SocialPlatform.YOUTUBE.displayNameAr,
                canonicalAccountId = firstLower,
                normalizedUrl = "https://www.youtube.com/${segments[0]}",
              )
            }
            firstLower in setOf("channel", "c", "user") && segments.size == 2 && YOUTUBE_SLUG_REGEX.matches(secondLower) -> {
              ValidatedSocialLink(
                platform = SocialPlatform.YOUTUBE,
                platformKey = SocialPlatform.YOUTUBE.name,
                platformDisplayNameAr = SocialPlatform.YOUTUBE.displayNameAr,
                canonicalAccountId = "$firstLower:$secondLower",
                normalizedUrl = "https://www.youtube.com/${segments[0]}/${segments[1]}",
              )
            }
            else -> null
          }
        }

        // 8. LinkedIn
        host in setOf("linkedin.com", "www.linkedin.com", "m.linkedin.com") || LINKEDIN_SUBDOMAIN_REGEX.matches(host) -> {
          if (firstLower in setOf("in", "company", "school") && segments.size == 2 && LINKEDIN_SLUG_REGEX.matches(secondLower)) {
            ValidatedSocialLink(
              platform = SocialPlatform.LINKEDIN,
              platformKey = SocialPlatform.LINKEDIN.name,
              platformDisplayNameAr = SocialPlatform.LINKEDIN.displayNameAr,
              canonicalAccountId = "$firstLower:$secondLower",
              normalizedUrl = "https://www.linkedin.com/${segments[0]}/${segments[1]}",
            )
          } else {
            null
          }
        }

        // 9. Admin-configured extra whitelisted platforms
        else -> {
          val matchingCustom =
            extraPlatforms
              .mapNotNull { it.sanitized() }
              .firstOrNull { rule -> host == rule.domain || host == "www.${rule.domain}" }
          if (matchingCustom != null && segments.isNotEmpty() && firstLower.length in 2..64) {
            ValidatedSocialLink(
              platform = SocialPlatform.OTHER,
              platformKey = "CUSTOM_${matchingCustom.key}",
              platformDisplayNameAr = matchingCustom.displayNameAr,
              canonicalAccountId = firstLower,
              normalizedUrl = "https://${matchingCustom.domain}/${segments.joinToString("/")}",
            )
          } else {
            null
          }
        }
      }

    return if (validated != null) {
      SocialLinkFieldState.Valid(validated)
    } else {
      rejected("الرابط لا يطابق نمط حساب أو صفحة معتمدة على منصات التواصل المسموح بها.")
    }
  }

  /**
   * Validates all social links in a card, detecting both non-whitelisted links AND
   * duplicate platforms or duplicate account identities within the same card.
   * When editing an existing link at its index, it is never compared against itself.
   */
  fun validateSocialLinksList(
    rawLinks: List<String>,
    extraPlatforms: List<CustomSocialPlatformRule> = emptyList(),
  ): SocialLinksBatchValidation {
    val states = mutableListOf<SocialLinkFieldState>()
    val validLinks = mutableListOf<ValidatedSocialLink>()
    val seenPlatformIndex = mutableMapOf<String, Int>()
    val seenAccountIndex = mutableMapOf<String, Int>()
    var firstError: String? = null

    rawLinks.forEachIndexed { index, raw ->
      when (val single = validateSingleSocialUrl(raw, extraPlatforms)) {
        is SocialLinkFieldState.Empty -> {
          states.add(SocialLinkFieldState.Empty)
        }
        is SocialLinkFieldState.Rejected -> {
          states.add(single)
          if (firstError == null) {
            firstError = "${single.title}\n${single.message}"
          }
        }
        is SocialLinkFieldState.Valid -> {
          val v = single.validated
          val dupPlatformIdx = seenPlatformIndex[v.platformKey]
          val dupAccountIdx = seenAccountIndex[v.accountSignature]
          val existingIdx = dupPlatformIdx ?: dupAccountIdx
          if (existingIdx != null && existingIdx != index) {
            val dupState =
              SocialLinkFieldState.Duplicate(
                title = DUPLICATE_TITLE,
                message = DUPLICATE_MESSAGE,
                platformDisplayNameAr = v.platformDisplayNameAr,
                existingIndex = existingIdx,
              )
            states.add(dupState)
            if (firstError == null) {
              firstError = "$DUPLICATE_TITLE\n$DUPLICATE_MESSAGE"
            }
          } else {
            seenPlatformIndex[v.platformKey] = index
            seenAccountIndex[v.accountSignature] = index
            validLinks.add(v)
            states.add(single)
          }
        }
        is SocialLinkFieldState.Duplicate -> states.add(single)
      }
    }

    return SocialLinksBatchValidation(
      fieldStates = states,
      validLinks = validLinks,
      firstErrorMessage = firstError,
    )
  }

  /**
   * Validates a full submitted [SocialLink] list (including independent WhatsApp) for backend/repository enforcement.
   */
  fun validateSubmittedCardLinks(
    links: List<SocialLink>,
    extraPlatforms: List<CustomSocialPlatformRule> = emptyList(),
  ): Result<List<SocialLink>> {
    val whatsAppLinks = links.filter { it.platform == SocialPlatform.WHATSAPP }
    val otherLinks = links.filter { it.platform != SocialPlatform.WHATSAPP }

    if (whatsAppLinks.size > 1) {
      return Result.failure(IllegalArgumentException("$DUPLICATE_TITLE\n$DUPLICATE_MESSAGE"))
    }
    val validWhatsApp =
      whatsAppLinks.map { wa ->
        buildWhatsAppLink(wa.url, "")
          ?: return Result.failure(IllegalArgumentException("رابط واتساب غير صالح."))
      }

    val batch = validateSocialLinksList(otherLinks.map { it.url }, extraPlatforms)
    if (batch.hasErrors) {
      return Result.failure(
        IllegalArgumentException(batch.firstErrorMessage ?: "$REJECTED_TITLE\n$REJECTED_MESSAGE"),
      )
    }

    val combined = validWhatsApp + batch.validLinks.map { it.toSocialLink() }
    if (combined.isEmpty()) {
      return Result.failure(
        IllegalArgumentException("يرجى إدخال رقم واتساب أو رابط حساب تواصل اجتماعي معتمد واحد على الأقل."),
      )
    }
    return Result.success(combined)
  }

  /**
   * Filters links for safe display/clicking on cards (preserving WhatsApp while ensuring
   * non-compliant or duplicate legacy links are NOT rendered as clickable links).
   */
  fun filterSafeClickableLinks(
    links: List<SocialLink>,
    extraPlatforms: List<CustomSocialPlatformRule> = emptyList(),
  ): List<SocialLink> {
    val result = mutableListOf<SocialLink>()
    val seenPlatforms = mutableSetOf<String>()
    val seenAccounts = mutableSetOf<String>()

    links.forEach { link ->
      if (link.platform == SocialPlatform.WHATSAPP) {
        val validWa = buildWhatsAppLink(link.url, "")
        if (validWa != null && seenPlatforms.add(SocialPlatform.WHATSAPP.name)) {
          result.add(validWa)
        }
      } else {
        val check = validateSingleSocialUrl(link.url, extraPlatforms)
        if (check is SocialLinkFieldState.Valid) {
          val v = check.validated
          if (seenPlatforms.add(v.platformKey) && seenAccounts.add(v.accountSignature)) {
            result.add(v.toSocialLink())
          }
        }
      }
    }
    return result
  }

  /**
   * Audits existing legacy cards without modifying or deleting any user data.
   */
  fun auditLegacyCard(
    ad: AdvertiserAd,
    extraPlatforms: List<CustomSocialPlatformRule> = emptyList(),
  ): LegacyCardAuditReport {
    val invalid = mutableListOf<SocialLink>()
    val duplicates = mutableListOf<SocialLink>()
    val seenPlatforms = mutableSetOf<String>()
    val seenAccounts = mutableSetOf<String>()

    ad.socialLinks.forEach { link ->
      if (link.platform == SocialPlatform.WHATSAPP) {
        val validWa = buildWhatsAppLink(link.url, "")
        if (validWa == null) {
          invalid.add(link)
        } else if (!seenPlatforms.add(SocialPlatform.WHATSAPP.name)) {
          duplicates.add(link)
        }
      } else {
        when (val check = validateSingleSocialUrl(link.url, extraPlatforms)) {
          is SocialLinkFieldState.Valid -> {
            val v = check.validated
            val addedPlatform = seenPlatforms.add(v.platformKey)
            val addedAccount = seenAccounts.add(v.accountSignature)
            if (!addedPlatform || !addedAccount) {
              duplicates.add(link)
            }
          }
          else -> invalid.add(link)
        }
      }
    }

    return LegacyCardAuditReport(
      adId = ad.id,
      adName = ad.name,
      invalidLinks = invalid,
      duplicateLinks = duplicates,
    )
  }

  fun auditLegacyCards(
    ads: List<AdvertiserAd>,
    extraPlatforms: List<CustomSocialPlatformRule> = emptyList(),
  ): List<LegacyCardAuditReport> =
    ads.map { auditLegacyCard(it, extraPlatforms) }.filter { it.hasIssues }

  private fun parseQueryParams(rawQuery: String?): Map<String, String> {
    if (rawQuery.isNullOrBlank()) return emptyMap()
    return buildMap {
      rawQuery.split('&').forEach { pair ->
        val idx = pair.indexOf('=')
        if (idx > 0) {
          val k = pair.substring(0, idx).lowercase(Locale.US)
          val v = pair.substring(idx + 1)
          put(k, v)
        }
      }
    }
  }

  private fun rejected(reason: String): SocialLinkFieldState.Rejected =
    SocialLinkFieldState.Rejected(
      title = REJECTED_TITLE,
      message = REJECTED_MESSAGE,
      detailReason = reason,
    )
}
