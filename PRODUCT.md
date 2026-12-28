# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Stack

Static production bundle served by hardened `nginxinc/nginx-unprivileged:1.27-alpine` (`read_only`, `64M` RAM) behind `olua-traefik` on `koss-vps` at `https://nemeton.olua.me`. Build tooling delegated to support rich real-time animated 3D WebGL experiences (e.g. Vite + Three.js / WebGL2 compiling down to static assets in `site/`).

## Users

Brazilian Minecraft survival players (friends and invited community) playing across **Minecraft Java (`26.3` / `26.4.1`)**, **Bedrock (`26.40–26.71`)**, and **Horizon (*Minecraft: Rust Edition*)** who want to inspect what Nemeton is, check how to connect on their client, explore the live world map, and learn the core community commands before joining.

## Product Purpose

Serve as the public gateway and living guide for the **Nemeton** Vanilla+ SMP community: communicate the persistent survival philosophy (zero pay-to-win, sanctuaries vs. clans, scheduled raids, optional Vanilla+ relics), provide frictionless copy-to-clipboard connection instructions for all supported editions, link directly to the real-time web map and Discord, and orient new players with residents and commands.

## Positioning

A persistent, zero-pay-to-win Brazilian Vanilla+ SMP built around an authored server plugin (`NemetonCore`) where Java, Bedrock, and Horizon (Rust Edition) players share one world with native cross-play menus, player-driven barter without virtual currency, safe personal sanctuaries, opt-in clan wars with arena restoration, and an always-online real-time map.

## Operating Context

- Public site: `https://nemeton.olua.me`
- Live real-time map (`squaremap 1.4.4`): `https://mapa-nemeton.olua.me` (centered on the sanctuary at `X 1340 · Z 1460`)
- Discord community: `https://discord.gg/GdsnyHGXw5`
- Java & Horizon address: `nemeton.olua.me` (`26.3` / `26.4.1`, `ONLINE_MODE=false` protected by `/register` & `/login` via AuthMe)
- Bedrock address: `b.nemeton.olua.me` port `59460` (`26.40–26.71`, automatic passwordless login via Floodgate + FloodPass)
- Capacity: `12` concurrent player slots (`MAX_PLAYERS=12`)
- Sanctuary spawn coordinates: `X 1340 · Y 72 · Z 1460` (`sunflower_plains`, safe zone radius `42`)

## Capabilities and Constraints

- Zero pay-to-win: no paid ranks, crates, or virtual economy.
- Copy-to-clipboard actions for server addresses and essential commands (`/menu`, `/kit`, `/nemeton`, `/mapa`, `/santuario`, `/clan`, `/raid`, `/troca`, `/mochila`, `/lapide`, `/mods`, `/discord link`).
- Interactive residents showcase (`Eira`, `Mara`, `Borin`, `Tarin`, `Nara`) reflecting the actual in-game NPCs and roles.
- Must remain fast, responsive, accessible, and deployable as static files inside the existing `64M` read-only Nginx container (no backend server required for the website).
- Must never expose private server credentials, internal VPS topology, or private survival locations (such as the owner's private Pig Spawner cluster).
- User explicitly requested an animated, dynamic, high-craft 3D web experience for the site redesign.

## Brand Commitments

- Name: **Nemeton** (Brazilian Portuguese copy throughout).
- Core visual emblem and concept art already owned in `site/assets/nemeton-emblem.png`, `site/assets/nemeton-welcome.png`, and resident portraits in `site/assets/npcs/{eira,mara,borin,tarin,nara}.png`.
- The sacred giant tree with glowing crystal heart, cozy medieval cottages, and stone bastion gateways is the signature landmark of the server.

## Evidence on Hand

- `site/assets/nemeton-welcome.png`: concept artwork of the Nemeton sacred tree, crystal heart, village cottages, and stone gateways.
- `site/assets/nemeton-emblem.png`: Nemeton crest/emblem icon.
- `site/assets/npcs/{eira,mara,borin,tarin,nara}.png`: 5 resident portraits.
- Live server & real-time map URL (`https://mapa-nemeton.olua.me`) and verified in-game command/NPC contracts from `NemetonCore`.
- No live player-count API proxy is currently exposed to the static site (must not fabricate live online player numbers).

## Product Principles

- **Show the real world, never fake telemetry:** every coordinate, edition, command, and map link reflects the real running server; never invent fake player counts or paid tiers.
- **Zero-friction cross-play onboarding:** a Java, Bedrock, or Horizon visitor should copy the right address and know how login works within seconds.
- **Atmosphere serves clarity:** 3D depth and motion elevate the sacred-clearing identity while keeping addresses, map access, and commands immediately legible and actionable.
- **Persistent community over server clutter:** communicate Vanilla+ restraint—no minigame hype, no rankup clichés.
