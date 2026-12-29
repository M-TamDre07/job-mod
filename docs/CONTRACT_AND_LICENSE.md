# Kontrak sewa, identitas dunia, dan lisensi

## Cara menyewa Job

- NPC yang belum disewa tidak akan mengikuti, menerima perintah kerja, atau membuka ranselnya untuk pemain.
- Biaya bawaan: 1 emerald untuk 1 hari Minecraft (24.000 game ticks).
- Klik tombol Sewa / Perpanjang di menu Job, atau klik kanan NPC sambil membawa emerald.
- Pembayaran diambil dari inventaris server-side. Klien tidak dapat mengubah harga atau memperpanjang waktu lewat paket jaringan.
- Kontrak dapat diperpanjang sampai batas akumulasi bawaan 7 hari Minecraft. Admin dapat mengubah harga, durasi per pembelian, dan batas totalnya di tab Atur.
- Ketika kontrak berakhir, Job menyampaikan salam perpisahan, menghentikan tugas, mengembalikan isi ransel ke pemilik (atau menjatuhkannya di tempat jika pemilik offline), memainkan animasi pamit, lalu meninggalkan dunia.
- Masa sewa dihitung dari waktu dunia Minecraft. Waktu berhenti ketika server/world benar-benar berhenti.

## Kemunculan

Parameter peluang disimpan pada konfigurasi server ketika dibuat pertama kali, dengan nilai acak untuk tiap instalasi. Nilai peluang tidak dikirim ke klien dan tidak ditampilkan di GUI. Pemain hanya mengetahui bahwa pertemuan bersifat acak. Pemilik server tetap dapat melihat konfigurasi lokal.

## Identitas dan perlindungan salinan

- CompanionRegistry menyimpan satu identitas Job dan satu identitas Taska per save.
- Setiap save mendapat world_identity; entitas dari save lain yang dipindahkan ke dunia ini ditolak.
- Pemeriksaan lisensi offline menggunakan Ed25519. Build development tanpa public key tetap berjalan; ketika public key ditanam pada build, server memerlukan license.json yang ditandatangani penerbit dan terikat pada installation.id.

### Membuat kunci penerbit

Jangan commit private key atau mengirimkannya ke pemain.

```bash
openssl genpkey -algorithm Ed25519 -out jobmod-license-private.pem
openssl pkey -in jobmod-license-private.pem -pubout -out jobmod-license-public.pem
openssl pkey -pubin -in jobmod-license-public.pem -outform DER | base64 -w0
```

Gunakan hasil Base64 DER sebagai variabel lingkungan JOBMOD_LICENSE_PUBLIC_KEY saat build resmi, atau property Gradle -Pjobmod_license_public_key=.... Build akan menanam public key tersebut di JAR. Simpan private key secara offline dan buat cadangan terenkripsi.

### Menerbitkan lisensi instalasi

Pada server tujuan, baca UUID di config/job_mod/installation.id. Pada mesin penerbit yang memegang private key:

```bash
python3 tools/sign_license.py \
  --private-key jobmod-license-private.pem \
  --installation-id UUID-DARI-SERVER \
  --owner "Nama pemilik" \
  --days 365 \
  --output license.json
```

Kirim license.json ke server tujuan dan simpan di config/job_mod/license.json. Restart server untuk memuat ulang lisensi.

## Batas perlindungan yang harus dipahami

Tidak ada pemeriksaan runtime yang dapat menjamin source code publik tidak bisa disalin atau dimodifikasi. Lisensi proprietary, tanda tangan digital, checksum rilis, identitas dunia, dan registry entitas adalah lapisan pencegah serta pendeteksi duplikasi biasa—bukan DRM yang kebal crack. Salinan lengkap folder server juga dapat menyalin installation.id; untuk distribusi komersial, gunakan aktivasi online atau layanan lisensi terpisah dan jangan memasukkan private key ke JAR.
