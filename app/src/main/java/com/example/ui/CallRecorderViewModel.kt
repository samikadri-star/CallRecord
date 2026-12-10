package com.example.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.PlaybackState
import com.example.audio.RecordingPlayer
import com.example.audio.ShareUtils
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.AudioQuality
import com.example.data.AudioSampleRate
import com.example.data.CallAudioSourceMode
import com.example.data.CallDirection
import com.example.data.CallRecordingEntity
import com.example.data.CallRecordingRepository
import com.example.data.ExcludedContactEntity
import com.example.data.SettingsManager
import com.example.data.StorageLocation
import com.example.service.CallRecorderService
import com.example.service.LiveRecordingStatus
import com.example.service.RecordingSessionMonitor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RecordingFilter(val label: String) {
  ALL("الكل"),
  FAVORITES("المفضلة"),
  PROTECTED("المحمية"),
}

sealed interface PendingProtectedAction {
  data class Play(val recording: CallRecordingEntity) : PendingProtectedAction
  data class Share(val recording: CallRecordingEntity) : PendingProtectedAction
  data class Delete(val recording: CallRecordingEntity) : PendingProtectedAction
  data class UnlockRecording(val recording: CallRecordingEntity) : PendingProtectedAction
}

class CallRecorderViewModel(application: Application) : AndroidViewModel(application) {

  private val db = AppDatabase.getInstance(application)
  private val repository =
    CallRecordingRepository(
      dao = db.callRecordingDao(),
      excludedContactDao = db.excludedContactDao(),
      context = application,
    )
  private val settingsManager = SettingsManager(application)
  private val player = RecordingPlayer(application)

  val settings: StateFlow<AppSettings> =
    settingsManager.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AppSettings(),
    )

  val liveRecording: StateFlow<LiveRecordingStatus> = RecordingSessionMonitor.status
  val playbackState: StateFlow<PlaybackState> = player.state

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _selectedFilter = MutableStateFlow(RecordingFilter.ALL)
  val selectedFilter: StateFlow<RecordingFilter> = _selectedFilter.asStateFlow()

  val allRecordings: StateFlow<List<CallRecordingEntity>> =
    repository.recordings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val excludedContacts: StateFlow<List<ExcludedContactEntity>> =
    repository.excludedContacts.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val filteredRecordings: StateFlow<List<CallRecordingEntity>> =
    combine(allRecordings, _searchQuery, _selectedFilter) { list, query, filter ->
      list.filter { item ->
        val matchesFilter =
          when (filter) {
            RecordingFilter.ALL -> true
            RecordingFilter.FAVORITES -> item.isFavorite
            RecordingFilter.PROTECTED -> item.isProtected
          }
        val q = query.trim()
        val matchesQuery =
          q.isEmpty() ||
            item.title.contains(q, ignoreCase = true) ||
            item.phoneNumber.contains(q, ignoreCase = true)
        matchesFilter && matchesQuery
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  private val _isUnlocked = MutableStateFlow(false)
  val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

  private val _lockError = MutableStateFlow<String?>(null)
  val lockError: StateFlow<String?> = _lockError.asStateFlow()

  private val _pendingAction = MutableStateFlow<PendingProtectedAction?>(null)
  val pendingAction: StateFlow<PendingProtectedAction?> = _pendingAction.asStateFlow()

  private val _uiMessage = MutableStateFlow<String?>(null)
  val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

  private val _isIgnoringBatteryOptimizations = MutableStateFlow(checkIgnoringBatteryOptimizations())
  val isIgnoringBatteryOptimizations: StateFlow<Boolean> =
    _isIgnoringBatteryOptimizations.asStateFlow()

  init {
    viewModelScope.launch {
      val initialSettings = settingsManager.settingsFlow.first()
      _isUnlocked.value = !initialSettings.isPinLockEnabled
    }
  }

  private fun checkIgnoringBatteryOptimizations(): Boolean {
    return try {
      val app = getApplication<Application>()
      val pm = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
      pm?.isIgnoringBatteryOptimizations(app.packageName) ?: true
    } catch (_: Exception) {
      true
    }
  }

  fun refreshBatteryOptimizationStatus() {
    _isIgnoringBatteryOptimizations.value = checkIgnoringBatteryOptimizations()
  }

  fun syncBackgroundMonitoring(permissionsGranted: Boolean) {
    val app = getApplication<Application>()
    if (settings.value.autoRecordEnabled && permissionsGranted) {
      CallRecorderService.startMonitoring(app)
    } else if (!settings.value.autoRecordEnabled) {
      CallRecorderService.stopMonitoring(app)
    }
  }

  fun openBatteryOptimizationSettings() {
    val app = getApplication<Application>()
    val batteryIntent =
      Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    try {
      app.startActivity(batteryIntent)
    } catch (_: ActivityNotFoundException) {
      val appDetailsIntent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = Uri.fromParts("package", app.packageName, null)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      try {
        app.startActivity(appDetailsIntent)
      } catch (_: ActivityNotFoundException) {
        _uiMessage.value = "افتح إعدادات الهاتف > البطارية واستثنِ التطبيق لتشغيله بالخلفية"
      }
    }
  }

  fun internalStorageDisplayPath(): String =
    repository.internalRecordingsDirectory().absolutePath

  fun externalStorageDisplayPath(): String =
    repository.externalAppRecordingsDirectory().absolutePath

  fun onSearchQueryChanged(query: String) {
    _searchQuery.value = query
  }

  fun onFilterSelected(filter: RecordingFilter) {
    _selectedFilter.value = filter
  }

  fun toggleAutoRecord(enabled: Boolean) {
    viewModelScope.launch {
      settingsManager.setAutoRecordEnabled(enabled)
      _uiMessage.value =
        if (enabled) "تم تفعيل التسجيل التلقائي للمكالمات" else "تم إيقاف التسجيل التلقائي مؤقتاً"
    }
  }

  fun selectAudioQuality(quality: AudioQuality) {
    viewModelScope.launch {
      settingsManager.setAudioQuality(quality)
      _uiMessage.value = "تم ضبط جودة التسجيل: ${quality.arabicTitle}"
    }
  }

  fun selectAudioSampleRate(sampleRate: AudioSampleRate) {
    viewModelScope.launch {
      settingsManager.setAudioSampleRate(sampleRate)
      _uiMessage.value = "تم ضبط معدل العينات: ${sampleRate.arabicLabel}"
    }
  }

  fun selectCallAudioSource(source: CallAudioSourceMode) {
    viewModelScope.launch {
      settingsManager.setCallAudioSource(source)
      _uiMessage.value = "تم ضبط مصدر الصوت: ${source.arabicTitle}"
    }
  }

  fun toggleVoiceBoost(enabled: Boolean) {
    viewModelScope.launch {
      settingsManager.setVoiceBoostEnabled(enabled)
      _uiMessage.value =
        if (enabled) "تم تفعيل تضخيم وتنقية صوت المتصلين" else "تم إيقاف تضخيم الصوت"
    }
  }

  fun toggleAutoSpeakerphone(enabled: Boolean) {
    viewModelScope.launch {
      settingsManager.setAutoSpeakerphoneEnabled(enabled)
      _uiMessage.value =
        if (enabled) "سيتم تفعيل مكبر الصوت تلقائياً لالتقاط الطرفين"
        else "تم إيقاف تشغيل مكبر الصوت التلقائي"
    }
  }

  fun selectStorageLocation(location: StorageLocation) {
    viewModelScope.launch {
      settingsManager.setStorageLocation(location)
      _uiMessage.value = "تم تحديد مسار الحفظ: ${location.arabicTitle}"
    }
  }

  fun setCustomFolderUri(treeUri: Uri) {
    val context = getApplication<Application>()
    try {
      val takeFlags =
        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
      context.contentResolver.takePersistableUriPermission(treeUri, takeFlags)
    } catch (_: SecurityException) {
      // Ignore if provider didn't grant persistable flag
    }
    val docId =
      try {
        DocumentsContract.getTreeDocumentId(treeUri)
      } catch (_: Exception) {
        treeUri.lastPathSegment ?: "مجلد مخصص"
      }
    val cleanLabel = docId.substringAfterLast(':').ifBlank { docId }
    viewModelScope.launch {
      settingsManager.setCustomStorage(treeUri.toString(), cleanLabel)
      _uiMessage.value = "تم تحديد مجلد التخزين: $cleanLabel"
    }
  }

  fun addExcludedContact(displayName: String, phoneNumber: String) {
    viewModelScope.launch {
      val added = repository.addExcludedContact(displayName, phoneNumber)
      _uiMessage.value =
        if (added) "تم استثناء جهة الاتصال من التسجيل التلقائي"
        else "يرجى إدخال رقم صحيح غير مضاف مسبقاً"
    }
  }

  fun removeExcludedContact(contact: ExcludedContactEntity) {
    viewModelScope.launch {
      repository.removeExcludedContact(contact.id)
      _uiMessage.value = "تمت إزالة ${contact.displayName} من قائمة الاستثناءات"
    }
  }

  fun startOrStopManualRecording() {
    val context = getApplication<Application>()
    if (liveRecording.value.isRecording) {
      CallRecorderService.stopRecording(context)
      _uiMessage.value = "تم حفظ التسجيل بصيغة MP3 عالية الجودة"
    } else {
      CallRecorderService.startRecording(
        context = context,
        phoneNumber = "",
        direction = CallDirection.MANUAL,
      )
    }
  }

  fun verifyAndUnlockApp(pin: String) {
    viewModelScope.launch {
      if (settingsManager.verifyPin(pin)) {
        _lockError.value = null
        _isUnlocked.value = true
      } else {
        _lockError.value = "كلمة المرور غير صحيحة، حاول مرة أخرى"
      }
    }
  }

  fun lockAppNow() {
    if (settings.value.isPinLockEnabled) {
      player.stop()
      _isUnlocked.value = false
    } else {
      _uiMessage.value = "يرجى تعيين كلمة مرور أولاً من الإعدادات"
    }
  }

  fun saveNewPin(pin: String) {
    viewModelScope.launch {
      settingsManager.setPin(pin)
      _isUnlocked.value = true
      _lockError.value = null
      _uiMessage.value = "تم تفعيل الحماية بكلمة مرور بنجاح"
    }
  }

  fun disablePinProtection() {
    viewModelScope.launch {
      settingsManager.disablePin()
      _isUnlocked.value = true
      _lockError.value = null
      _uiMessage.value = "تم إلغاء الحماية بكلمة مرور"
    }
  }

  fun requestPlay(recording: CallRecordingEntity) {
    if (recording.isProtected && settings.value.isPinLockEnabled) {
      _pendingAction.value = PendingProtectedAction.Play(recording)
    } else {
      player.playOrToggle(recording.id, recording.filePath)
    }
  }

  fun seekTo(positionMs: Long) {
    player.seekTo(positionMs)
  }

  fun requestShare(recording: CallRecordingEntity) {
    if (recording.isProtected && settings.value.isPinLockEnabled) {
      _pendingAction.value = PendingProtectedAction.Share(recording)
    } else {
      executeShare(recording)
    }
  }

  fun requestDelete(recording: CallRecordingEntity) {
    if (recording.isProtected && settings.value.isPinLockEnabled) {
      _pendingAction.value = PendingProtectedAction.Delete(recording)
    } else {
      executeDelete(recording)
    }
  }

  fun toggleFavorite(recording: CallRecordingEntity) {
    viewModelScope.launch { repository.toggleFavorite(recording) }
  }

  fun toggleRecordingProtection(recording: CallRecordingEntity) {
    if (!settings.value.isPinLockEnabled) {
      _uiMessage.value = "فعّل كلمة المرور من الإعدادات أولاً لقفل التسجيلات"
      return
    }
    if (recording.isProtected) {
      _pendingAction.value = PendingProtectedAction.UnlockRecording(recording)
    } else {
      viewModelScope.launch {
        repository.toggleProtected(recording)
        _uiMessage.value = "تم قفل التسجيل بكلمة مرور"
      }
    }
  }

  fun renameRecording(recording: CallRecordingEntity, newTitle: String) {
    if (newTitle.isBlank()) return
    viewModelScope.launch {
      repository.renameRecording(recording.id, newTitle)
      _uiMessage.value = "تم تعديل اسم التسجيل"
    }
  }

  fun confirmPendingActionWithPin(pin: String, onError: (String) -> Unit) {
    val action = _pendingAction.value ?: return
    viewModelScope.launch {
      if (!settingsManager.verifyPin(pin)) {
        onError("كلمة المرور غير صحيحة")
        return@launch
      }
      _pendingAction.value = null
      when (action) {
        is PendingProtectedAction.Play ->
          player.playOrToggle(action.recording.id, action.recording.filePath)
        is PendingProtectedAction.Share -> executeShare(action.recording)
        is PendingProtectedAction.Delete -> executeDelete(action.recording)
        is PendingProtectedAction.UnlockRecording -> {
          repository.toggleProtected(action.recording)
          _uiMessage.value = "تم إزالة القفل عن التسجيل"
        }
      }
    }
  }

  fun dismissPendingAction() {
    _pendingAction.value = null
  }

  fun clearMessage() {
    _uiMessage.value = null
  }

  fun clearRecordingError() {
    RecordingSessionMonitor.clearError()
  }

  private fun executeShare(recording: CallRecordingEntity) {
    val ok = ShareUtils.shareRecording(getApplication(), recording)
    if (!ok) {
      _uiMessage.value = "تعذر العثور على ملف MP3 للمشاركة"
    }
  }

  private fun executeDelete(recording: CallRecordingEntity) {
    if (playbackState.value.activeRecordingId == recording.id) {
      player.stop()
    }
    viewModelScope.launch {
      repository.deleteRecording(recording)
      _uiMessage.value = "تم حذف التسجيل"
    }
  }

  override fun onCleared() {
    player.stop()
    super.onCleared()
  }
}
