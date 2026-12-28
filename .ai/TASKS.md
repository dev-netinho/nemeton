# TASKS — Nemeton

Checklist sequencial de execução em tarefas atômicas. Conclua, valide e marque uma tarefa por vez antes de avançar para a próxima.

## Em Andamento

- [ ] **T-07**: Validar login real in-game (Java `26.3`/`26.4.1`, Horizon Rust Edition e Bedrock `26.60–26.71`), executar `/nemetonadmin construir` no mundo novo e disparar `squaremap fullrender world` para popular o mapa web inicial.

## Próximas Tarefas

- [ ] **T-08**: Se clientes Bedrock `26.60–26.71` encontrarem bloqueio de sinalização no túnel UDP legado do Playit, migrar o túnel Bedrock no painel do `playit.gg` para o tipo `Minecraft Bedrock (NetherNet)` apontando para `127.0.0.1:19132`.
- [ ] **T-09**: Reavaliar upgrade de Paper `26.3` → `26.4.1` quando `Paper 26.4.1`, `squaremap`, `CoreProtect` e `WorldEdit` saírem de beta/snapshot para release estável.

## Concluídas

- [x] **T-01**: Clonar `dev-netinho/nemeton` em `/var/home/olua-dev/Dev/nemeton`, rodar `ws-bootstrap` e auditar a matriz real de versões Java + Bedrock (`2026-12-28`).
- [x] **T-02**: Alinhar arquitetura final com o usuário (`Paper 26.3` STABLE, `ONLINE_MODE=false` + `/login` com `AuthMe`/`FloodPass`, Horizon Rust Edition e mapa web em tempo real fixo).
- [x] **T-03**: Atualizar `NemetonCore` (`pom.xml`, `plugin.yml`, `ci.yml`, `NemetonPlusService`, `ResourcePackService`, `config.yml`) para `Paper 26.3` / `Java 25` + `maven-shade-plugin:3.6.2` e validar `./mvnw clean verify` (`8/8` testes com MariaDB 11.7).
- [x] **T-04**: Atualizar `resourcepacks/` (Faithful 32x `java-latest` + `bedrock-latest`, `min_format: 84`/`max_format: 104`, novo SHA-1 `74279c02...`) e `ops/datapacks/vanilla-plus/pack.mcmeta`.
- [x] **T-05**: Atualizar `compose.yml`, `.env.example`, `scripts/fetch-content.sh` (portável com `python3 zipfile` + 7 plugins fixados por SHA-256) e `scripts/deploy.sh`.
- [x] **T-06**: Remontar stack limpa na `koss-vps` com `.env`/`playit.toml`/`discord-provision.json` em `chmod 600`, `nemeton-playit.service` (`v2.1.1`), cron de backup 6/6h e validar `15/15` plugins, `https://nemeton.olua.me` (`200`) e `https://mapa-nemeton.olua.me` (`200`).
