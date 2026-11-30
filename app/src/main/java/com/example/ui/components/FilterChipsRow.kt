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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainUiState
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.PurpleFrameStart
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmOrange

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterChipsRow(
  totalCount: Int,
  filteredCount: Int,
  favoritesCount: Int,
  availableCountries: List<Pair<String, String>>,
  selectedFilter: String?,
  searchQuery: String,
  lastUpdatedLabel: String,
  onRegisterClick: () -> Unit,
  onSelectFilter: (String?) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onClearAllFilters: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isSearchFilterSheetOpen by rememberSaveable { mutableStateOf(false) }

  val isCountrySelected =
    selectedFilter != null && selectedFilter != MainUiState.FILTER_FAVORITES
  val isFavoritesSelected = selectedFilter == MainUiState.FILTER_FAVORITES
  val trimmedQuery = searchQuery.trim()
  val isSearchOrCountryActive = isCountrySelected || trimmedQuery.isNotEmpty()
  val selectedCountryFlag =
    availableCountries.firstOrNull { it.first == selectedFilter }?.second.orEmpty()

  val searchFilterLabel =
    when {
      isCountrySelected && trimmedQuery.isNotEmpty() ->
        "$selectedCountryFlag $selectedFilter • $trimmedQuery".trim()
      trimmedQuery.isNotEmpty() -> trimmedQuery
      isCountrySelected -> "$selectedCountryFlag $selectedFilter".trim()
      else -> "بحث وفلترة"
    }

  val registerBrush =
    Brush.horizontalGradient(
      colors = listOf(WarmAmber, WarmOrange, VibrantPink),
    )

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // 1. Register button (warm glowing gradient pill)
      Box(
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .shadow(
              elevation = 14.dp,
              shape = CircleShape,
              ambientColor = WarmOrange.copy(alpha = 0.65f),
              spotColor = WarmOrange.copy(alpha = 0.65f),
            )
            .clip(CircleShape)
            .background(registerBrush)
            .clickable(role = Role.Button, onClick = onRegisterClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("register_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "+ إنشاء بطاقة تعارف",
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          style =
            MaterialTheme.typography.labelLarge.copy(
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            ),
        )
      }

      // 2. Interactive Search & Filter glass capsule
      Row(
        modifier =
          Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(CircleShape)
            .background(
              if (isSearchOrCountryActive) CyanFrameStart.copy(alpha = 0.14f) else GlassSurface,
            )
            .border(
              width = if (isSearchOrCountryActive) 1.25.dp else 1.dp,
              color = if (isSearchOrCountryActive) CyanFrameStart else GlassBorder,
              shape = CircleShape,
            )
            .clickable(role = Role.Button) { isSearchFilterSheetOpen = true }
            .padding(start = 12.dp, end = if (isSearchOrCountryActive) 6.dp else 12.dp, top = 8.dp, bottom = 8.dp)
            .testTag("search_filter_button"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Filled.Search,
          contentDescription = "بحث وفلترة",
          tint = if (isSearchOrCountryActive) CyanFrameStart else Color.White.copy(alpha = 0.78f),
          modifier = Modifier.size(17.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = searchFilterLabel,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          style =
            MaterialTheme.typography.labelLarge.copy(
              fontSize = 12.5.sp,
              fontWeight = if (isSearchOrCountryActive) FontWeight.Bold else FontWeight.Medium,
              color = if (isSearchOrCountryActive) Color.White else Color.White.copy(alpha = 0.78f),
            ),
          modifier = Modifier.weight(1f),
        )
        if (isSearchOrCountryActive) {
          Spacer(modifier = Modifier.width(4.dp))
          Box(
            modifier =
              Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(role = Role.Button) {
                  if (trimmedQuery.isNotEmpty()) onSearchQueryChange("")
                  if (isCountrySelected) onSelectFilter(null)
                }
                .testTag("clear_search_filter_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "مسح البحث والفلتر",
              tint = Color.White,
              modifier = Modifier.size(14.dp),
            )
          }
        } else {
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(15.dp),
          )
        }
      }

      // 3. Favorites compact pill
      FilterPillChip(
        label = if (favoritesCount > 0) "المفضلة ($favoritesCount)" else "المفضلة",
        selected = isFavoritesSelected,
        onClick = { onSelectFilter(MainUiState.FILTER_FAVORITES) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = if (isFavoritesSelected) Color.White else VibrantPink,
            modifier = Modifier.size(14.dp),
          )
        },
        accentBrush = Brush.horizontalGradient(listOf(VibrantPink, PromoPurpleGlow)),
        testTag = "filter_chip_favorites",
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "المعلنون المتاحون: $filteredCount",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.65f),
          ),
      )

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Schedule,
          contentDescription = null,
          tint = CyanFrameStart.copy(alpha = 0.85f),
          modifier = Modifier.size(12.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "آخر تحديث: $lastUpdatedLabel",
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontSize = 11.5.sp,
              color = CyanFrameStart.copy(alpha = 0.85f),
            ),
          modifier = Modifier.testTag("last_updated_label"),
        )
      }
    }
  }

  if (isSearchFilterSheetOpen) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fieldColors =
      OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = CyanFrameStart,
        unfocusedBorderColor = GlassBorder,
        focusedLabelColor = CyanFrameStart,
        unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
        cursorColor = CyanFrameStart,
      )

    ModalBottomSheet(
      onDismissRequest = { isSearchFilterSheetOpen = false },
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
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .testTag("search_filter_sheet"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Tune,
              contentDescription = null,
              tint = CyanFrameStart,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "البحث والفلترة",
              style =
                MaterialTheme.typography.titleLarge.copy(
                  fontSize = 18.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
            )
          }
          IconButton(
            onClick = { isSearchFilterSheetOpen = false },
            modifier = Modifier.testTag("close_search_filter_sheet"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق",
              tint = Color.White.copy(alpha = 0.78f),
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          label = { Text("ابحث بالاسم أو الدولة") },
          placeholder = {
            Text(
              text = "مثال: أحمد، السعودية...",
              color = Color.White.copy(alpha = 0.45f),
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
            if (searchQuery.isNotEmpty()) {
              {
                IconButton(
                  onClick = { onSearchQueryChange("") },
                  modifier = Modifier.testTag("clear_search_input_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "مسح النص",
                    tint = Color.White.copy(alpha = 0.75f),
                  )
                }
              }
            } else {
              null
            },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors = fieldColors,
          modifier = Modifier.fillMaxWidth().testTag("search_query_input"),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
          text = "تصفية حسب الدولة",
          style =
            MaterialTheme.typography.labelLarge.copy(
              fontWeight = FontWeight.Bold,
              color = Color.White.copy(alpha = 0.9f),
            ),
        )

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterPillChip(
            label = "الكل ($totalCount)",
            selected = selectedFilter == null,
            onClick = { onSelectFilter(null) },
            testTag = "filter_chip_all",
          )

          availableCountries.forEach { (country, flag) ->
            FilterPillChip(
              label = "$flag $country",
              selected = selectedFilter == country,
              onClick = { onSelectFilter(country) },
              testTag = "filter_chip_$country",
            )
          }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier
                .weight(1.3f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
                .clickable(role = Role.Button) { isSearchFilterSheetOpen = false }
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("apply_search_filter_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "عرض النتائج ($filteredCount)",
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                ),
            )
          }

          Box(
            modifier =
              Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(GlassSurface)
                .border(1.dp, GlassBorder, CircleShape)
                .clickable(role = Role.Button, onClick = onClearAllFilters)
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .testTag("clear_all_filters_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "مسح الفلاتر",
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.Bold,
                  color = Color.White.copy(alpha = 0.88f),
                ),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FilterPillChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  leadingIcon: (@Composable () -> Unit)? = null,
  accentBrush: Brush = Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)),
) {
  val bgModifier =
    if (selected) {
      Modifier.background(accentBrush)
    } else {
      Modifier.background(GlassSurface)
    }

  Row(
    modifier =
      Modifier
        .minimumInteractiveComponentSize()
        .heightIn(min = 42.dp)
        .clip(CircleShape)
        .then(bgModifier)
        .border(
          width = 1.dp,
          color = if (selected) PurpleFrameStart.copy(alpha = 0.9f) else GlassBorder,
          shape = CircleShape,
        )
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    if (leadingIcon != null) {
      leadingIcon()
      Spacer(modifier = Modifier.width(5.dp))
    }
    Text(
      text = label,
      maxLines = 1,
      softWrap = false,
      style =
        MaterialTheme.typography.labelLarge.copy(
          fontSize = 12.5.sp,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
        ),
    )
  }
}
