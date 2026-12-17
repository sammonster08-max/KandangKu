package id.kandangku.pro.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import id.kandangku.pro.R
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import id.kandangku.pro.data.Snapshot
import id.kandangku.pro.domain.Agenda
import id.kandangku.pro.domain.Rules
import java.time.LocalDate

@Composable
fun Dashboard(vm: AppViewModel, data: Snapshot, go: (String) -> Unit) {
    val today = LocalDate.now().toString()
    val active = data.cattle.filter { it.status == "Aktif" && !it.archived }
    val agenda = Agenda.build(data)
    val month = data.txns.filter { it.date.startsWith(today.take(7)) }
    val income = month.filter { it.type == "Pemasukan" }.sumOf { it.amountRupiah }
    val expense = month.filter { it.type == "Pengeluaran" }.sumOf { it.amountRupiah }
    val format = vm.settings.dateFormat

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Box(Modifier.fillMaxWidth().padding(top = 4.dp).aspectRatio(1.875f).clip(RoundedCornerShape(20.dp))) {
                Image(painterResource(R.drawable.banner_kandang), "Ilustrasi kandang dan sapi",
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Column(Modifier.align(Alignment.TopStart).padding(14.dp)) {
                    Text(data.profile?.farmName ?: "Selamat datang", style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, color = Color(0xFF123D2A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Rules.formatDate(today, "EEEE, dd MMMM yyyy"), style = MaterialTheme.typography.bodyMedium, color = Color(0xFF203027))
                }
            }
            if (data.profile == null) TextButton({ go("form/profile") }) { Text("Isi profil kandang") }
        }
        item {
            val stats = listOf(
                "Sapi aktif" to active.size, "Jantan" to active.count { it.sex == "Jantan" },
                "Betina" to active.count { it.sex == "Betina" }, "Bunting" to Agenda.pregnant(data).size,
                "Jadwal birahi" to agenda.count { it.type == "Birahi" && it.date >= today },
                "Perkiraan lahir" to agenda.count { it.type == "Kelahiran" },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (label, value) ->
                            Card(Modifier.weight(1f)) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("$value", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            InfoCard("Keuangan bulan ini",
                "Masuk ${Rules.rupiah(income)}\nKeluar ${Rules.rupiah(expense)}\nSelisih ${Rules.rupiah(income - expense)}",
                onClick = { go("list/finance") })
            if (income + expense > 0) Column {
            val max = maxOf(income, expense, 1L).toFloat()
            LinearProgressIndicator({ income / max }, Modifier.fillMaxWidth().padding(top = 6.dp))
            LinearProgressIndicator({ expense / max }, Modifier.fillMaxWidth().padding(top = 4.dp), color = MaterialTheme.colorScheme.tertiary)
            }
        }
        item {
            val menu = listOf(
                Triple("Timbang", "list/weight", Icons.Default.MonitorWeight),
                Triple("Birahi", "list/heat", Icons.Default.Favorite),
                Triple("IB / Kawin", "list/breeding", Icons.Default.Science),
                Triple("Kebuntingan", "list/pregnancy", Icons.Default.PregnantWoman),
                Triple("Kelahiran", "list/birth", Icons.Default.ChildCare),
                Triple("Kesehatan", "list/health", Icons.Default.MedicalServices),
                Triple("Vaksin & cacing", "list/vaccine", Icons.Default.Vaccines),
                Triple("Pakan", "feed", Icons.Default.Grass),
                Triple("Keuangan", "list/finance", Icons.Default.Payments),
                Triple("Backup & Restore", "backup", Icons.Default.Backup),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                menu.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (label, route, icon) ->
                            Card(Modifier.weight(1f).clickable { go(route) }) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Text(label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Text("Agenda hari ini & terlambat (7 hari)", style = MaterialTheme.typography.titleLarge) }
        val due = agenda.filter { it.date <= today && it.date >= LocalDate.now().minusDays(7).toString() }
        if (due.isEmpty()) item { Empty("Tidak ada agenda hari ini.") }
        items(due) { InfoCard(it.title, "${Rules.formatDate(it.date, format)} | ${it.type}", onClick = { go("calendar") }) }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun ListScreen(vm: AppViewModel, data: Snapshot, module: Module, cattleId: Long, go: (String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var rows = module.rows(data, vm.settings)
    if (cattleId > 0) rows = rows.filter { it.cattleId == cattleId }
    if (module.key == "cattle") {
        val ids = data.cattle.filter { it.archived == showArchived }.map { it.id }.toSet()
        rows = rows.filter { it.id in ids }
    }
    if (search.isNotBlank()) rows = rows.filter { "${it.title} ${it.subtitle}".contains(search, true) }
    var deleting by remember { mutableStateOf<Row?>(null) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), label = { Text("Cari") }, singleLine = true)
            Button({ go("form/${module.key}?cattle=$cattleId") }, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Tambah") }
            if (module.key == "cattle") Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(showArchived, { showArchived = it })
                Spacer(Modifier.width(8.dp))
                Text("Tampilkan arsip")
            }
            if (module.note.isNotBlank()) Text(module.note, style = MaterialTheme.typography.bodySmall)
        }
        if (module.key == "weight" && cattleId > 0) item { WeightChart(data, cattleId) }
        if (rows.isEmpty()) item { Empty("Belum ada data. Tekan Tambah untuk mengisi.") }
        items(rows, key = { it.id }) { row ->
            Column {
                InfoCard(row.title, row.subtitle, onClick = {
                    when {
                        module.key == "cattle" -> go("detail/${row.id}")
                        module.key == "feedbuy" -> Unit
                        else -> go("form/${module.key}?id=${row.id}")
                    }
                })
                if (module.delete != null && module.key != "cattle")
                    TextButton({ deleting = row }, Modifier.align(Alignment.End)) { Text("Hapus") }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    deleting?.let { row ->
        Confirm("Hapus catatan?", "${row.title}\nTindakan ini tidak bisa dibatalkan.", "Hapus", { deleting = null }) {
            vm.run("Data dihapus.") { module.delete?.invoke(vm.repo, row.id) }
        }
    }
}

private val mapSaver = Saver<Map<String, String>, ArrayList<String>>(
    save = { map -> ArrayList(map.entries.flatMap { listOf(it.key, it.value) }) },
    restore = { list -> list.chunked(2).associate { it[0] to it[1] } },
)

@Composable
fun FormScreen(vm: AppViewModel, data: Snapshot, module: Module, id: Long, cattleId: Long, done: () -> Unit) {
    val fields = module.fields(vm.settings)
    var values by rememberSaveable(stateSaver = mapSaver) {
        val stored = module.values(data, id)
        val start = if (stored.isNotEmpty()) stored else fields.associate { it.key to it.default } +
            (if (cattleId > 0) mapOf("cattleId" to "$cattleId") else emptyMap())
        mutableStateOf(start)
    }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text((if (id == 0L) "Tambah " else "Edit ") + module.title, style = MaterialTheme.typography.titleLarge)
        if (module.note.isNotBlank()) Text(module.note, style = MaterialTheme.typography.bodySmall)
        fields.forEach { field ->
            FormField(field, values[field.key].orEmpty(), data, vm) { values = values + (field.key to it) }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button({
            error = validate(fields, values)
            if (error == null) vm.run("Tersimpan.", done) { module.save(vm.repo, id, values, vm.settings) }
        }, Modifier.fillMaxWidth(), enabled = !vm.busy) { Text("Simpan") }
        TextButton(done, Modifier.fillMaxWidth()) { Text("Batal") }
    }
}

@Composable
fun WeightChart(data: Snapshot, cattleId: Long) {
    val points = data.weights.filter { it.cattleId == cattleId }.sortedBy { it.date }
    if (points.size < 2) {
        Text("Grafik bobot muncul setelah ada minimal 2 kali timbang.", style = MaterialTheme.typography.bodySmall)
        return
    }
    val days = points.map { Rules.parseDate(it.date)?.toEpochDay() ?: 0L }
    val low = points.minOf { it.weightKg }
    val high = points.maxOf { it.weightKg }
    val color = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text("Grafik bobot: ${Rules.number(low)} - ${Rules.number(high)} kg")
            Canvas(Modifier.fillMaxWidth().height(160.dp).padding(8.dp)) {
                val span = (days.last() - days.first()).coerceAtLeast(1L).toFloat()
                val range = (high - low).coerceAtLeast(1.0)
                val offsets = points.indices.map { i ->
                    Offset((days[i] - days.first()) / span * size.width,
                        size.height - ((points[i].weightKg - low) / range).toFloat() * size.height)
                }
                offsets.zipWithNext().forEach { (a, b) -> drawLine(color, a, b, strokeWidth = 5f) }
                offsets.forEach { drawCircle(accent, 8f, it) }
            }
        }
    }
}

@Composable
fun Detail(vm: AppViewModel, data: Snapshot, id: Long, go: (String) -> Unit, back: () -> Unit) {
    val cow = data.cattle.firstOrNull { it.id == id }
    if (cow == null) {
        Empty("Data sapi tidak ditemukan.")
        return
    }
    var ask by remember { mutableStateOf("") }
    val format = vm.settings.dateFormat
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Photo(cow.photoUri, Modifier.fillMaxWidth().height(200.dp))
        Text(data.cattleName(id), style = MaterialTheme.typography.headlineSmall)
        listOf(
            "Jenis/ras" to cow.breed, "Kelamin" to cow.sex,
            "Lahir" to Rules.formatDate(cow.birthDate, format) + if (cow.birthDateEstimated) " (perkiraan)" else "",
            "Warna/ciri" to cow.colorMarks, "Asal" to cow.origin,
            "Dibeli" to Rules.formatDate(cow.purchaseDate, format),
            "Harga beli" to (cow.purchasePrice?.let { Rules.rupiah(it) } ?: "-"),
            "Status" to cow.status + if (cow.archived) " (arsip)" else "", "Catatan" to cow.notes,
        ).forEach { (label, value) -> Text("$label: ${value.ifBlank { "-" }}") }
        WeightChart(data, id)
        listOf("weight", "heat", "breeding", "pregnancy", "birth", "health", "vaccine").forEach { key ->
            val module = MODULES.getValue(key)
            val count = module.rows(data, vm.settings).count { it.cattleId == id }
            FilledTonalButton({ go("list/$key?cattle=$id") }, Modifier.fillMaxWidth()) { Text("${module.title} ($count)") }
        }
        Button({ go("form/cattle?id=$id") }, Modifier.fillMaxWidth()) { Text("Edit data") }
        OutlinedButton({ ask = "archive" }, Modifier.fillMaxWidth()) { Text(if (cow.archived) "Pulihkan dari arsip" else "Arsipkan") }
        TextButton({ ask = "delete" }, Modifier.fillMaxWidth()) { Text("Hapus permanen") }
    }
    if (ask == "archive") Confirm("Ubah arsip?", "Riwayat sapi tetap tersimpan.", onDismiss = { ask = "" }) {
        vm.run("Status arsip diubah.") { vm.repo.db.cattle().update(cow.copy(archived = !cow.archived)) }
    }
    if (ask == "delete") Confirm("Hapus permanen?", "Hanya sapi tanpa riwayat yang bisa dihapus.", "Hapus", { ask = "" }) {
        vm.run("Sapi dihapus.", back) { MODULES.getValue("cattle").delete!!.invoke(vm.repo, id) }
    }
}
