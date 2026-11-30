# YI Music — Winamp Classic + Modern

Patch UI untuk YI Music: gaya panel Winamp klasik dengan sentuhan modern Android.

## Perubahan
- Main player dengan panel LCD hijau, progress, kontrol transport.
- Panel spektrum animasi dekoratif.
- Halaman Equalizer 10-band dengan preset dan Bass Boost menggunakan Android Audio Effects jika didukung perangkat.
- Halaman Playlist dan pemindaian koleksi lokal.
- Tetap menggunakan package `com.yusufit.music` dan minSdk 21.

## Penerapan
Ekstrak isi ZIP ke root repositori `/sdcard/YI-Music/`, izinkan file `MainActivity.kt` ditimpa, lalu:
```bash
git add app/src/main/java/com/yusufit/music/MainActivity.kt
git commit -m "Redesign YI Music with classic modern Winamp UI"
git push origin main
```
GitHub Actions akan menjalankan build jika workflow sudah terpasang.

Catatan: spektrum pada patch ini adalah animasi visual dekoratif, belum membaca sinyal audio real-time. Equalizer/Bass Boost memakai Android Audio Effects dan bergantung pada dukungan perangkat.
