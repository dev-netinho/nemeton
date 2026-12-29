---
name: Nemeton
description: Interactive 3D voxel sanctuary and Minecraft Vanilla+ Overworld Deepslate, Emerald & Torch Craft gateway for Java, Bedrock, and Horizon.
colors:
  emerald: "#4ade80"
  emerald-bright: "#7af0a3"
  emerald-cta-top: "#52df80"
  emerald-cta-deep: "#2eb85c"
  emerald-bevel: "#165e2e"
  emerald-ink: "#07170d"
  torch-amber: "#f5b349"
  torch-bright: "#ffd07a"
  diamond-cyan: "#52e5ff"
  copper-forge: "#f09b4b"
  amethyst-crystal: "#a872ff"
  overworld-grass: "#559b41"
  spruce-timber: "#7a5536"
  clan-crimson: "#d44e48"
  bedrock-abyss: "#080c0a"
  deepslate-deep: "#0b100e"
  glade-recess: "#101713"
  glade-shadow: "#121c17"
  glade-zenith: "#1a2d24"
  surface-dock: "#161e1a"
  surface-dock-row: "#1d2722"
  surface-bar: "#17201b"
  surface-control: "#202a24"
  surface-active: "#23382c"
  surface-panel: "rgba(17, 25, 21, 0.94)"
  stone-border: "rgba(168, 194, 177, 0.22)"
  stone-border-strong: "rgba(168, 194, 177, 0.42)"
  emerald-line: "rgba(74, 222, 128, 0.34)"
  emerald-line-strong: "rgba(74, 222, 128, 0.68)"
  ink-primary: "#f0f6f2"
  ink-secondary: "#b0bfb5"
  ink-muted: "#839589"
typography:
  display:
    fontFamily: "Silkscreen, Chakra Petch, monospace"
    fontSize: "clamp(1.7rem, 2.55vw, 2.55rem)"
    fontWeight: 700
    lineHeight: 1.08
    letterSpacing: "-0.02em"
  headline:
    fontFamily: "Chakra Petch, Hanken Grotesk, sans-serif"
    fontSize: "clamp(1.9rem, 2.6vw, 2.45rem)"
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: "0em"
  title:
    fontFamily: "Silkscreen, Chakra Petch, monospace"
    fontSize: "clamp(1.15rem, 1.48vw, 1.45rem)"
    fontWeight: 700
    lineHeight: 1.25
    letterSpacing: "0em"
  wordmark:
    fontFamily: "Silkscreen, Chakra Petch, monospace"
    fontSize: "19px"
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: "0.06em"
  cta-label:
    fontFamily: "Chakra Petch, Hanken Grotesk, sans-serif"
    fontSize: "15px"
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: "0.03em"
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
    letterSpacing: "0.01em"
  mono-code:
    fontFamily: "JetBrains Mono, ui-monospace, monospace"
    fontSize: "13.5px"
    fontWeight: 600
    lineHeight: 1.35
    letterSpacing: "0em"
    fontFeature: "tnum"
  mono-label:
    fontFamily: "JetBrains Mono, ui-monospace, monospace"
    fontSize: "12px"
    fontWeight: 700
    lineHeight: 1.25
    letterSpacing: "0.07em"
    fontFeature: "tnum"
rounded:
  xs: "3px"
  sm: "4px"
  md: "5px"
  lg: "6px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "16px"
  lg: "24px"
  xl: "32px"
  2xl: "44px"
  3xl: "72px"
  container-max: "1144px"
components:
  button-primary:
    backgroundColor: "{colors.emerald-cta-top}"
    textColor: "{colors.emerald-ink}"
    typography: "{typography.cta-label}"
    rounded: "{rounded.md}"
    padding: "0 20px"
    height: "44px"
  button-secondary:
    backgroundColor: "{colors.surface-control}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.label}"
    rounded: "{rounded.md}"
    padding: "0 20px"
    height: "44px"
  button-copy:
    backgroundColor: "{colors.surface-control}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.mono-label}"
    rounded: "{rounded.sm}"
    padding: "0 12px"
    height: "30px"
  button-copy-hover:
    backgroundColor: "{colors.surface-active}"
    textColor: "{colors.emerald-bright}"
  button-camera-zoom:
    backgroundColor: "{colors.surface-dock}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.mono-code}"
    rounded: "{rounded.md}"
    width: "36px"
    height: "36px"
  button-camera-reset:
    backgroundColor: "{colors.surface-dock}"
    textColor: "{colors.ink-secondary}"
    typography: "{typography.label}"
    rounded: "{rounded.md}"
    padding: "0 13px"
    height: "36px"
  chip-ring-badge:
    backgroundColor: "{colors.surface-panel}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.label}"
    rounded: "{rounded.sm}"
    padding: "0 12px"
    height: "34px"
  chip-ring-badge-active:
    backgroundColor: "{colors.surface-active}"
    textColor: "{colors.emerald-bright}"
  chip-command:
    backgroundColor: "{colors.surface-bar}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.mono-code}"
    rounded: "{rounded.md}"
    padding: "0 14px"
    height: "38px"
  chip-meta:
    backgroundColor: "{colors.surface-dock}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.mono-label}"
    rounded: "{rounded.sm}"
    padding: "0 11px"
    height: "30px"
  card-connect-dock:
    backgroundColor: "{colors.surface-dock}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.lg}"
    padding: "12px"
  card-craft-frame:
    backgroundColor: "{colors.surface-dock}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.lg}"
    padding: "30px 36px"
  nav-topbar:
    backgroundColor: "{colors.deepslate-deep}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.label}"
    height: "58px"
    padding: "0 7%"
  selector-resident-bar:
    backgroundColor: "{colors.surface-bar}"
    textColor: "{colors.ink-secondary}"
    rounded: "{rounded.lg}"
    padding: "4px"
    height: "46px"
  selector-resident-pill-active:
    backgroundColor: "{colors.surface-active}"
    textColor: "{colors.emerald-bright}"
    rounded: "{rounded.sm}"
    padding: "4px 10px"
  toast-feedback:
    backgroundColor: "{colors.surface-panel}"
    textColor: "{colors.emerald-bright}"
    typography: "{typography.mono-label}"
    rounded: "{rounded.md}"
    padding: "10px 18px"
---

# Design System: Nemeton

## Overview

**Creative North Star: "The Deepslate Clearing"**

Nemeton's public gateway is crafted as an unmistakable **Minecraft Vanilla+ Overworld Deepslate, Emerald & Torch Craft** showcase surrounding a living 3D voxel diorama of the real in-game Sanctuary (`X 1340 · Y 72 · Z 1460`). Deep forest-tinted deepslate surfaces (`#0b100e` to `#161e1a`), chiseled stone borders, and tactile beveled buttons frame a procedurally textured 16×16 pixel-art voxel world complete with blocky drifting clouds, an amethyst crystal heart, and a rotating 4-sided square Minecraft Beacon beam piercing the sacred giant tree and continuing down the page as a bilateral Sanctuary vs. Clans spine.

Each supported edition is encoded in its own canonical Minecraft material—**Emerald** for Java, **Diamond Cyan** for Bedrock, and **Forge Copper** for Horizon (*Rust Edition*)—carried seamlessly across the three beveled 3D stone-brick edition rings, dynamic camera-facing SVG tether lines, orbital badges, and cross-play rail headers. Warm **Torch Amber** illuminates cottage hearths, spawn coordinates, and `02 CLÃS` risk telemetry while beveled Minecraft Emerald fills highlight primary destination CTAs (`Abrir Mapa ao Vivo`, `Abrir Mapa em Tempo Real`, `Entrar no Discord`). Interaction honors frictionless exploration: the 3D canvas strictly disables mouse-wheel zoom hijacking (`OrbitControls.enableZoom = false` with `touch-action: pan-y`) in favor of explicit `−`, `+`, and `Centralizar 3D` controls, and the system deliberately rejects storybook fantasy serifs, generic Minecraft server bento grids, rankup store clichés, and fabricated live player-count telemetry.

**Key Characteristics:**
- Nocturnal Overworld deepslate and forest-slate surfaces (`#0b100e`–`#161e1a`) overlaid with subtle `48px` craft grids and `2px` chiseled stone borders.
- Real 16×16 procedural pixel-art voxel block atlas (`33` tiles rendered with `NearestFilter`, zero mipmaps, directional face shading, and 4-level ambient occlusion).
- Beveled Minecraft Emerald gradients (`#52df80` → `#2eb85c` with `#165e2e` lower lip) rationed exclusively to primary destination CTAs.
- Material-coded cross-play identity uniting 3D stone-brick edition rings, dynamic camera-facing rim tethers, badges, and rail headers (Emerald/Java, Diamond/Bedrock, Copper/Horizon).
- Self-hosted four-font pairing (`Silkscreen` pixel landmarks, `Chakra Petch` geometric UI display, `Hanken Grotesk` body copy, `JetBrains Mono` tabular telemetry) with crisp `image-rendering: pixelated` sprites.
- Zero scroll hijacking (`OrbitControls.enableZoom = false`) paired with explicit `−` / `+` / `Centralizar 3D` camera buttons and verified community facts (`0$ pay-to-win`, `12 vagas`, `X 1340 · Y 72 · Z 1460`).

## Colors

An Overworld Deepslate and spruce-forest surface system grounded in low-chroma green-charcoal neutrals, energized by beveled Minecraft Emerald actions, warmed by Torch Amber hearths, and color-coded across cross-play ore materials and the central square Beacon.

### Primary
- **Minecraft Emerald** (`#4ade80`): Primary brand accent used for active underlines, `01 SANTUÁRIO` numerals, diagonal Craft Reticle corner brackets, Java edition identity, caret tint, scrollbar thumb, and hovered interactive borders.
- **Illuminated Emerald** (`#7af0a3`): Highlighted emerald state for hovered navigation links, active resident/archive titles, copyable command code, inline code chips, active Java tethers, and copy-confirmation toast text.
- **Emerald Button Crest & Base** (`#52df80` → `#2eb85c`): Top-to-bottom beveled linear gradient powering primary destination CTAs (`Abrir Mapa ao Vivo`, `Abrir Mapa em Tempo Real`, `Entrar no Discord`), paired with a crisp top highlight (`rgba(255, 255, 255, 0.34)`), `1px` mint rim (`rgba(167, 243, 208, 0.4)`), and `filter: brightness(1.07)` lift on hover.
- **Deep Emerald Bevel** (`#165e2e`): Tactile `3px` solid lower lip beneath primary emerald buttons that compresses to `1px` on press (`translateY(2px)`).

### Secondary
- **Torch Amber** (`#f5b349`): Warm Overworld flame accent reserved for `02 CLÃS` chamber numerals, cottage window/lantern point lights (`0xffb44c`, intensity `220`, distance `40`), floating pixel spores (`0xffca64`), and Mara's trade halo.
- **Lantern Flame** (`#ffd07a`): Bright torch highlight used for the monospace spawn coordinate badge (`X 1340 · Y 72 · Z 1460`), active Horizon tethers, and hovered Horizon edition badges.
- **Diamond Cyan** (`#52e5ff`): High-clarity mineral accent reserved for Bedrock edition rings (`#38c3e0` / `#7cf0ff` trim), Bedrock badges/tethers/rail headings, global `2px` `:focus-visible` keyboard rings, 3D inspect button hover rims, the middle transition of the square Beacon shader (`vec3(0.32, 0.88, 1.0)`), the Sanctuary crystal pool light (`0x52e5ff`, intensity `125`), and Tarin's explorer halo.
- **Forge Copper** (`#f09b4b`): Warm metallic accent encoding Horizon (*Rust Edition*) across the outer front-anchored 3D stone-copper ring (`#d9823b` / `#f8b468` trim, `#3a2d24` timber-slate stone), its orbital badge, SVG tether, and cross-play rail header.
- **Amethyst Crystal** (`#a872ff`): Upper Beacon energy blending in the GLSL beam shader (`vec3(0.66, 0.44, 1.0)` over `smoothstep(58.0, 96.0, vWorldY)`), powering the flat-shaded rotating crystal heart (`0xc07dff`, emissive `0x8a3dff`, additive halo `0x9b5eff`, point light `0xa864ff` at intensity `440`), the bilateral spine's lower emerald-to-cyan-to-amethyst fade, and Nara's Nemeton+ artisan halo.

### Tertiary
- **Overworld Grass** (`#559b41`): Core canopy and grass-top anchor of the 33-tile procedural 16×16 voxel block atlas (paired with moss `#518b3c`, oak/dark-oak/azalea/flowering/spruce leaves, and Eira's guide halo `#6ed97e`).
- **Spruce Timber** (`#7a5536`): Cottage plank, timber roof, and dark-oak bark anchor (`#4e3523` bark, `#644127` roof timber) grounding the Sanctuary architecture.
- **Bastion Wool Crimson** (`#d44e48`): Clan banner wool tile inside the voxel atlas, paired with the square chunk-compass north arrow (`#ef4444`) and Borin's clan-master halo (`#e86e68`).

### Neutral
- **Bedrock Abyss** (`#080c0a`): Deepest dark neutral reserved exclusively for the site footer ground.
- **Deepslate Deep** (`#0b100e`): Root document background, `<meta name="theme-color">`, scrollbar track base (`#0a0f0d`), and below-the-fold canvas.
- **Recessed Slot Slate** (`#101713`): Deep inset well fill for cross-play address copy boxes, archive/command tab strips, and the chunk-grid compass interior.
- **Glade Canopy Shadow** (`#121c17`): Low-elevation forest-slate step uniting hero dome falloff (`#101915`) and section vertical gradients (`#101814` / `#101a14`).
- **Glade Dome Glow** (`#1a2d24`): Radial zenith backlight illuminating the center of the hero stage behind the 3D voxel Sanctuary.
- **Deepslate Dock** (`#161e1a`): Elevated primary console surface for the Hero Connect Dock, WebGL fallback panel, camera control chips, and top stop of Craft Reticle Frames (`#161f1a` → `#111814`).
- **Recessed Stone Row** (`#1d2722`): Inset row fill inside the connect dock (with `inset 0 2px 4px rgba(0, 0, 0, 0.28)` slot depth) and spotlight command buttons (`#1d2822`).
- **Hotbar Slate** (`#17201b`): Resting enclosure surface for the 5-resident bottom hotbar and inline command chips (`#17211c`).
- **Crafted Stone Button** (`#202a24`): Neutral tactile stone fill for secondary actions (Discord header button `#202a24`, secondary buttons `#1b2520`, copy buttons `#243129`, spotlight close `#233028`).
- **Active Emerald Slate** (`#23382c`): Tinted active surface for the selected resident hotbar slot, hovered/active command and archive tabs (`#1e3126` / `#1b2821`), and hovered edition badges (`#203027`).
- **Translucent Glade Panel** (`rgba(17, 25, 21, 0.94)`): High-opacity dark slate overlay for the Resident Spotlight (`rgba(16, 23, 19, 0.96)`), Edition Callout (`0.97`), Copy Toast (`rgba(15, 22, 18, 0.97)`), and Topbar (`rgba(11, 16, 14, 0.88)`).
- **Subtle Stone Seam** (`rgba(168, 194, 177, 0.22)`): Quiet `1px` internal seams on connect rows, cross-play rail cells, and command ledger rows (`0.12` alpha).
- **Chiseled Stone Border** (`rgba(168, 194, 177, 0.42)`): Crisp `2px` structural block outlines on docks, Craft Reticle Frames, hotbar, edition badges, and camera controls.
- **Emerald Trim** (`rgba(74, 222, 128, 0.34)`): Resting accent border on spotlight avatars, WebGL fallback, and spotlight command buttons.
- **Active Emerald Border** (`rgba(74, 222, 128, 0.68)`): Active state outline for the Resident Spotlight, Edition Callout, Copy Toast, selected hotbar/command tabs, and 3D inspect buttons.
- **Deep Moss Ink** (`#07170d`): High-contrast dark ink reserved strictly for beveled emerald CTA buttons and the keyboard skip link.
- **Birch Chalk** (`#f0f6f2`): Primary crisp off-white ink for headlines, server addresses, active labels, and hero display text (`#f2fbf4`).
- **Sage Mist** (`#b0bfb5`): Running Brazilian Portuguese prose, subtitles, and secondary descriptions.
- **Lichen Slate** (`#839589`): Low-emphasis metadata, footer links, sub-roles, and resting `COPIAR` cues.

### WebGL2 / Three.js Material & Lighting System
The Three.js WebGL2 renderer runs with `ACESFilmicToneMapping` (`toneMappingExposure: 1.12`), `SRGBColorSpace`, a `32°` perspective camera parked at `(0, 94, 248)` targeting `(0, 30, 0)`, and a `RoomEnvironment` PMREM reflection map (`envMapIntensity: 0.35` on the three 64-segment stone-brick edition rings: `roughness: 0.56`, `metalness: 0.28`, `emissiveIntensity: 0.28` resting / `0.92` highlighted; radii `56.5` Java Emerald, `59.5` Bedrock Diamond, `63.5` Horizon Copper). Illumination pairs a glade `HemisphereLight` (`0xcbe8db` / `0x16211c`, `1.38`), moon key (`0xf6fff9`, `1.82`), warm torch fill (`0xffdca3`, `1.25`), emerald-cyan back rim (`0x88e6d2`, `0.78`), amethyst heart point light (`0xa864ff`, intensity `440`, distance `74`), cyan pool point light (`0x52e5ff`, intensity `125`, distance `36`), and six cottage hearth lights (`0xffb44c`, intensity `220`, distance `40`).

The voxel Sanctuary compiles from binary base64 geometry onto an `8×8` (`128×128px`) **16×16 procedural pixel-art block atlas** (`33` deterministic tiles from Grass, Dirt, Moss, Stone Bricks, Deepslate, Bark, Spruce Planks, 5 Leaf variants, Plaster, Slate Roof, Lanterns, Windows, Crystals, Water, 5 Wools, Flora, Iron, and Soul Lantern; `NearestFilter` mag/min, `generateMipmaps = false`) across four buckets: opaque blocks (`roughness: 0.92`, `metalness: 0.02`, directional face shading `0.62–1.04`, per-block jitter `0.95–1.05`, 4-step vertex AO `[1.0, 0.82, 0.64, 0.48]`), tone-mapping-exempt warm lanterns/windows, tone-mapping-exempt crystal/arcane accents, and translucent water (`opacity: 0.8`, `roughness: 0.22`, `metalness: 0.1`). Above the sacred tree, a **4-sided square Minecraft Beacon** (nested `1.75` normal and `3.0` additive counter-rotating shafts, height `224`) rises with stepped emerald→diamond→amethyst pixel bands alongside six translucent blocky `BoxGeometry` clouds (`#c5dfd1`, `0.085` opacity) and `520` hard-edged square pixel spores.

### Named Rules
**The Emerald Action Rule.** Beveled Minecraft Emerald gradients (`#52df80` → `#2eb85c` with `#165e2e` lower lip and `#07170d` ink) belong strictly to high-intent destination CTAs (`Abrir Mapa ao Vivo`, `Abrir Mapa em Tempo Real`, `Entrar no Discord`)—never paint passive badges, navigation chrome, or container surfaces in solid emerald.

**The Material Edition Rule.** Every cross-play edition carries its own canonical Minecraft ore accent consistently across 3D rings, orbital badges, SVG tethers, and cross-play rail headers: Emerald (`#4ade80`) for Java, Diamond Cyan (`#52e5ff`) for Bedrock, and Forge Copper (`#f09b4b`) for Horizon.

**The Beacon & Torch Contrast Rule.** Reserve Torch Amber (`#f5b349` / `#ffd07a`) for warm cottage hearth lighting, spawn telemetry, and `02 CLÃS` risk markers, and keep Diamond-to-Amethyst (`#52e5ff` → `#a872ff`) Beacon energy focused along the central square shaft, crystal heart, bilateral spine, and `:focus-visible` outlines.

## Typography

**Pixel Landmark Font:** `Silkscreen` (self-hosted WOFF2 `400`, `700`, `latin` & `latin-ext`; fallback `"Chakra Petch", monospace`)
**UI Display Font:** `Chakra Petch` (self-hosted WOFF2 `600`, `700`, `latin` & `latin-ext`; fallback `"Hanken Grotesk", sans-serif`)
**Body Font:** `Hanken Grotesk` (self-hosted variable WOFF2 `400–700`, `latin` & `latin-ext`; fallback `system-ui, -apple-system, sans-serif`)
**Label/Mono Font:** `JetBrains Mono` (self-hosted variable WOFF2 `400–600`, `latin` & `latin-ext`; fallback `ui-monospace, monospace`)

**Character:** Crisp bitmap-inspired pixel landmarks (`Silkscreen`) signal Minecraft craft immediately at top-level focal points without taxing reading stamina, supported by angular geometric tech display headers (`Chakra Petch`), effortless neo-grotesque Brazilian Portuguese prose (`Hanken Grotesk`), and tabular monospace telemetry (`JetBrains Mono`). All four families ship locally from `site/fonts/*.woff2` with `font-display: swap` and zero external font CDN calls.

### Hierarchy
- **Display** (`Silkscreen`, `700`, `clamp(1.7rem, 2.55vw, 2.55rem)`, line-height `1.08`, tracking `-0.02em`, uppercase): Hero title (`ENTRE NA CLAREIRA`) in crisp Birch Chalk (`#f2fbf4`) with `3px` pixel drop shadow (`#08120c`) and subtle emerald bloom; stays single-line above `1080px` and wraps cleanly to `clamp(1.5rem, 6.4vw, 2.05rem)` on mobile.
- **Headline** (`Chakra Petch`, `700`, `clamp(1.9rem, 2.6vw, 2.45rem)`, line-height `1.2`): Major section headers (`Mapa ao Vivo da Clareira`, `Os Moradores da Clareira`, `Livro de Comandos`, `A Clareira Espera no Portão`) and resident detail headings (`1.85rem` in Illuminated Emerald; `20px` in 3D Spotlight).
- **Title** (`Silkscreen`, `700`, `clamp(1.15rem, 1.48vw, 1.45rem)`, line-height `1.25`): Bilateral chamber landmarks (`01 SANTUÁRIO`, `02 CLÃS`) paired with `Hanken Grotesk` subtitles (`· Caminho da Paz` / `· Caminho do Risco`), plus compact `12px–12.5px` edition titles on orbital ring badges and cross-play rail headers.
- **Wordmark** (`Silkscreen`, `700`, `19px`, tracking `0.06em`): Topbar `NEMETON` pixel wordmark with crisp `2px` vertical shadow beside the emerald-tinted emblem.
- **CTA Label** (`Chakra Petch`, `700`, `15px–16px`, tracking `0.03em`): Primary beveled emerald buttons (`Abrir Mapa ao Vivo`, `Abrir Mapa em Tempo Real`, `Entrar no Discord`) set in Deep Moss Ink.
- **Body** (`Hanken Grotesk`, `400`, `1rem`, line-height `1.62–1.65`): Primary reading paragraphs, chamber leads (`max-width: 54ch`), closing descriptions (`max-width: 58ch`), resident quotes (`1.06rem`, `max-width: 66ch`), and section intros (`max-width: 68ch`).
- **Compact Body** (`Hanken Grotesk`, `400`, `0.9rem–0.94rem`, line-height `1.48–1.5`): Hero subtitle (`clamp(0.9rem, 1.08vw, 1.04rem)`), chamber fact lists, cross-play authentication notes, and spotlight dialogue tips (`12.5px–13.5px`).
- **Label** (`Hanken Grotesk`, `600–700`, `12.5px–14.5px`, line-height `1.2`): Topbar navigation links (`14.5px`), crafted stone buttons, command category tabs (`13.5px`), resident hotbar slots (`13px`), and orbital ring version strings (`13px`, `tabular-nums`).
- **Monospace Code** (`JetBrains Mono`, `600`, `13px–13.5px`, `tabular-nums`): Copyable server addresses (`nemeton.olua.me`, `b.nemeton.olua.me:59460`), command ledger entries (`13.5px`), inline command chips (`13px`), inline `<code>` pills (`0.88em`), and `17px` bold `−` / `+` camera zoom glyphs.
- **Monospace Label** (`JetBrains Mono`, `600–700`, `11px–12.5px`, tracking `0.06em–0.12em`, `tabular-nums`): Chamber numerals (`01`, `02`), dock edition headers, coordinate spec chips (`SPAWN · X 1340 · Y 72 · Z 1460`), uppercase `COPIAR` indicators, toast notifications, and `24px` engraved 3D edition ring plaques.

### Named Rules
**The Pixel Landmark Rule.** `Silkscreen` belongs strictly to short, unmistakable landmarks—the `NEMETON` wordmark, hero display headline, bilateral chamber headers, and edition labels—while `Chakra Petch` anchors longer section headlines and emerald CTA buttons; never set running body paragraphs or server addresses in pixel type.

**The Tabular Telemetry Rule.** Every coordinate, version range, port number, and copyable slash command enforces `font-variant-numeric: tabular-nums` in self-hosted `JetBrains Mono` so technical readouts align cleanly across Java, Bedrock, and Horizon.

## Layout

Desktop (`> 1080px`) opens inside a panoramic Overworld glade stage (`height: clamp(620px, 49.5vw, 760px)`) backed by a masked `48px × 48px` subtle craft grid (`rgba(128, 178, 148, 0.055)`). A fixed-height `58px` dark deepslate topbar spans the upper rim (`padding: 0 7%`). Beneath it, the full-bleed WebGL2 Sanctuary canvas occupies center stage while the hero copy anchors top-left (`left: 7%`, `top: 18%`, `width: 35%`), the Hero Connect Dock anchors top-right (`right: 7%`, `top: 17.5%`, `width: min(356px, 26.5vw)`), three material-coded edition ring badges float at `left: 11% / top: 49%` (Java), `right: 9.5% / top: 52%` (Bedrock), and `left: 8.5% / top: 83%` (Horizon) tethered dynamically to camera-facing 3D ring rims, and the 3D Camera Controls (`−`, `+`, `Arraste para girar 3D`) anchor bottom-right (`right: 7%`, `top: 84%`). The 5-resident Minecraft-hotbar dock (`width: min(56%, 780px)`, `min-width: 660px`, `height: 46px`) straddles the lower threshold (`bottom: -23px`) over a full-bleed `2px` seam, physically bridging the 3D diorama into the World Spine.

Below the hero, content aligns to a single fluid container (`width: min(1144px, 86vw)`):
- **World Spine (`#mundo`)**: `padding: 44px 0 92px`, dividing a 2-column bilateral grid (`gap: 88px`, `padding: 0 18px`) across a centered `44px × 540px` three-layer emerald→cyan→amethyst Beacon spine, followed `60px` below by a 3-column Cross-Play Rail (`repeat(3, minmax(0, 1fr))` with `22px 24px` cells).
- **Map Section (`#mapa`)**: `padding: 36px 0 84px`, housing a 3-track asymmetric band (`164px minmax(0, 1fr) 280px`, `gap: 32px`, `padding: 30px 36px`) pairing a square chunk-grid compass with copy, spec chips, and stacked CTAs.
- **Resident Archive (`#moradores`) & Command Book (`#comandos`)**: `padding: 72px 0` rhythm, featuring a 5-column equal tab bar over a `112px / 1fr` portrait-and-lore panel (`padding: 32px 36px`) and a tabbed ledger of `240px / 1fr / 74px` copyable rows (`padding: 16px 22px`).
- **Closing Gate & Footer**: Horizontal flex CTA frame (`padding: 36px 40px`, `gap: 32px`) resting above a compact `24px`-padded Bedrock Abyss footer.

At the responsive breakpoint (`@media (max-width: 1080px)`), the hero stage stacks cleanly into a vertical flex flow (`topbar` with wrapped full-width nav links → `hero-copy` → `235px`-tall WebGL viewport → full-width `connect-dock` → wrapped `ring-badges` → wrapped `resident-bar` → `resident-spotlight` → centered `camera-controls`). Desktop-only background grid, SVG tethers, and vertical section spine hide cleanly, the main container switches to `calc(100% - 36px)`, bilateral risk copy flips to left alignment, and multi-column consoles collapse to single-column stacks with full-width buttons.

### Named Rules
**The Bilateral Spine Rule.** Above `1080px`, the World Spine balances `01 SANTUÁRIO · Caminho da Paz` (left-aligned, emerald index) directly across the `44px` vertical Beacon from `02 CLÃS · Caminho do Risco` (right-aligned, torch-amber index) with an `88px` central channel; below `1080px`, collapse both to left-aligned vertical flow.

## Elevation & Depth

Nemeton expresses depth through **beveled block-craft layering over a live 3D Overworld viewport**. Deepslate tonal steps (`#080c0a` → `#0b100e` → `#101713` → `#161e1a` → `#1d2722` → `#202a24`) establish calm ground-to-console separation, while interactive controls adopt classic Minecraft tactile craft: `2px` chiseled stone outlines, a subtle `1px` top-edge catchlight (`rgba(255, 255, 255, 0.08)`), recessed inset shadows on copyable slots, and crisp `2–3px` bottom bevel lips that depress physically on click.

Spatial interaction is engineered to feel deliberate and never fight browser navigation. `OrbitControls` run with smooth damping (`dampingFactor: 0.06`, polar bounds `0.25` to `0.46π`, `enableZoom: false`, `enablePan: false`, `autoRotate: false`) from default vantage `(0, 94, 248)` → `(0, 30, 0)`, accented by a subtle horizontal breathing sway (`sin(elapsed * 0.26) * 0.12` rad) that pauses immediately when the user drags or when `prefers-reduced-motion: reduce` is active. Explicit zoom buttons step camera radius smoothly by `0.84×` (zoom in) and `1.18×` (zoom out) within `[135, 305]` distance bounds using frame-rate-independent exponential interpolation (`1 - exp(-dt * 4.8)`). Selecting a resident parts the three stone-brick edition rings outward (`scale: 1.0 → 1.32`, `opacity: 0.96 → 0.06`), fades hero copy, connect dock, edition badges, SVG tethers, and zoom buttons to `opacity: 0`, and flies directly to that resident's cottage porch while their voxel avatar turns toward the camera. Hovering an edition triggers a `±0.42 rad/s` ballistic impulse, boosts spin to `2.5×`, and brightens emissive stone trim from `0.28` to `0.92`. All CSS transitions share `cubic-bezier(0.16, 1, 0.3, 1)`, and `@media (prefers-reduced-motion: reduce)` stops camera sway, disables smooth scrolling/reveals, and collapses CSS timings to `0.01ms`.

### Shadow Vocabulary
- **Emerald Button Bevel** (`box-shadow: inset 0 2px 0 rgba(255, 255, 255, 0.34), 0 3px 0 #165e2e`): Tactile raised emerald lip on primary CTAs (compresses to `0 1px 0 #165e2e` on active press).
- **Stone Control Bevel** (`box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.08), 0 3px 0 #0a0f0d`): Crisp block depth on crafted stone buttons, edition ring badges, and 3D camera controls.
- **Recessed Slot Inset** (`box-shadow: inset 0 2px 4px rgba(0, 0, 0, 0.28)`): Carves server address rows subtly inside the Hero Connect Dock.
- **Connect Dock Elevation** (`box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.08), 0 14px 36px rgba(0, 0, 0, 0.56)`): Grounds the floating address dock above the WebGL2 Sanctuary.
- **Craft Frame Ambient** (`box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.07), 0 14px 36px rgba(0, 0, 0, 0.45)`): Lifts primary below-the-fold consoles cleanly off the `#0b100e` canvas.
- **Hotbar Suspension** (`box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.08), 0 10px 26px rgba(0, 0, 0, 0.65)`): Anchors the overlapping 5-resident hotbar along the lower rim of the hero stage.
- **Spotlight Overlay Deep** (`box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.08), 0 18px 44px rgba(0, 0, 0, 0.72)`): Separates the active resident inspection card from the zoomed-in voxel diorama.
- **Toast & Callout Float** (`box-shadow: 0 12px 30px rgba(0, 0, 0, 0.65)`): Elevates transient clipboard notifications and edition callouts above scrolling content.
- **Active Emerald Slot Lip** (`box-shadow: inset 0 -2px 0 #4ade80`): Marks the focused resident in the hotbar without shifting vertical layout height.

### Named Rules
**The Zero Scroll Hijack Rule.** `OrbitControls.enableZoom` and `enablePan` stay strictly `false` and the 3D viewport enforces `touch-action: pan-y` so mouse-wheel and touch page scrolling are never hijacked; 3D zooming is opt-in exclusively via the explicit `−` / `+` buttons (`[135, 305]` distance bounds) paired with the `Arraste para girar 3D` / `Centralizar 3D` reset trigger.

**The Block Bevel Rule.** Build tactile depth from Deepslate tonal steps (`#080c0a` → `#161e1a` → `#202a24`), `2px` chiseled stone borders, subtle `1px` top-edge highlights (`rgba(255, 255, 255, 0.08)`), and crisp `2–3px` bottom lips (`#0a0f0d` / `#165e2e`)—never apply frosted-glass blur over WebGL canvases or soft rounded pills.

## Shapes

Form language is derived directly from Minecraft's block craft: tight square-leaning chamfers, `2px` chiseled borders, pixel-crisp sprite edges, and geometric chunk grids with zero soft pill capsules anywhere in the interface.

- **Tight Chamfer Radius Ramp:** Pixel avatars and scrollbar thumbs (`3px`), compact rows, copy triggers, ring badges, meta/spec chips, hotbar slots, command tabs, and inline `<code>` tags (`4px`), primary/secondary buttons, camera zoom/orbit buttons, inline command chips, portrait frames, edition callouts, and feedback toasts (`5px`), and major docks, hotbar container, spotlight overlay, and Craft Reticle Frames (`6px`). Zero `999px` pill radii or circular emblem masks appear anywhere in the system.
- **Craft Reticle Corner Brackets:** Every below-the-fold Craft Reticle Frame pairs its `6px` radius and `2px` Chiseled Stone Border with diagonal `10×10px` Minecraft Emerald corner L-brackets (`2px solid #4ade80` at top-left and bottom-right) plus a faint zenith emerald glaze (`rgba(74, 222, 128, 0.06)`).
- **Pixel & Chunk Geometry:** Brand crests (`38×38px` topbar, `24×24px` footer) sit unclipped with `mix-blend-mode: lighten` and an emerald hue-shift filter (`hue-rotate(84deg) saturate(1.25) brightness(1.06) contrast(1.28)`) so the crest integrates into the Overworld palette. Dynamic 3D ring tether tips render as `7×7px` pixel squares (`<rect>`), the live-map visual is a square `4×4` chunk grid (`rx="4"`) with dashed emerald safe-zone bounds and cyan spawn marker, all icons are minimalist stroke SVGs (`1.3–1.6px` stroke) with zero emoji glyphs, and all 2D portraits and 3D block textures enforce crisp nearest-neighbor pixel edges (`image-rendering: pixelated` and `THREE.NearestFilter`).

### Named Rules
**The Crisp Voxel Craft Rule.** Constrain all UI corners to tight block-craft chamfers (`3px–6px` max—zero `999px` pill capsules), enforce `image-rendering: pixelated` in 2D and `NearestFilter` without mipmaps on the 16×16 3D block atlas, and frame major below-the-fold consoles with diagonal `10×10px` Minecraft Emerald corner L-brackets.

## Components

Every component behaves like a chiseled Minecraft craft control: calm deepslate at rest, brightening along its emerald or material-coded rim on hover, giving unmistakable tactile feedback on press, and confirming every clipboard copy via the fixed bottom toast.

### Buttons
- **Shape:** Tightly chamfered craft rectangles (`5px` standard buttons and camera controls; `4px` on compact copy and spotlight close actions).
- **Primary Emerald CTA:** Vertical beveled emerald gradient (`#52df80` → `#2eb85c`) with `3px` Deep Emerald Bevel (`#165e2e`), Deep Moss Ink (`#07170d`), `Chakra Petch` `700`, `44px` height (`42px` in the connect dock), `0 20px` padding, inline `14px` arrow SVG. Hover applies `filter: brightness(1.07)` and `translateY(-1px)`; active press depresses `translateY(2px)` into a `1px` bevel.
- **Crafted Stone Secondary Button:** `#1b2520` fill (`#202a24` on topbar Discord button), `2px` Chiseled Stone Border, `3px` `#0a0f0d` bevel lip, Birch Chalk text, `44px` (`36px` in topbar and 3D inspect) height. Hover illuminates border to Minecraft Emerald (`--diamond` on 3D inspect) with `-1px` lift.
- **Copy Action Button:** `#243129` fill with `1px` Chiseled Stone Border and `2px` `#0d130f` lip, `30px` height, `0 12px` padding, `JetBrains Mono` `11px` bold uppercase `COPIAR`. Hover shifts to `#2b3c32` with Minecraft Emerald border and Illuminated Emerald text; active press nudges `translateY(1px)`.
- **3D Camera Zoom & Orbit Controls:** Bottom-right button cluster enforcing the Zero Scroll Hijack Rule: `−` and `+` square `36×36px` buttons (`JetBrains Mono 17px`, `5px` radius, `2px` stone border, `3px` drop lip; fade out during resident inspection) beside the `36px`-tall orbit/reset button (`Arraste para girar 3D` at rest → `Centralizar 3D` after drag/zoom → `Voltar à Clareira` during resident focus) featuring a square block-crosshair icon.

### Chips
- **Material Edition Ring Badges:** `4px`-radius stone plates (`rgba(20, 28, 24, 0.94)`, `34px` height, `0 12px` padding, `2px` material-colored border) combining bold `Silkscreen` edition names (`JAVA` Emerald, `BEDROCK` Diamond Cyan, `HORIZON` Forge Copper) with tabular version strings. Hover/focus triggers a `-1px` lift, pulses the matching 3D ring, illuminates its material-colored SVG tether, highlights the paired connect row, and click opens the `4500ms` Edition Callout while copying the address.
- **Factual Meta & Observatory Spec Chips:** `4px`-radius read-only telemetry blocks (`28px–30px` height, `0 10px`–`0 11px` padding) displaying verified community facts (`0$ pay-to-win`, `12 vagas`, `SPAWN · X 1340 · Y 72 · Z 1460`), with Lantern Flame tint and amber trim (`rgba(245, 179, 73, 0.36)`) highlighting the hero coordinate chip.
- **Inline & Spotlight Command Chips:** `5px`-radius (`#17211c`, `38px` height) and `4px`-radius (`#1d2822`, `5px 10px` padding) one-click copyable slash command buttons pairing `JetBrains Mono` commands with emerald `COPIAR` cues (border shifts to Emerald or Diamond Cyan on hover).

### Cards / Containers
- **Hero Connect Dock:** Floating `6px`-radius Deepslate Dock (`#161e1a`, `2px` Chiseled Stone Border, dock shadow, `12px` padding) housing two `4px`-radius recessed stone rows (`#1d2722`) that highlight with Minecraft Emerald borders on hover or paired edition-ring hover, stacked directly above the full-width beveled emerald `Abrir Mapa ao Vivo` CTA.
- **Craft Reticle Frame:** Signature `6px`-radius instrument container (`#161f1a` → `#111814` vertical gradient, `2px` Chiseled Stone Border, subtle zenith emerald wash, diagonal `10×10px` Minecraft Emerald corner L-brackets). Wraps the 3-cell Cross-Play Rail, Live Map Observatory Band, Resident Archive Console, Command Book Ledger, and Closing Gate.
- **Resident Spotlight & Edition Callout:** Translucent dark glade overlays (`rgba(16, 23, 19, 0.96–0.97)`) framed in `2px` Active Emerald Border (`6px` / `5px` radius). The Resident Spotlight enters over `240ms` (`10px` vertical slide + fade) displaying the `40×40px` pixelated head, `Chakra Petch` title, quote, gameplay tip, copyable commands, and `Clareira inteira` dismiss button (also closed with `Escape`).

### Navigation
- **Glade Topbar:** `58px` translucent Deepslate Deep header (`rgba(11, 16, 14, 0.88)`) anchored by a `2px` emerald-tinted bottom rule (`rgba(74, 222, 128, 0.24)`), balancing the emerald-filtered `38×38px` crest + `Silkscreen` `NEMETON` wordmark, four interpunct-separated links (`O Mundo · Mapa ao Vivo · Moradores · Comandos`), and the beveled stone `Discord ↗` CTA. Below `1080px`, links drop to a full-width second row divided by a subtle stone seam without interpunct dots.
- **Resident Hotbar Selector:** Minecraft hotbar-inspired `role="tablist"` strip (`#17201b`, `6px` radius, `2px` stone border, `46px` height, `4px` padding) containing all five residents (`Eira`, `Mara`, `Borin`, `Tarin`, `Nara`) with `22×22px` pixel-crisp faces. Selecting a resident flies the 3D camera to their porch, activates `#23382c` fill + `inset 0 -2px 0 #4ade80` emerald underline, and synchronizes the Resident Archive below.
- **Archive & Command Book Tabs:** Equal 5-column dark recessed grid (`#101713`) with `3px solid #4ade80` active bottom indicator for the Resident Archive, and horizontal wrapping tab bar (`4px` radius, `#1e3126` active chip with `ArrowLeft`/`ArrowRight` roving keyboard focus) for the Command Book.
- **Skip Link & Focus Ring:** Offscreen skip link revealed top-left in Minecraft Emerald + Deep Moss Ink on focus; universal `2px solid #52e5ff` (Diamond Cyan) `:focus-visible` outline offset `2px`.

### Signature Components
- **Interactive 3D Voxel Sanctuary & Camera-Facing Ring Tethers:** Real voxel Sanctuary textured with the 33-tile 16×16 procedural pixel atlas, encircled by three beveled stone-brick edition rings (Java Emerald `r=56.5`, Bedrock Diamond `r=59.5`, Horizon Copper `r=63.5` engraved with `X 1340 · Y 72 · Z 1460`) and crowned by the 4-sided rotating square Minecraft Beacon and blocky clouds. Each frame computes live camera-facing outer rim points on every ring to draw material-colored SVG elbow tethers ending in `7×7px` pixel squares—guaranteeing clean framing from any drag angle and fading completely out during resident focus.
- **Copyable Command Ledger & Toast:** Full-row `<button>` ledger (`240px / 1fr / 74px`) pairing Illuminated Emerald `JetBrains Mono` commands, Brazilian Portuguese descriptions, and `COPIAR` cues; every copy trigger uses Clipboard API (with textarea fallback) and surfaces the `5px`-radius fixed bottom `Copiado: <value>` emerald-bordered toast for `2100ms`.

## Do's and Don'ts

### Do:
- **Do** preserve the Overworld Deepslate & forest-slate foundation (`#0b100e`–`#161e1a`), `2px` Chiseled Stone Borders, and tight `3px–6px` block-craft chamfers across every surface and control.
- **Do** keep beveled Minecraft Emerald gradients (`#52df80` → `#2eb85c` with `#165e2e` lower lip and `#07170d` ink) exclusive to high-intent destination CTAs (`Abrir Mapa ao Vivo`, `Abrir Mapa em Tempo Real`, `Entrar no Discord`).
- **Do** preserve the canonical material edition color coding (Emerald `#4ade80` Java, Diamond Cyan `#52e5ff` Bedrock, Forge Copper `#f09b4b` Horizon) across 3D rings, orbital badges, SVG tethers, and cross-play rail headings.
- **Do** enforce the **Zero Scroll Hijack Rule** (`OrbitControls.enableZoom = false`, `enablePan = false`, `touch-action: pan-y`) and keep zoom strictly opt-in through explicit `−`, `+`, and `Centralizar 3D` controls.
- **Do** use the four self-hosted fonts from `site/fonts/` (`Silkscreen` for short pixel landmarks, `Chakra Petch` for headlines/CTAs, `Hanken Grotesk` for body, `JetBrains Mono` with `tabular-nums` for addresses, coordinates, and commands).
- **Do** keep the 16×16 procedural block atlas and all 2D resident sprites strictly nearest-neighbor (`NearestFilter` with `generateMipmaps = false` in WebGL2; `image-rendering: pixelated` in CSS) and wrap below-the-fold consoles in Craft Reticle Frames with `10×10px` emerald corner brackets.
- **Do** uphold `2px solid #52e5ff` `:focus-visible` outlines, keyboard controls (`Escape` to exit resident inspection, arrow keys on command tabs), WebGL fallback messaging, `@media (prefers-reduced-motion: reduce)`, and verified community facts (`0$ pay-to-win`, `12 vagas`, `nemeton.olua.me`, `b.nemeton.olua.me:59460`, `X 1340 · Y 72 · Z 1460`) in natural Brazilian Portuguese.

### Don't:
- **Don't** enable mouse-wheel or pinch-to-zoom hijacking on the 3D WebGL viewport—never steal vertical page scroll from the browser.
- **Don't** invent fake live telemetry—never fabricate online player counts, ping indicators, rankup store tiers, or dynamic status dots not backed by a real endpoint.
- **Don't** expose internal VPS topology, server credentials, or any private survival coordinates outside the public Sanctuary spawn (`X 1340 · Y 72 · Z 1460`).
- **Don't** reintroduce storybook fantasy serif display fonts, soft `999px` pill capsules, frosted-glass blur over WebGL canvases, generic Minecraft bento card grids, or emoji icons.
- **Don't** break the `64M` read-only static Nginx constraint by adding runtime backend dependencies or external font/asset CDNs.
