package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CountryOption
import com.example.data.arabCountries
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.MidnightTop
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmOrange

@Composable
internal fun CountryPickerDialog(
  selectedCountry: CountryOption,
  onSelect: (CountryOption) -> Unit,
  onDismiss: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  val filteredCountries =
    remember(query) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) {
        arabCountries
      } else {
        arabCountries.filter {
          it.name.contains(trimmed, ignoreCase = true) ||
            it.dialCode.contains(trimmed, ignoreCase = true)
        }
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth(0.92f)
            .heightIn(max = 560.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MidnightBottom)
            .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
            .padding(16.dp)
            .testTag("country_picker_dialog"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Public,
              contentDescription = null,
              tint = CyanFrameStart,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "اختر الدولة",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 18.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_country_picker_dialog"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق",
              tint = Color.White.copy(alpha = 0.78f),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text("ابحث بالاسم أو مفتاح الدولة") },
          placeholder = {
            Text(
              text = "مثال: اليمن أو +967",
              color = Color.White.copy(alpha = 0.4f),
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = null,
              tint = CyanFrameStart,
            )
          },
          trailingIcon =
            if (query.isNotEmpty()) {
              {
                IconButton(onClick = { query = "" }) {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "مسح البحث",
                    tint = Color.White.copy(alpha = 0.75f),
                  )
                }
              }
            } else {
              null
            },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedBorderColor = CyanFrameStart,
              unfocusedBorderColor = GlassBorder,
              focusedLabelColor = CyanFrameStart,
              unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
              cursorColor = CyanFrameStart,
            ),
          modifier = Modifier.fillMaxWidth().testTag("country_picker_search_input"),
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(items = filteredCountries, key = { it.name }) { option ->
            val isSelected = option.name == selectedCountry.name
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(
                    if (isSelected) CyanFrameStart.copy(alpha = 0.16f) else GlassSurface,
                  )
                  .border(
                    width = if (isSelected) 1.25.dp else 1.dp,
                    color = if (isSelected) CyanFrameStart else GlassBorder,
                    shape = RoundedCornerShape(14.dp),
                  )
                  .clickable(role = Role.Button) { onSelect(option) }
                  .padding(horizontal = 14.dp, vertical = 10.dp)
                  .testTag("country_option_${option.name}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = option.flag, fontSize = 20.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = option.name,
                  style =
                    MaterialTheme.typography.bodyLarge.copy(
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      color = Color.White,
                    ),
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                  Text(
                    text = option.dialCode,
                    style =
                      MaterialTheme.typography.labelLarge.copy(
                        color = if (isSelected) CyanFrameStart else Color.White.copy(alpha = 0.72f),
                        fontWeight = FontWeight.Bold,
                      ),
                  )
                }
                if (isSelected) {
                  Spacer(modifier = Modifier.width(8.dp))
                  Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "محدد",
                    tint = CyanFrameStart,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FramePickerDialog(
  initialGlowTheme: CardGlowTheme,
  initialFrameStyle: CardFrameStyle,
  previewName: String,
  previewCountryLabel: String,
  onConfirm: (CardGlowTheme, CardFrameStyle) -> Unit,
  onDismiss: () -> Unit,
) {
  var draftGlow by remember { mutableStateOf(initialGlowTheme) }
  var draftStyle by remember { mutableStateOf(initialFrameStyle) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth(0.92f)
            .clip(RoundedCornerShape(22.dp))
            .background(MidnightBottom)
            .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("frame_picker_dialog"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Style,
              contentDescription = null,
              tint = WarmAmber,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "اختيار الإطار واللون",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontSize = 18.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_frame_picker_dialog"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق",
              tint = Color.White.copy(alpha = 0.78f),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live preview mini-card
        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier
                .width(142.dp)
                .height(112.dp)
                .applyCardFrame(glowTheme = draftGlow, frameStyle = draftStyle)
                .background(
                  Brush.verticalGradient(
                    colors = listOf(MidnightTop, MidnightBottom),
                  ),
                )
                .padding(10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = previewName.ifBlank { "معاينة بطاقتك" },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style =
                  MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                  ),
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = previewCountryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "${draftGlow.displayNameAr} • ${draftStyle.displayNameAr}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = cardGlowColors(draftGlow).first(),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
          text = "لون الإطار",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CardGlowTheme.entries.forEach { theme ->
            val selected = theme == draftGlow
            val swatch = cardGlowColors(theme)
            Row(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .heightIn(min = 40.dp)
                  .clip(CircleShape)
                  .background(if (selected) swatch.first().copy(alpha = 0.24f) else GlassSurface)
                  .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    brush =
                      if (selected) {
                        Brush.horizontalGradient(swatch)
                      } else {
                        Brush.horizontalGradient(listOf(GlassBorder, GlassBorder))
                      },
                    shape = CircleShape,
                  )
                  .clickable(role = Role.Button) { draftGlow = theme }
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("glow_theme_${theme.name.lowercase()}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(swatch)),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = theme.displayNameAr,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
          text = "شكل الإطار",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CardFrameStyle.entries.forEach { style ->
            val selected = style == draftStyle
            Box(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .heightIn(min = 40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(
                    if (selected) PromoPurpleGlow.copy(alpha = 0.26f) else GlassSurface,
                  )
                  .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) CyanFrameStart else GlassBorder,
                    shape = RoundedCornerShape(12.dp),
                  )
                  .clickable(role = Role.Button) { draftStyle = style }
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("frame_style_${style.name.lowercase()}"),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = style.displayNameAr,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.82f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(48.dp)
              .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                ambientColor = WarmOrange.copy(alpha = 0.6f),
                spotColor = WarmOrange.copy(alpha = 0.6f),
              )
              .clip(CircleShape)
              .background(Brush.horizontalGradient(listOf(WarmAmber, WarmOrange, VibrantPink)))
              .clickable(role = Role.Button) { onConfirm(draftGlow, draftStyle) }
              .testTag("confirm_frame_picker_button"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "تأكيد الإطار",
            style =
              MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              ),
          )
        }
      }
    }
  }
}
