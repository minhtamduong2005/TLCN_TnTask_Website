---
name: Warm Minimal Brown
colors:
  surface: '#fff8f6'
  surface-dim: '#e4d7d4'
  surface-bright: '#fff8f6'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#fff1ed'
  surface-container: '#f9ebe7'
  surface-container-high: '#f3e5e2'
  surface-container-highest: '#ede0dc'
  on-surface: '#211a18'
  on-surface-variant: '#50443f'
  inverse-surface: '#362f2d'
  inverse-on-surface: '#fceeea'
  outline: '#82746e'
  outline-variant: '#d4c3bb'
  surface-tint: '#775845'
  primary: '#412819'
  on-primary: '#ffffff'
  primary-container: '#5a3e2d'
  on-primary-container: '#d1aa94'
  inverse-primary: '#e7bea7'
  secondary: '#755844'
  on-secondary: '#ffffff'
  secondary-container: '#ffd8bf'
  on-secondary-container: '#7a5c48'
  tertiary: '#352c24'
  on-tertiary: '#ffffff'
  tertiary-container: '#4d4239'
  on-tertiary-container: '#beafa3'
  error: '#ba1a1a'
  on-error: '#ffffff'
  error-container: '#ffdad6'
  on-error-container: '#93000a'
  primary-fixed: '#ffdbc8'
  primary-fixed-dim: '#e7bea7'
  on-primary-fixed: '#2c1608'
  on-primary-fixed-variant: '#5d402f'
  secondary-fixed: '#ffdcc5'
  secondary-fixed-dim: '#e5bfa7'
  on-secondary-fixed: '#2b1707'
  on-secondary-fixed-variant: '#5b412f'
  tertiary-fixed: '#f0e0d3'
  tertiary-fixed-dim: '#d3c4b8'
  on-tertiary-fixed: '#221a13'
  on-tertiary-fixed-variant: '#4f453c'
  background: '#fff8f6'
  on-background: '#211a18'
  surface-variant: '#ede0dc'
typography:
  headline-xl:
    fontFamily: Geist
    fontSize: 40px
    fontWeight: '400'
    lineHeight: 52px
    letterSpacing: -0.03em
  headline-xl-mobile:
    fontFamily: Geist
    fontSize: 30px
    fontWeight: '400'
    lineHeight: 38px
    letterSpacing: -0.02em
  headline-lg:
    fontFamily: Geist
    fontSize: 32px
    fontWeight: '400'
    lineHeight: 40px
    letterSpacing: -0.02em
  headline-lg-mobile:
    fontFamily: Geist
    fontSize: 24px
    fontWeight: '400'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-md:
    fontFamily: Geist
    fontSize: 22px
    fontWeight: '500'
    lineHeight: 30px
    letterSpacing: -0.01em
  headline-sm:
    fontFamily: Geist
    fontSize: 18px
    fontWeight: '500'
    lineHeight: 26px
    letterSpacing: -0.005em
  body-lg:
    fontFamily: Geist
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 26px
  body-md:
    fontFamily: Geist
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 22px
  body-sm:
    fontFamily: Geist
    fontSize: 13px
    fontWeight: '400'
    lineHeight: 20px
  label-md:
    fontFamily: Geist
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.02em
  label-sm:
    fontFamily: Geist
    fontSize: 11px
    fontWeight: '500'
    lineHeight: 14px
    letterSpacing: 0.04em
rounded:
  sm: 0.125rem
  DEFAULT: 0.25rem
  md: 0.375rem
  lg: 0.5rem
  xl: 0.75rem
  full: 9999px
spacing:
  gutter: 1.5rem
  gutter-sm: 1rem
  gutter-lg: 2rem
  margin: 3rem
  margin-sm: 1.25rem
  margin-lg: 4.5rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.75rem
  space-xl: 3rem
---

## Brand & Style

This design system embodies an earthy, editorial minimalism crafted specifically for intentional productivity and quiet task architecture. Stripping away the frenetic visual noise of traditional project management tools, it establishes an atmosphere of serenity, grounding focus, and organic warmth.

The visual direction draws from Japanese wabi-sabi principles and tactile linen stationery:
- **Atmospheric Calm:** Warm, breathable negative space replaces the typical high-density dashboard sprawl.
- **Subtle Restraint:** Structural boundaries rely on delicate hairlines and shifts in natural paper tones rather than heavy drop shadows, synthetic blurs, or saturated status indicators.
- **Sensory Tactility:** Components evoke unbleached paper, warm stone, and hand-finished timber, producing an emotional state of focus, calm control, and mindful progression.

## Colors

The palette is rooted in unbleached fibers, warm timber, and baked earth. It avoids stark optical whites and synthetic cool grays entirely.

- **Canvas & Surfaces:**
  - Base canvas: `#FDFBF7` (creamy linen).
  - Raised/inset layer surfaces: `#F6F2EB` and `#EFE9DF`.
- **Text & Hierarchy:**
  - Primary text: `#2C2523` (warm deep espresso/stone).
  - Secondary / Supporting: `#544B47` (soft loam).
  - Muted / Metadata: `#877B75` (driftwood gray).
- **Accents & Interactions:**
  - Primary accent: `#5A3E2D` (roasted walnut) for primary active controls and high-emphasis focal points.
  - Secondary accent: `#8C6D58` (warm taupe) for subtle interactive elements, hovered states, and secondary badges.
  - Tertiary accent: `#A89A8F` for calm state indicators and unselected toggles.
- **Structural Lines:**
  - Borders and dividers use `#E8E2D9` (primary hairline) and `#DFD7CB` (hover or active frame).
- **Semantics:**
  - Status indicators must remain understated: soft sage `#68775B` for completion, clay sienna `#9E5848` for urgency or errors, and warm amber `#A37843` for in-progress statuses.

## Typography

Typography relies entirely on the precise, clean geometry of **Geist**. By utilizing disciplined kerning and open line heights, the type evokes the calm legibility of high-end editorial publications and architectural balance sheets.

- Headings use optical negative tracking (`-0.01em` to `-0.03em`) and normal-to-medium weights (`400` / `500`), avoiding heavy, aggressive black weights.
- Running text prioritizes generous vertical breathability (`line-height: 1.6x` on body copy) to reduce cognitive load during sustained reading and task planning.
- Labels, meta tags, and dates use slightly expanded tracking (`0.02em` to `0.04em`) at smaller scales to preserve legibility without requiring heavy font weights.

## Layout & Spacing

The layout philosophy centers on expansive negative space and uninterrupted reading flows. 

- **Grid Architecture:** 
  - **Desktop (1200px+):** A 12-column asymmetric layout with a wide `margin-lg` (4.5rem) and generous gutters (`gutter-lg`: 2rem). Work surfaces are constrained to a maximum reading width of 1080px for tasks, allowing margins to expand gracefully.
  - **Tablet (768px - 1199px):** 8 columns, with 1.5rem gutters and 2.5rem margins.
  - **Mobile (< 768px):** Single-column stacked flow with `gutter-sm` (1rem) and `margin-sm` (1.25rem).
- **Rhythm & Empty Space:** Components must never be packed tightly. Elements inside a group are separated by `space-sm` (0.5rem) or `space-md` (1rem), while thematic sections separate with deliberate leaps of `space-xl` (3rem). Negative space acts as an explicit structural element, guiding the eye without boxy enclosures.

## Elevation & Depth

This system intentionally rejects dramatic drop shadows, heavy light sources, and glassmorphism. Visual depth is flat, calm, and tactile:

- **Tonal Layers:** Elevation is achieved through subtle, warm surface tinting. The primary canvas rests on `#FDFBF7`. Grouped containers or workspaces sit flush or slightly recessed on `#F6F2EB`.
- **Delicate Hairlines:** Layer separation is defined by single-pixel hairline strokes in `#E8E2D9`. Borders are quiet, functioning as visual guides rather than hard walls.
- **Ambient Floating Elevation:** For transient floating surfaces (such as dropdown menus, date pickers, or contextual action panels), use a highly diffused, warm-tinted ambient shadow:
  - `box-shadow: 0 8px 24px -4px rgba(44, 37, 35, 0.05), 0 2px 6px -1px rgba(44, 37, 35, 0.03);`
  - In conjunction with the shadow, apply a crisp border (`1px solid #E8E2D9`).

## Shapes

The shape language is understated and architectural. A soft curvature (`roundedness: 1`, base 4px / `0.25rem`) provides warmth while preserving the structured authority of a minimalist ledger.

- **Base Controls:** Inputs, buttons, and chips use a subtle `0.25rem` radius to soften corners without looking bubble-like or toy-like.
- **Cards & Surfaces:** Floating sheets, task panels, and dialogue modals employ `rounded-lg` (`0.5rem`).
- **Pills:** Preserved strictly for status dots and micro-badges where full pill geometries clearly communicate discrete metadata.

## Components

### Buttons
- **Primary:** Solid `#5A3E2D` background with `#FDFBF7` text. Flat, no drop shadow. On hover, shifts to `#6B4E3D`. Minimal padding (`0.625rem 1.25rem`), `rounded` (4px).
- **Secondary:** Transparent background with a `1px` solid `#DFD7CB` border and `#2C2523` text. On hover, surface shifts to `#F6F2EB`.
- **Tertiary / Ghost:** No border, `#544B47` text. On hover, background shifts to `#F6F2EB` with `#2C2523` text.

### Inputs & Form Fields
- Single-line inputs and text areas feature an unadorned surface (`#FDFBF7` or transparent) framed by a 1px `#E8E2D9` border.
- Height is open and comfortable (minimum 42px).
- Active/focus state does not use a glowing ring; it transitions to a crisp `#5A3E2D` hairline border with zero outline spread.
- Placeholder text is set in `#877B75` with normal font weight.

### Task Lists & Checkboxes
- **Lists:** Rows are separated by an ultra-delicate bottom border (`1px solid #E8E2D9`). List items expand generously with vertical padding (`space-md`). Hover reveals faint `#F6F2EB` row illumination without abrupt borders.
- **Checkboxes:** Custom square with a soft `2px` corner radius. Unchecked state is bordered with `#DFD7CB` on transparent canvas. Checked state fills with `#5A3E2D` with a clean `#FDFBF7` check glyph. Completed tasks transition body copy to `#877B75` with an elegant, thin strike-through.

### Chips & Metadata Tags
- Low-profile tags set in `label-md`.
- Background is `#F6F2EB` with text in `#544B47`.
- Borders are optional (`1px solid #E8E2D9`); tags avoid high-contrast badges or loud saturation to preserve visual serenity.

### Cards & Grouping Surfaces
- Avoid elevated, heavy cards. Group related tasks or analytical summaries using transparent surfaces bound by a 1px `#E8E2D9` border or a flat `#F6F2EB` backdrop.
- Ample inner padding (`space-lg` or `1.75rem`) ensures contents breathe naturally.

### Progress & Detail Dividers
- Minimal hairline progress bars: 2px track in `#E8E2D9`, fill indicator in warm brown `#6B4E3D` or `#8C6D58`.