# <img src="docs/assets/ic_gymtracker_mark.svg" width="36" height="36" align="top" alt="MFit" /> MFit

## Overview

MFit is an offline-first workout tracker for Android and iOS written in Kotlin with Jetpack Compose and Compose Multiplatform (Material 3). It provides set logging, custom weekly split scheduling, background rest timers, and local strength progression analytics with zero network dependency required for daily use.

## Core Features

- **Schedule-Aware Streak Tracking**: Evaluates workout consistency against the user's 7-day weekly split. Scheduled rest days are skipped automatically, and streaks reset only after missing two consecutive scheduled workout days.
- **Epley e1RM Progression Analytics**: Computes estimated one-rep max (`weight * (1 + reps / 30)`) per set and plots historical strength curves with percentage gain/loss badges.
- **2D Anatomical Muscle Heatmap**: Maps logged exercises to primary and secondary muscle groups across front and back body silhouettes rendered via Compose `Canvas`.
- **Background Rest Timer with Audio Ducking**: Runs countdown timers with local completion alerts (`60s` warmup, `120s` normal set, `180s` final set) using Android Foreground Service / `AlarmManager` (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) and iOS `UNUserNotificationCenter` / `AVAudioSession` (`DuckOthers` + `NotifyOthersOnDeactivation`), lowering background music briefly and restoring volume after playback or dismissal.
- **Multi-Provider Account Linking**: Links Google and Email credentials onto a single persistent user ID (`uid`) via DataStore Preferences so local Room records remain unified across providers. On iOS (or builds without Firebase config), offline-first mode and email OTP verification work locally without requiring Firebase.
- **New-User Interactive Tutorial**: Guides newly registered accounts once through a 10-step (`1/10`–`10/10`) spotlight walkthrough covering Streak, Today's Plan, Weekly Plan, Workout logging, and Stats. Returning logins and offline-only users skip the tutorial automatically, and completion state persists in DataStore.
- **Offline JSON Backup & Restore**: Exports and imports the full local database (`user_profile`, `workout_plan`, `exercise_history`, `workout_session`, and `workout_set`) as a versioned JSON document via Android Storage Access Framework or iOS Share Sheet / Files (`UIDocumentPickerViewController`).

## Installation / Cara Instalasi

### 1. Android (`.apk`)

> Membutuhkan Android 8.0 (API 26) atau lebih baru.

#### Tahap 1 — Download
- Buka halaman [GitHub Releases](https://github.com/Mulocoolbot/Gym-Tracker/releases), lalu unduh file **`MFit.apk`** pada rilis terbaru (tersedia juga `MFit-debug.apk` khusus untuk kebutuhan debugging/pengujian).
- Jika ingin mencoba versi pengembangan terbaru sebelum rilis resmi, buka tab [GitHub Actions — MFit CI & Release](https://github.com/Mulocoolbot/Gym-Tracker/actions/workflows/android.yml), pilih *workflow run* terbaru yang sukses, unduh artefak **`MFit-APKs`**, lalu ekstrak file `.zip` tersebut untuk mengambil `MFit.apk`.

#### Tahap 2 — Persiapan & Pengizinan di Luar Google Play Store
- **Izinkan sumber instalasi luar:** Buka **Settings** -> **Apps** -> **Special app access** -> **Install unknown apps** (*Instal aplikasi yang tidak dikenal*), pilih browser atau aplikasi File Manager yang Anda gunakan untuk mengunduh/membuka APK, lalu nyalakan **Allow from this source** (*Izinkan dari sumber ini*). Pada sebagian besar ponsel Android, pop-up menuju pengaturan ini juga otomatis muncul saat file `.apk` pertama kali diketuk.
- **Jika muncul peringatan Google Play Protect:** Ketuk **More details** (*Detail selengkapnya*), lalu pilih **Install anyway** (*Tetap instal*). Peringatan ini wajar muncul karena file `MFit.apk` diunduh langsung dari GitHub Releases, bukan melalui distribusi Google Play Store.

#### Tahap 3 — Proses Instalasi & Setup Awal
1. Ketuk file **`MFit.apk`** yang sudah terunduh, tekan **Install** (*Instal*), lalu pilih **Open** (*Buka*) untuk menjalankan **MFit**.
2. Saat muncul permintaan izin **Notifikasi**, pilih **Allow** (*Izinkan*) agar hitung mundur **Rest Timer** dan tampilan **Live Status bar** tetap berjalan normal di latar belakang ketika Anda berpindah aplikasi atau mengunci layar.

---

### 2. iOS (`.ipa` — Sideloading di Luar App Store)

> Membutuhkan iOS 15.0 atau lebih baru (fitur Live Activities & Dynamic Island membutuhkan iOS 16.1+ pada perangkat yang mendukung).

#### Tahap 1 — Download
- Buka halaman [GitHub Releases](https://github.com/Mulocoolbot/Gym-Tracker/releases) melalui komputer (Windows/macOS) atau iPhone, lalu unduh file **`MFit-ios-unsigned.ipa`** dari rilis terbaru.
- Untuk mencoba build pengembangan terbaru dari cabang kerja, buka tab [GitHub Actions — MFit iOS CI & Release](https://github.com/Mulocoolbot/Gym-Tracker/actions/workflows/ios.yml), pilih *workflow run* terbaru yang sukses, unduh artefak **`MFit-iOS-Unsigned-IPA`**, lalu ekstrak file `.zip` tersebut terlebih dahulu hingga mendapatkan file `MFit-ios-unsigned.ipa`.

#### Tahap 2 — Persiapan & Pengizinan di Luar App Store
- **Kenapa perlu Sideloading:** MFit belum dipublikasikan di Apple App Store dan file `MFit-ios-unsigned.ipa` didistribusikan tanpa sertifikat toko (*unsigned*). Karena itu, pemasangan dilakukan menggunakan alat bantu *sideloading* seperti **Sideloadly** (Windows/macOS), **AltStore**, atau **SideStore** untuk menandatangani aplikasi secara lokal menggunakan akun Apple ID Anda sendiri.
- **Aktifkan Developer Mode (iOS 16 ke atas):** Di iPhone, buka **Settings** -> **Privacy & Security** -> **Developer Mode**, nyalakan sakelar, pilih **Restart**, lalu konfirmasi saat ponsel menyala kembali. *(Jika opsi Developer Mode belum terlihat di menu Privacy & Security, lanjutkan dulu instalasi pertama melalui Sideloadly/AltStore hingga ikon aplikasi muncul, maka menu Developer Mode akan otomatis tampil).*
- **Percayai profil Apple ID (setelah aplikasi terpasang):** Buka **Settings** -> **General** -> **VPN & Device Management**, ketuk profil pengembang yang memuat alamat **Apple ID** Anda di bawah bagian *Developer App*, lalu pilih **Trust** (*Percayai*) dan konfirmasi.
- **Catatan akun Apple ID gratis (batas 7 hari):** Jika Anda menggunakan Apple ID biasa (gratis, bukan langganan Apple Developer berbayar), masa aktif tanda tangan aplikasi berlaku selama **7 hari**. Setiap 7 hari sekali, lakukan *refresh* atau instal ulang file `.ipa` melalui Sideloadly/AltStore/SideStore agar aplikasi tetap bisa dibuka. Selama ikon MFit tidak dihapus dari iPhone sebelum di-*refresh*, seluruh riwayat latihan lokal Anda tetap aman.

#### Tahap 3 — Proses Instalasi & Setup Awal
1. Hubungkan iPhone ke komputer Windows/Mac menggunakan kabel data (ketuk *Trust This Computer* di layar iPhone jika diminta), lalu buka **Sideloadly** (atau impor file ke **AltStore** / **SideStore**).
2. Masukkan file **`MFit-ios-unsigned.ipa`**, isi alamat **Apple ID** Anda untuk proses penandatanganan lokal, lalu klik **Start** / **Install** dan tunggu sampai ikon **MFit** muncul di Home Screen iPhone.
3. Setelah melakukan langkah **Trust** profil pada Tahap 2, buka **MFit** dan izinkan akses **Notifications** serta pastikan **Live Activities** aktif agar **Rest Timer** dan tampilan **Dynamic Island** / Lock Screen tetap berjalan saat aplikasi diminimize.

---

### 3. Catatan Pertama Kali Buka (Android & iOS)

- **Pengguna baru (`Sign In`):** Jika Anda membuat akun baru melalui opsi **Sign In**, begitu masuk aplikasi Anda akan langsung dipandu oleh **Event Tutorial** interaktif **10 langkah** (`1/10`–`10/10`) mulai dari pengenalan Streak, penyusunan jadwal latihan mingguan, pencatatan set dan Rest Timer, hingga pembacaan grafik progres. Panduan ini hanya tampil satu kali di awal.
- **Pengguna lama (`Log In`):** Jika Anda sudah memiliki akun dan masuk melalui opsi **Log In** (atau memilih mode tanpa akun), tutorial akan dilewati otomatis dan Anda langsung diarahkan ke halaman utama (**Home**).

## Architecture & Tech Stack

- **Modules**: Shared KMP library (`composeApp`: `commonMain`, `androidMain`, `iosMain`, `commonTest`), Android app entry (`app`), and iOS host app (`iosApp`)
- **UI**: Compose Multiplatform (`1.8.2`), Material 3, Navigation Compose, custom `Canvas` charts and vector assets
- **Persistence**: Room KMP (`2.7.2` with KSP + bundled SQLite) and DataStore Preferences (`1.1.7`)
- **Concurrency**: Kotlin Coroutines (`1.10.2`) and reactive `StateFlow` / `Flow` pipelines
- **Android**: `minSdk = 26`, `targetSdk = 34`, `compileSdk = 35` (JDK 17), Foreground Service (`specialUse`), `AlarmManager`, `AudioFocusRequest`
- **iOS**: Deployment target `15.0+` (`iosArm64`, `iosSimulatorArm64`), `UIKit` haptics & edge swipe-back, `AVFAudio`, `UserNotifications`

## Build & Test

Run all Android and shared KMP unit tests:

```bash
./gradlew :app:testDebugUnitTest :composeApp:testDebugUnitTest
```

Assemble the Android debug APK:

```bash
./gradlew :app:assembleDebug
```

Build the iOS Kotlin framework and Xcode simulator app (macOS with Xcode):

```bash
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

> Firebase (`app/google-services.json` or `iosApp/iosApp/GoogleService-Info.plist`) is optional; without it, MFit runs in offline-first mode with local persistence and JSON backup/restore.

