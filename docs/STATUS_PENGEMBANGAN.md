# Evaluasi permintaan dan status pengembangan

Dokumen ini membedakan empat hal: **sudah diimplementasikan**, **lolos CI**, **belum diuji di dalam Minecraft**, dan **belum dikerjakan**.

## Matriks pemenuhan

| Permintaan | Status saat ini | Bukti / batasan |
|---|---|---|
| Memperbaiki error pemasangan awal | Penyebab diidentifikasi; JAR utama tetap 1.20.1 | Profile Minecraft 1.21.3 tidak dapat menjalankan JAR yang meminta Minecraft 1.20.1. Fabric API yang tepat saja tidak mengubah target Minecraft pada metadata JAR. |
| Menggunakan Fabric API yang diunggah | Metadata kelima JAR diperiksa | Target, Java, dan minimum Loader dicatat di `ADAPTIVE_AI_AND_COMPATIBILITY.md`. Hanya baseline proyek 1.20.1 yang berhasil dibangun. |
| Port Minecraft 1.21.3 | Belum selesai | Branch `mc-1.21.3` sudah dibuat dengan Fabric API 0.114.1+1.21.3, Java 21 dan minimum Loader 0.16.8. Build masih gagal karena perubahan API lintas entity, networking, rendering, komponen item/NBT, recipe, loot, dan screen handler. Branch ini tidak dinyatakan kompatibel. |
| Port Minecraft 1.21.4 dan 26.x | Belum dikerjakan | API JAR dan syarat Java/Loader sudah diaudit; source mod belum dipindahkan dan diuji pada target ini. |
| Riset `minecraft-assets` 26.4.1 | Selesai pada tingkat struktur aset | Direktori textures/entity, bahasa, blockstates, model, suara, manifest, dan daftar aset diperiksa. Repo aset bukan API perilaku AI. |
| Metadata pengetahuan Minecraft untuk AI | Implementasi awal | 37 profil entitas ringkas dengan registry ID, translation key, texture group, social policy, dan ringkasan. Runtime registry diperiksa agar data dari versi baru tidak dianggap tersedia pada game versi lama. |
| AI makin belajar dari permainan | Memori dan retrieval tersedia; fine-tuning belum | Memori SQLite, notes, episodic memory, skill, dan kebiasaan dipakai kembali sebagai konteks/RAG. Bobot model tidak dilatih ulang otomatis. |
| Interaksi dengan villager, iron golem, trader dan mob lain | Implementasi sosial terbatas | Job dapat mengamati/mengarahkan pandangan, menyapa villager/trader, memberi gestur, dan memberi komentar kepada pemain saat menjaga jarak dari iron golem. Belum ada dialog langsung dengan villager, sistem relasi, atau transaksi otomatis. |
| Adaptasi ke mod lain | SPI adapter diperluas; integrasi spesifik belum tersedia | `job_mod:compat` dapat menyumbang deskripsi read-only untuk entitas, item, dan blok milik mod lain. Deskripsi item yang terlihat dibatasi pada ransel Job; deskripsi blok melalui pemindaian area terbatas dan chunk yang sudah termuat. Metadata dibersihkan dan dibatasi 240 karakter. Belum ada adapter yang dibundel untuk mod tertentu; inventaris block entity, resep, mesin, quest, dan AI mod lain belum diintegrasikan. |
| Tekstur kompatibel multi-versi | ZIP berhasil dibuat dan metadata divalidasi | Enam ZIP berisi tekstur milik Job Mod sendiri dibuat untuk versi yang diminta. Ini bukan bukti bahwa JAR mod kompatibel pada semua versi tersebut. |
| Ukuran sekitar 35 MB | Tidak perlu dikejar | JAR beta yang diunggah sekitar 14.7 MB; sekitar 14.1 MB berasal dari nested SQLite JDBC driver. Menambahkan aset vanilla akan menduplikasi data game, bukan meningkatkan pengetahuan AI. |
| Evaluasi kode dan tes | CI lulus pada baseline 1.20.1 | 42 unit test lulus, Gradle compile/build lulus, enam ZIP resource pack dibuat, SHA-256 dibuat, dan artifact berhasil diunggah. |
| Pengujian game sesungguhnya | Belum selesai | Belum ada uji client launch, dedicated server, multiplayer, save/load world, rendering, interaksi mob runtime, atau uji bersama mod lain. |
| Rilis publik dari pengembangan ini | Belum diterbitkan | Rilis publik yang ada tetap `v1.0.1-beta.1`. Perubahan baru berada di branch fitur dan draft PR; belum masuk `main`. |

## Build dan artifact terakhir

- Branch: `feature/adaptive-world-ai`
- Commit CI: `11cd24be5ae065b183b978f9f9c23f6c67031346`
- Run: https://github.com/M-TamDre07/job-mod/actions/runs/52641621121
- Hasil: build dan package berhasil; 42 tes lulus, 0 gagal.
- Artifact: `job-mod-52641621121`, ukuran 15,232,593 byte; retensi Actions sampai 13 Januari 2027. Artifact CI bukan aset release permanen.
- Digest artifact Actions: `sha256:d2a02354f19e85ee5cae761658eb9d66058daeb4495567c0c941aa685196f7b7`.
- Isi paket: JAR utama Minecraft 1.20.1, source JAR, enam ZIP tekstur, README/CHANGELOG/LICENSE dan SHA-256.

## Sisa pekerjaan dengan prioritas

1. Jalankan JAR 1.20.1 pada client dan dedicated server. Periksa spawn Job/Taska, rendering, animasi, ransel, save/load, AI provider, dan interaksi mob.
2. Lanjutkan port 1.21.3 secara bertahap dan terisolasi; setelah kompilasi serta tes lulus, lakukan port terpisah untuk 1.21.4 dan versi 26.x. Jangan menaikkan klaim kompatibilitas hanya dari ZIP tekstur.
3. Pilih mod pihak ketiga nyata untuk membuat adapter spesifik, lalu uji kombinasi mod dan konflik runtime. SPI saja bukan dukungan universal.
4. Perluas dataset pengetahuan secara kurasi dan version-tagged; jangan menyalin seluruh aset vanilla ke JAR.
5. Perluas interaksi sosial dengan uji perilaku yang terkontrol; saat ini respons hanya pengamatan, gestur, dan pesan kepada pemilik.
6. Setelah playtest dan review berhasil, ubah status draft PR, merge, lalu terbitkan rilis baru dengan matriks versi yang jelas.

