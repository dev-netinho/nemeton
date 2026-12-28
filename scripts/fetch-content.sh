#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DESTINATION="$ROOT/runtime/datapacks/Vanilla+_structures.zip"
URL='https://cdn.modrinth.com/data/61OqWYQI/versions/MgDgu5tP/Vanilla%2B_structures.zip'
ORIGINAL_SHA256='48e0138970348e566f2ccea581d07afc956b7c3a2c2e1e0518402d2a4e72ded1'
METADATA="$ROOT/ops/datapacks/vanilla-plus/pack.mcmeta"

mkdir -p "$(dirname "$DESTINATION")"
python3 - "$DESTINATION" "$URL" "$ORIGINAL_SHA256" "$METADATA" <<'PY'
import hashlib, os, sys, urllib.request, zipfile
from pathlib import Path

dest = Path(sys.argv[1])
url = sys.argv[2]
expected_sha = sys.argv[3]
meta_path = Path(sys.argv[4])
meta_bytes = meta_path.read_bytes()

needs_build = True
if dest.is_file():
    try:
        with zipfile.ZipFile(dest) as zf:
            if zf.read("pack.mcmeta") == meta_bytes:
                needs_build = False
    except Exception:
        pass

if needs_build:
    tmp_orig = dest.with_suffix(".orig.tmp")
    tmp_out = dest.with_suffix(".tmp")
    req = urllib.request.Request(url, headers={"User-Agent": "nemeton-fetch/1.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        data = r.read()
    digest = hashlib.sha256(data).hexdigest()
    if digest != expected_sha:
        raise SystemExit(f"SHA256 mismatch for Vanilla+ Structures: {digest} != {expected_sha}")
    tmp_orig.write_bytes(data)
    with zipfile.ZipFile(tmp_orig, "r") as zin, zipfile.ZipFile(tmp_out, "w", compression=zipfile.ZIP_DEFLATED) as zout:
        for item in zin.infolist():
            if item.filename == "pack.mcmeta":
                continue
            zout.writestr(item, zin.read(item.filename))
        zout.writestr("pack.mcmeta", meta_bytes)
    tmp_orig.unlink(missing_ok=True)
    os.replace(tmp_out, dest)
PY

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
