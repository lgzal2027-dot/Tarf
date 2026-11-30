package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.admin.AdminControlUiState
import com.example.admin.CardPolicyConfig
import com.example.model.AdPlacement
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.CustomSocialPlatformRule
import com.example.model.SocialLinkFieldState
import com.example.model.SocialLinkValidator
import com.example.model.SocialPlatform
import com.example.model.buildWhatsAppLink
import com.example.model.extractLocalWhatsAppNumber
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.EmeraldFrameMid
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber

private data class AdminCountryChoice(val name: String, val flag: String, val dialCode: String)

private val ADMIN_COUNTRIES =
  listOf(
    AdminCountryChoice("السعودية", "🇸🇦", "+966"),
    AdminCountryChoice("الإمارات", "🇦🇪", "+971"),
    AdminCountryChoice("مصر", "🇪🇬", "+20"),
    AdminCountryChoice("الكويت", "🇰🇼", "+965"),
    AdminCountryChoice("قطر", "🇶🇦", "+974"),
    AdminCountryChoice("الأردن", "🇯🇴", "+962"),
    AdminCountryChoice("المغرب", "🇲🇦", "+212"),
    AdminCountryChoice("العراق", "🇮🇶", "+964"),
  )

@Composable
internal fun AdminAdsControlSection(
  uiState: AdminControlUiState,
  fieldColors: TextFieldColors,
  onRefreshAds: () -> Unit,
  onSaveAd: (
    editingAdId: String?,
    name: String,
    country: String,
    countryFlag: String,
    countryDialCode: String,
    description: String,
    placement: AdPlacement,
    isActive: Boolean,
    isVerified: Boolean,
    displayOrder: Int,
    startsAtIso: String?,
    endsAtIso: String?,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    existingPhotoPath: String?,
    newLocalPhotoUri: String?,
    whatsappNumberInput: String,
    additionalLinks: List<String>,
    onSuccess: () -> Unit,
  ) -> Unit,
  onToggleAdActive: (String, Boolean) -> Unit,
  onMoveAdOrder: (String, Boolean) -> Unit,
  onDeleteAd: (AdvertiserAd) -> Unit,
  onUpdateCardPolicy: ((CardPolicyConfig) -> CardPolicyConfig) -> Unit = {},
  onAddExtraSocialPlatform: (String, String) -> Unit = { _, _ -> },
  onRemoveExtraSocialPlatform: (String) -> Unit = {},
  onPublishCardPolicy: () -> Unit = {},
) {
  var isFormOpen by remember { mutableStateOf(false) }
  var editingAd by remember { mutableStateOf<AdvertiserAd?>(null) }
  var pendingDeleteId by remember { mutableStateOf<String?>(null) }
  var newPlatformName by remember { mutableStateOf("") }
  var newPlatformDomain by remember { mutableStateOf("") }

  if (isFormOpen) {
    AdminAdEditorForm(
      editingAd = editingAd,
      nextOrderDefault = uiState.adminAds.size,
      isBusy = uiState.isBusy,
      extraAllowedPlatforms = uiState.publishedCardPolicy.extraPlatforms,
      fieldColors = fieldColors,
      onCancel = {
        isFormOpen = false
        editingAd = null
      },
      onSubmit = { id, name, country, flag, dial, desc, placement, active, verified, order, starts, ends, glow, frame, existingPath, newUri, wa, links ->
        onSaveAd(
          id, name, country, flag, dial, desc, placement, active, verified, order, starts, ends, glow, frame, existingPath, newUri, wa, links,
        ) {
          isFormOpen = false
          editingAd = null
        }
      },
    )
    return
  }

  val activeCount = uiState.adminAds.count { it.isActive }
  val hiddenCount = uiState.adminAds.size - activeCount

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Summary Metrics & Create Button
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MetricPill(label = "الإجمالي", value = "${uiState.adminAds.size}", accent = CyanFrameStart, modifier = Modifier.weight(1f))
      MetricPill(label = "نشط", value = "$activeCount", accent = EmeraldFrameMid, modifier = Modifier.weight(1f))
      MetricPill(label = "مخفي", value = "$hiddenCount", accent = WarmAmber, modifier = Modifier.weight(1f))
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier =
          Modifier
            .weight(1.4f)
            .heightIn(min = 46.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
            .clickable(enabled = !uiState.isBusy, role = Role.Button) {
              editingAd = null
              isFormOpen = true
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("admin_add_new_ad_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("إضافة إعلان جديد", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
      }

      Row(
        modifier =
          Modifier
            .weight(0.6f)
            .heightIn(min = 46.dp)
            .clip(CircleShape)
            .background(GlassSurface)
            .border(1.dp, GlassBorder, CircleShape)
            .clickable(enabled = !uiState.isLoadingAdminAds, role = Role.Button, onClick = onRefreshAds)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = "تحديث", tint = CyanFrameStart, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("تحديث", style = MaterialTheme.typography.labelMedium, color = CyanFrameStart)
      }
    }

    // Legacy Cards Safe Compliance Audit Panel (never deletes automatically)
    if (uiState.legacyAuditReports.isNotEmpty()) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WarmAmber.copy(alpha = 0.12f))
            .border(1.dp, WarmAmber.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("admin_legacy_audit_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(18.dp))
          Text(
            text = "تنبيه مراجعة الروابط القديمة (${uiState.legacyAuditReports.size} بطاقة)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = WarmAmber,
          )
        }
        Text(
          text = "لم يتم حذف أي بطاقة أو رابط قديم تلقائياً. الروابط غير المطابقة مخفية عن النقر للمستخدمين حتى يتم تصحيحها يدوياً:",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.85f),
        )
        uiState.legacyAuditReports.forEach { report ->
          val targetAd = uiState.adminAds.firstOrNull { it.id == report.adId }
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(GlassSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = report.adName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
              if (report.invalidLinks.isNotEmpty()) {
                Text(
                  text = "روابط غير معتمدة: ${report.invalidLinks.size}",
                  style = MaterialTheme.typography.labelSmall,
                  color = VibrantPink,
                )
              }
              if (report.duplicateLinks.isNotEmpty()) {
                Text(
                  text = "منصات مكررة: ${report.duplicateLinks.size}",
                  style = MaterialTheme.typography.labelSmall,
                  color = WarmAmber,
                )
              }
            }
            if (targetAd != null) {
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CyanFrameStart.copy(alpha = 0.2f))
                    .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                      editingAd = targetAd
                      isFormOpen = true
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("admin_audit_edit_ad_${report.adId}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("مراجعة", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
              }
            }
          }
        }
      }
    }

    // Admin-Exclusive Card Frame Policy & Approved Social Platforms Whitelist
    SectionCard(title = "سياسة إطار البطاقات المعتمد ومنصات التواصل") {
      Column(
        modifier = Modifier.fillMaxWidth().testTag("admin_card_policy_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "يُطبّق هذا الإطار تلقائياً على بطاقات جميع المستخدمين ولا يمكن للمستخدم العادي تغييره.",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.72f),
        )

        Text(
          text = "لون الإطار المعتمد للبطاقات",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White.copy(alpha = 0.9f),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CardGlowTheme.entries.forEach { theme ->
            val selected = uiState.draftCardPolicy.defaultGlowTheme == theme
            Box(
              modifier =
                Modifier
                  .clip(CircleShape)
                  .background(if (selected) CyanFrameStart.copy(alpha = 0.24f) else GlassSurface)
                  .border(1.dp, if (selected) CyanFrameStart else GlassBorder, CircleShape)
                  .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                    onUpdateCardPolicy { it.copy(defaultGlowTheme = theme) }
                  }
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .testTag("admin_policy_glow_${theme.name}"),
            ) {
              Text(theme.displayNameAr, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
          }
        }

        Text(
          text = "شكل الإطار المعتمد للبطاقات",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White.copy(alpha = 0.9f),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CardFrameStyle.entries.forEach { style ->
            val selected = uiState.draftCardPolicy.defaultFrameStyle == style
            Box(
              modifier =
                Modifier
                  .clip(CircleShape)
                  .background(if (selected) WarmAmber.copy(alpha = 0.24f) else GlassSurface)
                  .border(1.dp, if (selected) WarmAmber else GlassBorder, CircleShape)
                  .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                    onUpdateCardPolicy { it.copy(defaultFrameStyle = style) }
                  }
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .testTag("admin_policy_frame_${style.name}"),
            ) {
              Text(style.displayNameAr, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
          }
        }

        Text(
          text = "منصات تواصل إضافية معتمدة (بجانب المنصات الثماني الأساسية)",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White.copy(alpha = 0.9f),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = newPlatformName,
            onValueChange = { newPlatformName = it.take(30) },
            label = { Text("الاسم") },
            placeholder = { Text("ثريدز", color = Color.White.copy(alpha = 0.35f)) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(0.9f).testTag("admin_extra_platform_name_input"),
          )
          OutlinedTextField(
            value = newPlatformDomain,
            onValueChange = { newPlatformDomain = it.take(64) },
            label = { Text("النطاق") },
            placeholder = { Text("threads.net", color = Color.White.copy(alpha = 0.35f)) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1.1f).testTag("admin_extra_platform_domain_input"),
          )
          IconButton(
            enabled = !uiState.isBusy && newPlatformName.isNotBlank() && newPlatformDomain.isNotBlank(),
            onClick = {
              onAddExtraSocialPlatform(newPlatformName, newPlatformDomain)
              newPlatformName = ""
              newPlatformDomain = ""
            },
            modifier = Modifier.testTag("admin_add_extra_platform_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "إضافة منصة", tint = CyanFrameStart)
          }
        }

        if (uiState.draftCardPolicy.extraPlatforms.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            uiState.draftCardPolicy.extraPlatforms.forEach { rule ->
              Row(
                modifier =
                  Modifier
                    .clip(CircleShape)
                    .background(PromoPurpleGlow.copy(alpha = 0.2f))
                    .border(1.dp, PromoPurpleGlow.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "${rule.displayNameAr} (${rule.domain})",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                )
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "إزالة ${rule.displayNameAr}",
                  tint = VibrantPink,
                  modifier =
                    Modifier
                      .size(16.dp)
                      .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                        onRemoveExtraSocialPlatform(rule.domain)
                      }
                      .testTag("admin_remove_extra_platform_${rule.domain}"),
                )
              }
            }
          }
        }

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 44.dp)
              .clip(CircleShape)
              .background(Brush.horizontalGradient(listOf(EmeraldFrameMid, CyanFrameStart)))
              .clickable(enabled = !uiState.isBusy, role = Role.Button, onClick = onPublishCardPolicy)
              .padding(horizontal = 14.dp, vertical = 8.dp)
              .testTag("admin_publish_card_policy_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "اعتماد إطار البطاقات والمنصات للجميع",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        }
      }
    }

    if (uiState.isLoadingAdminAds) {
      Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = CyanFrameStart, modifier = Modifier.size(28.dp))
      }
    } else if (uiState.adminAds.isEmpty()) {
      Text(
        text = "لا توجد إعلانات حالياً. اضغط «إضافة إعلان جديد» لإنشاء أول إعلان.",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.7f),
        modifier = Modifier.padding(vertical = 16.dp),
      )
    } else {
      val ordered = uiState.adminAds.sortedBy { it.displayOrder }
      ordered.forEachIndexed { idx, ad ->
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(GlassSurface)
              .border(1.dp, if (ad.isActive) GlassBorder else WarmAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
              .padding(10.dp)
              .testTag("admin_ad_row_${ad.id}"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Box(modifier = Modifier.size(44.dp).clip(CircleShape)) {
                AdvertiserAvatarPlaceholder(name = ad.name, glowTheme = ad.glowTheme, compact = true, modifier = Modifier.size(44.dp))
                if (!ad.customPhotoUri.isNullOrBlank()) {
                  AsyncImage(
                    model = ad.customPhotoUri,
                    contentDescription = ad.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "${ad.name} (${ad.countryFlag} ${ad.country})",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
                Text(
                  text = "الترتيب: #${ad.displayOrder + 1} • ${ad.placement.displayNameAr}",
                  style = MaterialTheme.typography.labelSmall,
                  color = CyanFrameStart.copy(alpha = 0.9f),
                )
                if (!ad.startsAtIso.isNullOrBlank() || !ad.endsAtIso.isNullOrBlank()) {
                  Text(
                    text = "الجدولة: ${ad.startsAtIso ?: "فوري"} ← ${ad.endsAtIso ?: "مفتوح"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                  )
                }
              }
            }

            Switch(
              checked = ad.isActive,
              enabled = !uiState.isBusy,
              onCheckedChange = { active -> onToggleAdActive(ad.id, active) },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldFrameMid),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              IconButton(
                onClick = { onMoveAdOrder(ad.id, true) },
                enabled = !uiState.isBusy && idx > 0,
              ) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "تقديم", tint = Color.White.copy(alpha = if (idx > 0) 0.85f else 0.3f), modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = { onMoveAdOrder(ad.id, false) },
                enabled = !uiState.isBusy && idx < ordered.lastIndex,
              ) {
                Icon(Icons.Filled.ArrowDownward, contentDescription = "تأخير", tint = Color.White.copy(alpha = if (idx < ordered.lastIndex) 0.85f else 0.3f), modifier = Modifier.size(18.dp))
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(CyanFrameStart.copy(alpha = 0.16f))
                    .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                      editingAd = ad
                      isFormOpen = true
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("admin_edit_ad_${ad.id}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("تعديل", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
              }

              if (pendingDeleteId == ad.id) {
                Row(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(VibrantPink)
                      .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                        pendingDeleteId = null
                        onDeleteAd(ad)
                      }
                      .padding(horizontal = 10.dp, vertical = 6.dp)
                      .testTag("admin_confirm_delete_ad_${ad.id}"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("تأكيد الحذف", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
              } else {
                Row(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(VibrantPink.copy(alpha = 0.16f))
                      .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                        pendingDeleteId = ad.id
                      }
                      .padding(horizontal = 10.dp, vertical = 6.dp)
                      .testTag("admin_delete_ad_${ad.id}"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = VibrantPink, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("حذف", style = MaterialTheme.typography.labelSmall, color = VibrantPink)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminAdEditorForm(
  editingAd: AdvertiserAd?,
  nextOrderDefault: Int,
  isBusy: Boolean,
  extraAllowedPlatforms: List<CustomSocialPlatformRule>,
  fieldColors: TextFieldColors,
  onCancel: () -> Unit,
  onSubmit: (
    editingAdId: String?,
    name: String,
    country: String,
    countryFlag: String,
    countryDialCode: String,
    description: String,
    placement: AdPlacement,
    isActive: Boolean,
    isVerified: Boolean,
    displayOrder: Int,
    startsAtIso: String?,
    endsAtIso: String?,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    existingPhotoPath: String?,
    newLocalPhotoUri: String?,
    whatsappNumberInput: String,
    additionalLinks: List<String>,
  ) -> Unit,
) {
  val initialCountry =
    remember(editingAd?.id) {
      ADMIN_COUNTRIES.firstOrNull { it.name == editingAd?.country } ?: ADMIN_COUNTRIES.first()
    }
  var name by remember(editingAd?.id) { mutableStateOf(editingAd?.name.orEmpty()) }
  var selectedCountry by remember(editingAd?.id) { mutableStateOf(initialCountry) }
  var description by remember(editingAd?.id) { mutableStateOf(editingAd?.description.orEmpty()) }
  var placement by remember(editingAd?.id) { mutableStateOf(editingAd?.placement ?: AdPlacement.FEED) }
  var isActive by remember(editingAd?.id) { mutableStateOf(editingAd?.isActive ?: true) }
  var isVerified by remember(editingAd?.id) { mutableStateOf(editingAd?.isVerified ?: false) }
  var displayOrderStr by remember(editingAd?.id) { mutableStateOf((editingAd?.displayOrder ?: nextOrderDefault).toString()) }
  var startsAt by remember(editingAd?.id) { mutableStateOf(editingAd?.startsAtIso?.take(10).orEmpty()) }
  var endsAt by remember(editingAd?.id) { mutableStateOf(editingAd?.endsAtIso?.take(10).orEmpty()) }
  var glowTheme by remember(editingAd?.id) { mutableStateOf(editingAd?.glowTheme ?: CardGlowTheme.PURPLE) }
  var frameStyle by remember(editingAd?.id) { mutableStateOf(editingAd?.frameStyle ?: CardFrameStyle.GLOW) }
  var pickedPhotoUri by remember(editingAd?.id) { mutableStateOf<String?>(null) }
  var whatsappNumber by remember(editingAd?.id) {
    mutableStateOf(
      extractLocalWhatsAppNumber(
        editingAd?.socialLinks?.firstOrNull { it.platform == SocialPlatform.WHATSAPP }?.url,
        initialCountry.dialCode,
      ),
    )
  }
  var socialLinkInputs by remember(editingAd?.id) {
    val existing =
      editingAd?.socialLinks
        ?.filter { it.platform != SocialPlatform.WHATSAPP }
        ?.map { it.url }
        .orEmpty()
    mutableStateOf(if (existing.isEmpty()) listOf("") else existing)
  }

  val linkValidationBatch =
    remember(socialLinkInputs, extraAllowedPlatforms) {
      SocialLinkValidator.validateSocialLinksList(
        rawLinks = socialLinkInputs,
        extraPlatforms = extraAllowedPlatforms,
      )
    }

  val photoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) pickedPhotoUri = uri.toString()
    }

  val previewAd =
    AdvertiserAd(
      id = editingAd?.id ?: "preview_ad",
      name = name.ifBlank { "معاينة الإعلان" },
      country = selectedCountry.name,
      countryFlag = selectedCountry.flag,
      isVerified = isVerified,
      glowTheme = glowTheme,
      frameStyle = frameStyle,
      customPhotoUri = pickedPhotoUri ?: editingAd?.customPhotoUri,
      socialLinks =
        buildList {
          buildWhatsAppLink(whatsappNumber, selectedCountry.dialCode)?.let { add(it) }
          linkValidationBatch.validLinks.forEach { add(it.toSocialLink()) }
        },
      description = description,
      placement = placement,
      isActive = isActive,
      displayOrder = displayOrderStr.toIntOrNull() ?: 0,
      startsAtIso = startsAt.ifBlank { null },
      endsAtIso = endsAt.ifBlank { null },
    )

  Column(
    modifier = Modifier.fillMaxWidth().testTag("admin_ad_editor_form"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = if (editingAd == null) "إضافة إعلان جديد" else "تعديل الإعلان",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = CyanFrameStart,
      )
      IconButton(onClick = onCancel) {
        Icon(Icons.Filled.Close, contentDescription = "إلغاء", tint = Color.White.copy(alpha = 0.8f))
      }
    }

    // Live Card Preview before publishing
    Box(
      modifier = Modifier.fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      Box(modifier = Modifier.width(190.dp)) {
        AdvertiserCard(
          ad = previewAd,
          isFavorite = false,
          isOwner = false,
          extraAllowedPlatforms = extraAllowedPlatforms,
          onToggleFavorite = {},
          onCardClick = {},
          onSocialClick = {},
          onOpenChat = {},
        )
      }
    }

    // Photo Picker
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 44.dp)
          .clip(CircleShape)
          .background(GlassSurface)
          .border(1.dp, CyanFrameStart.copy(alpha = 0.5f), CircleShape)
          .clickable(enabled = !isBusy, role = Role.Button) {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          }
          .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text("اختيار صورة الإعلان", style = MaterialTheme.typography.labelLarge, color = CyanFrameStart)
    }

    OutlinedTextField(
      value = name,
      onValueChange = { name = it.take(60) },
      label = { Text("اسم المعلن / عنوان الإعلان *") },
      singleLine = true,
      colors = fieldColors,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_ad_name_input"),
    )

    OutlinedTextField(
      value = description,
      onValueChange = { description = it.take(400) },
      label = { Text("وصف ومحتوى الإعلان (اختياري)") },
      minLines = 2,
      maxLines = 3,
      colors = fieldColors,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_ad_desc_input"),
    )

    // Country chips
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      ADMIN_COUNTRIES.forEach { country ->
        val selected = selectedCountry.name == country.name
        Box(
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (selected) CyanFrameStart.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) CyanFrameStart else GlassBorder, CircleShape)
              .clickable(role = Role.Button) { selectedCountry = country }
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text("${country.flag} ${country.name}", style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
      }
    }

    OutlinedTextField(
      value = whatsappNumber,
      onValueChange = { whatsappNumber = it },
      label = { Text("رقم واتساب (${selectedCountry.dialCode})") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
      colors = fieldColors,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_ad_whatsapp_input"),
    )

    socialLinkInputs.forEachIndexed { idx, linkValue ->
      val fieldState = linkValidationBatch.fieldStates.getOrElse(idx) { SocialLinkFieldState.Empty }
      val hasError = fieldState is SocialLinkFieldState.Rejected || fieldState is SocialLinkFieldState.Duplicate
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = linkValue,
            onValueChange = { next ->
              socialLinkInputs = socialLinkInputs.toMutableList().also { it[idx] = next }
            },
            label = { Text("رابط حساب تواصل اجتماعي معتمد ${if (idx == 0) "(اختياري)" else "#${idx + 1}"}") },
            isError = hasError,
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).testTag("admin_ad_social_link_$idx"),
          )
          if (socialLinkInputs.size > 1) {
            IconButton(
              enabled = !isBusy,
              onClick = {
                socialLinkInputs = socialLinkInputs.toMutableList().also { it.removeAt(idx) }
              },
            ) {
              Icon(Icons.Filled.Close, contentDescription = "حذف الرابط", tint = VibrantPink)
            }
          }
        }
        when (fieldState) {
          is SocialLinkFieldState.Rejected ->
            Text(
              text = "${fieldState.title}: ${fieldState.message}",
              style = MaterialTheme.typography.labelSmall,
              color = VibrantPink,
            )
          is SocialLinkFieldState.Duplicate ->
            Text(
              text = "${fieldState.title}: ${fieldState.message}",
              style = MaterialTheme.typography.labelSmall,
              color = WarmAmber,
            )
          else -> Unit
        }
      }
    }

    if (socialLinkInputs.size < 6) {
      Row(
        modifier =
          Modifier
            .clip(CircleShape)
            .background(GlassSurface)
            .border(1.dp, CyanFrameStart.copy(alpha = 0.45f), CircleShape)
            .clickable(enabled = !isBusy, role = Role.Button) {
              socialLinkInputs = socialLinkInputs + ""
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("إضافة حساب تواصل آخر", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
      }
    }

    // Placement selection
    Text("مكان ظهور الإعلان", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      AdPlacement.entries.forEach { item ->
        val selected = placement == item
        Box(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) PromoPurpleGlow.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) PromoPurpleGlow else GlassBorder, RoundedCornerShape(10.dp))
              .clickable(role = Role.Button) { placement = item }
              .padding(vertical = 8.dp, horizontal = 4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(item.displayNameAr, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = Color.White, maxLines = 1)
        }
      }
    }

    // Schedule dates + display order
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = startsAt,
        onValueChange = { startsAt = it.take(10) },
        label = { Text("تاريخ البداية") },
        placeholder = { Text("YYYY-MM-DD", color = Color.White.copy(alpha = 0.35f)) },
        singleLine = true,
        colors = fieldColors,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = endsAt,
        onValueChange = { endsAt = it.take(10) },
        label = { Text("تاريخ النهاية") },
        placeholder = { Text("YYYY-MM-DD", color = Color.White.copy(alpha = 0.35f)) },
        singleLine = true,
        colors = fieldColors,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.weight(1f),
      )
    }

    OutlinedTextField(
      value = displayOrderStr,
      onValueChange = { displayOrderStr = it.filter(Char::isDigit).take(4) },
      label = { Text("رقم الترتيب (0 يظهر أولاً)") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      colors = fieldColors,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth(),
    )

    ToggleRow(label = "تفعيل الإعلان ونشره للجميع", checked = isActive, onCheckedChange = { isActive = it })
    ToggleRow(label = "علامة التوثيق الزرقاء", checked = isVerified, onCheckedChange = { isVerified = it })

    // Glow & Frame style selectors
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CardGlowTheme.entries.forEach { theme ->
        val selected = glowTheme == theme
        Box(
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (selected) CyanFrameStart.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) CyanFrameStart else GlassBorder, CircleShape)
              .clickable(role = Role.Button) { glowTheme = theme }
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(theme.displayNameAr, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CardFrameStyle.entries.forEach { style ->
        val selected = frameStyle == style
        Box(
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (selected) WarmAmber.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) WarmAmber else GlassBorder, CircleShape)
              .clickable(role = Role.Button) { frameStyle = style }
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(style.displayNameAr, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
      }
    }

    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(CircleShape)
          .background(
            if (linkValidationBatch.hasErrors) {
              Brush.horizontalGradient(listOf(Color.Gray.copy(alpha = 0.55f), Color.Gray.copy(alpha = 0.45f)))
            } else {
              Brush.horizontalGradient(listOf(EmeraldFrameMid, CyanFrameStart))
            },
          )
          .clickable(enabled = !isBusy && !linkValidationBatch.hasErrors, role = Role.Button) {
            onSubmit(
              editingAd?.id,
              name,
              selectedCountry.name,
              selectedCountry.flag,
              selectedCountry.dialCode,
              description,
              placement,
              isActive,
              isVerified,
              displayOrderStr.toIntOrNull() ?: 0,
              startsAt.ifBlank { null },
              endsAt.ifBlank { null },
              glowTheme,
              frameStyle,
              editingAd?.photoPath,
              pickedPhotoUri,
              whatsappNumber,
              socialLinkInputs.map(String::trim).filter(String::isNotEmpty),
            )
          }
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .testTag("admin_save_ad_submit_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (isBusy) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
      } else {
        Icon(Icons.Filled.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (editingAd == null) "حفظ ونشر الإعلان" else "حفظ تعديلات الإعلان",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = Color.White,
        )
      }
    }
  }
}

@Composable
private fun MetricPill(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(accent.copy(alpha = 0.14f))
        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
        .padding(vertical = 8.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = accent)
    Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
  }
}
