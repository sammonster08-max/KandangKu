@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package id.kandangku.pro.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import id.kandangku.pro.data.Backup
import id.kandangku.pro.data.Snapshot
import id.kandangku.pro.domain.Rules
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun Empty(text: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Pets, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(12.dp))
        Text(text, textAlign = TextAlign.Center)
    }
}

@Composable
fun InfoCard(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val base = modifier.fillMaxWidth()
    Card(if (onClick != null) base.clickable(onClick = onClick) else base) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Confirm(title: String, text: String, yes: String = "Ya", onDismiss: () -> Unit, onYes: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onYes() }) { Text(yes) } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@Composable
fun Photo(name: String, modifier: Modifier) {
    val context = LocalContext.current
    val image = remember(name) {
        if (name.isBlank()) null else BitmapFactory.decodeFile(File(Backup.photoDir(context), name).path,
            BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
    }
    if (image != null) Image(image, "Foto sapi", modifier, contentScale = ContentScale.Crop)
    else Icon(Icons.Default.Pets, "Belum ada foto", modifier, tint = MaterialTheme.colorScheme.secondary)
}

/** Kolom pilihan dengan menu turun. options = pasangan nilai ke label. */
@Composable
fun Dropdown(label: String, value: String, options: List<Pair<String, String>>, clearable: Boolean = false, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        OutlinedButton({ open = true }, Modifier.fillMaxWidth()) {
            Text("$label: ${options.firstOrNull { it.first == value }?.second ?: "pilih"}", Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(open, { open = false }) {
            if (clearable) DropdownMenuItem({ Text("(tidak dipilih)") }, { onChange(""); open = false })
            if (options.isEmpty()) DropdownMenuItem({ Text("Belum ada data") }, { open = false })
            options.forEach { (key, text) -> DropdownMenuItem({ Text(text) }, { onChange(key); open = false }) }
        }
    }
}

@Composable
fun DateInput(label: String, value: String, format: String, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton({ open = true }, Modifier.weight(1f)) {
            Icon(Icons.Default.CalendarMonth, null)
            Spacer(Modifier.width(8.dp))
            Text("$label: ${if (value.isBlank()) "pilih tanggal" else Rules.formatDate(value, format)}", Modifier.weight(1f))
        }
        if (value.isNotBlank()) IconButton({ onChange("") }) { Icon(Icons.Default.Clear, "Hapus tanggal") }
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Rules.parseDate(value)?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let {
                        val date: LocalDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        onChange(date.toString())
                    }
                    open = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton({ open = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}

@Composable
fun FormField(field: Field, value: String, data: Snapshot, vm: AppViewModel, onChange: (String) -> Unit) {
    val format = vm.settings.dateFormat
    when (field.kind) {
        Kind.DATE -> DateInput(field.label, value, format, onChange)
        Kind.CHOICE -> Dropdown(field.label, value, field.options.map { it to it }, !field.required, onChange)
        Kind.CATTLE -> Dropdown(field.label, value,
            data.cattle.filter { (!it.archived) || it.id.toString() == value }.map { it.id.toString() to data.cattleName(it.id) },
            !field.required, onChange)
        Kind.FEED -> Dropdown(field.label, value, data.feedTypes.map { it.id.toString() to "${it.name} (${it.unit})" }, false, onChange)
        Kind.PHOTO -> {
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                if (uri != null) vm.importPhoto(uri, onChange)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Photo(value, Modifier.size(88.dp))
                Spacer(Modifier.width(12.dp))
                OutlinedButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Pilih foto") }
                if (value.isNotBlank()) TextButton({ onChange("") }) { Text("Hapus") }
            }
        }
        else -> OutlinedTextField(
            value, onChange, Modifier.fillMaxWidth(),
            label = { Text(field.label + if (field.required) " *" else "") },
            singleLine = field.kind != Kind.MULTI,
            keyboardOptions = KeyboardOptions(keyboardType = when (field.kind) {
                Kind.DECIMAL -> KeyboardType.Decimal
                Kind.INTEGER, Kind.MONEY -> KeyboardType.Number
                else -> KeyboardType.Text
            }),
            supportingText = if (field.kind == Kind.MONEY) {
                { Text(Rules.parseMoney(value)?.let { Rules.rupiah(it) } ?: "Angka saja, contoh 1500000") }
            } else null,
        )
    }
}
