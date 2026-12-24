# Project-one-UI- (Android Launcher)

Custom Android Launcher terinspirasi dari konsep minimalist UI (Niagara Launcher style) yang dibangun menggunakan **Kotlin** dan **Jetpack Compose**.

---

## 🚀 Pengembangan Tahap 7 (v0.4.0)

Fitur-fitur utama yang telah diimplementasikan pada Tahap 7:

1. **Folder Favorit (Swipe-Right)**
   - Geser ke kanan pada item aplikasi favorit untuk membuka popup folder/pintasan cepat (akses setelan aplikasi, Google Play Store, dll).
2. **Kalkulator Cepat di Search Bar**
   - Mengetik ekspresi matematika (`+`, `-`, `*`, `/`) di bilah pencarian langsung menampilkan hasil kalkulasi secara instan di dalam card.
3. **Menu Pengaturan Launcher (Settings Dialog)**
   - Kustomisasi nama pengguna / sapaan waktu dinamis.
   - Pengaturan ukuran jam (`sp`) dan ukuran ikon (`dp`).
   - Ketajaman scrim wallpaper.
   - Pemulihan aplikasi tersembunyi (hidden apps).
4. **Crash Handler & Global Exception**
   - Menangkap error tak terduga dengan `CrashActivity` agar launcher tidak mengalami *force close* secara senyap.
5. **CI/CD & Dual APK Workflow**
   - Otomatisasi GitHub Actions untuk build Debug dan Release APK dengan signed release keystore.
   - Konfigurasi `local.properties` dan `ANDROID_HOME` yang handal.

---

## 🛠️ Tech Stack
- **Bahasa:** Kotlin
- **UI Framework:** Jetpack Compose & Material 3
- **Build System:** Gradle (Kotlin DSL)
- **CI/CD:** GitHub Actions
