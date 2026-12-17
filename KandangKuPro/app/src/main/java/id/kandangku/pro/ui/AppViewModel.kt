package id.kandangku.pro.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.kandangku.pro.App
import id.kandangku.pro.data.AppSettings
import id.kandangku.pro.data.Backup
import id.kandangku.pro.data.Snapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    val repo = app.repository

    /** null berarti masih memuat. */
    val data = repo.observe().stateIn(viewModelScope, SharingStarted.Eagerly, null as Snapshot?)

    var settings by mutableStateOf(app.settings.load())
        private set
    var message by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
        private set

    fun updateSettings(value: AppSettings) {
        app.settings.save(value)
        settings = value
    }

    /** Menjalankan pekerjaan basis data/berkas di latar belakang dengan pesan yang jelas. */
    fun run(success: String? = null, onDone: () -> Unit = {}, work: () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(work) }
            busy = false
            result.onSuccess { if (success != null) message = success; onDone() }
                .onFailure { e ->
                    val text = e.message.orEmpty()
                    message = when {
                        "UNIQUE" in text -> "Kode/nama tersebut sudah dipakai."
                        "FOREIGN KEY" in text -> "Data masih memiliki riwayat terkait, tidak bisa dihapus."
                        else -> "Gagal: $text"
                    }
                }
        }
    }

    fun importPhoto(uri: Uri, onReady: (String) -> Unit) {
        var name = ""
        run(onDone = { onReady(name) }) {
            val resolver = app.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1280) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }
                ?: error("Foto tidak dapat dibaca.")
            name = "${UUID.randomUUID()}.jpg"
            File(Backup.photoDir(app), name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        }
    }
}
