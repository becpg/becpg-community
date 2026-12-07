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

<!-- impeccable:design-map -->
Name: beCPG Ember Light
Colors: primary: structure-teal #004254; secondary: active-mint #00c99a; tertiary: brand-orange #ff642d; neutral: ink-primary #1a3238; semantic: danger-red #b3261e; tertiary: save-terracotta #da3d06 (+3 more in the sidecar)
Fonts: Open Sans (display, headline, title, body, label, micro)
Spacing: xs 4px, sm 8px, md 12px, lg 16px, xl 24px
Radius: xs 3px, sm 4px, md 5px, lg 6px, pill 10px
North Star: "The Formulation Bench"
Rules:
- The Zero-Literal Rule. Colors never appear as raw hex literals in component rules; every declaration consumes a semantic `--bc-*` token so domain variants and sibling apps re-skin automatically.
- The Projector Contrast Rule. Primary and secondary text tokens must meet WCAG AAA (≥ 7:1) on white cards, and tertiary/muted values must stay ≥ 4.5:1 (AA).
- The Orange Discipline Rule. Brand Orange (`--bc-orange`) is restricted to the 2px header edge and non-text accents; any clickable button or text in the orange family uses Save Terracotta (`--bc-save`) to guarantee ≥ 4.5:1 contrast.
- The Single-Family Rule. One font token (`--bc-font`) governs every widget layer (YUI, Aikau, Dijit, React/Vue in sibling apps).
- The Flat-By-Default Rule. Cards, dashlets, toolbars, and panels stay flat at rest with a 1px hairline border (`--bc-line`).
Don't:
- Don't write `:focus { outline: 0; }` globally or hide keyboard focus indicators.
- Don't place a 3px colored bar or inset stripe down one side of a rounded card or pill; use a full border or a subtle background tint.
- Don't use raw hex colors, `opacity` hacks on grey text, or `will-change` left on at rest.
- Don't use Brand Orange (`#ff642d`) for text or thin outlines on white; use Save Terracotta (`--bc-save`) instead.
- Don't add unbundled font families without a self-hosted `@font-face` declaration.
Do:
- Do declare all colors through `--bc-*` CSS custom properties so themes and sibling apps inherit cleanly.
- Do preserve keyboard focus rings everywhere using `:focus:not(:focus-visible) { outline: 0; }` paired with `--bc-focus-ring`.
- Do use CSS masks (`mask-image` + `background-color: var(--bc-teal)`) for monochrome outline icons so every variant recolors them automatically.
- (+2 more)
Full: .impeccable/design-full.md (read a section when you need its detail)
