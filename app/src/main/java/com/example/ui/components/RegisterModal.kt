package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.arabCountries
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
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmOrange
import com.example.ui.theme.WhatsAppGreen

private val AlertRed = Color(0xFFEF4444)
private val AlertRedBg = Color(0x28EF4444)
private val AlertAmberBg = Color(0x28FBBF24)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterModal(
  editingAd: AdvertiserAd? = null,
  isSubmitting: Boolean = false,
  submitError: String? = null,
  onClearSubmitError: () -> Unit = {},
  onDismiss: () -> Unit,
  approvedDefaultGlowTheme: CardGlowTheme = CardGlowTheme.PURPLE,
  approvedDefaultFrameStyle: CardFrameStyle = CardFrameStyle.GLOW,
  extraAllowedPlatforms: List<CustomSocialPlatformRule> = emptyList(),
  onSubmit: (
    editingAdId: String?,
    name: String,
    country: String,
    countryFlag: String,
    countryDialCode: String,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    pickedLocalPhotoUri: String?,
    whatsappNumber: String,
    additionalLinks: List<String>,
  ) -> Unit,
) {
  val currentIsSubmitting by rememberUpdatedState(isSubmitting)
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { !currentIsSubmitting },
    )
  val isEditMode = editingAd != null

  val initialCountry =
    remember(editingAd?.id) {
      arabCountries.find { it.name == editingAd?.country } ?: arabCountries.first()
    }

  val initialWhatsAppDigits =
    remember(editingAd?.id) {
      val waUrl = editingAd?.socialLinks?.find { it.platform == SocialPlatform.WHATSAPP }?.url
      extractLocalWhatsAppNumber(waUrl, initialCountry.dialCode)
    }

  val initialOtherLinks =
    remember(editingAd?.id) {
      val others =
        editingAd?.socialLinks
          ?.filter { it.platform != SocialPlatform.WHATSAPP && it.url.isNotBlank() }
          ?.map { it.url }
          .orEmpty()
      others.ifEmpty { listOf("") }
    }

  var name by remember(editingAd?.id) { mutableStateOf(editingAd?.name ?: "") }
  var selectedCountry by remember(editingAd?.id) { mutableStateOf(initialCountry) }
  // Admin-approved frame is automatically applied; regular users cannot pick or alter frames.
  val effectiveGlowTheme = editingAd?.glowTheme ?: approvedDefaultGlowTheme
  val effectiveFrameStyle = editingAd?.frameStyle ?: approvedDefaultFrameStyle
  var pickedPhotoUri by remember(editingAd?.id) { mutableStateOf<Uri?>(null) }
  val previewPhotoModel: Any? = pickedPhotoUri ?: editingAd?.customPhotoUri?.takeIf { it.isNotBlank() }
  var whatsappNumber by remember(editingAd?.id) { mutableStateOf(initialWhatsAppDigits) }
  var additionalLinks by remember(editingAd?.id) { mutableStateOf(initialOtherLinks) }

  var isCountryDialogOpen by remember { mutableStateOf(false) }
  var showNameError by remember(editingAd?.id) { mutableStateOf(false) }
  var showSocialError by remember(editingAd?.id) { mutableStateOf(false) }

  // Real-time strict URL & duplicate platform/account validation
  val linksValidation =
    remember(additionalLinks, extraAllowedPlatforms) {
      SocialLinkValidator.validateSocialLinksList(additionalLinks, extraAllowedPlatforms)
    }

  val hasAtLeastOneSocial =
    buildWhatsAppLink(whatsappNumber, selectedCountry.dialCode) != null ||
      linksValidation.validLinks.isNotEmpty()
  val hasAnyLinkViolation = linksValidation.hasErrors

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
      if (uri != null) pickedPhotoUri = uri
    }

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedTextColor = Color.White,
      unfocusedTextColor = Color.White,
      focusedBorderColor = WarmOrange,
      unfocusedBorderColor = GlassBorder,
      errorBorderColor = AlertRed,
      errorLabelColor = AlertRed,
      focusedLabelColor = WarmAmber,
      unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
      cursorColor = WarmOrange,
    )

  ModalBottomSheet(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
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
          .imePadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp)
          .padding(bottom = 24.dp)
          .testTag("register_card_modal"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = if (isEditMode) "تحديث بيانات بطاقتك" else "إضافة بطاقتك الآن",
          style =
            MaterialTheme.typography.titleLarge.copy(
              fontSize = 20.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            ),
        )
        IconButton(
          onClick = onDismiss,
          enabled = !isSubmitting,
          modifier = Modifier.testTag("close_register_modal"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "إغلاق",
            tint = Color.White.copy(alpha = 0.75f),
          )
        }
      }

      Text(
        text =
          if (isEditMode) {
            "عدّل بيانات بطاقتك أو حسابات التواصل المعتمدة وسيتم التحديث فوراً"
          } else {
            "أضف اسمك ودولتك ورابط حساب تواصل معتمد واحد على الأقل لتظهر بطاقتك فوراً"
          },
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.7f),
      )

      Spacer(modifier = Modifier.height(16.dp))

      // 1. Name input (required)
      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          if (it.isNotBlank()) showNameError = false
          if (submitError != null) onClearSubmitError()
        },
        label = { Text("الاسم المعروض *") },
        placeholder = { Text("مثال: ريان", color = Color.White.copy(alpha = 0.35f)) },
        isError = showNameError,
        enabled = !isSubmitting,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth().testTag("register_name_input"),
      )
      if (showNameError) {
        Text(
          text = "يرجى إدخال الاسم المعروض",
          color = VibrantPink,
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier.padding(top = 4.dp, start = 4.dp),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // 2. Country picker (frame selection removed from regular users; managed exclusively by admin)
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GlassSurface)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable(enabled = !isSubmitting, role = Role.Button) { isCountryDialogOpen = true }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("select_country_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Text(text = selectedCountry.flag, fontSize = 22.sp)
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "الدولة",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
              color = Color.White.copy(alpha = 0.6f),
            )
            Text(
              text = selectedCountry.name,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                ),
            )
          }
        }
        Icon(
          imageVector = Icons.Filled.KeyboardArrowDown,
          contentDescription = "اختر الدولة",
          tint = Color.White.copy(alpha = 0.7f),
          modifier = Modifier.size(18.dp),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // 3. Photo upload ("رفع صورة (اختياري)")
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(GlassSurface)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable(enabled = !isSubmitting, role = Role.Button) {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            }
            .padding(12.dp)
            .testTag("pick_photo_button"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier
              .size(56.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color.White.copy(alpha = 0.08f)),
          contentAlignment = Alignment.Center,
        ) {
          if (previewPhotoModel != null) {
            AsyncImage(
              model = previewPhotoModel,
              contentDescription = "الصورة المختارة",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            AdvertiserAvatarPlaceholder(
              name = name,
              glowTheme = effectiveGlowTheme,
              compact = true,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier =
                Modifier
                  .fillMaxSize()
                  .background(Color.Black.copy(alpha = 0.35f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.AddAPhoto,
                contentDescription = "رفع صورة",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "رفع صورة (اختياري)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
          Text(
            text =
              if (previewPhotoModel != null) {
                "تم اختيار الصورة — اضغط للتغيير"
              } else {
                "اختر صورة من جهازك (JPG أو PNG أو WebP)"
              },
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // 4. Social media links
      Text(
        text = "حسابات التواصل الاجتماعي المعتمدة *",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
      )
      Text(
        text = "المنصات المعتمدة: Facebook، Instagram، TikTok، Snapchat، X، Telegram، YouTube، LinkedIn",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.62f),
        modifier = Modifier.padding(top = 2.dp),
      )
      if (showSocialError) {
        Text(
          text = "يرجى إدخال رقم واتساب أو رابط حساب تواصل اجتماعي معتمد واحد على الأقل",
          color = AlertRed,
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 4a. WhatsApp numeric field (independent and untouched)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier =
            Modifier
              .heightIn(min = 56.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(WhatsAppGreen.copy(alpha = 0.14f))
              .border(1.dp, WhatsAppGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
              .padding(horizontal = 10.dp)
              .testTag("whatsapp_dial_code_badge"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SocialPlatformIconButton(
            platform = SocialPlatform.WHATSAPP,
            onClick = {},
            iconSize = 24.dp,
          )
          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
              text = selectedCountry.dialCode,
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
            )
          }
        }

        OutlinedTextField(
          value = whatsappNumber,
          onValueChange = { raw ->
            whatsappNumber = raw
            if (raw.isNotBlank()) showSocialError = false
            if (submitError != null) onClearSubmitError()
          },
          label = { Text("رقم الواتساب") },
          placeholder = { Text("501234567", color = Color.White.copy(alpha = 0.35f)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          enabled = !isSubmitting,
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = fieldColors,
          modifier = Modifier.weight(1f).testTag("register_whatsapp_input"),
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      // 4b. Whitelisted social account links with real-time validation & duplicate detection
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        additionalLinks.forEachIndexed { index, rawUrl ->
          val fieldState = linksValidation.fieldStates.getOrNull(index) ?: SocialLinkFieldState.Empty
          val validInfo = (fieldState as? SocialLinkFieldState.Valid)?.validated
          val rejectedInfo = fieldState as? SocialLinkFieldState.Rejected
          val duplicateInfo = fieldState as? SocialLinkFieldState.Duplicate
          val isErrorState = rejectedInfo != null || duplicateInfo != null

          val customBorderColors =
            if (duplicateInfo != null) {
              fieldColors.copy(
                errorIndicatorColor = WarmAmber,
                errorLabelColor = WarmAmber,
              )
            } else {
              fieldColors
            }

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = rawUrl,
                onValueChange = { updated ->
                  additionalLinks =
                    additionalLinks.toMutableList().also { list ->
                      list[index] = updated
                    }
                  if (updated.isNotBlank()) showSocialError = false
                  if (submitError != null) onClearSubmitError()
                },
                label = {
                  Text(
                    text =
                      when {
                        validInfo != null -> "حساب ${validInfo.platformDisplayNameAr} (معتمد)"
                        duplicateInfo != null -> "منصة مكررة (${duplicateInfo.platformDisplayNameAr})"
                        rejectedInfo != null -> "رابط غير معتمد"
                        else -> "رابط حساب تواصل اجتماعي"
                      },
                  )
                },
                placeholder = {
                  Text(
                    text = "مثال: instagram.com/username أو tiktok.com/@user",
                    color = Color.White.copy(alpha = 0.38f),
                  )
                },
                isError = isErrorState,
                leadingIcon = {
                  when {
                    validInfo != null ->
                      SocialPlatformIconButton(
                        platform = validInfo.platform,
                        onClick = {},
                        iconSize = 26.dp,
                        modifier = Modifier.testTag("detected_platform_icon_$index"),
                      )
                    isErrorState ->
                      Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "تحذير",
                        tint = if (duplicateInfo != null) WarmAmber else AlertRed,
                        modifier = Modifier.size(22.dp),
                      )
                    else ->
                      Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp),
                      )
                  }
                },
                trailingIcon =
                  if (additionalLinks.size > 1 || rawUrl.isNotEmpty()) {
                    {
                      IconButton(
                        enabled = !isSubmitting,
                        onClick = {
                          additionalLinks =
                            if (additionalLinks.size > 1) {
                              additionalLinks.toMutableList().also { it.removeAt(index) }
                            } else {
                              listOf("")
                            }
                        },
                        modifier = Modifier.testTag("remove_social_input_$index"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.DeleteOutline,
                          contentDescription = "حذف الرابط",
                          tint = VibrantPink,
                        )
                      }
                    }
                  } else {
                    null
                  },
                enabled = !isSubmitting,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                shape = RoundedCornerShape(12.dp),
                colors = customBorderColors,
                modifier = Modifier.weight(1f).testTag("register_social_input_$index"),
              )
            }

            // Immediate visual alert card below field for Rejected or Duplicate link
            if (rejectedInfo != null) {
              SocialLinkAlertCard(
                title = rejectedInfo.title,
                message = rejectedInfo.message,
                isDuplicate = false,
                testTag = "social_link_rejected_alert_$index",
              )
            } else if (duplicateInfo != null) {
              SocialLinkAlertCard(
                title = duplicateInfo.title,
                message = duplicateInfo.message,
                isDuplicate = true,
                testTag = "social_link_duplicate_alert_$index",
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Add another social link button
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CyanFrameStart.copy(alpha = 0.12f))
            .border(1.dp, CyanFrameStart.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(enabled = !isSubmitting, role = Role.Button) {
              additionalLinks = additionalLinks + ""
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("add_social_link_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = null,
          tint = CyanFrameStart,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "إضافة حساب تواصل آخر",
          style =
            MaterialTheme.typography.labelLarge.copy(
              fontWeight = FontWeight.Bold,
              color = CyanFrameStart,
            ),
        )
      }

      val inlineError =
        submitError?.takeIf { it.isNotBlank() }
          ?: when {
            showNameError -> "يرجى إدخال الاسم المعروض أولاً."
            hasAnyLinkViolation -> linksValidation.firstErrorMessage
            showSocialError -> "يرجى إدخال رقم واتساب أو رابط حساب تواصل معتمد واحد على الأقل."
            else -> null
          }

      if (inlineError != null) {
        Spacer(modifier = Modifier.height(14.dp))
        StatusBanner(
          text = inlineError,
          isError = true,
          testTag = "register_submit_error_banner",
        )
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Submit glowing gradient button
      val canSubmit = !isSubmitting && !hasAnyLinkViolation
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(52.dp)
            .shadow(
              elevation = 16.dp,
              shape = CircleShape,
              ambientColor = WarmOrange.copy(alpha = 0.65f),
              spotColor = WarmOrange.copy(alpha = 0.65f),
            )
            .clip(CircleShape)
            .background(
              if (hasAnyLinkViolation) {
                Brush.horizontalGradient(listOf(Color(0xFF475569), Color(0xFF334155)))
              } else {
                Brush.horizontalGradient(listOf(WarmAmber, WarmOrange, VibrantPink))
              },
            )
            .clickable(enabled = canSubmit, role = Role.Button) {
              onClearSubmitError()
              val nameInvalid = name.isBlank()
              val socialInvalid = !hasAtLeastOneSocial
              showNameError = nameInvalid
              showSocialError = socialInvalid
              if (!nameInvalid && !hasAnyLinkViolation && !socialInvalid) {
                onSubmit(
                  editingAd?.id,
                  name,
                  selectedCountry.name,
                  selectedCountry.flag,
                  selectedCountry.dialCode,
                  effectiveGlowTheme,
                  effectiveFrameStyle,
                  pickedPhotoUri?.toString(),
                  whatsappNumber,
                  additionalLinks,
                )
              }
            }
            .testTag("submit_register_button"),
        contentAlignment = Alignment.Center,
      ) {
        if (isSubmitting) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = Color.White,
              strokeWidth = 2.5.dp,
            )
            Text(
              text = if (isEditMode) "جارٍ حفظ التعديلات..." else "جارٍ النشر...",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          }
        } else {
          Text(
            text = if (isEditMode) "حفظ التعديلات" else "نشر البطاقة الآن",
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              ),
          )
        }
      }
    }
  }

  if (isCountryDialogOpen) {
    CountryPickerDialog(
      selectedCountry = selectedCountry,
      onSelect = {
        selectedCountry = it
        isCountryDialogOpen = false
      },
      onDismiss = { isCountryDialogOpen = false },
    )
  }
}

@Composable
private fun SocialLinkAlertCard(
  title: String,
  message: String,
  isDuplicate: Boolean,
  testTag: String,
) {
  val accent = if (isDuplicate) WarmAmber else AlertRed
  val bg = if (isDuplicate) AlertAmberBg else AlertRedBg
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(bg)
        .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = Icons.Filled.Warning,
      contentDescription = title,
      tint = accent,
      modifier = Modifier.size(20.dp).padding(top = 2.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = accent,
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
        color = Color.White.copy(alpha = 0.92f),
      )
    }
  }
}
