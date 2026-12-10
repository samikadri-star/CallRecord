package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.CallRecorderViewModel
import com.example.ui.PendingProtectedAction
import com.example.ui.components.PinLockScreen
import com.example.ui.components.PinVerifyDialog
import com.example.ui.screens.AdvancedSettingsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CallRecorderTheme
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.IceContainer

private const val ROUTE_ADVANCED_SETTINGS = "advanced_settings"

private enum class AppTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  Home("home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
  Recordings("recordings", "التسجيلات", Icons.Filled.AudioFile, Icons.Outlined.AudioFile),
  Settings("settings", "الإعدادات", Icons.Filled.Settings, Icons.Outlined.Settings);

  companion object {
    val items: List<AppTab> get() = entries
  }
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        CallRecorderTheme {
          CallRecorderApp()
        }
      }
    }
  }
}

@Composable
fun CallRecorderApp(viewModel: CallRecorderViewModel = viewModel()) {
  val context = LocalContext.current
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val allRecordings by viewModel.allRecordings.collectAsStateWithLifecycle()
  val filteredRecordings by viewModel.filteredRecordings.collectAsStateWithLifecycle()
  val excludedContacts by viewModel.excludedContacts.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
  val liveRecording by viewModel.liveRecording.collectAsStateWithLifecycle()
  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val isIgnoringBatteryOptimizations by
    viewModel.isIgnoringBatteryOptimizations.collectAsStateWithLifecycle()
  val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
  val lockError by viewModel.lockError.collectAsStateWithLifecycle()
  val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
  val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

  val requiredPermissions = remember {
    buildList {
      add(Manifest.permission.RECORD_AUDIO)
      add(Manifest.permission.READ_PHONE_STATE)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
      }
    }.toTypedArray()
  }

  fun checkPermissionsGranted(): Boolean {
    val micOk =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    val phoneOk =
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED
    return micOk && phoneOk
  }

  var permissionsGranted by remember { mutableStateOf(checkPermissionsGranted()) }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val granted = checkPermissionsGranted()
        permissionsGranted = granted
        viewModel.refreshBatteryOptimizationStatus()
        viewModel.syncBackgroundMonitoring(granted)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(settings.autoRecordEnabled, permissionsGranted) {
    viewModel.syncBackgroundMonitoring(permissionsGranted)
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
      val granted = checkPermissionsGranted()
      permissionsGranted = granted
      viewModel.syncBackgroundMonitoring(granted)
    }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(uiMessage) {
    uiMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessage()
    }
  }

  LaunchedEffect(liveRecording.errorMessage) {
    liveRecording.errorMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearRecordingError()
    }
  }

  LaunchedEffect(playbackState.errorMessage) {
    playbackState.errorMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: AppTab.Home.route
  val isTopLevelRoute = currentRoute != ROUTE_ADVANCED_SETTINGS

  val navigateToTab: (AppTab) -> Unit = { tab ->
    navController.navigate(tab.route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  val openAdvancedSettings: () -> Unit = {
    navController.navigate(ROUTE_ADVANCED_SETTINGS) {
      launchSingleTop = true
    }
  }

  if (settings.isPinLockEnabled && !isUnlocked) {
    PinLockScreen(
      errorMessage = lockError,
      onPinSubmitted = viewModel::verifyAndUnlockApp,
    )
  } else {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useNavigationRail = maxWidth >= 600.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (!useNavigationRail && isTopLevelRoute) {
            NavigationBar(
              windowInsets = WindowInsets.navigationBars,
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 6.dp,
            ) {
              AppTab.items.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTab(tab) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = tab.label,
                    )
                  },
                  label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                  colors =
                    NavigationBarItemDefaults.colors(
                      selectedIconColor = CobaltBlue,
                      selectedTextColor = CobaltBlue,
                      indicatorColor = IceContainer,
                    ),
                  modifier = Modifier.testTag("nav_tab_${tab.route}"),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(
          modifier =
            Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      MaterialTheme.colorScheme.background,
                      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                      MaterialTheme.colorScheme.background,
                    )
                )
              )
              .padding(innerPadding)
        ) {
          if (useNavigationRail && isTopLevelRoute) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface,
            ) {
              AppTab.items.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateToTab(tab) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = tab.label,
                    )
                  },
                  label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                  colors =
                    NavigationRailItemDefaults.colors(
                      selectedIconColor = CobaltBlue,
                      selectedTextColor = CobaltBlue,
                      indicatorColor = IceContainer,
                    ),
                  modifier = Modifier.testTag("rail_tab_${tab.route}"),
                )
              }
            }
          }

          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            NavHost(
              navController = navController,
              startDestination = AppTab.Home.route,
            ) {
              composable(AppTab.Home.route) {
                HomeScreen(
                  settings = settings,
                  recordings = allRecordings,
                  liveRecording = liveRecording,
                  playbackState = playbackState,
                  permissionsGranted = permissionsGranted,
                  isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                  onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                  onOpenBatterySettings = viewModel::openBatteryOptimizationSettings,
                  onToggleAutoRecord = viewModel::toggleAutoRecord,
                  onStartOrStopManualRecording = viewModel::startOrStopManualRecording,
                  onLockAppNow = viewModel::lockAppNow,
                  onOpenAdvancedSettings = openAdvancedSettings,
                  onOpenAllRecordings = { navigateToTab(AppTab.Recordings) },
                  onPlayPause = viewModel::requestPlay,
                  onSeekTo = viewModel::seekTo,
                  onShare = viewModel::requestShare,
                  onToggleFavorite = viewModel::toggleFavorite,
                  onToggleProtected = viewModel::toggleRecordingProtection,
                  onRename = viewModel::renameRecording,
                  onDelete = viewModel::requestDelete,
                )
              }

              composable(AppTab.Recordings.route) {
                RecordingsScreen(
                  recordings = filteredRecordings,
                  searchQuery = searchQuery,
                  selectedFilter = selectedFilter,
                  playbackState = playbackState,
                  onSearchQueryChanged = viewModel::onSearchQueryChanged,
                  onFilterSelected = viewModel::onFilterSelected,
                  onPlayPause = viewModel::requestPlay,
                  onSeekTo = viewModel::seekTo,
                  onShare = viewModel::requestShare,
                  onToggleFavorite = viewModel::toggleFavorite,
                  onToggleProtected = viewModel::toggleRecordingProtection,
                  onRename = viewModel::renameRecording,
                  onDelete = viewModel::requestDelete,
                )
              }

              composable(AppTab.Settings.route) {
                SettingsScreen(
                  settings = settings,
                  excludedContactsCount = excludedContacts.size,
                  permissionsGranted = permissionsGranted,
                  isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                  onToggleAutoRecord = viewModel::toggleAutoRecord,
                  onSelectAudioQuality = viewModel::selectAudioQuality,
                  onSavePin = viewModel::saveNewPin,
                  onDisablePin = viewModel::disablePinProtection,
                  onLockNow = viewModel::lockAppNow,
                  onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                  onOpenBatterySettings = viewModel::openBatteryOptimizationSettings,
                  onOpenAdvancedSettings = openAdvancedSettings,
                )
              }

              composable(ROUTE_ADVANCED_SETTINGS) {
                AdvancedSettingsScreen(
                  settings = settings,
                  excludedContacts = excludedContacts,
                  internalStoragePath = viewModel.internalStorageDisplayPath(),
                  externalStoragePath = viewModel.externalStorageDisplayPath(),
                  onNavigateBack = { navController.popBackStack() },
                  onSelectAudioQuality = viewModel::selectAudioQuality,
                  onSelectSampleRate = viewModel::selectAudioSampleRate,
                  onSelectCallAudioSource = viewModel::selectCallAudioSource,
                  onToggleVoiceBoost = viewModel::toggleVoiceBoost,
                  onToggleAutoSpeakerphone = viewModel::toggleAutoSpeakerphone,
                  onSelectStorageLocation = viewModel::selectStorageLocation,
                  onCustomFolderPicked = viewModel::setCustomFolderUri,
                  onAddExcludedContact = viewModel::addExcludedContact,
                  onRemoveExcludedContact = viewModel::removeExcludedContact,
                )
              }
            }
          }
        }
      }
    }

    pendingAction?.let { action ->
      val dialogTitle =
        when (action) {
          is PendingProtectedAction.Play -> "تشغيل تسجيل محمي"
          is PendingProtectedAction.Share -> "مشاركة تسجيل محمي"
          is PendingProtectedAction.Delete -> "حذف تسجيل محمي"
          is PendingProtectedAction.UnlockRecording -> "إلغاء حماية التسجيل"
        }
      PinVerifyDialog(
        title = dialogTitle,
        onDismiss = viewModel::dismissPendingAction,
        onVerify = viewModel::confirmPendingActionWithPin,
      )
    }
  }
}
