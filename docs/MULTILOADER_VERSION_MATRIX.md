# Matriks port Minecraft dan mod loader

## Keputusan arsitektur

Target jangka dekat adalah **Fabric + NeoForge** dengan satu modul logika bersama menggunakan Architectury. Ini memberi jalur non-Fabric yang realistis tanpa menyalin seluruh AI dua kali.

Struktur yang dituju:

```text
job-mod/
  common/       # AI, task planner, memory, world rules, block knowledge
  fabric/       # Fabric entrypoint, event bridge, registry, networking, client hooks
  neoforge/     # NeoForge entrypoint, event bridge, registry, networking, client hooks
  docs/
```

Dokumentasi Architectury menyarankan modul `common` untuk sebagian besar logika dan modul loader terpisah untuk entrypoint serta implementasi khusus platform. Pada target terbaru, generator resminya menghasilkan `common`, `fabric`, dan `neoforge`. Sumber:
- https://docs.architectury.dev/api/getting-started/project-structure/
- https://docs.architectury.dev/api/getting-started/setup/
- https://generate.architectury.dev/

**Belum ada JAR NeoForge/Forge/Quilt yang selesai dibuat oleh branch ini.** Struktur di atas adalah arah port, bukan klaim dukungan yang sudah tersedia.

## Target yang dikirim

| Minecraft | Fabric API dari paket yang dikirim | Java yang dibutuhkan | Loader minimum dari API | Jalur tambahan | Status Job Mod |
|---|---|---:|---:|---|---|
| 1.20.1 | 0.92.2+1.20.1 | 17 | 0.15.11 pada baseline repo | Forge dapat dipertimbangkan sebagai port terpisah | Fabric adalah baseline yang sudah pernah dibangun dan dites oleh CI; belum playtest |
| 1.21.3 | 0.114.1+1.21.3 | 21 | 0.16.8 | Architectury API 14.0.4 tersedia untuk Fabric dan NeoForge 1.21.3 | Branch eksperimen ada, tetapi kompilasi mod masih gagal; bukan versi siap main |
| 1.21.4 | 0.119.4+1.21.4 | 21 | 0.16.9 | Architectury API 15.0.x tersedia untuk Fabric dan NeoForge | Belum diport |
| 26.1.2 | 0.155.5+26.1.2 | 25 | 0.18.4 pada metadata API yang dikirim | Architectury API 20.1.18; syarat Architectury meminta Loader 0.18.5+ dan NeoForge 26.1.2.99+ | Belum diport |
| 26.2 | 0.161.2+26.2 | 25 | 0.18.4 pada metadata API yang dikirim | Architectury API 21.2.16; syarat Architectury meminta Loader 0.19.5+ dan NeoForge 26.2.0.82+ | Belum diport |
| 26.4.1 | 0.170.1+26.4.1 | 25 | 0.20.0 pada metadata API yang dikirim | Architectury API 23.3.6; syarat Architectury meminta Loader 0.20.0+ dan NeoForge 26.4.1.0-beta+ | Belum diport |

Sumber versi yang diverifikasi:
- Fabric version selector untuk 26.4.1 merekomendasikan Fabric Loader 0.20.1 dan Fabric API 0.170.1+26.4.1: https://fabricmc.net/develop/
- Architectury API 14.0.4 tersedia untuk Fabric dan NeoForge pada 1.21.3: https://modrinth.com/mod/architectury-api/version/14.0.4%2Bfabric dan https://modrinth.com/mod/architectury-api/version/14.0.4%2Bneoforge
- Architectury API 15.0.2/15.0.3 tersedia untuk Fabric dan NeoForge 1.21.4: https://modrinth.com/mod/architectury-api/version/15.0.2%2Bfabric dan https://modrinth.com/mod/architectury-api/version/15.0.2%2Bneoforge
- Architectury API 20.1.18 untuk 26.1.2: https://modrinth.com/mod/architectury-api/version/20.1.18%2Bfabric dan https://modrinth.com/mod/architectury-api/version/20.1.18%2Bneoforge
- Architectury API 21.2.16 untuk 26.2: https://modrinth.com/mod/architectury-api/version/21.2.16%2Bfabric dan https://modrinth.com/mod/architectury-api/version/21.2.16%2Bneoforge
- Architectury API 23.3.6 untuk 26.4.1: https://modrinth.com/mod/architectury-api/version/23.3.6%2Bfabric dan https://modrinth.com/mod/architectury-api/version/23.3.6%2Bneoforge
- Architectury API minimum toolchain untuk 26.1.2: https://docs.architectury.dev/api/26.1.x/getting-started/setup/
- Architectury API minimum toolchain untuk 26.2: https://docs.architectury.dev/api/26.2.x/getting-started/setup/
- Architectury API minimum toolchain untuk 26.4.1: https://docs.architectury.dev/api/26.4.x/getting-started/setup/

Perhatikan bahwa Loader minimum pada Fabric API yang dikirim tidak selalu sama dengan Loader minimum yang diminta Architectury. Jika memakai Architectury, ikuti minimum yang lebih tinggi. Versi JDK, mappings, Loom, API loader, dan library harus dipin per target; jangan menggunakan satu dependency set untuk semua versi.

## Kebijakan port

1. Pertahankan baseline Fabric 1.20.1 sebagai jalur pembanding hingga versi lain punya test matrix sendiri.
2. Pindahkan aturan dunia, parser perintah, goal selection, klasifikasi blok, memory model, dan task contracts ke `common` bila tidak bergantung pada API loader.
3. Pindahkan registrasi mob, event hooks, networking, config directory, screen handler, rendering, dan client lifecycle ke adapter loader.
4. Buat build matrix terpisah per versi Minecraft. Jangan mengubah properti versi di satu build lalu menganggap JAR yang sama kompatibel pada versi lain.
5. Setiap target harus lulus: compile, unit tests, GameTest/integration test bila tersedia, dedicated-server startup, client startup, create/load world, entity persistence, dan multiplayer.
6. Forge serta Quilt tetap target lanjutan. Tambahkan hanya setelah Fabric dan NeoForge berhasil, bukan dengan mengganti nama mod metadata.

## Status yang tidak boleh disalahartikan

- Resource pack ZIP untuk versi Minecraft bukan mod JAR untuk versi tersebut.
- Fabric API yang terpasang tidak mengubah kompatibilitas JAR yang dibangun untuk versi Minecraft lain.
- Architectury menyederhanakan lapisan lintas loader tetapi tidak menghapus perbedaan Minecraft API antarversi.
- Build sukses tidak membuktikan interaksi mob, simpan/muat dunia, atau multiplayer sudah stabil.
