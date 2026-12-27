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
import androide.lifecycle.viewmodel.compose.viewModel
import androide.lifecycle.viewmodel.initializer
import androide.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androide.navigation.compose.currentBackStackEntryAsState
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
}

@Composable
fun ChameleonRoot(container: AppContainer, themeMode: de.jonte.chameleon.data.AppThemeMode, onThemeModeChange: (de.jonte.chameleon.data.AppThemeMode) -> Unit) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val deviceVm: DeviceViewModel = viewModel(factory = viewModelFactory {
        initializer { DeviceViewModel(container.deviceManager, container.errors) }
    })
    val slotsVm: SlotsViewModel = viewModel(factory = viewModelFactory {
        initializer {
            SlotsViewModel(container.deviceManager, container.cardStore, container.slotColorStore, container.errors)
        }
    })
    val libraryVm: LibraryViewModel = viewModel(factory = viewModelFactory {
        initializer { LibraryViewModel(c