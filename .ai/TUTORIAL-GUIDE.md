# TUTORIAL-GUIDE — Tour Interativo Visual do Nemeton (`/tutorial`)

Especificação arquitetural e prompt reutilizável do sistema de onboarding interativo **zero parede de texto** do Nemeton (`Java`, `Horizon` e `Bedrock`).

---

## 1. Modelo das 3 Camadas Visuais ("Caixinhas Voadoras")

Em vez de blocos longos de texto no chat ou livros densos, o `/tutorial` guia o jogador espacialmente com **3 camadas sincronizadas**:

1. **Caixinha Flutuante Individual (`TextDisplay` per-player):**
   - Criada com `setVisibleByDefault(false)`, `setPersistent(false)` e exibida **apenas para o jogador dono do tour** (`player.showEntity(plugin, display)`).
   - Flutua com oscilação suave (`sin(t)`) logo acima do NPC ou monumento alvo, com seta `⬇ PASSO X/7 ⬇` e no máximo 3 linhas ultracurtas.
2. **Trilha de Poeira Guiada (`Particle.DUST`):**
   - A cada `8 ticks`, desenha uma trilha discreta de poeira esmeralda-dourada acompanhando o solo por até `18 blocos` na direção da estação atual (visível só para o jogador via `player.spawnParticle`).
3. **Toasts Deslizantes Nativos + BossBar de Progresso:**
   - **Advancements dinâmicos** sob `nemeton:tutorial/*` (`show_toast: true`, `announce_to_chat: false`) disparam a **caixinha deslizante nativa no canto superior direito** no Java/Horizon (e Toast de conquista no Bedrock via Geyser) a cada passo concluído, além de formar a aba `Nemeton` no menu de Progresso (`L`).
   - **Adventure `BossBar`** exibe progresso contínuo (`1/7` → `7/7`) com ação objetiva do passo atual.

---

## 2. Roteiro das 7 Estações na Clareira (`X 1340 · Y 72 · Z 1460`)

| Passo | Estação | Posição Relativa (Clareira) | Gatilho de Conclusão | Ícone / Frame Toast |
| :--- | :--- | :--- | :--- | :--- |
| `1/7` | **Eira** (Clareira & Primeiros Passos) | `dx=-13, dz=21` | Clicar na Eira ou `/kit`, `/guia`, `/menu` | `oak_sapling` (`task`) |
| `2/7` | **Tarin** (Santuário, Enxada & Poeira) | `dx=20, dz=10` | Clicar no Tarin ou `/santuario`, `/mochila` | `netherite_hoe` (`task`) |
| `3/7` | **Mara** (Mercado Offline Físico) | `dx=13, dz=21` | Clicar na Mara ou `/mercado`, `/troca` | `emerald` (`task`) |
| `4/7` | **Borin** (Clãs, Cerco 24/7 & Troféus) | `dx=-20, dz=10` | Clicar no Borin ou `/clan`, `/cerco` | `tnt` (`task`) |
| `5/7` | **Nara** (Nemeton+, 4 Bosses & GUI 3×3) | `dx=18, dz=-16` | Clicar na Nara ou `/mods` | `trident` (`task`) |
| `6/7` | **Monumento da Coroa** (Sul-Oeste) | `dx=-9, dz=26` | Aproximar-se (`<= 5.5` blocos) ou `/coroa` | `golden_helmet` (`goal`) |
| `7/7` | **Mural de Apoiadores** (Sul-Leste) | `dx=9, dz=26` | Aproximar-se (`<= 5.5` blocos) ou `/apoiador` | `nether_star` (`challenge`) |

- **Conclusão (1ª vez):** entrega lembrança simbólica 0% Pay-to-Win (`8x Pão`, `16x Tochas`, `1x Esmeralda`), fogos sutis e Toast final `challenge`.
- **Controles:** `/tutorial` (inicia/retoma), `/tutorial proximo`, `/tutorial pular`, `/tutorial reiniciar` (revoga os critérios `nemeton:tutorial/*` para rever todos os Toasts).
- **Novatos:** inicia automaticamente 3s após o primeiro login (`ExperienceService.firstJoin`).

---

## 3. Prompt Reutilizável (para estender ou remodelar o Tutorial no futuro)

```markdown
Quero evoluir o sistema de Tutorial Interativo Guiado (`/tutorial`) no `NemetonCore` (`/var/home/olua-dev/Dev/nemeton`), mantendo zero parede de texto e 100% compatibilidade crossplay Java + Horizon + Bedrock.

### Arquitetura obrigatória
- Domínio puro em `dev.nemeton.domain.TutorialStep` (passos ordenados, offsets relativos à Clareira, título curto do Toast, descrição curta, ícone Vanilla-safe `minecraft:<id>`, frame `task|goal|challenge` e texto da caixinha flutuante com <= 3 linhas).
- Motor em `dev.nemeton.service.TutorialService`:
  1. Caixinha flutuante individual (`TextDisplay` com `setVisibleByDefault(false)`, `setPersistent(false)`, `player.showEntity(plugin, display)` e `Billboard.CENTER`) flutuando com oscilação leve sobre o alvo atual.
  2. Trilha de poeira guiada (`Particle.DUST` via `player.spawnParticle`, até 18 blocos à frente, rente ao solo).
  3. Toasts deslizantes nativos via `Bukkit.getUnsafe().loadAdvancement` sob `nemeton:tutorial/*` (`show_toast: true`, `announce_to_chat: false`, schema Paper 26.3 com `icon.id`).
  4. `BossBar` Adventure mostrando `Passo X/N` e objetivo curto.
- Gatilhos reais (clique em NPC, aproximação de monumento/mural ou execução do comando correspondente) + `/tutorial [proximo|pular|reiniciar]`.
- Regras: zero vazamento de entidades no shutdown/quit, zero menção a coordenadas fora da Clareira (`X 1340 · Y 72 · Z 1460`), 0% Pay-to-Win e testes JUnit 5 validando ordem, schema JSON de advancements e limites de texto.
```
