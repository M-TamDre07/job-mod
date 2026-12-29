# Evaluasi 1.0.0-beta (29 Desember 2026)

## Yang diuji
| Pemeriksaan | Hasil |
|---|---|
| Tes logika inti (JUnit, Java 17 release) | 21 lulus, 0 gagal |
| Kompilasi seluruh mod terhadap **stub** API buatan sendiri | lulus |
| Tanda tangan method stub dicocokkan dengan mapping Yarn 1.20.1 | tidak ada selisih selain override/warisan |
| Build Fabric asli, pengujian di dalam game | **belum** |
| API cloud, Ollama, mikrofon, suara dengan layanan asli | **belum** |

Stub bukan Minecraft: nama field, perilaku, dan urutan pemanggilan di game tidak terbukti olehnya.

## Pemahaman perintah (offline)
Model: regresi logistik atas n-gram huruf dan kata, 4096 fitur, 22 maksud, sekitar 10.400 kalimat latih buatan templat. 121 kalimat uji ditulis tangan sebelum data latih dan tidak dipakai untuk melatih.

| Sistem | Benar | Aksi salah dari 20 obrolan |
|---|---|---|
| Aturan saja | 36/121 (30%) | 0 |
| Aturan + model | 101/121 (83%) | 0 |

Uji tambahan: 60 obrolan lain, 0 memicu perintah kerja. Waktu per tebakan sekitar 0,03 ms (mesin pengujian).

Keterbatasan angka ini: data latih dan data uji ditulis oleh penulis yang sama (Claude), jadi ucapan pemain asli kemungkinan lebih sulit. Contoh yang masih gagal: "nempel sama gue ya", "butuh besi nih", "biar gak gelap pasang lampu", "ajak kuda itu ikut" (terbaca sebagai ikut). Pemain bisa mengajarinya dengan `ajari:`.

## Daftar uji di dalam game
Pakai dunia baru atau cadangan. Catat yang gagal beserta `logs/latest.log`.

1. Game terbuka tanpa crash; `/jobmod panggil job` memunculkan Job dengan skin dan ransel di punggung.
2. Klik kanan berteman; `job, ikuti aku`; panel status (H) berubah.
3. Menu J, G, dan tombol Rapikan: jumlah barang sebelum dan sesudah sama.
4. `job, tebang 5 kayu` dan `job, buat pickaxe batu` dari ransel kosong.
5. Restart di tengah tugas: tugas berlanjut.
6. Jauhi Job saat bekerja, lalu tekan "Panggil ke sini".
7. Beri 14+ papan, `job, buat kemah`: Job tidak terkurung; `job, bongkar kemah` mengembalikan blok.
8. `job, cari kuda` dengan gula, pelana, dan armor besi: cek armor ada di inventaris kuda.
9. Lawan zombie, skeleton, dan creeper (dengan busur); jatuhkan Job ke lava: totem berulang.
10. Dengan Taska dari dunia 4.x: semua barangnya berpindah ke ransel Job.
11. Server dengan dua pemain: pemain kedua tidak bisa memerintah atau membuka ransel.


## Fitur kontrak dan lisensi (branch pengembangan)

- Kontrak dihitung dari waktu dunia: satu hari Minecraft = 24.000 ticks.
- Harga bawaan 1 emerald per hari, batas akumulasi bawaan 7 hari.
- Ketika habis, companion berpamitan, mengembalikan inventaris, lalu despawn.
- Spawn probability dibuat acak untuk konfigurasi baru dan hanya ada di sisi server.
- Lisensi Ed25519 offline dan world identity membantu mendeteksi distribusi/duplikasi yang tidak sah; bukan DRM anti-crack yang absolut.
- Belum ada pengujian multiplayer dan pengujian di dalam game untuk transaksi serta perpisahan. Tes unit tambahan memeriksa perhitungan kontrak dan verifikasi tanda tangan digital.
