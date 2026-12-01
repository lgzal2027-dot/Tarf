package com.example.ui.components

import com.example.ui.theme.TarfIcons
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.FavoriteBorder
import com.example.ui.theme.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.CustomSocialPlatformRule
import com.example.model.SocialLink
import com.example.ui.theme.CyanFrameEnd
import com.example.ui.theme.CyanFrameMid
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.EmeraldFrameEnd
import com.example.ui.theme.EmeraldFrameMid
import com.example.ui.theme.EmeraldFrameStart
import com.example.ui.theme.GoldFrameEnd
import com.example.ui.theme.GoldFrameMid
import com.example.ui.theme.GoldFrameStart
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PinkFrameEnd
import com.example.ui.theme.PinkFrameMid
import com.example.ui.theme.PinkFrameStart
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.PurpleFrameEnd
import com.example.ui.theme.PurpleFrameMid
import com.example.ui.theme.PurpleFrameStart
import com.example.ui.theme.SunsetFrameEnd
import com.example.ui.theme.SunsetFrameMid
import com.example.ui.theme.SunsetFrameStart
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber

internal fun cardGlowColors(theme: CardGlowTheme): List<Color> =
  when (theme) {
    CardGlowTheme.PURPLE -> listOf(PurpleFrameStart, PurpleFrameMid, PurpleFrameEnd)
    CardGlowTheme.CYAN -> listOf(CyanFrameStart, CyanFrameMid, CyanFrameEnd)
    CardGlowTheme.GOLD -> listOf(GoldFrameStart, GoldFrameMid, GoldFrameEnd)
    CardGlowTheme.PINK -> listOf(PinkFrameStart, PinkFrameMid, PinkFrameEnd)
    CardGlowTheme.EMERALD -> listOf(EmeraldFrameStart, EmeraldFrameMid, EmeraldFrameEnd)
    CardGlowTheme.SUNSET -> listOf(SunsetFrameStart, SunsetFrameMid, SunsetFrameEnd)
  }

internal fun Modifier.applyCardFrame(
  glowTheme: CardGlowTheme,
  frameStyle: CardFrameStyle,
): Modifier {
  val frameColors = cardGlowColors(glowTheme)
  val glowColor = frameColors.first()
  val frameBrush = Brush.linearGradient(colors = frameColors)

  return when (frameStyle) {
    CardFrameStyle.GLOW -> {
      val outer: Shape = RoundedCornerShape(16.dp)
      val inner: Shape = RoundedCornerShape(14.5.dp)
      this
        .shadow(
          elevation = 16.dp,
          shape = outer,
          ambientColor = glowColor.copy(alpha = 0.65f),
          spotColor = glowColor.copy(alpha = 0.65f),
        )
        .clip(outer)
        .background(frameBrush)
        .padding(1.6.dp)
        .clip(inner)
    }

    CardFrameStyle.DOUBLE -> {
      val outer: Shape = RoundedCornerShape(16.dp)
      val gapShape: Shape = RoundedCornerShape(14.dp)
      val innerRing: Shape = RoundedCornerShape(12.5.dp)
      val innerContent: Shape = RoundedCornerShape(11.2.dp)
      this
        .shadow(
          elevation = 14.dp,
          shape = outer,
          ambientColor = glowColor.copy(alpha = 0.65f),
          spotColor = glowColor.copy(alpha = 0.65f),
        )
        .clip(outer)
        .background(frameBrush)
        .padding(1.8.dp)
        .clip(gapShape)
        .background(MidnightBottom)
        .padding(2.dp)
        .clip(innerRing)
        .background(frameBrush)
        .padding(1.3.dp)
        .clip(innerContent)
    }

    CardFrameStyle.CUT_CORNER -> {
      val outer: Shape = CutCornerShape(16.dp)
      val inner: Shape = CutCornerShape(14.dp)
      this
        .shadow(
          elevation = 14.dp,
          shape = outer,
          ambientColor = glowColor.copy(alpha = 0.7f),
          spotColor = glowColor.copy(alpha = 0.7f),
        )
        .clip(outer)
        .background(frameBrush)
        .padding(2.dp)
        .clip(inner)
    }

    CardFrameStyle.SOFT_ROUNDED -> {
      val outer: Shape = RoundedCornerShape(26.dp)
      val inner: Shape = RoundedCornerShape(24.dp)
      this
        .shadow(
          elevation = 16.dp,
          shape = outer,
          ambientColor = glowColor.copy(alpha = 0.65f),
          spotColor = glowColor.copy(alpha = 0.65f),
        )
        .clip(outer)
        .background(frameBrush)
        .padding(1.8.dp)
        .clip(inner)
    }

    CardFrameStyle.NEON_BOLD -> {
      val outer: Shape = RoundedCornerShape(18.dp)
      val inner: Shape = RoundedCornerShape(14.5.dp)
      this
        .shadow(
          elevation = 22.dp,
          shape = outer,
          ambientColor = glowColor.copy(alpha = 0.88f),
          spotColor = glowColor.copy(alpha = 0.88f),
        )
        .clip(outer)
        .background(frameBrush)
        .border(width = 1.dp, color = Color.White.copy(alpha = 0.55f), shape = outer)
        .padding(3.2.dp)
        .clip(inner)
    }
  }
}

@Composable
internal fun AdvertiserAvatarPlaceholder(
  name: String,
  glowTheme: CardGlowTheme,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val colors = cardGlowColors(glowTheme)
  val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString()
  Box(
    modifier =
      modifier.background(
        Brush.linearGradient(
          colors =
            listOf(
              colors.first().copy(alpha = 0.45f),
              MidnightBottom,
              colors.last().copy(alpha = 0.40f),
            ),
        ),
      ),
    contentAlignment = Alignment.Center,
  ) {
    if (!initial.isNullOrBlank()) {
      Text(
        text = initial,
        style =
          MaterialTheme.typography.headlineLarge.copy(
            fontSize = if (compact) 20.sp else 44.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White.copy(alpha = 0.9f),
          ),
      )
    } else {
      Icon(
        imageVector = Icons.Filled.Person,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.85f),
        modifier = Modifier.size(if (compact) 24.dp else 48.dp),
      )
    }
  }
}

@Composable
fun AdvertiserCard(
  ad: AdvertiserAd,
  isFavorite: Boolean,
  isOwner: Boolean = false,
  unreadSendersCount: Int = 0,
  onToggleFavorite: () -> Unit,
  onCardClick: () -> Unit,
  onSocialClick: (SocialLink) -> Unit,
  onOpenChat: (AdvertiserAd) -> Unit,
  modifier: Modifier = Modifier,
  extraAllowedPlatforms: List<CustomSocialPlatformRule> = emptyList(),
) {
  val favScale by
    animateFloatAsState(
      targetValue = if (isFavorite) 1.15f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
      label = "fav_scale",
    )

  Box(
    modifier = modifier.fillMaxWidth(),
  ) {
    // Inner clipped card frame + edge-to-edge portrait
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(bottom = 17.dp)
          .aspectRatio(3f / 4f)
          .applyCardFrame(glowTheme = ad.glowTheme, frameStyle = ad.frameStyle)
          .clickable(onClick = onCardClick)
          .testTag("advertiser_card_${ad.id}"),
    ) {
      AdvertiserAvatarPlaceholder(
        name = ad.name,
        glowTheme = ad.glowTheme,
        modifier = Modifier.fillMaxSize(),
      )
      if (!ad.customPhotoUri.isNullOrBlank()) {
        AsyncImage(
          model = ad.customPhotoUri,
          contentDescription = "صورة ${ad.name}",
          contentScale = ContentScale.Crop,
          alignment = Alignment.Center,
          modifier = Modifier.fillMaxSize(),
        )
      }

      // Subtle top & bottom gradient scrims for guaranteed legibility over any portrait
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(86.dp)
            .align(Alignment.TopCenter)
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Black.copy(alpha = 0.68f),
                    Color.Black.copy(alpha = 0.28f),
                    Color.Transparent,
                  ),
              ),
            ),
      )

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(88.dp)
            .align(Alignment.BottomCenter)
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.45f),
                    Color.Black.copy(alpha = 0.80f),
                  ),
              ),
            ),
      )

      // Favorite toggle icon at top-end
      Box(
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(6.dp)
            .size(32.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .border(
              width = 0.8.dp,
              color = if (isFavorite) VibrantPink.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.25f),
              shape = CircleShape,
            )
            .clickable(role = Role.Button, onClick = onToggleFavorite)
            .testTag("favorite_button_${ad.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
          contentDescription = if (isFavorite) "إزالة من المفضلة" else "إضافة إلى المفضلة",
          tint = if (isFavorite) VibrantPink else Color.White.copy(alpha = 0.9f),
          modifier = Modifier.size(16.dp).scale(favScale),
        )
      }

      // Subtle "بطاقتك" badge for user-owned cards at top-start
      if (isOwner) {
        Box(
          modifier =
            Modifier
              .align(Alignment.TopStart)
              .padding(6.dp)
              .clip(CircleShape)
              .background(WarmAmber.copy(alpha = 0.92f))
              .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
          Text(
            text = "بطاقتك",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.Black,
              ),
          )
        }
      }

      // Name + Verified badge + Country & Flag at the TOP
      Column(
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(top = 12.dp, start = 34.dp, end = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = ad.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                shadow =
                  Shadow(
                    color = Color.Black.copy(alpha = 0.95f),
                    offset = Offset(0f, 1f),
                    blurRadius = 4f,
                  ),
              ),
            modifier = Modifier.weight(1f, fill = false),
          )
          if (ad.isVerified) {
            Spacer(modifier = Modifier.width(4.dp))
            VerifiedBadge(modifier = Modifier.size(15.dp))
          }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(11.dp),
          )
          Spacer(modifier = Modifier.width(2.dp))
          Text(
            text = "${ad.country} ${ad.countryFlag}",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                shadow =
                  Shadow(
                    color = Color.Black.copy(alpha = 0.95f),
                    offset = Offset(0f, 1f),
                    blurRadius = 4f,
                  ),
              ),
          )
        }
      }

      // Populated social platform icons, centered at bottom = 24.dp
      SocialIconsRow(
        adId = ad.id,
        socialLinks = ad.socialLinks,
        onLinkClick = onSocialClick,
        extraAllowedPlatforms = extraAllowedPlatforms,
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(bottom = 24.dp, start = 4.dp, end = 4.dp),
      )
    }

    // Half-in / half-out floating action bar centered along the bottom edge
    val chatPillGradient = listOf(Color(0xFF9333EA), Color(0xFFC026D3), VibrantPink)
    val ownerEditGradient = listOf(PromoPurpleGlow, CyanFrameStart)

    Row(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .zIndex(2f)
          .fillMaxWidth(if (isOwner) 0.86f else 0.74f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
      Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.Center,
      ) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(34.dp)
              .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = PromoPurpleGlow.copy(alpha = 0.65f),
                spotColor = PromoPurpleGlow.copy(alpha = 0.65f),
              )
              .clip(CircleShape)
              .background(Brush.horizontalGradient(colors = chatPillGradient))
              .border(width = 1.dp, color = Color.White.copy(alpha = 0.25f), shape = CircleShape)
              .clickable(role = Role.Button) { onOpenChat(ad) }
              .padding(horizontal = 12.dp)
              .testTag("chat_button_${ad.id}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = TarfIcons.Chat,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "الدردشة",
            maxLines = 1,
            style =
              MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
              ),
          )
        }

        if (unreadSendersCount > 0) {
          val badgeText = if (unreadSendersCount > 99) "99+" else unreadSendersCount.toString()
          Box(
            modifier =
              Modifier
                .align(Alignment.TopEnd)
                .offset(x = 4.dp, y = (-7).dp)
                .defaultMinSize(minWidth = 21.dp, minHeight = 21.dp)
                .shadow(
                  elevation = 8.dp,
                  shape = CircleShape,
                  ambientColor = Color(0xFFEF4444).copy(alpha = 0.8f),
                  spotColor = Color(0xFFEF4444).copy(alpha = 0.8f),
                )
                .clip(CircleShape)
                .background(Color(0xFFEF4444))
                .border(width = 1.5.dp, color = Color.White, shape = CircleShape)
                .padding(horizontal = 5.dp)
                .testTag("chat_unread_badge_${ad.id}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = badgeText,
              maxLines = 1,
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
            )
          }
        }
      }

      if (isOwner) {
        Box(
          modifier =
            Modifier
              .size(34.dp)
              .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                ambientColor = CyanFrameStart.copy(alpha = 0.65f),
                spotColor = CyanFrameStart.copy(alpha = 0.65f),
              )
              .clip(CircleShape)
              .background(Brush.horizontalGradient(colors = ownerEditGradient))
              .border(width = 1.dp, color = Color.White.copy(alpha = 0.3f), shape = CircleShape)
              .clickable(role = Role.Button, onClick = onCardClick)
              .testTag("manage_card_button_${ad.id}"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "إدارة بطاقتك",
            tint = Color.White,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }
  }
}

@Composable
fun VerifiedBadge(modifier: Modifier = Modifier) {
  Box(
    modifier =
      modifier
        .shadow(elevation = 4.dp, shape = CircleShape)
        .clip(CircleShape)
        .background(VerifiedBlue)
        .border(width = 1.dp, color = Color.White.copy(alpha = 0.35f), shape = CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize(0.58f)) {
      val check =
        Path().apply {
          moveTo(size.width * 0.14f, size.height * 0.52f)
          lineTo(size.width * 0.42f, size.height * 0.80f)
          lineTo(size.width * 0.88f, size.height * 0.24f)
        }
      drawPath(
        path = check,
        color = Color.White,
        style =
          Stroke(
            width = size.width * 0.19f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
      )
    }
  }
}
