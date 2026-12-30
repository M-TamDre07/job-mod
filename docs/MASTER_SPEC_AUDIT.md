# Audit spesifikasi utama Job Mod

Basis audit: `Job Mod Master Engineering Specification.docx` (47 halaman) dan source branch `main` per 30 Desember 2026. Status di bawah membedakan kode yang sudah ada dari perilaku yang belum diuji langsung.

## Kemampuan yang sudah memiliki implementasi

| Area | Kode saat ini | Penilaian |
|---|---|---|
| Dua identitas Job/Taska | Satu kelas `CompanionEntity`, CharacterId terpisah, registry PersistentState, UUID, NBT | Fondasi ada; uji save/unload/dimension masih perlu |
| Backpack | 72 slot per entitas, NBT persistence, handler server-side | Fondasi ada; perlu test overflow, reload, multiplayer |
| Memori episodik | SQLite, bounded episodic history | Ada; database calls masih sinkron pada sebagian jalur server |
| Skill progression | XP/level, success/failure counters | Ada; evaluasi kualitas dan efisiensi belum lengkap |
| LLM provider | Ollama/local endpoint dan cloud provider opsional, asynchronous ask | Ada; deterministic fallback berjalan, tetapi goal planning belum menjadi HTN/GOAP penuh |
| World awareness | Mendeteksi hostile mobs, lava, resource nodes, health/hunger, biome, dimension | Ada; sebelumnya resource list banyak memakai nama blok statis |
| Navigation | Vanilla navigation plus recovery untuk stuck, climb, bridge, dan dig yang dibatasi safety | Parsial; belum punya route memory atau skor hazard/path yang lengkap |
| Task execution | Chop, mine, crop work, fish, craft/smelt via recipe planner, camp/pack, horse, torch, collect | Skill nyata tetapi cakupan tidak lengkap dan sebagian mode perlu evaluasi |
| Relationship | Trust, familiarity, FRIEND/NEUTRAL/HOSTILE thresholds, static trade offers | Ada; preference, restitution, and meaningful event rules masih perlu pengembangan |
| Optional mod adapters | `job_mod:compat` untuk deskripsi entity/item/block | Read-only metadata only; bukan universal mod compatibility |

## Perbaikan dalam branch ini

- Tambah `BlockKnowledge` sebagai aturan klasifikasi dan scoring yang terpisah dari Fabric.
- Unknown block/modded block gagal tertutup (tidak otomatis dipanen) kecuali tag/runtime facts cukup jelas.
- Memeriksa block entity, cairan, block yang tak bisa dihancurkan, protected zones, bahaya lava, bangunan pemain, kecocokan alat, jarak dan biaya lintasan.
- Mining target mulai dinilai berdasarkan skor kandidat, bukan hanya blok terdekat pertama. Skor lintasan saat ini masih menggunakan jarak geometris sebagai proxy; navigasi nyata tetap dilakukan oleh `Travel`.
- Resource awareness membaca ore tags runtime dan memakai registry identifier penuh. Target hanya diproses bila chunk sudah termuat.
- Health maksimum Job dan Taska diselaraskan ke 40 HP sesuai spesifikasi utama.
- SQLite relationship menyimpan preferences JSON terpisah dari trust, likes/dislikes diturunkan dari kejadian berulang, dan trust UPSERT tidak lagi mengganti seluruh row.
- Hadiah makanan merupakan aksi eksplisit pemain yang divalidasi server, diterima hanya bila makanan aman (tanpa status effects) dan ruang ransel tersedia.
- Memilih pekerjaan berulang dapat menjadi sinyal preferensi aktivitas; observasi player behavior memakai game tick dan confidence terbatas.
- Permintaan maaf saja tidak lagi menaikkan trust. Reconciliation/restitution berbasis item atau Emerald belum selesai dan tidak boleh ditampilkan seolah-olah tersedia.

## Kesenjangan kritis menurut spesifikasi

| Area | Status | Langkah berikutnya |
|---|---|---|
| Common AI core lintas loader | Belum ada | Pisahkan common model/logic dari Fabric lifecycle, networking, registries, GUI, render, and events |
| NeoForge port | Belum ada | Mulai dari template Architectury dengan common/fabric/neoforge |
| Forge/Quilt ports | Belum ada | Fase lanjutan selepas Fabric + NeoForge |
| Target Minecraft 1.21.3 | Belum compile | Perbaiki API changes lintas entity, payload networking, render state, item/NBT, recipes dan screen handler |
| Target Minecraft 1.21.4 dan 26.x | Belum compile/port | Port terpisah memakai JDK, mappings, Loom, Fabric/NeoForge versions yang cocok |
| Block recognition untuk mod lain | Parsial | Integrasikan structured adapter/tag provenance untuk mod yang dipilih; unknown block remains protected |
| Navigation quality | Parsial | Measure route failure, avoid hazards, keep bounded scans, add waypoint/route memory and integration tests |
| Social preferences | Implementasi awal | Tambah UI/backend exposure, preference decay, relationship audit trail, and persistence tests |
| Restitution | Belum tersedia | Design transaction ledger; verify item or Emerald return on server before trust adjustment |
| Threat handling | Parsial | Perkuat threat classification, safe distance, retreat/disengage, hazard-aware routing, owner/twin alerts |
| Twin shared events | Parsial | Gunakan table twin_alerts dengan acknowledgment dan event identity |
| Offline learning | Parsial | Memori lokal sudah ada; ensure every supported skill can complete without remote model |
| Database background I/O | Belum selesai | Move expensive writes/queries to bounded worker queue with server-thread callbacks |
| In-game QA | Belum selesai | Client startup, dedicated server, save/load, unload/reload, multiplayer, resource pack, AI behavior |
| Tests | Unit tests ada | Tambah GameTests/integration tests untuk world and entity behavior |

## Acceptance gates untuk klaim “siap dimainkan”

Jangan menandai release sebagai stable sampai semua gates ini terdokumentasi:

1. Build and unit tests lulus pada setiap target versi/loader yang disebut didukung.
2. Client dapat launch dan membuka world tanpa crash.
3. Dedicated server dapat start, load, save, unload/reload world.
4. Job dan Taska tidak duplikat setelah relog, teleport dimensi, chunk unload/reload, restart server, atau multiplayer.
5. Backpack items tidak hilang atau duplikat saat transfer, task completion, departure, death-prevention, dan save/load.
6. Work tasks menghormati mobGriefing, protected zones, block entities, player structures, hazards, chunk-loaded rules, and resource/tool constraints.
7. Offline mode bisa menjalankan skill yang dideklarasikan tanpa provider remote.
8. Perf sampling dilakukan pada perangkat low-end dan dedicated server.
9. Regression tests mencakup trust/preference and migration from existing save database.
10. Beta notes state exact version matrix and all known limitations.

