# ARCHITECTURE — Nemeton

## Visão Geral

Servidor SMP comunitário crossplay **Minecraft Java + Bedrock** hospedado em instância única **PaperMC** na `koss-vps`, com o plugin autoral `NemetonCore` (`dev.nemeton`), persistência em **MariaDB 11.7**, site estático em `site/` e packs visuais determinísticos em `resourcepacks/`.

## Componentes Principais

- **`NemetonCore` (`src/main/java/dev/nemeton/`)**:
  - `domain/` + `state/ServerState.java`: modelo puro (clãs, alianças, claims, santuários, máquina de estados de raid `DECLARED → SCHEDULED → ACTIVE → RESTORING → COMPLETED`) com índices em memória para zero consulta JDBC no hot path.
  - `persistence/` (`Database.java`, `NemetonRepository.java`, Flyway `V1`–`V8`): HikariCP + MariaDB.
  - `integration/`: `RegionGateway` (WorldGuard prioridades 100/50/25/20/10), `BedrockForms` (reflexão para Floodgate/Cumulus), `DiscordBridge` e `DiscordCommands` (reflexão na sessão JDA do DiscordSRV, incluindo `/coroa`).
  - `service/`: `LobbyService` (clareira/árvore + NPCs Citizens + admin de eventos/apoiadores), `NemetonPlusService` (drops/forja/catálogo visual 3×3), `BossEventService` (4 Bosses + rituais), `TrophyService` (4 Troféus físicos colocáveis e roubáveis em Cerco), `MarketService` (Mercado Offline da Mara em Esmeraldas/Diamantes), `SupplyDropService` (Supply Drops diários), `CrownService` (Coroa da Clareira mensal + Monumento no Hub), `SupporterService` (motor de Apoiador 0% P2W, `LuckPerms`, cargo Discord `✨ Apoiador`, `/fly` seguro, cosméticos, `/hat`, bancadas portáteis, flair de território, cor da poeira de borda e Mural no Hub), `ClaimWandService` (Enxada de Demarcação `NETHERITE_HOE` temporária bloco a bloco + renderizador de perímetro externo em `Particle.DUST`), `CheckpointService` (5 checkpoints `/ponto`/`/home` iguais para todos no Overworld/Nether/The End + `/tpa`/`/tpahere`/`/tpaccept`/`/tpadeny` com GUI 27 slots Java/Horizon, Cumulus Forms Bedrock, botões clicáveis e anti-exploit), `TutorialService` + `TutorialCinematicRunner` + `TutorialDioramaRunner` (Jornada do Nemeton v2 `/tutorial`: voo cinematográfico de 15s `AuthMe`-aware na Clareira, Caderno de 6 Capítulos Java GUI/Bedrock Forms com 5 Dioramas 3D per-player e 8 Marcos Orgânicos `nemeton:tutorial/*` sem `BossBar` e sem recompensas em itens), `ArmorStandPoseService` (poses de Suporte de Armaduras no Santuário/Clã), `SiegeService` (Cerco 24/7), `BackpackService`, `TradeService`, `GraveService`, `MapService`, `ResourcePackService`, `RaidService`, `ClanService`, `ClaimService`, `AllianceService`, `TeleportService`, `ExperienceService`.
- **Runtime Docker (`compose.yml`)**:
  - `database` (`mariadb:11.7`, `512M` RAM)
  - `minecraft` (`itzg/minecraft-server:java25`, `TYPE=PAPER`, `MODRINTH_PROJECTS` + plugins montados de `./runtime/plugins`)
  - `api` (`./api`, `python:3.13-alpine` + `PyMySQL`, `user: 1000:1000`, `read_only`, `cap_drop: ALL`, `64M` RAM, rede interna `default`, cache TTL 15s, somente-leitura no MariaDB expondo `/api/health` e `/api/live`)
  - `site` (`nginxinc/nginx-unprivileged:1.27-alpine`, `read_only`, `64M` RAM, servindo `./site` + proxy reverso `/api/` para `api:8090` + proxy de sinalização Bedrock NetherNet `^~ /v1/join` para `minecraft:19132` via `ops/nginx/site.conf` em `nemeton.olua.me`)
  - Conectividade pública de jogo: Java/Horizon em `nemeton.olua.me` (SRV `_minecraft._tcp.nemeton.olua.me` → Playit TCP), Bedrock `26.40–26.71` em `nemeton.olua.me:443` (sinalização HTTPS `/v1/join` via Cloudflare Edge TLS + Traefik + Nginx → `minecraft:19132` + mídia WebRTC UDP via Playit IPv4 `147.185.221.212:59460` com fallback `NXS` `hybrid`/`assisted-joins`), mapa web (`squaremap` em `127.0.0.1:8100` → `https://mapa-nemeton.olua.me`).
- **Site Público 3D v3 (`web/` → `site/`, `PRODUCT.md`, `DESIGN.md`)**:
  - Projeto estático **Vite + TypeScript (`strict: true`) + Three.js + WebGL2/GLSL** em `web/`, compilando para arquivos estáticos puros em `site/`.
  - **Layout lateral assimétrico (Opção 2):** coluna esquerda com manifesto + dock de conexão + selos de edição (scroll 100% livre); palco 3D dedicado na direita que expande suavemente no hover (`hover-expand`) ativando `OrbitControls.enableZoom = true` na rodinha do mouse e devolvendo o scroll normal da página ao sair.
  - **Conforto visual & anti-moiré:** atlas pixel art `512×512` com gutters extrudados + `magFilter = NearestFilter` + `minFilter = LinearMipmapLinearFilter` + `anisotropy` máximo, paleta orgânica de folhagem/grama sem estática, 3 anéis esguios e limpos, `96` esporos suaves concentrados na Árvore, **6 marcadores 3D de Tutoriais** (`web/src/scene/landmarks3d.ts`), **Pulso Ao Vivo da Clareira (`#ao-vivo` via `/api/live`)**, **Central de Tutoriais (`#tutoriais`)** e **Livro de Comandos (`#comandos`, 6 abas)**.
- **Conteúdo e Packs (`scripts/`, `resourcepacks/`, `ops/`)**:
  - `scripts/fetch-content.sh`: baixa e valida por SHA-256 o datapack `Vanilla+ Structures` e `Citizens.jar`.
  - `scripts/build-resource-packs.py`: mescla Faithful 32x Java/Bedrock com o overlay autoral do Nemeton e gera `resourcepacks/dist/Nemeton-Java.zip`, `.sha1`, `Nemeton-Bedrock.mcpack` e `resourcepacks/geyser/nemeton-items.json`.
