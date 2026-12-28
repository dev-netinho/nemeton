#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DESTINATION="$ROOT/runtime/datapacks/Vanilla+_structures.zip"
URL='https://cdn.modrinth.com/data/61OqWYQI/versions/MgDgu5tP/Vanilla%2B_structures.zip'
ORIGINAL_SHA256='48e0138970348e566f2ccea581d07afc956b7c3a2c2e1e0518402d2a4e72ded1'
METADATA="$ROOT/ops/datapacks/vanilla-plus/pack.mcmeta"

mkdir -p "$(dirname "$DESTINATION")"
if [[ ! -f "$DESTINATION" ]] || ! unzip -p "$DESTINATION" pack.mcmeta | cmp --silent - "$METADATA"; then
  curl --fail --location --silent --show-error "$URL" --output "$DESTINATION.tmp"
  echo "$ORIGINAL_SHA256  $DESTINATION.tmp" | sha256sum --check --status
  zip -d "$DESTINATION.tmp" pack.mcmeta >/dev/null
  (cd "$(dirname "$METADATA")" && zip -j "$DESTINATION.tmp" pack.mcmeta >/dev/null)
  unzip -p "$DESTINATION.tmp" pack.mcmeta | cmp --silent - "$METADATA"
  mv "$DESTINATION.tmp" "$DESTINATION"
fi

PLUGINS_DIR="$ROOT/runtime/plugins"
mkdir -p "$PLUGINS_DIR"

fetch_plugin() {
  local name="$1"
  local url="$2"
  local sha256="$3"
  local dest="$PLUGINS_DIR/$name"
  if [[ ! -f "$dest" ]] || ! echo "$sha256  $dest" | sha256sum --check --status; then
    curl --fail --location --silent --show-error "$url" --output "$dest.tmp"
    echo "$sha256  $dest.tmp" | sha256sum --check --status
    mv "$dest.tmp" "$dest"
  fi
}

# Pinned plugins verified by SHA-256 for Paper 26.3 + Java 26.4.1 / Horizon + Bedrock 26.40-26.71
fetch_plugin "Citizens.jar" \
  "https://ci.citizensnpcs.co/job/Citizens2/4287/artifact/dist/target/Citizens-2.0.45-b4287.jar" \
  "35cbb4c4e987c149f7db4b38ef56452cf3887081d0475f275ac217e79555c3ce"

fetch_plugin "Geyser-Spigot.jar" \
  "https://download.geysermc.org/v2/projects/geyser/versions/2.13.0/builds/1358/downloads/spigot" \
  "464c357ef558d2ce888eccbd999becede5089e9c6126eb51d51379a4aa18187a"

fetch_plugin "floodgate-spigot.jar" \
  "https://download.geysermc.org/v2/projects/floodgate/versions/2.2.5/builds/143/downloads/spigot" \
  "139e2cf7fbe5cc58f2533c1fc560395cbf1b7cd304667c6b19537e1486c628f1"

fetch_plugin "ViaVersion.jar" \
  "https://cdn.modrinth.com/data/P1OZGk5p/versions/1pHnnvih/ViaVersion-5.13.3-SNAPSHOT.jar" \
  "e683c63888ad7d4edbc70b563802e9190ebc73e881041aba2c49a683ec59ade7"

fetch_plugin "AuthMe-Paper.jar" \
  "https://cdn.modrinth.com/data/9js4IEHC/versions/KsbSNRYB/AuthMe-6.1.0-Paper.jar" \
  "5fcab1fe8c3bc367880c7d4c2d10788c5e654963f51e3e807acb3ada0d60ce07"

fetch_plugin "FloodPass.jar" \
  "https://cdn.modrinth.com/data/yDmGzdkh/versions/ScfBPBdV/FloodPass-1.0.7.jar" \
  "1dca651e6b6fc137803a655b909227ebe9ddf636fe0f31b425ab73cec521722f"

fetch_plugin "SkinsRestorer.jar" \
  "https://cdn.modrinth.com/data/TsLS8Py5/versions/kDI5xf0m/SkinsRestorer.jar" \
  "d0e39d8bb2032e53a23ef9c9fc19bc2b8d0c08a130e28a77a9754089b4a1ccc3"
