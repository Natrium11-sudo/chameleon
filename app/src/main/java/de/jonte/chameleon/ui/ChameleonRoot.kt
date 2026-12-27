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
import de.jonte.chameleon.viewmodel.UltralightCViewModel
import de.jonte.chameleon.viewmodel.SniffViewModel
import de.jonte.chameleon.viewmodel.KeyCrackViewModel
import de.jonte.chameleon.viewmodel.DesfireViewModel
import de.jonte.chameleon.viewmodel.Gen4ViewModel
object Routes {
    const VALUE = "device"
    const SLOTS = "slots"
    const LIBRARY = "library"
    const CARD_DETAIL = "library/
{id}"
    const REAM  = "read"
    const MORE = "more"
    const RECOVERY = "recovery"
    const DFU = "dfu"
    const DICTIONARIES = "dictionaries"
    const HEX_EDITOR = "hex/{id}"
    const DUMP_COMPARE = "compare"
    const IMPORT_EXPORT = "io"
    const ID_LOG = "idlog"
    const BACKUP = "backup"
    const MAGIC = "magic"
    const QR = "qr"
    const ADVANCED_RECOVERY = "advancedrecovery"
    const T55XX = "t55xx"
    const LF_ANALYSIS = "lfanalysis"
    const HF_SNIFF = "hsniff"
    const RAW_HF = "rawhf"
    const DEVICE_COMMAND = "devicecommand"
    const QUICK_READ(Hú]ZX⁄‹ôXYÇà€€ú›Q◊—ì‘ìPUTàHùYŸõ‹õX]\àÇà€€ú›—VW–êSí»HöŸ^Xò[ö»Çà€€ú›UíP—W‘—USë‘»Hô]öXŸ\Ÿ][ô‹»Çà€€ú›TíS»Hù][»Çà€€ú›ST“—VT»Hô[\Ÿ^\»Çà€€ú›êU“‘ëPQHòò]⁄ôXYÇà€€ú›P’S”êTñW—’”ì–QHôX››€õÿYÇà€€ú›SêSQ“–»HHù[ò[Y⁄»Çà€€ú›”íQëàHú€öYôàÇà€€ú›—VW–‘êP“»HöŸ^X‹òX⁄»Çà€€ú›TÕíTëHHô\Ÿö\ôHÇà€€ú›—SçHôŸ[çÇüBÇêò€€\‹ÿXõBôù[à⁄[Y[[€îõ€›
€€ùZ[ô\éà\‹€€ùZ[ô\ã[YS[ŸNàKöõ€ùKò⁄[Y[[€ãô]Kê\[YS[ŸK€ï[YS[ŸP⁄[ôŸNà
Köõ€ùKò⁄[Y[[€ãô]Kê\[YS[ŸHOà[ö]
JH¬àò[ò]ê€€ùõ€\àHô[Y[Xô\ìò]ê€€ùõ€\ä
Bàò[€€ù^Hÿÿ[€€ù^ò›\úô[ùàò[ÿ€‹HHô[Y[Xô\ê€‹õ›][ôTÿ€‹J
Bàò[€€ùZ[ô\àH€€ùZ[ô\Çà»»[öY]”[Ÿ[»ããÇ