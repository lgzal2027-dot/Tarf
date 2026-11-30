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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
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
import com.example.admin.TickerConfig
import com.example.admin.TickerDirection
import com.example.admin.TickerDisplayMode
import com.example.header.HeaderFontOption
import com.example.header.HeaderGradientDirection
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import java.util.Locale

@Composable
internal fun AdminTickerControlSection(
  uiState: AdminControlUiState,
  fieldColors: TextFieldColors,
  onUpdateTicker: ((TickerConfig) -> TickerConfig) -> Unit,
  onAddMessage: (String, Int) -> Unit,
  onUpdateMessage: (String, String, Int, Boolean) -> Unit,
  onRemoveMessage: (String) -> Unit,
  onMoveMessage: (String, Boolean) -> Unit,
  onUploadBackgroundImage: (Uri) -> Unit,
  onClearBackgroundImage: () -> Unit,
  onSaveDraft: () -> Unit,
  onPublish: () -> Unit,
  onRevert: () -> Unit,
  onRestorePrevious: () -> Unit,
  onResetDefault: () -> Unit,
) {
  val ticker = uiState.draftTicker
  var newMessageText by remember { mutableStateOf("") }
  var newMessageDuration by remember { mutableStateOf("6") }

  val bgImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onUploadBackgroundImage(uri)
    }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Live Ticker Preview
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(Color.Black.copy(alpha = 0.35f))
          .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
          .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "معاينة الشريط النصي المتحرك (v${uiState.publishedTicker.version})",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.78f),
        )
        Text(
          text = if (ticker.enabled) "مفعّل" else "متوقف",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = if (ticker.enabled) CyanFrameStart else VibrantPink,
        )
      }
      if (ticker.enabled) {
        TickerBar(
          config = ticker,
          modifier = Modifier.testTag("admin_ticker_live_preview"),
        )
      } else {
        Text(
          text = "الشريط النصي متوقف حالياً ولن يظهر للمستخدمين.",
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.6f),
        )
      }
    }

    // Enable / Mode / Direction / Speed
    SectionCard(title = "التشغيل والحركة") {
      ToggleRow(
        label = "تشغيل الشريط النصي لجميع المستخدمين",
        checked = ticker.enabled,
        onCheckedChange = { enabled -> onUpdateTicker { it.copy(enabled = enabled) } },
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TickerDisplayMode.entries.forEach { mode ->
          val selected = ticker.displayMode == mode
          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) CyanFrameStart.copy(alpha = 0.2f) else GlassSurface)
                .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { onUpdateTicker { it.copy(displayMode = mode) } }
                .padding(vertical = 8.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = mode.labelAr,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (selected) CyanFrameStart else Color.White.copy(alpha = 0.8f),
              maxLines = 1,
            )
          }
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TickerDirection.entries.forEach { dir ->
          val selected = ticker.direction == dir
          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) PromoPurpleGlow.copy(alpha = 0.2f) else GlassSurface)
                .border(1.dp, if (selected) PromoPurpleGlow else GlassBorder, RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { onUpdateTicker { it.copy(direction = dir) } }
                .padding(vertical = 8.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = dir.labelAr,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (selected) PromoPurpleGlow else Color.White.copy(alpha = 0.8f),
            )
          }
        }
      }

      LabeledSlider(
        label = "سرعة الحركة",
        valueText = "${ticker.speedDpPerSec.toInt()} dp/s",
        value = ticker.speedDpPerSec,
        range = 12f..150f,
        onValueChange = { v -> onUpdateTicker { it.copy(speedDpPerSec = v) } },
      )
    }

    // Messages CRUD + Ordering + Duration
    SectionCard(title = "رسائل الشريط وترتيبها ومدة عرضها") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = newMessageText,
          onValueChange = { newMessageText = it.take(240) },
          label = { Text("نص رسالة جديدة") },
          singleLine = true,
          colors = fieldColors,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(1f).testTag("ticker_new_message_input"),
        )
        OutlinedTextField(
          value = newMessageDuration,
          onValueChange = { newMessageDuration = it.filter(Char::isDigit).take(2) },
          label = { Text("ث") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          colors = fieldColors,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.width(56.dp),
        )
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clip(CircleShape)
            .background(CyanFrameStart.copy(alpha = 0.18f))
            .border(1.dp, CyanFrameStart.copy(alpha = 0.55f), CircleShape)
            .clickable(role = Role.Button) {
              val dur = newMessageDuration.toIntOrNull()?.coerceIn(2, 60) ?: 6
              onAddMessage(newMessageText, dur)
              newMessageText = ""
            }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("ticker_add_message_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("إضافة رسالة للشريط", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = CyanFrameStart)
      }

      val sortedMessages = ticker.messages.sortedBy { it.order }
      sortedMessages.forEachIndexed { idx, item ->
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(Color.Black.copy(alpha = 0.28f))
              .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
              .padding(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedTextField(
            value = item.text,
            onValueChange = { updated ->
              onUpdateMessage(item.id, updated, item.durationSeconds, item.isEnabled)
            },
            label = { Text("الرسالة #${idx + 1} (${item.durationSeconds} ثانية)") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Switch(
                checked = item.isEnabled,
                onCheckedChange = { enabled ->
                  onUpdateMessage(item.id, item.text, item.durationSeconds, enabled)
                },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CyanFrameStart),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (item.isEnabled) "ظاهرة" else "مخفية",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = { onMoveMessage(item.id, true) },
                enabled = idx > 0,
              ) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "لأعلى", tint = Color.White.copy(alpha = if (idx > 0) 0.85f else 0.3f), modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = { onMoveMessage(item.id, false) },
                enabled = idx < sortedMessages.lastIndex,
              ) {
                Icon(Icons.Filled.ArrowDownward, contentDescription = "لأسفل", tint = Color.White.copy(alpha = if (idx < sortedMessages.lastIndex) 0.85f else 0.3f), modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = { onRemoveMessage(item.id) },
                enabled = sortedMessages.size > 1,
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = VibrantPink.copy(alpha = if (sortedMessages.size > 1) 0.9f else 0.3f), modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }

    // Typography
    SectionCard(title = "الخط ولون النص") {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HeaderFontOption.entries.forEach { font ->
          val selected = ticker.fontFamily.equals(font.key, ignoreCase = true)
          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) CyanFrameStart.copy(alpha = 0.2f) else GlassSurface)
                .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(8.dp))
                .clickable(role = Role.Button) { onUpdateTicker { it.copy(fontFamily = font.key) } }
                .padding(vertical = 7.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = font.key.replaceFirstChar { it.uppercase() },
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
              color = if (selected) CyanFrameStart else Color.White.copy(alpha = 0.8f),
              maxLines = 1,
            )
          }
        }
      }

      LabeledSlider(
        label = "حجم الخط",
        valueText = "${ticker.fontSizeSp.toInt()} sp",
        value = ticker.fontSizeSp,
        range = 10f..24f,
        onValueChange = { v -> onUpdateTicker { it.copy(fontSizeSp = v) } },
      )
      LabeledSlider(
        label = "وزن الخط",
        valueText = "${ticker.fontWeight}",
        value = ticker.fontWeight.toFloat(),
        range = 400f..900f,
        onValueChange = { v -> onUpdateTicker { it.copy(fontWeight = (v / 100f).toInt() * 100) } },
      )
      HexColorPickerRow(
        label = "لون النص",
        currentHex = ticker.textColorHex,
        fieldColors = fieldColors,
        onColorSelected = { hex -> onUpdateTicker { it.copy(textColorHex = hex) } },
      )
    }

    // Background (Solid / Gradient / Image), Border, Dimensions, Shadow & Glow
    SectionCard(title = "الخلفية والبرواز والأبعاد والتأثيرات") {
      ToggleRow(
        label = "استخدام تدرج لوني للخلفية",
        checked = ticker.useGradient,
        onCheckedChange = { useGrad -> onUpdateTicker { it.copy(useGradient = useGrad) } },
      )
      if (ticker.useGradient) {
        HexColorPickerRow(
          label = "بداية التدرج",
          currentHex = ticker.gradientStartHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(gradientStartHex = hex) } },
        )
        HexColorPickerRow(
          label = "نهاية التدرج",
          currentHex = ticker.gradientEndHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(gradientEndHex = hex) } },
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          HeaderGradientDirection.entries.forEach { dir ->
            val selected = ticker.gradientDirection == dir.key
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (selected) CyanFrameStart.copy(alpha = 0.2f) else GlassSurface)
                  .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(8.dp))
                  .clickable(role = Role.Button) { onUpdateTicker { it.copy(gradientDirection = dir.key) } }
                  .padding(vertical = 7.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(dir.labelAr, style = MaterialTheme.typography.labelSmall, color = if (selected) CyanFrameStart else Color.White)
            }
          }
        }
      } else {
        HexColorPickerRow(
          label = "لون خلفية الشريط",
          currentHex = ticker.backgroundColorHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(backgroundColorHex = hex) } },
        )
      }

      LabeledSlider(
        label = "شفافية الخلفية",
        valueText = "${(ticker.backgroundAlpha * 100).toInt()}%",
        value = ticker.backgroundAlpha,
        range = 0.05f..1.0f,
        onValueChange = { v -> onUpdateTicker { it.copy(backgroundAlpha = v) } },
      )

      // Background Image Upload
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
            .clickable(enabled = !uiState.isUploadingAsset && !uiState.isBusy, role = Role.Button) {
              bgImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        if (uiState.isUploadingAsset) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
          Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("رفع صورة خلفية للشريط", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
      }

      if (!ticker.backgroundImageUrl.isNullOrBlank()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          AsyncImage(
            model = ticker.backgroundImageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(8.dp)),
          )
          IconButton(onClick = onClearBackgroundImage) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "إزالة الصورة", tint = VibrantPink)
          }
        }
      }

      ToggleRow(
        label = "إظهار برواز الشريط",
        checked = ticker.borderEnabled,
        onCheckedChange = { enabled -> onUpdateTicker { it.copy(borderEnabled = enabled) } },
      )
      if (ticker.borderEnabled) {
        HexColorPickerRow(
          label = "لون برواز الشريط",
          currentHex = ticker.borderColorHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(borderColorHex = hex) } },
        )
        LabeledSlider(
          label = "سماكة البرواز",
          valueText = String.format(Locale.US, "%.1f dp", ticker.borderWidthDp),
          value = ticker.borderWidthDp,
          range = 0f..6f,
          onValueChange = { v -> onUpdateTicker { it.copy(borderWidthDp = v) } },
        )
      }

      LabeledSlider(
        label = "ارتفاع الشريط",
        valueText = "${ticker.heightDp.toInt()} dp",
        value = ticker.heightDp,
        range = 30f..88f,
        onValueChange = { v -> onUpdateTicker { it.copy(heightDp = v) } },
      )
      LabeledSlider(
        label = "عرض الشريط (%)",
        valueText = "${ticker.widthPercent.toInt()}%",
        value = ticker.widthPercent,
        range = 70f..100f,
        onValueChange = { v -> onUpdateTicker { it.copy(widthPercent = v) } },
      )
      LabeledSlider(
        label = "استدارة الزوايا",
        valueText = "${ticker.cornerRadiusDp.toInt()} dp",
        value = ticker.cornerRadiusDp,
        range = 0f..32f,
        onValueChange = { v -> onUpdateTicker { it.copy(cornerRadiusDp = v) } },
      )
      LabeledSlider(
        label = "الظل والارتفاع",
        valueText = "${ticker.elevationDp.toInt()} dp",
        value = ticker.elevationDp,
        range = 0f..24f,
        onValueChange = { v -> onUpdateTicker { it.copy(elevationDp = v) } },
      )
      ToggleRow(
        label = "تفعيل توهج الشريط",
        checked = ticker.glowEnabled,
        onCheckedChange = { glow -> onUpdateTicker { it.copy(glowEnabled = glow) } },
      )
      if (ticker.glowEnabled) {
        HexColorPickerRow(
          label = "لون التوهج",
          currentHex = ticker.glowColorHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(glowColorHex = hex) } },
        )
      }
    }

    // Publish / Save / Revert / Restore / Reset Bar
    AdminPublishActionBar(
      isBusy = uiState.isBusy || uiState.isUploadingAsset,
      hasPreviousBackup = uiState.hasPreviousTickerBackup,
      publishTag = "admin_publish_ticker_button",
      saveTag = "admin_save_ticker_draft_button",
      restoreTag = "admin_restore_prev_ticker_button",
      onPublish = onPublish,
      onSaveDraft = onSaveDraft,
      onRevert = onRevert,
      onRestorePrevious = onRestorePrevious,
      onResetDefault = onResetDefault,
    )
  }
}
