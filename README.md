# KandangKu

Aplikasi manajemen peternakan sapi berbahasa Indonesia. Repositori ini berisi PWA awal di root dan aplikasi Android native pada folder `android/`.

## Aplikasi Android native

Versi Android menggunakan Kotlin dan SQLite lokal (`kandangku.db`). Setelah APK terpasang, fitur pencatatan dan pengingat berjalan tanpa internet, akun, Firebase, atau server. Minimum Android 8 (API 26).

**Fitur yang sudah tersedia**

- Dashboard populasi, jenis kelamin, status bunting, jadwal birahi/kelahiran terdekat, dan program penggemukan.
- Tambah, ubah, dan hapus data sapi beserta identitas, ras, tanggal lahir, berat, asal, harga, program, dan catatan kesehatan.
- Catatan birahi, IB, pemeriksaan kebuntingan, kelahiran, pertumbuhan, kesehatan, pakan, dan transaksi keuangan.
- Perhitungan siklus birahi 21 hari, pemeriksaan kebuntingan 35 hari setelah IB, serta perkiraan kelahiran 283 hari setelah IB; tanggal perkiraan kelahiran dapat disesuaikan.
- Halaman pemantauan per sapi menampilkan perkiraan birahi berikutnya, status hasil pemeriksaan kebuntingan, usia sejak IB, dan perkiraan kelahiran. Ini adalah perhitungan dari catatan, bukan deteksi fisik atau diagnosis.
- Catatan kelahiran otomatis membuat data pedet jika jenis kelamin dan berat lahir diisi.
- Kalender ringkas jadwal mendatang, notifikasi lokal, ekspor CSV, serta backup dan pemulihan JSON.
- Ikon aplikasi khusus dan database persisten lokal.

**Belum tersedia pada versi ini**

- Foto sapi, grafik pertumbuhan dan perhitungan ADG.
- Tampilan kalender harian/mingguan/bulanan dan laporan keuangan bulanan.
- Pengingat berulang untuk jadwal penimbangan/pakan serta pengaturan waktu pengingat.
- Validasi lanjutan untuk status kebuntingan/kelahiran dan alur pedet kembar.
- APK rilis bertanda tangan. Workflow saat ini menghasilkan APK debug yang dapat dipasang untuk uji coba.

## Struktur Android

```text
android/
  app/
    src/main/AndroidManifest.xml
    src/main/java/id/kandangku/app/
      MainActivity.kt
      KandangDatabase.kt
      CattleMath.kt
      ReminderReceiver.kt
    src/main/res/
    src/test/
  build.gradle
  settings.gradle
  gradle.properties
.github/workflows/android-apk.yml
```

## Mendapatkan APK tanpa komputer

Setelah perubahan ini tersedia di GitHub:

1. Buka repositori KandangKu di aplikasi GitHub atau browser Android, pilih **Actions**, lalu workflow **Build KandangKu Android APK**.
2. Jalankan workflow lewat **Run workflow**. Workflow juga otomatis berjalan setelah perubahan pada folder `android/` didorong.
3. Setelah workflow selesai, buka run tersebut dan unduh artifact **KandangKu-debug-apk**.
4. Ekstrak artifact, buka `app-debug.apk`, lalu izinkan pemasangan aplikasi dari sumber tersebut jika Android memintanya.

APK belum dibuat langsung di lingkungan pengembangan ini karena Android SDK/Gradle tidak tersedia. Build otomatis GitHub Actions di atas adalah jalur yang disediakan untuk menghasilkan APK uji coba.

## Build dan test Android

Dengan JDK 17, Android SDK 35, dan Gradle 8.9:

```sh
gradle -p android testDebugUnitTest assembleDebug
```

APK debug akan berada di `android/app/build/outputs/apk/debug/app-debug.apk`.
