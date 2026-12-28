# TASKS — Nemeton

Checklist sequencial de execução em tarefas atômicas. Conclua, valide e marque uma tarefa por vez antes de avançar para a próxima.

## Em Andamento

- [ ] **T-02**: Aguardar aprovação do plano de atualização Java + Bedrock (`Paper 26.3` + `ViaVersion` + `Geyser 2.13.0`) e dimensionamento para `koss-vps`.

## Próximas Tarefas

- [ ] **T-03**: Atualizar `pom.xml`, `plugin.yml`, `.github/workflows/ci.yml` e eventuais correções no `NemetonCore` para `Paper 26.3` / `Java 25` e validar `./mvnw clean verify`.
- [ ] **T-04**: Atualizar `resourcepacks/` (`pack.mcmeta`, `manifest.json`, commits Faithful 32x) e `ops/datapacks/vanilla-plus/pack.mcmeta`, regenerando e validando os pacotes Java/Bedrock.
- [ ] **T-05**: Atualizar `compose.yml`, `.env.example` e `scripts/fetch-content.sh` (plugins, Citizens, Geyser/Floodgate, limites de RAM/CPU e hardening de `site`).
- [ ] **T-06**: Remontar a stack limpa na `koss-vps` reaproveitando `/home/olua_developer/backups/nemeton-env-archive/` com `chmod 600` e validar Java, Bedrock, plugins, mapa, site e backup.

## Concluídas

- [x] **T-01**: Clonar `dev-netinho/nemeton` em `/var/home/olua-dev/Dev/nemeton`, rodar `ws-bootstrap`, inspecionar o repo e auditar a matriz real de versões Java + Bedrock (`2026-12-28`).
