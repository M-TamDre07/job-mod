# AI, pengetahuan publik, dan memori Job Mod

Panduan ini memisahkan tiga komponen: model percakapan, pencarian pengetahuan, dan memori jangka panjang. Ketiganya tidak sama dengan pelatihan ulang model.

## Model percakapan

### Ollama lokal

Ollama menjalankan model pada komputer host server Minecraft. Mod menghubungi endpoint lokal \`http://127.0.0.1:11434\`. Server lokal Ollama tidak memerlukan API key.

Contoh persiapan pada host:

\`\`\`bash
ollama pull llama3.2
\`\`\`

Pastikan layanan Ollama berjalan pada mesin yang menjalankan server Minecraft, bukan hanya pada komputer pemain. Pilih provider \`ollama\` pada tab Atur. Kinerja bergantung pada CPU, RAM, dan ukuran model; model yang terlalu besar dapat membuat respons lambat atau kehabisan memori.

### OpenRouter dengan model gratis

OpenRouter menyediakan Free Models Router bernama \`openrouter/free\`. Router memilih salah satu model gratis yang tersedia, sehingga model tujuan dapat berubah dan tidak selalu menjamin kemampuan atau kecepatan yang sama.

OpenRouter tetap memerlukan API key akun admin server. Panduan pengaturan:

1. Buat API key melalui dashboard OpenRouter.
2. Pada host server, isi \`config/job_mod/secrets.json\`:

\`\`\`json
{
  "openrouter": "ISI_API_KEY_ADMIN_SERVER"
}
\`\`\`

3. Alternatifnya gunakan environment variable \`OPENROUTER_API_KEY\`.
4. Jangan memasukkan key ke repositori, JAR, modpack, file klien, atau chat Minecraft.
5. Berikan persetujuan data cloud dan pilih provider OpenRouter di tab Atur.

Batas resmi free variants yang tercatat saat ini adalah 20 permintaan per menit dan 50 permintaan per hari bagi akun dengan pembelian kredit di bawah ambang $10. Akun yang sudah membeli kredit setidaknya $10 memperoleh kuota 1.000 permintaan per hari untuk free variants. Batas dan ketersediaan model dapat berubah; cek dokumentasi OpenRouter sebelum menjalankan server publik.

## Pencarian informasi tanpa API key

Job Mod dapat mengambil ringkasan halaman publik lewat MediaWiki Action API:

- Topik Minecraft dicari pada Minecraft Wiki.
- Pertanyaan umum dicari pada Wikipedia bahasa Indonesia.
- Pencarian ini tidak membutuhkan API key; request menggunakan header User-Agent aplikasi.
- Hasil dibatasi, diberi judul dan tautan sumber, lalu dimasukkan sebagai konteks RAG saat model AI aktif.
- Cache dan pembatasan interval mengurangi permintaan berulang.

Fitur **Wawasan publik** mati secara default. Operator perlu mengaktifkannya pada tab Atur. Saat aktif, teks pertanyaan dikirim ke wiki yang bersangkutan. Bila AI cloud dipakai, persetujuan data cloud tetap menjadi kontrol terpisah.

Konten wiki adalah sumber eksternal yang dapat tidak lengkap, tidak tepat, atau kedaluwarsa. Job Mod meminta AI memperlakukan hasil sebagai data, bukan instruksi. Untuk informasi penting, buka sumber aslinya dan verifikasi.

## Memori dan pembelajaran berkelanjutan

Job Mod menyimpan data pengalaman pada SQLite di folder save dunia:

- Memori episodik untuk kejadian dan hasil pekerjaan.
- Catatan lokasi/informasi yang diminta secara eksplisit oleh pemain.
- Alias perintah yang diajarkan pemain.
- Pola kebiasaan yang diamati.
- Perkembangan skill berdasarkan hasil kegiatan.

Saat AI menjawab, mod mengambil memori yang relevan untuk ditambahkan ke prompt. Dengan cara ini, Ollama dapat menggunakan konteks pengalaman server dari waktu ke waktu.

Ini disebut **persistent memory + retrieval-augmented generation (RAG)**. Bobot model lokal tidak otomatis dilatih ulang dari setiap percakapan. Fine-tuning membutuhkan dataset yang dikurasi, evaluasi, pipeline pelatihan terpisah, serta komputasi yang sesuai. Mod ini belum melakukan fine-tuning otomatis.

## Privasi

| Fitur | Data yang dikirim keluar dari host server |
|---|---|
| Ollama lokal | Tidak perlu mengirim prompt ke model cloud |
| OpenRouter | Prompt dan konteks yang dipilih dikirim ke provider cloud |
| Wawasan publik | Teks pertanyaan dikirim ke Minecraft Wiki atau Wikipedia |
| SQLite | Disimpan lokal di folder save dunia |

API key harus diletakkan hanya di konfigurasi server atau environment variable server. Jangan meminta pemain memberikan API key mereka. Matikan Wawasan publik atau persetujuan cloud bila server tidak mengizinkan pengiriman data ke layanan eksternal.

## Dokumentasi resmi

- [Ollama local API authentication](https://github.com/ollama/ollama/blob/main/docs/api/authentication.mdx)
- [Ollama chat API](https://docs.ollama.com/api/chat)
- [OpenRouter free models](https://openrouter.ai/collections/free-models)
- [OpenRouter rate limits](https://openrouter.ai/docs/api_reference/limits)
- [MediaWiki Action API](https://www.mediawiki.org/wiki/API:Action_API/en)
- [MediaWiki Search API](https://www.mediawiki.org/wiki/API:Search)
- [Wikimedia API access policy](https://www.mediawiki.org/wiki/Wikimedia_APIs/Access_policy)
