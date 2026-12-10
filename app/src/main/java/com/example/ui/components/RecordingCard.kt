package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.PlaybackState
import com.example.data.CallDirection
import com.example.data.CallRecordingEntity
import com.example.ui.theme.AmberStar
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.WhitePure
import com.example.ui.util.FormattingUtils

@Composable
fun RecordingCard(
  recording: CallRecordingEntity,
  playbackState: PlaybackState,
  onPlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onShare: () -> Unit,
  onToggleFavorite: () -> Unit,
  onToggleProtected: () -> Unit,
  onRename: (String) -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isCurrent = playbackState.activeRecordingId == recording.id
  val isPlaying = isCurrent && playbackState.isPlaying
  val direction = CallDirection.fromStorage(recording.callType)

  var showDeleteConfirm by remember { mutableStateOf(false) }
  var showRenameDialog by remember { mutableStateOf(false) }

  Card(
    modifier = modifier.fillMaxWidth().testTag("recording_card_${recording.id}"),
    shape = RoundedCornerShape(22.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
      ),
    border =
      BorderStroke(
        width = if (isCurrent) 1.5.dp else 1.dp,
        color =
          if (isCurrent) OceanBlue
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (isCurrent) 4.dp else 1.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        // Direction gradient badge
        Box(
          modifier =
            Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(
                Brush.linearGradient(
                  colors =
                    when (direction) {
                      CallDirection.INCOMING -> listOf(CobaltBlue, OceanBlue)
                      CallDirection.OUTGOING -> listOf(RoyalBlue, SkyBlue)
                      CallDirection.MANUAL -> listOf(OceanBlue, SkyBlue)
                    }
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector =
              when (direction) {
                CallDirection.INCOMING -> Icons.AutoMirrored.Filled.CallReceived
                CallDirection.OUTGOING -> Icons.AutoMirrored.Filled.CallMade
                CallDirection.MANUAL -> Icons.Filled.Mic
              },
            contentDescription = direction.arabicLabel,
            tint = WhitePure,
            modifier = Modifier.size(22.dp),
          )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = recording.title,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (recording.isProtected) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "محمي بكلمة مرور",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp),
                  )
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = "محمي",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(3.dp))

          Text(
            text = "${direction.arabicLabel} • ${FormattingUtils.formatDateTime(recording.createdAtMillis)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          Spacer(modifier = Modifier.height(6.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            InfoChip(text = "MP3 • ${recording.bitrateKbps}k")
            InfoChip(text = FormattingUtils.formatDuration(recording.durationMs))
            InfoChip(text = FormattingUtils.formatFileSize(recording.fileSizeBytes))
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Play/Pause button
        Surface(
          onClick = onPlayPause,
          shape = CircleShape,
          color = if (isPlaying) CobaltBlue else MaterialTheme.colorScheme.primaryContainer,
          modifier =
            Modifier
              .size(48.dp)
              .testTag("play_button_${recording.id}"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
              contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل التسجيل",
              tint = if (isPlaying) WhitePure else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(26.dp),
            )
          }
        }
      }

      // Active playback scrubber
      AnimatedVisibility(visible = isCurrent) {
        val totalMs = playbackState.durationMs.coerceAtLeast(recording.durationMs).coerceAtLeast(1L)
        Column(modifier = Modifier.padding(top = 12.dp)) {
          Slider(
            value = playbackState.positionMs.toFloat().coerceIn(0f, totalMs.toFloat()),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..totalMs.toFloat(),
            colors =
              SliderDefaults.colors(
                thumbColor = OceanBlue,
                activeTrackColor = OceanBlue,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
              ),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = FormattingUtils.formatDuration(playbackState.positionMs),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = FormattingUtils.formatDuration(totalMs),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Action bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onShare,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("share_button_${recording.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Share,
            contentDescription = "مشاركة التسجيل",
            tint = OceanBlue,
          )
        }

        IconButton(
          onClick = onToggleFavorite,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("favorite_button_${recording.id}"),
        ) {
          Icon(
            imageVector = if (recording.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = if (recording.isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
            tint = if (recording.isFavorite) AmberStar else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = onToggleProtected,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("protect_button_${recording.id}"),
        ) {
          Icon(
            imageVector = if (recording.isProtected) Icons.Filled.Lock else Icons.Filled.LockOpen,
            contentDescription =
              if (recording.isProtected) "إزالة الحماية" else "حماية بكلمة مرور",
            tint =
              if (recording.isProtected) CobaltBlue else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = { showRenameDialog = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("rename_button_${recording.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "تعديل الاسم",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = { showDeleteConfirm = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_button_${recording.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "حذف التسجيل",
            tint = CoralAlert,
          )
        }
      }
    }
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text("حذف التسجيل", style = MaterialTheme.typography.titleLarge) },
      text = {
        Text(
          text = "هل أنت متأكد من حذف \"${recording.title}\" نهائياً؟",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDelete()
          },
          colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
        ) {
          Text("حذف")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("إلغاء")
        }
      },
    )
  }

  if (showRenameDialog) {
    var draftName by remember(recording.title) { mutableStateOf(recording.title) }
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      title = { Text("تعديل اسم التسجيل", style = MaterialTheme.typography.titleLarge) },
      text = {
        OutlinedTextField(
          value = draftName,
          onValueChange = { draftName = it },
          label = { Text("الاسم") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showRenameDialog = false
            onRename(draftName)
          },
          enabled = draftName.isNotBlank(),
        ) {
          Text("حفظ")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRenameDialog = false }) {
          Text("إلغاء")
        }
      },
    )
  }
}

@Composable
private fun InfoChip(text: String) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(8.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSecondaryContainer,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
    )
  }
}
