package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.AdvertiserAd
import com.example.model.CustomSocialPlatformRule
import com.example.model.SocialLink
import com.example.model.SocialLinkValidator
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectSheet(
  ad: AdvertiserAd,
  isOwner: Boolean = false,
  isDeleting: Boolean = false,
  extraAllowedPlatforms: List<CustomSocialPlatformRule> = emptyList(),
  onDismiss: () -> Unit,
  onSocialClick: (SocialLink) -> Unit,
  onOpenChat: (AdvertiserAd) -> Unit,
  onEditClick: (AdvertiserAd) -> Unit,
  onDeleteClick: (AdvertiserAd) -> Unit,
) {
  val currentIsDeleting by rememberUpdatedState(isDeleting)
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { !currentIsDeleting },
    )
  var showDeleteConfirm by remember(ad.id) { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = { if (!isDeleting) onDismiss() },
    sheetState = sheetState,
    containerColor = MidnightBottom,
    contentColor = Color.White,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(modifier = Modifier.size(52.dp).clip(CircleShape)) {
            AdvertiserAvatarPlaceholder(
              name = ad.name,
              glowTheme = ad.glowTheme,
              compact = true,
              modifier = Modifier.size(52.dp),
            )
            if (!ad.customPhotoUri.isNullOrBlank()) {
              AsyncImage(
                model = ad.customPhotoUri,
                contentDescription = "صورة ${ad.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = ad.name,
                style =
                  MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                  ),
              )
              if (ad.isVerified) {
                Spacer(modifier = Modifier.width(6.dp))
                VerifiedBadge(modifier = Modifier.size(16.dp))
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(3.dp))
              Text(
                text = "${ad.country} ${ad.countryFlag}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
              )
            }
          }
        }
        IconButton(onClick = onDismiss, enabled = !isDeleting) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "إغلاق",
            tint = Color.White.copy(alpha = 0.75f),
          )
        }
      }

      if (!isOwner) {
        Spacer(modifier = Modifier.height(16.dp))

        // Direct chat CTA inside ConnectSheet
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                ambientColor = PromoPurpleGlow.copy(alpha = 0.55f),
                spotColor = PromoPurpleGlow.copy(alpha = 0.55f),
              )
              .clip(CircleShape)
              .background(
                Brush.horizontalGradient(
                  colors = listOf(Color(0xFF9333EA), Color(0xFFC026D3), VibrantPink),
                ),
              )
              .clickable(role = Role.Button) { onOpenChat(ad) }
              .padding(horizontal = 16.dp, vertical = 12.dp)
              .testTag("connect_sheet_chat_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "بدء الدردشة المباشرة مع ${ad.name}",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      val safeClickableLinks =
        remember(ad.socialLinks, extraAllowedPlatforms) {
          SocialLinkValidator.filterSafeClickableLinks(
            links = ad.socialLinks,
            extraPlatforms = extraAllowedPlatforms,
          )
        }
      val hiddenLegacyCount = (ad.socialLinks.size - safeClickableLinks.size).coerceAtLeast(0)

      Text(
        text = "حسابات التواصل المباشر",
        style = MaterialTheme.typography.labelLarge,
        color = Color.White.copy(alpha = 0.85f),
      )

      Spacer(modifier = Modifier.height(10.dp))

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        safeClickableLinks.forEach { link ->
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(GlassSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { onSocialClick(link) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              SocialPlatformIconButton(
                platform = link.platform,
                onClick = { onSocialClick(link) },
                iconSize = 32.dp,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = "التواصل عبر ${link.platform.displayNameAr}",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Filled.OpenInNew,
              contentDescription = "فتح الرابط",
              tint = Color.White.copy(alpha = 0.65f),
              modifier = Modifier.size(18.dp),
            )
          }
        }
        if (hiddenLegacyCount > 0 && isOwner) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(WarmAmber.copy(alpha = 0.14f))
                .border(1.dp, WarmAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("connect_sheet_legacy_notice"),
          ) {
            Text(
              text = "يوجد $hiddenLegacyCount رابط سابق غير مطابق لمنصات التواصل المعتمدة ولن يظهر كرابط قابل للنقر حتى يتم تحديثه من «تحديث البطاقة».",
              style = MaterialTheme.typography.labelSmall,
              color = WarmAmber,
            )
          }
        }
      }

      if (isOwner) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier =
              Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CyanFrameStart.copy(alpha = 0.16f))
                .border(1.dp, CyanFrameStart.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .clickable(enabled = !isDeleting, role = Role.Button) { onEditClick(ad) }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("edit_ad_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Edit,
              contentDescription = null,
              tint = CyanFrameStart,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "تحديث البطاقة",
              style = MaterialTheme.typography.labelLarge,
              color = CyanFrameStart,
            )
          }

          Row(
            modifier =
              Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(VibrantPink.copy(alpha = 0.14f))
                .border(1.dp, VibrantPink.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .clickable(enabled = !isDeleting, role = Role.Button) { showDeleteConfirm = true }
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("delete_ad_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            if (isDeleting) {
              CircularProgressIndicator(
                color = VibrantPink,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = null,
                tint = VibrantPink,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = if (isDeleting) "جارٍ الحذف..." else "حذف",
              style = MaterialTheme.typography.labelLarge,
              color = VibrantPink,
            )
          }
        }
      }
    }
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { if (!isDeleting) showDeleteConfirm = false },
      containerColor = MidnightBottom,
      titleContentColor = Color.White,
      textContentColor = Color.White.copy(alpha = 0.85f),
      title = {
        Text(
          text = "تأكيد حذف البطاقة",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
        )
      },
      text = {
        Text(
          text = "هل أنت متأكد من حذف بطاقة «${ad.name}» نهائياً؟ لا يمكن التراجع عن هذا الإجراء.",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(
          enabled = !isDeleting,
          onClick = {
            showDeleteConfirm = false
            onDeleteClick(ad)
          },
          modifier = Modifier.testTag("confirm_delete_ad_button"),
        ) {
          Text(
            text = "حذف نهائي",
            color = VibrantPink,
            fontWeight = FontWeight.Bold,
          )
        }
      },
      dismissButton = {
        TextButton(
          enabled = !isDeleting,
          onClick = { showDeleteConfirm = false },
          modifier = Modifier.testTag("cancel_delete_ad_button"),
        ) {
          Text(
            text = "إلغاء",
            color = Color.White.copy(alpha = 0.8f),
          )
        }
      },
    )
  }
}
