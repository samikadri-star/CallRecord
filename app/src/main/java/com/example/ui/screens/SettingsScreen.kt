package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.AudioQuality
import com.example.ui.components.SetPinDialog
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.WhitePure

@Composable
fun SettingsScreen(
  settings: AppSettings,
  excludedContactsCount: Int,
  permissionsGranted: Boolean,
  isIgnoringBatteryOptimizations: Boolean,
  onToggleAutoRecord: (Boolean) -> Unit,
  onSelectAudioQuality: (AudioQuality) -> Unit,
  onSavePin: (String) -> Unit,
  onDisablePin: () -> Unit,
  onLockNow: () -> Unit,
  onRequestPermissions: () -> Unit,
  onOpenBatterySettings: () -> Unit,
  onOpenAdvancedSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSetPinDialog by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Card(
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(
                  Brush.linearGradient(listOf(DeepNavy, RoyalBlue, CobaltBlue))
                )
                .padding(20.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier =
                  Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(WhitePure.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Shield,
                  contentDescription = null,
                  tint = SkyBlue,
                  modifier = Modifier.size(28.dp),
                )
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column {
                Text(
                  text = "إعدادات التسجيل والحماية",
                  style = MaterialTheme.typography.titleLarge,
                  color = WhitePure,
                )
                Text(
                  text = "تحكم بجودة ملفات MP3 وكلمة مرور الخصوصية",
                  style = MaterialTheme.typography.bodySmall,
                  color = WhitePure.copy(alpha = 0.85f),
                )
              }
            }
          }
        }
      }

      // Advanced Settings Entry Card
      item {
        Card(
          onClick = onOpenAdvancedSettings,
          shape = RoundedCornerShape(22.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          border = BorderStroke(1.5.dp, OceanBlue.copy(alpha = 0.65f)),
          modifier = Modifier.fillMaxWidth().testTag("open_advanced_settings_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier
                  .size(46.dp)
                  .clip(CircleShape)
                  .background(CobaltBlue),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = WhitePure,
                modifier = Modifier.size(24.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "الإعدادات المتقدمة",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text =
                  "الجودة: ${settings.audioQuality.bitrateKbps}k • ${settings.storageLocation.arabicTitle} • مستثنون: $excludedContactsCount",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
              contentDescription = "فتح الإعدادات المتقدمة",
              tint = CobaltBlue,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      // Auto Record Toggle Card
      item {
        SettingsSectionCard(
          title = "التسجيل التلقائي للمكالمات",
          icon = Icons.Filled.PhoneInTalk,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "تفعيل التسجيل التلقائي",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "بدء تسجيل المكالمات الواردة والصادرة تلقائياً وحفظها بصيغة MP3",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = settings.autoRecordEnabled,
              onCheckedChange = onToggleAutoRecord,
              colors =
                SwitchDefaults.colors(
                  checkedThumbColor = WhitePure,
                  checkedTrackColor = OceanBlue,
                ),
              modifier = Modifier.testTag("settings_auto_record_switch"),
            )
          }
        }
      }

      // Audio Quality Card
      item {
        SettingsSectionCard(
          title = "جودة الصوت (MP3)",
          icon = Icons.Filled.GraphicEq,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioQuality.entries.forEach { quality ->
              val selected = settings.audioQuality == quality
              Surface(
                shape = RoundedCornerShape(14.dp),
                color =
                  if (selected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border =
                  BorderStroke(
                    width = 1.dp,
                    color =
                      if (selected) OceanBlue
                      else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                  ),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectAudioQuality(quality) }
                    .testTag("quality_option_${quality.bitrateKbps}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  RadioButton(
                    selected = selected,
                    onClick = { onSelectAudioQuality(quality) },
                    colors = RadioButtonDefaults.colors(selectedColor = CobaltBlue),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Column {
                    Text(
                      text = quality.arabicTitle,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = quality.subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Password / PIN Protection Card
      item {
        SettingsSectionCard(
          title = "الحماية بكلمة مرور",
          icon = Icons.Filled.Lock,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text =
                if (settings.isPinLockEnabled) {
                  "كلمة المرور مفعّلة. يتطلب فتح التطبيق أو تشغيل التسجيلات المحمية إدخال رمز PIN."
                } else {
                  "قم بتعيين كلمة مرور من 4-6 أرقام لقفل التطبيق وحماية تسجيلاتك الخاصة."
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = { showSetPinDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("configure_pin_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Key,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (settings.isPinLockEnabled) "تغيير الرمز" else "تعيين كلمة مرور")
              }

              if (settings.isPinLockEnabled) {
                OutlinedButton(
                  onClick = onLockNow,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.height(48.dp).testTag("settings_lock_now_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("قفل الآن")
                }
              }
            }

            if (settings.isPinLockEnabled) {
              OutlinedButton(
                onClick = onDisablePin,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("disable_pin_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.LockOpen,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("إلغاء الحماية بكلمة مرور")
              }
            }
          }
        }
      }

      // Permissions & Background Operation Card
      item {
        SettingsSectionCard(
          title = "الصلاحيات والعمل بالخلفية",
          icon = Icons.Filled.Security,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (permissionsGranted) "جميع الصلاحيات ممنوحة" else "صلاحيات ناقصة",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "الميكروفون، حالة الهاتف، والإشعارات",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (!permissionsGranted) {
                Button(
                  onClick = onRequestPermissions,
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Text("منح الإذن")
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    if (isIgnoringBatteryOptimizations) "العمل في الخلفية مستثنى من البطارية"
                    else "استثناء تحسين البطارية غير مفعّل",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "يساعد على بقاء خدمة تسجيل المكالمات نشطة عند إغلاق الشاشة",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (!isIgnoringBatteryOptimizations) {
                OutlinedButton(
                  onClick = onOpenBatterySettings,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.testTag("settings_battery_button"),
                ) {
                  Text("البطارية")
                }
              }
            }
          }
        }
      }

      // Developer Credit Footer
      item {
        DeveloperCreditBanner()
      }
    }
  }

  if (showSetPinDialog) {
    SetPinDialog(
      isUpdating = settings.isPinLockEnabled,
      onDismiss = { showSetPinDialog = false },
      onSavePin = { pin ->
        showSetPinDialog = false
        onSavePin(pin)
      },
    )
  }
}

@Composable
private fun SettingsSectionCard(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  content: @Composable () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = OceanBlue,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      content()
    }
  }
}
