# TUTORIAL-GUIDE — Jornada do Nemeton v2 (`/tutorial`)

Especificação oficial do redesign completo do sistema de onboarding in-game do **Nemeton** (`Java`, `Horizon` e `Bedrock`), substituindo o tour passivo de NPCs (v1) por uma experiência híbrida **Voo Cinematográfico + Dioramas 3D Sob Demanda + Marcos Orgânicos no Survival** — **0% Pay-to-Win**, **zero moeda virtual** e **zero recompensas em itens**.

---

## 1. Os 3 Pilares da v2

### Pilar 1 — Voo Cinematográfico de Chegada (`15s`, Clareira `X 1340 · Y 72 · Z 1460`)
- Dispara 1× na primeira entrada do novato, respeitando **`AuthMe` / `FloodPass`** (aguarda `AuthMeApi.isAuthenticated` via reflection segura antes de iniciar; re-assistível quando quiser na Clareira via `/tutorial intro`).
- **4 Atos (`CinematicPath` — 300 ticks, 0 colisões validadas contra os 87.488 blocos de `LobbyBlueprint`):**
  1. **O Coração (`0–4s`):** arco suave diante da gruta do Coração Cristalino com `END_ROD`/`CHERRY_LEAVES` e acorde `BEACON_ACTIVATE` + `AMETHYST_CHIME`.
  2. **Paz no Santuário (`4–8.5s`):** espiral panorâmica externa revelando a Árvore Ancestral inteira, a muralha octogonal e as 5 casinhas.
  3. **Guerra nos Clãs · 4 Bosses (`8.5–13s`):** passagem sobre o Portão Norte mirando as planícies do mundo aberto com pulso dourado e trovão suave.
  4. **Pouso no Spawn (`13–15s`):** desce até o ponto de chegada olhando o Coração Cristalino e devolve controle total.
- **Crossplay & Fluidez:** Java/Horizon usam rig de câmera `ItemDisplay` invisível per-player com `setTeleportDuration(3)` + `player.setSpectatorTarget(rig)` (interpolação nativa de posição e rotação na GPU do cliente a 1200+ FPS, passo a cada 2 ticks, sem `ClientboundPlayerPositionPacket` por tick e sem salto de `yaw` em `±180°`); Bedrock usa 4 enquadramentos panorâmicos limpos com fade de `Title` (zero stutter no Geyser). Títulos curtos (`<= 14` chars) e subtítulos (`<= 34` chars) garantem zero corte horizontal em qualquer GUI Scale.
- **Cancelamento & Fail-Safe:** `Shift` (`PlayerStopSpectatingEntityEvent` + `PlayerInputEvent#isSneak`) ou `/tutorial pular` sai instantaneamente e remove o rig; estado salvo em `PDC` (`tutorial_cinematic_return`) garante restauração para `SURVIVAL` mesmo em quit, kick, mudança de mundo, shutdown ou crash.

### Pilar 2 — Marcos Orgânicos Silenciosos no Survival (`JourneyMilestone`)
- Tela limpa (sem `BossBar` fixa). Cada marco dispara 1× com **Toast nativo** (`nemeton:tutorial/*`), som/partículas e 1 linha cirúrgica (silenciável via `/tutorial silenciar`), sem entregar itens:
  - `O Despertar` (`despertar`) · `Além dos Portões` (`portoes`) · `Hora do Abrigo` (`abrigo`, 1º baú/fornalha/cama sem proteção) · `Santuário Selado` (`santuario`, 1ª demarcação com Enxada) · `Moeda Viva` (`mercado`, 1ª Esmeralda/Diamante ou `/mercado`) · `Relíquia Despertada` (`reliquias`, 1ª `Essência do Nemeton` ou `/mods`) · `Clãs & Coroa` (`guerra`, `/clan`/`/cerco`/`/coroa`) · `Mestre da Clareira` (`mestre`, `challenge` automático ao concluir os 5 marcos principais).

### Pilar 3 — Caderno de Capítulos + Dioramas 3D Sob Demanda (`TutorialChapter` + `TutorialDioramaRunner`)
- `/tutorial` (`/jornada`, `/aprender`, `/tour`) abre GUI 27 slots (`✦ Jornada do Nemeton`, `<= 26` chars) no Java/Horizon e `BedrockForms.sendSimple` no Bedrock.
- **6 Capítulos independentes** (Clique Esquerdo = **▶ Cena/Diorama 3D per-player**; Clique Direito = **Abrir Sistema**):
  1. **O Despertar da Clareira:** Voo Cinematográfico de 15s (na Clareira).
  2. **Santuário & Enxada (`6s`):** mini-Enxada marca `Pos1`/`Pos2` e sobe borda luminosa envolvendo mini-baú/cama + escudo (`ENTRY=DENY · 1.024 blocos²`).
  3. **Mercado Físico da Mara (`6s`):** mini-balcão com Esmeralda/Diamante orbitando oferta offline (`/mercado coletar`).
  4. **Clãs, Cerco 24/7 & Troféus (`9s`):** mini-muralha de Obsidiana + Carga de Cerco (`DM Discord · 3m preparo`) → **5 micro-explosões cronometradas (`1/5 → 5/5`)** → parede se despedaça e **Troféu salta girando**.
  5. **Nemeton+ & 4 Grandes Bosses (`7s`):** arco 3D giratório com as **4 Relíquias reais** (`NemetonPlusService.showcaseRelics()`) ao redor da `Essência do Nemeton`.
  6. **Coroa & Apoiador 0% P2W (`6s`):** preview cosmético ao vivo de anel de poeira colorida ao redor do jogador + Coroa/Estrela.

---

## 2. Comandos & Controles

- `/tutorial` — Abre o Caderno de Capítulos (GUI Java/Horizon · Form Bedrock)
- `/tutorial intro` — Re-assiste ao Voo Cinematográfico (na Clareira, fora de combate)
- `/tutorial demo <intro|santuario|mercado|cerco|bosses|coroa>` — Dispara o Diorama 3D diretamente
- `/tutorial pular` — Encerra imediatamente a cena ou diorama ativo
- `/tutorial silenciar` — Liga/desliga dicas orgânicas no chat do survival
- `/tutorial reiniciar` — Reseta os marcos e revoga os Toasts `nemeton:tutorial/*`

---

## 3. Mapa de Classes

- **Domínio puro:** `TutorialChapter`, `JourneyMilestone`, `CinematicPath`
- **Motores:** `TutorialCinematicRunner`, `TutorialDioramaRunner`, `TutorialService`
- **Validação automatizada:** `TutorialV2Test` (JSON Paper 26.3, limites de texto, GUI `<= 26` chars e 0 colisões dos 300 frames da câmera contra `LobbyBlueprint.generate()`)
