#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

read_property() {
  local key="$1"
  sed -n "s/^${key}=//p" gradle.properties | head -n 1 | tr -d '\r'
}

MOD_VERSION="$(read_property mod_version)"
MINECRAFT_VERSION="$(read_property minecraft_version)"
if [[ -z "$MOD_VERSION" || -z "$MINECRAFT_VERSION" ]]; then
  echo "mod_version atau minecraft_version tidak ditemukan di gradle.properties" >&2
  exit 1
fi

MAIN_JAR="$(find build/libs -maxdepth 1 -type f -name 'job_mod-*.jar' ! -name '*-dev.jar' ! -name '*-sources.jar' | sort | head -n 1)"
if [[ -z "$MAIN_JAR" ]]; then
  echo "JAR utama tidak ditemukan. Pastikan tugas Gradle build berhasil." >&2
  exit 1
fi

rm -rf dist
mkdir -p dist
PACKAGE_NAME="Job-Mod-${MOD_VERSION}-Fabric-${MINECRAFT_VERSION}.jar"
cp "$MAIN_JAR" "dist/$PACKAGE_NAME"

SOURCE_JAR="$(find build/libs -maxdepth 1 -type f -name 'job_mod-*-sources.jar' | sort | head -n 1)"
if [[ -n "$SOURCE_JAR" ]]; then
  cp "$SOURCE_JAR" "dist/Job-Mod-${MOD_VERSION}-sources.jar"
fi

cp README.md CHANGELOG.md LICENSE dist/
python3 tools/package_resourcepacks.py --output dist

(
  cd dist
  sha256sum ./*.jar ./*.zip > SHA256SUMS.txt
)

echo "Paket berhasil disiapkan:"
ls -lh dist/
echo
cat dist/SHA256SUMS.txt
