# Evaluasi permintaan dan status pengembangan

Dokumen ini membedakan empat hal: **sudah diimplementasikan**, **lolos CI**, **belum diuji di dalam Minecraft**, dan **belum dikerjakan**.

## Matriks pemenuhan

| Permintaan | Status saat ini | Bukti / batasan |
|---|---|---|
| Memperbaiki error pemasangan awal | Dijelaskan; JAR utama tetap 1.20.1 | Error muncul karena Minecraft 1.21.3 menjalankan JAR yang meminta Minecraft 1.20.1, dan Fabric API tidak ada. Fabric API yang benar saja tidak mengubah kompatibilitas JAR. |
| Menggunakan Fabric API yang diunggah | Metadata kelima JAR diperiksa | Target dan syarat Java/Loader tercatat di `ADAPTIVE_AI_AND_COMPATIBILITY.md`. Hanya baseline proyek 1.20.1 yang telah dibangun berhasil. |
| Port Minecraft 1.21.3 | Belum selesai | Branch `mc-1.21.3` dibuat dan dicoba dengan Fabric API 0.114.1+1.21.3, Java 21 dan Loader 0.16.8+. Build masih gagal karena perubahan API lintas entity, networking, rendering, NBT, recipe, dan screen handler. |
| Port Minecraft 1.21.4 dan 26.x | Belum dikerjakan | API JAR dan syarat Java/Loader sudah diaudit; source mod belum dipindahkan ke target-target ini. |
| Riset `minecraft-assets` 26.4.1 | Selesai pada tingkat struktur aset | Direktori textures/entity, bahasa, blockstates, model, suara, manifest, dan daftar aset telah diperiksa. Repo tersebut merupakan hasil ekstraksi aset Minecraft, bukan API perilaku AI. |
| Metadata pengetahuan Minecraft untuk AI | Implementasi awal | 27 profil entitas ringkas dengan registry ID, translation key, texture group, social policy, dan deskripsi. Runtime registry dicek agar data dari versi 26.4.1 tidak dianggap tersedia pada versi lama. |
| AI makin belajar dari permainan | Memori dan retrieval sudah ada; fine-tuning belum | Memori SQLite, notes, episodic memory, skill dan kebiasaan dipakai kembali sebagai konteks/RAG. Bobot model tidak dilatih ulang otomatis. |
| Interaksi dengan villager, iron golem, trader dan mob lain | Implementasi sosial terbatas | Job dapat mengamati/mengarahkan pandangan, menyapa villager/trader, memberi gestur, dan memberi komentar kepada pemain saat menjaga jarak dari iron golem. Tidak ada dialog langsung dengan villager atau transaksi otomatis. |
| Adaptasi ke mod lain | Fondasi API adapter tersedia | SPI `job_mod:compat` membaca deskripsi entitas dari adapter opsional; tidak ada adapter untuk mod pihak ketiga tertentu yang dibundel. Tanpa adapter, hanya observasi generik berdasarkan runtime registry dan nama. |
| Tekstur kompatibel multi-versi | ZIP berhasil dibuat dan metadata divalidasi | Enam ZIP berisi tekstur milik Job Mod sendiri dibuat untuk versi yang dikirim. Ini bukan bukti bahwa mod JAR kompatibel pada semua versi itu. |
| Ukuran sekitar 35 MB | Tidak perlu dikejar | JAR yang diunggah sekitar 14.7 MB; sekitar 14.1 MB berasal dari nested SQLite JDBC driver. Menambahkan aset vanilla hanya akan menggandakan data game. |
| Evaluasi kode dan tes | CI lulus pada baseline 1.20.1 | 36 unit test lulus, Gradle compile/build lulus, enam ZIP tervalidasi, SHA-256 dibuat, artifact berhasil diunggah. |
| Pengujian game sesungguhnya | Belum selesai | Belum ada uji client launch, dedicated server, multiplayer, save/load world, visual rendering, interaksi mob runtime, atau uji bersama mod lain. |
| Rilis publik dari pengembangan ini | Belum diterbitkan | Rilis publik yang ada tetap `v1.0.1-beta.1`. Perubahan baru ada pada draft PR dan belum masuk `main`. |

## Build dan artifact terakhir

- Branch: `feature/adaptive-world-ai`
- Commit CI terakhir yang lolos: `028413c6686d7fc03b22fb5ddcc63cc4e3f3d108`
- Run: https://github.com/M-TamDre07/job-mod/actions/runs/52639374098
- Tes: 36 lulus, 0 gagal.
- Artifact: `job-mod-52639374098` (retensi Actions 14 hari; bukan aset release permanen).
- Isi paket: JAR utama Minecraft 1.20.1, source JAR, enam ZIP tekstur, README/CHANGELOG/LICENSE dan SHA-256.

Catatan: commit dokumentasi setelah commit CI tersebut tidak mengubah kode; rerun CI tetap disarankan sebelum merge.

## Sisa pekerjaan dengan prioritas

1. Uji JAR 1.20.1 pada client dan dedicated server, lalu periksa perilaku Job/Taska, rendering, ransel, save/load, dan mob sosial.
2. Port 1.21.3 secara menyeluruh; setelah lolos compile dan tes, lakukan port terpisah untuk 1.21.4 dan versi 26.x.
3. Tambahkan adapter yang benar-benar diuji untuk mod pihak ketiga yang dipilih; jangan mengklaim kompatibilitas universal sebelum adapter dan konflik diuji.
4. Perluas dataset pengetahuan secara kurasi dan versi-tagged. Jangan menyalin seluruh aset vanilla ke JAR.
5. Setelah playtest berhasil, ubah draft PR, merge, lalu terbitkan rilis baru dengan matriks versi yang jelas.
