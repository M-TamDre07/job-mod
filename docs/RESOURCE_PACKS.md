# Job Mod texture packs

The main mod JAR already contains the textures required to render Job and Taska. These ZIPs are optional selectable packs containing the same Job Mod-owned PNG assets. They allow players to override or replace the textures without editing the mod JAR.

## Version-specific downloads

| Minecraft Java | Resource pack metadata |
|---|---|
| 1.20.1 | \`pack_format: 15\` |
| 1.21.3 | \`pack_format: 42\` |
| 1.21.4 | \`pack_format: 46\` |
| 26.1.2 | \`min_format: [84, 0]\`, \`max_format: 84\` |
| 26.2 | \`min_format: [88, 0]\`, \`max_format: 88\` |
| 26.4.1 | \`min_format: [104, 0]\`, \`max_format: 104\` |

Use the ZIP matching the installed Minecraft version. Do not change the version metadata manually to force compatibility.

**Current mod-JAR status:** only Minecraft 1.20.1 has a CI-built Job Mod JAR. The other ZIPs validate resource-pack metadata and file layout only; there is no compatible 1.21.3, 1.21.4, or 26.x Job Mod JAR yet. A texture pack without the matching mod cannot add Job or Taska to the game.

## Installation

1. Download the exact-version Job Mod texture ZIP from the GitHub Release or CI package.
2. Keep the ZIP compressed; do not extract it.
3. Place it in the game's \`resourcepacks\` folder.
4. Open Options > Resource Packs, then enable Job Mod Textures.
5. The matching Job Mod Fabric JAR is still required to spawn and run the companions.

Resource pack directories:
- Windows: \`%APPDATA%\\.minecraft\\resourcepacks\`
- Linux: \`~/.minecraft/resourcepacks\`
- macOS: \`~/Library/Application Support/minecraft/resourcepacks\`

## Contents

- \`assets/job_mod/textures/entity/job.png\`
- \`assets/job_mod/textures/entity/taska.png\`
- \`assets/job_mod/textures/entity/backpack.png\`
- \`pack.png\`
- \`pack.mcmeta\`
- \`README.txt\`

These ZIPs only include Job Mod's own texture files. They do not redistribute Minecraft's vanilla assets and do not make the mod JAR compatible with a different Minecraft version.

## Validation

CI creates each ZIP and verifies its metadata, expected paths, and PNG signatures before calculating SHA-256 checksums. Metadata targets are kept distinct because the resource pack format changed over Minecraft releases.


## Scope and compatibility note
A resource-pack format number describes the texture ZIP metadata only. It does not prove that the Java mod itself runs on that Minecraft version. Each mod JAR must declare and be built against the exact Minecraft, Yarn mappings, Fabric Loader, Fabric API, and Java version.

The mod's own Job/Taska textures remain embedded in the matching mod JAR. The optional ZIPs only make those same textures separately selectable; they do not contain vanilla Minecraft art.
