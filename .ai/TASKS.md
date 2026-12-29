# TASKS — Nemeton

Checklist sequencial de execução em tarefas atômicas. Conclua, valide e marque uma tarefa por vez antes de avançar para a próxima.

## Em Andamento

- *(Aguardando teste in-game da Fase 1 ou sinal verde para iniciar `T-12B`)*

## Próximas Tarefas

- [ ] **T-12B (Fase 2 — Bosses, Mercado Offline & Eventos):** Elder Guardian + Warden (drops, 2 novas relíquias, rituais de re-invocação), 4 Troféus físicos de Clã colocáveis, Mercado Offline da Mara (`/mercado` Java GUI + Bedrock Forms em Esmeraldas/Diamantes), Escada Diária/Semanal/Mensal (Supply Drops + *Coroa da Clareira* + monumento no Hub) e melhoria de UX in-game (GUI visual 3×3 em `/mods itens` + guia mais claro para `/cerco`, capturado no teste ao vivo da Fase 1).
- [ ] **T-12C (Fase 3 — Motor de Apoiador 0% P2W):** Tabela `supporters` + `LuckPerms` + sync automático de cargo Discord + os 6 benefícios (nick colorido/título, `/fly` seguro só no Hub/próprio Santuário, partículas/`/hat`/Armor Stand/join effect, `/craft`/`/loom`/`/stonecutter` fora de combate, flair de Clã/Santuário e Mural de Apoiadores no Hub).
- [ ] **T-12D (Fase 4 — Site v3 + API Ao Vivo + Mercado Pago — *somente após aprovação in-game das Fases 1–3*):** Layout lateral estilo Opção 2 com `LinearMipmapLinearFilter` + `anisotropy` (fim do moiré mantendo close-up dos NPCs), zoom no scroll apenas sob hover no palco 3D, API ao vivo (Ranking Mensal, Bosses, Agenda, Mural) e checkout automatizado Mercado Pago (Pix/Cartão 30d + Vitalício vinculando Nick + Discord).
- [ ] **T-10**: Se clientes Bedrock `26.60–26.71` precisarem de sinalização NetherNet direta no Playit, migrar o túnel Bedrock no painel do `playit.gg` para o tipo `Minecraft Bedrock (NetherNet)` apontando para `127.0.0.1:19132`.

## Concluídas

- [x] **T-12A (Fase 1 — Fundação & Guerra Real):** Implementada, testada (`11/11` JUnit + Java 25 build), publicada (`382429e`, `c31eafd`) e validada ao vivo na `koss-vps`: (1) `DiscordSRV` com `/discord link` obrigatório corrigido (`linking.yml` + placeholders limpos), (2) Santuário pessoal `ENTRY=DENY` (WG + Bukkit defense-in-depth + sync de trust ao expandir), (3) PvP aberto 24/7 em terreno de Clã, (4) motor de **Cerco 24/7** (`SiegeService`, `Carga de Cerco` CMD `7107`, DM urgente no Discord + `@role`, 3m preparo, 30m cerco, explosões em wilderness + paredes com Obsidiana 5 TNTs / Crying Obsidian & Respawn Anchor 6 TNTs, proteção de `TileState` contra vaporização, saque 50% do Cofre, escudo 12h em Flyway `V3__siege_system.sql` + fix de `PluginClassLoader` no `Database.java`), e (5) proteção leve de TPS para farms livres (`spigot.yml` + `paper-world-defaults.yml`).

- [x] **T-11**: Repaginar o site público (`https://nemeton.olua.me`) com fluxo Impeccable **Comp-First** (`seed:fbfec554ef3c4cf8`, `DESIGN.md` + `.impeccable/design.json`, Finish Reviewer `disposition: ship` e `build-phase finish: ship`) + experiência 3D animada em Vite/Three.js/WebGL2 (`web/` → estático em `site/` servido pelo Nginx `read_only`/`64M` na `koss-vps`), com maquete voxel real de `LobbyBlueprint.java`, 3 anéis armilares rotulados `Java`, `Bedrock` e `Horizon`, zoom 3D cinematográfico nos 5 moradores e validação ao vivo (`HTTP 200` + capturas desktop/mobile).

- [x] **T-09**: Reimaginar e reconstruir completamente o Santuário/Lobby no novo `LobbyBlueprint.java` + `LobbyService.java` (`87.488` blocos fiéis à concept art `nemeton-welcome.png`: Árvore Ancestral com raízes Bézier, Coração Cristalino, 5 casinhas medievais com NPCs em `Y=72.0` exatos, gazebo/poço NW, muralha octogonal e 4 portões com torres gêmeas), validado em grade plana (`9/9` testes + 4 renders 3D) e construído ao vivo em `1340, 71, 1460` (`raio 46`).

- [x] **T-08**: Visualização/validação in-game pelo usuário (`oLuaLascado`, Lunar `26.4.1`) do cluster quíntuplo de **5 Pig Spawners naturais** em `-503, 58, -567` e relocação do spawn/hub para planície `sunflower_plains` 100% seca e plana em `1340.5, 72.0, 1460.5` (~2.740 blocos dos spawners), com limpeza total dos NPCs e hologramas antigos em `0, 0` / `22, -5`.

- [x] **T-01**: Clonar `dev-netinho/nemeton` em `/var/home/olua-dev/Dev/nemeton`, rodar `ws-bootstrap` e auditar a matriz real de versões Java + Bedrock (`2026-12-28`).
- [x] **T-02**: Alinhar arquitetura (`Paper 26.3` STABLE, `ONLINE_MODE=false` + `AuthMe`/`FloodPass`, Horizon Rust Edition e mapa web fixo em tempo real).
- [x] **T-03**: Migrar `NemetonCore` para `Paper 26.3` / `Java 25` + `maven-shade-plugin:3.6.2` e validar `./mvnw clean verify` (`8/8` testes com MariaDB `11.7`).
- [x] **T-04**: Atualizar `resourcepacks/` (Faithful 32x `java-latest`/`bedrock-latest`, `min_format: 84`/`max_format: 104`, `force-java: false`, SHA-1 `74279c02...`) e `ops/datapacks/vanilla-plus/pack.mcmeta`.
- [x] **T-05**: Atualizar `compose.yml`, `.env.example`, `scripts/fetch-content.sh` e `scripts/deploy.sh` (copiando datapack em modo `rw` para compatibilidade com `FileFixerUpper` do Paper `26.3`).
- [x] **T-06**: Remontar stack limpa na `koss-vps` com `.env`/`playit.toml`/`discord-provision.json` em `chmod 600`, `nemeton-playit.service` (`v2.1.1`), cron 6/6h e validar `15/15` plugins + `https://nemeton.olua.me` + `https://mapa-nemeton.olua.me`.
- [x] **T-07**: Gerar mundo legítimo da seed recordista `-9159128323430172662` em Vanilla `1.16.5` (carregando chunk `[-32, -36]` primeiro para disparar a colisão de Buried Treasure sobre Mineshaft), migrar pelo protocolo oficial `1.16.5 → 1.18.2 (--forceUpgrade) → 1.19.2 (--forceUpgrade) → Paper 26.3`, comprovar via RCON os **5/5 Pig Spawners naturais** (`minecraft:pig`) em `-503, 58, -567` e renderizar o `squaremap` (`100%`, `7.569` chunks).
