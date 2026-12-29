# Job Mod

**Fabric mod untuk Minecraft Java Edition 1.20.1** — pendamping bernama Job yang dapat mengikuti pemain, membantu pekerjaan, berkemah, mengelola ransel, membawa kuda, dan memahami perintah bahasa Indonesia.

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62a35a)
![Fabric](https://img.shields.io/badge/Mod%20loader-Fabric-d17a36)
![Java](https://img.shields.io/badge/Java-17%2B-blue)
![Status](https://img.shields.io/badge/Status-Beta-orange)

> **Status pengujian:** kode dan tes logika tersedia, tetapi build Fabric asli dan pengujian di dalam game belum dinyatakan lulus. Perlakukan rilis beta sebagai perangkat lunak eksperimental dan selalu cadangkan dunia.

## Unduh dan pasang

1. Buka halaman [Releases](https://github.com/M-TamDre07/job-mod/releases).
2. Unduh file `.jar` dari rilis terbaru yang sesuai.
3. Pastikan Minecraft Java Edition **1.20.1**, **Java 17**, Fabric Loader, dan Fabric API telah terpasang.
4. Letakkan JAR Job Mod di folder `mods` profil Fabric.
5. Jalankan game dan baca catatan rilis jika ada perubahan konfigurasi.

Jangan memasang file dari mirror tidak resmi. Cocokkan SHA-256 file dengan `SHA256SUMS.txt` yang disediakan pada setiap rilis.

## Fitur

- Satu pendamping utama bernama **Job**.
- Perintah teks bahasa Indonesia untuk mengikuti, menunggu, bekerja, bertanya, dan berinteraksi.
- Sistem kerja, kerajinan, penambangan, memancing, pertanian, pertahanan, serta perkemahan.
- Ransel dan antarmuka pemain.
- Sistem memori lokal dan basis pengetahuan.
- Model pengenal intent offline; penyedia AI eksternal dan fitur suara bersifat opsional serta memiliki konfigurasi privasi tersendiri.
- Integrasi Fabric untuk Minecraft 1.20.1.

Lihat [Evaluasi Beta](docs/EVALUASI.md) untuk hasil yang benar-benar sudah diperiksa dan keterbatasannya.

## Mulai di dalam game

Contoh perintah yang dikenali:

```text
/jobmod panggil job
job, ikuti aku
job, tebang 10 kayu
job, buat kemah
job, cari kuda
job, bongkar kemah
```

Kontrol bawaan yang tercatat pada versi beta:

| Tombol | Fungsi |
|---|---|
| J | Menu lengkap |
| G | Perintah cepat |
| H | Tampilkan/sembunyikan panel status |
| V (tahan) | Bicara, jika fitur suara diaktifkan |

Kontrol dapat berubah di versi berikutnya. Periksa pengaturan kontrol Minecraft jika terjadi konflik tombol.

## Bangun dari source

Persyaratan pengembangan:
- JDK 17.
- Gradle 8.8 (atau versi yang ditetapkan workflow).
- Python 3.10+ dan NumPy untuk membuat model intent.
- Koneksi internet saat Gradle mengunduh dependency Fabric/Minecraft.

Linux/macOS:

```bash
python3 -m pip install -r requirements-dev.txt
python3 tools/train_intent.py
gradle clean test build
```

Windows PowerShell:

```powershell
py -m pip install -r requirements-dev.txt
py tools/train_intent.py
gradle clean test build
```

JAR hasil build tersedia di `build/libs/`. File `intent.bin` dihasilkan dari `tools/train_intent.py` dan tidak perlu diedit manual.

## Pengembangan dan pelaporan

- Baca [CONTRIBUTING.md](CONTRIBUTING.md) sebelum membuat perubahan.
- Gunakan [Issue](https://github.com/M-TamDre07/job-mod/issues) untuk bug dan usulan fitur.
- Semua Pull Request harus menjelaskan perubahan, cara pengujian, dan kompatibilitas Minecraft/Fabric.
- GitHub Actions menjalankan tes dan build pada push, pull request, serta tag rilis.
- Tag versi dengan format `vX.Y.Z` atau `vX.Y.Z-beta.N` akan membangun dan menerbitkan GitHub Release setelah pipeline berhasil.

## Keamanan dan privasi

- Jangan commit token API, kata sandi, rekaman suara, database dunia, atau file konfigurasi pribadi.
- Kunci layanan AI disimpan di konfigurasi lokal/server, bukan di repositori.
- Fitur cloud/voice dapat mengirim teks atau audio ke penyedia yang dipilih. Aktifkan hanya setelah membaca konfigurasi dan memahami aliran datanya.
- Laporkan dugaan kerentanan secara privat melalui instruksi di [SECURITY.md](SECURITY.md).

## Lisensi

Source dan aset Job Mod menggunakan lisensi khusus **All Rights Reserved** pada file [LICENSE](LICENSE). Repositori publik berarti source dapat dibaca; itu **bukan** berarti proyek ini open-source atau bebas dimodifikasi, didistribusikan ulang, maupun dimasukkan ke modpack tanpa izin tertulis.

Job Mod adalah proyek komunitas independen dan tidak berafiliasi dengan Mojang atau Microsoft.


## Kontrak sewa

Job bekerja dengan kontrak: harga bawaan **1 emerald untuk 1 hari Minecraft** (24.000 ticks). Kontrak dapat diperpanjang hingga batas bawaan 7 hari. Tanpa kontrak aktif, Job tetap bisa diajak bicara, tetapi tidak mengikuti, menerima pekerjaan, atau membuka ransel. Saat kontrak berakhir, Job berpamitan, mengembalikan barang, lalu pergi.

Peluang kemunculan dibuat acak ketika konfigurasi server pertama kali dibuat. Nilainya disimpan di `config/job_mod/config.json` dan tidak dikirim ke GUI pemain.

Lihat [docs/CONTRACT_AND_LICENSE.md](docs/CONTRACT_AND_LICENSE.md) untuk pengaturan sewa dan lisensi Ed25519. Private signing key tidak boleh dimasukkan ke repositori. Build tanpa public key adalah development build; mekanisme offline tidak dapat menjamin source publik mustahil disalin.
