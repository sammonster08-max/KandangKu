package id.kandangku.pro.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.kandangku.pro.BuildConfig
import id.kandangku.pro.data.Backup
import id.kandangku.pro.data.Snapshot
import id.kandangku.pro.domain.Agenda
import id.kandangku.pro.domain.Rules
import id.kandangku.pro.report.Reports
import java.time.LocalDate

@Composable
fun Calendar(vm: AppViewModel, data: Snapshot, go: (String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf("") }
    val format = vm.settings.dateFormat
    val today = LocalDate.now().toString()
    val all = Agenda.build(data)
    val shown = if (selected.isBlank()) all.filter { it.date >= LocalDate.now().minusDays(30).toString() }
        else all.filter { it.date == selected }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            DateInput("Tanggal", selected, format) { selected = it }
            Button({ go("form/reminder") }, Modifier.fillMaxWidth()) { Text("Tambah pengingat") }
            OutlinedButton({ go("list/reminder") }, Modifier.fillMaxWidth()) { Text("Kelola pengingat") }
            Text("Tanggal birahi dan kelahiran hanya perkiraan.", style = MaterialTheme.typography.bodySmall)
        }
        if (shown.isEmpty()) item { Empty("Tidak ada agenda.") }
        items(shown) { item ->
            val state = when { item.date < today -> "Terlewat"; item.date == today -> "Hari ini"; else -> "Akan datang" }
            InfoCard(item.title, "${Rules.formatDate(item.date, format)} | ${item.type} | $state",
                onClick = item.cattleId?.let { id -> { go("detail/$id") } })
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun ReportScreen(vm: AppViewModel, data: Snapshot) {
    var type by rememberSaveable { mutableStateOf("Populasi") }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var cattle by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val format = vm.settings.dateFormat
    val report = Reports.build(type, data, from, to, cattle.toLongOrNull())
    val farm = data.profile?.farmName ?: "KandangKu Pro"
    val period = "Periode: ${from.ifBlank { "awal" }} s.d. ${to.ifBlank { "sekarang" }}"

    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) vm.run("CSV disimpan.") { context.contentResolver.openOutputStream(uri, "wt")!!.use { Reports.writeCsv(report, it) } }
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        if (uri != null) vm.run("PDF disimpan.") { context.contentResolver.openOutputStream(uri, "wt")!!.use { Reports.writePdf(report, farm, period, it) } }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Dropdown("Laporan", type, Reports.TYPES.map { it to it }) { type = it }
            Dropdown("Sapi", cattle, data.cattle.map { it.id.toString() to data.cattleName(it.id) }, true) { cattle = it }
            if (type != "Populasi") {
                DateInput("Dari", from, format) { from = it }
                DateInput("Sampai", to, format) { to = it }
            }
            if (from.isNotBlank() && to.isNotBlank() && from > to)
                Text("Tanggal 'Dari' melewati 'Sampai'.", color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ csv.launch("laporan-${type.lowercase()}.csv") }, Modifier.weight(1f)) { Text("Ekspor CSV") }
                Button({ pdf.launch("laporan-${type.lowercase()}.pdf") }, Modifier.weight(1f)) { Text("Ekspor PDF") }
            }
            report.summary.forEach { Text(it) }
        }
        if (report.rows.isEmpty()) item { Empty("Tidak ada data pada pilihan ini.") }
        items(report.rows) { row ->
            InfoCard(row.first(), report.header.drop(1).zip(row.drop(1)).joinToString("\n") { "${it.first}: ${it.second}" })
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, go: (String) -> Unit) {
    val context = LocalContext.current
    val s = vm.settings
    var ask by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings(vm.settings.copy(notifications = granted))
        if (!granted) vm.message = "Izin notifikasi ditolak. Aktifkan lewat pengaturan aplikasi di HP."
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button({ go("form/profile") }, Modifier.fillMaxWidth()) { Text("Profil peternakan") }
        Dropdown("Tema", s.theme, listOf("Sistem", "Terang", "Gelap").map { it to it }) { vm.updateSettings(s.copy(theme = it)) }
        Dropdown("Format tanggal", s.dateFormat, listOf("dd MMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd").map { it to Rules.formatDate(LocalDate.now().toString(), it) }) {
            vm.updateSettings(s.copy(dateFormat = it))
        }
        Dropdown("Satuan pakan bawaan", s.feedUnit, listOf("kg", "ikat", "karung", "liter").map { it to it }) { vm.updateSettings(s.copy(feedUnit = it)) }
        Dropdown("Siklus birahi", "${s.cycleDays}", (18..24).map { "$it" to "$it hari" }) { vm.updateSettings(s.copy(cycleDays = it.toInt())) }
        Dropdown("Lama bunting", "${s.gestationDays}", (270..295).map { "$it" to "$it hari" }) { vm.updateSettings(s.copy(gestationDays = it.toInt())) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(s.notifications, { on ->
                if (on && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else vm.updateSettings(s.copy(notifications = on))
            })
            Spacer(Modifier.width(8.dp))
            Text("Notifikasi agenda")
        }
        Text("Waktu notifikasi bisa bergeser beberapa jam karena penghemat baterai HP.", style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        OutlinedButton({ go("backup") }, Modifier.fillMaxWidth()) { Text("Backup & Restore") }
        OutlinedButton({ vm.run("Data contoh ditambahkan.") { vm.repo.addSample() } }, Modifier.fillMaxWidth()) { Text("Tambah data contoh") }
        OutlinedButton({ ask = "sample" }, Modifier.fillMaxWidth()) { Text("Hapus data contoh") }
        TextButton({ ask = "all" }, Modifier.fillMaxWidth()) { Text("Hapus seluruh data") }
        HorizontalDivider()
        Text("KandangKu Pro ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
        Text("Data disimpan hanya di HP ini dan tidak dikirim ke server.")
        Text("Catatan kesehatan bukan pengganti pemeriksaan dokter hewan.")
    }
    if (ask == "sample") Confirm("Hapus data contoh?", "Semua sapi berkode CTH- beserta riwayatnya dihapus.", "Hapus", { ask = "" }) {
        vm.run("Data contoh dihapus.") { vm.repo.removeSample() }
    }
    if (ask == "all") Confirm("Hapus SELURUH data?", "Tidak bisa dibatalkan. Sebaiknya backup dahulu.", "Hapus semua", { ask = "" }) {
        vm.run("Seluruh data dihapus.") { Backup.clearAll(context, vm.repo.db) }
    }
}

@Composable
fun BackupScreen(vm: AppViewModel) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<String?>(null) }
    var summary by remember { mutableStateOf("") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) vm.run("Cadangan disimpan.") {
            val text = Backup.export(context, vm.repo.db)
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            var text = ""
            var info = ""
            vm.run(onDone = { summary = info; pending = text }) {
                text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                info = Backup.inspect(text)
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Simpan cadangan secara berkala ke folder Download atau penyimpanan lain.")
        Button({ export.launch("kandangku-${LocalDate.now()}.json") }, Modifier.fillMaxWidth(), enabled = !vm.busy) { Text("Ekspor cadangan") }
        OutlinedButton({ pick.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
            Modifier.fillMaxWidth(), enabled = !vm.busy) { Text("Pulihkan dari cadangan") }
        Text("Berkas cadangan tidak dienkripsi. Simpan di tempat aman.", style = MaterialTheme.typography.bodySmall)
    }
    pending?.let { text ->
        Confirm("Timpa data sekarang?", "$summary\n\nSeluruh data di aplikasi akan diganti.", "Timpa", { pending = null }) {
            vm.run("Data berhasil dipulihkan.") { Backup.restore(context, vm.repo.db, text) }
        }
    }
}
