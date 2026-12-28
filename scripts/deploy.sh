#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [[ ! -f .env ]]; then
  echo "Crie .env a partir de .env.example antes do deploy." >&2
  exit 1
fi

for key in MARIADB_ROOT_PASSWORD DB_PASSWORD RCON_PASSWORD; do
  value="$(grep -E "^${key}=" .env | tail -1 | cut -d= -f2- || true)"
  if [[ -z "$value" || "$value" == replace-with-* || "$value" == "change-me" ]]; then
    echo "Defina ${key} com um segredo real no .env antes do deploy." >&2
    exit 1
  fi
done

if [[ ! -f runtime/plugins/NemetonCore.jar ]]; then
  ./mvnw clean package
  mkdir -p runtime/plugins
  cp target/nemeton-core-*-SNAPSHOT.jar runtime/plugins/NemetonCore.jar
elif [[ "${SKIP_BUILD:-0}" != "1" ]]; then
  ./mvnw clean package
  mkdir -p runtime/plugins
  cp target/nemeton-core-*-SNAPSHOT.jar runtime/plugins/NemetonCore.jar
fi

./scripts/fetch-content.sh

mkdir -p data/minecraft/world/datapacks data/minecraft/plugins/Geyser-Spigot/packs data/minecraft/plugins/Geyser-Spigot/custom_mappings
cp runtime/datapacks/Vanilla+_structures.zip data/minecraft/world/datapacks/Vanilla+_structures.zip
cp resourcepacks/dist/Nemeton-Bedrock.mcpack data/minecraft/plugins/Geyser-Spigot/packs/Nemeton-Bedrock.mcpack
cp resourcepacks/geyser/nemeton-items.json data/minecraft/plugins/Geyser-Spigot/custom_mappings/nemeton-items.json

docker compose -f compose.yml config --quiet
docker compose -f compose.yml up -d
docker compose -f compose.yml ps
