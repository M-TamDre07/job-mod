# Job Mod

**Fabric mod untuk Minecraft Java Edition 1.20.1** — pendamping bernama Job yang dapat mengikuti pemain, membantu pekerjaan, berkemah, mengelola ransel, membawa kuda, dan memahami perintah bahasa Indonesia.

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62a35a)
![Fabric](https://img.shields.io/badge/Mod%20loader-Fabric-d17a36)
![Java](https://img.shields.io/badge/Java-17%2B-blue)
![Status](https://img.shields.io/badge/Status-Beta-orange)

> **Status pengujian:** build Fabric dan unit test diperiksa oleh GitHub Actions. Pengujian langsung di dalam game dan multiplayer belum selesai, sehingga versi beta tetap eksperimental. Cadangkan dunia sebelum memasang.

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
- Memori SQLite lokal: catatan pemain, pengalaman Job, kebiasaan, dan skill dapat dipakai kembali sebagai konteks AI.
- Model intent offline; AI percakapan dapat memakai Ollama lokal atau provider cloud opsional.
- Pencarian pengetahuan publik MediaWiki (Minecraft Wiki/Wikipedia) tersedia secara opt-in dan tidak membutuhkan API key.
- OpenRouter tersedia sebagai provider opsional dengan router model gratis; key tetap milik dan berada di server.
- Integrasi Fabric untuk Minecraft 1.20.1.

Lihat [Evaluasi Beta](docs/EVALUASI.md) untuk hasil yang benar-benar sudah diperiksa dan keterbatasannya. Konfigurasi provider dan sumber informasi dijelaskan di [Panduan AI dan Pengetahuan](docs/AI_KNOWLEDGE.md).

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

## AI, pengetahuan, dan memori

- **Ollama lokal:** pasang Ollama pada komputer host server Minecraft, jalankan `ollama pull llama3.2`, lalu pilih provider `ollama` di tab Atur. Endpoint lokal Ollama tidak memerlukan API key dan prompt tidak perlu dikirim ke provider model cloud.
- **OpenRouter:** `openrouter/free` merutekan permintaan ke model gratis yang tersedia. Buat API key akun admin server dan simpan di `config/job_mod/secrets.json` sebagai properti `openrouter`, atau gunakan environment variable `OPENROUTER_API_KEY`. Jangan menaruh key di source, JAR, modpack, atau konfigurasi klien.
- **Wawasan publik:** fitur ini nonaktif secara default. Operator dapat menyalakannya di tab Atur. Pertanyaan tentang Minecraft diarahkan ke Minecraft Wiki; pertanyaan umum diarahkan ke Wikipedia bahasa Indonesia. Teks pertanyaan dikirim ke layanan wiki.
- **Memori berkelanjutan:** Job menyimpan pengalaman, catatan yang diminta pemain, alias perintah, pola kebiasaan, dan perkembangan skill ke SQLite dalam save dunia. Memori relevan disisipkan kembali ke konteks AI.

**Catatan:** penyimpanan memori/RAG bukan pelatihan ulang bobot model setiap kali pemain mengobrol. Model lokal akan mendapat konteks yang lebih sesuai dari memori yang disimpan; fine-tuning memerlukan dataset terkurasi, proses terpisah, dan komputasi khusus.

Lihat [Panduan AI dan Pengetahuan](docs/AI_KNOWLEDGE.md) sebelum mengaktifkan koneksi jaringan.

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


## Adaptive AI dan kompatibilitas mod
Metadata entitas Minecraft, konteks mob sekitar, dan API adapter opsional untuk mod lain didokumentasikan di [docs/ADAPTIVE_AI_AND_COMPATIBILITY.md](docs/ADAPTIVE_AI_AND_COMPATIBILITY.md). Integrasi khusus hanya aktif jika mod terkait menyediakan adapter; mod yang tidak dikenal tetap diamati secara aman tanpa mengubah AI atau inventarisnya.


Resource pack tekstur terpisah per versi Minecraft dijelaskan di [docs/RESOURCE_PACKS.md](docs/RESOURCE_PACKS.md). Paket tersebut tidak menggantikan JAR mod Fabric.


Untuk pembuat mod lain, contoh integrasi adapter tersedia di [docs/COMPAT_ADAPTER_EXAMPLE.md](docs/COMPAT_ADAPTER_EXAMPLE.md). Integrasi khusus belum dibundel untuk mod pihak ketiga tertentu.


Status terperinci setiap permintaan, hasil CI, batasan dan sisa pekerjaan dicatat di [docs/STATUS_PENGEMBANGAN.md](docs/STATUS_PENGEMBANGAN.md).
