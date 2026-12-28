# DECISOES — Nemeton

## 2026-12-28 — Bootstrap na Workstation e Auditoria de Upgrade 1.21.11 → 26.x

- **Contexto:** Após a faxina da `koss-vps` (Bloco V, `2026-12-28`), o Nemeton será atualizado para a geração atual Java + Bedrock (`26.x`) e remontado de forma limpa na VPS, convivendo com `42` containers ativos e o tenant isolado `yan` (`3.5 GiB` max / `2 vCPU`).
- **Auditoria realizada:**
  - Paper `26.3` (`build 278`, `2026-12-23`) é a última linha **STABLE** oficial; Paper `26.4.1` (`build 93`, `2026-12-27`) segue em `BETA`.
  - `squaremap` (`1.4.4`) e `CoreProtect` (`25.0`) só têm release para `26.3` (sem build para `26.4.1`), e `WorldEdit` para `26.4.1` ainda está em `7.4.7-beta-01` (enquanto `7.4.6` é release estável para `26.3`).
  - `GeyserMC 2.13.0` (`b1358`, `2026-12-26`) suporta Bedrock `26.40`–`26.71` falando Java `26.4.1`; combinado com `ViaVersion 5.13.3-SNAPSHOT` (que adiciona `26.4.1`) sobre Paper `26.3`, permite clientes Java `26.3`/`26.4.1` e Bedrock até `26.71` com toda a stack de plugins estável.
  - `paper-api` `26.3+` e `worldguard-bukkit` `7.0.22` compilam com bytecode `major=69` (**Java 25**), exigindo migrar o build do `NemetonCore` (`pom.xml` e CI) de Java 21 para Java 25.
- **Status:** Aguardando aprovação do usuário sobre versão alvo, ajustes de `NemetonCore`/resourcepacks, política de `ONLINE_MODE` e dimensionamento na `koss-vps`.
