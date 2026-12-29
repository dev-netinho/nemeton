# DATA_CONTRACT — Nemeton

## Banco de Dados (MariaDB — Flyway)

- Migrations em `src/main/resources/db/migration/` (executadas via `Flyway.configure(Database.class.getClassLoader())` com baseline automático em bancos legados):
  - `V1__initial_schema.sql`: tabelas base de clãs, membros, claims, santuários, alianças, raids e journal de blocos (`raid_block_changes`).
  - `V2__clan_trust_and_permanent_war.sql`: confiança de clã/santuário e estado permanente de guerra.
  - `V3__siege_system.sql`: cercos 24/7 (`clan_sieges`) e escudos pós-cerco de 12h (`clan_siege_shields`).
- Acesso JDBC via variáveis de ambiente (`DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`), recusando senha padrão `change-me`.

## Variáveis de Ambiente (`.env` — fora do Git, `chmod 600`)

- Segredos: `MARIADB_ROOT_PASSWORD`, `DB_PASSWORD`, `RCON_PASSWORD`, `DISCORD_BOT_TOKEN`, `RESTIC_PASSWORD`.
- Configuração runtime: `DB_NAME`, `DB_USER`, `TZ`, `MC_IMAGE`, `MC_VERSION`, `MC_MEMORY`, `MC_INIT_MEMORY`, `MC_MEMORY_LIMIT`, `MC_MAX_PLAYERS`, `MC_VIEW_DISTANCE`, `MC_SIMULATION_DISTANCE`, `DB_MEMORY_LIMIT`, `DISCORD_GUILD_ID`, `RESTIC_REPOSITORY`, `RCLONE_REMOTE`.

## Itens Customizados e Resource Packs (Java ↔ Bedrock)

- Namespace Java: `nemeton:<id>` (com compatibilidade `nemetoncore:<id>`) + `CustomModelData` legado para Geyser:
  - `7101` `root_essence` (`minecraft:amethyst_shard`)
  - `7102` `root_blade` (`minecraft:diamond_sword`)
  - `7103` `warden_axe` (`minecraft:diamond_axe`)
  - `7104` `sentinel_chestplate` (`minecraft:diamond_chestplate`)
  - `7105` `abyss_heart` (`minecraft:nether_star`)
  - `7106` `end_heart` (`minecraft:dragon_breath`)
  - `7107` `siege_charge` (`minecraft:tnt`) — Carga de Cerco (`4x TNT + 4x Essência + 1x Olho do Fim`)
  - `7110` `backpack` (`minecraft:bundle`)
- Mapeamento Geyser: `resourcepacks/geyser/nemeton-items.json` (`format_version: 2`, `type: "legacy"`).
- Entrega Java: `resource-pack.java-url` + `resource-pack.java-sha1` em `config.yml`.
- Entrega Bedrock: `Nemeton-Bedrock.mcpack` em `plugins/Geyser-Spigot/packs/` + `nemeton-items.json` em `plugins/Geyser-Spigot/custom_mappings/`.

## Regiões WorldGuard & DNS

- Prioridades WorldGuard: `nemeton_hub` (`100`) > `sanctuary_*` (`50`, com `ENTRY=DENY`) > `siege_*` (`25`, explosões + acesso a baús durante cerco ativo) > `raid_*` (`20`) > `clan_*` (`10`, com `PVP=ALLOW`).
- DNS (`olua.me`):
  - Java: `SRV _minecraft._tcp.nemeton.olua.me` (DNS-only → Playit TCP).
  - Bedrock: `CNAME b.nemeton.olua.me` (DNS-only → Playit UDP).
  - Site: `https://nemeton.olua.me` (Cloudflare proxied).
