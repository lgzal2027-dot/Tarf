package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.AdvertiserAd
import com.example.ui.ChatMessageItem
import com.example.ui.ChatThreadSummary
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.TarfIcons
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber

private val UnreadRed = Color(0xFFEF4444)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectChatModal(
  ad: AdvertiserAd,
  messages: List<ChatMessageItem>,
  isLoading: Boolean = false,
  isSending: Boolean = false,
  errorMessage: String? = null,
  isOwner: Boolean = false,
  threads: List<ChatThreadSummary> = emptyList(),
  selectedPartnerUid: String? = null,
  isPartnerBlocked: Boolean = false,
  isBlockedByPartner: Boolean = false,
  isActionBusy: Boolean = false,
  onSelectPartner: (String) -> Unit = {},
  onDeleteThread: () -> Unit = {},
  onToggleBlockPartner: () -> Unit = {},
  onClearError: () -> Unit = {},
  onSendMessage: (String, onSent: () -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var draftMessage by remember(ad.id, selectedPartnerUid) { mutableStateOf("") }
  var showDeleteConfirmDialog by remember(ad.id, selectedPartnerUid) { mutableStateOf(false) }
  var showBlockConfirmDialog by remember(ad.id, selectedPartnerUid) { mutableStateOf(false) }
  val listState = rememberLazyListState()

  val activeThread = threads.firstOrNull { it.partnerUid == selectedPartnerUid }
  val activePartnerName =
    activeThread?.partnerName?.takeIf { it.isNotBlank() }
      ?: if (!isOwner) ad.name else "العضو"

  val canSend =
    !isSending &&
      !isActionBusy &&
      !selectedPartnerUid.isNullOrBlank() &&
      !isPartnerBlocked &&
      !isBlockedByPartner

  LaunchedEffect(messages.size, selectedPartnerUid) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  val submitMessage = {
    val trimmed = draftMessage.trim()
    if (trimmed.isNotEmpty() && canSend) {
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
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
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

          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = ad.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                  ),
                modifier = Modifier.weight(1f, fill = false),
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
                text =
                  if (isOwner) {
                    "محادثات بطاقتك (${threads.size})"
                  } else {
                    "${ad.country} ${ad.countryFlag}"
                  },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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

      // Rounded circular member bubbles strip directly beneath the header
      if (threads.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
          modifier =
            Modifier
              .fillMaxWidth()
              .testTag("chat_members_row"),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
        ) {
          items(items = threads, key = { it.partnerUid }) { thread ->
            val isSelected = thread.partnerUid == selectedPartnerUid
            ChatMemberBubbleItem(
              thread = thread,
              isSelected = isSelected,
              onClick = { onSelectPartner(thread.partnerUid) },
            )
          }
        }
      }

      // Active conversation toolbar with Block / Unblock and Delete actions
      if (!selectedPartnerUid.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(GlassSurface)
              .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = activePartnerName,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                ),
            )
            if (isPartnerBlocked) {
              Text(
                text = "محظور",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = WarmAmber,
              )
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val blockColor = if (isPartnerBlocked) WarmAmber else UnreadRed
            Row(
              modifier =
                Modifier
                  .defaultMinSize(minHeight = 36.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(blockColor.copy(alpha = 0.16f))
                  .border(1.dp, blockColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                  .clickable(
                    enabled = !isActionBusy,
                    role = Role.Button,
                    onClick = { showBlockConfirmDialog = true },
                  )
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .testTag("chat_block_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = TarfIcons.Block,
                contentDescription = if (isPartnerBlocked) "إلغاء الحظر" else "حظر",
                tint = blockColor,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = if (isPartnerBlocked) "إلغاء الحظر" else "حظر",
                maxLines = 1,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = blockColor,
                  ),
              )
            }

            Row(
              modifier =
                Modifier
                  .defaultMinSize(minHeight = 36.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(UnreadRed.copy(alpha = 0.16f))
                  .border(1.dp, UnreadRed.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                  .clickable(
                    enabled = !isActionBusy,
                    role = Role.Button,
                    onClick = { showDeleteConfirmDialog = true },
                  )
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .testTag("chat_delete_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = TarfIcons.DeleteOutline,
                contentDescription = "حذف المحادثة",
                tint = UnreadRed,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "حذف",
                maxLines = 1,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = UnreadRed,
                  ),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Messages list (strictly isolated for active partner)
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
                text =
                  if (isOwner && selectedPartnerUid.isNullOrBlank()) {
                    "لا توجد محادثات واردة على بطاقتك بعد"
                  } else {
                    "لا توجد رسائل بعد — اكتب أول رسالة إلى $activePartnerName"
                  },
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

      if (isPartnerBlocked || isBlockedByPartner) {
        Spacer(modifier = Modifier.height(10.dp))
        StatusBanner(
          text =
            if (isPartnerBlocked) {
              "قمت بحظر $activePartnerName. اضغط على «إلغاء الحظر» لاستئناف المراسلة."
            } else {
              "لا يمكن إرسال رسائل جديدة في هذه المحادثة لوجود حظر."
            },
          isError = true,
          testTag = "chat_blocked_banner",
        )
      } else if (!errorMessage.isNullOrBlank()) {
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
          enabled = canSend,
          placeholder = {
            Text(
              text =
                when {
                  isOwner && selectedPartnerUid.isNullOrBlank() -> "اختر عضواً للرد عليه..."
                  isPartnerBlocked || isBlockedByPartner -> "المراسلة متوقفة بسبب الحظر"
                  else -> "اكتب رسالتك إلى $activePartnerName..."
                },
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
              disabledTextColor = Color.White.copy(alpha = 0.45f),
              focusedBorderColor = PromoPurpleGlow,
              unfocusedBorderColor = GlassBorder,
              disabledBorderColor = GlassBorder.copy(alpha = 0.5f),
              cursorColor = PromoPurpleGlow,
            ),
          modifier = Modifier.weight(1f).testTag("chat_message_input"),
        )

        Box(
          modifier =
            Modifier
              .size(48.dp)
              .alpha(if (canSend) 1f else 0.45f)
              .shadow(
                elevation = if (canSend) 10.dp else 0.dp,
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
              .clickable(enabled = canSend, onClick = submitMessage)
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

  if (showDeleteConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirmDialog = false },
      containerColor = MidnightBottom,
      titleContentColor = Color.White,
      textContentColor = Color.White.copy(alpha = 0.85f),
      title = {
        Text(
          text = "حذف المحادثة",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
        )
      },
      text = {
        Text(
          text = "هل تريد حذف جميع رسائل هذه المحادثة مع $activePartnerName نهائياً؟",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteConfirmDialog = false
            onDeleteThread()
          },
          colors = ButtonDefaults.textButtonColors(contentColor = UnreadRed),
          modifier = Modifier.testTag("confirm_delete_chat_button"),
        ) {
          Text("حذف", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showDeleteConfirmDialog = false },
          colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.8f)),
        ) {
          Text("إلغاء")
        }
      },
    )
  }

  if (showBlockConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showBlockConfirmDialog = false },
      containerColor = MidnightBottom,
      titleContentColor = Color.White,
      textContentColor = Color.White.copy(alpha = 0.85f),
      title = {
        Text(
          text = if (isPartnerBlocked) "إلغاء حظر العضو" else "حظر العضو",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
        )
      },
      text = {
        Text(
          text =
            if (isPartnerBlocked) {
              "هل تريد إلغاء حظر $activePartnerName والسماح له بمراسلتك مجدداً؟"
            } else {
              "هل تريد حظر $activePartnerName؟ لن يتمكن من إرسال رسائل جديدة إليك."
            },
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showBlockConfirmDialog = false
            onToggleBlockPartner()
          },
          colors =
            ButtonDefaults.textButtonColors(
              contentColor = if (isPartnerBlocked) WarmAmber else UnreadRed,
            ),
          modifier = Modifier.testTag("confirm_block_chat_button"),
        ) {
          Text(
            text = if (isPartnerBlocked) "إلغاء الحظر" else "حظر",
            fontWeight = FontWeight.Bold,
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showBlockConfirmDialog = false },
          colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.8f)),
        ) {
          Text("إلغاء")
        }
      },
    )
  }
}

@Composable
private fun ChatMemberBubbleItem(
  thread: ChatThreadSummary,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val initial = thread.partnerName.trim().firstOrNull()?.uppercaseChar()?.toString()
  val hasUnread = thread.unreadCount > 0 && !thread.isBlockedByMe
  val badgeCount = if (hasUnread) thread.unreadCount else thread.totalMessagesCount
  val badgeColor = if (hasUnread) UnreadRed else Color(0xFF4C1D95)

  Column(
    modifier =
      Modifier
        .widthIn(min = 66.dp, max = 82.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(
          if (isSelected) PromoPurpleGlow.copy(alpha = 0.16f) else Color.Transparent,
        )
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 4.dp, vertical = 4.dp)
        .testTag("chat_member_bubble_${thread.partnerUid}"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      contentAlignment = Alignment.Center,
    ) {
      val ringBrush =
        if (isSelected) {
          Brush.linearGradient(colors = listOf(PromoPurpleGlow, VibrantPink, CyanFrameStart))
        } else {
          Brush.linearGradient(colors = listOf(GlassBorder, GlassBorder))
        }

      Box(
        modifier =
          Modifier
            .size(48.dp)
            .alpha(if (thread.isBlockedByMe) 0.55f else 1f)
            .clip(CircleShape)
            .background(
              Brush.linearGradient(
                colors = listOf(Color(0xFF2B2252), Color(0xFF1A2242)),
              ),
            )
            .border(
              width = if (isSelected) 2.2.dp else 1.2.dp,
              brush = ringBrush,
              shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
      ) {
        if (!thread.partnerPhotoUrl.isNullOrBlank()) {
          AsyncImage(
            model = thread.partnerPhotoUrl,
            contentDescription = thread.partnerName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp),
          )
        } else if (!initial.isNullOrBlank()) {
          Text(
            text = initial,
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              ),
          )
        } else {
          Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp),
          )
        }
      }

      if (badgeCount > 0) {
        val badgeText = if (badgeCount > 99) "99+" else badgeCount.toString()
        Box(
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .offset(x = 3.dp, y = (-3).dp)
              .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
              .clip(CircleShape)
              .background(badgeColor)
              .border(1.2.dp, Color.White, CircleShape)
              .padding(horizontal = 4.dp)
              .testTag("chat_member_badge_${thread.partnerUid}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = badgeText,
            maxLines = 1,
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              ),
          )
        }
      }

      if (thread.isBlockedByMe) {
        Box(
          modifier =
            Modifier
              .align(Alignment.BottomEnd)
              .size(16.dp)
              .clip(CircleShape)
              .background(UnreadRed)
              .border(1.dp, Color.White, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = TarfIcons.Block,
            contentDescription = "عضو محظور",
            tint = Color.White,
            modifier = Modifier.size(10.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(4.dp))

    Text(
      text = thread.partnerName.ifBlank { "عضو" },
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontSize = 11.sp,
          fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
          color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
        ),
    )
  }
}
