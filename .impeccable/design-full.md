---
name: beCPG Ember Light
description: Flat white cards on warm cream, deep teal structure, mint active states, and an orange brand edge for PLM and formulation workspaces.
colors:
  structure-teal: "#004254"
  structure-teal-mid: "#5d8089"
  structure-teal-muted: "#9db0b3"
  structure-teal-pale: "#e4eeef"
  active-mint: "#00c99a"
  active-mint-pale: "#e3f6f0"
  active-mint-track: "#dff3ec"
  active-mint-edge: "#c4eadf"
  active-mint-count: "#b8f5e3"
  header-hover-mint: "#00ffbd"
  brand-orange: "#ff642d"
  save-terracotta: "#da3d06"
  ink-primary: "#1a3238"
  ink-soft: "#3f5155"
  ink-faint: "#45575a"
  ink-muted: "#6b7a7c"
  page-cream: "#faf8f3"
  surface-card: "#ffffff"
  row-even-cream: "#fbfaf7"
  hover-tint: "#f4f7f7"
  group-tint: "#e3ebe8"
  press-stone: "#ebe8e1"
  hairline-sand: "#e3e0d8"
  field-border: "#cfd8d8"
  control-border: "#aebbbd"
  dialog-veil: "#5c5c5c"
  danger-red: "#b3261e"
  danger-pale: "#fbe2e0"
  warn-amber: "#9a5b00"
  warn-pale: "#fdf0d8"
  success-green: "#1b7a3d"
  success-pale: "#e3f4e6"
typography:
  display:
    fontFamily: "Open Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "22px"
    fontWeight: 700
    lineHeight: 1.25
  headline:
    fontFamily: "Open Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "18px"
    fontWeight: 600
    lineHeight: 1.35
  title:
    fontFamily: "Open Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "16px"
    fontWeight: 600
    lineHeight: 1.35
  body:
    fontFamily: "Open Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: 1.45
  label:
    fontFamily: "Open Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "12px"
    fontWeight: 600
    lineHeight: 1.3
  micro:
    fontFamily: "Open Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "10px"
    fontWeight: 600
    lineHeight: 1.2
rounded:
  xs: "3px"
  sm: "4px"
  md: "5px"
  lg: "6px"
  pill: "10px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "24px"
components:
  button-primary:
    backgroundColor: "{colors.structure-teal}"
    textColor: "{colors.surface-card}"
    typography: "{typography.body}"
    rounded: "{rounded.md}"
    padding: "6px 14px"
  button-save:
    backgroundColor: "{colors.save-terracotta}"
    textColor: "{colors.surface-card}"
    typography: "{typography.body}"
    rounded: "{rounded.md}"
    padding: "6px 16px"
  button-secondary:
    backgroundColor: "{colors.surface-card}"
    textColor: "{colors.structure-teal}"
    typography: "{typography.body}"
    rounded: "{rounded.md}"
    padding: "6px 14px"
  input-field:
    backgroundColor: "{colors.surface-card}"
    textColor: "{colors.ink-primary}"
    typography: "{typography.body}"
    rounded: "{rounded.sm}"
    padding: "6px 10px"
  card-surface:
    backgroundColor: "{colors.surface-card}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.md}"
    padding: "16px"
  chip-active:
    backgroundColor: "{colors.active-mint-pale}"
    textColor: "{colors.structure-teal}"
    typography: "{typography.label}"
    rounded: "{rounded.pill}"
    padding: "2px 8px"
  header-bar:
    backgroundColor: "{colors.structure-teal}"
    textColor: "{colors.surface-card}"
    typography: "{typography.body}"
    height: "42px"
    padding: "0 16px"
---

# Design System: beCPG Ember Light

## Overview

**Creative North Star: "The Formulation Bench"**

beCPG Ember Light is a calm, high-contrast operational design system built for long daily sessions in food, cosmetic, and CPG product lifecycle management. Like a clean formulation bench, the workspace separates permanent structural chrome from active data: crisp white cards sit directly on a warm cream page canvas, anchored by a deep teal top bar with a razor-thin orange brand edge. Information density stays high for bills of materials, nutritional tables, and compliance matrices without ever feeling cramped or harsh on a monitor or video projector.

Color carries strict operational meaning rather than decoration. Deep teal governs structure, headings, links, and primary navigation; mint signals active selection, progress, and live filters; terracotta orange is reserved exclusively for save actions and the 2px brand edge; semantic red, amber, and green pairs communicate regulatory errors, warnings, and validation states with full WCAG AA/AAA contrast.

This document is the single visual authority for **beCPG Share** (`ember-light` and its cosmetic variants) and the normative derivation contract for sibling applications including **beCPG AI** (`becpg-ai`) and **beCPG Supplier Portal** (`becpg-supplier-portal`).

**Key Characteristics:**
- Flat white cards (`surface-card`) on a warm cream canvas (`page-cream`) separated by 1px sand hairlines (`hairline-sand`)
- High-contrast ink ladder tuned for projector legibility (13.5:1 primary ink, 7.3:1 faint ink, 4.6:1 muted ink on white)
- Single clean humanist sans-serif (`Open Sans`) with bundled real bold weights (600-700)
- Outline-first iconography (Lucide, 1.8px stroke) tinted dynamically via CSS masks (`--bc-teal`, `--bc-orange`)
- Swappable 23-token color layer enabling domain variants (Cosmechic Green, Cosmechic Lavender) and cross-app theming without rewriting component rules

## Colors

The palette pairs a cool, authoritative deep teal structure with warm cream neutrals and crisp mint highlights, reserving orange strictly for brand signature and commit actions.

### Primary
- **Structure Teal** (`--bc-teal`): Primary structural authority — top navigation bar background, page and section headings, links, primary action buttons, and active icon masks. White text on Structure Teal reads at 11.7:1 (AAA).
- **Structure Teal Mid / Muted / Pale** (`--bc-teal-mid`, `--bc-teal-muted`, `--bc-teal-pale`): Tonal companions for neutral chips, completed Gantt bars, workload charts, and subtle icon tile backdrops.

### Secondary
- **Active Mint** (`--bc-mint`): Active state indicator — progress fills, active tab underlines, current filter markers, and Gantt tracks.
- **Active Mint Pale / Track / Edge / Count** (`--bc-mint-pale`, `--bc-mint-track`, `--bc-mint-edge`, `--bc-mint-count`): Soft mint tints for selected rows, active nav pills, focus rings (3px halo), and subtle card frames.
- **Header Hover Mint** (`--bc-header-hover`): High-luminance hover text on the dark Structure Teal top bar (8.4:1 contrast).

### Tertiary
- **Brand Orange** (`--bc-orange`): Signature 2px bottom edge under the top navigation bar and favorite star highlights. Never used for body text on white.
- **Save Terracotta** (`--bc-save`): Darker, AA-compliant (4.8:1 with white text) commit color reserved for primary Save / Finish actions.

### Neutral
- **Ink Primary / Soft / Faint / Muted** (`--bc-ink`, `--bc-ink-soft`, `--bc-ink-faint`, `--bc-ink-muted`): Four-step blue-slate ink scale replacing pure black and flat grey. Primary ink reads at 13.5:1 on white, faint ink at 7.3:1, and muted ink (allergen "No", tolerance bounds) at 4.6:1 (AA).
- **Page Cream & Surface Card** (`--bc-page`, `--bc-card`, `--bc-row-even`, `--bc-hover`, `--bc-group`, `--bc-press`): Tonal layering between the warm cream page background, flat white cards, subtly striped data rows, and ghost control press states.
- **Hairline Sand, Field Border & Control Border** (`--bc-line`, `--bc-field-border`, `--bc-check-border`): Three border weights — 1px card/table dividers, input field strokes, and mid-tone edges for checkboxes, secondary buttons on cream footers, and scrollbars.
- **Semantic Status Pairs** (`--bc-danger` / `--bc-danger-pale`, `--bc-warn` / `--bc-warn-pale`, `--bc-success` / `--bc-success-pale`): Paired foreground and pale surface colors for errors, warnings, and approvals.

### Named Rules
**The Zero-Literal Rule.** Colors never appear as raw hex literals in component rules; every declaration consumes a semantic `--bc-*` token so domain variants and sibling apps re-skin automatically.

**The Projector Contrast Rule.** Primary and secondary text tokens must meet WCAG AAA (≥ 7:1) on white cards, and tertiary/muted values must stay ≥ 4.5:1 (AA). Never tint muted labels with opacity; use the dedicated `--bc-ink-muted` token.

**The Orange Discipline Rule.** Brand Orange (`--bc-orange`) is restricted to the 2px header edge and non-text accents; any clickable button or text in the orange family uses Save Terracotta (`--bc-save`) to guarantee ≥ 4.5:1 contrast.

## Typography

**Display Font:** Open Sans (fallback: Helvetica Neue, Arial, sans-serif)
**Body Font:** Open Sans (fallback: Helvetica Neue, Arial, sans-serif)
**Label/Mono Font:** Open Sans (tabular numerals for formulation quantities and nutritional tables)

**Character:** Calm, neutral, and engineered for dense multilingual tables and long technical specifications. Real Open Sans Bold (`600 700`) is self-hosted (`opensans-bold.woff`, Apache 2.0) so bold headings and totals never rely on synthetic browser faux-bold.

### Hierarchy
- **Display** (700, 22px, line-height 1.25): Large KPI figures and hero metrics (`--bc-font-xl`).
- **Headline** (600, 18px, line-height 1.35): Page titles and wizard headers (`--bc-font-lg`), always in Structure Teal.
- **Title** (600, 16px, line-height 1.35): Card and dashlet headers, form section headings (`--bc-font-md`).
- **Body** (400, 14px, line-height 1.45): Data grid cells, form inputs, prose, and descriptions (`--bc-font-sm`).
- **Label** (600, 12px, line-height 1.3): Table column headers, form labels, secondary metadata, and status chips (`--bc-font-xs`).
- **Micro** (600, 10px, line-height 1.2): Compact badges, state indicators, and density pills (`--bc-font-2xs`).

### Named Rules
**The Single-Family Rule.** One font token (`--bc-font`) governs every widget layer (YUI, Aikau, Dijit, React/Vue in sibling apps). Hierarchy comes from weight (400 / 600 / 700), size steps (10-22px), and ink tone — never from mixing decorative display fonts.

## Layout

beCPG follows an **Operate-mode** spatial grammar: full-width fluid workspaces with a fixed 42px top navigation bar, collapsible left filter/navigation rails, and white content cards separated by 12px-16px gutters over the warm cream canvas.

- **Spacing Scale:** 4px (`xs`, tight icon-to-label gaps), 8px (`sm`, intra-group padding and chip gaps), 12px (`md`, card header padding and form field vertical rhythm), 16px (`lg`, card body padding and page gutters), 24px (`xl`, major section separation).
- **Data Grid Density:** Tables keep compact vertical rhythm (line-height 1.25 in headers, 20px-28px rows) with horizontal scroll inside the card container rather than overflowing the viewport.
- **Interactive Target Floor:** Every clickable row action, toolbar icon button, and tree toggle maintains a minimum 24×24px hit area (WCAG 2.5.8) while keeping 16px-18px optical icon sizes.
- **Breakpoints (for modern sibling apps):** `sm` (640px — stacked forms and single-column cards), `md` (768px — collapsible filter drawer), `lg` (1024px — side-by-side rail and data workspace), `xl` (1280px — full multi-column dashlet grid).

## Elevation & Depth

**Flat-by-default with tonal layering.** Surfaces at rest do not float with drop shadows. Depth is communicated through three quiet layers: the warm cream page canvas (`--bc-page`), crisp flat white cards (`--bc-card`) framed by 1px sand hairlines (`--bc-line`), and soft mint/hover tints (`--bc-hover`, `--bc-mint-pale`) for interactive feedback.

Shadows are reserved exclusively for transient overlays that genuinely sit above the workspace plane: dropdown menus, popovers, date pickers, toast notifications, and modal dialogs.

### Named Rules
**The Flat-By-Default Rule.** Cards, dashlets, toolbars, and panels stay flat at rest with a 1px hairline border (`--bc-line`). Drop shadows appear only on floating layers (popups, menus, dialogs, toasts) using tinted teal shadow bases (`color-mix(in srgb, var(--bc-teal) ...)`).

## Shapes

Restrained, utilitarian geometry with consistent soft corners across every control:
- **Standard Surface Radius (5px, `--bc-radius`):** Cards, dashlets, dialogs, buttons, and notification banners.
- **Compact Control Radius (3px-4px):** Text inputs, dropdown triggers, menu items, and selected navigation pills.
- **Pill Radius (10px):** Status badges, site visibility tags, and requirement filter pills.
- **Borders:** 1px solid hairlines (`--bc-line`, `--bc-field-border`, `--bc-mint-edge`). Never place a thick one-sided colored bar or inset left stripe on a rounded box; use a full subtle border or a soft background tint instead.

## Components

Every component is refined, restrained, and immediately legible in high-density operational views.

### Buttons
- **Shape:** Softly rounded rectangles (5px radius, `--bc-radius`).
- **Primary:** Structure Teal background (`--bc-teal`), white semibold label, `6px 14px` padding. Used for primary non-save actions (Next, Add, Filter, Start Workflow).
- **Save / Commit:** Save Terracotta background (`--bc-save`), white semibold label, `6px 16px` padding. Reserved for saving or finalizing records.
- **Secondary / Outline:** White surface (`--bc-card`), Structure Teal text, 1px mid-tone border (`--bc-check-border`), `6px 14px` padding.
- **Hover / Focus:** Subtle tint shift (`--bc-hover` or `--bc-press` for ghost/secondary); keyboard focus always renders the 3px mint focus ring (`--bc-focus-ring`) via `:focus-visible`, never suppressed globally.

### Chips & Status Badges
- **Style:** Pill silhouette (10px radius), `2px 8px` padding, 12px semibold label (`--bc-font-xs`).
- **States:** Active/neutral chips use `--bc-mint-pale` background with `--bc-teal` text; semantic states use their paired tokens (`--bc-danger-pale`/`--bc-danger`, `--bc-warn-pale`/`--bc-warn`, `--bc-success-pale`/`--bc-success`).

### Cards / Containers
- **Corner Style:** 5px radius (`--bc-radius`), clipped cleanly on inner tables and headers.
- **Background:** Pure white (`--bc-card`) sitting on warm cream (`--bc-page`).
- **Border & Shadow:** 1px solid `--bc-line` border, zero resting shadow (or minimal `--bc-shadow` only when detached).
- **Header:** White card header with 1px bottom `--bc-line` divider and Structure Teal title (`--bc-font-md`, 600). Status-tinted headers use `--bc-mint-pale` or `--bc-danger-pale` fills rather than left accent stripes.

### Inputs / Fields
- **Style:** White background (`--bc-card`), 1px `--bc-field-border` stroke, 4px radius, 14px primary ink (`--bc-ink`), `6px 10px` padding.
- **Focus:** Border shifts to `--bc-teal` accompanied by the 3px `--bc-focus-ring` halo.
- **Error / Disabled:** Error inputs border in `--bc-danger` with `--bc-danger-pale` tint; disabled fields use `--bc-row-even` background and `--bc-ink-muted` text.

### Navigation
- **Top Bar:** 42px Structure Teal bar (`--bc-teal`), white 14px items, 2px Brand Orange bottom border (`--bc-orange`). Hovered/open items highlight in `--bc-header-hover` (`#00ffbd` on Ember Light, `--bc-orange` on cosmetic variants).
- **Dropdowns & Side Rails:** White floating menus with 1px `--bc-line` border and 18px Lucide outline icons masked with `var(--bc-teal)` (`var(--bc-orange)` for favorites). Selected side-rail entries use a `--bc-mint-pale` rounded pill (4px radius) with bold `--bc-teal` text.

### Signature Component: Data Grid & Row Actions
- **Structure:** Flat white card with sticky 12px semibold headers (`--bc-teal`), subtle alternating `--bc-row-even` stripes, `--bc-hover` row highlight, and 1px `--bc-line` horizontal rules.
- **Row Actions:** 16px Lucide outline icons inside minimum 24×24px clickable targets (`inline-flex`, centered), tinted with `--bc-teal` and highlighted with `--bc-mint-pale` on hover.

## Do's and Don'ts

### Do:
- **Do** declare all colors through `--bc-*` CSS custom properties so themes and sibling apps inherit cleanly.
- **Do** preserve keyboard focus rings everywhere using `:focus:not(:focus-visible) { outline: 0; }` paired with `--bc-focus-ring`.
- **Do** use CSS masks (`mask-image` + `background-color: var(--bc-teal)`) for monochrome outline icons so every variant recolors them automatically.
- **Do** verify ≥ 4.5:1 contrast for all text tokens and ≥ 3:1 for all interactive borders and icons on their real surface.
- **Do** keep clickable row actions and icon buttons at least 24×24px (WCAG 2.5.8).

### Don't:
- **Don't** write `:focus { outline: 0; }` globally or hide keyboard focus indicators.
- **Don't** place a 3px colored bar or inset stripe down one side of a rounded card or pill; use a full border or a subtle background tint.
- **Don't** use raw hex colors, `opacity` hacks on grey text, or `will-change` left on at rest.
- **Don't** use Brand Orange (`#ff642d`) for text or thin outlines on white; use Save Terracotta (`--bc-save`) instead.
- **Don't** add unbundled font families without a self-hosted `@font-face` declaration.

## Theme Derivation & Cross-App Adoption

Every beCPG domain variant and sibling web application derives from the same 23-token color contract while keeping layout, typography, radii, elevation, and component semantics identical.

### Official Domain Variants (23-Token Override Matrix)

| Token | Ember Light (Default) | Cosmechic Green (`magoani-cosmechic`) | Cosmechic Lavender (`cosmechic-violet`) |
|-------|-----------------------|---------------------------------------|-----------------------------------------|
| `--bc-teal` (Structure) | `#004254` | `#2c4a3e` (Deep Eucalyptus) | `#3d2a5c` (Deep Violet) |
| `--bc-mint` (Active) | `#00c99a` | `#5e8b73` (Sage) | `#9b7bc4` (Mauve) |
| `--bc-mint-pale` (Selection) | `#e3f6f0` | `#dcebe0` (Pale Mint) | `#e7def3` (Pale Lavender) |
| `--bc-orange` (Brand Edge) | `#ff642d` | `#e8927c` (Warm Coral) | `#e29ab8` (Orchid Rose) |
| `--bc-save` (Commit CTA) | `#da3d06` | `#a84e36` | `#9c3f6a` |
| `--bc-page` (Canvas) | `#faf8f3` | `#f6f3ec` (Oat Cream) | `#f6f2fb` (Lilac Cream) |
| `--bc-line` (Hairline) | `#e3e0d8` | `#e3decf` | `#e4dfec` |
| `--bc-ink` (Primary Text) | `#1a3238` | `#1b2b25` | `#251c37` |
| `--bc-header-hover` | `#00ffbd` | `#e8927c` | `#e29ab8` |

### Deriving Themes for `becpg-ai` & `becpg-supplier-portal`
1. **Import the canonical `--bc-*` token set** on `:root` (or `[data-theme="ember-light" | "cosmechic-green" | "cosmechic-violet"]`) using the exact variable names and hex values from the frontmatter and matrix above.
2. **Map framework themes directly to `--bc-*`**:
   - In Tailwind / CSS Modules / MUI / Shadcn (`becpg-ai`, `becpg-supplier-portal`), bind `--background` → `var(--bc-page)`, `--card` → `var(--bc-card)`, `--primary` → `var(--bc-teal)`, `--accent` → `var(--bc-mint-pale)`, `--border` → `var(--bc-line)`, `--foreground` → `var(--bc-ink)`, `--muted-foreground` → `var(--bc-ink-muted)`, `--destructive` → `var(--bc-danger)`, and `--radius` → `var(--bc-radius)` (`5px`).
3. **Preserve the signature cues across apps**:
   - 42px `--bc-teal` top bar with the 2px `--bc-orange` bottom border.
   - Flat white cards on `--bc-page` cream with 1px `--bc-line` hairlines and zero resting card shadow.
   - Lucide outline icons (`stroke-width: 1.8`) inheriting `currentColor` (`var(--bc-teal)` / `var(--bc-ink-soft)`).
   - Self-hosted `Open Sans` (`400`, `600`, `700`) and `:focus-visible` 3px `--bc-mint-count` focus rings.
4. **Contrast gate for any new customer or app variant**:
   - White on `--bc-teal` ≥ 7:1; White on `--bc-save` ≥ 4.5:1; `--bc-header-hover` on `--bc-teal` ≥ 4.5:1; `--bc-ink-faint` on white ≥ 7:1; `--bc-ink-muted` on white ≥ 4.5:1.
