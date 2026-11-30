YI Music - Winamp Classic UI patch

Isi ZIP:
app/src/main/java/com/yusufit/music/MainActivity.kt

Cara pasang di Termux:
1. Ekstrak ZIP ke folder project /sdcard/YI-Music (pilih replace/overwrite).
2. Jalankan:
   cd /sdcard/YI-Music
   git add app/src/main/java/com/yusufit/music/MainActivity.kt
   git commit -m "Redesign YI Music as Winamp Classic"
   git push origin main
3. Buka GitHub Actions:
   https://github.com/bajamaofficial/YI-Music/actions
4. Setelah workflow sukses, unduh artifact YI-Music-APK.

Catatan:
- Patch mengganti MainActivity.kt saja.
- UI dibuat ulang bergaya Winamp Classic dengan player, equalizer, playlist, LCD hijau, kontrol transport, volume, balance, shuffle, repeat.
- Spectrum saat ini animasi visual dekoratif, belum merupakan analisis frekuensi audio real-time.
- Pastikan build GitHub Actions sukses sebelum memasang APK.
