# AGENTS.md — Nemeton

Constituição local deste repositório para agentes de engenharia assistida por IA.

## 1. Identidade do Projeto

- **Projeto**: `Nemeton`
- **Stack / Tecnologias**: `Java (Paper API + Maven ./mvnw)`, `PaperMC`, `GeyserMC + Floodgate`, `WorldEdit + WorldGuard`, `Citizens2`, `DiscordSRV`, `squaremap`, `MariaDB 11.7`, `Docker Compose`, `Python 3 (Pillow para resourcepacks)`, `HTML/CSS/JS estático (site/)`
- **Índice no Cérebro**: `/var/home/olua-dev/Documentos/Obsidian Vault/Workstation/03-Projetos/Nemeton/Indice.md`

## 2. Regras e Referências Obrigatórias

Antes de propor ou executar qualquer alteração, siga as regras globais do Cérebro (`/var/home/olua-dev/Documentos/Obsidian Vault/Workstation/01-Core/REGRAS-UNIVERSAIS.md` + playbooks vinculados no `Indice.md`) e leia os contratos locais deste repositório:

1. **Arquitetura Local**: `.ai/ARCHITECTURE.md`
2. **Contratos e Interfaces**: `.ai/DATA_CONTRACT.md`
3. **Decisões Arquiteturais**: `.ai/DECISOES.md`
4. **Fila de Execução**: `.ai/TASKS.md`

## 3. Comandos de Validação

- **Build / Verificação (`NemetonCore`)**: `./mvnw clean verify` (requer JDK compatível com `maven.compiler.release` em `pom.xml`)
- **Compose**: `docker compose -f compose.yml config --quiet`
- **Resource Packs (Java + Bedrock)**: `python3 scripts/build-resource-packs.py`

## 4. Restrições Específicas do Repositório

- Nunca commitar nem imprimir valores de `.env`, `playit.toml`, `discord-provision.json`, tokens do Discord/Cloudflare ou credenciais de banco/RCON.
- Nunca atualizar Paper, Geyser, WorldGuard ou Citizens direto em produção sem validar a matriz de compatibilidade e backups.
- Na `koss-vps`, nunca tocar em `/srv/deefy-supabase/supabase-source/docker/` nem estourar o orçamento de RAM/CPU compartilhado com os demais serviços e o tenant `yan`.
- Manter compatibilidade crossplay Java + Bedrock em comandos, formulários (`BedrockForms`), itens (`Nemeton+`) e `resourcepacks/`.
- Atualizar `.ai/TASKS.md` ao concluir cada tarefa e `.ai/DECISOES.md` ao registrar decisões ou alternativas descartadas.
