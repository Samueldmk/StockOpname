# Stock Opname — Aplikasi Android Berbasis Barcode

Aplikasi Android untuk menghitung stok fisik (stock opname) dengan scan barcode,
lalu membandingkannya dengan stok sistem dan mengekspor hasilnya ke CSV/Excel.
Berjalan **sepenuhnya offline**: data tersimpan di HP dan barcode dibaca di perangkat.

## Fitur
- **Scan barcode dengan kamera** (EAN-13, EAN-8, UPC, Code 128, Code 39, QR, dll. — Google ML Kit), dengan senter, bunyi bip, dan getar.
- **Scanner fisik** Bluetooth/USB (mode keyboard) didukung lewat kolom input manual (otomatis memproses saat Enter).
- **Dua mode hitung**: *Otomatis +1* per scan, atau *Input jumlah* (muncul dialog jumlah setiap scan — cocok untuk barang per dus).
- **Master barang**: tambah/ubah/hapus, cari, **impor & ekspor CSV**.
- **Barcode tak dikenal** saat scan: langsung daftarkan sebagai barang baru, atau hitung saja.
- **Waktu scan**: jam scan tampil di kartu scan terakhir dan di daftar barang; **riwayat scan** lengkap per sesi (ikon jam di layar sesi), bisa dibagikan sebagai CSV.
- **Sesi opname** terpisah (per gudang/rak/periode), bisa dikunci setelah selesai.
- **Laporan selisih**: Sesuai / Selisih / Belum dihitung / Tidak terdaftar, dengan filter.
- **Ekspor laporan CSV** (pemisah `;`, langsung rapi di Excel Indonesia) lewat menu Bagikan (WhatsApp, Email, Drive, File).

## Format impor master barang
File CSV, pemisah `;` `,` atau Tab (terdeteksi otomatis), baris header opsional:
```
barcode;nama;satuan;stok_sistem
8992761111113;Air Mineral 600ml;BTL;48
```
Contoh: `contoh_master_barang.csv`. Dari Excel: *Save As → CSV*. Barcode yang sudah ada akan diperbarui.

## Cara membuat APK
**Opsi A — Android Studio (paling mudah)**
1. Buka folder `StockOpname` di Android Studio (Ladybug 2024.2 atau lebih baru).
2. Tunggu Gradle sync selesai, sambungkan HP (USB debugging aktif), tekan **Run ▶**.
3. Untuk file APK: *Build → Build App Bundle(s)/APK(s) → Build APK(s)*.

**Opsi B — GitHub Actions (tanpa install apa pun)**
Push folder ini ke repositori GitHub. Workflow `.github/workflows/build-apk.yml` otomatis membangun APK;
unduh dari tab **Actions → Build APK → Artifacts**.

**Opsi C — Command line** (butuh JDK 17 + Android SDK): `./gradlew assembleDebug`
→ hasil: `app/build/outputs/apk/debug/app-debug.apk`.

Persyaratan HP: Android 8.0 (API 26) ke atas, kamera belakang.

## Alur pemakaian
1. **Master Barang** → impor CSV dari sistem/ERP (atau input manual).
2. **Opname → Sesi Baru** → isi nama & lokasi.
3. Arahkan kamera ke barcode; setiap scan menambah hitungan. Ketuk baris untuk koreksi/hapus.
4. Ikon **Laporan** → lihat selisih → ikon **Bagikan** untuk ekspor CSV.
5. Ikon **gembok** untuk menutup sesi agar tidak berubah lagi.

## Struktur kode
```
app/src/main/java/com/example/stockopname/
├── StockOpnameApp.kt          # Application, penyedia Repository
├── data/                      # Room: Item, OpnameSession, CountEntry, DAO, Repository
├── util/                      # CSV impor/ekspor, bagikan file, bip/getar
└── ui/
    ├── MainActivity.kt        # Tema + navigasi
    ├── BarcodeScanner.kt      # CameraX + ML Kit
    ├── HomeScreen.kt          # Daftar sesi & master barang
    ├── SessionScreen.kt       # Layar scan
    ├── ReportScreen.kt        # Laporan selisih
    └── ViewModels.kt
```
Teknologi: Kotlin, Jetpack Compose (Material 3), CameraX, ML Kit Barcode Scanning, Room.
