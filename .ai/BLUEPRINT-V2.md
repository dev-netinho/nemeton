# BLUEPRINT v2 — Nemeton (Servidor + NemetonCore + Discord + Site)

Especificação oficial aprovada pelo usuário em `2026-12-29` após alinhamento estruturado (`/grill-me`).
**Regra de execução:** Concluir e aprovar in-game as **Fases 1 a 3** (Servidor + `NemetonCore` + Discord) antes de iniciar qualquer código da **Fase 4 (Site v3)**.

---

## 1. Visão Unificada (1 Mapa, 2 Contratos)

- **Clareira / Hub (`X 1340 · Y 72 · Z 1460`):** `PVP=DENY`, `BUILD=DENY`, 5 NPCs, Mercado Offline da Mara, Mural de Apoiadores, Estátuas do Clã Campeão do Mês e `/fly` para Apoiadores.
- **Santuário Pessoal (`4 chunks` conectados):** **`ENTRY=DENY`** para não-confiados (`/santuario confiar`), `PVP=DENY`, `TNT/CREEPER/EXPLOSION=DENY`. Cofre pessoal 100% impenetrável tanto para jogadores pacíficos quanto para bens/farms pessoais de membros de Clãs. Suporta `/fly` para Apoiadores (no próprio Santuário).
- **Mundo Aberto (Wilderness):** `PVP=ALLOW` 24/7, exploração, 4 Bosses, Supply Drops diários e montagem de canhões de cerco.
- **Território de Clã (`até 50 chunks`):** `PVP=ALLOW` 24/7, casa exclusiva do **Cofre do Clã**, **Troféus físicos dos Bosses**, mega-bases coletivas e pontuação da **Coroa da Clareira**.

## 2. Cerco de Clãs 24/7 (Factions Raiz em Vanilla+)

- **Item de Cerco craftável (`Carga de Cerco`):** receita 100% survival (`4x TNT + 4x Essência do Nemeton + 1x Olho do Fim`), validando `Essência do Nemeton` genuína.
- **Ativação + Alarme Discord + Preparo (`3 min`):** ativado na borda/terreno do Clã alvo → `DiscordBridge` dispara **DM urgente para o Líder e todos os membros vinculados do Clã atacado** + menção `@Clã` no canal privado do Clã + alerta in-game (`Title` + som). Janela de **3 minutos** para montar/mirar canhões de TNT (45+ blocos compatíveis com `simulation-distance=5` = 80 blocos) e para defensores logarem.
- **Cerco Ativo (`30 min`):**
  - **Quebra apenas por explosões:** forasteiros não quebram/colocam blocos na picareta nas muralhas do Clã; precisam abrir brecha via TNT / canhão híbrido (Areia + TNT) / Creeper / End Crystal.
  - **Durabilidade de cerco em blocos indestrutíveis:** `OBSIDIAN` = **5 TNTs**, `CRYING_OBSIDIAN` / `RESPAWN_ANCHOR` = **6 TNTs**.
  - **Saque real permanente:** invasores podem abrir baús/barris/shulkers, saquear o Cofre do Clã e coletar/quebrar Troféus físicos expostos na base. Sem restauração mágica das muralhas no Cerco 24/7.
- **Escudo Pós-Cerco (`12h`):** persistido no MariaDB para evitar spam seguido na mesma base.

## 3. Escada Diária / Semanal / Mensal ("Coroa da Clareira")

- **Diário:** Supply Drops / KOTH no mundo aberto (esmeraldas, maçãs douradas, livros encantados, pólvora/TNT, Essências) anunciados no Discord.
- **Semanal:** Raid de Clã / Evento de Boss Ancestral (Maçã Dourada Encantada, Relíquias, +claims, Troféus).
- **Mensal ("Coroa da Clareira"):** pontuação por Troféus ativos na base do Clã (roubáveis em cerco!), vitórias semanais e cercos/defesas. Prêmio #1 do mês: estátuas 3D dos membros do Clã na Clareira, título `Campeão do Mês` (chat + Discord), baú lendário Vanilla+ e destaque #1 no site (Fase 4).

## 4. Os 4 Grandes Bosses, Relíquias, Troféus & Farms

- **Bosses (dificuldade levemente escalada + anúncio Discord + Troféu físico colocável na base do Clã):**
  - **Wither:** `Coração Abissal` → `Machado do Guardião` + Troféu Abissal (re-invocação Vanilla).
  - **Ender Dragon:** `Coração do Fim` → `Peitoral Sentinela` + Troféu do Fim (re-invocação Vanilla).
  - **Elder Guardian:** `Olho das Marés` → nova relíquia (`Tridente das Marés` / `Elmo Abissal`) + ritual de re-invocação + Troféu das Marés.
  - **Warden:** `Eco Profundo` → nova relíquia (`Botas do Eco Silencioso`) + ritual de re-invocação + Troféu do Eco.
- **Farms de Mobs:** `nerf-spawner-mobs: false` preservado; apenas proteção leve de TPS para `2 vCPU / 4 GB RAM` (teto saudável de entidades empilhadas por chunk e `merge-radius` leve).

## 5. Economia Offline do Santuário

- Zero moeda virtual; 100% Esmeraldas e Diamantes físicos.
- **Mercado Híbrido (`/mercado` + NPC Mara):** GUI no Java/Horizon + Cumulus Forms no Bedrock, permitindo vender/comprar e coletar pagamentos mesmo offline. `/troca` presencial mantido.

## 6. Integração Discord Obrigatória (`koss-vps`)

- Corrigir `DiscordSRV/linking.yml` (`Require linked account to play: { Enabled: true, Must be in Discord server: true }`).
- Limpar placeholders de `DiscordSRV/config.yml` (`https://discord.gg/GdsnyHGXw5`, `nemeton.olua.me`).
- `DiscordBridge`: DMs urgentes de Cerco, anúncios de Supply Drops / 4 Bosses / Coroa Mensal e sincronização automática do cargo `✨ Apoiador` com `LuckPerms` e tabela `supporters`.

## 7. Sistema de Apoiador 0% Pay-to-Win (Mercado Pago)

- **6 benefícios cosméticos/conforto seguro:** (1) Cargo Discord + nick colorido/gradiente + título; (2) `/fly` exclusivo no Hub e no próprio Santuário (corte automático + anti-queda ao sair); (3) partículas sutis (desligam em PvP/cerco), efeito de entrada, `/hat`, poses de Armor Stand; (4) Mural de Apoiadores no Hub + badge no site; (5) `/craft`, `/loom`, `/stonecutter` bloqueados em combate/cerco (sem `/enderchest`); (6) flair cosmético de tag de Clã e mensagem de entrada de território.
- **Pagamento (Fase 4):** Passe mensal de 30 dias + opção Vitalício via **Mercado Pago (Pix/Cartão + webhook HMAC)** vinculando Nick MC + Discord na tabela `supporters` do MariaDB.

## 8. Fases de Execução

1. **Fase 1 (`T-12A`):** Discord obrigatório + placeholders DiscordSRV + Santuário `ENTRY=DENY` + PvP aberto em Clã + **Cerco 24/7** (`Carga de Cerco`, DM Discord, 3m preparo, 30m cerco, Obsidiana 5 TNTs, saque real, 12h escudo, Flyway `V3`) + proteção leve anti-lag de farms.
2. **Fase 2 (`T-12B`):** Elder Guardian & Warden (drops, 2 relíquias, rituais) + 4 Troféus físicos colocáveis + Mercado Offline da Mara (`/mercado` Java/Bedrock) + Escada Diária/Semanal/Mensal (Supply Drops + *Coroa da Clareira*).
3. **Fase 3 (`T-12C`):** Motor de Apoiador 0% P2W (`supporters` DB + `LuckPerms` + sync Discord + `/fly` seguro + cosméticos + `/craft`/`/loom`/`/stonecutter` + Mural Hub).
4. **Fase 4 (`T-12D`, somente pós-aprovação in-game):** Site v3 lateral (Opção 2) com `LinearMipmapLinearFilter` + `anisotropy`, hover-expand + scroll-zoom apenas no 3D, API ao vivo (Ranking/Bosses/Agenda/Apoiadores) e Checkout Mercado Pago.
