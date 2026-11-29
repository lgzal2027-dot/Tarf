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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromoFeaturesModal(
  onDismiss: () -> Unit,
  onStartRegister: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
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
        Text(
          text = "المميزات الخاصة",
          style =
            MaterialTheme.typography.titleLarge.copy(
              fontSize = 20.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            ),
        )
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "إغلاق",
            tint = Color.White.copy(alpha = 0.75f),
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FeatureItemRow(
          icon = Icons.Filled.Verified,
          accent = CyanFrameStart,
          title = "شارة التوثيق الزرقاء",
          subtitle = "تميّز بعلامة التوثيق بجانب اسمك لزيادة الثقة والتفاعل.",
        )
        FeatureItemRow(
          icon = Icons.Filled.AutoAwesome,
          accent = PromoPurpleGlow,
          title = "إطارات نيون متوهجة",
          subtitle = "اختر لون الإطار المتوهج الخاص ببطاقتك لجذب الانتباه فوراً.",
        )
        FeatureItemRow(
          icon = Icons.Filled.FlashOn,
          accent = WarmAmber,
          title = "تثبيت في الصف الأول",
          subtitle = "ظهور فوري في أعلى شبكة المعلنين مع دعم جميع منصات التواصل.",
        )
      }

      Spacer(modifier = Modifier.height(20.dp))

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(50.dp)
            .shadow(
              elevation = 14.dp,
              shape = CircleShape,
              ambientColor = WarmOrange.copy(alpha = 0.6f),
              spotColor = WarmOrange.copy(alpha = 0.6f),
            )
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(WarmAmber, WarmOrange, VibrantPink)))
            .clickable(onClick = onStartRegister)
            .testTag("promo_to_register_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "سجّل إعلانك الآن",
          style =
            MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            ),
        )
      }
    }
  }
}

@Composable
private fun FeatureItemRow(
  icon: ImageVector,
  accent: Color,
  title: String,
  subtitle: String,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(GlassSurface)
        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
        .padding(14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(accent.copy(alpha = 0.18f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(22.dp),
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.7f),
      )
    }
  }
}
