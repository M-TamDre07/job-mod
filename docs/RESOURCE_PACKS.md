# Job Mod texture packs

Job Mod keeps its original entity textures in the mod JAR so that the companion renders correctly even when no optional resource pack is installed. The release also provides separate resource pack ZIPs for players who want the texture files as a selectable pack or need to override them later.

## Downloads

| Minecraft Java | Resource pack format | File |
|---|---:|---|
| 1.20.1 | 15 | \`Job-Mod-Textures-Minecraft-1.20.1.zip\` |
| 1.21.3 | 42 | \`Job-Mod-Textures-Minecraft-1.21.3.zip\` |

Do not rename one version's metadata to make it appear compatible with another game version. Use the matching ZIP.

## Installation

1. Download the texture pack ZIP matching the exact Minecraft version.
2. Do not extract it.
3. Place the ZIP in the game's \`resourcepacks\` directory.
4. Open Options > Resource Packs and move Job Mod Textures to the active column.
5. Keep the Job Mod Fabric JAR installed. The resource pack supplies textures only; it does not register entities or add companion behavior.

Resource pack path:
- Windows: \`%APPDATA%\\.minecraft\\resourcepacks\`
- Linux: \`~/.minecraft/resourcepacks\`
- macOS: \`~/Library/Application Support/minecraft/resourcepacks\`

## Asset layout

The ZIP contains:
- \`assets/job_mod/textures/entity/job.png\`
- \`assets/job_mod/textures/entity/taska.png\`
- \`assets/job_mod/textures/entity/backpack.png\`
- \`pack.png\` and \`pack.mcmeta\`

Only the \`job_mod\` namespace is overridden. Vanilla Minecraft textures are untouched.

## Validation

The packaging script checks required paths, PNG signatures, and the expected \`pack_format\` before CI creates the release checksum.

- 1.20.1 uses resource pack format 15.
- 1.21.3 uses resource pack format 42.

A resource pack and a Fabric mod are different artifacts. The game compatibility requirement for the mod JAR is declared by \`fabric.mod.json\`; resource pack \`pack_format\` does not make an incompatible mod JAR compatible.
