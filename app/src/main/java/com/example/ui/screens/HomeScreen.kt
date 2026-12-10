package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.PlaybackState
import com.example.data.AppSettings
import com.example.data.CallRecordingEntity
import com.example.service.LiveRecordingStatus
import com.example.ui.components.RecordingCard
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.WhitePure
import com.example.ui.util.FormattingUtils

@Composable
fun HomeScreen(
  settings: AppSettings,
  recordings: List<CallRecordingEntity>,
  liveRecording: LiveRecordingStatus,
  playbackState: PlaybackState,
  permissionsGranted: Boolean,
  isIgnoringBatteryOptimizations: Boolean,
  onRequestPermissions: () -> Unit,
  onOpenBatterySettings: () -> Unit,
  onToggleAutoRecord: (Boolean) -> Unit,
  onStartOrStopManualRecording: () -> Unit,
  onLockAppNow: () -> Unit,
  onOpenAdvancedSettings: () -> Unit,
  onOpenAllRecordings: () -> Unit,
  onPlayPause: (CallRecordingEntity) -> Unit,
  onSeekTo: (Long) -> Unit,
  onShare: (CallRecordingEntity) -> Unit,
  onToggleFavorite: (CallRecordingEntity) -> Unit,
  onToggleProtected: (CallRecordingEntity) -> Unit,
  onRename: (CallRecordingEntity, String) -> Unit,
  onDelete: (CallRecordingEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalDurationMs = recordings.sumOf { it.durationMs }
  val protectedCount = recordings.count { it.isProtected }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Welcome Hero Card with generated blue soundwave artwork
      item {
        WelcomeHeroBanner(
          isPinLockEnabled = settings.isPinLockEnabled,
          onLockNow = onLockAppNow,
          onOpenAdvancedSettings = onOpenAdvancedSettings,
        )
      }

      // 2. Permissions prompt card when needed
      if (!permissionsGranted) {
        item {
          PermissionPromptCard(onRequestPermissions = onRequestPermissions)
        }
      } else if (settings.autoRecordEnabled && !isIgnoringBatteryOptimizations) {
        item {
          BatteryOptimizationPromptCard(onOpenBatterySettings = onOpenBatterySettings)
        }
      }

      // 3. Automatic Call Recording Status Card
      item {
        AutoRecordStatusCard(
          autoRecordEnabled = settings.autoRecordEnabled,
          isMonitoringActive = liveRecording.isMonitoringActive,
          bitrateKbps = settings.audioQuality.bitrateKbps,
          onToggle = onToggleAutoRecord,
        )
      }

      // 4. Live MP3 Recorder Card (for instant testing & voice memos)
      item {
        QuickMp3RecorderCard(
          liveRecording = liveRecording,
          permissionsGranted = permissionsGranted,
          onRequestPermissions = onRequestPermissions,
          onToggleRecord = onStartOrStopManualRecording,
        )
      }

      // 5. Quick Stats Row
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StatBlueCard(
            title = "إجمالي التسجيلات",
            value = recordings.size.toString(),
            icon = Icons.Filled.AudioFile,
            modifier = Modifier.weight(1f),
          )
          StatBlueCard(
            title = "المدة المسجلة",
            value = FormattingUtils.formatDuration(totalDurationMs),
            icon = Icons.Filled.GraphicEq,
            modifier = Modifier.weight(1f),
          )
          StatBlueCard(
            title = "ملفات محمية",
            value = protectedCount.toString(),
            icon = Icons.Filled.VerifiedUser,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // 6. Recent Recordings Header & Items
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "أحدث التسجيلات",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (recordings.isNotEmpty()) {
            TextButton(onClick = onOpenAllRecordings) {
              Text("عرض الكل")
            }
          }
        }
      }

      if (recordings.isEmpty()) {
        item {
          EmptyHomeRecordingsCard()
        }
      } else {
        items(recordings.take(3), key = { it.id }) { recording ->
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

      // 7. Required Developer Credit Footer on Home Screen
      item {
        DeveloperCreditBanner()
      }
    }
  }
}

@Composable
private fun WelcomeHeroBanner(
  isPinLockEnabled: Boolean,
  onLockNow: () -> Unit,
  onOpenAdvancedSettings: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(26.dp),
    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Image(
        painter = painterResource(id = R.drawable.img_welcome_banner_1796914383949),
        contentDescription = "خلفية موجات صوتية زرقاء",
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
      )
      Box(
        modifier =
          Modifier
            .matchParentSize()
            .background(
              Brush.linearGradient(
                colors =
                  listOf(
                    DeepNavy.copy(alpha = 0.88f),
                    MidnightBlue.copy(alpha = 0.78f),
                    CobaltBlue.copy(alpha = 0.68f),
                  )
              )
            )
      )

      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            color = SkyBlue.copy(alpha = 0.22f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, LuminousCyan.copy(alpha = 0.45f)),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.PhoneInTalk,
                contentDescription = null,
                tint = LuminousCyan,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "MP3 عالي الجودة",
                style = MaterialTheme.typography.labelMedium,
                color = WhitePure,
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
              onClick = onOpenAdvancedSettings,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(WhitePure.copy(alpha = 0.14f))
                  .testTag("home_advanced_settings_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = "الإعدادات المتقدمة",
                tint = WhitePure,
              )
            }

            if (isPinLockEnabled) {
              IconButton(
                onClick = onLockNow,
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(WhitePure.copy(alpha = 0.14f))
                    .testTag("home_lock_now_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Lock,
                  contentDescription = "قفل التطبيق الآن",
                  tint = WhitePure,
                )
              }
            }
          }
        }

        Text(
          text = stringResource(R.string.welcome_title),
          style = MaterialTheme.typography.headlineMedium,
          color = WhitePure,
        )

        Text(
          text = stringResource(R.string.welcome_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = WhitePure.copy(alpha = 0.9f),
        )
      }
    }
  }
}

@Composable
private fun PermissionPromptCard(onRequestPermissions: () -> Unit) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Security,
        contentDescription = "صلاحيات التسجيل",
        tint = RoyalBlue,
        modifier = Modifier.size(30.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "تفعيل صلاحيات التسجيل التلقائي",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "يحتاج التطبيق إذن الميكروفون وحالة الهاتف لتسجيل المكالمات تلقائياً.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
        )
      }
      Button(
        onClick = onRequestPermissions,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("grant_permissions_button"),
      ) {
        Text("تفعيل")
      }
    }
  }
}

@Composable
private fun BatteryOptimizationPromptCard(onOpenBatterySettings: () -> Unit) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Tune,
        contentDescription = "تحسين العمل بالخلفية",
        tint = CobaltBlue,
        modifier = Modifier.size(28.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "ضمان التسجيل في الخلفية",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "لضمان عدم إيقاف النظام للتسجيل التلقائي، استثنِ التطبيق من تحسين البطارية.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Button(
        onClick = onOpenBatterySettings,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("home_battery_settings_button"),
      ) {
        Text("تفعيل")
      }
    }
  }
}

@Composable
private fun AutoRecordStatusCard(
  autoRecordEnabled: Boolean,
  isMonitoringActive: Boolean,
  bitrateKbps: Int,
  onToggle: (Boolean) -> Unit,
) {
  val statusBg by
    animateColorAsState(
      targetValue =
        if (autoRecordEnabled) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.surfaceVariant,
      label = "autoRecordBg",
    )

  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = statusBg),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (autoRecordEnabled) OceanBlue.copy(alpha = 0.65f)
          else MaterialTheme.colorScheme.outline,
      ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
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
              .size(44.dp)
              .clip(CircleShape)
              .background(
                if (autoRecordEnabled) Brush.linearGradient(listOf(CobaltBlue, SkyBlue))
                else Brush.linearGradient(listOf(Color.Gray, Color.LightGray))
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.PhoneInTalk,
            contentDescription = null,
            tint = WhitePure,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text =
              if (autoRecordEnabled) "التسجيل التلقائي مفعّل"
              else "التسجيل التلقائي متوقف",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              if (autoRecordEnabled && isMonitoringActive) {
                "خدمة الخلفية نشطة • MP3 ($bitrateKbps kbps)"
              } else {
                "الحفظ التلقائي بصيغة MP3 • $bitrateKbps kbps"
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Switch(
        checked = autoRecordEnabled,
        onCheckedChange = onToggle,
        colors =
          SwitchDefaults.colors(
            checkedThumbColor = WhitePure,
            checkedTrackColor = OceanBlue,
          ),
        modifier = Modifier.testTag("home_auto_record_switch"),
      )
    }
  }
}

@Composable
private fun QuickMp3RecorderCard(
  liveRecording: LiveRecordingStatus,
  permissionsGranted: Boolean,
  onRequestPermissions: () -> Unit,
  onToggleRecord: () -> Unit,
) {
  val isRecording = liveRecording.isRecording
  val animatedAmp by
    animateFloatAsState(
      targetValue = if (isRecording) liveRecording.amplitude else 0.08f,
      animationSpec = tween(durationMillis = 110),
      label = "amp",
    )

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border =
      BorderStroke(
        width = if (isRecording) 1.5.dp else 1.dp,
        color = if (isRecording) CoralAlert.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
      ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = if (isRecording) "جاري التسجيل بصيغة MP3..." else "تسجيل صوتي فوري (MP3)",
            style = MaterialTheme.typography.titleMedium,
            color = if (isRecording) CoralAlert else MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              if (isRecording) liveRecording.title
              else "اختبر جودة التسجيل الصوتي MP3 واحفظه فوراً",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (isRecording) {
          Surface(
            color = CoralAlert.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
          ) {
            Text(
              text = FormattingUtils.formatDuration(liveRecording.elapsedMs),
              style = MaterialTheme.typography.labelLarge,
              color = CoralAlert,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      // Live Blue Waveform Canvas
      Canvas(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
      ) {
        val barCount = 28
        val spacing = size.width / (barCount * 2f + 1f)
        val barWidth = spacing
        for (i in 0 until barCount) {
          val waveFactor =
            if (isRecording) {
              val centerBias = 1f - kotlin.math.abs((i - barCount / 2f) / (barCount / 2f)) * 0.55f
              val ripple = kotlin.math.sin((i * 0.65f + liveRecording.elapsedMs / 120f)).toFloat()
              (0.22f + animatedAmp * 0.78f * centerBias + ripple * 0.12f).coerceIn(0.15f, 0.95f)
            } else {
              0.2f + (i % 4) * 0.06f
            }
          val barHeight = size.height * waveFactor
          val x = spacing + i * (barWidth + spacing)
          val y = (size.height - barHeight) / 2f
          drawRoundRect(
            color = if (isRecording) OceanBlue else SkyBlue.copy(alpha = 0.55f),
            topLeft = Offset(x, y),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
          )
        }
      }

      Button(
        onClick = {
          if (!permissionsGranted && !isRecording) {
            onRequestPermissions()
          } else {
            onToggleRecord()
          }
        },
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (isRecording) CoralAlert else CobaltBlue,
            contentColor = WhitePure,
          ),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("quick_record_button"),
      ) {
        Icon(
          imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (isRecording) "إيقاف وحفظ بصيغة MP3" else "بدء تسجيل مباشر",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun StatBlueCard(
  title: String,
  value: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = OceanBlue,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun EmptyHomeRecordingsCard() {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.GraphicEq,
        contentDescription = null,
        tint = SkyBlue,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text = "لا توجد تسجيلات بعد",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "سيتم تسجيل مكالماتك تلقائياً بصيغة MP3، أو يمكنك بدء تسجيل مباشر بالأعلى.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
fun DeveloperCreditBanner(modifier: Modifier = Modifier) {
  Card(
    modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.horizontalGradient(
              colors = listOf(DeepNavy, RoyalBlue, CobaltBlue)
            )
          )
          .padding(horizontal = 18.dp, vertical = 14.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.VerifiedUser,
          contentDescription = null,
          tint = EmeraldAccent,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.developer_credit),
          style = MaterialTheme.typography.titleSmall,
          color = WhitePure,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
