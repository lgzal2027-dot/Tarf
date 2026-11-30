package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.header.TickerConfig
import com.example.header.TickerDirection
import com.example.header.TickerDisplayMode
import com.example.header.HeaderConfig
import com.example.header.HeaderGradientDirection
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.resolveArabicFontFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TickerBar(
  message: String =
    "تنبيه: عروض خاصة وحصرية لفترة محدودة... انشر حسابك الآن وابدأ بالتعارف   •   توثيق فوري للحسابات المميزة   •   تواصل مباشر وسريع عبر جميع المنصات",
  config: TickerConfig? = null,
  modifier: Modifier = Modifier,
) {
  if (config == null) {
    val shape = RoundedCornerShape(12.dp)
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .clip(shape)
          .background(Color.White.copy(alpha = 0.05f))
          .border(width = 1.dp, color = GlassBorder, shape = shape)
          .padding(horizontal = 12.dp, vertical = 9.dp)
          .testTag("ticker_bar"),
      contentAlignment = Alignment.CenterStart,
    ) {
      Text(
        text = message,
        maxLines = 1,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.9f),
          ),
        modifier =
          Modifier
            .fillMaxWidth()
            .basicMarquee(
              iterations = Int.MAX_VALUE,
              velocity = 38.dp,
            ),
      )
    }
    return
  }

  val safe = remember(config) { config.sanitized() }
  if (!safe.enabled) return

  val activeMessages = remember(safe.messages) { safe.activeOrderedMessages }
  val combinedText = remember(safe) { safe.combinedText().ifBlank { message } }
  val shape = RoundedCornerShape(safe.cornerRadiusDp.dp)
  val textColor = HeaderConfig.parseColorOr(safe.textColorHex, Color.White)
  val bgSolid = HeaderConfig.parseColorOr(safe.backgroundColorHex, Color(0xFF151A2E)).copy(alpha = safe.backgroundAlpha)
  val gradStart = HeaderConfig.parseColorOr(safe.gradientStartHex, Color(0xFF1D1340)).copy(alpha = safe.backgroundAlpha)
  val gradEnd = HeaderConfig.parseColorOr(safe.gradientEndHex, Color(0xFF0B253C)).copy(alpha = safe.backgroundAlpha)
  val borderColor = HeaderConfig.parseColorOr(safe.borderColorHex, GlassBorder)
  val shadowColor =
    if (safe.glowEnabled) {
      HeaderConfig.parseColorOr(safe.glowColorHex, Color(0xFF22D3EE))
    } else {
      HeaderConfig.parseColorOr(safe.shadowColorHex, Color.Black)
    }

  val bgBrush =
    if (safe.useGradient) {
      when (HeaderGradientDirection.fromKey(safe.gradientDirection)) {
        HeaderGradientDirection.HORIZONTAL -> Brush.horizontalGradient(listOf(gradStart, gradEnd))
        HeaderGradientDirection.VERTICAL -> Brush.verticalGradient(listOf(gradStart, gradEnd))
        HeaderGradientDirection.DIAGONAL -> Brush.linearGradient(listOf(gradStart, gradEnd))
      }
    } else {
      Brush.horizontalGradient(listOf(bgSolid, bgSolid))
    }

  val resolvedWeight =
    when {
      safe.fontWeight >= 900 -> FontWeight.Black
      safe.fontWeight >= 800 -> FontWeight.ExtraBold
      safe.fontWeight >= 700 -> FontWeight.Bold
      safe.fontWeight >= 600 -> FontWeight.SemiBold
      safe.fontWeight >= 500 -> FontWeight.Medium
      else -> FontWeight.Normal
    }

  val tickerLayoutDir =
    if (safe.direction == TickerDirection.LTR) LayoutDirection.Ltr else LayoutDirection.Rtl

  val effectiveElevation = if (safe.glowEnabled) safe.elevationDp.coerceAtLeast(8f) else safe.elevationDp

  Box(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth(fraction = (safe.widthPercent / 100f).coerceIn(0.7f, 1.0f))
          .heightIn(min = safe.heightDp.dp)
          .then(
            if (effectiveElevation > 0.1f) {
              Modifier.shadow(
                elevation = effectiveElevation.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
              )
            } else {
              Modifier
            },
          )
          .clip(shape)
          .background(bgBrush)
          .then(
            if (safe.borderEnabled && safe.borderWidthDp > 0.05f) {
              Modifier.border(width = safe.borderWidthDp.dp, color = borderColor, shape = shape)
            } else {
              Modifier
            },
          )
          .testTag("ticker_bar"),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (!safe.backgroundImageUrl.isNullOrBlank()) {
        AsyncImage(
          model = safe.backgroundImageUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.matchParentSize().alpha(safe.backgroundAlpha),
        )
      }

      CompositionLocalProvider(LocalLayoutDirection provides tickerLayoutDir) {
        val textStyle =
          MaterialTheme.typography.bodyMedium.copy(
            fontFamily = resolveArabicFontFamily(safe.fontFamily),
            fontSize = safe.fontSizeSp.sp,
            fontWeight = resolvedWeight,
            color = textColor,
          )

        if (safe.displayMode == TickerDisplayMode.TIMED_ROTATION && activeMessages.isNotEmpty()) {
          var currentIndex by remember(activeMessages) { mutableIntStateOf(0) }
          val currentMsg = activeMessages[currentIndex % activeMessages.size]
          LaunchedEffect(activeMessages, currentIndex) {
            delay(currentMsg.durationSeconds * 1000L)
            currentIndex = (currentIndex + 1) % activeMessages.size
          }
          AnimatedContent(
            targetState = currentMsg.text,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "ticker_timed_rotation",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          ) { shownText ->
            Text(
              text = shownText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = textStyle,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    velocity = safe.speedDpPerSec.dp,
                  ),
            )
          }
        } else {
          Text(
            text = combinedText,
            maxLines = 1,
            style = textStyle,
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .basicMarquee(
                  iterations = Int.MAX_VALUE,
                  velocity = safe.speedDpPerSec.dp,
                ),
          )
        }
      }
    }
  }
}
