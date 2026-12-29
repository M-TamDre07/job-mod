#!/usr/bin/env python3
"""Build version-specific selectable texture packs from Job Mod-owned textures."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/job_mod"
TEXTURES = (
    "textures/entity/job.png",
    "textures/entity/taska.png",
    "textures/entity/backpack.png",
)
# Legacy pack_format is used through 1.21.8. 26.x uses min_format/max_format.
TARGETS = (
    ("1.20.1", {"pack_format": 15}),
    ("1.21.3", {"pack_format": 42}),
    ("1.21.4", {"pack_format": 46}),
    ("26.1.2", {"min_format": [84, 0], "max_format": 84}),
    ("26.2", {"min_format": [88, 0], "max_format": 88}),
    ("26.4.1", {"min_format": [104, 0], "max_format": 104}),
)

def build(output: Path, mc_version: str, format_fields: dict[str, object]) -> Path:
    output.mkdir(parents=True, exist_ok=True)
    target = output / f"Job-Mod-Textures-Minecraft-{mc_version}.zip"
    pack = {
        **format_fields,
        "description": f"Job Mod entity textures for Minecraft Java {mc_version}",
    }
    metadata = {"pack": pack}
    with ZipFile(target, "w", compression=ZIP_DEFLATED, compresslevel=9) as archive:
        archive.writestr("pack.mcmeta", json.dumps(metadata, ensure_ascii=False, indent=2) + "\n")
        archive.write(ASSETS / "icon.png", "pack.png")
        for relative in TEXTURES:
            source = ASSETS / relative
            if not source.is_file():
                raise FileNotFoundError(f"Missing Job Mod texture: {source}")
            archive.write(source, f"assets/job_mod/{relative}")
        archive.writestr(
            "README.txt",
            "Job Mod texture pack\n"
            f"Target Minecraft Java: {mc_version}\n"
            f"pack.mcmeta: {json.dumps(pack, ensure_ascii=False)}\n\n"
            "Install this ZIP without extracting it into the resourcepacks folder.\n"
            "Enable it from Options > Resource Packs.\n"
            "This pack only supplies textures; the matching Job Mod Fabric build is still required.\n",
        )

    with ZipFile(target) as archive:
        names = set(archive.namelist())
        required = {"pack.mcmeta", "pack.png", "README.txt"} | {
            f"assets/job_mod/{item}" for item in TEXTURES
        }
        missing = required - names
        if missing:
            raise RuntimeError(f"{target.name} is missing files: {sorted(missing)}")
        parsed = json.loads(archive.read("pack.mcmeta"))
        if parsed.get("pack") != pack:
            raise RuntimeError(f"Unexpected pack metadata in {target.name}")
        for relative in TEXTURES:
            if not archive.read(f"assets/job_mod/{relative}").startswith(b"\x89PNG\r\n\x1a\n"):
                raise RuntimeError(f"Invalid PNG: {relative}")
    return target

def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, default=ROOT / "dist")
    args = parser.parse_args()
    for mc_version, format_fields in TARGETS:
        print(f"Created and verified {build(args.output, mc_version, format_fields)}")

if __name__ == "__main__":
    main()
