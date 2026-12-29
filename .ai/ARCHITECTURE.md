# ARCHITECTURE — Nemeton

## Visão Geral

Servidor SMP comunitário crossplay **Minecraft Java + Bedrock** hospedado em instância única **PaperMC** na `koss-vps`, com o plugin autoral `NemetonCore` (`dev.nemeton`), persistência em **MariaDB 11.7**, site estático em `site/` e packs visuais determinísticos em `resourcepacks/`.

## Componentes Principais

- **`NemetonCore` (`src/main/java/dev/nemeton/`)**:
  - `domain/` + `state/ServerState.java`: modelo puro (clãs, alianças, claims, santuários, máquina de estados de raid `DECLARED → SCHEDULED → ACTIVE → RESTORING → COMPLETED`) com índices em memória para zero consulta JDBC no hot path.
  - `persistence/` (`Database.java`, `NemetonRepository.java`, Flyway `V1`–`V6`): HikariCP + MariaDB.
  - `integration/`: `RegionGateway` (WorldGuard prioridades 100/50/25/20/10), `BedrockForms` (reflexão para Floodgate/Cumulus), `DiscordBridge` e `DiscordCommands` (reflexão na sessão JDA do DiscordSRV, incluindo `/coroa`).
  - `service/`: `LobbyService` (clareira/árvore + NPCs Citizens + admin de eventos/apoiadores), `NemetonPlusService` (drops/forja/catálogo visual 3×3), `BossEventService` (4 Bosses + rituais), `TrophyService` (4 Troféus físicos colocáveis e roubáveis em Cerco), `MarketService` (Mercado Offline da Mara em Esmeraldas/Diamantes), `SupplyDropService` (Supply Drops diários), `CrownService` (Coroa da Clareira mensal + Monumento no Hub), `SupporterService` (motor de Apoiador 0% P2W, `LuckPerms`, cargo Discord `✨ Apoiador`, `/fly` seguro, cosméticos, `/hat`, bancadas portáteis, flair de território, cor da poeira de borda e Mural no Hub), `ClaimWandService` (Enxada de Demarcação `NETHERITE_HOE` temporária bloco a bloco + renderizador de perímetro externo em `Particle.DUST`), `TutorialService` + `TutorialCinematicRunner` + `TutorialDioramaRunner` (Jornada do Nemeton v2 `/tutorial`: voo cinematográfico de 15s `AuthMe`-aware na Clareira, Caderno de 6 Capítulos Java GUI/Bedrock Forms com 5 Dioramas 3D per-player e 8 Marcos Orgânicos `nemeton:tutorial/*` sem `BossBar` e sem recompensas em itens), `ArmorStandPoseService` (poses de Suporte de Armaduras no Santuário/Clã), `SiegeService` (Cerco 24/7), `BackpackService`, `TradeService`, `GraveService`, `MapService`, `ResourcePackService`, `RaidService`, `ClanService`, `ClaimService`, `AllianceService`, `TeleportService`, `ExperienceService`.
- **Runtime Docker (`compose.yml`)**:
  - `database` (`mariadb:11.7`)
  - `minecraft` (`itzg/minecraft-server:java25`, `TYPE=PAPER`, `MODRINTH_PROJECTS` + plugins montados de `./runtime/plugins`)
  - `site` (`nginxinc/nginx-unprivileged:1.27-alpine`, `read_only`, `64M` RAM, servindo `./site` para `nemeton.olua.me`)
  - Conectividade pública de jogo: Playit (TCP Java via SRV `_minecraft._tcp.nemeton.olua.me` e UDP Bedrock via CNAME `b.nemeton.olua.me`), mapa web (`squaremap` em `127.0.0.1:8100`).
- **Site Público 3D (`web/` → `site/`, `PRODUCT.md`, `DESIGN.md`)**:
  - Projeto estático **Vite + TypeScript (`strict: true`) + Three.js + WebGL2/GLSL** em `web/`, compilando para arquivos estáticos puros em `site/` (sem Node.js no runtime da VPS).
  - Geometria voxel face-culled com Per-Vertex Baked AO + **atlas pixel art `512×512` com gutters extrudados (`magFilter = NearestFilter` + `minFilter = LinearMipmapLinearFilter` + `anisotropy` máximo)** em `web/src/scene/textures.ts` sobre os blocos reais de `LobbyBlueprint.java`, feixe quadrado rotativo de Beacon + nuvens quadradas, 3 anéis nos materiais do jogo (`Java`/Esmeralda, `Bedrock`/Diamante, `Horizon`/Cobre com âncoras dinâmicas voltadas à câmera), **6 marcadores 3D de Tutoriais** (`web/src/scene/landmarks3d.ts`) sincronizados com a hotbar e a **Central de Tutoriais v2** (`#tutoriais`: Primeiros Passos, Santuário & Enxada, Mercado Físico, Cerco 24/7, 4 Bosses & Nemeton+, Coroa & Apoiador 0% P2W), `OrbitControls.enableZoom = false` (scroll 100% livre + controles `− / + / Centralizar 3D`) e fontes auto-hospedadas em `site/fonts/`.
- **Conteúdo e Packs (`scripts/`, `resourcepacks/`, `ops/`)**:
  - `scripts/fetch-content.sh`: baixa e valida por SHA-256 o datapack `Vanilla+ Structures` e `Citizens.jar`.
  - `scripts/build-resource-packs.py`: mescla Faithful 32x Java/Bedrock com o overlay autoral do Nemeton e gera `resourcepacks/dist/Nemeton-Java.zip`, `.sha1`, `Nemeton-Bedrock.mcpack` e `resourcepacks/geyser/nemeton-items.json`.
