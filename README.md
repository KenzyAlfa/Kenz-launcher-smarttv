# Smart TV Launcher

Launcher Android TV gratis (tanpa iklan, tanpa biaya, tanpa API key) untuk Smart TV Coocaa.
Tampilan depan gaya iPhone, navigasi penuh dengan remote (D-pad).

## Cara pasang di TV Coocaa

1. Unduh APK dari halaman **Releases** repo ini (`SmartTVLauncher-v1.1.0.apk`).
2. Salin ke flashdisk, colok ke TV.
3. Di TV: aktifkan **Unknown sources** (Pengaturan > Keamanan), lalu buka APK dari File Manager.
4. Setelah terpasang, tekan tombol **Home** di remote > pilih **Smart TV Launcher** > **Selalu**.

> APK ditandatangani kunci debug. Untuk pemakaian pribadi di TV sendiri ini cukup.
> Min. Android 9 (API 28), target Android 14 (API 34), landscape.

## Yang baru di v1.1.0 (arah desain tvOS 26 / Liquid Glass)

- **Liquid Glass dock** — dock kaca frosted dengan ikon squircle membulat + cincin fokus putih, dan nama aplikasi melayang di atas dock saat difokus (callout ala tvOS). Tetap 1 baris, 5 aplikasi.
- **Jam kaca raksasa "iPhone Duo"** — gaya jam default baru: jam besar dalam kartu kaca + sapaan (Selamat pagi/siang/sore/malam). 6 gaya jam total (iPhone Duo, iPhone, Samsung, Pixel, Xiaomi, Oppo).
- **Night Scenes** — 4 wallpaper suasana malam bawaan: Night, Golden Hour, Waterline, Fog (gradien gelap, tanpa file gambar).
- **Widget row kaca** — cuaca, sholat, dan bola kini jadi satu baris tile kaca horizontal yang sejajar.
- **Phone Guard** — di HP, launcher tidak lagi mengambil alih home screen: komponen HOME dimatikan otomatis saat pertama dibuka, aplikasi tetap bisa dibuka normal dari daftar aplikasi. Di TV, HOME tetap aktif.
- **Ikon aplikasi asli** — grid dan dock selalu memuat ikon asli tiap aplikasi langsung dari PackageManager (`loadIcon` / `getApplicationIcon`), tanpa ikon generik/placeholder.

## 10 Fitur

1. **Tampilan depan gaya iPhone** — grid aplikasi, kartu kaca (frosted glass), tata letak rapi ala iOS.
2. **Jam digital 6 gaya widget** — iPhone Duo (kaca raksasa, default), iPhone (iOS), Samsung (One UI), Google Pixel, Xiaomi (MIUI), Oppo (ColorOS). Ganti di Pengaturan > Gaya Jam.
3. **Jadwal bola** — pertandingan mendatang dari 7 liga (Liga Champions, Inggris, Spanyol, Italia, Jerman, Prancis, Liga 1 Indonesia) via ESPN scoreboard API gratis. Pertandingan besok ditandai **▶ BESOK** (pengingat H-1).
4. **Wallpaper** — 5 wallpaper bawaan + 4 Night Scenes (Night, Golden Hour, Waterline, Fog) + pilih gambar dari galeri (Storage Access Framework). Pilihan tersimpan dan jadi latar launcher.
5. **Cuaca + lokasi** — Open-Meteo gratis (suhu, kondisi, angin, kelembap) + lokasi dari IP; kota bisa dipilih manual. Auto-refresh tiap 30 menit.
6. **Dock aplikasi** — 1 baris, 5 aplikasi, bisa dipilih sendiri dari aplikasi terinstal.
7. **System UI transparan gaya iPhone** — status bar & navigation bar tembus pandang + efek kaca.
8. **Waktu sholat 5 waktu** — Subuh, Dzuhur, Ashar, Maghrib, Isya dari MyQuran (data Kemenag). Ada sholat berikutnya + hitung mundur. Kota bisa diganti.
9. **Tampilan setting seperti iPhone** — daftar berkelompok dengan ikon berwarna + panah chevron.
10. **Setting aplikasi simpel** — wallpaper, gaya jam, kota, dock, refresh cuaca, semua dalam satu layar.

## Sumber data (semua gratis, tanpa API key)

| Data | Sumber |
|---|---|
| Jadwal bola | ESPN scoreboard API — `site.api.espn.com/apis/site/v2/sports/soccer/{liga}/scoreboard` |
| Cuaca | Open-Meteo — `api.open-meteo.com/v1/forecast` |
| Waktu sholat | MyQuran (data Kemenag) — `api.myquran.com/v2/sholat/jadwal/{id_kota}/{tahun}/{bulan}` |
| Lokasi IP | ip-api.com |

## Build dari source

```bash
./build.sh
# Hasil: build/SmartTVLauncher-v1.1.0.apk
```

Build memakai pipeline manual (kotlinc + aapt2 + d8 + apksigner) karena Gradle
daemon tidak jalan di VM ini. Butuh: JDK 17, Android SDK (platform 34,
build-tools 34.0.0), Kotlin compiler 1.9.24. Tidak ada dependensi eksternal —
semua kode memakai framework Android + Java stdlib saja.

Catatan: 5 file wallpaper (`.webp`) disimpan di repo sebagai base64
(folder `wallpapers-b64/`) karena push GitHub via CLI hanya membawa file teks;
`build.sh` otomatis men-decode-nya ke `app/src/main/assets/wallpapers/` sebelum
build bila belum ada.

## Lisensi

MIT — bebas dipakai dan diubah.

## Dukung Pengembangan

Smart TV Launcher ini gratis — tanpa iklan dan tanpa biaya. Kalau launcher ini bermanfaat buat kamu, dukung pengembangannya lewat GitHub Sponsors:

[Sponsor @KenzyAlfa](https://github.com/sponsors/KenzyAlfa)

Dukunganmu membantu pengembangan fitur baru dan perbaikan bug. Terima kasih!
