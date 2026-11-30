package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.header.HeaderConfig
import com.example.header.HeaderGradientDirection
import com.example.header.HeaderTitleAlignment
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.resolveArabicFontFamily

@Composable
fun HeaderCard(
  onRefreshClick: () -> Unit,
  isRefreshing: Boolean,
  isSignedIn: Boolean = false,
  onAccountClick: () -> Unit = {},
  headerConfig: HeaderConfig = HeaderConfig.Default,
  modifier: Modifier = Modifier,
) {
  val safeConfig = remember(headerConfig) { headerConfig.sanitized() }
  val cardShape = RoundedCornerShape(safeConfig.cornerRadiusDp.dp)
  val spinAngle =
    if (isRefreshing) {
      val infiniteTransition = rememberInfiniteTransition(label = "refresh_spin")
      val animatedAngle by
        infiniteTransition.animateFloat(
          initialValue = 0f,
          targetValue = 360f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 800, easing = LinearEasing),
              repeatMode = RepeatMode.Restart,
            ),
          label = "refresh_angle",
        )
      animatedAngle
    } else {
      0f
    }

  val baseBgColor =
    HeaderConfig.parseColorOr(safeConfig.backgroundColorHex, GlassSurface)
      .copy(alpha = safeConfig.backgroundAlpha)
  val gradStart =
    HeaderConfig.parseColorOr(safeConfig.gradientStartHex, GlassSurface)
      .copy(alpha = safeConfig.backgroundAlpha)
  val gradEnd =
    HeaderConfig.parseColorOr(safeConfig.gradientEndHex, GlassSurface)
      .copy(alpha = safeConfig.backgroundAlpha)
  val borderColor = HeaderConfig.parseColorOr(safeConfig.borderColorHex, GlassBorder)
  val glowColor =
    HeaderConfig.parseColorOr(safeConfig.glowColorHex, Color.Black)
      .copy(alpha = safeConfig.glowIntensity)

  val backgroundBrush: Brush =
    if (safeConfig.useGradient) {
      when (HeaderGradientDirection.fromKey(safeConfig.gradientDirection)) {
        HeaderGradientDirection.HORIZONTAL -> Brush.horizontalGradient(listOf(gradStart, gradEnd))
        HeaderGradientDirection.VERTICAL -> Brush.verticalGradient(listOf(gradStart, gradEnd))
        HeaderGradientDirection.DIAGONAL -> Brush.linearGradient(listOf(gradStart, gradEnd))
      }
    } else {
      Brush.verticalGradient(listOf(baseBgColor, baseBgColor))
    }

  val glassSheenBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          Color.White.copy(alpha = 0.14f),
          Color.White.copy(alpha = 0.03f),
          Color.Transparent,
        ),
    )

  val fallbackTitle = stringResource(id = R.string.app_name)
  val displayTitle = safeConfig.titleText.ifBlank { fallbackTitle }
  val titleFontFamily = resolveArabicFontFamily(safeConfig.fontFamily)
  val titleWeight = safeConfig.resolvedFontWeight()
  val titleColor =
    HeaderConfig.parseColorOr(safeConfig.textColorHex, Color.White)
      .copy(alpha = safeConfig.textAlpha)
  val titleAlign = HeaderTitleAlignment.fromKey(safeConfig.titleAlignment).toTextAlign()
  val density = LocalDensity.current
  val textShadow =
    if (safeConfig.textShadowEnabled) {
      with(density) {
        Shadow(
          color = HeaderConfig.parseColorOr(safeConfig.textShadowColorHex, Color.Black),
          offset = Offset(safeConfig.textShadowOffsetX.dp.toPx(), safeConfig.textShadowOffsetY.dp.toPx()),
          blurRadius = safeConfig.textShadowBlur.dp.toPx(),
        )
      }
    } else {
      null
    }

  val baseTitleStyle =
    MaterialTheme.typography.headlineSmall.copy(
      fontFamily = titleFontFamily,
      fontSize = safeConfig.fontSizeSp.sp,
      fontWeight = titleWeight,
      color = titleColor,
      letterSpacing = safeConfig.textLetterSpacing.sp,
      textAlign = titleAlign,
      textDirection = TextDirection.ContentOrRtl,
      shadow = textShadow,
    )

  val strokeWidthPx = with(density) { (safeConfig.textStrokeWidth * 2f).dp.toPx() }
  val boxAlign =
    when (HeaderTitleAlignment.fromKey(safeConfig.titleAlignment)) {
      HeaderTitleAlignment.START -> Alignment.CenterStart
      HeaderTitleAlignment.CENTER -> Alignment.Center
      HeaderTitleAlignment.END -> Alignment.CenterEnd
    }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = safeConfig.minHeightDp.dp)
        .shadow(
          elevation = safeConfig.elevationDp.dp,
          shape = cardShape,
          ambientColor = glowColor,
          spotColor = glowColor,
        )
        .clip(cardShape)
        .background(backgroundBrush)
        .testTag("header_card_container"),
  ) {
    if (safeConfig.glassEffectEnabled) {
      Box(modifier = Modifier.matchParentSize().background(glassSheenBrush))
    }

    if (safeConfig.borderWidthDp > 0.05f) {
      Box(
        modifier =
          Modifier
            .matchParentSize()
            .border(width = safeConfig.borderWidthDp.dp, color = borderColor, shape = cardShape),
      )
    }

    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = safeConfig.minHeightDp.dp)
          .padding(
            horizontal = safeConfig.paddingHorizontalDp.dp,
            vertical = safeConfig.paddingVerticalDp.dp,
          ),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Box(
        modifier = Modifier.weight(1f),
        contentAlignment = boxAlign,
      ) {
        if (safeConfig.textStrokeEnabled && safeConfig.textStrokeWidth > 0.05f) {
          val strokeColor = HeaderConfig.parseColorOr(safeConfig.textStrokeColorHex, CyanFrameStart)
          Text(
            text = displayTitle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style =
              baseTitleStyle.copy(
                color = strokeColor,
                shadow = null,
                drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round),
              ),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Text(
          text = displayTitle,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          style = baseTitleStyle,
          modifier = Modifier.fillMaxWidth().testTag("header_app_title"),
        )
      }

      Spacer(modifier = Modifier.width(6.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .size(38.dp)
              .clip(CircleShape)
              .background(
                if (isSignedIn) CyanFrameStart.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
              )
              .border(
                width = 1.dp,
                color = if (isSignedIn) CyanFrameStart.copy(alpha = 0.75f) else GlassBorder,
                shape = CircleShape,
              )
              .clickable(role = Role.Button, onClick = onAccountClick)
              .testTag("auth_account_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector =
              if (isSignedIn) Icons.Filled.VerifiedUser else Icons.Filled.AccountCircle,
            contentDescription = if (isSignedIn) "حسابي المسجل" else "تسجيل الدخول",
            tint = if (isSignedIn) CyanFrameStart else Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(20.dp),
          )
        }

        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .size(38.dp)
              .clip(CircleShape)
              .background(
                if (isRefreshing) CyanFrameStart.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
              )
              .border(
                width = 1.dp,
                color = if (isRefreshing) CyanFrameStart.copy(alpha = 0.65f) else GlassBorder,
                shape = CircleShape,
              )
              .clickable(
                enabled = !isRefreshing,
                role = Role.Button,
                onClick = onRefreshClick,
              )
              .testTag("refresh_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "تحديث القائمة",
            tint = if (isRefreshing) CyanFrameStart else Color.White.copy(alpha = 0.9f),
            modifier =
              Modifier
                .size(20.dp)
                .rotate(spinAngle),
          )
        }
      }
    }
  }
}
