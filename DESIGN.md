---
name: Nemeton
description: Panoramic meridian observatory and interactive 3D voxel sanctuary for the Nemeton Vanilla+ cross-play Minecraft community.
colors:
  champagne-brass: "#dbbe89"
  brass-engraved: "#e0be7c"
  brass-bright: "#f0d59b"
  amber-lantern-top: "#efc077"
  amber-lantern-deep: "#dea356"
  amber-warm-glow: "#f4b259"
  amber-ink: "#121722"
  beacon-cyan: "#5be7ff"
  beacon-amethyst: "#a370ff"
  sanctuary-moss: "#558d4b"
  clan-crimson: "#c9524d"
  relic-violet: "#b482ff"
  enamel-abyss: "#080d1b"
  enamel-night: "#0a1022"
  enamel-deep: "#0b1124"
  enamel-horizon: "#0d162e"
  enamel-cobalt: "#16264d"
  surface-dock: "#182032"
  surface-dock-row: "#1b2336"
  surface-bar: "#172035"
  surface-elevated: "#1b2642"
  surface-panel: "rgba(12, 19, 37, 0.95)"
  brass-line: "rgba(224, 190, 124, 0.34)"
  brass-line-strong: "rgba(224, 190, 124, 0.66)"
  slate-line: "rgba(154, 174, 212, 0.24)"
  ink-primary: "#eef2fa"
  ink-secondary: "#adb9d1"
  ink-muted: "#93a2c0"
typography:
  display:
    fontFamily: "Wittgenstein, Georgia, serif"
    fontSize: "clamp(2.1rem, 3.2vw, 3.15rem)"
    fontWeight: 700
    lineHeight: 1
    letterSpacing: "0.032em"
  headline:
    fontFamily: "Wittgenstein, Georgia, serif"
    fontSize: "clamp(1.85rem, 2.5vw, 2.35rem)"
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: "0em"
  title:
    fontFamily: "Wittgenstein, Georgia, serif"
    fontSize: "clamp(1.4rem, 1.9vw, 1.85rem)"
    fontWeight: 700
    lineHeight: 1.25
    letterSpacing: "0em"
  wordmark:
    fontFamily: "Wittgenstein, Georgia, serif"
    fontSize: "clamp(17px, 1.4vw, 20px)"
    fontWeight: 600
    lineHeight: 1.2
    letterSpacing: "0.14em"
  body:
    fontFamily: "Hanken Grotesk, system-ui, -apple-system, sans-serif"
    fontSize: "1rem"
    fontWeight: 400
    lineHeight: 1.62
    letterSpacing: "0em"
  body-compact:
    fontFamily: "Hanken Grotesk, system-ui, -apple-system, sans-serif"
    fontSize: "0.94rem"
    fontWeight: 400
    lineHeight: 1.5
    letterSpacing: "0em"
  label:
    fontFamily: "Hanken Grotesk, system-ui, -apple-system, sans-serif"
    fontSize: "0.875rem"
    fontWeight: 600
    lineHeight: 1.2
    letterSpacing: "0.02em"
  mono-code:
    fontFamily: "JetBrains Mono, ui-monospace, monospace"
    fontSize: "13.5px"
    fontWeight: 500
    lineHeight: 1.35
    letterSpacing: "0em"
    fontFeature: "tnum"
  mono-label:
    fontFamily: "JetBrains Mono, ui-monospace, monospace"
    fontSize: "12.5px"
    fontWeight: 600
    lineHeight: 1.25
    letterSpacing: "0.08em"
    fontFeature: "tnum"
rounded:
  xs: "4px"
  sm: "6px"
  md: "8px"
  lg: "10px"
  pill: "999px"
  full: "50%"
spacing:
  xs: "6px"
  sm: "10px"
  md: "16px"
  lg: "24px"
  xl: "32px"
  2xl: "40px"
  3xl: "72px"
  container-max: "1144px"
components:
  button-primary:
    backgroundColor: "{colors.amber-lantern-top}"
    textColor: "{colors.amber-ink}"
    typography: "{typography.label}"
    rounded: "{rounded.md}"
    padding: "0 20px"
    height: "44px"
  button-secondary:
    backgroundColor: "{colors.surface-bar}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.label}"
    rounded: "{rounded.md}"
    padding: "0 20px"
    height: "44px"
  button-copy:
    backgroundColor: "{colors.enamel-deep}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.mono-label}"
    rounded: "{rounded.sm}"
    padding: "0 12px"
    height: "31px"
  button-copy-hover:
    backgroundColor: "{colors.surface-elevated}"
    textColor: "{colors.brass-bright}"
  chip-ring-badge:
    backgroundColor: "{colors.surface-bar}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.label}"
    rounded: "{rounded.pill}"
    padding: "0 12px"
    height: "32px"
  chip-ring-badge-active:
    backgroundColor: "{colors.surface-elevated}"
    textColor: "{colors.brass-bright}"
  chip-command:
    backgroundColor: "{colors.enamel-horizon}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.mono-code}"
    rounded: "{rounded.md}"
    padding: "0 14px"
    height: "38px"
  chip-meta:
    backgroundColor: "{colors.surface-dock}"
    textColor: "{colors.ink-secondary}"
    typography: "{typography.mono-label}"
    rounded: "{rounded.pill}"
    padding: "0 12px"
    height: "29px"
  card-connect-dock:
    backgroundColor: "{colors.surface-dock}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.lg}"
    padding: "12px"
  card-observatory-frame:
    backgroundColor: "{colors.surface-panel}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.lg}"
    padding: "30px 36px"
  nav-topbar:
    backgroundColor: "{colors.surface-panel}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.label}"
    height: "54px"
    padding: "0 7.14%"
  selector-resident-bar:
    backgroundColor: "{colors.surface-bar}"
    textColor: "{colors.ink-secondary}"
    rounded: "{rounded.lg}"
    padding: "4px 5px"
    height: "44px"
  selector-resident-pill-active:
    backgroundColor: "{colors.surface-elevated}"
    textColor: "{colors.brass-bright}"
    rounded: "{rounded.sm}"
    padding: "4px 10px"
  toast-feedback:
    backgroundColor: "{colors.surface-panel}"
    textColor: "{colors.brass-bright}"
    typography: "{typography.mono-label}"
    rounded: "{rounded.pill}"
    padding: "10px 18px"
---

# Design System: Nemeton

## Overview

**Creative North Star: "The Meridian Observatory of the Clearing"**

Nemeton's visual world treats the public gateway as a calibrated astronomical observatory housing a living 3D voxel diorama of the real in-game Sanctuary (`X 1340 · Y 72 · Z 1460`). Deep midnight cobalt-indigo enamel charts ground the experience while engraved champagne brass forms the three armillary rings (Java, Bedrock, and Horizon), sculpted serif headings, and precision corner reticles. A single vertical cyan-to-amethyst Beacon axis pierces the sacred giant tree and continues down the page as a bilateral spine, giving the interface ceremonial gravity without sacrificing immediate copy-to-clipboard utility.

Warm lantern amber is rationed strictly to cottage windows inside the 3D diorama and the highest-intent actions (`Abrir Mapa ao Vivo`, `Abrir Mapa em Tempo Real`, `Entrar no Discord`), ensuring interactive entry points stand out unmistakably against the cool nocturnal vault. Motion follows physical instrument behavior: damped ballistic spin and cursor tilt on the brass armillary rings, exponential camera fly-ins directly to each resident's porch when selected, and a subtle additive spore field that yields immediately to `prefers-reduced-motion: reduce`. The system explicitly refuses generic Minecraft server bento cards, rankup store aesthetics, and fabricated live player-count telemetry.

**Key Characteristics:**
- Midnight cobalt-indigo enamel vaults ruled by subtle 64px celestial grids and concentric astrolabe hairlines.
- Engraved champagne brass for display typography, three-edition 3D armillary rings, and diagonal L-bracket observatory frames.
- Rationed warm lantern amber gradients for primary CTAs and cottage window illumination against dark obsidian ink.
- Cyan-to-amethyst Beacon energy uniting the 3D crystal heart, bilateral Sanctuary vs. Clans spine, and keyboard focus rings.
- Self-hosted typographic trio (`Wittgenstein`, `Hanken Grotesk`, `JetBrains Mono`) paired with crisp `image-rendering: pixelated` resident sprites.
- Grounded, verifiable community telemetry (`0$ pay-to-win`, `12 vagas`, `X 1340 · Y 72 · Z 1460`) with one-click clipboard feedback.

## Colors

A nocturnal celestial-enamel palette anchored in deep cobalt-indigo surfaces, warmed by antique engraved brass and lantern amber, and energized exclusively along the central cyan-amethyst Beacon axis.

### Primary
- **Champagne Brass** (`#dbbe89`): Primary brand accent (`--brass`) used for the `NEMETON` wordmark, hero display headline, section headings, observatory reticle corner brackets, active tab underlines, and `COPIAR` inline tags.
- **Engraved Armillary Brass** (`#e0be7c`): Base metallic tint for the 3D armillary ring bands (`0xdcb872` albedo with `#f2d89f`→`#8e6a32` engraved canvas gradient), orbital ring badge edition labels, SVG compass north pointer, and the RGB base of all translucent brass hairlines.
- **Illuminated Brass** (`#f0d59b`): Highlighted brass (`--brass-bright`) for hover states on links, buttons, active resident titles, monospace command rows, inline code spans, and copy-confirmation toast text.
- **Lantern Amber Highlight & Base** (`#efc077` → `#dea356`): Top-to-bottom linear gradient powering primary call-to-action buttons (`.map-cta` and `.primary-brass-btn`), lifting with `filter: brightness(1.07)` on hover.
- **Cottage Hearth Amber** (`#f4b259`): Floating spore accents, Horizon ring edition metadata, and Mara's resident accent; paired inside the 3D scene with brighter hearth point lights (`0xffb44c`, `intensity: 225`, `distance: 40`) and warm lantern voxels (`#ffe48c`, `#ffc652`).

### Secondary
- **Beacon Cyan** (`#5be7ff`): High-energy accent (`--cyan`) reserved for global `:focus-visible` outlines (`2px solid`), active SVG tether endpoints, 3D inspect/command hover borders, the lower half of the WebGL2 Beacon shader (`vec3(0.26, 0.92, 1.0)`), the Sanctuary crystal pool point light (`intensity: 120`, `distance: 36`), Bedrock edition metadata, and Tarin's accent.
- **Beacon Amethyst** (`#a370ff`): Upper Beacon energy (`--amethyst`) blending in the GLSL beam shader (`vec3(0.68, 0.36, 1.0)` over `smoothstep(46.0, 78.0, vWorldY)`), powering the flat-shaded rotating crystal heart (`color: 0xc682ff`, `emissive: 0x9042ff`, additive halo `0xa65eff`, point light `0xa864ff` at `intensity: 480`), spore particles, and the three-layer CSS bilateral spine (`rgba(91, 231, 255, 0.78)` → `rgba(116, 174, 255, 0.76)` → `rgba(168, 112, 255, 0.82)` → `rgba(156, 112, 255, 0.52)` with blurred `#66f0ff`→`#b678ff` core glow and `#e6feff`→`#efe0ff` inner filament).

### Tertiary
- **Sanctuary Canopy Moss** (`#558d4b`): Primary foliage/grass anchor of the 31-entry 3D voxel palette (`opaque` vertex-colored bucket with ambient occlusion curve `[1.0, 0.82, 0.64, 0.48]`), paired with Eira's bright guide halo (`#6ed97e`).
- **Clan Banner Crimson** (`#c9524d`): Voxel bastion banner accent, paired with Borin's clan-master halo (`#e86e68`).
- **Nemeton+ Relic Violet** (`#b482ff`): Nara's artisan halo and unmapped emissive crystal voxel accents (`#b784ff`, `#c88cff`, `#6ae9ff`, `#6cecff`).

### Neutral
- **Enamel Abyss** (`#080d1b`): Deepest anchor reserved for the site footer ground.
- **Midnight Enamel** (`#0a1022`): Default `body` canvas and below-the-fold section ground.
- **Deep Indigo Canvas** (`#0b1124`): Root `html` background (`--bg-deep`), scrollbar track base, and copy button resting fill.
- **Celestial Horizon Navy** (`#0d162e`): Mid-stop of the hero radial dome (`#16264d` → `#0d162e` → `#090e1d`) and world-spine section vertical gradient, as well as inline command chips (`#141c31`).
- **Cobalt Dome Glow** (`#16264d`): Radial zenith backlight illuminating the center of the hero behind the 3D Sanctuary.
- **Observatory Dock Slate** (`#182032`): Elevated solid fill (`--surface-dock`) for the hero copy-IP console and WebGL fallback card.
- **Instrument Row Slate** (`#1b2336`): Inset row background (`--surface-dock-row`) inside the hero connect dock.
- **Rim Selector Slate** (`#172035`): Background of the front-rim 5-resident selector bar, secondary brass buttons (`#172038`), and orbital ring badges (`#171e32`).
- **Active Console Indigo** (`#1b2642`): Selected tab, hovered inline command chip, and active resident pill (`rgba(44, 58, 90, 0.96)`) fill.
- **Translucent Midnight Panel** (`rgba(12, 19, 37, 0.95)`): Floating overlay surface for the Resident Spotlight card, Edition Callout, Copy Toast (`rgba(12, 19, 36, 0.96)`), Topbar (`rgba(10, 16, 33, 0.86)`), and `.observatory-frame` vertical gradient (`rgba(16, 24, 46, 0.94)` → `rgba(11, 17, 34, 0.96)`).
- **Hairline Brass Rule** (`rgba(224, 190, 124, 0.34)`): Default instrument borders (`--brass-line`), major astrolabe ticks, and spec chip rims.
- **Engraved Brass Border** (`rgba(224, 190, 124, 0.66)`): Active/highlighted row strokes (`--brass-line-strong`), secondary brass buttons, spotlight/callout frames, and portrait frames.
- **Celestial Chart Rule** (`rgba(154, 174, 212, 0.24)`): Subdued technical dividers for connect rows, command ledger rows (`0.12` alpha), and background astrolabe crosshairs.
- **Obsidian Brass Ink** (`#121722`): High-contrast dark ink (`--amber-ink`) exclusively on amber CTA buttons and the keyboard skip link.
- **Starlight White** (`#eef2fa`): Primary high-contrast body text, addresses, and active labels (`--ink-primary`).
- **Moonlit Silver-Slate** (`#adb9d1`): Running prose, subtitles, and secondary descriptions (`--ink-secondary`).
- **Muted Astrolabe Slate** (`#93a2c0`): Low-emphasis metadata, footer links, resident sub-roles, and resting `COPIAR` row indicators (`--ink-muted`).

### WebGL2 / Three.js Scene Lighting & Materials
The Three.js renderer runs with `ACESFilmicToneMapping` (`toneMappingExposure: 1.15`), `SRGBColorSpace` output, a `32°` perspective camera parked at `(0, 96, 250)` looking at `(0, 31, 0)`, and a procedural `RoomEnvironment` PMREM reflection map (`envMapIntensity: 0.72` on the brass armillary bands: `roughness: 0.34`, `metalness: 0.66`, `emissiveIntensity: 0.16` resting / `0.72` highlighted; ring radii `56.5` Java, `59.5` Bedrock, `63.5` Horizon). World illumination combines a cool sky/navy `HemisphereLight` (`0xc2d8ff` / `0x1b2747`, intensity `1.35`), lunar key light (`0xf6f8ff`, `1.9`), warm brass fill (`0xffe1a8`, `1.35`), cool back rim (`0x90bfff`, `0.9`), central amethyst heart light (`0xa864ff`, intensity `480`, distance `76` at `(0.5, 17.8, 5.2)`), cyan pool light (`0x5be7ff`, intensity `120`, distance `36`), and six cottage hearth point lights (`0xffb44c`, intensity `225`, distance `40`). Sanctuary geometry splits into four material buckets: vertex-colored opaque blocks (`roughness: 0.88`, `metalness: 0.05` with deterministic per-block jitter `0.92–1.08`), tone-mapping-exempt warm lanterns (`#ffe48c`, `#ffc652`), tone-mapping-exempt crystal accents (`#b784ff`, `#6ae9ff`, `#c88cff`, `#6cecff`), and translucent water (`0x2c78a8`, `opacity: 0.78`, `roughness: 0.18`).

### Named Rules
**The Rare Amber Rule.** Warm lantern amber fills (`#efc077` → `#dea356`) are reserved strictly for high-intent primary destination CTAs (`Abrir Mapa ao Vivo`, `Abrir Mapa em Tempo Real`, `Entrar no Discord`) and 3D cottage light; never paint secondary buttons, info badges, or panel surfaces in solid amber.

**The Beacon Energy Rule.** Beacon Cyan (`#5be7ff`) and Amethyst (`#a370ff`) appear only on the central vertical Beacon, 3D crystal heart, keyboard `:focus-visible` rings, active tether nodes, and subtle crown washes—never as flat section backgrounds or generic neon card glows.

## Typography

**Display Font:** `Wittgenstein` (self-hosted variable WOFF2 `500–700`, `latin` & `latin-ext`; fallback `Georgia, serif`)
**Body Font:** `Hanken Grotesk` (self-hosted variable WOFF2 `400–700`, `latin` & `latin-ext`; fallback `system-ui, -apple-system, sans-serif`)
**Label/Mono Font:** `JetBrains Mono` (self-hosted variable WOFF2 `400–600`, `latin` & `latin-ext`; fallback `ui-monospace, monospace`)

**Character:** Sculpted literary serif headings evoke an engraved celestial almanac, paired with a crisp geometric neo-grotesque for effortless Brazilian Portuguese readability and tabular technical monospace for server addresses, coordinates, and in-game slash commands. All three families ship locally from `site/fonts/*.woff2` with `font-display: swap` and zero external font CDN calls.

### Hierarchy
- **Display** (`700`, `clamp(2.1rem, 3.2vw, 3.15rem)`, line-height `1`, tracking `0.032em`, uppercase): Hero title (`ENTRE NA CLAREIRA`) in Champagne Brass; stays single-line on desktop (`white-space: nowrap`) and scales to `clamp(1.85rem, 7.6vw, 2.45rem)` with `line-height: 1.06` below `1080px`.
- **Headline** (`700`, `clamp(1.85rem, 2.5vw, 2.35rem)`, line-height `1.2`): Major section headers (`Mapa ao Vivo da Clareira`, `Os Moradores da Clareira`, `Livro de Comandos`, `A Clareira Espera no Portão`) in Champagne Brass.
- **Title** (`700`, `clamp(1.4rem, 1.9vw, 1.85rem)`, line-height `1.25`): Bilateral chamber titles (`01 SANTUÁRIO`, `02 CLÃS`) in Starlight White paired with `Hanken Grotesk` subtitles (`· Caminho da Paz`), plus resident archive headings (`1.65rem`) in Illuminated Brass.
- **Wordmark** (`600`, `clamp(17px, 1.4vw, 20px)`, tracking `0.14em`): Topbar `NEMETON` engraved brass wordmark beside the circular emblem.
- **Body** (`400`, `1rem`, line-height `1.62–1.65`): Primary reading paragraphs, chamber leads (`max-width: 54ch`), closing descriptions (`max-width: 58ch`), resident quotes (`1.06rem`, `max-width: 66ch`), and section intros (`max-width: 68ch`).
- **Compact Body** (`400`, `0.9rem–0.94rem`, line-height `1.44–1.5`): Hero subtitle (`clamp(0.88rem, 1.12vw, 1.04rem)`), chamber fact lists, cross-play rail authentication notes, and spotlight dialogue tips (`12.5px–13.5px`).
- **Label** (`500–700`, `13px–15px`, line-height `1.2`): Topbar navigation links, primary/secondary CTA buttons (`14px` bold), command category tabs (`13.5px`), resident selector pills, and orbital edition ring badges.
- **Monospace Code** (`500`, `12.5px–15px`, `tabular-nums`): Copyable server addresses (`nemeton.olua.me`, `b.nemeton.olua.me:59460`), command book slash entries (`13.5px`), inline command buttons (`13px`), and highlighted inline `<code>` pills (`0.88em`).
- **Monospace Label** (`600`, `11.5px–12.5px`, tracking `0.07em–0.12em`, `tabular-nums`): Chamber index numerals (`01`, `02`), edition rail headings, observatory spec chips (`SPAWN · X 1340 · Y 72 · Z 1460`), command row `COPIAR` cues, and toast notifications.

### Named Rules
**The Engraved Serif Rule.** `Wittgenstein` belongs exclusively to monumental identity and landmarks—the brand wordmark, hero headline, section/chamber headers, and resident names. Never set body copy, button labels, or server addresses in serif.

**The Tabular Telemetry Rule.** Every coordinate, version range, port number, and copyable command applies `font-variant-numeric: tabular-nums` and uses `JetBrains Mono` on interactive copy surfaces so numeric telemetry stays scannable and aligned across editions.

## Layout

Desktop (`> 1080px`) opens inside a panoramic meridian dome (`height: 49.55vw`, `min-height: 620px`, `max-height: 760px`) layered over a 64px masked grid and an `800×800` SVG astrolabe (`min(720px, 56vw)` centered at `50% / 52%`). The slim celestial topbar spans the upper `8.3%` (`min-height: 54px`, `padding: 0 7.14%`). Beneath it, the full-bleed WebGL2 canvas occupies the center stage while the hero copy anchors top-left (`left: 7.7%`, `top: 21.6%`, `width: 35.5%`), the connect dock anchors top-right (`left: 67.26%`, `top: 20.6%`, `width: 25.3%`), three floating edition ring badges tether dynamically to live 3D ring anchors (`java`, `bedrock`, `horizon`), and the orbit hint sits bottom-right (`right: 7.7%`, `top: 88.4%`). The 5-resident rim selector bar (`width: min(54%, 780px)`, `min-width: 660px`, `height: 44px`) straddles the lower boundary (`bottom: -21px`) over a full-bleed hairline divider, physically bridging the 3D dome into the Sanctuary vs. Clans section.

Below the hero, content aligns to a single fluid container (`width: min(1144px, 85.4vw)`):
- **World Spine (`#mundo`)**: `padding: 34px 0 96px`, splitting a 2-column bilateral grid (`gap: 88px`) across a centered `52px × 560px` three-layer masked vertical Beacon beam, followed `60px` below by a 3-column Cross-Play Rail (`repeat(3, minmax(0, 1fr))` with `22px 24px` cells).
- **Map Observatory (`#mapa`)**: `padding: 36px 0 84px`, housing a 3-track asymmetric band (`164px minmax(0, 1fr) 244px`, `gap: 32px`, `padding: 30px 36px`) pairing a vector compass rose with copy/chips and stacked CTAs.
- **Resident Archive (`#moradores`) & Command Book (`#comandos`)**: `padding: 72px 0` rhythm, featuring a 5-column tab strip over a `112px / 1fr` portrait-and-lore panel (`padding: 32px 36px`) and a tabbed ledger of `240px / 1fr / 74px` copyable rows (`padding: 16px 22px`).
- **Closing Gate & Footer**: Horizontal flex CTA frame (`padding: 36px 40px`, `gap: 32px`) resting above a compact `24px`-padded abyssal footer.

At the single responsive breakpoint (`@media (max-width: 1080px)`), the hero dome converts from absolute orbital positioning into a vertical flex column (`topbar` with wrapped nav row → `hero-copy` → `225px`-tall WebGL canvas → full-width `connect-dock` → wrapped `ring-badges-group` → wrapped `resident-bar` → `resident-spotlight` → centered `drag-hint`). Desktop-only decorative layers (`.celestial-backdrop`, `.tether-layer`, `.section-spine`) hide cleanly, the container switches to `calc(100% - 36px)`, bilateral risk copy flips to left alignment, and multi-column consoles collapse to single-column stacks with full-width action buttons.

### Named Rules
**The Bilateral Spine Rule.** Above `1080px`, the World Spine balances `01 SANTUÁRIO · Caminho da Paz` (left-aligned) directly across the luminous vertical Beacon from `02 CLÃS · Caminho do Risco` (right-aligned) with an `88px` central channel; below `1080px`, collapse both to left alignment rather than preserving mirrored text alignment on narrow screens.

## Elevation & Depth

Nemeton conveys depth through a **hybrid atmospheric-tonal and true-3D model**. At the base level, dark indigo-enamel step-ups (`#080d1b` → `#0a1022` → `#0d162e` → `#16264d` → `#182032`) separate ground, dome, and instrument plates without heavy chrome. Floating hero instruments and observatory frames pair razor-thin brass borders (`1px`) with deep, diffuse midnight drop shadows so they hover cleanly over the moving WebGL2 voxel diorama and astrolabe lines.

Interactive motion reinforces spatial depth: Three.js `OrbitControls` run with damped inertia (`dampingFactor: 0.06`, `autoRotateSpeed: 0.2`, polar bounds `0.25` to `0.46π`, distance `16–320`) from default vantage `(0, 96, 250)` → `(0, 31, 0)`. Selecting a resident smoothly parts and scales the three brass armillary rings outward (`scale: 1.0 → 1.3`, `opacity: 0.96 → 0.12`), fades hero copy, connect dock, ring badges, and SVG tethers completely out (`opacity: 0`), and interpolates the camera along an exponential curve (`1 - exp(-dt * 4.2)`) directly to that NPC's cottage porch while their 3D avatar turns to face the lens. Hovering an edition applies a damped ballistic impulse (`±0.45 rad/s`) and boosts ring spin (`2.6×`) and emissive sheen (`0.18 → 0.72`). All CSS state transitions share `--ease-out` (`cubic-bezier(0.16, 1, 0.3, 1)`), and `@media (prefers-reduced-motion: reduce)` halts auto-rotation, disables smooth scrolling/reveals, and compresses CSS transitions/animations to `0.01ms`.

### Shadow Vocabulary
- **Connect Dock Elevation** (`box-shadow: 0 16px 40px rgba(4, 8, 20, 0.56)`): Grounds the floating hero address console over the 3D viewport.
- **Observatory Frame Ambient** (`box-shadow: 0 18px 46px rgba(3, 7, 18, 0.45)`): Lifts primary content consoles (`crossplay-rail`, `observatory-band`, `archive-console`, `command-ledger`, `closing-gate`) subtly off the `#0a1022` canvas.
- **Spotlight Overlay Deep** (`box-shadow: 0 18px 44px rgba(3, 7, 18, 0.68)`): Separates the active 3D resident inspection card from the zoomed-in voxel diorama.
- **Rim Bar Suspension** (`box-shadow: 0 12px 28px rgba(4, 8, 20, 0.62)`): Anchors the overlapping 5-resident selector pill strip at the base of the dome.
- **Callout & Toast Float** (`box-shadow: 0 12px 30px rgba(3, 7, 18, 0.6)`): Elevates transient edition callouts and fixed bottom clipboard feedback pills.
- **Active Brass Inset** (`box-shadow: inset 0 -2px 0 var(--brass)`): Marks the currently focused resident inside the rim selector bar without shifting layout height.

### Named Rules
**The Instrument Depth Rule.** Build elevation from midnight tonal contrast, `1px` brass hairlines, and deep soft drop shadows (`rgba(3, 7, 18, 0.45–0.68)`)—never use frosted glass blur over WebGL canvases, heavy white borders, or hard offset shadows.

## Shapes

Form language is modeled on calibrated brass-and-enamel optical instruments: crisp `1px` structural outlines, disciplined corner radii that tighten as controls get smaller, and an intentional contrast between sharp pixel-art sprites and smooth astronomical curves.

- **Corner Radius Ramp:** Pixel portrait avatars (`4px`), compact buttons and resident pills (`6px`), connect rows and topbar CTA (`7px`), standard actions/tabs/commands (`8px`), rim selector bar (`9px`), observatory reticle frames and portrait mounts (`10px`), connect dock (`11px`), floating overlays (`12px`), pills/ring badges/toasts (`999px`), and circular footer emblem mount (`50%`, scaled `1.26×`). In the topbar, the brand crest (`clamp(38px, 3vw, 44px)`) sits unclipped (`object-fit: contain`) with `mix-blend-mode: lighten` so its dark background dissolves natively into the midnight topbar.
- **Observatory Reticle Brackets:** Every `.observatory-frame` pairs its `10px` radius and `rgba(224, 190, 124, 0.28)` border with two `12×12px` pseudo-element corner L-brackets (`2px solid var(--brass)` at top-left and bottom-right, inheriting `10px` corner curvature) plus a subtle top-center cyan radial glaze (`rgba(91, 231, 255, 0.06)`).
- **Vector & Pixel Discipline:** All UI glyphs are minimalist stroke-based inline SVGs (`1.3–1.6px` stroke, round caps) with zero emoji icons. Resident sprites enforce `image-rendering: pixelated` in 2D and `THREE.NearestFilter` in WebGL2 so voxel faces remain razor-sharp at every zoom level.

### Named Rules
**The Corner Reticle Rule.** Major below-the-fold consoles use the `.observatory-frame` diagonal top-left and bottom-right `12×12px` Champagne Brass corner brackets—never mix unframed floating shadows with unrelated card styles on the same axis.

## Components

Every component behaves like a tactile observatory control: calm and recessed at rest, brightening along its brass rim or cyan focus indicator on interaction, and confirming clipboard actions immediately via the bottom toast pill.

### Buttons
- **Shape:** Rounded technical rectangles (`8px` standard; `7px` on `.map-cta` and `.discord-cta`; `6px` on `.copy-btn` and `.spotlight-close`).
- **Primary Amber CTA (`.primary-brass-btn`, `.map-cta`):** Vertical amber gradient (`#efc077` → `#dea356`) with Obsidian Brass Ink (`#121722`), `700` weight, `44px` height (`clamp(36px, 2.9vw, 43px)` inside connect dock), `0 20px` padding, inline `14px` diagonal arrow SVG. Hover applies `filter: brightness(1.07)` and `translateY(-1px)` over `180ms`.
- **Secondary Brass Button (`.secondary-brass-btn`, `.inspect-3d-btn`):** Rim Selector Slate (`#172038` / `#192440`) fill, `1px solid var(--brass-line-strong)` border, Starlight White or Illuminated Brass label, `44px` (`36px` for 3D inspect) height. Hover brightens border to `--brass-bright` (or `--cyan` on 3D inspect) with `translateY(-1px)`.
- **Copy Action Button (`.copy-btn`):** Deep Indigo (`rgba(17, 24, 42, 0.9)`) with muted slate border (`rgba(165, 184, 218, 0.28)`), `clamp(26px, 2.08vw, 31px)` height, uppercase `COPIAR` label. Hover shifts border to `--brass`, text to `--brass-bright`, and surface to `rgba(34, 44, 70, 0.95)`.
- **Inline Command Copy Button (`.inline-cmd`):** `38px` height, `0 14px` padding, `#141c31` fill, `1px solid var(--brass-line)`, pairing left-aligned `JetBrains Mono` command code with right-aligned uppercase brass `copiar`. Hover elevates to `#1b2642` and `--brass-bright` border.
- **Topbar Discord CTA (`.discord-cta`):** Compact `clamp(92px, 7.14vw, 108px) × clamp(32px, 2.53vw, 38px)` slate button (`#2b303c`, border `rgba(196, 174, 136, 0.48)`) shifting to `#363d4f` and `--brass-bright` border on hover.
- **Orbit Control Hint (`.drag-hint`):** `clamp(34px, 2.68vw, 40px)` button with `17px` orbital SVG icon (`rgba(16, 25, 45, 0.88)` fill); swaps label from `arraste para girar 3D` to `voltar à Clareira inteira` during resident focus and resets camera view on click.

### Chips
- **Orbital Edition Ring Badges (`.ring-badge`):** Full-pill (`999px`) interactive buttons (`#171e32`, `1px solid rgba(206, 184, 142, 0.72)`) featuring bold Engraved Brass edition titles (`JAVA`, `BEDROCK`, `HORIZON`) and tabular version strings. Hover/active raises `-1px`, brightens to `--brass-bright`, pulses the matching 3D armillary ring, illuminates its SVG tether line, highlights the corresponding connect dock row, and click opens the `4500ms` edition callout while copying the address.
- **Factual Meta Pills & Observatory Spec Chips (`.meta-pill`, `.spec-chip`):** Full-pill (`999px`) read-only telemetry tags (`0$ pay-to-win`, `12 vagas`, `X 1340 · Y 72 · Z 1460`) in `#1a2438` or `rgba(20, 29, 52, 0.9)` with subtle slate/brass borders (`24px–31px` height).
- **Spotlight Command Chips (`.spotlight-cmd-btn`):** Compact `6px`-radius monospace command pills inside the 3D spotlight card (`5px 10px` padding, Illuminated Brass text) switching border to Beacon Cyan on hover.

### Cards / Containers
- **Hero Connect Dock (`.connect-dock`):** Floating `11px`-radius console (`#182032`, `1px solid rgba(154, 170, 202, 0.28)`, dock shadow) containing two `7px`-radius address rows (`#1b2336`) that highlight with `--brass-line-strong` on hover or paired ring hover, above the full-width amber `Abrir Mapa ao Vivo` CTA.
- **Observatory Reticle Frame (`.observatory-frame`):** Signature `10px`-radius instrument enclosure with radial cyan crown glaze, vertical dark navy gradient, ambient shadow, and diagonal Champagne Brass corner brackets. Wraps the Cross-Play Rail (3 equal cells divided by `rgba(224, 190, 124, 0.16)` rules), Map Observatory Band (compass + copy + CTAs), Resident Archive Console, Command Ledger, and Closing Gate.
- **Resident Spotlight & Edition Callout (`.resident-spotlight`, `.edition-callout`):** Translucent midnight overlays (`rgba(12, 19, 37, 0.95)`) framed in `--brass-line-strong` (`12px` / `10px` radius). The spotlight enters via `spotlight-in` (`260ms`, `10px` vertical slide + fade) with pixelated head portrait, Wittgenstein name, dialogue quote, gameplay tip, copyable commands, and `Clareira inteira` close action (also dismissible with `Escape`).

### Navigation
- **Celestial Topbar (`.topbar`):** Translucent `rgba(10, 16, 33, 0.86)` bar divided from the dome by `1px solid rgba(224, 190, 124, 0.3)`, balancing the unclipped `mix-blend-mode: lighten` emblem (`clamp(38px, 3vw, 44px)`) + `NEMETON` wordmark on the left, four interpunct-separated links (`O Mundo · Mapa ao Vivo · Moradores · Comandos`) in the center, and `Discord ↗` on the right. Below `1080px`, links drop into a full-width second row with a faint top hairline and no interpunct separators.
- **Resident Rim Selector Bar (`.resident-bar`):** Centered `role="tablist"` pill dock (`#172035`, `9px` radius, `44px` height) housing all five residents (`Eira`, `Mara`, `Borin`, `Tarin`, `Nara`) with `22×22px` pixel-crisp heads. Selecting a tab triggers the 3D camera fly-in, applies `inset 0 -2px 0 var(--brass)`, and synchronizes the archive tab below.
- **Archive & Command Book Tabs (`.archive-tabs`, `.command-tabs`):** Five-column equal grid for the Resident Archive (`2px solid var(--brass)` bottom rule on active) and horizontal wrapping tab strip for the Command Book (`8px` radius, `#1b2642` + `--brass-line-strong` active pill, full `ArrowLeft`/`ArrowRight` keyboard roving support).
- **Skip Link & Focus Ring (`.skip-link`, `:focus-visible`):** Offscreen keyboard skip link revealed top-left in Champagne Brass + Obsidian Ink on focus; universal `2px solid var(--cyan)` focus outline offset `2px`.

### Signature Components
- **Interactive 3D Sanctuary & Dynamic SVG Tethers:** Real voxel Sanctuary compiled from `LobbyBlueprint` geometry into a binary base64 mesh, encircled by three 160-segment flat-band brass armillary rings (`JAVA` radius `56.5`, `BEDROCK` radius `59.5`, `HORIZON` radius `63.5` with `X 1340 · Y 72 · Z 1460` engraved directly onto the Horizon ring texture). Each animation frame projects live 3D anchor coordinates into the `.tether-layer` SVG overlay to draw elbow leader lines (`stroke-width: 1.25`, `1.75` active) and `3.4px` anchor dots (`--brass-bright` resting, `--cyan` active) connecting floating edition badges to the moving 3D rings; during resident focus, hero overlays, ring badges, and tethers fade cleanly to `opacity: 0`.
- **Copyable Command Ledger & Toast (`.command-ledger`, `.toast`):** Full-row `<button>` items (`240px / 1fr / 74px`) displaying slash command, Brazilian Portuguese title/description, and subtle `COPIAR` cue turning `--cyan` on hover; every `[data-copy]` trigger copies via Clipboard API (with textarea fallback) and triggers the fixed bottom `Copiado: <value>` pill for `2100ms`.

## Do's and Don'ts

### Do:
- **Do** preserve the midnight cobalt-indigo enamel (`#0a1022` / `#0b1124` / `#16264d`) and Champagne Brass (`#dbbe89` / `#e0be7c`) foundation across every new surface or section.
- **Do** keep primary amber gradients (`#efc077` → `#dea356` with `#121722` ink) exclusive to high-intent primary CTAs so the visual hierarchy stays calm and unmistakable.
- **Do** use self-hosted `Wittgenstein`, `Hanken Grotesk`, and `JetBrains Mono` from `site/fonts/` with `tabular-nums` on every coordinate, version string, port, and command.
- **Do** wrap major below-the-fold consoles in `.observatory-frame` with diagonal `12×12px` Champagne Brass corner reticles.
- **Do** preserve `image-rendering: pixelated` (2D) and `NearestFilter` (WebGL2) on all NPC portraits and sprites, and use minimalist inline SVGs for icons.
- **Do** enforce `2px solid var(--cyan)` `:focus-visible` rings, keyboard navigation (`Escape` to exit 3D inspection, arrow keys on command tabs), WebGL fallback messaging, and `@media (prefers-reduced-motion: reduce)` handling.
- **Do** display only real, verified server facts (`0$ pay-to-win`, `12 vagas`, `nemeton.olua.me`, `b.nemeton.olua.me:59460`, and public Sanctuary spawn `X 1340 · Y 72 · Z 1460`) in natural Brazilian Portuguese.

### Don't:
- **Don't** invent fake live telemetry—never fabricate online player counts, ping readouts, fake store tiers, or dynamic status dots not backed by a real endpoint.
- **Don't** expose internal VPS topology, server credentials, or any private survival coordinates outside the public Sanctuary spawn (`X 1340 · Y 72 · Z 1460`).
- **Don't** add small uppercase eyebrow kickers above section headlines, generic Minecraft bento card grids, or rankup/crate server clichés.
- **Don't** introduce emoji/glyph icons, external Google Fonts links, system serif display fallbacks as primary faces, or neobrutalist hard-offset shadows.
- **Don't** break the `64M` read-only static Nginx constraint by adding runtime backend dependencies or unbundled external CDNs.
