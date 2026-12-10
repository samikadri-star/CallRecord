package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.audio.PlaybackState
import com.example.data.CallRecordingEntity
import com.example.ui.RecordingFilter
import com.example.ui.components.RecordingCard
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.WhitePure

@Composable
fun RecordingsScreen(
  recordings: List<CallRecordingEntity>,
  searchQuery: String,
  selectedFilter: RecordingFilter,
  playbackState: PlaybackState,
  onSearchQueryChanged: (String) -> Unit,
  onFilterSelected: (RecordingFilter) -> Unit,
  onPlayPause: (CallRecordingEntity) -> Unit,
  onSeekTo: (Long) -> Unit,
  onShare: (CallRecordingEntity) -> Unit,
  onToggleFavorite: (CallRecordingEntity) -> Unit,
  onToggleProtected: (CallRecordingEntity) -> Unit,
  onRename: (CallRecordingEntity, String) -> Unit,
  onDelete: (CallRecordingEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().padding(horizontal = 16.dp),
    ) {
      Spacer(modifier = Modifier.height(12.dp))

      Text(
        text = "مكتبة التسجيلات (MP3)",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChanged,
        placeholder = { Text("ابحث بالاسم أو رقم الهاتف...") },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = "بحث",
            tint = OceanBlue,
          )
        },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { onSearchQueryChanged("") },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector = Icons.Filled.Clear,
                contentDescription = "مسح البحث",
              )
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = OceanBlue,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
          ),
        modifier = Modifier.fillMaxWidth().testTag("recordings_search_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        RecordingFilter.entries.forEach { filter ->
          val selected = filter == selectedFilter
          FilterChip(
            selected = selected,
            onClick = { onFilterSelected(filter) },
            label = { Text(filter.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = CobaltBlue,
                selectedLabelColor = WhitePure,
              ),
            modifier = Modifier.testTag("filter_chip_${filter.name}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      if (recordings.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(32.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AudioFile,
              contentDescription = null,
              tint = SkyBlue,
              modifier = Modifier.size(56.dp),
            )
            Text(
              text =
                if (searchQuery.isNotBlank() || selectedFilter != RecordingFilter.ALL) {
                  "لا توجد تسجيلات مطابقة"
                } else {
                  "سجل المكالمات فارغ"
                },
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "ستظهر هنا جميع المكالمات المسجلة بصيغة MP3 مع إمكانية الاستماع والمشاركة والحماية.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(recordings, key = { it.id }) { recording ->
            RecordingCard(
              recording = recording,
              playbackState = playbackState,
              onPlayPause = { onPlayPause(recording) },
              onSeekTo = onSeekTo,
              onShare = { onShare(recording) },
              onToggleFavorite = { onToggleFavorite(recording) },
              onToggleProtected = { onToggleProtected(recording) },
              onRename = { newTitle -> onRename(recording, newTitle) },
              onDelete = { onDelete(recording) },
            )
          }
        }
      }
    }
  }
}
