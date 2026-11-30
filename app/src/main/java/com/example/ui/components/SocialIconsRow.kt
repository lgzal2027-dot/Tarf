package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CustomSocialPlatformRule
import com.example.model.SocialLink
import com.example.model.SocialLinkValidator
import com.example.model.SocialPlatform
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.InstagramOrange
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.InstagramPurple
import com.example.ui.theme.InstagramRed
import com.example.ui.theme.InstagramYellow
import com.example.ui.theme.LinkedInBlue
import com.example.ui.theme.OtherLinkTeal
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.SnapchatYellow
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TikTokBlack
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokMagenta
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.XBlack
import com.example.ui.theme.YouTubeRed

@Composable
fun SocialIconsRow(
  adId: String,
  socialLinks: List<SocialLink>,
  onLinkClick: (SocialLink) -> Unit,
  modifier: Modifier = Modifier,
  iconSize: Dp = 28.dp,
  spacing: Dp = 5.dp,
  extraAllowedPlatforms: List<CustomSocialPlatformRule> = emptyList(),
) {
  val visibleLinks =
    SocialLinkValidator.filterSafeClickableLinks(socialLinks, extraAllowedPlatforms)
  if (visibleLinks.isEmpty()) return
  val effectiveIconSize = if (visibleLinks.size > 5) 24.dp else iconSize
  val effectiveSpacing = if (visibleLinks.size > 5) 4.dp else spacing
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(effectiveSpacing, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    visibleLinks.take(6).forEach { link ->
      SocialPlatformIconButton(
        platform = link.platform,
        onClick = { onLinkClick(link) },
        iconSize = effectiveIconSize,
        modifier = Modifier.testTag("social_${link.platform.name.lowercase()}_$adId"),
      )
    }
  }
}

@Composable
fun SocialPlatformIconButton(
  platform: SocialPlatform,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  iconSize: Dp = 28.dp,
) {
  val bgModifier =
    when (platform) {
      SocialPlatform.WHATSAPP -> Modifier.background(WhatsAppGreen)
      SocialPlatform.INSTAGRAM ->
        Modifier.background(
          Brush.linearGradient(
            colors =
              listOf(
                InstagramYellow,
                InstagramOrange,
                InstagramRed,
                InstagramPink,
                InstagramPurple,
              ),
            start = Offset(0f, Float.POSITIVE_INFINITY),
            end = Offset(Float.POSITIVE_INFINITY, 0f),
          ),
        )
      SocialPlatform.SNAPCHAT -> Modifier.background(SnapchatYellow)
      SocialPlatform.TIKTOK ->
        Modifier
          .background(TikTokBlack)
          .border(width = 1.dp, color = Color.White.copy(alpha = 0.45f), shape = CircleShape)
      SocialPlatform.TELEGRAM -> Modifier.background(TelegramBlue)
      SocialPlatform.FACEBOOK -> Modifier.background(FacebookBlue)
      SocialPlatform.X ->
        Modifier
          .background(XBlack)
          .border(width = 1.dp, color = Color.White.copy(alpha = 0.45f), shape = CircleShape)
      SocialPlatform.YOUTUBE -> Modifier.background(YouTubeRed)
      SocialPlatform.LINKEDIN -> Modifier.background(LinkedInBlue)
      SocialPlatform.OTHER ->
        Modifier.background(
          Brush.linearGradient(colors = listOf(OtherLinkTeal, PromoPurpleGlow)),
        )
    }

  Box(
    modifier =
      modifier
        .size(iconSize)
        .shadow(elevation = 4.dp, shape = CircleShape)
        .clip(CircleShape)
        .then(bgModifier)
        .semantics { contentDescription = "التواصل عبر ${platform.displayNameAr}" }
        .clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    when (platform) {
      SocialPlatform.WHATSAPP -> WhatsAppGlyph(Modifier.fillMaxSize(0.58f))
      SocialPlatform.INSTAGRAM -> InstagramGlyph(Modifier.fillMaxSize(0.56f))
      SocialPlatform.SNAPCHAT -> SnapchatGlyph(Modifier.fillMaxSize(0.60f))
      SocialPlatform.TIKTOK -> TikTokGlyph(Modifier.fillMaxSize(0.58f))
      SocialPlatform.TELEGRAM -> TelegramGlyph(Modifier.fillMaxSize(0.58f))
      SocialPlatform.FACEBOOK -> FacebookGlyph(Modifier.fillMaxSize(0.58f))
      SocialPlatform.X -> XGlyph(Modifier.fillMaxSize(0.52f))
      SocialPlatform.YOUTUBE -> YouTubeGlyph(Modifier.fillMaxSize(0.56f))
      SocialPlatform.LINKEDIN -> LinkedInGlyph(Modifier.fillMaxSize(0.58f))
      SocialPlatform.OTHER ->
        Icon(
          imageVector = Icons.Filled.Language,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.fillMaxSize(0.60f),
        )
    }
  }
}

@Composable
private fun WhatsAppGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    // Speech bubble circle with bottom-left tail
    val bubblePath =
      Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(w * 0.08f, h * 0.06f, w * 0.94f, h * 0.90f))
      }
    drawPath(
      path = bubblePath,
      color = Color.White,
      style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    val tail =
      Path().apply {
        moveTo(w * 0.22f, h * 0.72f)
        lineTo(w * 0.08f, h * 0.95f)
        lineTo(w * 0.36f, h * 0.84f)
      }
    drawPath(path = tail, color = Color.White)
    // Handset silhouette inside
    val phone =
      Path().apply {
        moveTo(w * 0.36f, h * 0.30f)
        cubicTo(w * 0.32f, h * 0.36f, w * 0.34f, h * 0.50f, w * 0.44f, h * 0.60f)
        cubicTo(w * 0.54f, h * 0.70f, w * 0.66f, h * 0.70f, w * 0.71f, h * 0.64f)
      }
    drawPath(
      path = phone,
      color = Color.White,
      style = Stroke(width = w * 0.14f, cap = StrokeCap.Round),
    )
  }
}

@Composable
private fun InstagramGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokeWidth = w * 0.12f
    drawRoundRect(
      color = Color.White,
      topLeft = Offset(w * 0.08f, h * 0.08f),
      size = Size(w * 0.84f, h * 0.84f),
      cornerRadius = CornerRadius(w * 0.26f, h * 0.26f),
      style = Stroke(width = strokeWidth),
    )
    drawCircle(
      color = Color.White,
      radius = w * 0.21f,
      center = Offset(w * 0.50f, h * 0.50f),
      style = Stroke(width = strokeWidth),
    )
    drawCircle(
      color = Color.White,
      radius = w * 0.065f,
      center = Offset(w * 0.73f, h * 0.27f),
    )
  }
}

@Composable
private fun SnapchatGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val ghost =
      Path().apply {
        moveTo(w * 0.50f, h * 0.10f)
        cubicTo(w * 0.28f, h * 0.10f, w * 0.26f, h * 0.30f, w * 0.27f, h * 0.44f)
        lineTo(w * 0.20f, h * 0.48f)
        cubicTo(w * 0.14f, h * 0.51f, w * 0.18f, h * 0.57f, w * 0.25f, h * 0.57f)
        cubicTo(w * 0.25f, h * 0.67f, w * 0.16f, h * 0.74f, w * 0.12f, h * 0.77f)
        cubicTo(w * 0.16f, h * 0.82f, w * 0.26f, h * 0.82f, w * 0.33f, h * 0.85f)
        cubicTo(w * 0.41f, h * 0.90f, w * 0.59f, h * 0.90f, w * 0.67f, h * 0.85f)
        cubicTo(w * 0.74f, h * 0.82f, w * 0.84f, h * 0.82f, w * 0.88f, h * 0.77f)
        cubicTo(w * 0.84f, h * 0.74f, w * 0.75f, h * 0.67f, w * 0.75f, h * 0.57f)
        cubicTo(w * 0.82f, h * 0.57f, w * 0.86f, h * 0.51f, w * 0.80f, h * 0.48f)
        lineTo(w * 0.73f, h * 0.44f)
        cubicTo(w * 0.74f, h * 0.30f, w * 0.72f, h * 0.10f, w * 0.50f, h * 0.10f)
        close()
      }
    drawPath(path = ghost, color = Color.Black)
  }
}

@Composable
private fun TikTokGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    fun drawNote(offsetX: Float, offsetY: Float, color: Color) {
      val note =
        Path().apply {
          moveTo(w * 0.56f + offsetX, h * 0.14f + offsetY)
          lineTo(w * 0.56f + offsetX, h * 0.66f + offsetY)
          cubicTo(
            w * 0.56f + offsetX,
            h * 0.82f + offsetY,
            w * 0.36f + offsetX,
            h * 0.88f + offsetY,
            w * 0.26f + offsetX,
            h * 0.78f + offsetY,
          )
          cubicTo(
            w * 0.16f + offsetX,
            h * 0.68f + offsetY,
            w * 0.24f + offsetX,
            h * 0.50f + offsetY,
            w * 0.42f + offsetX,
            h * 0.53f + offsetY,
          )
        }
      drawPath(
        path = note,
        color = color,
        style = Stroke(width = w * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
      val flag =
        Path().apply {
          moveTo(w * 0.56f + offsetX, h * 0.16f + offsetY)
          cubicTo(
            w * 0.60f + offsetX,
            h * 0.31f + offsetY,
            w * 0.72f + offsetX,
            h * 0.37f + offsetY,
            w * 0.84f + offsetX,
            h * 0.37f + offsetY,
          )
        }
      drawPath(
        path = flag,
        color = color,
        style = Stroke(width = w * 0.15f, cap = StrokeCap.Round),
      )
    }

    drawNote(offsetX = -w * 0.04f, offsetY = -h * 0.03f, color = TikTokCyan)
    drawNote(offsetX = w * 0.04f, offsetY = h * 0.03f, color = TikTokMagenta)
    drawNote(offsetX = 0f, offsetY = 0f, color = Color.White)
  }
}

@Composable
private fun TelegramGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val plane =
      Path().apply {
        moveTo(w * 0.90f, h * 0.15f)
        lineTo(w * 0.08f, h * 0.48f)
        lineTo(w * 0.37f, h * 0.59f)
        lineTo(w * 0.78f, h * 0.28f)
        lineTo(w * 0.46f, h * 0.63f)
        lineTo(w * 0.44f, h * 0.86f)
        lineTo(w * 0.58f, h * 0.72f)
        lineTo(w * 0.76f, h * 0.85f)
        close()
      }
    drawPath(path = plane, color = Color.White)
  }
}

@Composable
private fun FacebookGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokeW = w * 0.20f
    val stem =
      Path().apply {
        moveTo(w * 0.56f, h * 0.94f)
        lineTo(w * 0.56f, h * 0.30f)
        cubicTo(w * 0.56f, h * 0.14f, w * 0.64f, h * 0.10f, w * 0.78f, h * 0.10f)
      }
    drawPath(
      path = stem,
      color = Color.White,
      style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawLine(
      color = Color.White,
      start = Offset(w * 0.34f, h * 0.48f),
      end = Offset(w * 0.76f, h * 0.48f),
      strokeWidth = strokeW * 0.92f,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
private fun XGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokeW = w * 0.16f
    drawLine(
      color = Color.White,
      start = Offset(w * 0.14f, h * 0.12f),
      end = Offset(w * 0.86f, h * 0.88f),
      strokeWidth = strokeW,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = Color.White,
      start = Offset(w * 0.86f, h * 0.12f),
      end = Offset(w * 0.14f, h * 0.88f),
      strokeWidth = strokeW,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
private fun YouTubeGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val play =
      Path().apply {
        moveTo(w * 0.32f, h * 0.18f)
        lineTo(w * 0.84f, h * 0.50f)
        lineTo(w * 0.32f, h * 0.82f)
        close()
      }
    drawPath(path = play, color = Color.White)
  }
}

@Composable
private fun LinkedInGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokeW = w * 0.16f
    // Dot of 'i'
    drawCircle(
      color = Color.White,
      radius = w * 0.09f,
      center = Offset(w * 0.24f, h * 0.22f),
    )
    // Stem of 'i'
    drawLine(
      color = Color.White,
      start = Offset(w * 0.24f, h * 0.42f),
      end = Offset(w * 0.24f, h * 0.84f),
      strokeWidth = strokeW,
      cap = StrokeCap.Round,
    )
    // 'n' arch
    val nPath =
      Path().apply {
        moveTo(w * 0.48f, h * 0.84f)
        lineTo(w * 0.48f, h * 0.42f)
        cubicTo(w * 0.56f, h * 0.34f, w * 0.82f, h * 0.36f, w * 0.82f, h * 0.56f)
        lineTo(w * 0.82f, h * 0.84f)
      }
    drawPath(
      path = nPath,
      color = Color.White,
      style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

