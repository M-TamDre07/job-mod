#!/usr/bin/env python3
"""Build version-specific Job Mod texture packs from the canonical mod textures."""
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
PACKS = (
    ("1.20.1", 15, "Job Mod textures for Minecraft Java 1.20.1 (resource pack format 15)."),
    ("1.21.3", 42, "Job Mod textures for Minecraft Java 1.21.3 (resource pack format 42)."),
)

def build(output: Path, mc_version: str, pack_format: int, description: str) -> Path:
    output.mkdir(parents=True, exist_ok=True)
    target = output / f"Job-Mod-Textures-Minecraft-{mc_version}.zip"
    metadata = {
        "pack": {
            "pack_format": pack_format,
            "description": description,
        }
    }
    with ZipFile(target, "w", compression=ZIP_DEFLATED, compresslevel=9) as archive:
        archive.writestr("pack.mcmeta", json.dumps(metadata, ensure_ascii=False, indent=2) + "\n")
        archive.write(ASSETS / "icon.png", "pack.png")
        for relative in TEXTURES:
            source = ASSETS / relative
            if not source.is_file():
                raise FileNotFoundError(f"Missing canonical texture: {source}")
            archive.write(source, f"assets/job_mod/{relative}")
        archive.writestr(
            "README.txt",
            "Job Mod texture pack\n"
            f"Target Minecraft Java: {mc_version}\n"
            f"Resource pack format: {pack_format}\n\n"
            "Install the ZIP without extracting it into the game's resourcepacks folder.\n"
            "Enable it in Options > Resource Packs.\n"
            "The Job Mod Fabric mod is still required for Job and Taska entities.\n",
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
        if parsed.get("pack", {}).get("pack_format") != pack_format:
            raise RuntimeError(f"Wrong pack_format in {target.name}")
        for relative in TEXTURES:
            data = archive.read(f"assets/job_mod/{relative}")
            if not data.startswith(b"\x89PNG\r\n\x1a\n"):
                raise RuntimeError(f"Invalid PNG: {relative}")
    return target

def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, default=ROOT / "dist")
    args = parser.parse_args()
    for mc, pack_format, desc in PACKS:
        target = build(args.output, mc, pack_format, desc)
        print(f"Created and verified {target}")

if __name__ == "__main__":
    main()
