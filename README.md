# YI Music — Yusuf IT

Pemutar musik offline Android dengan tampilan terinspirasi Winamp.

## Status
Versi awal 0.1.0: pemindaian koleksi musik lokal, daftar lagu, putar/jeda, lagu sebelumnya/berikutnya, dan pemutaran berurutan otomatis.

## Target
- Android 5.0+ (API 21+)
- Package: `com.yusufit.music`
- Developer: Yusuf IT
- Android ABI direncanakan: armeabi-v7a, arm64-v8a, x86, x86_64

## Build
Buka folder ini menggunakan Android Studio dengan JDK 17 dan Android SDK Platform 35, lalu jalankan **Build > Build APK(s)**.

Atau, jika Gradle 8.9 dan JDK 17 sudah tersedia:
```bash
gradle assembleDebug
```
APK debug akan berada di `app/build/outputs/apk/debug/app-debug.apk`.

## Catatan fitur
Pemutaran menggunakan Android MediaPlayer sehingga format yang bisa diputar mengikuti codec yang tersedia pada perangkat. Dukungan format tambahan seperti FLAC/Opus/WMA secara konsisten memerlukan backend decoder khusus. Equalizer, visualizer, layanan playback latar belakang, playlist tersimpan, lirik, dan tema lanjutan akan ditambahkan bertahap.

## Izin
Android 13+ menggunakan `READ_MEDIA_AUDIO`; Android 12L dan lebih lama menggunakan `READ_EXTERNAL_STORAGE`.
