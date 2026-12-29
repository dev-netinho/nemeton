import "./styles/main.css";
import {
  COMMAND_GROUPS,
  EDITIONS,
  RESIDENTS,
  type EditionId,
  type ResidentId,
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
  let activeResidentFocus: ResidentId | null = null;
  let activeArchiveResident: ResidentId = "eira";
  let cameraDirty = false;

  const syncCameraButton = (): void => {
    const showReset = activeResidentFocus !== null || cameraDirty;
    resetBtn?.classList.toggle("is-dirty", showReset);
    if (dragHintText) {
      if (activeResidentFocus !== null) {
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

  const archiveAvatar = document.getElementById("archive-avatar");
  const archiveName = document.getElementById("archive-name");
  const archiveRole = document.getElementById("archive-role");
  const archiveQuote = document.getElementById("archive-quote");
  const archiveTip = document.getElementById("archive-tip");
  const archiveCommands = document.getElementById("archive-commands");

  const renderArchiveResident = (id: ResidentId): void => {
    const spec = RESIDENTS.find((r) => r.id === id);
    if (!spec) {
      return;
    }
    activeArchiveResident = id;
    document.querySelectorAll<HTMLButtonElement>("[data-archive-resident]").forEach((tab) => {
      const active = tab.dataset.archiveResident === id;
      tab.classList.toggle("is-active", active);
      tab.setAttribute("aria-selected", active ? "true" : "false");
    });
    if (archiveAvatar instanceof HTMLImageElement) {
      archiveAvatar.src = spec.fullSprite;
      archiveAvatar.alt = `${spec.name}, ${spec.role}`;
    }
    if (archiveName) {
      archiveName.textContent = spec.name;
    }
    if (archiveRole) {
      archiveRole.textContent = spec.role;
    }
    if (archiveQuote) {
      archiveQuote.textContent = spec.quote;
    }
    if (archiveTip) {
      archiveTip.textContent = spec.tip;
    }
    if (archiveCommands) {
      archiveCommands.replaceChildren(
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

  const spotlight = document.getElementById("resident-spotlight");
  const spotlightPortrait = document.getElementById("spotlight-portrait");
  const spotlightName = document.getElementById("spotlight-name");
  const spotlightRole = document.getElementById("spotlight-role");
  const spotlightQuote = document.getElementById("spotlight-quote");
  const spotlightTip = document.getElementById("spotlight-tip");
  const spotlightCommands = document.getElementById("spotlight-commands");
  const spotlightClose = document.getElementById("spotlight-close");

  const setResidentFocus = (id: ResidentId | null, toggleOff = true): void => {
    const nextId = toggleOff && activeResidentFocus === id ? null : id;
    activeResidentFocus = nextId;
    scene?.focusResident(nextId);
    heroStage?.classList.toggle("is-inspecting", nextId !== null);

    if (nextId) {
      renderArchiveResident(nextId);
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

    document.querySelectorAll<HTMLButtonElement>("[data-resident-focus]").forEach((btn) => {
      const active = btn.dataset.residentFocus === nextId;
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

    const spec = RESIDENTS.find((r) => r.id === nextId);
    if (!spec) {
      spotlight.hidden = true;
      return;
    }

    if (spotlightPortrait instanceof HTMLImageElement) {
      spotlightPortrait.src = spec.headPortrait;
      spotlightPortrait.alt = `${spec.name}, ${spec.role}`;
    }
    if (spotlightName) {
      spotlightName.textContent = spec.name;
    }
    if (spotlightRole) {
      spotlightRole.textContent = spec.role;
    }
    if (spotlightQuote) {
      spotlightQuote.textContent = spec.quote;
    }
    if (spotlightTip) {
      spotlightTip.textContent = spec.tip;
    }
    if (spotlightCommands) {
      spotlightCommands.replaceChildren(
        ...spec.commands.map((cmd) => {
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

  document.querySelectorAll<HTMLButtonElement>("[data-resident-focus]").forEach((btn) => {
    const id = btn.dataset.residentFocus as ResidentId | undefined;
    if (!id) {
      return;
    }
    btn.addEventListener("click", () => setResidentFocus(id));
  });

  document.querySelectorAll<HTMLButtonElement>("[data-archive-resident]").forEach((tab) => {
    const id = tab.dataset.archiveResident as ResidentId | undefined;
    if (!id) {
      return;
    }
    tab.addEventListener("click", () => renderArchiveResident(id));
  });

  document.getElementById("archive-inspect-3d")?.addEventListener("click", () => {
    setResidentFocus(activeArchiveResident, false);
    document.getElementById("inicio")?.scrollIntoView({ behavior: "smooth" });
  });

  spotlightClose?.addEventListener("click", () => setResidentFocus(null));
  resetBtn?.addEventListener("click", () => {
    if (activeResidentFocus !== null) {
      setResidentFocus(null);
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
    if (event.key === "Escape" && activeResidentFocus !== null) {
      setResidentFocus(null);
    }
  });

  renderArchiveResident("eira");
}

bootstrap();
