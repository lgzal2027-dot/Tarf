package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Core Midnight Luxury Palette
val MidnightTop = Color(0xFF080B14)
val MidnightBottom = Color(0xFF101526)
val GlassSurface = Color(0x0FFFFFFF)
val GlassBorder = Color(0x1FFFFFFF)
val GlassDarkSurface = Color(0xCC12172A)

// Promo Banner & Accents
val PromoBgStart = Color(0xFF191336)
val PromoBgMid = Color(0xFF120F29)
val PromoBgEnd = Color(0xFF0E1324)
val PromoPurpleGlow = Color(0xFFA855F7)

// Register CTA Gradient
val WarmAmber = Color(0xFFFBBF24)
val WarmOrange = Color(0xFFF97316)
val VibrantPink = Color(0xFFDB2777)

// Verified Badge Blue
val VerifiedBlue = Color(0xFF2196F3)
val VerifiedCheckWhite = Color(0xFFFFFFFF)

// Card Glow Frame Themes
val PurpleFrameStart = Color(0xFFC084FC)
val PurpleFrameMid = Color(0xFF8B5CF6)
val PurpleFrameEnd = Color(0xFFEC4899)

val CyanFrameStart = Color(0xFF22D3EE)
val CyanFrameMid = Color(0xFF38BDF8)
val CyanFrameEnd = Color(0xFF6366F1)

val GoldFrameStart = Color(0xFFFDE047)
val GoldFrameMid = Color(0xFFF59E0B)
val GoldFrameEnd = Color(0xFFEA580C)

val PinkFrameStart = Color(0xFFF472B6)
val PinkFrameMid = Color(0xFFEC4899)
val PinkFrameEnd = Color(0xFFA855F7)

val EmeraldFrameStart = Color(0xFF34D399)
val EmeraldFrameMid = Color(0xFF10B981)
val EmeraldFrameEnd = Color(0xFF059669)

val SunsetFrameStart = Color(0xFFFBBF24)
val SunsetFrameMid = Color(0xFFF97316)
val SunsetFrameEnd = Color(0xFFEF4444)

// Official Social Brand Colors
val WhatsAppGreen = Color(0xFF25D366)
val InstagramYellow = Color(0xFFF09433)
val InstagramOrange = Color(0xFFE6683C)
val InstagramRed = Color(0xFFDC2743)
val InstagramPink = Color(0xFFCC2366)
val InstagramPurple = Color(0xFFBC1888)
val SnapchatYellow = Color(0xFFFFFC00)
val TikTokBlack = Color(0xFF050505)
val TikTokCyan = Color(0xFF25F4EE)
val TikTokMagenta = Color(0xFFFE2C55)
val TelegramBlue = Color(0xFF229ED9)
val FacebookBlue = Color(0xFF1877F2)
val XBlack = Color(0xFF0F1419)
val YouTubeRed = Color(0xFFFF0000)
val LinkedInBlue = Color(0xFF0A66C2)
val OtherLinkTeal = Color(0xFF0EA5E9)

/**
 * Lightweight built-in Material Design 24x24 vector icons replacing the ~35MB
 * material-icons-extended artifact for fast builds and reliable Google Play publishing.
 */
object TarfIcons {
  private fun icon(
    name: String,
    pathData: String,
    autoMirror: Boolean = false,
  ): ImageVector =
    ImageVector.Builder(
      name = name,
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = autoMirror,
    ).addPath(
      pathData = PathParser().parsePathString(pathData).toNodes(),
      pathFillType = PathFillType.NonZero,
      fill = SolidColor(Color.Black),
      strokeLineCap = StrokeCap.Butt,
      strokeLineJoin = StrokeJoin.Bevel,
    ).build()

  val Chat: ImageVector by lazy {
    icon(
      "Chat",
      "M20,2H4C2.9,2 2,2.9 2,4v18l4,-4h14c1.1,0 2,-0.9 2,-2V4C22,2.9 21.1,2 20,2zM6,9h12v2H6V9zM14,14H6v-2h8V14zM18,8H6V6h12V8z",
      autoMirror = true,
    )
  }

  val Logout: ImageVector by lazy {
    icon(
      "Logout",
      "M17,7l-1.41,1.41L18.17,11H8v2h10.17l-2.58,2.58L17,17l5,-5L17,7zM4,5h8V3H4C2.9,3 2,3.9 2,5v14c0,1.1 0.9,2 2,2h8v-2H4V5z",
      autoMirror = true,
    )
  }

  val OpenInNew: ImageVector by lazy {
    icon(
      "OpenInNew",
      "M19,19H5V5h7V3H5C3.89,3 3,3.9 3,5v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2v-7h-2V19zM14,3v2h3.59l-9.83,9.83l1.41,1.41L19,6.41V10h2V3H14z",
      autoMirror = true,
    )
  }

  val Undo: ImageVector by lazy {
    icon(
      "Undo",
      "M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88c3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z",
      autoMirror = true,
    )
  }

  val AddAPhoto: ImageVector by lazy {
    icon(
      "AddAPhoto",
      "M3,4V1h2v3h3v2H5v3H3V6H0V4H3zM6,10V7h3V4h7l1.83,2H21c1.1,0 2,0.9 2,2v12c0,1.1 -0.9,2 -2,2H5c-1.1,0 -2,-0.9 -2,-2V10H6zM13,19c2.76,0 5,-2.24 5,-5s-2.24,-5 -5,-5s-5,2.24 -5,5S10.24,19 13,19zM9.8,14c0,1.77 1.43,3.2 3.2,3.2s3.2,-1.43 3.2,-3.2s-1.43,-3.2 -3.2,-3.2S9.8,12.23 9.8,14z",
    )
  }

  val AddPhotoAlternate: ImageVector by lazy {
    icon(
      "AddPhotoAlternate",
      "M19,7v2.99s-1.99,0.01 -2,0V7h-3s0.01,-1.99 0,-2h3V2h2v3h3v2H19zM16,11V8h-3V5H5C3.9,5 3,5.9 3,7v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2v-8H16zM5,19l3,-4l2,3l3,-4l4,5H5z",
    )
  }

  val AdminPanelSettings: ImageVector by lazy {
    icon(
      "AdminPanelSettings",
      "M17,11c0.34,0 0.67,0.04 1,0.09V6.27L10.5,3L3,6.27v4.91c0,4.54 3.2,8.79 7.5,9.82c0.55,-0.13 1.08,-0.32 1.6,-0.55C11.41,19.47 11,18.28 11,17C11,13.69 13.69,11 17,11zM17,13c-2.21,0 -4,1.79 -4,4s1.79,4 4,4s4,-1.79 4,-4S19.21,13 17,13zM17,18.38c-0.76,0 -1.38,-0.62 -1.38,-1.38s0.62,-1.38 1.38,-1.38s1.38,0.62 1.38,1.38S17.76,18.38 17,18.38z",
    )
  }

  val ArrowDownward: ImageVector by lazy {
    icon(
      "ArrowDownward",
      "M20,12l-1.41,-1.41L13,16.17V4h-2v12.17l-5.58,-5.59L4,12l8,8L20,12z",
    )
  }

  val ArrowUpward: ImageVector by lazy {
    icon(
      "ArrowUpward",
      "M4,12l1.41,1.41L11,7.83V20h2V7.83l5.58,5.59L20,12l-8,-8L4,12z",
    )
  }

  val AutoAwesome: ImageVector by lazy {
    icon(
      "AutoAwesome",
      "M19,9l1.25,-2.75L23,5l-2.75,-1.25L19,1l-1.25,2.75L15,5l2.75,1.25L19,9zM11.5,9.5L9,4L6.5,9.5L1,12l5.5,2.5L9,20l2.5,-5.5L17,12L11.5,9.5zM19,15l-1.25,2.75L15,19l2.75,1.25L19,23l1.25,-2.75L23,19l-2.75,-1.25L19,15z",
    )
  }

  val AutoFixHigh: ImageVector by lazy {
    icon(
      "AutoFixHigh",
      "M7.5,5.6L10,7L8.6,4.5L10,2L7.5,3.4L5,2l1.4,2.5L5,7L7.5,5.6zM19.5,15.4L17,14l1.4,2.5L17,19l2.5,-1.4L22,19l-1.4,-2.5L22,14L19.5,15.4zM22,2l-2.5,1.4L17,2l1.4,2.5L17,7l2.5,-1.4L22,7l-1.4,-2.5L22,2zM14.37,7.29c-0.39,-0.39 -1.02,-0.39 -1.41,0L1.29,18.96c-0.39,0.39 -0.39,1.02 0,1.41l2.34,2.34c0.39,0.39 1.02,0.39 1.41,0L16.7,11.05c0.39,-0.39 0.39,-1.02 0,-1.41L14.37,7.29zM13.34,12.78l-2.12,-2.12l2.44,-2.44l2.12,2.12L13.34,12.78z",
    )
  }

  val CloudOff: ImageVector by lazy {
    icon(
      "CloudOff",
      "M19.35,10.04C18.67,6.59 15.64,4 12,4c-1.48,0 -2.85,0.43 -4.01,1.17l1.46,1.46C10.21,6.23 11.08,6 12,6c3.04,0 5.5,2.46 5.5,5.5v0.5H19c1.66,0 3,1.34 3,3c0,1.13 -0.64,2.11 -1.56,2.62l1.45,1.45C23.16,18.16 24,16.68 24,15C24,12.36 21.95,10.22 19.35,10.04zM3,5.27l2.75,2.74C2.56,8.15 0,10.77 0,14c0,3.31 2.69,6 6,6h11.73l2,2L21,20.73L4.27,4L3,5.27zM7.73,10l8,8H6c-2.21,0 -4,-1.79 -4,-4s1.79,-4 4,-4H7.73z",
    )
  }

  val Block: ImageVector by lazy {
    icon(
      "Block",
      "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10s10,-4.48 10,-10S17.52,2 12,2zM4,12c0,-4.42 3.58,-8 8,-8c1.85,0 3.55,0.63 4.9,1.69L5.69,16.9C4.63,15.55 4,13.85 4,12zM12,20c-1.85,0 -3.55,-0.63 -4.9,-1.69L18.31,7.1C19.37,8.45 20,10.15 20,12C20,16.42 16.42,20 12,20z",
    )
  }

  val DeleteOutline: ImageVector by lazy {
    icon(
      "DeleteOutline",
      "M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6V19zM8,9h8v10H8V9zM15.5,4l-1,-1h-5l-1,1H5v2h14V4H15.5z",
    )
  }

  val FlashOn: ImageVector by lazy {
    icon("FlashOn", "M7,2v11h3v9l7,-12h-4l4,-8H7z")
  }

  val History: ImageVector by lazy {
    icon(
      "History",
      "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89l0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7s-3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9S17.97,3 13,3zM12,8v5l4.28,2.54l0.72,-1.21l-3.5,-2.08V8H12z",
    )
  }

  val Language: ImageVector by lazy {
    icon(
      "Language",
      "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM18.92,8h-2.95c-0.32,-1.25 -0.78,-2.45 -1.38,-3.56C16.43,5.07 17.96,6.35 18.92,8zM12,4.04c0.83,1.2 1.48,2.53 1.91,3.96h-3.82C10.52,6.57 11.17,5.24 12,4.04zM4.26,14C4.1,13.36 4,12.69 4,12s0.1,-1.36 0.26,-2h3.38c-0.08,0.66 -0.14,1.32 -0.14,2s0.06,1.34 0.14,2H4.26zM5.08,16h2.95c0.32,1.25 0.78,2.45 1.38,3.56C7.57,18.93 6.04,17.66 5.08,16zM8.03,8H5.08c0.96,-1.66 2.49,-2.93 4.33,-3.56C8.81,5.55 8.35,6.75 8.03,8zM12,19.96c-0.83,-1.2 -1.48,-2.53 -1.91,-3.96h3.82C13.48,17.43 12.83,18.76 12,19.96zM14.34,14H9.66c-0.09,-0.66 -0.16,-1.32 -0.16,-2s0.07,-1.35 0.16,-2h4.68c0.09,0.65 0.16,1.32 0.16,2S14.43,13.34 14.34,14zM14.59,19.56c0.6,-1.11 1.06,-2.31 1.38,-3.56h2.95C17.96,17.65 16.43,18.93 14.59,19.56zM16.36,14c0.08,-0.66 0.14,-1.32 0.14,-2s-0.06,-1.34 -0.14,-2h3.38c0.16,0.64 0.26,1.31 0.26,2s-0.1,1.36 -0.26,2H16.36z",
    )
  }

  val Link: ImageVector by lazy {
    icon(
      "Link",
      "M3.9,12c0,-1.71 1.39,-3.1 3.1,-3.1h4V7H7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-1.9H7C5.29,15.1 3.9,13.71 3.9,12zM8,13h8v-2H8V13zM17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1s-1.39,3.1 -3.1,3.1h-4V17h4c2.76,0 5,-2.24 5,-5S19.76,7 17,7z",
    )
  }

  val PersonAddAlt1: ImageVector by lazy {
    icon(
      "PersonAddAlt1",
      "M13,8c0,-2.21 -1.79,-4 -4,-4S5,5.79 5,8s1.79,4 4,4S13,10.21 13,8zM15,10v2h3v3h2v-3h3v-2h-3V7h-2v3H15zM1,18v2h16v-2c0,-2.66 -5.33,-4 -8,-4S1,15.34 1,18z",
    )
  }

  val Public: ImageVector by lazy { Language }

  val Publish: ImageVector by lazy {
    icon("Publish", "M5,4v2h14V4H5zM5,14h4v6h6v-6h4l-7,-7L5,14z")
  }

  val Restore: ImageVector by lazy { History }

  val Save: ImageVector by lazy {
    icon(
      "Save",
      "M17,3H5C3.89,3 3,3.9 3,5v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V7L17,3zM12,19c-1.66,0 -3,-1.34 -3,-3s1.34,-3 3,-3s3,1.34 3,3S13.66,19 12,19zM15,9H5V5h10V9z",
    )
  }

  val Schedule: ImageVector by lazy {
    icon(
      "Schedule",
      "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8s8,3.58 8,8S16.42,20 12,20zM12.5,7H11v6l5.25,3.15l0.75,-1.23l-4.5,-2.67V7z",
    )
  }

  val SearchOff: ImageVector by lazy {
    icon(
      "SearchOff",
      "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5C16,5.91 13.09,3 9.5,3C6.08,3 3.28,5.64 3.03,9h2.02C5.3,6.75 7.18,5 9.5,5C11.99,5 14,7.01 14,9.5S11.99,14 9.5,14c-0.17,0 -0.33,-0.03 -0.5,-0.05v2.02C9.17,15.99 9.33,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57L14,14.71v0.79l5,4.99L20.49,19L15.5,14zM6.47,10.82L4,13.29l-2.47,-2.47l-0.71,0.71L3.29,14l-2.47,2.47l0.71,0.71L4,14.71l2.47,2.47l0.71,-0.71L4.71,14l2.47,-2.47L6.47,10.82z",
    )
  }

  val Style: ImageVector by lazy {
    icon(
      "Style",
      "M2.53,19.65l1.34,0.56v-9.03l-2.43,5.86C1.03,18.06 1.52,19.23 2.53,19.65zM22.03,15.95L17.07,3.98c-0.31,-0.75 -1.04,-1.21 -1.81,-1.23c-0.26,0 -0.53,0.04 -0.79,0.15L7.1,5.95c-0.75,0.31 -1.21,1.03 -1.23,1.8c-0.01,0.27 0.04,0.54 0.15,0.8l4.96,11.97c0.31,0.76 1.05,1.22 1.83,1.23c0.26,0 0.52,-0.05 0.77,-0.15l7.36,-3.05C21.96,18.13 22.45,16.96 22.03,15.95zM7.88,8.75c-0.55,0 -1,-0.45 -1,-1s0.45,-1 1,-1s1,0.45 1,1S8.43,8.75 7.88,8.75zM5.88,19.75c0,1.1 0.9,2 2,2h1.45l-3.45,-8.34V19.75z",
    )
  }

  val Tune: ImageVector by lazy {
    icon(
      "Tune",
      "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6H13zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2H21zM15,9h2V7h4V5h-4V3h-2V9z",
    )
  }

  val UploadFile: ImageVector by lazy {
    icon(
      "UploadFile",
      "M14,2H6C4.9,2 4.01,2.9 4.01,4L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8L14,2zM18,20H6V4h7v5h5V20zM8,15.01l1.41,1.41L11,14.84V19h2v-4.16l1.59,1.59L16,15.01L12.01,11L8,15.01z",
    )
  }

  val Verified: ImageVector by lazy {
    icon(
      "Verified",
      "M23,12l-2.44,-2.79l0.34,-3.69l-3.61,-0.82L15.4,1.5L12,2.96L8.6,1.5L6.71,4.69L3.1,5.5l0.34,3.7L1,12l2.44,2.79l-0.34,3.7l3.61,0.82L8.6,22.5l3.4,-1.47l3.4,1.46l1.89,-3.19l3.61,-0.82l-0.34,-3.69L23,12zM10.09,16.72l-3.8,-3.81l1.48,-1.48l2.32,2.33l5.85,-5.87l1.48,1.48L10.09,16.72z",
    )
  }

  val VerifiedUser: ImageVector by lazy {
    icon(
      "VerifiedUser",
      "M12,1L3,5v6c0,5.55 3.84,10.74 9,12c5.16,-1.26 9,-6.45 9,-12V5L12,1zM10,17l-4,-4l1.41,-1.41L10,14.17l6.59,-6.59L18,9L10,17z",
    )
  }

  val Visibility: ImageVector by lazy {
    icon(
      "Visibility",
      "M12,4.5C7,4.5 2.73,7.61 1,12c1.73,4.39 6,7.5 11,7.5s9.27,-3.11 11,-7.5C21.27,7.61 17,4.5 12,4.5zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5s5,2.24 5,5S14.76,17 12,17zM12,9c-1.66,0 -3,1.34 -3,3s1.34,3 3,3s3,-1.34 3,-3S13.66,9 12,9z",
    )
  }

  val VisibilityOff: ImageVector by lazy {
    icon(
      "VisibilityOff",
      "M12,7c2.76,0 5,2.24 5,5c0,0.65 -0.13,1.26 -0.36,1.83l2.92,2.92c1.51,-1.26 2.7,-2.89 3.43,-4.75c-1.73,-4.39 -6,-7.5 -11,-7.5c-1.4,0 -2.74,0.25 -3.98,0.7l2.16,2.16C10.74,7.13 11.35,7 12,7zM2,4.27l2.28,2.28l0.46,0.46C3.08,8.3 1.78,10.02 1,12c1.73,4.39 6,7.5 11,7.5c1.55,0 3.03,-0.3 4.38,-0.84l0.42,0.42L19.73,22L21,20.73L3.27,3L2,4.27zM7.53,9.8l1.55,1.55C9.03,11.56 9,11.78 9,12c0,1.66 1.34,3 3,3c0.22,0 0.44,-0.03 0.65,-0.08l1.55,1.55c-0.67,0.33 -1.41,0.53 -2.2,0.53c-2.76,0 -5,-2.24 -5,-5C7,11.21 7.2,10.47 7.53,9.8z",
    )
  }

  val WarningAmber: ImageVector by lazy {
    icon(
      "WarningAmber",
      "M12,5.99L19.53,19H4.47L12,5.99M12,2L1,21h22L12,2L12,2zM13,16h-2v2h2V16zM13,10h-2v4h2V10z",
    )
  }
}


