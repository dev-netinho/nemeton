# DATA_CONTRACT — Nemeton

## Banco de Dados (MariaDB — Flyway)

- Migrations em `src/main/resources/db/migration/` (executadas via `Flyway.configure(Database.class.getClassLoader())` com baseline automático em bancos legados):
  - `V1__initial_schema.sql`: tabelas base de clãs, membros, claims, santuários, alianças, raids e journal de blocos (`raid_block_changes`).
  - `V2__clan_trust_and_permanent_war.sql`: confiança de clã/santuário e estado permanente de guerra.
  - `V3__siege_system.sql`: cercos 24/7 (`clan_sieges`) e escudos pós-cerco de 12h (`clan_siege_shields`).
  - `V4__phase2_bosses_market_events.sql`: troféus físicos de clã (`clan_trophies`), mercado offline (`market_listings`, `market_deliveries`), placar/campeões mensais da Coroa da Clareira (`season_scores`, `season_champions`) e histórico de abates de Bosses (`boss_kills`).
  - `V5__supporters_system.sql`: tabela `supporters` (`player_uuid` PK, `player_name`, `discord_id`, `tier` `MONTHLY|LIFETIME`, `status` `ACTIVE|EXPIRED|REVOKED`, `started_at`, `expires_at`, `payment_provider` `MANUAL|MERCADOPAGO`, `external_payment_id` UNIQUE nullable, `nick_color`, `title_text`, `particle_style`, `join_effect`, `clan_tag_color`, `territory_greeting`, `updated_at`) pronta para webhook Mercado Pago na Fase 4.
  - `V6__block_exact_territories.sql`: tabelas `sanctuary_areas` e `clan_claim_areas` (`id` PK, `world_name`, `min_x`, `min_z`, `max_x`, `max_z`) com migração automática sem perda das tabelas legadas `sanctuaries`/`clan_claims` + coluna `supporters.border_color` (`DEFAULT` ou cor cosmética da poeira de borda).
  - `V7__supporter_orders.sql`: tabelas `known_players` (`player_uuid` PK, `player_name`, `player_name_lower` UNIQUE) e `supporter_orders` (`order_id` PK, `player_uuid`, `tier`, `payment_method` `PIX|CHECKOUT_PRO`, `amount_brl`, `status` `PENDING|APPROVED|FULFILLED|REJECTED|EXPIRED`, `mp_payment_id` UNIQUE nullable, `mp_preference_id`, `pix_qr_code`, `pix_qr_base64`, `checkout_url`).
  - `V8__player_checkpoints.sql`: tabela `player_checkpoints` (`player_uuid`, `name_lower`, `display_name`, `world_name`, `x`, `y`, `z`, `yaw`, `pitch`, `created_at`, `updated_at`, PK `(player_uuid, name_lower)`).
  - `V9__clan_enemies.sql`: tabela `clan_enemies` (`clan_a`, `clan_b` em ordem canônica, `declared_by_clan`, `created_at`, PK `(clan_a, clan_b)`, FKs `ON DELETE CASCADE` para `clans(id)`).
- Acesso JDBC via variáveis de ambiente (`DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`), recusando senha padrão `change-me`.

## Contrato de UX Crossplay, Diplomacia e Ajuda Clicável (`NemetonGuiService` + `ChatHelpFormatter`)

- **Paridade total (digitado ↔ interface):** toda ação de `/menu`, `/clan` e `/santuario` funciona tanto por comando digitado quanto por interface visual Java/Horizon (`<= 26` chars em todos os títulos) e `BedrockForms`.
- **Tag do Clã no Chat & Tab (`SupporterService.refreshVisual`):** `[TAG]` colorido exibido antes do nick via `displayName()` / `playerListName()` para todos os membros de clã (composto com Apoiador e `[Campeão]`, sem renderer customizado no `AsyncChatEvent` para compatibilidade total com `DiscordSRV`), com `HoverEvent` detalhado e `ClickEvent.runCommand("/clan info <tag>")`.
- **Ajuda clicável (`ChatHelpFormatter`):** `/clan`, `/santuario`, `/ponto`, `/tpa`/`/tpahere`, `/cerco`, `/raid`, `/mercado`, `/troca` e `/menu` aceitam `help` e `ajuda` (com tab-complete), exibindo 1 comando por linha com `HoverEvent` e `ClickEvent.suggestCommand`.
- **Edição, Dissolução e Diplomacia de Clã:** `/clan renomear <nome>`, `/clan tag <tag>` (`PATCH` no cargo/canais Discord), `/clan cor [cor]` (cosmético de Apoiador líder/vice), `/clan transferir <jogador>`, `/clan dissolver confirmar` (bloqueado em Cerco/Raid ativo ou com Troféus colocados; devolve diamantes do cofre ao líder; limpa `raids` terminais na mesma transação; remove cargos Discord preservando histórico do canal), `/clan inimigo <tag>` e `/clan paz <tag>` (rivalidade simétrica bloqueando aliança ativa).

## Contrato de Checkpoints & TPA (`CheckpointService` + `TeleportService`)

- **Configuração (`config.yml`):** bloco `teleports:` com `max-checkpoints: 5` (igual para todos — estritamente 0% P2W), `warmup-seconds: 3` (cancela ao mover `> 0.5` bloco, tomar dano ou entrar em combate), `cooldown-seconds: 60` e `tpa-expire-seconds: 60`.
- **Comandos crossplay (Java/Horizon GUI 27 slots `<= 26` chars + Bedrock Cumulus `SimpleForm`/`CustomForm`/`ModalForm`):** `/ponto` (`/home`, `/checkpoint`, `/pontos`, `/homes`), `/ponto marcar <nome>` (`/sethome [nome]`), `/ponto ir <nome>` (`/home <nome>`), `/ponto remover <nome>` (`/delhome <nome>`), `/ponto lista`, `/tpa <jogador>`, `/tpahere <jogador>`, `/tpaccept [jogador]` e `/tpadeny [jogador]`.
- **Regras anti-exploit:** funciona em Overworld, Nether e The End; bloqueia marcação e teleporte durante combate (`30s`), Cerco 24/7 ou Raid ativa (remetente e destino), em Santuário alheio (`ENTRY=DENY`) sem confiança e em Território de Clã alheio sem ser membro ou confiado; valida destino seguro (sem sufocamento, lava/perigo ou vazio) e preserva anti-queda do `/fly` via `SupporterService.onTeleport`.

## Contrato de Demarcação Bloco a Bloco (`ClaimWandService`)

- **Orçamento em `blocos²`:** Santuário pessoal até `1.024 blocos²` (`4 × 256`); Clã até `12.800 blocos²` (`50 × 256`), mínimo `5×5` por retângulo, áreas conectadas lateralmente (sem sobreposição e fora do buffer do Hub).
- **Enxada de Demarcação:** `NETHERITE_HOE` encantada, temporária e intransferível (`PDC claim_wand_mode`), entregue exclusivamente na **mão principal vazia** por `/santuario marcar|expandir` e `/clan claim` (`Clique Esq` Pos1, `Clique Dir` Pos2, `Shift+Dir` / `confirmar` protege, `Shift+Esq` / `cancelar` / dropar remove). Bloqueada para arar, quebrar blocos, atacar, mover a contêineres, dropar, anunciar em `/mercado` ou equipar em `/hat`.
- **Bordas em Poeira (`Particle.DUST`):** renderização leve apenas no perímetro externo real da união de retângulos (visível só para o jogador), ativa automaticamente ao segurar a Enxada e alternável por `/santuario borda` e `/clan borda`; cor personalizável por Apoiadores em `/apoiador` (`supporters.border_color`), desligada em combate e Cerco/Raid.

## Contrato do Motor de Apoiador (0% Pay-to-Win)

- **Configuração (`config.yml`):** `discord.supporter-role-id` (cargo `✨ Apoiador` sincronizado automaticamente) e bloco `supporter:` (`enabled`, `luckperms-group`, `monthly-days`, `particle-interval-ticks`, `fall-protection-seconds`, `mural-max-entries`).
- **Comandos de jogador (crossplay Java GUI `<= 26` chars + Bedrock Forms):** `/apoiador` (`/vip`, `/apoiar`), `/fly` (`/voar` — exclusivo Clareira e próprio Santuário com anti-queda), `/hat` (`/chapeu`), `/craft`, `/loom`, `/stonecutter` (estritamente bloqueados em combate e Cerco/Raid; **sem `/enderchest`**), `/armorstand` (`/pose` ou Shift+Clique Direito no próprio Santuário ou Clã acessível).
- **Comandos admin:** `/nemetonadmin apoiador dar <jogador> <30d|vitalicio> | revogar <jogador> | listar | mural`.
- **Mural na Clareira:** `TextDisplay` protegido (`supporter_mural`) na praça Sul-Leste (`dx = 9, dz = 26`, dentro de `dx = 7..11, dz = 25..27`, `Y = 72`), espelhando o Monumento da Coroa (`dx = -9, dz = 26`).

## Variáveis de Ambiente (`.env` — fora do Git, `chmod 600`)

- Segredos: `MARIADB_ROOT_PASSWORD`, `DB_PASSWORD`, `RCON_PASSWORD`, `DISCORD_BOT_TOKEN`, `RESTIC_PASSWORD`, `MP_ACCESS_TOKEN`, `MP_WEBHOOK_SECRET`.
- Configuração runtime: `DB_NAME`, `DB_USER`, `TZ`, `MC_IMAGE`, `MC_VERSION`, `MC_MEMORY`, `MC_INIT_MEMORY`, `MC_MEMORY_LIMIT`, `MC_MAX_PLAYERS`, `MC_VIEW_DISTANCE`, `MC_SIMULATION_DISTANCE`, `DB_MEMORY_LIMIT`, `DISCORD_GUILD_ID`, `PUBLIC_BASE_URL`, `SUPPORTER_MONTHLY_PRICE_BRL`, `SUPPORTER_LIFETIME_PRICE_BRL`, `SUPPORTER_MONTHLY_DAYS`, `RESTIC_REPOSITORY`, `RCLONE_REMOTE`.

## Itens Customizados e Resource Packs (Java ↔ Bedrock)

- Namespace Java: `nemeton:<id>` (com compatibilidade `nemetoncore:<id>` nos 7 itens com sprite dedicado no pack) + `CustomModelData` Vanilla-safe em todos os itens autorais:
  - `7101` `root_essence` (`minecraft:amethyst_shard`) — Essência do Nemeton (sprite dedicado)
  - `7102` `root_blade` (`minecraft:diamond_sword`) — Lâmina do Nemeton (sprite dedicado)
  - `7103` `warden_axe` (`minecraft:diamond_axe`) — Machado do Guardião (Wither, sprite dedicado)
  - `7104` `sentinel_chestplate` (`minecraft:diamond_chestplate`) — Peitoral Sentinela (Dragon, sprite dedicado)
  - `7105` `abyss_heart` (`minecraft:nether_star`) — Coração Abissal (Wither, sprite dedicado)
  - `7106` `end_heart` (`minecraft:dragon_breath`) — Coração do Fim (Dragon, sprite dedicado)
  - `7107` `siege_charge` (`minecraft:tnt`) — Carga de Cerco (`4x TNT + 4x Essência + 1x Olho do Fim`, Vanilla-safe)
  - `7108` `tidal_eye` (`minecraft:heart_of_the_sea`) — Olho das Marés (Elder Guardian, Vanilla-safe)
  - `7109` `deep_echo` (`minecraft:echo_shard`) — Eco Profundo (Warden, Vanilla-safe)
  - `7110` `backpack` (`minecraft:bundle`) — Mochila do Nemeton (sprite dedicado)
  - `7111` `tidal_trident` (`minecraft:trident`) — Tridente das Marés (Elder Guardian relic, Vanilla-safe 3D)
  - `7112` `echo_boots` (`minecraft:diamond_boots`) — Botas do Eco Silencioso (Warden relic, ArmorTrim `DIAMOND/SILENCE`, Vanilla-safe)
  - `7113` `tidal_offering` (`minecraft:prismarine_crystals`) — Oferenda das Marés (ritual Elder Guardian, Vanilla-safe)
  - `7114` `echo_offering` (`minecraft:disc_fragment_5`) — Oferenda do Eco (ritual Warden, Vanilla-safe)
  - `7121` `trophy_abyss` (`minecraft:wither_skeleton_skull`) — Troféu Abissal (colocável/roubável em Clã)
  - `7122` `trophy_end` (`minecraft:dragon_head`) — Troféu do Fim (colocável/roubável em Clã)
  - `7123` `trophy_tidal` (`minecraft:conduit`) — Troféu das Marés (colocável/roubável em Clã)
  - `7124` `trophy_echo` (`minecraft:sculk_catalyst`) — Troféu do Eco (colocável/roubável em Clã)
- Mapeamento Geyser: `resourcepacks/geyser/nemeton-items.json` (`format_version: 2`, `type: "legacy"`, cobrindo os 7 itens com sprite dedicado em `Nemeton-Bedrock.mcpack`; demais relíquias 3D/ArmorTrim/blocos/troféus usam renderização Vanilla nativa em Java, Bedrock e Horizon para 0% textura quebrada).
- Entrega Java: `resource-pack.java-url` + `resource-pack.java-sha1` em `config.yml`.
- Entrega Bedrock: `Nemeton-Bedrock.mcpack` em `plugins/Geyser-Spigot/packs/` + `nemeton-items.json` em `plugins/Geyser-Spigot/custom_mappings/`.

## API Ao Vivo Somente-Leitura (`api/server.py` → `/api/live` & `/api/health`)

- **Transporte:** Container interno `api:8090` (`python:3.13-alpine` + `PyMySQL`, `read_only`, `user: 1000:1000`, `cap_drop: ALL`, `64M` RAM), acessível somente via proxy reverso same-origin `/api/` no `ops/nginx/site.conf` (sem porta exposta no host).
- **Segurança & Privacidade:** Sessão SQL estritamente `SET SESSION TRANSACTION READ ONLY`, cache TTL em memória de `15s`, zero exposição de `player_uuid`, `discord_id`, `external_payment_id`, `payment_provider` ou coordenadas privadas de troféus/bases.
- **Payload `GET /api/live`:**
  - `season`: `key` (`YYYY-MM` `America/Belem`), `weeklyBoss` (fórmula idêntica a `CrownRules.weeklyHighlightBoss` + `bonusPoints: 150`), `supplyDropTimes` (`["14:00","20:00","23:00"]`).
  - `summary`: contadores reais (`activeClans`, `activeTrophies`, `totalBossKills`, `activeMarketListings`, `activeSupporters`, `activeSieges`).
  - `reigningChampion`: último registro de `season_champions` ou `null`.
  - `leaderboard`: Top 10 de `season_scores` da temporada atual ordenado por `CrownRules.RANK_ORDER`.
  - `bossKills`: últimos 8 abates de `boss_kills` (sem coordenadas).
  - `supporters`: apoiadores ativos de `supporters` com `playerName`, `tier`, `titleLabel`, `startHex`/`endHex` e `startedAt`.

## Regiões WorldGuard, Sinalização Bedrock NetherNet & DNS

- Prioridades WorldGuard: `nemeton_hub` (`100`) > `sanctuary_area_*` (`50`, com `ENTRY=DENY`) > `siege_*` (`25`, explosões + acesso a baús durante cerco ativo) > `raid_*` (`20`) > `clan_area_*` (`10`, com `PVP=ALLOW`). Regiões legadas por chunk são limpas automaticamente no boot.
- **Sinalização Bedrock NetherNet (`ops/nginx/site.conf` + `Geyser-Spigot/config.yml`):**
  - Endpoints HTTP/2 públicos: `GET https://nemeton.olua.me/v1/join` (metadados/ping JSON `transportLayer: 2`, `Cache-Control: no-store`) e `POST https://nemeton.olua.me/v1/join/<id>` (handshake SDP/ICE autenticado), encaminhados por `nemeton-site-1` (`location ^~ /v1/join`) para `http://minecraft:19132` na rede Docker `nemeton_default` (`172.22.0.0/16`) com `X-Forwarded-For` limpo via `CF-Connecting-IP` (fallback `$remote_addr`), `X-Forwarded-Proto: https` e `client_max_body_size 64k`.
  - Mídia WebRTC UDP: `bedrock.signaling.mode: hybrid`, `advertise-addresses: ["147.185.221.212:59460"]` (IPv4 puro no Playit com `Proxy Protocol: None`), `advanced.bedrock.signaling-trusted-proxies: ["172.22.0.0/16"]`, `advanced.bedrock.prefer-signaling-proxy-address: true` e `advanced.nxs.assisted-joins: true`.
  - Deep link 1-clique: `minecraft://?addExternalServer=Nemeton|nemeton.olua.me:443`.
- DNS (`olua.me`):
  - Java / Horizon: `SRV _minecraft._tcp.nemeton.olua.me` (DNS-only → Playit TCP).
  - Site + Bedrock NetherNet (porta `443`): `https://nemeton.olua.me` (Cloudflare proxied → `cloudflared-olua-central` → `olua-traefik` → `nemeton-site-1`).
  - Mapa ao vivo: `https://mapa-nemeton.olua.me` (Cloudflare proxied → `olua-traefik` → `minecraft:8080`).
