package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.PinkFrameEnd
import com.example.ui.theme.PromoBgEnd
import com.example.ui.theme.PromoBgMid
import com.example.ui.theme.PromoBgStart
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.PurpleFrameStart

@Composable
fun AppPromoBanner(
  onExploreClick: () -> Unit,
  modifier: Modifier = Modifier,
  bannerHeight: Dp = 180.dp,
) {
  val bannerShape = RoundedCornerShape(18.dp)
  val borderBrush =
    Brush.linearGradient(
      colors =
        listOf(
          PromoPurpleGlow.copy(alpha = 0.75f),
          CyanFrameStart.copy(alpha = 0.45f),
          PinkFrameEnd.copy(alpha = 0.65f),
        ),
    )
  val bgBrush =
    Brush.linearGradient(
      colors = listOf(PromoBgStart, PromoBgMid, PromoBgEnd),
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(bannerHeight)
          .shadow(
            elevation = 20.dp,
            shape = bannerShape,
            ambientColor = PromoPurpleGlow.copy(alpha = 0.45f),
            spotColor = PromoPurpleGlow.copy(alpha = 0.45f),
          )
          .clip(bannerShape)
          .background(bgBrush)
          .border(width = 1.2.dp, brush = borderBrush, shape = bannerShape)
          .clickable(onClick = onExploreClick)
          .testTag("app_promo_banner"),
    ) {
      // Ambient radial glow behind the 3D graphic
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  PromoPurpleGlow.copy(alpha = 0.28f),
                  CyanFrameStart.copy(alpha = 0.08f),
                  Color.Transparent,
                ),
              center = Offset(size.width * 0.22f, size.height * 0.55f),
              radius = size.height * 0.85f,
            ),
          radius = size.height * 0.85f,
          center = Offset(size.width * 0.22f, size.height * 0.55f),
        )
      }

      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        // Right side (Start in RTL): Promotional Arabic headline & glowing pill CTA
        Column(
          modifier = Modifier.weight(1.15f),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.Start,
        ) {
          Text(
            text = "اكتشف\nالمميزات الخاصة!",
            style =
              MaterialTheme.typography.headlineSmall.copy(
                fontSize = 21.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              ),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Box(
            modifier =
              Modifier
                .shadow(
                  elevation = 10.dp,
                  shape = CircleShape,
                  ambientColor = PromoPurpleGlow.copy(alpha = 0.65f),
                  spotColor = PromoPurpleGlow.copy(alpha = 0.65f),
                )
                .clip(CircleShape)
                .background(
                  Brush.horizontalGradient(
                    colors =
                      listOf(
                        Color(0xFF2B2250),
                        Color(0xFF42236E),
                      ),
                  ),
                )
                .border(
                  width = 1.dp,
                  brush =
                    Brush.horizontalGradient(
                      colors = listOf(PurpleFrameStart, CyanFrameStart),
                    ),
                  shape = CircleShape,
                )
                .clickable(onClick = onExploreClick)
                .padding(horizontal = 16.dp, vertical = 7.dp)
                .testTag("promo_cta_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "تصفح المزايا",
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                ),
            )
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Left side (End in RTL): Futuristic 3D isometric holographic cube & neon platform
        IsometricNeonArt(
          modifier = Modifier.weight(0.95f).fillMaxHeight(),
        )
      }
    }
}

@Composable
private fun IsometricNeonArt(modifier: Modifier = Modifier) {
  val infiniteTransition = rememberInfiniteTransition(label = "promo_float")
  val floatOffset by
    infiniteTransition.animateFloat(
      initialValue = -4f,
      targetValue = 4f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "float_y",
    )

  Canvas(modifier = modifier) {
    val cx = size.width * 0.52f
    val cy = size.height * 0.54f
    val s = minOf(size.width, size.height) * 0.34f

    // Base isometric neon pedestal
    val baseY = cy + s * 0.72f
    val basePath =
      Path().apply {
        moveTo(cx, baseY - s * 0.58f)
        lineTo(cx + s * 1.15f, baseY)
        lineTo(cx, baseY + s * 0.58f)
        lineTo(cx - s * 1.15f, baseY)
        close()
      }
    drawPath(
      path = basePath,
      brush =
        Brush.linearGradient(
          colors =
            listOf(
              Color(0xFF4C1D95).copy(alpha = 0.75f),
              Color(0xFF1E1B4B).copy(alpha = 0.85f),
            ),
        ),
    )
    drawPath(
      path = basePath,
      brush =
        Brush.linearGradient(
          colors = listOf(PinkFrameEnd, CyanFrameStart, PromoPurpleGlow),
        ),
      style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round),
    )

    // Pedestal depth thickness
    val baseEdge =
      Path().apply {
        moveTo(cx - s * 1.15f, baseY)
        lineTo(cx, baseY + s * 0.58f)
        lineTo(cx + s * 1.15f, baseY)
        lineTo(cx + s * 1.15f, baseY + s * 0.22f)
        lineTo(cx, baseY + s * 0.80f)
        lineTo(cx - s * 1.15f, baseY + s * 0.22f)
        close()
      }
    drawPath(
      path = baseEdge,
      brush =
        Brush.horizontalGradient(
          colors = listOf(PromoPurpleGlow.copy(alpha = 0.6f), PinkFrameEnd.copy(alpha = 0.85f)),
        ),
    )

    // Floating holographic cube above the pedestal
    val cubeCy = cy - s * 0.25f + floatOffset.dp.toPx()
    val r = s * 0.66f
    val top = Offset(cx, cubeCy - r * 0.92f)
    val topRight = Offset(cx + r * 0.85f, cubeCy - r * 0.46f)
    val topLeft = Offset(cx - r * 0.85f, cubeCy - r * 0.46f)
    val mid = Offset(cx, cubeCy)
    val botRight = Offset(cx + r * 0.85f, cubeCy + r * 0.46f)
    val botLeft = Offset(cx - r * 0.85f, cubeCy + r * 0.46f)
    val bottom = Offset(cx, cubeCy + r * 0.92f)

    // Cube faces (glass translucent)
    val topFace =
      Path().apply {
        moveTo(top.x, top.y)
        lineTo(topRight.x, topRight.y)
        lineTo(mid.x, mid.y)
        lineTo(topLeft.x, topLeft.y)
        close()
      }
    drawPath(
      path = topFace,
      brush =
        Brush.linearGradient(
          colors = listOf(CyanFrameStart.copy(alpha = 0.45f), PurpleFrameStart.copy(alpha = 0.35f)),
        ),
    )

    val leftFace =
      Path().apply {
        moveTo(topLeft.x, topLeft.y)
        lineTo(mid.x, mid.y)
        lineTo(bottom.x, bottom.y)
        lineTo(botLeft.x, botLeft.y)
        close()
      }
    drawPath(
      path = leftFace,
      brush =
        Brush.linearGradient(
          colors = listOf(PromoPurpleGlow.copy(alpha = 0.38f), Color(0xFF312E81).copy(alpha = 0.55f)),
        ),
    )

    val rightFace =
      Path().apply {
        moveTo(mid.x, mid.y)
        lineTo(topRight.x, topRight.y)
        lineTo(botRight.x, botRight.y)
        lineTo(bottom.x, bottom.y)
        close()
      }
    drawPath(
      path = rightFace,
      brush =
        Brush.linearGradient(
          colors = listOf(CyanFrameStart.copy(alpha = 0.32f), PromoPurpleGlow.copy(alpha = 0.48f)),
        ),
    )

    // Glowing neon wireframe edges
    val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(topFace, color = CyanFrameStart.copy(alpha = 0.9f), style = stroke)
    drawPath(leftFace, color = PurpleFrameStart.copy(alpha = 0.85f), style = stroke)
    drawPath(rightFace, color = PinkFrameEnd.copy(alpha = 0.85f), style = stroke)

    // Glowing inner spark/heart-diamond core
    val coreCenter = Offset(cx, cubeCy + r * 0.05f)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(Color.White, CyanFrameStart, Color.Transparent),
          center = coreCenter,
          radius = r * 0.42f,
        ),
      radius = r * 0.42f,
      center = coreCenter,
    )

    // Small floating accent mini-cube top-right
    val miniX = cx + s * 1.08f
    val miniY = cubeCy - s * 0.62f - floatOffset.dp.toPx() * 0.6f
    val mr = s * 0.22f
    val miniPath =
      Path().apply {
        moveTo(miniX, miniY - mr)
        lineTo(miniX + mr * 0.85f, miniY - mr * 0.45f)
        lineTo(miniX + mr * 0.85f, miniY + mr * 0.45f)
        lineTo(miniX, miniY + mr)
        lineTo(miniX - mr * 0.85f, miniY + mr * 0.45f)
        lineTo(miniX - mr * 0.85f, miniY - mr * 0.45f)
        close()
      }
    drawPath(miniPath, color = PromoPurpleGlow.copy(alpha = 0.5f))
    drawPath(miniPath, color = CyanFrameStart.copy(alpha = 0.85f), style = Stroke(width = 1.dp.toPx()))
  }
}
