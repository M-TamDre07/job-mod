# Panduan kontribusi

Terima kasih sudah membantu mengembangkan Job Mod.

## Sebelum mulai
- Baca README dan `docs/EVALUASI.md`.
- Target saat ini: Minecraft Java 1.20.1, Fabric Loader, Fabric API, dan Java 17.
- Untuk perubahan besar, buka Issue lebih dahulu agar ruang lingkup dan desain disepakati.
- Lisensi proyek saat ini bersifat proprietary. Jangan mengirim fork, distribusi ulang, atau karya turunan tanpa izin tertulis pemilik.

## Menyiapkan lingkungan
1. Pasang JDK 17, Gradle 8.8, Python 3.12, dan pip.
2. Jalankan `python -m pip install -r requirements-dev.txt`.
3. Jalankan `python tools/train_intent.py` untuk menghasilkan `intent.bin`.
4. Jalankan `gradle clean test build`.

## Alur perubahan
- Buat branch deskriptif, misalnya `fix/pathfinding-stuck` atau `feat/camp-storage`.
- Pisahkan perubahan yang tidak berkaitan.
- Tambahkan atau perbarui tes untuk perilaku yang berubah.
- Jangan commit API key, konfigurasi pribadi, rekaman suara, database dunia, atau hasil build lokal.
- Sertakan langkah reproduksi dan hasil tes di deskripsi Pull Request.

## Checklist Pull Request
- [ ] Kompatibilitas target Minecraft/Fabric dijelaskan.
- [ ] Tes yang relevan ditambahkan atau diperbarui.
- [ ] `gradle clean test build` berhasil.
- [ ] Tidak ada rahasia atau data pemain di commit.
- [ ] README/dokumentasi diperbarui bila perilaku pengguna berubah.

Semua perubahan tetap memerlukan persetujuan pemilik repositori sebelum digabungkan.
