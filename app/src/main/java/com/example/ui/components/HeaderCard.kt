package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.R
import com.example.admin.HeaderDesignConfig
import com.example.admin.HeaderVerticalAlignment
import com.example.admin.SmartFrameConfig
import com.example.header.HeaderConfig
import com.example.header.HeaderGradientDirection
import com.example.header.HeaderTitleAlignment
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.resolveArabicFontFamily
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun HeaderCard(
  onRefreshClick: () -> Unit,
  isRefreshing: Boolean,
  isSignedIn: Boolean = false,
  onAccountClick: () -> Unit = {},
  headerConfig: HeaderConfig = HeaderConfig.Default,
  modifier: Modifier = Modifier,
  designConfig: HeaderDesignConfig? = null,
  previewFrameBytes: ByteArray? = null,
) {
  val safeDesign = remember(designConfig, headerConfig) {
    (designConfig ?: HeaderDesignConfig(base = headerConfig)).sanitized()
  }
  val safeConfig = safeDesign.base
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
  val borderColor =
    HeaderConfig.parseColorOr(safeConfig.borderColorHex, GlassBorder)
      .copy(alpha = safeDesign.borderAlpha)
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
  val horizAlign = HeaderTitleAlignment.fromKey(safeConfig.titleAlignment)
  val vertAlign = HeaderVerticalAlignment.fromKey(safeDesign.titleVerticalAlignment)
  val boxAlign =
    when (vertAlign) {
      HeaderVerticalAlignment.TOP ->
        when (horizAlign) {
          HeaderTitleAlignment.START -> Alignment.TopStart
          HeaderTitleAlignment.CENTER -> Alignment.TopCenter
          HeaderTitleAlignment.END -> Alignment.TopEnd
        }
      HeaderVerticalAlignment.CENTER ->
        when (horizAlign) {
          HeaderTitleAlignment.START -> Alignment.CenterStart
          HeaderTitleAlignment.CENTER -> Alignment.Center
          HeaderTitleAlignment.END -> Alignment.CenterEnd
        }
      HeaderVerticalAlignment.BOTTOM ->
        when (horizAlign) {
          HeaderTitleAlignment.START -> Alignment.BottomStart
          HeaderTitleAlignment.CENTER -> Alignment.BottomCenter
          HeaderTitleAlignment.END -> Alignment.BottomEnd
        }
    }

  val rowVertAlign =
    when (vertAlign) {
      HeaderVerticalAlignment.TOP -> Alignment.Top
      HeaderVerticalAlignment.CENTER -> Alignment.CenterVertically
      HeaderVerticalAlignment.BOTTOM -> Alignment.Bottom
    }

  val showSmartFrame =
    previewFrameBytes != null ||
      (safeDesign.smartFrame.enabled && safeDesign.smartFrame.hasValidFrameAsset)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(
          horizontal = safeDesign.marginHorizontalDp.dp,
          vertical = safeDesign.marginVerticalDp.dp,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth(fraction = (safeDesign.widthPercent / 100f).coerceIn(0.7f, 1.0f))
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
      // Optional uploaded background image
      if (!safeDesign.backgroundImageUrl.isNullOrBlank()) {
        AsyncImage(
          model = safeDesign.backgroundImageUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .matchParentSize()
              .alpha(safeDesign.backgroundImageAlpha),
        )
      }

      // Optional layered glass sheen
      if (safeConfig.glassEffectEnabled) {
        Box(modifier = Modifier.matchParentSize().background(glassSheenBrush))
      }

      // Outer border
      if (safeConfig.borderWidthDp > 0.05f) {
        Box(
          modifier =
            Modifier
              .matchParentSize()
              .border(width = safeConfig.borderWidthDp.dp, color = borderColor, shape = cardShape),
        )
      }

      // Optional inner decorative border
      if (safeDesign.innerBorderEnabled && safeDesign.innerBorderWidthDp > 0.05f) {
        val innerColor =
          HeaderConfig.parseColorOr(safeDesign.innerBorderColorHex, CyanFrameStart)
            .copy(alpha = safeDesign.innerBorderAlpha)
        val innerRadius = (safeConfig.cornerRadiusDp - safeDesign.innerBorderInsetDp).coerceAtLeast(0f)
        Box(
          modifier =
            Modifier
              .matchParentSize()
              .padding(safeDesign.innerBorderInsetDp.dp)
              .border(
                width = safeDesign.innerBorderWidthDp.dp,
                color = innerColor,
                shape = RoundedCornerShape(innerRadius.dp),
              ),
        )
      }

      // Main header row content
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = safeConfig.minHeightDp.dp)
            .padding(
              horizontal = safeConfig.paddingHorizontalDp.dp,
              vertical = safeConfig.paddingVerticalDp.dp,
            ),
        verticalAlignment = rowVertAlign,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Box(
          modifier =
            Modifier
              .weight(1f)
              .offset(x = safeDesign.titleOffsetXDp.dp, y = safeDesign.titleOffsetYDp.dp),
          contentAlignment = boxAlign,
        ) {
          val badgeShape = RoundedCornerShape(safeDesign.textBadgeCornerRadiusDp.dp)
          val titleWrapperModifier =
            if (safeDesign.textBadgeEnabled) {
              val badgeBg =
                HeaderConfig.parseColorOr(safeDesign.textBadgeBgColorHex, Color(0xFF1D1340))
                  .copy(alpha = safeDesign.textBadgeBgAlpha)
              val badgeBorder =
                HeaderConfig.parseColorOr(safeDesign.textBadgeBorderColorHex, CyanFrameStart)
              Modifier
                .clip(badgeShape)
                .background(badgeBg)
                .then(
                  if (safeDesign.textBadgeBorderWidthDp > 0.05f) {
                    Modifier.border(safeDesign.textBadgeBorderWidthDp.dp, badgeBorder, badgeShape)
                  } else {
                    Modifier
                  },
                )
                .padding(horizontal = 10.dp, vertical = 4.dp)
            } else {
              Modifier.fillMaxWidth()
            }

          Box(
            modifier = titleWrapperModifier,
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
                modifier = if (safeDesign.textBadgeEnabled) Modifier else Modifier.fillMaxWidth(),
              )
            }
            Text(
              text = displayTitle,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              style = baseTitleStyle,
              modifier =
                (if (safeDesign.textBadgeEnabled) Modifier else Modifier.fillMaxWidth())
                  .testTag("header_app_title"),
            )
          }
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

      // Smart 9-Slice Custom Frame overlay (non-interactive, drawn cleanly above surface)
      if (showSmartFrame) {
        SmartHeaderFrameOverlay(
          frameConfig = safeDesign.smartFrame,
          previewFrameBytes = previewFrameBytes,
          modifier = Modifier.matchParentSize(),
        )
      }
    }
  }
}

@Composable
private fun SmartHeaderFrameOverlay(
  frameConfig: SmartFrameConfig,
  previewFrameBytes: ByteArray?,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var loadedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

  LaunchedEffect(previewFrameBytes, frameConfig.processedFrameUrl) {
    if (previewFrameBytes != null) {
      loadedBitmap =
        runCatching {
          BitmapFactory.decodeByteArray(previewFrameBytes, 0, previewFrameBytes.size)?.asImageBitmap()
        }.getOrNull()
    } else if (!frameConfig.processedFrameUrl.isNullOrBlank()) {
      loadedBitmap =
        runCatching {
          val loader = Coil.imageLoader(context)
          val request =
            ImageRequest.Builder(context)
              .data(frameConfig.processedFrameUrl)
              .allowHardware(false)
              .build()
          val result = loader.execute(request)
          val bmp = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
          bmp?.asImageBitmap()
        }.getOrNull()
    } else {
      loadedBitmap = null
    }
  }

  val imageBitmap = loadedBitmap ?: return
  val colorFilter =
    remember(frameConfig.tintEnabled, frameConfig.tintColorHex) {
      if (!frameConfig.tintEnabled) {
        null
      } else {
        val tint = HeaderConfig.parseColorOr(frameConfig.tintColorHex, Color(0xFFF59E0B))
        // Luminance-preserving color matrix tint so ornament highlights & textures remain crisp
        ColorFilter.colorMatrix(
          ColorMatrix(
            floatArrayOf(
              tint.red * 0.65f, tint.red * 0.25f, tint.red * 0.10f, 0f, tint.red * 45f,
              tint.green * 0.25f, tint.green * 0.65f, tint.green * 0.10f, 0f, tint.green * 45f,
              tint.blue * 0.15f, tint.blue * 0.25f, tint.blue * 0.60f, 0f, tint.blue * 45f,
              0f, 0f, 0f, 1f, 0f,
            ),
          ),
        )
      }
    }

  Canvas(
    modifier =
      modifier
        .fillMaxSize()
        .padding(
          horizontal = frameConfig.marginHorizontalDp.coerceAtLeast(0f).dp,
          vertical = frameConfig.marginVerticalDp.coerceAtLeast(0f).dp,
        )
        .offset(x = frameConfig.offsetXDp.dp, y = frameConfig.offsetYDp.dp)
        .testTag("header_smart_frame_overlay"),
  ) {
    val dstW = size.width.roundToInt().coerceAtLeast(2)
    val dstH = size.height.roundToInt().coerceAtLeast(2)
    val srcW = imageBitmap.width.coerceAtLeast(2)
    val srcH = imageBitmap.height.coerceAtLeast(2)

    if (!frameConfig.nineSliceEnabled) {
      drawImage(
        image = imageBitmap,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(srcW, srcH),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(dstW, dstH),
        alpha = frameConfig.opacity,
        colorFilter = colorFilter,
      )
      return@Canvas
    }

    val insets = frameConfig.nineSliceInsets.sanitized()
    val srcL = (srcW * insets.leftRatio).roundToInt().coerceIn(1, srcW / 2 - 1)
    val srcR = (srcW * insets.rightRatio).roundToInt().coerceIn(1, srcW / 2 - 1)
    val srcT = (srcH * insets.topRatio).roundToInt().coerceIn(1, srcH / 2 - 1)
    val srcB = (srcH * insets.bottomRatio).roundToInt().coerceIn(1, srcH / 2 - 1)

    val srcMidW = max(1, srcW - srcL - srcR)
    val srcMidH = max(1, srcH - srcT - srcB)

    // Keep corner proportions intact & scale thickness smoothly via thicknessScale
    val baseCornerScale =
      min(dstH.toFloat() / srcH.toFloat(), dstW.toFloat() / srcW.toFloat()) * frameConfig.thicknessScale
    val dstL = (srcL * baseCornerScale).roundToInt().coerceIn(4, dstW / 2 - 1)
    val dstR = (srcR * baseCornerScale).roundToInt().coerceIn(4, dstW / 2 - 1)
    val dstT = (srcT * baseCornerScale).roundToInt().coerceIn(4, dstH / 2 - 1)
    val dstB = (srcB * baseCornerScale).roundToInt().coerceIn(4, dstH / 2 - 1)

    val dstMidW = max(1, dstW - dstL - dstR)
    val dstMidH = max(1, dstH - dstT - dstB)

    fun patch(sx: Int, sy: Int, sw: Int, sh: Int, dx: Int, dy: Int, dw: Int, dh: Int) {
      if (sw <= 0 || sh <= 0 || dw <= 0 || dh <= 0) return
      drawImage(
        image = imageBitmap,
        srcOffset = IntOffset(sx, sy),
        srcSize = IntSize(sw, sh),
        dstOffset = IntOffset(dx, dy),
        dstSize = IntSize(dw, dh),
        alpha = frameConfig.opacity,
        colorFilter = colorFilter,
      )
    }

    // 4 unstretched corners
    patch(0, 0, srcL, srcT, 0, 0, dstL, dstT)
    patch(srcW - srcR, 0, srcR, srcT, dstW - dstR, 0, dstR, dstT)
    patch(0, srcH - srcB, srcL, srcB, 0, dstH - dstB, dstL, dstB)
    patch(srcW - srcR, srcH - srcB, srcR, srcB, dstW - dstR, dstH - dstB, dstR, dstB)

    // 4 stretched/fitted edges
    patch(srcL, 0, srcMidW, srcT, dstL, 0, dstMidW, dstT)
    patch(srcL, srcH - srcB, srcMidW, srcB, dstL, dstH - dstB, dstMidW, dstB)
    patch(0, srcT, srcL, srcMidH, 0, dstT, dstL, dstMidH)
    patch(srcW - srcR, srcT, srcR, srcMidH, dstW - dstR, dstT, dstR, dstMidH)

    // Transparent center region
    patch(srcL, srcT, srcMidW, srcMidH, dstL, dstT, dstMidW, dstMidH)
  }
}
