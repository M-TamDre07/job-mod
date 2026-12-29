# Minecraft versions, assets, and optional mod integration

## Fabric API files inspected

These are version-specific Fabric API aggregate JARs. They are not interchangeable:

| Minecraft target | Uploaded Fabric API | Java baseline | Fabric Loader minimum | Status in Job Mod |
|---|---|---:|---:|---|
| 1.20.1 | Existing project dependency: 0.92.2+1.20.1 | 17 | 0.15.x | Existing tested baseline |
| 1.21.3 | 0.114.1+1.21.3 | 21 | 0.16.8 | Port branch in progress; not released |
| 1.21.4 | 0.119.4+1.21.4 | 21 | 0.16.9 | Not yet ported |
| 26.1.2 | 0.155.5+26.1.2 | 25 | 0.18.4 | Not yet ported |
| 26.2 | 0.161.2+26.2 | 25 | 0.18.4 | Not yet ported |
| 26.4.1 | 0.170.1+26.4.1 | 25 | 0.20.0 | Not yet ported |

The dependency metadata inside each uploaded JAR was inspected directly. The mod must be built against the matching Minecraft version, mappings, Loader, Java toolchain, and Fabric API. Dropping a newer Fabric API JAR into an older Minecraft profile does not make that profile compatible.

## Minecraft assets dataset

Reference repository: https://github.com/InventivetalentDev/minecraft-assets/tree/26.4.1

The 26.4.1 tree contains resource metadata such as entity texture folders, language JSON, blockstate JSON, item/block models, sounds, and the launcher version manifest. The inspected tree contains about 28,964 files, including 762 entity texture files, 1,313 blockstate JSON files, 148 language files, and 4,231 texture files.

The mod only stores a small curated entity metadata index in `job_mod/knowledge/minecraft_entities_26_4_1.json`. It records registry IDs, translation keys, texture group names, social-policy labels, and concise gameplay notes. The asset source does not itself encode mob AI behavior or mod compatibility. Social descriptions are authored separately and are checked against the live runtime registry before they can be used as local factual answers.

The project does not bundle vanilla Minecraft textures or copy all upstream assets into the Job Mod JAR. Vanilla assets should be referenced through Minecraft's own resource namespace at runtime. This keeps the mod smaller and avoids repackaging the game's full asset library.

## Adaptive integration architecture

- Core code depends only on Fabric Loader and the selected Fabric API version; it does not hard-depend on other gameplay mods.
- Runtime entity IDs are read from the live entity registry. Unknown modded entities are still identified by namespace and translated display name.
- Optional integrations can implement `com.jobmod.api.compat.CompatProvider` and register it under the Fabric entrypoint key `job_mod:compat`.
- An adapter may provide a concise description for entities owned by its mod. It must not mutate another mod's entities or goals.
- Without an adapter, Job Mod uses a safe generic observation fallback. It does not claim support for another mod's custom inventories, abilities, or AI.

## Learning model

The entity index and nearby-world context are supplied to the language model as retrieval context. Persistent memory still uses the existing SQLite memory database. This is retrieval-augmented generation and contextual adaptation, not continuous weight training or fine-tuning of the LLM.

## Size target

A 35 MB JAR is not a technical requirement. Shipping more vanilla assets mostly duplicates content already present in the Minecraft client and does not make the AI smarter. Prefer compact JSON metadata and opt-in extensions; bundle custom textures only when Job Mod owns or is licensed to redistribute them.


Texture packs are generated separately for the uploaded Minecraft targets; see [RESOURCE_PACKS.md](RESOURCE_PACKS.md). A texture pack is not a substitute for a compatible Fabric mod build.
