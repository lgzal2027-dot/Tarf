package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.admin.AdminControlUiState
import com.example.admin.SmartFrameConfig
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.EmeraldFrameMid
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import java.util.Locale

private val QUICK_FRAME_HINTS =
  listOf(
    "هذا الجزء يمثل الزاوية العلوية اليمنى، أكمل بقية الأطراف بنفس النقوش والألوان",
    "هذا الجزء يمثل الزاوية العلوية اليسرى، حافظ على سماكة الإطار وشكله الأصلي",
    "حافة أفقية علوية، اجعل البرواز متناسقاً مع أبعاد الترويسة",
    "إطار كامل، حافظ على الزوايا مع 9-Slice",
  )

@Composable
internal fun AdminSmartFrameSection(
  uiState: AdminControlUiState,
  fieldColors: TextFieldColors,
  onPickFrameImage: (Uri) -> Unit,
  onUpdateDescription: (String) -> Unit,
  onReanalyze: () -> Unit,
  onUpdateSmartFrame: ((SmartFrameConfig) -> SmartFrameConfig) -> Unit,
  onApproveFrame: () -> Unit,
  onRemoveFrame: () -> Unit,
  onPublishHeader: () -> Unit,
) {
  val framePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onPickFrameImage(uri)
    }

  val frame = uiState.draftHeader.smartFrame
  val analysis = uiState.pendingFrameAnalysis
  val previewProcessedBitmap =
    remember(analysis?.processedPngBytes) {
      analysis?.processedPngBytes?.let { bytes ->
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
      }
    }
  val previewOriginalBitmap =
    remember(analysis?.originalPngBytes) {
      analysis?.originalPngBytes?.let { bytes ->
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
      }
    }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Live Header Preview WITH the Smart Frame applied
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
      Text(
        text = "معاينة فورية للبرواز على الترويسة الحقيقية",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = CyanFrameStart,
      )
      HeaderCard(
        onRefreshClick = {},
        isRefreshing = false,
        isSignedIn = true,
        onAccountClick = {},
        designConfig = uiState.draftHeader,
        previewFrameBytes = analysis?.processedPngBytes,
        modifier = Modifier.testTag("smart_frame_header_preview"),
      )
    }

    // Step 1: Upload PNG/WebP Frame
    SectionCard(title = "1) رفع برواز الترويسة الذكي (PNG / WebP شفاف)") {
      Text(
        text = "ارفع بروازاً كاملاً أو جزءاً صغيراً فقط (مثل زاوية أو حافة) ليتم تحليله وإكمال بقية الأطراف وتجهيزه بتقنية 9-Slice دون تمدد أو تشوه.",
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.78f),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier =
            Modifier
              .weight(1.4f)
              .heightIn(min = 48.dp)
              .clip(CircleShape)
              .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
              .clickable(enabled = !uiState.isBusy && !uiState.isUploadingAsset, role = Role.Button) {
                framePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              }
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("upload_smart_frame_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(Icons.Filled.UploadFile, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "رفع برواز (PNG / WebP)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }

        if (frame.hasValidFrameAsset || analysis != null) {
          Row(
            modifier =
              Modifier
                .weight(0.65f)
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(VibrantPink.copy(alpha = 0.16f))
                .border(1.dp, VibrantPink.copy(alpha = 0.45f), CircleShape)
                .clickable(enabled = !uiState.isBusy && !uiState.isUploadingAsset, role = Role.Button, onClick = onRemoveFrame)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .testTag("remove_smart_frame_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = VibrantPink, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("إزالة", style = MaterialTheme.typography.labelMedium, color = VibrantPink)
          }
        }
      }
    }

    // Step 2: Optional Frame Description ("وصف البرواز") + Re-analyze
    SectionCard(title = "2) وصف البرواز (اختياري لتوجيه الإكمال الذكي)") {
      OutlinedTextField(
        value = uiState.pendingFrameDescription,
        onValueChange = onUpdateDescription,
        label = { Text("وصف البرواز") },
        placeholder = {
          Text(
            "مثال: هذا الجزء يمثل الزاوية العلوية اليمنى، أكمل بقية الأطراف بنفس النقوش والألوان",
            color = Color.White.copy(alpha = 0.38f),
          )
        },
        minLines = 2,
        maxLines = 4,
        colors = fieldColors,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("smart_frame_description_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        QUICK_FRAME_HINTS.forEach { hint ->
          Box(
            modifier =
              Modifier
                .clip(CircleShape)
                .background(GlassSurface)
                .border(1.dp, GlassBorder, CircleShape)
                .clickable(role = Role.Button) { onUpdateDescription(hint) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(
              text = hint.take(36) + if (hint.length > 36) "..." else "",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.85f),
            )
          }
        }
      }

      if (uiState.pendingFrameLocalUri != null || analysis != null) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(CyanFrameStart.copy(alpha = 0.16f))
              .border(1.dp, CyanFrameStart.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
              .clickable(enabled = !uiState.isBusy, role = Role.Button, onClick = onReanalyze)
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("reanalyze_smart_frame_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "إعادة التحليل وإكمال البرواز وفق الوصف",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = CyanFrameStart,
          )
        }
      }
    }

    // Analysis Feedback & Original vs Processed Comparison
    if (analysis != null) {
      val badgeColor = if (analysis.canApprove) EmeraldFrameMid else WarmAmber
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(badgeColor.copy(alpha = 0.12f))
            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("smart_frame_analysis_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = if (analysis.canApprove) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = badgeColor,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "التصنيف: ${analysis.detectedPart.labelAr} (${(analysis.confidence * 100).toInt()}%)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
        Text(
          text = analysis.summaryAr,
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.88f),
        )
        Text(
          text =
            "الأصل: ${analysis.sourceWidth}×${analysis.sourceHeight}px • المعالج: ${analysis.processedWidth}×${analysis.processedHeight}px • الشفافية: ${if (analysis.hasTransparency) "مدعومة" else "بدون شفافية"}",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.72f),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (previewOriginalBitmap != null) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
              Text("النسخة الأصلية", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
              Spacer(modifier = Modifier.height(4.dp))
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.4f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Image(
                  bitmap = previewOriginalBitmap,
                  contentDescription = "البرواز الأصلي",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxWidth().padding(4.dp),
                )
              }
            }
          }
          if (previewProcessedBitmap != null) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
              Text("النسخة المعالجة (9-Slice)", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
              Spacer(modifier = Modifier.height(4.dp))
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.4f))
                    .border(1.dp, CyanFrameStart.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Image(
                  bitmap = previewProcessedBitmap,
                  contentDescription = "البرواز المعالج",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxWidth().padding(4.dp),
                )
              }
            }
          }
        }
      }
    } else if (!frame.originalFrameUrl.isNullOrBlank()) {
      SectionCard(title = "النسخ المحفوظة في Supabase Storage") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("الأصلية المحفوظة", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
            AsyncImage(
              model = frame.originalFrameUrl,
              contentDescription = "الأصلية",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.3f)),
            )
          }
          Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("المعالجة المعتمدة", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
            AsyncImage(
              model = frame.processedFrameUrl,
              contentDescription = "المعالجة",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.3f)),
            )
          }
        }
      }
    }

    // Step 3: Manual Controls (9-Slice, Thickness, Margins, Position, Opacity, Color Tint)
    SectionCard(title = "3) التحكم اليدوي في البرواز واللون") {
      ToggleRow(
        label = "تفعيل تقسيم الإطار الذكي (9-Slice Scaling)",
        checked = frame.nineSliceEnabled,
        onCheckedChange = { v -> onUpdateSmartFrame { it.copy(nineSliceEnabled = v) } },
      )
      LabeledSlider(
        label = "سماكة ومقياس البرواز",
        valueText = String.format(Locale.US, "%.2fx", frame.thicknessScale),
        value = frame.thicknessScale,
        range = 0.45f..2.2f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(thicknessScale = v) } },
      )
      LabeledSlider(
        label = "الشفافية",
        valueText = "${(frame.opacity * 100).toInt()}%",
        value = frame.opacity,
        range = 0.1f..1.0f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(opacity = v) } },
      )
      LabeledSlider(
        label = "الهامش الأفقي",
        valueText = "${frame.marginHorizontalDp.toInt()} dp",
        value = frame.marginHorizontalDp,
        range = 0f..24f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(marginHorizontalDp = v) } },
      )
      LabeledSlider(
        label = "الهامش العمودي",
        valueText = "${frame.marginVerticalDp.toInt()} dp",
        value = frame.marginVerticalDp,
        range = 0f..24f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(marginVerticalDp = v) } },
      )
      LabeledSlider(
        label = "التموضع الأفقي (X)",
        valueText = "${frame.offsetXDp.toInt()} dp",
        value = frame.offsetXDp,
        range = -24f..24f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(offsetXDp = v) } },
      )
      LabeledSlider(
        label = "التموضع العمودي (Y)",
        valueText = "${frame.offsetYDp.toInt()} dp",
        value = frame.offsetYDp,
        range = -24f..24f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(offsetYDp = v) } },
      )

      ToggleRow(
        label = "تطبيق لون بديل على البرواز (مع حفظ النقوش)",
        checked = frame.tintEnabled,
        onCheckedChange = { v -> onUpdateSmartFrame { it.copy(tintEnabled = v) } },
      )
      if (frame.tintEnabled) {
        HexColorPickerRow(
          label = "لون البرواز البديل",
          currentHex = frame.tintColorHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateSmartFrame { it.copy(tintColorHex = hex) } },
        )
      }
    }

    // Step 4: Approve Frame + Publish to All Users
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val canApproveNow = analysis != null && analysis.canApprove && !uiState.isBusy && !uiState.isUploadingAsset
      Row(
        modifier =
          Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(
              if (canApproveNow) {
                Brush.horizontalGradient(listOf(EmeraldFrameMid, CyanFrameStart))
              } else {
                Brush.horizontalGradient(listOf(GlassSurface, GlassSurface))
              },
            )
            .border(1.dp, if (canApproveNow) EmeraldFrameMid else GlassBorder, CircleShape)
            .clickable(enabled = canApproveNow, role = Role.Button, onClick = onApproveFrame)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("approve_smart_frame_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        if (uiState.isUploadingAsset) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
          Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (canApproveNow) Color.White else Color.White.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "اعتماد البرواز",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = if (canApproveNow) Color.White else Color.White.copy(alpha = 0.4f),
          )
        }
      }

      Row(
        modifier =
          Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
            .clickable(enabled = !uiState.isBusy && !uiState.isUploadingAsset, role = Role.Button, onClick = onPublishHeader)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("publish_frame_to_all_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
          text = "نشر للجميع",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = Color.White,
        )
      }
    }
  }
}
