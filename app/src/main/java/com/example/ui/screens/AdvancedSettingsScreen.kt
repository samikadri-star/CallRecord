package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.SettingsVoice
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.AudioQuality
import com.example.data.AudioSampleRate
import com.example.data.CallAudioSourceMode
import com.example.data.ExcludedContactEntity
import com.example.data.StorageLocation
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.WhitePure

@Composable
fun AdvancedSettingsScreen(
  settings: AppSettings,
  excludedContacts: List<ExcludedContactEntity>,
  internalStoragePath: String,
  externalStoragePath: String,
  onNavigateBack: () -> Unit,
  onSelectAudioQuality: (AudioQuality) -> Unit,
  onSelectSampleRate: (AudioSampleRate) -> Unit,
  onSelectCallAudioSource: (CallAudioSourceMode) -> Unit,
  onToggleVoiceBoost: (Boolean) -> Unit,
  onToggleAutoSpeakerphone: (Boolean) -> Unit,
  onSelectStorageLocation: (StorageLocation) -> Unit,
  onCustomFolderPicked: (Uri) -> Unit,
  onAddExcludedContact: (displayName: String, phoneNumber: String) -> Unit,
  onRemoveExcludedContact: (ExcludedContactEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showManualExcludeDialog by remember { mutableStateOf(false) }

  val folderPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
      if (uri != null) {
        onCustomFolderPicked(uri)
      }
    }

  val contactPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val contactUri = result.data?.data ?: return@rememberLauncherForActivityResult
        val projection =
          arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
          )
        context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
            val nameIdx =
              cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIdx =
              cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
            val number = if (numberIdx >= 0) cursor.getString(numberIdx).orEmpty() else ""
            if (number.isNotBlank()) {
              onAddExcludedContact(name, number)
            }
          }
        }
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("advanced_settings_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top Header with Back Button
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
                  Brush.linearGradient(listOf(DeepNavy, MidnightBlue, RoyalBlue, CobaltBlue))
                )
                .padding(horizontal = 16.dp, vertical = 18.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              IconButton(
                onClick = onNavigateBack,
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(WhitePure.copy(alpha = 0.14f))
                    .testTag("advanced_settings_back_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "رجوع",
                  tint = WhitePure,
                )
              }

              Spacer(modifier = Modifier.width(12.dp))

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "الإعدادات المتقدمة",
                  style = MaterialTheme.typography.titleLarge,
                  color = WhitePure,
                )
                Text(
                  text = "جودة الصوت، مسار التخزين، واستثناء جهات الاتصال",
                  style = MaterialTheme.typography.bodySmall,
                  color = WhitePure.copy(alpha = 0.88f),
                )
              }

              Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = SkyBlue,
                modifier = Modifier.size(28.dp),
              )
            }
          }
        }
      }

      // 1. Audio Recording Quality (Bitrate + Sample Rate)
      item {
        AdvancedSectionCard(
          title = "جودة تسجيل الصوت (MP3)",
          subtitle = "اختر معدل البت ومعدل العينات المناسبين لوضوح المكالمات",
          icon = Icons.Filled.HighQuality,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioQuality.entries.forEach { quality ->
              val selected = settings.audioQuality == quality
              SelectableOptionTile(
                title = quality.arabicTitle,
                subtitle = quality.subtitle,
                selected = selected,
                testTag = "adv_quality_${quality.bitrateKbps}",
                onClick = { onSelectAudioQuality(quality) },
              )
            }

            HorizontalDivider(
              modifier = Modifier.padding(vertical = 6.dp),
              color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = OceanBlue,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "معدل العينات (Sample Rate)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            AudioSampleRate.entries.forEach { rate ->
              val selected = settings.sampleRate == rate
              SelectableOptionTile(
                title = rate.arabicLabel,
                subtitle = null,
                selected = selected,
                testTag = "adv_sample_rate_${rate.hz}",
                onClick = { onSelectSampleRate(rate) },
              )
            }
          }
        }
      }

      // 1B. Two-Way Call Audio Source & Voice Clarity Boost
      item {
        AdvancedSectionCard(
          title = "التقاط صوت المتصلين (الطرفين)",
          subtitle = "تحكم بمصدر الصوت وتضخيم صوت الطرف الآخر أثناء المكالمات",
          icon = Icons.Filled.SettingsVoice,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CallAudioSourceMode.entries.forEach { mode ->
              val selected = settings.callAudioSource == mode
              SelectableOptionTile(
                title = mode.arabicTitle,
                subtitle = mode.arabicSubtitle,
                selected = selected,
                testTag = "adv_audio_source_${mode.storageValue}",
                onClick = { onSelectCallAudioSource(mode) },
              )
            }

            HorizontalDivider(
              modifier = Modifier.padding(vertical = 4.dp),
              color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "تضخيم وتنقية صوت الطرفين (AGC)",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "يرفع وضوح صوت الطرف الآخر تلقائياً أثناء التسجيل",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.voiceBoostEnabled,
                onCheckedChange = onToggleVoiceBoost,
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = WhitePure,
                    checkedTrackColor = OceanBlue,
                  ),
                modifier = Modifier.testTag("adv_voice_boost_switch"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "تشغيل مكبر الصوت تلقائياً أثناء المكالمة",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "موصى به في أندرويد 10 وما فوق لالتقاط صوت الطرفين بوضوح عبر الميكروفون",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.autoSpeakerphoneEnabled,
                onCheckedChange = onToggleAutoSpeakerphone,
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = WhitePure,
                    checkedTrackColor = OceanBlue,
                  ),
                modifier = Modifier.testTag("adv_auto_speaker_switch"),
              )
            }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "تنبيه: تقيد بعض إصدارات أندرويد 10+ تسجيل خط المكالمة الداخلي لأسباب أمنية؛ في هذه الحالة يساعد تفعيل تضخيم الصوت ومكبر الصوت التلقائي على تسجيل صوت الطرفين بوضوح.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
      }

      // 2. Storage Path Selection
      item {
        AdvancedSectionCard(
          title = "تحديد مسار التخزين",
          subtitle = "اختر مكان حفظ ملفات التسجيل MP3 على جهازك",
          icon = Icons.Filled.SdStorage,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StorageLocation.entries.forEach { location ->
              val selected = settings.storageLocation == location
              val subtitleText =
                when (location) {
                  StorageLocation.APP_PRIVATE ->
                    "${location.arabicSubtitle}\n$internalStoragePath"
                  StorageLocation.APP_EXTERNAL ->
                    "${location.arabicSubtitle}\n$externalStoragePath"
                  StorageLocation.CUSTOM_FOLDER ->
                    if (settings.customStorageLabel.isNotBlank()) {
                      "المجلد المحدد: ${settings.customStorageLabel}"
                    } else {
                      location.arabicSubtitle
                    }
                }

              SelectableOptionTile(
                title = location.arabicTitle,
                subtitle = subtitleText,
                selected = selected,
                testTag = "storage_location_${location.storageValue}",
                onClick = {
                  if (location == StorageLocation.CUSTOM_FOLDER && settings.customStorageUri.isBlank()) {
                    try {
                      folderPickerLauncher.launch(null)
                    } catch (_: ActivityNotFoundException) {
                    }
                  } else {
                    onSelectStorageLocation(location)
                  }
                },
              )
            }

            OutlinedButton(
              onClick = {
                try {
                  folderPickerLauncher.launch(null)
                } catch (_: ActivityNotFoundException) {
                }
              },
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, OceanBlue),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_custom_folder_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = OceanBlue,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (settings.customStorageLabel.isNotBlank()) {
                    "تغيير المجلد المخصص (${settings.customStorageLabel})"
                  } else {
                    "تحديد مجلد تخزين مخصص"
                  },
                color = OceanBlue,
              )
            }
          }
        }
      }

      // 3. Excluded Contacts from Auto Recording
      item {
        AdvancedSectionCard(
          title = "استثناء جهات الاتصال",
          subtitle = "الأرقام المضافة هنا لن يتم تسجيل مكالماتها تلقائياً",
          icon = Icons.Filled.PhoneDisabled,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = { showManualExcludeDialog = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                modifier =
                  Modifier.weight(1f).height(48.dp).testTag("add_excluded_manual_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.PersonAdd,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("إضافة رقم")
              }

              OutlinedButton(
                onClick = {
                  val pickIntent =
                    Intent(
                      Intent.ACTION_PICK,
                      ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    )
                  try {
                    contactPickerLauncher.launch(pickIntent)
                  } catch (_: ActivityNotFoundException) {
                  }
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OceanBlue),
                modifier =
                  Modifier.weight(1f).height(48.dp).testTag("pick_excluded_contact_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Contacts,
                  contentDescription = null,
                  tint = OceanBlue,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("جهات الاتصال", color = OceanBlue)
              }
            }

            if (excludedContacts.isEmpty()) {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PersonOff,
                    contentDescription = null,
                    tint = OceanBlue,
                    modifier = Modifier.size(28.dp),
                  )
                  Text(
                    text = "لا توجد جهات اتصال مستثناة حالياً. سيتم تسجيل جميع المكالمات تلقائياً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                excludedContacts.forEach { contact ->
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier =
                      Modifier.fillMaxWidth().testTag("excluded_contact_item_${contact.id}"),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Box(
                        modifier =
                          Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(CobaltBlue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector = Icons.Filled.PersonOff,
                          contentDescription = null,
                          tint = CobaltBlue,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                      Spacer(modifier = Modifier.width(10.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = contact.displayName,
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = contact.phoneNumber,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      IconButton(
                        onClick = { onRemoveExcludedContact(contact) },
                        modifier =
                          Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("remove_excluded_${contact.id}"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.DeleteOutline,
                          contentDescription = "إزالة الاستثناء",
                          tint = CoralAlert,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showManualExcludeDialog) {
    AddExcludedContactDialog(
      onDismiss = { showManualExcludeDialog = false },
      onConfirm = { name, number ->
        showManualExcludeDialog = false
        onAddExcludedContact(name, number)
      },
    )
  }
}

@Composable
private fun AdvancedSectionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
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
        Box(
          modifier =
            Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(OceanBlue.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = OceanBlue,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      content()
    }
  }
}

@Composable
private fun SelectableOptionTile(
  title: String,
  subtitle: String?,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color =
          if (selected) OceanBlue
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
      ),
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RadioButton(
        selected = selected,
        onClick = onClick,
        colors = RadioButtonDefaults.colors(selectedColor = CobaltBlue),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun AddExcludedContactDialog(
  onDismiss: () -> Unit,
  onConfirm: (name: String, phoneNumber: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.PersonOff,
        contentDescription = null,
        tint = CobaltBlue,
      )
    },
    title = { Text("استثناء جهة اتصال", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("الاسم (اختياري)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("excluded_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it
            error = null
          },
          label = { Text("رقم الهاتف") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          isError = error != null,
          supportingText = { error?.let { Text(it, color = CoralAlert) } },
          modifier = Modifier.fillMaxWidth().testTag("excluded_phone_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (phone.filter { it.isDigit() }.length < 3) {
            error = "يرجى إدخال رقم هاتف صحيح"
          } else {
            onConfirm(name, phone)
          }
        },
        modifier = Modifier.testTag("confirm_add_excluded_button"),
      ) {
        Text("إضافة")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("إلغاء")
      }
    },
  )
}
