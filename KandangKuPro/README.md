# KandangKu Pro 1.0.0

Manajemen peternakan sapi, offline. Kotlin, Jetpack Compose, Material 3, Room, WorkManager. Android 8.0 (API 26) ke atas.

> STATUS: kode ini BELUM PERNAH dikompilasi penuh atau dicoba di HP. APK baru ada setelah langkah build di bawah berhasil.

## Cara 1: Build lewat GitHub (cukup dari HP, pakai browser)
1. Daftar/masuk di github.com, buat repository baru (boleh Private), centang "Add a README file".
2. Di repository: Add file > Upload files > pilih `KandangKuPro.zip` (jangan diekstrak) > Commit changes.
3. Add file > Create new file. Nama file: `.github/workflows/build.yml`. Tempel isi file `build.yml` > Commit changes.
4. Buka tab Actions > "Build APK", tunggu selesai (perkiraan 5-10 menit).
5. Bila centang hijau: buka hasil build > bagian Artifacts > unduh `KandangKuPro-APK` > ekstrak > ketuk `KandangKuPro.apk` > izinkan "Instal aplikasi tidak dikenal".
6. Bila tanda silang merah: buka langkah "Tes dan build", salin pesan galat (baris berawalan `e:` atau `What went wrong`) dan kirim ke Claude.

## Cara 2: Android Studio (komputer)
Buka folder `KandangKuPro`, tunggu Gradle Sync, lalu Build > Build APK(s). Hasil: `app/build/outputs/apk/debug/app-debug.apk`.
Lewat terminal (Gradle 8.11.1, JDK 17, Android SDK 35): `gradle testDebugUnitTest assembleDebug`.

## Catatan APK debug
APK ini ditandatangani dengan kunci debug. Kunci di GitHub berbeda pada tiap build, sehingga versi baru tidak bisa menimpa versi lama:
**ekspor cadangan dulu**, hapus aplikasi, pasang versi baru, lalu pulihkan. Untuk rilis tetap, buat keystore sendiri (Android Studio > Generate Signed APK).

## Struktur
    settings.gradle.kts, build.gradle.kts, gradle.properties
    app/build.gradle.kts
    app/src/main/AndroidManifest.xml
    app/src/main/res/            ikon adaptif, tema, string
    app/src/main/java/id/kandangku/pro/
      App.kt, MainActivity.kt
      data/    Entities, Database (DAO + migrasi), Repository, Settings, Backup
      domain/  Rules, Agenda
      notif/   ReminderWorker
      report/  Reports (CSV, PDF)
      ui/      AppRoot (navigasi), AppViewModel, Forms (semua formulir), Screens, MoreScreens, Components, Theme
    app/src/test/                tes aturan bisnis

Arsitektur MVVM: Compose UI -> AppViewModel -> Repository -> Room DAO.

## Keputusan desain
- Menu pada formulir dibuat dari deskripsi modul (`ui/Forms.kt`) agar seragam.
- Tanggal ISO `yyyy-MM-dd`, Rupiah `Long`.
- Skema database versi 1; belum ada migrasi yang perlu dijalankan. Perubahan skema berikutnya harus menambah `Migration` di `Database.kt`.
- Satuan bobot tetap kg; pengaturan satuan berlaku untuk pakan.
- Tidak ada izin internet yang dideklarasikan aplikasi.

## Daftar fitur (kode sudah ditulis, BELUM diuji di HP)
Dashboard, data sapi + foto + arsip, timbang + grafik, birahi, IB/kawin, kebuntingan, kelahiran, kesehatan, vaksin/obat cacing,
pakan + stok + pembelian, keuangan, kalender + notifikasi, laporan CSV/PDF, backup/restore, pengaturan, data contoh.

## Checklist pengujian di HP
- [ ] Build sukses, APK terpasang, lima tab bisa dibuka
- [ ] Tambah/edit/lihat/arsipkan sapi; kode duplikat ditolak
- [ ] Sapi dengan riwayat tidak bisa dihapus
- [ ] Data tetap ada setelah aplikasi ditutup dan HP dimulai ulang; mode pesawat
- [ ] Birahi, IB, kebuntingan (label perkiraan), kelahiran, kesehatan tersimpan
- [ ] Pengingat aktif/nonaktif; notifikasi muncul; tanggal sesuai zona lokal
- [ ] Stok pakan bertambah/berkurang benar; Rupiah dan laporan periode benar
- [ ] Ekspor cadangan, pulihkan pada instalasi baru, konfirmasi muncul
- [ ] CSV dan PDF bisa dibuka
- [ ] Ikon launcher tampil benar; tema terang/gelap; layar kecil
