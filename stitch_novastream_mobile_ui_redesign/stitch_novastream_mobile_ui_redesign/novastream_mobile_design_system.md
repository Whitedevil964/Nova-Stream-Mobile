---
name: "NovaStream Vivid Prism"
description: "A vibrant, simplified mobile design system for NovaStream Mobile, pairing lavender-tinted paper surfaces with electric violet, coral orange, and emerald teal accents."
---

## Overview

NovaStream Mobile is an everyday Android anime streaming and tracking companion built for effortless discovery, one-tap episode resume, and distraction-free viewing. The aesthetic pairs **Simple Utility** with a **Vivid Color Theme**: soft lavender-tinted surfaces, saturated violet primary actions, warm coral highlights for airing and resume cues, and crisp teal accents, keeping navigation uncluttered and artwork front and center.

## Colors

The palette pairs a soft lavender-white surface (`#FEF7FF`) with an electric violet primary (`#5300B7` / `#6D28D9` container) for primary playback actions and active navigation, a vibrant coral orange secondary (`#A73A00` / `#FD651E` container) for airing badges and highlights, and an emerald teal tertiary (`#004A43` / `#00645B` container) for dub and completion cues.

```yaml
colors:
  light:
    primary: "#5300B7"
    on-primary: "#FFFFFF"
    primary-container: "#6D28D9"
    on-primary-container: "#DAC5FF"
    secondary: "#A73A00"
    on-secondary: "#FFFFFF"
    secondary-container: "#FD651E"
    on-secondary-container: "#571A00"
    tertiary: "#004A43"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#00645B"
    on-tertiary-container: "#75E2D4"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#FEF7FF"
    on-background: "#1D1A24"
    surface: "#FEF7FF"
    surface-dim: "#DFD7E5"
    surface-bright: "#FEF7FF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F9F1FF"
    surface-container: "#F3EBF9"
    surface-container-high: "#EDE5F3"
    surface-container-highest: "#E8E0EE"
    on-surface: "#1D1A24"
    surface-variant: "#E9DFF4"
    on-surface-variant: "#4A4455"
    outline: "#7B7486"
    outline-variant: "#CCC3D7"
    inverse-surface: "#332F39"
    inverse-on-surface: "#F6EEFC"
    inverse-primary: "#D3BBFF"
  dark:
    primary: "#D3BBFF"
    on-primary: "#3F008D"
    primary-container: "#6D28D9"
    on-primary-container: "#DAC5FF"
    secondary: "#FFB599"
    on-secondary: "#5A1C00"
    secondary-container: "#F66018"
    on-secondary-container: "#320C00"
    tertiary: "#6BD8CB"
    on-tertiary: "#003732"
    tertiary-container: "#00645B"
    on-tertiary-container: "#75E2D4"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#15121B"
    on-background: "#E8E0EE"
    surface: "#15121B"
    surface-dim: "#15121B"
    surface-bright: "#3C3742"
    surface-container-lowest: "#100D16"
    surface-container-low: "#1D1A24"
    surface-container: "#221E28"
    surface-container-high: "#2C2833"
    surface-container-highest: "#37333E"
    on-surface: "#E8E0EE"
    surface-variant: "#4A4455"
    on-surface-variant: "#CCC3D7"
    outline: "#958DA1"
    outline-variant: "#4A4455"
    inverse-surface: "#E8E0EE"
    inverse-on-surface: "#332F39"
    inverse-primary: "#7331DF"
```

## Typography

**Plus Jakarta Sans** anchors display and section headlines with crisp geometric authority. **Spline Sans** handles all UI body copy, episode synopses, and card titles with high legibility at small mobile sizes. **Red Hat Mono** renders tabular episode codes, remaining durations, ratings, and timestamps.

```yaml
typography:
  display-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 40px
    fontWeight: 700
    lineHeight: 44px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.25px
  headline-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 32px
    fontWeight: 700
    lineHeight: 38px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 22px
    fontWeight: 700
    lineHeight: 28px
    letterSpacing: -0.15px
  headline-sm:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 18px
    fontWeight: 700
    lineHeight: 24px
    letterSpacing: 0px
  title-md:
    fontFamily: "Spline Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  title-sm:
    fontFamily: "Spline Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0px
  body-md:
    fontFamily: "Spline Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 21px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Spline Sans"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 18px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Spline Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Spline Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Spline Sans"
    fontSize: 11px
    fontWeight: 600
    lineHeight: 14px
    letterSpacing: 0.25px
  mono-sm:
    fontFamily: "Red Hat Mono"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0px
```

## Layout & Spacing

NovaStream Mobile uses a **Fluid Single-Column Mobile Grid** (`390px` base viewport) with `16px` horizontal page margins and a strict `4px` / `8px` spacing scale. Touch targets for bottom navigation items, filter pills, and play controls are minimum `44px–48px` for comfortable thumb operation. Horizontal shelves bleed to the right viewport edge to signal scrollability while keeping left alignment locked to the `16px` margin.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 28px
  page-margin: 16px
```

## Elevation & Depth

Hierarchy relies on **Flat Tonal Layers & Crisp 1px Dividers** rather than drop shadows. Base canvas uses `surface` (`#FFF8F7`), interactive cards and search bars sit on `surface-container-lowest` (`#FFFFFF`) with a `1px` `outline-variant` hairline border, and secondary chips or tracks use `surface-container-low` (`#FFF0F0`). Heavy shadows and backdrop blurs are avoided on content cards to keep scrolling crisp and battery-friendly.

## Shapes

Compact Sharp geometry keeps anime key art crisp while making interactive controls unmistakably tappable: poster thumbnails and landscape episode cards use `8px` (`DEFAULT`) corners, grouped containers use `12px` (`md`), and all filter chips, search bars, and primary action buttons use full pill (`9999px`) radii.

```yaml
rounded:
  sm: 4px
  DEFAULT: 8px
  md: 12px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Motion is immediate and tactile. Chip selection and button presses respond in `100ms` so the app feels snappy under the thumb, while bottom sheets and player transitions decelerate smoothly over `220ms`. Nothing loops or pulses decoratively.

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone of voice:** Direct, uncluttered, and utility-first. Avoid marketing hype ("Epic", "Must-Watch", "Unleash") in favor of clear, scannable facts ("Ep 14 · 12m left", "9.1 ★ · Sub & Hindi").
- **Capitalisation:** Sentence case for search prompts, filter labels, and metadata; Title Case for section headers (`Continue Watching`, `Airing Schedule`, `Anime Movies`) and anime titles.
- **Metadata discipline:** Maximum two text lines below any poster card (Title + 1 concise metadata line). Never stack multiple floating badges on top of poster artwork.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Searchbar** → `@components/searchbar.html` — `searchbar-standard`, `searchbar-with-suggestions`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
