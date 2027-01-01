package de.jonte.chameleon.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.jonte.chameleon.AppContainer
import de.jonte.chameleon.R
import de.jonte.chameleon.device.BlePermissions
import de.jonte.chameleon.device.DeviceState
import de.jonte.chameleon.ui.screens.BackupScreen
import de.jonte.chameleon.ui.screens.MagicScreen
import de.jonte.chameleon.ui.screens.QrScreen
import de.jonte.chameleon.ui.screens.T55xxScreen
import de.jonte.chameleon.ui.screens.QuickReadScreen
import de.jonte.chameleon.ui.screens.TagFormatterScreen
import de.jonte.chameleon.ui.screens.KeyBankScreen
import de.jonte.chameleon.ui.screens.DeviceSettingsScreen
import de.jonte.chameleon.ui.screens.UtilScreen
import de.jonte.chameleon.ui.screens.DumpKeysScreen
import de.jonte.chameleon.ui.screens.BatchReadScreen
import de.jonte.chameleon.ui.screens.DictionaryDownloadScreen
import de.jonte.chameleon.ui.screens.KeyCrackScreen
import de.jonte.chameleon.ui.screens.DesfireScreen
import de.jonte.chameleon.ui.screens.Gen4Screen
import de.jonte.chameleon.ui.screens.SniffScreen
import de.jonte.chameleon.ui.screens.UltralightCScreen
import de.jonte.chameleon.ui.screens.LfAnalysisScreen
import de.jonte.chameleon.ui.screens.HfSniffScreen
import de.jonte.chameleon.ui.screens.RawHfScreen
import de.jonte.chameleon.ui.screens.DeviceCommandScreen
import de.jonte.chameleon.ui.screens.AdvancedRecoveryScreen
import de.jonte.chameleon.ui.screens.CardDetailScreen
import de.jonte.chameleon.ui.screens.DeviceScreen
import de.jonte.chameleon.ui.screens.DumpCompareScreen
import de.jonte.chameleon.ui.screens.HexEditorScreen
import de.jonte.chameleon.ui.screens.IdLogScreen
import de.jonte.chameleon.ui.screens.ImportExportScreen
import de.jonte.chameleon.ui.screens.DfuScreen
import de.jonte.chameleon.ui.screens.DictionaryScreen
import de.jonte.chameleon.ui.screens.LibraryScreen
import de.jonte.chameleon.ui.screens.MoreScreen
import de.jonte.chameleon.ui.screens.SettingsScreen
import de.jonte.chameleon.ui.screens.ReadScreen
import de.jonte.chameleon.ui.screens.RecoveryScreen
import de.jonte.chameleon.ui.screens.SlotsScreen
import de.jonte.chameleon.viewmodel.DeviceViewModel
import de.jonte.chameleon.viewmodel.DfuViewModel
import de.jonte.chameleon.viewmodel.DictionaryViewModel
import de.jonte.chameleon.viewmodel.LibraryViewModel
import de.jonte.chameleon.viewmodel.ReadViewModel
import de.jonte.chameleon.viewmodel.IdLogViewModel
import de.jonte.chameleon.viewmodel.RecoveryViewModel
import de.jonte.chameleon.viewmodel.T55xxViewModel
import de.jonte.chameleon.viewmodel.LfAnalysisViewModel
import de.jonte.chameleon.viewmodel.HfSniffViewModel
import de.jonte.chameleon.viewmodel.RawHfViewModel
import de.jonte.chameleon.viewmodel.DeviceCommandViewModel
import de.jonte.chameleon.viewmodel.KeyBankViewModel
import de.jonte.chameleon.viewmodel.TagFormatterViewModel
import de.jonte.chameleon.viewmodel.DeviceSettingsViewModel
import de.jonte.chameleon.viewmodel.BatchReadViewModel
import de.jonte.chameleon.viewmodel.DictionaryDownloadViewModel
import de.jonte.chameleon.viewmodel.KeyCrackViewModel
import de.jonte.chameleon.viewmodel.DesfireViewModel
import de.jonte.chameleon.viewmodel.Gen4ViewModel
import de.jonte.chameleon.viewmodel.SniffViewModel
import de.jonte.chameleon.viewmodel.UltralightCViewModel
import de.jonte.chameleon.viewmodel.AdvancedRecoveryViewModel
import de.jonte.chameleon.viewmodel.SlotsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Routes {
    const val DEVICE = "device"
    const val SLOTS = "slots"
    const val LIBRARY = "library"
    const val CARD_DETAIL = "library/{id}"
    const val READ = "read"
    const val MORE = "more"
    const val RECOVERY = "recovery"
    const val DFU = "dfu"
    const val DICTIONARIES = "dictionaries"
    const val HEX_EDITOR = "hex/{id}"
    const val DUMP_COMPARE = "compare"
    const val IMPORT_EXPORT = "io"
    const val ID_LOG = "idlog"
    const val BACKUP = "backup"
    const val MAGIC = "magic"
    const val QR = "qr"
    const val ADVANCED_RECOVERY = "advancedrecovery"
    const val T55XX = "t55xx"
    const val LF_ANALYSIS = "lfanalysis"
    const val HF_SNIFF = "hfsniff"
    const val RAW_HF = "rawhf"
    const val DEVICE_COMMAND = "devicecommand"
    const val QUICK_READ = "quickread"
    const val TAG_FORMATTER = "tagformatter"
    const val KEY_BANK = "keybank"
    const val DEVICE_SETTINGS = "devicesettings"
    const val UTILS = "utils"
    const val DUMP_KEYS = "dumpkeys"
    const val BATCH_READ = "batchread"
    const val DICTIONARY_DOWNLOAD = "dictdownload"
    const val ULTRALIGHT_C = "ultralightc"
    const val SNIFF = "sniff"
    const val KEY_CRACK = "keycrack"
    const val DESFIRE = "desfire"
    const val GEN4 = "gen4"
    const val SETTINGS = "settings"
}

@Composable
fun ChameleonRoot(container: AppContainer, themeMode: de.jonte.chameleon.data.AppThemeMode, languageMode: de.jonte.chameleon.data.AppLanguage, onThemeModeChange: (de.jonte.chameleon.data.AppThemeMode) -> Unit, onLanguageModeChange: (de.jonte.chameleon.data.AppLanguage) -> Unit) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val deviceVm: DeviceViewModel = viewModel(factory = viewModelFactory {
        initializer { DeviceViewModel(container.deviceManager, container.errors, container.context) }
    })
    val slotsVm: SlotsViewModel = viewModel(factory = viewModelFactory {
        initializer {
            SlotsViewModel(container.deviceManager, container.cardStore, container.slotColorStore, container.errors, container.context)
        }
    })
    val libraryVm: LibraryViewModel = viewModel(factory = viewModelFactory {
        initializer { LibraryViewModel(container.deviceManager, container.cardStore, container.errors) }
    })
    val dictionaryVm: DictionaryViewModel = viewModel(factory = viewModelFactory {
        initializer { DictionaryViewModel(container.dictionaryStore) }
    })
    val readVm: ReadViewModel = viewModel(factory = viewModelFactory {
        initializer {
            ReadViewModel(container.deviceManager, container.cardStore, { container.dictionaries() }, container.errors, container.idLogStore)
        }
    })
    val idLogVm: IdLogViewModel = viewModel(factory = viewModelFactory {
        initializer { IdLogViewModel(container.idLogStore) }
    })
    val recoveryVm: RecoveryViewModel = viewModel(factory = viewModelFactory {
        initializer {
            RecoveryViewModel(container.deviceManager, container.cardStore, { container.dictionaries() }, container.errors)
        }
    })
    val dfuVm: DfuViewModel = viewModel(factory = viewModelFactory {
        initializer { DfuViewModel(container.deviceManager, container.errors) }
    })
    val t55xxVm: T55xxViewModel = viewModel(factory = viewModelFactory {
        initializer { T55xxViewModel(container.deviceManager, container.errors, container.context) }
    })
    val lfAnalysisVm: LfAnalysisViewModel = viewModel(factory = viewModelFactory {
        initializer { LfAnalysisViewModel(container.deviceManager, container.errors) }
    })
    val hfSniffVm: HfSniffViewModel = viewModel(factory = viewModelFactory {
        initializer { HfSniffViewModel(container.deviceManager, container.errors) }
    })
    val rawHfVm: RawHfViewModel = viewModel(factory = viewModelFactory {
        initializer { RawHfViewModel(container.deviceManager, container.errors) }
    })
    val deviceCommandVm: DeviceCommandViewModel = viewModel(factory = viewModelFactory {
        initializer { DeviceCommandViewModel(container.deviceManager, container.errors) }
    })
    val keyBankVm: KeyBankViewModel = viewModel(factory = viewModelFactory {
        initializer { KeyBankViewModel(container.keyBankStore) }
    })
    val tagFormatterVm: TagFormatterViewModel = viewModel(factory = viewModelFactory {
        initializer { TagFormatterViewModel(container.deviceManager, container.errors, container.context) }
    })
    val deviceSettingsVm: DeviceSettingsViewModel = viewModel(factory = viewModelFactory {
        initializer { DeviceSettingsViewModel(container.deviceManager, container.errors, container.context) }
    })
    val batchReadVm: BatchReadViewModel = viewModel(factory = viewModelFactory {
        initializer { BatchReadViewModel(container.deviceManager, container.cardStore, container.errors) }
    })
    val advancedRecoveryVm: AdvancedRecoveryViewModel = viewModel(factory = viewModelFactory {
        initializer { AdvancedRecoveryViewModel(container.deviceManager, container.errors, container.context) }
    })
    val dictionaryDownloadVm: DictionaryDownloadViewModel = viewModel(factory = viewModelFactory {
        initializer { DictionaryDownloadViewModel(container.context, container.dictionaryStore) }
    })
    val ultralightCVm: UltralightCViewModel = viewModel(factory = viewModelFactory {
        initializer { UltralightCViewModel(container.deviceManager, container.errors, container.context) }
    })
    val sniffVm: SniffViewModel = viewModel(factory = viewModelFactory {
        initializer { SniffViewModel(container.context, container.deviceManager, container.errors) }
    })
    val keyCrackVm: KeyCrackViewModel = viewModel(factory = viewModelFactory {
        initializer { KeyCrackViewModel(container.deviceManager, container.dictionaryStore, container.keyBankStore, container.errors, container.context) }
    })
    val desfireVm: DesfireViewModel = viewModel(factory = viewModelFactory {
        initializer { DesfireViewModel(container.deviceManager, container.errors, container.context) }
    })
    val gen4Vm: Gen4ViewModel = viewModel(factory = viewModelFactory {
        initializer { Gen4ViewModel(container.deviceManager, container.errors, container.context) }
    })

    val deviceState by deviceVm.state.collectAsStateWithLifecycle()
    val connected = deviceState is DeviceState.Connected
    val isDfu = (deviceState as? DeviceState.Connected)?.dfu == true
    LaunchedEffect(deviceState) { dfuVm.onConnectionChanged(connected, isDfu) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    var pendingFileCallback by remember { mutableStateOf<((String, ByteArray) -> Unit)?>(null) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val cb = pendingFileCallback
        pendingFileCallback = null
        if (uri != null && cb != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { readPickedFile(context, uri) }.getOrElse { "firmware.zip" to ByteArray(0) }
                }
                cb(result.first, result.second)
            }
        }
    }

    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Routes.DEVICE
    val topLevel = route in setOf(Routes.DEVICE, Routes.SLOTS, Routes.LIBRARY, Routes.READ, Routes.MORE)
    // Refresh the library each time its tab becomes visible, so cards saved in other screens appear at once.
    LaunchedEffect(route) { if (route == Routes.LIBRARY) libraryVm.reload() }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (topLevel) {
                BottomBar(route) { target ->
                    navController.navigate(target) {
                        popUpTo(Routes.DEVICE) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DEVICE,
            modifier = Modifier.padding(padding)
        ) {
            composable(Routes.DEVICE) {
                DeviceScreen(deviceVm, onRequestBlePermissions = { permissionLauncher.launch(BlePermissions.required()) })
            }
            composable(Routes.SLOTS) {
                LaunchedEffect(Unit) { slotsVm.loadLocal() }
                SlotsScreen(
                    viewModel = slotsVm,
                    connected = connected,
                    deviceName = (deviceState as? de.jonte.chameleon.device.DeviceState.Connected)?.target?.name,
                    batteryPercent = deviceVm.info.value?.battery?.percent
                )
            }
            composable(Routes.LIBRARY) {
                LaunchedEffect(Unit) { libraryVm.reload() }
                LibraryScreen(
                    libraryVm,
                    onOpenCard = { id -> navController.navigate("library/$id") },
                    onOpenDictionaries = { navController.navigate(Routes.DICTIONARY_DOWNLOAD) },
                    onOpenIo = { navController.navigate(Routes.IMPORT_EXPORT) }
                )
            }
            composable(Routes.CARD_DETAIL, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                CardDetailScreen(
                    libraryVm,
                    cardId = entry.arguments?.getString("id") ?: "",
                    connected = connected,
                    onBack = { navController.popBackStack() },
                    onOpenHex = { id -> navController.navigate("hex/$id") },
                    onOpenCompare = { navController.navigate(Routes.DUMP_COMPARE) },
                    onOpenExport = { navController.navigate(Routes.IMPORT_EXPORT) }
                )
            }
            composable(Routes.READ) {
                LaunchedEffect(Unit) { slotsVm.loadLocal() }
                ReadScreen(readVm, connected, onOpenQuickRead = { navController.navigate(Routes.QUICK_READ) })
            }
            composable(Routes.MORE) {
                MoreScreen(
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                    slotsViewModel = slotsVm,
                    connected = connected,
                    deviceName = (deviceState as? de.jonte.chameleon.device.DeviceState.Connected)?.target?.name,
                    onOpenSlots = { navController.navigate(Routes.SLOTS) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenRecovery = { navController.navigate(Routes.RECOVERY) },
                    onOpenDfu = { navController.navigate(Routes.DFU) },
                    onOpenDictionaries = { navController.navigate(Routes.DICTIONARY_DOWNLOAD) },
                    onOpenHex = { navController.navigate(Routes.LIBRARY) },
                    onOpenCompare = { navController.navigate(Routes.DUMP_COMPARE) },
                    onOpenIo = { navController.navigate(Routes.IMPORT_EXPORT) },
                    onOpenIdLog = { navController.navigate(Routes.ID_LOG) },
                    onOpenBackup = { navController.navigate(Routes.BACKUP) },
                    onOpenMagic = { navController.navigate(Routes.MAGIC) },
                    onOpenQr = { navController.navigate(Routes.QR) },
                    onOpenAdvancedRecovery = { navController.navigate(Routes.ADVANCED_RECOVERY) },
                    onOpenT55xx = { navController.navigate(Routes.T55XX) },
                    onOpenLfAnalysis = { navController.navigate(Routes.LF_ANALYSIS) },
                    onOpenHfSniff = { navController.navigate(Routes.HF_SNIFF) },
                    onOpenRawHf = { navController.navigate(Routes.RAW_HF) },
                    onOpenDeviceCommand = { navController.navigate(Routes.DEVICE_COMMAND) },
                    onOpenQuickRead = { navController.navigate(Routes.QUICK_READ) },
                    onOpenTagFormatter = { navController.navigate(Routes.TAG_FORMATTER) },
                    onOpenKeyBank = { navController.navigate(Routes.KEY_BANK) },
                    onOpenDeviceSettings = { navController.navigate(Routes.DEVICE_SETTINGS) },
                    onOpenUtils = { navController.navigate(Routes.UTILS) },
                    onOpenDumpKeys = { navController.navigate(Routes.DUMP_KEYS) },
                    onOpenBatchRead = { navController.navigate(Routes.BATCH_READ) },
                    onOpenDictionaryDownload = { navController.navigate(Routes.DICTIONARY_DOWNLOAD) },
                    onOpenUltralightC = { navController.navigate(Routes.ULTRALIGHT_C) },
                    onOpenSniff = { navController.navigate(Routes.SNIFF) },
                    onOpenKeyCrack = { navController.navigate(Routes.KEY_CRACK) },
                    onOpenDesfire = { navController.navigate(Routes.DESFIRE) },
                    onOpenGen4 = { navController.navigate(Routes.GEN4) }
                )
            }
            composable(Routes.RECOVERY) {
                LaunchedEffect(Unit) { recoveryVm.reloadDictionaries() }
                RecoveryScreen(recoveryVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.DFU) {
                DfuScreen(
                    viewModel = dfuVm,
                    deviceViewModel = deviceVm,
                    onBack = { navController.popBackStack() },
                    onPickFile = { callback ->
                        pendingFileCallback = callback
                        filePicker.launch(arrayOf("*/*"))
                    }
                )
            }
            composable(Routes.DICTIONARIES) {
                LaunchedEffect(Unit) { dictionaryVm.clearMessage() }
                DictionaryScreen(dictionaryVm, onBack = { navController.popBackStack() })
            }
            composable(Routes.HEX_EDITOR, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                HexEditorScreen(libraryVm, cardId = entry.arguments?.getString("id") ?: "", onBack = { navController.popBackStack() })
            }
            composable(Routes.DUMP_COMPARE) {
                DumpCompareScreen(libraryVm, onBack = { navController.popBackStack() })
            }
            composable(Routes.IMPORT_EXPORT) {
                ImportExportScreen(libraryVm, onBack = { navController.popBackStack() })
            }
            composable(Routes.ID_LOG) {
                LaunchedEffect(Unit) { idLogVm.reload() }
                IdLogScreen(idLogVm, onBack = { navController.popBackStack() })
            }
            composable(Routes.BACKUP) {
                BackupScreen(container.cardStore, container.dictionaryStore, container.idLogStore, onBack = { navController.popBackStack() })
            }
            composable(Routes.MAGIC) {
                LaunchedEffect(Unit) { libraryVm.reload() }
                MagicScreen(libraryVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.QR) {
                LaunchedEffect(Unit) { libraryVm.reload() }
                QrScreen(libraryVm, onBack = { navController.popBackStack() })
            }
            composable(Routes.ADVANCED_RECOVERY) {
                AdvancedRecoveryScreen(advancedRecoveryVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.T55XX) {
                T55xxScreen(t55xxVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.LF_ANALYSIS) {
                LfAnalysisScreen(lfAnalysisVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.HF_SNIFF) {
                HfSniffScreen(hfSniffVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.RAW_HF) {
                RawHfScreen(rawHfVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.DEVICE_COMMAND) {
                DeviceCommandScreen(deviceCommandVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.QUICK_READ) {
                QuickReadScreen(readVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.TAG_FORMATTER) {
                TagFormatterScreen(tagFormatterVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.KEY_BANK) {
                KeyBankScreen(keyBankVm, onBack = { navController.popBackStack() })
            }
            composable(Routes.DEVICE_SETTINGS) {
                DeviceSettingsScreen(deviceSettingsVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.UTILS) {
                UtilScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.DUMP_KEYS) {
                LaunchedEffect(Unit) { libraryVm.reload() }
                DumpKeysScreen(libraryVm, onBack = { navController.popBackStack() })
            }
            composable(Routes.BATCH_READ) {
                BatchReadScreen(batchReadVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.DICTIONARY_DOWNLOAD) {
                DictionaryDownloadScreen(dictionaryDownloadVm, onBack = { navController.popBackStack() }, dictionaryViewModel = dictionaryVm)
            }
            composable(Routes.ULTRALIGHT_C) {
                UltralightCScreen(ultralightCVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.SNIFF) {
                SniffScreen(sniffVm, connected, onBack = { navController.popBackStack() }, onOpenHfSniff = { navController.navigate(Routes.HF_SNIFF) })
            }
            composable(Routes.KEY_CRACK) {
                KeyCrackScreen(keyCrackVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.DESFIRE) {
                DesfireScreen(desfireVm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.GEN4) {
                Gen4Screen(gen4Vm, connected, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    themeMode = themeMode,
                    languageMode = languageMode,
                    onThemeModeChange = onThemeModeChange,
                    onLanguageModeChange = onLanguageModeChange,
                    slotsViewModel = slotsVm,
                    connected = connected,
                    onOpenDeviceSettings = { navController.navigate(Routes.DEVICE_SETTINGS) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.DEVICE, R.string.tab_device, Icons.Default.Settings),
    Tab(Routes.SLOTS, R.string.tab_slots, Icons.Default.List),
    Tab(Routes.LIBRARY, R.string.tab_library, Icons.Default.Star),
    Tab(Routes.READ, R.string.tab_read, Icons.Default.Search),
    Tab(Routes.MORE, R.string.tab_more, Icons.Default.MoreVert)
)

@Composable
private fun BottomBar(current: String, onSelect: (String) -> Unit) {
    val glass = de.jonte.chameleon.ui.LocalAppThemeMode.current == de.jonte.chameleon.data.AppThemeMode.LIQUID_GLASS
    NavigationBar(
        containerColor = if (glass) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.35f) else de.jonte.chameleon.ui.Surface1,
        tonalElevation = 0.dp
    ) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = current == tab.route,
                onClick = { if (current != tab.route) onSelect(tab.route) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.label), fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color(0xFF00201A),
                    selectedTextColor = Accent,
                    indicatorColor = Accent,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                )
            )
        }
    }
}

private fun readPickedFile(context: Context, uri: Uri): Pair<String, ByteArray> {
    var name = "firmware.zip"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) name = c.getString(idx) ?: name
        }
    }
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
    return name to bytes
}