import "./styles/main.css";
import {
  BOSS_HIGHLIGHTS,
  COMMAND_GROUPS,
  EDITIONS,
  SIEGE_PHASES,
  TUTORIALS,
  type EditionId,
  type TutorialId,
} from "./data/nemeton";
import { SanctuaryScene, type AnchorScreenCoords } from "./scene/SanctuaryScene";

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

function updateTetherPaths(stageWrap: HTMLElement, anchors: AnchorScreenCoords): void {
  if (window.innerWidth <= 1080) {
    return;
  }
  const wrapRect = stageWrap.getBoundingClientRect();
  const pairs: ReadonlyArray<{
    badgeId: string;
    pathId: string;
    dotId: string;
    anchor: { x: number; y: number };
    fromRight: boolean;
  }> = [
    { badgeId: "badge-java", pathId: "tether-java", dotId: "dot-java", anchor: anchors.java, fromRight: true },
    { badgeId: "badge-bedrock", pathId: "tether-bedrock", dotId: "dot-bedrock", anchor: anchors.bedrock, fromRight: false },
    { badgeId: "badge-horizon", pathId: "tether-horizon", dotId: "dot-horizon", anchor: anchors.horizon, fromRight: true },
  ];

  for (const item of pairs) {
    const badge = document.getElementById(item.badgeId);
    const pathEl = document.getElementById(item.pathId);
    const dotEl = document.getElementById(item.dotId);
    if (!badge || !pathEl) {
      continue;
    }
    const rect = badge.getBoundingClientRect();
    const startX = (item.fromRight ? rect.right : rect.left) - wrapRect.left;
    const startY = rect.top + rect.height * 0.5 - wrapRect.top;
    const midX = startX + (item.fromRight ? 18 : -18);
    const endX = item.anchor.x;
    const endY = item.anchor.y;
    pathEl.setAttribute(
      "d",
      `M ${startX.toFixed(1)} ${startY.toFixed(1)} L ${midX.toFixed(1)} ${startY.toFixed(1)} L ${endX.toFixed(1)} ${endY.toFixed(1)}`,
    );
    if (dotEl) {
      dotEl.setAttribute("x", (endX - 3.5).toFixed(1));
      dotEl.setAttribute("y", (endY - 3.5).toFixed(1));
    }
  }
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
      const nextBtn = tabsRoot.querySelector<HTMLButtonElement>(`[data-group-id="${next.id}"]`);
      nextBtn?.focus();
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

function bootstrap(): void {
  initScrollReveals();
  initCopyFeedback();
  initCommandBook();

  const heroStage = document.getElementById("inicio");
  const canvas = document.getElementById("sanctuary-canvas");
  const stageWrap = document.getElementById("sanctuary-stage-wrap");
  const fallback = document.getElementById("webgl-fallback");
  const resetBtn = document.getElementById("reset-camera-btn");
  const dragHintText = document.getElementById("drag-hint-text");

  let scene: SanctuaryScene | null = null;
  let activeTutorialFocus: TutorialId | null = null;
  let activePanelTutorial: TutorialId = "despertar";
  let cameraDirty = false;

  const syncCameraButton = (): void => {
    const showReset = activeTutorialFocus !== null || cameraDirty;
    resetBtn?.classList.toggle("is-dirty", showReset);
    if (dragHintText) {
      if (activeTutorialFocus !== null) {
        dragHintText.textContent = "Voltar à Clareira";
      } else if (cameraDirty) {
        dragHintText.textContent = "Centralizar 3D";
      } else {
        dragHintText.textContent = "Arraste para girar 3D";
      }
    }
  };

  if (canvas instanceof HTMLCanvasElement && stageWrap) {
    try {
      scene = new SanctuaryScene(canvas, {
        onAnchorsUpdate: (anchors) => updateTetherPaths(stageWrap, anchors),
        onCameraDirtyChange: (dirty) => {
          cameraDirty = dirty;
          syncCameraButton();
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

  const editionCallout = document.getElementById("edition-callout");
  let calloutTimer = 0;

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
    (["java", "bedrock", "horizon"] as const).forEach((ed) => {
      document.getElementById(`tether-${ed}`)?.classList.toggle("is-active", ed === id);
      document.getElementById(`dot-${ed}`)?.classList.toggle("is-active", ed === id);
    });
  };

  const showEditionCallout = (id: EditionId): void => {
    if (!editionCallout) {
      return;
    }
    const spec = EDITIONS.find((e) => e.id === id);
    if (!spec) {
      return;
    }
    editionCallout.innerHTML = "";
    const title = document.createElement("strong");
    title.textContent = `Anel ${spec.ringLabel} (${spec.version})`;
    const desc = document.createElement("span");
    desc.textContent = `${spec.address} — ${spec.authNote}`;
    editionCallout.append(title, desc);
    editionCallout.hidden = false;
    window.clearTimeout(calloutTimer);
    calloutTimer = window.setTimeout(() => {
      editionCallout.hidden = true;
    }, 4500);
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
    badge.addEventListener("click", () => showEditionCallout(id));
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
    scene?.focusTutorial(nextId);
    heroStage?.classList.toggle("is-inspecting", nextId !== null);

    if (nextId) {
      renderTutorialPanel(nextId);
    }

    const dimmed = nextId !== null;
    document.querySelectorAll<HTMLElement>("[data-edition-badge]").forEach((el) => {
      el.classList.toggle("is-dimmed", dimmed);
    });
    document.querySelectorAll<SVGElement>(".tether-line, .tether-dot").forEach((el) => {
      el.classList.toggle("is-dimmed", dimmed);
    });
    if (editionCallout && dimmed) {
      editionCallout.hidden = true;
    }

    document.querySelectorAll<HTMLButtonElement>("[data-tutorial-focus]").forEach((btn) => {
      const active = btn.dataset.tutorialFocus === nextId;
      btn.classList.toggle("is-active", active);
      btn.setAttribute("aria-selected", active ? "true" : "false");
    });

    syncCameraButton();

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
      renderTutorialPanel(activeTutorialFocus);
    }
  });

  spotlightClose?.addEventListener("click", () => setTutorialFocus(null));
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
    if (event.key === "Escape" && activeTutorialFocus !== null) {
      setTutorialFocus(null);
    }
  });

  renderTutorialPanel("despertar");
}

bootstrap();
