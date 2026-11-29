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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.AdvertiserAd
import com.example.ui.ChatMessageItem
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectChatModal(
  ad: AdvertiserAd,
  messages: List<ChatMessageItem>,
  isLoading: Boolean = false,
  isSending: Boolean = false,
  errorMessage: String? = null,
  onClearError: () -> Unit = {},
  onSendMessage: (String, onSent: () -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var draftMessage by remember(ad.id) { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  val submitMessage = {
    val trimmed = draftMessage.trim()
    if (trimmed.isNotEmpty() && !isSending) {
      onSendMessage(trimmed) {
        draftMessage = ""
      }
    }
  }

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
          .imePadding()
          .padding(horizontal = 18.dp)
          .padding(bottom = 18.dp)
          .testTag("direct_chat_modal"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier =
              Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(1.5.dp, PromoPurpleGlow, CircleShape),
          ) {
            AdvertiserAvatarPlaceholder(
              name = ad.name,
              glowTheme = ad.glowTheme,
              compact = true,
              modifier = Modifier.size(48.dp),
            )
            if (!ad.customPhotoUri.isNullOrBlank()) {
              AsyncImage(
                model = ad.customPhotoUri,
                contentDescription = "صورة ${ad.name}",
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier.size(48.dp),
              )
            }
          }

          Spacer(modifier = Modifier.width(12.dp))

          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = ad.name,
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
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
                modifier = Modifier.size(12.dp),
              )
              Spacer(modifier = Modifier.width(3.dp))
              Text(
                text = "${ad.country} ${ad.countryFlag}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
              )
            }
          }
        }

        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_direct_chat_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "إغلاق الدردشة",
            tint = Color.White.copy(alpha = 0.8f),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      LazyColumn(
        state = listState,
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp, max = 260.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(GlassSurface)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (isLoading && messages.isEmpty()) {
          item(key = "loading_chat_hint") {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 44.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(
                color = PromoPurpleGlow,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(26.dp),
              )
            }
          }
        } else if (messages.isEmpty()) {
          item(key = "empty_chat_hint") {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 44.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "لا توجد رسائل بعد — اكتب أول رسالة إلى ${ad.name}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
              )
            }
          }
        }
        items(items = messages, key = { it.id }) { msg ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (msg.isFromUser) Arrangement.End else Arrangement.Start,
          ) {
            Box(
              modifier =
                Modifier
                  .clip(
                    RoundedCornerShape(
                      topStart = 14.dp,
                      topEnd = 14.dp,
                      bottomStart = if (msg.isFromUser) 14.dp else 4.dp,
                      bottomEnd = if (msg.isFromUser) 4.dp else 14.dp,
                    ),
                  )
                  .background(
                    if (msg.isFromUser) {
                      Brush.horizontalGradient(
                        colors = listOf(Color(0xFF9333EA), Color(0xFFC026D3), VibrantPink),
                      )
                    } else {
                      Brush.horizontalGradient(
                        colors = listOf(Color(0xFF1E2540), Color(0xFF252D4D)),
                      )
                    },
                  )
                  .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
              Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
              )
            }
          }
        }
      }

      if (!errorMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        StatusBanner(
          text = errorMessage,
          isError = true,
          testTag = "chat_error_banner",
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = draftMessage,
          onValueChange = {
            draftMessage = it
            if (errorMessage != null) onClearError()
          },
          enabled = !isSending,
          placeholder = {
            Text(
              text = "اكتب رسالتك إلى ${ad.name}...",
              color = Color.White.copy(alpha = 0.45f),
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { submitMessage() }),
          shape = RoundedCornerShape(24.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedBorderColor = PromoPurpleGlow,
              unfocusedBorderColor = GlassBorder,
              cursorColor = PromoPurpleGlow,
            ),
          modifier = Modifier.weight(1f).testTag("chat_message_input"),
        )

        Box(
          modifier =
            Modifier
              .size(48.dp)
              .shadow(
                elevation = 10.dp,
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
              .clickable(enabled = !isSending, onClick = submitMessage)
              .testTag("send_chat_message_button"),
          contentAlignment = Alignment.Center,
        ) {
          if (isSending) {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier.size(20.dp),
            )
          } else {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = "إرسال الرسالة",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}
