package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GlassBorder

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TickerBar(
  message: String =
    "تنبيه: عروض خاصة وحصرية لفترة محدودة... انشر حسابك الآن وابدأ بالتعارف   •   توثيق فوري للحسابات المميزة   •   تواصل مباشر وسريع عبر جميع المنصات",
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(12.dp)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Color.White.copy(alpha = 0.05f))
        .border(width = 1.dp, color = GlassBorder, shape = shape)
        .padding(horizontal = 12.dp, vertical = 9.dp)
        .testTag("ticker_bar"),
    contentAlignment = Alignment.CenterStart,
  ) {
    Text(
      text = message,
      maxLines = 1,
      style =
        MaterialTheme.typography.bodyMedium.copy(
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          color = Color.White.copy(alpha = 0.9f),
        ),
      modifier =
        Modifier
          .fillMaxWidth()
          .basicMarquee(
            iterations = Int.MAX_VALUE,
            velocity = 38.dp,
          ),
    )
  }
}
