import "./styles/main.css";
import {
  fetchLiveSnapshot,
  formatLiveDateTime,
  formatLiveTime,
  type LiveSnapshot,
} from "./data/liveApi";
import {
  BOSS_HIGHLIGHTS,
  COMMAND_GROUPS,
  SIEGE_PHASES,
  TUTORIALS,
  type EditionId,
  type TutorialId,
} from "./data/nemeton";
import { SanctuaryScene } from "./scene/SanctuaryScene";

type LiveTabId = "coroa" | "bosses" | "apoiadores";

function initScrollReveals(): void {
  const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (reduced || !("IntersectionObserver" in window)) {
    return;
  }
  const items = document.querySelectorAll<HTMLElement>(".reveal-item");
  const observer = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) {
          continue;
        }
        entry.target.classList.remove("is-entering");
        entry.target.classList.add("is-revealed");
        observer.unobserve(entry.target);
      }
    },
    { threshold: 0.08 },
  );

  items.forEach((item) => {
    const rect = item.getBoundingClientRect();
    if (rect.top > window.innerHeight * 0.96) {
      item.classList.add("is-entering");
      observer.observe(item);
    }
  });
}

function initCopyFeedback(): (text: string) => void {
  const toastEl = document.getElementById("toast");
  let timer = 0;

  const showToast = (message: string): void => {
    if (!toastEl) {
      return;
    }
    toastEl.textContent = message;
    toastEl.classList.add("is-visible");
    window.clearTimeout(timer);
    timer = window.setTimeout(() => {
      toastEl.classList.remove("is-visible");
    }, 2100);
  };

  const copyValue = async (raw: string): Promise<void> => {
    const clean = raw.trim();
    try {
      await navigator.clipboard.writeText(clean);
    } catch {
      const area = document.createElement("textarea");
      area.value = clean;
      area.setAttribute("readonly", "");
      area.style.position = "fixed";
      area.style.opacity = "0";
      document.body.appendChild(area);
      area.select();
      document.execCommand("copy");
      area.remove();
    }
    showToast(`Copiado: ${clean}`);
  };

  document.addEventListener("click", (event) => {
    const target = event.target;
    if (!(target instanceof Element)) {
      return;
    }
    const copyBtn = target.closest<HTMLElement>("[data-copy]");
    if (!copyBtn) {
      return;
    }
    const value = copyBtn.dataset.copy;
    if (value) {
      void copyValue(value);
    }
  });

  return showToast;
}

function initCommandBook(): void {
  const tabsRoot = document.getElementById("command-tabs");
  const listRoot = document.getElementById("command-list");
  if (!tabsRoot || !listRoot) {
    return;
  }

  let activeGroupId = COMMAND_GROUPS[0]?.id ?? "primeiros";

  const renderList = (groupId: string): void => {
    const group = COMMAND_GROUPS.find((g) => g.id === groupId) ?? COMMAND_GROUPS[0];
    if (!group) {
      return;
    }
    listRoot.replaceChildren(
      ...group.items.map((item) => {
        const row = document.createElement("button");
        row.type = "button";
        row.className = "command-row";
        row.dataset.copy = item.command;

        const code = document.createElement("code");
        code.textContent = item.command;

        const desc = document.createElement("span");
        desc.className = "command-row-desc";
        const strong = document.createElement("strong");
        strong.textContent = item.title;
        const text = document.createElement("span");
        text.textContent = item.description;
        desc.append(strong, text);

        const action = document.createElement("span");
        action.className = "command-row-action";
        action.textContent = "COPIAR";

        row.append(code, desc, action);
        return row;
      }),
    );
  };

  const selectGroup = (groupId: string): void => {
    activeGroupId = groupId;
    tabsRoot.querySelectorAll<HTMLButtonElement>(".command-tab").forEach((tab) => {
      const active = tab.dataset.groupId === groupId;
      tab.classList.toggle("is-active", active);
      tab.setAttribute("aria-selected", active ? "true" : "false");
    });
    renderList(groupId);
  };

  const tabButtons = COMMAND_GROUPS.map((group) => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "command-tab";
    btn.role = "tab";
    btn.dataset.groupId = group.id;
    btn.textContent = group.label;
    btn.addEventListener("click", () => selectGroup(group.id));
    btn.addEventListener("keydown", (event) => {
      if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") {
        return;
      }
      const idx = COMMAND_GROUPS.findIndex((g) => g.id === group.id);
      const delta = event.key === "ArrowRight" ? 1 : -1;
      const next = COMMAND_GROUPS[(idx + delta + COMMAND_GROUPS.length) % COMMAND_GROUPS.length];
      if (!next) {
        return;
      }
      event.preventDefault();
      selectGroup(next.id);
      tabsRoot.querySelector<HTMLButtonElement>(`[data-group-id="${next.id}"]`)?.focus();
    });
    return btn;
  });

  tabsRoot.replaceChildren(...tabButtons);
  selectGroup(activeGroupId);
}

function renderTutorialExtra(container: HTMLElement, id: TutorialId): void {
  if (id === "cerco") {
    container.hidden = false;
    const heading = document.createElement("div");
    heading.className = "extra-heading";
    heading.textContent = "Linha do tempo do Cerco 24/7";

    const rail = document.createElement("div");
    rail.className = "siege-timeline";
    for (const phase of SIEGE_PHASES) {
      const node = document.createElement("div");
      node.className = "siege-phase";
      const num = document.createElement("span");
      num.className = "siege-phase-step";
      num.textContent = phase.step;
      const title = document.createElement("strong");
      title.textContent = phase.title;
      const detail = document.createElement("p");
      detail.textContent = phase.detail;
      node.append(num, title, detail);
      rail.append(node);
    }
    container.replaceChildren(heading, rail);
    return;
  }

  if (id === "bosses") {
    container.hidden = false;
    const heading = document.createElement("div");
    heading.className = "extra-heading";
    heading.textContent = "Os 4 Grandes Bosses, Relíquias e Rituais";

    const grid = document.createElement("div");
    grid.className = "boss-matrix";
    for (const boss of BOSS_HIGHLIGHTS) {
      const row = document.createElement("div");
      row.className = "boss-row";
      row.style.setProperty("--boss-accent", boss.accentHex);

      const head = document.createElement("div");
      head.className = "boss-row-head";
      const dot = document.createElement("span");
      dot.className = "boss-dot";
      const name = document.createElement("strong");
      name.textContent = boss.name;
      const relic = document.createElement("span");
      relic.className = "boss-relic";
      relic.textContent = boss.relic;
      head.append(dot, name, relic);

      const meta = document.createElement("div");
      meta.className = "boss-meta";
      meta.textContent = `${boss.drop} · ${boss.ritual}`;

      row.append(head, meta);
      grid.append(row);
    }
    container.replaceChildren(heading, grid);
    return;
  }

  container.hidden = true;
  container.replaceChildren();
}

function initLivePulse(): void {
  const seasonKeyEl = document.getElementById("live-season-key");
  const weeklyBossEl = document.getElementById("live-weekly-boss");
  const supplyTimesEl = document.getElementById("live-supply-times");
  const countsTextEl = document.getElementById("live-counts-text");
  const updatedAtEl = document.getElementById("live-updated-at");
  const refreshBtn = document.getElementById("live-refresh-btn");
  const panelBody = document.getElementById("live-panel-body");

  if (!panelBody) {
    return;
  }

  let activeTab: LiveTabId = "coroa";
  let snapshot: LiveSnapshot | null = null;
  let loadError: string | null = null;
  let loading = true;

  const makeEmptyBox = (title: string, detail: string, copyCmd: string): HTMLElement => {
    const box = document.createElement("div");
    box.className = "live-empty-box";

    const strong = document.createElement("strong");
    strong.textContent = title;
    const p = document.createElement("p");
    p.textContent = detail;

    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "inline-cmd";
    btn.dataset.copy = copyCmd;
    const code = document.createElement("code");
    code.textContent = copyCmd;
    const span = document.createElement("span");
    span.textContent = "copiar";
    btn.append(code, span);

    box.append(strong, p, btn);
    return box;
  };

  const renderCoroaTab = (data: LiveSnapshot): HTMLElement[] => {
    const nodes: HTMLElement[] = [];

    if (data.reigningChampion) {
      const champ = data.reigningChampion;
      const banner = document.createElement("div");
      banner.className = "champion-banner";
      const label = document.createElement("span");
      label.className = "champion-label";
      label.textContent = `CAMPEÃO ATUAL · ${champ.seasonKey}`;
      const name = document.createElement("strong");
      name.textContent = `[${champ.clanTag}] ${champ.clanName} — ${champ.totalPoints} pts`;
      const members = document.createElement("span");
      members.className = "champion-members";
      members.textContent = champ.members.length > 0 ? champ.members.join(", ") : "";
      banner.append(label, name, members);
      nodes.push(banner);
    }

    if (data.leaderboard.length === 0) {
      nodes.push(
        makeEmptyBox(
          `Temporada ${data.season.key} aberta — nenhum clã pontuou ainda`,
          "Funde seu clã, conquiste Troféus dos 4 Grandes Bosses ou vença Cercos 24/7 para assumir o topo da Coroa da Clareira.",
          "/clan criar <nome> <tag>",
        ),
      );
      return nodes;
    }

    const wrap = document.createElement("div");
    wrap.className = "live-table-wrap";
    const table = document.createElement("table");
    table.className = "live-table";

    const thead = document.createElement("thead");
    const headRow = document.createElement("tr");
    for (const label of ["#", "Clã", "Membros", "Troféus", "Bosses", "Cercos", "Defesas", "Total"]) {
      const th = document.createElement("th");
      th.textContent = label;
      headRow.append(th);
    }
    thead.append(headRow);

    const tbody = document.createElement("tbody");
    for (const row of data.leaderboard) {
      const tr = document.createElement("tr");

      const rankTd = document.createElement("td");
      rankTd.className = "col-num col-rank";
      rankTd.textContent = `#${row.rank}`;

      const clanTd = document.createElement("td");
      clanTd.className = "col-clan";
      const tag = document.createElement("span");
      tag.className = "clan-tag-chip";
      tag.textContent = `[${row.clanTag}]`;
      const clanName = document.createElement("strong");
      clanName.textContent = row.clanName;
      clanTd.append(tag, clanName);

      const vals = [
        String(row.members),
        `${row.activeTrophies} (${row.trophyPoints} pts)`,
        String(row.bossPoints),
        String(row.siegePoints),
        String(row.defensePoints),
        `${row.totalPoints} pts`,
      ];
      tr.append(rankTd, clanTd);
      vals.forEach((v, idx) => {
        const td = document.createElement("td");
        td.className = idx === vals.length - 1 ? "col-num col-total" : "col-num";
        td.textContent = v;
        tr.append(td);
      });
      tbody.append(tr);
    }

    table.append(thead, tbody);
    wrap.append(table);
    nodes.push(wrap);
    return nodes;
  };

  const renderBossesTab = (data: LiveSnapshot): HTMLElement[] => {
    const highlight = document.createElement("div");
    highlight.className = "weekly-boss-banner";
    highlight.style.setProperty("--boss-accent", data.season.weeklyBoss.accentHex);

    const hLeft = document.createElement("div");
    const hTag = document.createElement("span");
    hTag.className = "weekly-boss-tag";
    hTag.textContent = `BOSS EM DESTAQUE DA SEMANA · +${data.season.weeklyBoss.bonusPoints} PTS NA COROA`;
    const hName = document.createElement("strong");
    hName.textContent = `${data.season.weeklyBoss.name} — ${data.season.weeklyBoss.relic} & ${data.season.weeklyBoss.trophy}`;
    hLeft.append(hTag, hName);

    const hCmd = document.createElement("button");
    hCmd.type = "button";
    hCmd.className = "inline-cmd";
    hCmd.dataset.copy = "/mods itens";
    const hCode = document.createElement("code");
    hCode.textContent = "/mods itens";
    const hSpan = document.createElement("span");
    hSpan.textContent = "receitas 3×3";
    hCmd.append(hCode, hSpan);

    highlight.append(hLeft, hCmd);

    if (data.bossKills.length === 0) {
      return [
        highlight,
        makeEmptyBox(
          "Nenhum dos 4 Grandes Bosses foi abatido ainda",
          "Wither, Dragão do End, Elder Guardian (1.6× HP) e Warden (1.25× HP) aguardam os primeiros caçadores — cada abate registra aqui e no Discord.",
          "/coroa",
        ),
      ];
    }

    const list = document.createElement("div");
    list.className = "boss-kills-list";
    for (const kill of data.bossKills) {
      const item = document.createElement("div");
      item.className = "boss-kill-row";
      item.style.setProperty("--boss-accent", kill.accentHex);

      const dot = document.createElement("span");
      dot.className = "boss-dot";

      const main = document.createElement("div");
      main.className = "boss-kill-main";
      const title = document.createElement("strong");
      title.textContent = kill.bossName;
      const detail = document.createElement("span");
      const clanPart = kill.clanTag ? ` [${kill.clanTag}]` : "";
      const groupPart = kill.participantsCount > 1 ? ` · ${kill.participantsCount} participantes` : "";
      detail.textContent = `Golpe final: ${kill.killerName}${clanPart}${groupPart}`;
      main.append(title, detail);

      const timeEl = document.createElement("span");
      timeEl.className = "boss-kill-time";
      timeEl.textContent = formatLiveDateTime(kill.killedAt);

      item.append(dot, main, timeEl);
      list.append(item);
    }

    return [highlight, list];
  };

  const renderSupportersTab = (data: LiveSnapshot): HTMLElement[] => {
    const nodes: HTMLElement[] = [];

    if (data.supporters.length === 0) {
      nodes.push(
        makeEmptyBox(
          "Mural de Apoiadores aguardando os primeiros nomes",
          "Apoiadores do Nemeton ajudam a custear a hospedagem com 6 regalias 100% cosméticas (0% Pay-to-Win).",
          "/apoiador",
        ),
      );
    } else {
      const grid = document.createElement("div");
      grid.className = "supporters-wall";
      for (const sup of data.supporters) {
        const card = document.createElement("div");
        card.className = "supporter-entry";
        card.style.setProperty("--sup-start", sup.startHex);
        card.style.setProperty("--sup-end", sup.endHex);

        const head = document.createElement("div");
        head.className = "supporter-entry-head";

        const swatch = document.createElement("span");
        swatch.className = "supporter-swatch";

        const name = document.createElement("strong");
        name.className = "supporter-name";
        name.textContent = sup.playerName;

        const tier = document.createElement("span");
        tier.className = "supporter-tier";
        tier.textContent = sup.tier === "LIFETIME" ? "VITALÍCIO" : "MENSAL 30D";

        head.append(swatch, name, tier);

        const meta = document.createElement("div");
        meta.className = "supporter-meta";
        meta.textContent = sup.titleLabel ? `Selo: ${sup.titleLabel}` : "Apoiador da Clareira";

        card.append(head, meta);
        grid.append(card);
      }
      nodes.push(grid);
    }

    const note = document.createElement("div");
    note.className = "supporters-footnote";
    const text = document.createElement("p");
    text.textContent =
      "0% Pay-to-Win: cargo Discord, cor de nick, /fly exclusivo na Clareira e próprio Santuário, cor da borda em poeira, /hat, /armorstand, /craft e nome no Mural in-game.";
    const cmd = document.createElement("button");
    cmd.type = "button";
    cmd.className = "inline-cmd";
    cmd.dataset.copy = "/apoiador";
    const code = document.createElement("code");
    code.textContent = "/apoiador";
    const span = document.createElement("span");
    span.textContent = "ver no jogo";
    cmd.append(code, span);
    note.append(text, cmd);
    nodes.push(note);

    return nodes;
  };

  const renderPanel = (): void => {
    document.querySelectorAll<HTMLButtonElement>("[data-live-tab]").forEach((tab) => {
      const active = tab.dataset.liveTab === activeTab;
      tab.classList.toggle("is-active", active);
      tab.setAttribute("aria-selected", active ? "true" : "false");
    });

    if (loading && !snapshot) {
      panelBody.replaceChildren(
        Object.assign(document.createElement("p"), {
          className: "live-empty-text",
          textContent: "Consultando dados ao vivo no MariaDB...",
        }),
      );
      return;
    }

    if (!snapshot) {
      panelBody.replaceChildren(
        makeEmptyBox(
          "Painel ao vivo temporariamente offline",
          loadError
            ? `Não foi possível ler /api/live agora (${loadError}). Todos os comandos funcionam normalmente dentro do jogo.`
            : "Consulte o ranking diretamente no jogo ou no Discord com /coroa.",
          "/coroa",
        ),
      );
      return;
    }

    if (activeTab === "coroa") {
      panelBody.replaceChildren(...renderCoroaTab(snapshot));
    } else if (activeTab === "bosses") {
      panelBody.replaceChildren(...renderBossesTab(snapshot));
    } else {
      panelBody.replaceChildren(...renderSupportersTab(snapshot));
    }
  };

  const loadData = async (): Promise<void> => {
    loading = true;
    loadError = null;
    if (refreshBtn instanceof HTMLButtonElement) {
      refreshBtn.disabled = true;
    }
    try {
      const data = await fetchLiveSnapshot();
      snapshot = data;
      if (seasonKeyEl) {
        seasonKeyEl.textContent = data.season.key;
      }
      if (weeklyBossEl) {
        weeklyBossEl.textContent = data.season.weeklyBoss.name;
        weeklyBossEl.style.color = data.season.weeklyBoss.accentHex;
      }
      if (supplyTimesEl) {
        supplyTimesEl.textContent = data.season.supplyDropTimes.join(" · ");
      }
      if (countsTextEl) {
        const s = data.summary;
        const parts = [
          `${s.activeClans} clãs`,
          `${s.activeTrophies} troféus`,
          `${s.activeMarketListings} ofertas`,
          `${s.activeSupporters} apoiador${s.activeSupporters === 1 ? "" : "es"}`,
        ];
        if (s.activeSieges > 0) {
          parts.unshift(`${s.activeSieges} cerco ativo`);
        }
        countsTextEl.textContent = parts.join(" · ");
      }
      if (updatedAtEl) {
        const hhmm = formatLiveTime(data.generatedAt);
        updatedAtEl.textContent = hhmm ? `Sincronizado às ${hhmm} (BRT)` : "Sincronizado com o servidor";
      }
    } catch (err) {
      loadError = err instanceof Error ? err.message : "erro de rede";
      if (updatedAtEl) {
        updatedAtEl.textContent = "API ao vivo indisponível";
      }
    } finally {
      loading = false;
      if (refreshBtn instanceof HTMLButtonElement) {
        refreshBtn.disabled = false;
      }
      renderPanel();
    }
  };

  document.querySelectorAll<HTMLButtonElement>("[data-live-tab]").forEach((tab) => {
    const id = tab.dataset.liveTab as LiveTabId | undefined;
    if (!id) {
      return;
    }
    tab.addEventListener("click", () => {
      activeTab = id;
      renderPanel();
    });
  });

  refreshBtn?.addEventListener("click", () => {
    void loadData();
  });

  void loadData();
}

function bootstrap(): void {
  initScrollReveals();
  initCopyFeedback();
  initCommandBook();
  initLivePulse();

  const heroStage = document.getElementById("inicio");
  const canvas = document.getElementById("sanctuary-canvas");
  const stageWrap = document.getElementById("sanctuary-stage-wrap");
  const tutorialBarWrap = document.getElementById("tutorial-bar-wrap");
  const fallback = document.getElementById("webgl-fallback");
  const resetBtn = document.getElementById("reset-camera-btn");
  const collapseBtn = document.getElementById("collapse-stage-btn");
  const statusText = document.getElementById("stage-status-text");

  let scene: SanctuaryScene | null = null;
  let activeTutorialFocus: TutorialId | null = null;
  let activePanelTutorial: TutorialId = "despertar";
  let cameraDirty = false;
  let isExpanded = false;
  let expandTimer = 0;
  let collapseTimer = 0;

  const isDesktopHover = (): boolean => window.innerWidth > 1080;

  const syncStageHud = (): void => {
    heroStage?.classList.toggle("is-expanded", isExpanded);
    heroStage?.classList.toggle("is-inspecting", activeTutorialFocus !== null);

    const zoomActive = isDesktopHover() && (isExpanded || activeTutorialFocus !== null);
    scene?.setZoomEnabled(zoomActive);
    scene?.setExpanded(isExpanded || activeTutorialFocus !== null);

    if (resetBtn) {
      resetBtn.hidden = !cameraDirty && activeTutorialFocus === null;
    }
    if (collapseBtn) {
      collapseBtn.hidden = !(isExpanded || activeTutorialFocus !== null);
    }
    if (statusText) {
      if (activeTutorialFocus !== null) {
        statusText.textContent = "Scroll: zoom livre · Arraste: girar 360° · Esc para voltar";
      } else if (isExpanded) {
        statusText.textContent = "Scroll: zoom 3D · Tire o mouse para voltar ao scroll da página";
      } else {
        statusText.textContent = "Passe o mouse para expandir 3D · scroll = zoom";
      }
    }
  };

  const setExpanded = (next: boolean): void => {
    window.clearTimeout(expandTimer);
    window.clearTimeout(collapseTimer);
    if (isExpanded === next) {
      return;
    }
    isExpanded = next;
    syncStageHud();
  };

  if (canvas instanceof HTMLCanvasElement && stageWrap) {
    try {
      scene = new SanctuaryScene(canvas, {
        onCameraDirtyChange: (dirty) => {
          cameraDirty = dirty;
          syncStageHud();
        },
        onError: () => {
          if (fallback) {
            fallback.hidden = false;
          }
        },
      });
    } catch {
      if (fallback) {
        fallback.hidden = false;
      }
    }
  }

  window.addEventListener(
    "wheel",
    () => {
      if (!isExpanded && activeTutorialFocus === null) {
        window.clearTimeout(expandTimer);
      }
    },
    { passive: true },
  );

  stageWrap?.addEventListener("pointerenter", (event) => {
    if (!isDesktopHover() || event.pointerType === "touch") {
      return;
    }
    window.clearTimeout(collapseTimer);
    if (isExpanded) {
      return;
    }
    expandTimer = window.setTimeout(() => {
      setExpanded(true);
    }, 130);
  });

  stageWrap?.addEventListener("pointerleave", (event) => {
    window.clearTimeout(expandTimer);
    if (!isDesktopHover() || event.pointerType === "touch" || activeTutorialFocus !== null || scene?.isDragging()) {
      return;
    }
    const related = event.relatedTarget;
    if (related instanceof Node && tutorialBarWrap?.contains(related)) {
      return;
    }
    collapseTimer = window.setTimeout(() => {
      if (activeTutorialFocus === null && !scene?.isDragging()) {
        setExpanded(false);
      }
    }, 180);
  });

  tutorialBarWrap?.addEventListener("pointerenter", () => {
    window.clearTimeout(collapseTimer);
  });

  tutorialBarWrap?.addEventListener("pointerleave", (event) => {
    if (!isDesktopHover() || activeTutorialFocus !== null || scene?.isDragging()) {
      return;
    }
    const related = event.relatedTarget;
    if (related instanceof Node && stageWrap?.contains(related)) {
      return;
    }
    collapseTimer = window.setTimeout(() => {
      if (activeTutorialFocus === null && !scene?.isDragging()) {
        setExpanded(false);
      }
    }, 160);
  });

  const setEditionHover = (id: EditionId | null): void => {
    scene?.highlightEdition(id);
    document.querySelectorAll<HTMLElement>("[data-edition-badge]").forEach((el) => {
      el.classList.toggle("is-active", el.dataset.editionBadge === id);
    });
    document.querySelectorAll<HTMLElement>("[data-edition-trigger]").forEach((el) => {
      const target = el.dataset.editionTrigger;
      const matches = target === id || (id === "horizon" && target === "java");
      el.classList.toggle("is-highlighted", matches);
    });
  };

  document.querySelectorAll<HTMLElement>("[data-edition-badge]").forEach((badge) => {
    const id = badge.dataset.editionBadge as EditionId | undefined;
    if (!id) {
      return;
    }
    badge.addEventListener("mouseenter", () => setEditionHover(id));
    badge.addEventListener("mouseleave", () => setEditionHover(null));
    badge.addEventListener("focus", () => setEditionHover(id));
    badge.addEventListener("blur", () => setEditionHover(null));
  });

  document.querySelectorAll<HTMLElement>("[data-edition-trigger]").forEach((row) => {
    const id = row.dataset.editionTrigger as EditionId | undefined;
    if (!id) {
      return;
    }
    row.addEventListener("mouseenter", () => setEditionHover(id));
    row.addEventListener("mouseleave", () => setEditionHover(null));
  });

  const tutorialTabsRoot = document.getElementById("tutorial-tabs");
  const panelNum = document.getElementById("panel-num");
  const panelTitle = document.getElementById("panel-title");
  const panelSubtitle = document.getElementById("panel-subtitle");
  const panelSummary = document.getElementById("panel-summary");
  const panelDemoBtn = document.getElementById("panel-demo-cmd");
  const panelDemoText = document.getElementById("panel-demo-text");
  const panelSteps = document.getElementById("panel-steps");
  const panelFacts = document.getElementById("panel-facts");
  const panelExtra = document.getElementById("panel-extra");
  const panelCommands = document.getElementById("panel-commands");
  const panelRoot = document.getElementById("tutorial-panel");

  const renderTutorialPanel = (id: TutorialId): void => {
    const spec = TUTORIALS.find((t) => t.id === id);
    if (!spec) {
      return;
    }
    activePanelTutorial = id;
    if (panelRoot) {
      panelRoot.style.setProperty("--chapter-accent", spec.accentHex);
    }

    tutorialTabsRoot?.querySelectorAll<HTMLButtonElement>(".tutorial-tab").forEach((tab) => {
      const active = tab.dataset.tutorialTab === id;
      tab.classList.toggle("is-active", active);
      tab.setAttribute("aria-selected", active ? "true" : "false");
    });

    if (panelNum) {
      panelNum.textContent = spec.num;
    }
    if (panelTitle) {
      panelTitle.textContent = spec.title;
    }
    if (panelSubtitle) {
      panelSubtitle.textContent = spec.subtitle;
    }
    if (panelSummary) {
      panelSummary.textContent = spec.summary;
    }
    if (panelDemoBtn) {
      panelDemoBtn.dataset.copy = spec.inGameDemo;
    }
    if (panelDemoText) {
      panelDemoText.textContent = spec.inGameDemo;
    }

    if (panelSteps) {
      panelSteps.replaceChildren(
        ...spec.steps.map((step, idx) => {
          const li = document.createElement("li");
          li.className = "tutorial-step-item";

          const indexBadge = document.createElement("span");
          indexBadge.className = "step-index";
          indexBadge.textContent = String(idx + 1).padStart(2, "0");

          const body = document.createElement("div");
          body.className = "step-body";
          const strong = document.createElement("strong");
          strong.textContent = step.title;
          const p = document.createElement("p");
          p.textContent = step.detail;
          body.append(strong, p);

          li.append(indexBadge, body);
          return li;
        }),
      );
    }

    if (panelFacts) {
      panelFacts.replaceChildren(
        ...spec.facts.map((fact) => {
          const cell = document.createElement("div");
          cell.className = "fact-cell";
          const dt = document.createElement("dt");
          dt.textContent = fact.label;
          const dd = document.createElement("dd");
          dd.textContent = fact.value;
          cell.append(dt, dd);
          return cell;
        }),
      );
    }

    if (panelExtra) {
      renderTutorialExtra(panelExtra, id);
    }

    if (panelCommands) {
      panelCommands.replaceChildren(
        ...spec.commands.map((cmd) => {
          const btn = document.createElement("button");
          btn.type = "button";
          btn.className = "inline-cmd";
          btn.dataset.copy = cmd;
          const code = document.createElement("code");
          code.textContent = cmd;
          const span = document.createElement("span");
          span.textContent = "copiar";
          btn.append(code, span);
          return btn;
        }),
      );
    }
  };

  if (tutorialTabsRoot) {
    const buttons = TUTORIALS.map((chapter) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "tutorial-tab";
      btn.role = "tab";
      btn.dataset.tutorialTab = chapter.id;
      btn.style.setProperty("--tab-accent", chapter.accentHex);

      const num = document.createElement("span");
      num.className = "tutorial-tab-num";
      num.textContent = chapter.num;

      const label = document.createElement("strong");
      label.textContent = chapter.shortLabel;

      btn.append(num, label);
      btn.addEventListener("click", () => renderTutorialPanel(chapter.id));
      btn.addEventListener("keydown", (event) => {
        if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") {
          return;
        }
        const idx = TUTORIALS.findIndex((t) => t.id === chapter.id);
        const delta = event.key === "ArrowRight" ? 1 : -1;
        const next = TUTORIALS[(idx + delta + TUTORIALS.length) % TUTORIALS.length];
        if (!next) {
          return;
        }
        event.preventDefault();
        renderTutorialPanel(next.id);
        tutorialTabsRoot.querySelector<HTMLButtonElement>(`[data-tutorial-tab="${next.id}"]`)?.focus();
      });
      return btn;
    });
    tutorialTabsRoot.replaceChildren(...buttons);
  }

  const spotlight = document.getElementById("tutorial-spotlight");
  const spotlightNum = document.getElementById("spotlight-num");
  const spotlightName = document.getElementById("spotlight-name");
  const spotlightRole = document.getElementById("spotlight-role");
  const spotlightSummary = document.getElementById("spotlight-summary");
  const spotlightSteps = document.getElementById("spotlight-steps");
  const spotlightCommands = document.getElementById("spotlight-commands");
  const spotlightClose = document.getElementById("spotlight-close");
  const spotlightMore = document.getElementById("spotlight-more");

  const setTutorialFocus = (id: TutorialId | null, toggleOff = true): void => {
    const nextId = toggleOff && activeTutorialFocus === id ? null : id;
    activeTutorialFocus = nextId;

    if (nextId !== null) {
      isExpanded = true;
      renderTutorialPanel(nextId);
    } else {
      isExpanded = false;
    }

    scene?.focusTutorial(nextId);

    document.querySelectorAll<HTMLButtonElement>("[data-tutorial-focus]").forEach((btn) => {
      const active = btn.dataset.tutorialFocus === nextId;
      btn.classList.toggle("is-active", active);
      btn.setAttribute("aria-selected", active ? "true" : "false");
    });

    syncStageHud();

    if (!spotlight) {
      return;
    }

    if (!nextId) {
      spotlight.hidden = true;
      return;
    }

    const spec = TUTORIALS.find((t) => t.id === nextId);
    if (!spec) {
      spotlight.hidden = true;
      return;
    }

    spotlight.style.setProperty("--spotlight-accent", spec.accentHex);

    if (spotlightNum) {
      spotlightNum.textContent = spec.num;
    }
    if (spotlightName) {
      spotlightName.textContent = spec.title;
    }
    if (spotlightRole) {
      spotlightRole.textContent = spec.subtitle;
    }
    if (spotlightSummary) {
      spotlightSummary.textContent = spec.summary;
    }
    if (spotlightSteps) {
      spotlightSteps.replaceChildren(
        ...spec.steps.slice(0, 3).map((step) => {
          const li = document.createElement("li");
          const strong = document.createElement("strong");
          strong.textContent = step.title;
          li.append(strong);
          return li;
        }),
      );
    }
    if (spotlightCommands) {
      spotlightCommands.replaceChildren(
        ...spec.commands.slice(0, 3).map((cmd) => {
          const btn = document.createElement("button");
          btn.type = "button";
          btn.className = "spotlight-cmd-btn";
          btn.dataset.copy = cmd;
          btn.textContent = cmd;
          return btn;
        }),
      );
    }
    spotlight.hidden = false;
  };

  document.querySelectorAll<HTMLButtonElement>("[data-tutorial-focus]").forEach((btn) => {
    const id = btn.dataset.tutorialFocus as TutorialId | undefined;
    if (!id) {
      return;
    }
    btn.addEventListener("click", () => setTutorialFocus(id));
  });

  document.getElementById("panel-inspect-3d")?.addEventListener("click", () => {
    setTutorialFocus(activePanelTutorial, false);
    document.getElementById("inicio")?.scrollIntoView({ behavior: "smooth" });
  });

  spotlightMore?.addEventListener("click", () => {
    if (activeTutorialFocus) {
      const targetId = activeTutorialFocus;
      setTutorialFocus(null);
      renderTutorialPanel(targetId);
    }
  });

  spotlightClose?.addEventListener("click", () => setTutorialFocus(null));
  collapseBtn?.addEventListener("click", () => {
    if (activeTutorialFocus !== null) {
      setTutorialFocus(null);
    } else {
      setExpanded(false);
    }
  });
  resetBtn?.addEventListener("click", () => {
    if (activeTutorialFocus !== null) {
      setTutorialFocus(null);
    } else {
      scene?.resetView();
    }
  });
  document.getElementById("zoom-in-btn")?.addEventListener("click", () => {
    scene?.zoomBy(0.84);
  });
  document.getElementById("zoom-out-btn")?.addEventListener("click", () => {
    scene?.zoomBy(1.18);
  });

  window.addEventListener("keydown", (event) => {
    if (event.key === "Escape") {
      if (activeTutorialFocus !== null) {
        setTutorialFocus(null);
      } else if (isExpanded) {
        setExpanded(false);
      }
    }
  });

  window.addEventListener("resize", () => {
    if (!isDesktopHover() && isExpanded && activeTutorialFocus === null) {
      setExpanded(false);
    } else {
      syncStageHud();
    }
  });

  renderTutorialPanel("despertar");
  syncStageHud();
}

bootstrap();
