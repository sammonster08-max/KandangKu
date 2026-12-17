@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package id.kandangku.pro.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import id.kandangku.pro.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument

private val tabs = listOf(
    Triple("home", "Beranda", Icons.Default.Home),
    Triple("cattle", "Data Sapi", Icons.Default.Pets),
    Triple("calendar", "Kalender", Icons.Default.CalendarMonth),
    Triple("reports", "Laporan", Icons.Default.BarChart),
    Triple("settings", "Pengaturan", Icons.Default.Settings),
)

@Composable
fun AppRoot(vm: AppViewModel) {
    KandangTheme(vm.settings.theme) {
        val nav = rememberNavController()
        val data by vm.data.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val route = nav.currentBackStackEntryAsState().value?.destination?.route
        var asked by rememberSaveable { mutableStateOf(false) }
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

        LaunchedEffect(Unit) {
            if (!asked && Build.VERSION.SDK_INT >= 33 && vm.settings.notifications) {
                asked = true
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        LaunchedEffect(vm.message) {
            vm.message?.let { snackbar.showSnackbar(it); vm.message = null }
        }
        val go: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
        val back: () -> Unit = { nav.popBackStack() }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("KandangKu Pro") },
                    navigationIcon = {
                        if (route != null && tabs.none { it.first == route })
                            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    tabs.forEach { (target, label, icon) ->
                        NavigationBarItem(
                            selected = route == target,
                            onClick = {
                                nav.navigate(target) {
                                    popUpTo("home") { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(icon, label) },
                            label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            val loaded = data
            if (loaded == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else Box(Modifier.fillMaxSize().padding(padding)) {
                Image(painterResource(R.drawable.latar_padang), null,
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth(), contentScale = ContentScale.FillWidth, alpha = 0.55f)
                NavHost(nav, "home", Modifier.fillMaxSize().imePadding()) {
                composable("home") { Dashboard(vm, loaded, go) }
                composable("cattle") { ListScreen(vm, loaded, MODULES.getValue("cattle"), 0, go) }
                composable("calendar") { Calendar(vm, loaded, go) }
                composable("reports") { ReportScreen(vm, loaded) }
                composable("settings") { SettingsScreen(vm, go) }
                composable("backup") { BackupScreen(vm) }
                composable("feed") {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("feedtype", "feedbuy", "feedlog", "stock").forEach { key ->
                            Button({ go("list/$key") }, Modifier.fillMaxWidth()) { Text(MODULES.getValue(key).title) }
                        }
                        Text("Mulai dengan Jenis Pakan, lalu Pembelian, lalu Pemberian. Jadwal pakan dibuat lewat Kalender.")
                    }
                }
                composable("detail/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                    Detail(vm, loaded, it.arguments!!.getLong("id"), go, back)
                }
                composable("list/{module}?cattle={cattle}", listOf(
                    navArgument("cattle") { type = NavType.LongType; defaultValue = 0L },
                )) {
                    ListScreen(vm, loaded, MODULES.getValue(it.arguments!!.getString("module")!!), it.arguments!!.getLong("cattle"), go)
                }
                composable("form/{module}?id={id}&cattle={cattle}", listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("cattle") { type = NavType.LongType; defaultValue = 0L },
                )) {
                    FormScreen(vm, loaded, MODULES.getValue(it.arguments!!.getString("module")!!),
                        it.arguments!!.getLong("id"), it.arguments!!.getLong("cattle"), back)
                }
            }
            }
        }
    }
}
