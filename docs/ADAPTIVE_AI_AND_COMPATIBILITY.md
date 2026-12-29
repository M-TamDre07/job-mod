# Minecraft versions, assets, and optional mod integration

## Fabric API files inspected

These are version-specific Fabric API aggregate JARs. They are not interchangeable:

| Minecraft target | Uploaded Fabric API | Java baseline | Fabric Loader minimum | Status in Job Mod |
|---|---|---:|---:|---|
| 1.20.1 | Existing project dependency: 0.92.2+1.20.1 | 17 | 0.15.x | CI build and 36 unit tests pass; in-game test still needed |
| 1.21.3 | 0.114.1+1.21.3 | 21 | 0.16.8 | Experimental port branch exists but does not compile; not supported |
| 1.21.4 | 0.119.4+1.21.4 | 21 | 0.16.9 | Not ported |
| 26.1.2 | 0.155.5+26.1.2 | 25 | 0.18.4 | Not ported |
| 26.2 | 0.161.2+26.2 | 25 | 0.18.4 | Not ported |
| 26.4.1 | 0.170.1+26.4.1 | 25 | 0.20.0 | Not ported |

The dependency metadata inside each uploaded JAR was inspected directly. The mod must be built against the matching Minecraft version, mappings, Loader, Java toolchain, and Fabric API. Dropping a newer Fabric API JAR into an older Minecraft profile does not make that profile compatible.

The 1.21.3 experiment is intentionally isolated from the 1.20.1 baseline. Its first compile surfaced changes in entity data tracking, server/client custom-payload networking, entity renderer state generics, item-stack registry-aware NBT, recipes/loot APIs, screen-handler factories, and entity lifecycle method signatures. That branch is not a usable 1.21.3 release. The other uploaded versions are not ported yet.

## Minecraft assets dataset

Reference repository: https://github.com/InventivetalentDev/minecraft-assets/tree/26.4.1

The 26.4.1 tree contains resource metadata such as entity texture folders, language JSON, blockstate JSON, item/block models, sounds, and the launcher version manifest. The inspected tree contains about 28,964 files, including 762 entity texture files, 1,313 blockstate JSON files, 148 language files, and 4,231 texture files.

The mod only stores a small curated index of 27 entity profiles in `job_mod/knowledge/minecraft_entities_26_4_1.json`. It records registry IDs, translation keys, texture group names, social-policy labels, and concise gameplay notes. The asset source does not itself encode mob AI behavior or mod compatibility. Social descriptions are authored separately and are checked against the live runtime registry before they can be used as local factual answers.

The live behavior added so far is deliberately narrow: while hired and idle, Job can look toward a nearby known mob, give a short greeting for a villager/trader, or comment to its owner that it is giving an iron golem space. This is not a villager dialogue system and does not open trades, take inventories, assign professions, or control another mob.

The project does not bundle vanilla Minecraft textures or copy all upstream assets into the Job Mod JAR. Vanilla assets should be referenced through Minecraft's own resource namespace at runtime. This keeps the mod smaller and avoids repackaging the game's full asset library.

## Adaptive integration architecture

- Core code depends only on Fabric Loader and the selected Fabric API version; it does not hard-depend on other gameplay mods.
- Runtime entity IDs are read from the live entity registry. Unknown modded entities are still identified by namespace and translated display name.
- Optional integrations can implement `com.jobmod.api.compat.CompatProvider` and register it under the Fabric entrypoint key `job_mod:compat`.
- An adapter may provide a concise description for entities owned by its mod. It must not mutate another mod's entities or goals.
- No third-party compatibility adapters are bundled yet. The interface is an extension point, not automatic support for every mod.
- Without an adapter, Job Mod can still read the runtime entity ID and display name and pass a generic observation to its AI. It does not claim support for another mod's custom inventories, abilities, recipes, blocks, or AI.

## Learning model

The entity index and nearby-world context are supplied to the language model as retrieval context. Persistent memory still uses the existing SQLite memory database. This is retrieval-augmented generation and contextual adaptation, not continuous weight training or fine-tuning of the LLM.

## Size target

A 35 MB JAR is not a technical requirement. The uploaded 1.0.0-beta JAR measured 14,716,715 bytes; its nested SQLite JDBC driver accounted for 14,127,746 bytes because it packages native SQLite support. Shipping more vanilla assets mostly duplicates content already present in the Minecraft client and does not make the AI smarter. Prefer compact JSON metadata and opt-in extensions; bundle custom textures only when Job Mod owns or is licensed to redistribute them.

The latest CI package remains about 15 MB for the main mod JAR, plus small texture ZIPs. The six texture ZIPs are packaging/metadata outputs only: they do not mean a matching mod JAR exists for those Minecraft versions.


Texture packs are generated separately for the uploaded Minecraft targets; see [RESOURCE_PACKS.md](RESOURCE_PACKS.md). A texture pack is not a substitute for a compatible Fabric mod build.
