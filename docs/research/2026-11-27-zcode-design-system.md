# Research: ZCode design system (zai-org/ZCode) for a phone UI in ZCode's visual style

Status: complete for sections 1 to 7 on 2026-11-28. Research ran 2026-11-27
and resumed 2026-11-28 after one quota interruption (error 1308); sections 1
to 6 were written on 2026-11-27, section 7 (how ZCode presents usage and
quota, added on request) on 2026-11-28. Every claim carries a source key
(resolved in "Source keys") and a confidence tag: **high** = read in the
repository's own source or documentation, or, for a default ZCode does not
define, in the pinned dependency's own file; **medium** = inferred from
several places, counted with a search, or arithmetic of mine over source
values; **low** = a single hint. [high] is the default in sections 2, 3 and 7
and is not repeated on every line.

Method: the repository read as text from a shallow clone at commit `a4b4445`
in a new, empty directory of its own under `%TEMP%`; nothing in it was
installed, built or run, so no component was seen rendering. The GitHub API
(`gh api`) supplied the repository metadata and the full file tree before the
clone. Three dependency files pinned by `pnpm-lock.yaml` were fetched from
unpkg to resolve values ZCode inherits rather than defines (Tailwind's radius,
shadow, leading and easing variables; the overlay animation base). Pictures in
the repository were viewed as reduced copies. Two small scripts of mine, kept
outside the clone and run with `python -I`, converted the oklch palette steps
ZCode references to hex and computed WCAG contrast ratios; the two tables that
come from them (1.5) are my arithmetic, not ZCode's. px values assume the
defaults: a 16px root and `--ui-font-size` 14px. Section order: 1 tokens, 2
component inventory, 3 layout, 4 pictures, 5 reuse, 6 `DESIGN.md`, 7 usage and
quota surfaces. Ending sections: vocabulary check, facts a UI can rely on,
could not verify.

## Source keys

All paths are in `zai-org/ZCode` at commit `a4b4445141eb7d3b3e99eada9292775383bfc44e`
("chore: sync ZCode source v4.0.0", committed 2026-11-23), read 2026-11-27 and
2026-11-28 as text from a shallow clone; nothing in it was installed, built or
run.

- ZC-DS `DESIGN.md` (root, 52,460 bytes, 677 lines).
- ZC-CSS `packages/ui/src/styles.css` (93,791 bytes, 2,530 lines).
- ZC-C `packages/ui/src/components/ui/`, one file per primitive, cited as
  `ZC-C/button.tsx` and so on.
- ZC `<path>` any other file under `packages/ui/src/`, cited by its path
  from that folder, for example `ZC \`settings/usage-stats/CodingPlanUsagePanel.tsx\``.
- ZC-UIP `UI_PLUGIN.md` (root); ZC-UIP-EN `UI_PLUGIN.en.md` (root).
- ZC-DOC-UI `docs/ui/<name>.md`, cited as `ZC-DOC-UI/zai-themes.md` and so on.
- ZC-DOC `docs/<name>.md` outside `docs/ui`, cited by path, for example
  `docs/specs/gen-ui-styles.md`, `docs/settings-narrow-layout.md`,
  `docs/usage-remaining-refresh-policy.md`.
- ZC-THEME `packages/ui/src/useTheme.ts`; ZC-FONTSIZE
  `packages/ui/src/lib/uiFontSize.ts`.
- ZC-I18N `packages/ui/src/i18n/locales/zh-CN.ts` and `en-US.ts` (the UI
  strings of 7.1.10).
- ZC-GENUI the Gen UI kit,
  `apps/zcode-cli/packages/visualize-plugin/skills/visualize/` (`SKILL.md`,
  `assets/visualize.css`, `LICENSE.md`).
- Dependencies ZCode's own stylesheet builds on, fetched 2026-11-27 from unpkg
  at the version pinned in `pnpm-lock.yaml`, read as text: TW
  `tailwindcss@4.2.2` `theme.css` and `preflight.css`; SHADCN `shadcn@4.1.1`
  `dist/tailwind.css` (the target of `@import "shadcn/tailwind.css"`); TWA
  `tw-animate-css@1.4.0` `dist/tw-animate.css`.

## 1. Design tokens

### 1.1 Where the tokens live and how a theme is applied

- Every token ZCode defines is a CSS custom property, declared in one Tailwind
  v4 `@theme` block per theme in ZC-CSS, so each is usable both as
  `var(--color-…)` and as a Tailwind utility (`bg-background`,
  `text-foreground-subtle`, `border-border`, `rounded-lg`, `shadow-md`). The
  four blocks are `:root` (lines 254–456, fallback light), `.dark` (458–634,
  fallback dark), `.theme-zai-light` (636–800) and `.theme-zai-dark` (802–966).
  A few non-theme tokens sit in a plain `:root` block at lines 89–97.
- Only Zai Light and Zai Dark are user-reachable. `applyTheme()` in ZC-THEME
  toggles the class `dark` on `<html>` together with `theme-zai-light` or
  `theme-zai-dark`; legacy `light` and `dark` preferences are rewritten to
  `zai-light` and `zai-dark`; `system` picks one of the two; with nothing
  stored the default is `zai-dark` [ZC-THEME lines 58–70, 86][high].
  ZC-DOC-UI/zai-themes.md: "主题菜单不再暴露原生 light / dark 入口" (the theme
  menu no longer exposes the native light / dark entries) [high].
- Because all three selectors have equal specificity and sit on the same
  element, a token missing from the Zai block falls through to `.dark` (Zai
  Dark only) and then to `:root`. Section 1.3 lists the ones that matter.
- References between tokens resolve on `<html>`: `--color-icon-blue` is declared
  as `var(--color-terminal-bright-blue)` in `:root` and picks up the Zai value
  of the terminal token.

### 1.2 Colour: Zai Light and Zai Dark

Values are quoted exactly as ZC-CSS has them. `rgba(13 13 13 / x)`-style
translucency is ZCode's own way of writing the neutral greys, not an accident.

Surfaces [ZC-CSS 640–688, 717–724, 765–770, 805–846, 882–889, 931–936][high]:

| Token | Role (ZC-DS 6.4) | Zai Light | Zai Dark |
|---|---|---|---|
| `--color-background` | page and app workspace | `#f8f8f8` | `#161616` |
| `--color-background-win-alt` | Windows, Linux and Web window shell | `#ececee` | `#2b2b2b` |
| `--color-background-alt` | alternate page region | `color-mix(in oklab, var(--color-background) 70%, transparent)` | `color-mix(in oklab, var(--color-background-win-alt) 60%, transparent)` |
| `--color-header` | structural header | `#ffffff` | `#202020` |
| `--color-panel` | structural panel | `#ffffff` | `#202020` |
| `--color-sidebar` | sidebar | `#f0f0f0` | `#161616` |
| `--color-surface` | low-elevation container | `rgba(13, 13, 13, 0.03)` | `rgba(255, 255, 255, 0.05)` |
| `--color-surface-hover` | hover on a surface | `rgba(13, 13, 13, 0.05)` | `rgba(255, 255, 255, 0.1)` |
| `--color-card` | content card | `#ffffff` | `#2b2b2b` |
| `--color-card-selected` | selected card | `var(--color-input)`, i.e. `#ffffff` | `var(--color-input)`, i.e. `#2b2b2b` |
| `--color-card-border` | card border | `var(--color-border)` | `var(--color-border)` |
| `--color-popover` | dialog, popover, floating panel | `#ffffff` | `#2b2b2b` |
| `--color-popover-foreground` | text on a popover | `var(--color-foreground)` | `var(--color-foreground)` |
| `--color-popover-header` | popover header | `#f8f8f8` | `#202020` |
| `--color-popover-border` | popover border | `var(--color-border)` | `var(--color-border)` |
| `--color-menu` | dropdown and menu surface | `#ffffff` | `#2b2b2b` |
| `--color-menu-hover` | menu item hover | `#f0f0f0` | `#363636` |
| `--color-input` | editable field | `#ffffff` | `#2b2b2b` |
| `--color-input-focused` | focused editable field | `var(--color-input)`, i.e. unchanged | `var(--color-input)`, i.e. unchanged |
| `--color-toast` | toast shell | `#ffffff` | `#2b2b2b` |
| `--color-tab` | inactive tab background | `#f0f0f0` | `#202020` |
| `--color-tab-active` | active tab background | `#ffffff` | `#161616` |
| `--color-tab-border` | tab divider | `var(--color-border)` | `var(--color-border)` |
| `--color-user-message-bubble` | user chat bubble | `rgba(13, 13, 13, 0.05)` | `rgba(255, 255, 255, 0.08)` |

Text [ZC-CSS 734–739, 899–904][high]:

| Token | Role | Zai Light | Zai Dark |
|---|---|---|---|
| `--color-foreground` | text primary | `var(--color-neutral-900)` | `var(--color-neutral-100)` |
| `--color-foreground-subtle` | text secondary | `color-mix(in oklab, var(--color-neutral-900) 70%, transparent)` | `color-mix(in oklab, var(--color-neutral-300) 60%, transparent)` |
| `--color-foreground-subtlest` | text tertiary | `color-mix(in oklab, var(--color-neutral-900) 40%, transparent)` | `color-mix(in oklab, var(--color-neutral-300) 30%, transparent)` |
| `--color-foreground-inverse` | text on dark, branded or state fills | `#ffffff` | `#000000` |
| `--color-remote-foreground-muted` | readable secondary text in remote, sidebar and settings surfaces | `#595959` | `#b3b3b3` |
| `--lucide-subtlest-opacity` | opacity the Lucide plugin applies to tertiary icons | `0.4` | `0.3` |

`neutral-900`, `neutral-100` and `neutral-300` are Tailwind 4.2.2 palette steps
that ZCode does not override: `oklch(20.5% 0 0)`, `oklch(97% 0 0)`,
`oklch(87% 0 0)` [TW][high]; section 1.5 gives the hex I computed from them.

Border, interaction and brand [ZC-CSS 643, 652–658, 672–676, 722–724, 808, 817–823, 837–841, 887–889][high]:

| Token | Zai Light | Zai Dark |
|---|---|---|
| `--color-border` | `rgba(13, 13, 13, 0.1)` | `rgba(255, 255, 255, 0.1)` |
| `--color-border-hover` | `rgba(13, 13, 13, 0.15)` | `rgba(255, 255, 255, 0.15)` |
| `--color-input-border` | `var(--color-border)` | `var(--color-border)` |
| `--color-input-border-hover` | `var(--color-border-hover)` | `var(--color-border-hover)` |
| `--color-input-border-focused` | `var(--color-border-hover)` | `var(--color-border-hover)` |
| `--color-hover` | `rgba(13, 13, 13, 0.05)` | `rgba(255, 255, 255, 0.05)` |
| `--color-selected` | `rgba(13, 13, 13, 0.05)` | `rgba(255, 255, 255, 0.1)` |
| `--color-brand` | `#000000` | `#ffffff` |
| `--color-primary` | `#000000` | `#ffffff` |
| `--color-primary-foreground` | `#ffffff` | `#000000` |
| `--color-secondary` | `#e6e6e6` | `#363636` |
| `--color-accent` | `#ebf4ff` | `#001d3d` |
| `--color-icon-blue` | `#0066dd` (via `--color-terminal-bright-blue`) | `#80beff` |
| `--color-icon-purple` | `#9e77ed` (via `--color-terminal-bright-magenta`) | `#a888f2` |
| `--color-tag` | `#e6e6e6` | `#363636` |
| `--color-markdown-inline-code` | `var(--color-tag)` | `var(--color-tag)` |

Focus ring. There is no separate accent ring colour in the Zai themes. The
token is `--color-input-border-focused`, which both Zai themes set to
`--color-border-hover` (15 % neutral); inputs therefore focus by darkening
their 1px border from 10 % to 15 % and keep their fill, and controls that draw
a ring use it at 30 % alpha (`focus-visible:ring-2
focus-visible:ring-input-border-focused/30` on Switch and Checkbox, section 2)
[ZC-CSS 676, 841][ZC-C/input.tsx][ZC-C/switch.tsx][high]. In the fallback
themes the same token is `var(--color-brand)` (sky-400 light, sky-500 dark)
[ZC-CSS 329, 502][high], which is what a ZCode build shows only if the Zai
class is absent.

Semantic status [ZC-CSS 725–756, 890–922][high]:

| Token | Zai Light | Zai Dark |
|---|---|---|
| `--color-success` | `#1e8a3e` | `#46bf72` |
| `--color-success-foreground` | `#ffffff` | `#000000` |
| `--color-success-surface` | `#eaf7ee` | `rgba(70, 191, 114, 0.16)` |
| `--color-success-surface-foreground` | `#166b32` | `#87d9a4` |
| `--color-warning` | `#e07b00` | `#ff8a30` |
| `--color-warning-foreground` | `#ffffff` | `#000000` |
| `--color-warning-surface` | `color-mix(in srgb, var(--color-warning) 12%, transparent)` | `color-mix(in srgb, var(--color-warning) 16%, transparent)` |
| `--color-warning-surface-foreground` | `#914e00` | `#ffa159` |
| `--color-destructive` | `#e03131` | `#ff5c5c` |
| `--color-destructive-foreground` | `#ffffff` | `#ffffff` |
| `--color-destructive-surface` | `color-mix(in srgb, var(--color-destructive) 10%, transparent)` | `color-mix(in srgb, var(--color-destructive) 16%, transparent)` |
| `--color-destructive-surface-foreground` | `#b42020` | `#ff8585` |
| `--color-idle-task` | `#9e77ed` | `#7b5ce5` |
| `--color-idle-task-surface` | `#f5f3ff` | `#160d38` |
| `--color-progress-surface` | `var(--color-blue-50)` | `rgba(70, 130, 240, 0.16)` |
| `--color-progress-surface-foreground` | `var(--color-blue-700)` | `var(--color-blue-300)` |
| `--color-interaction-confirmation-surface` | `#eaf7ee` | `rgba(70, 191, 114, 0.16)` |
| `--color-interaction-confirmation-foreground` | `#166b32` | `#87d9a4` |
| `--color-interaction-ask-surface` | `#ebf4ff` | `#001d3d` |
| `--color-interaction-ask-foreground` | `#0066dd` | `#80beff` |
| `--color-interaction-ask-fill` | `rgba(70, 191, 114, 0.2)` | `rgba(70, 191, 114, 0.24)` |
| `--color-diff-added` / `-foreground` | `#1e8a3e` / `#ffffff` | `#46bf72` / `#000000` |
| `--color-diff-removed` / `-foreground` | `#e03131` / `#ffffff` | `#ff5c5c` / `#000000` |

A `*-surface` token is the translucent chip and banner fill; the comment at
ZC-CSS 910 explains the dark destructive foreground: it stays `#ffffff`
because "Zai Dark 曾把 destructive 前景设为黑色，与红色危险按钮的固定白字设计冲突".

Overlays and highlights [ZC-CSS 653–654, 765–770, 818–819, 931–936][high]:
`--color-tooltip` `#f0f0f0` / `#2b2b2b`; `--color-tooltip-foreground` `#0d0d0d`
/ `#f8f8f8`; `--color-tooltip-tag` `#e6e6e6` / `#363636`;
`--color-tooltip-tag-foreground` `#5c5c5c` / `#adadad`; `--color-toast`
`#ffffff` / `#2b2b2b`; `--color-find-highlight` `#fff4eb` / `#542500`;
`--color-find-highlight-active` `#ffb26b` / `#ff8a30`.

Feature-scoped colours in the same two blocks, for completeness
[ZC-CSS 644–651, 677–716, 757–764, 771–799, 809–816, 842–881, 923–930,
937–965][high]:

- Chart series, `--color-usage-chart-1` … `-6`: light `#0b7fff`, `#1e8a3e`,
  `#9e77ed`, `#e03131`, `#e07b00`, `#0aa7a7`; dark `#4099ff`, `#46bf72`,
  `#7b5ce5`, `#ff5c5c`, `#ff8a30`, `#42c8c8`.
- Context breakdown, `--color-context-breakdown-1` … `-7`: light `#0b7fff`,
  `#338fff`, `#5ca7ff`, `#85bbff`, `#acd0ff`, `#c8ddff`, `#e0ecff`; dark
  `#4099ff`, `#66adff`, `#80beff`, `#9dceff`, `#b9ddff`, `#d0e8ff`, `#e4f1ff`.
- Usage heatmap, `--color-usage-heatmap-0` … `-4`: light `#0b7fff` mixed at 0,
  18, 36, 58 % into `--color-surface`, then `#0066dd` at 82 %; dark `#4099ff` at
  0, 24, 42, 62 %, then `#80beff` at 78 %.
- Terminal ANSI, `--color-terminal-*`: light red `#e03131`, green `#1e8a3e`,
  yellow `#e07b00`, blue `#0b7fff`, magenta `#9e77ed`, cyan `#0aa7a7`, black
  `#5c5c5c`, white `#adadad`, bright-black `#888888`, bright-blue `#0066dd`,
  bright-white `#0d0d0d`, the rest equal to their normal step; dark red
  `#ff5c5c`, green `#46bf72`, yellow `#ff8a30`, blue `#4099ff`, magenta
  `#7b5ce5`, cyan `#42c8c8`, black `#363636`, white `#adadad`, bright-black
  `#747474`, bright-red `#ff9999`, bright-green `#87d9a4`, bright-yellow
  `#ffb26b`, bright-blue `#80beff`, bright-magenta `#a888f2`, bright-cyan
  `#8ee5e5`, bright-white `#f8f8f8`.
- Git status, `--color-git-*`: light modified `#e07b00`, added `#1e8a3e`,
  deleted `#e03131`, renamed `#0b7fff`, untracked `#1e8a3e`, descendant
  `#e07b00`; dark `#ff8a30`, `#46bf72`, `#ff5c5c`, `#4099ff`, `#46bf72`,
  `#ff8a30`.
- Model trajectory, `--color-trajectory-*`: light user `#2563eb`, assistant
  `#0f766e`, reasoning `#7c3aed`, tool-call `#d97706`, tool-result `#0284c7`;
  dark `#60a5fa`, `#2dd4bf`, `#a78bfa`, `#f59e0b`, `#38bdf8`.
- Workflow timeline, `--color-workflow-rule` `rgba(13, 13, 13, 0.055)` /
  `rgba(255, 255, 255, 0.065)`, `--color-workflow-trace` `rgba(13, 13, 13, 0.3)`
  / `rgba(255, 255, 255, 0.35)`, `--color-workflow-trace-strong`
  `rgba(13, 13, 13, 0.55)` / `rgba(255, 255, 255, 0.6)`.
- Remote type labels (surface, foreground, border): SSH light `#ebf4ff`,
  `#0867ce`, `#bad9ff`, dark `rgba(64, 153, 255, 0.16)`, `#8fc0ff`,
  `rgba(64, 153, 255, 0.42)`; WSL light `#eaf7ee`, `#166b32`, `#b7e0c2`, dark
  `rgba(70, 191, 114, 0.16)`, `#87d9a4`, `rgba(70, 191, 114, 0.42)`; Docker
  light `#f2efff`, `#6047b4`, `#d4caff`, dark `rgba(159, 132, 255, 0.16)`,
  `#bfaaff`, `rgba(159, 132, 255, 0.42)`.
- Mention nodes (background, hover, foreground): file light
  `rgba(26, 112, 184, 0.1)`, `rgba(26, 112, 184, 0.16)`, `#1a70b8`; skill
  `rgba(116, 83, 176, 0.1)`, `rgba(116, 83, 176, 0.16)`, `#7453b0`; command
  `rgba(86, 98, 112, 0.1)`, `rgba(86, 98, 112, 0.16)`, `#566270`; subagent
  `rgba(111, 122, 47, 0.1)`, `rgba(111, 122, 47, 0.16)`, `#6f7a2f`; session
  `rgba(20, 128, 122, 0.1)`, `rgba(20, 128, 122, 0.16)`, `#14807a`; plugin
  `rgba(184, 122, 26, 0.1)`, `rgba(184, 122, 26, 0.16)`, `#b87a1a`. Dark:
  `rgba(112, 174, 224, 0.16)` / `0.22` / `#8fc5ef`;
  `rgba(166, 137, 218, 0.16)` / `0.22` / `#bda5e6`; `rgba(154, 166, 180, 0.14)`
  / `0.2` / `#b5c0cc`; `rgba(183, 189, 117, 0.16)` / `0.22` / `#c8cd90`;
  `rgba(104, 196, 188, 0.16)` / `0.22` / `#93d8d2`; `rgba(224, 174, 112, 0.16)`
  / `0.22` / `#efc58f`.
- Paid-plan badge `--color-plugin-paid-plan-badge` / `-foreground`: `#ffe3c8` /
  `#4b280f` light, `#5a341b` / `#ffd8b8` dark. Animated text
  `--animated-gradient-text-strong` / `-soft`: `rgba(13, 13, 13, 1)` / `rgba(13,
  13, 13, 0.22)` light, `rgba(255, 255, 255, 1)` / `rgba(255, 255, 255, 0.22)`
  dark.

### 1.3 Tokens the Zai blocks do not set

These reach the screen through the fallback blocks [ZC-CSS 89–97, 280–456,
458–634][high]:

- `--color-workspace-admission-unread`: `var(--color-sky-500)` in Zai Light,
  `var(--color-sky-400)` in Zai Dark; `--color-resize-handle` has the same two
  values. `sky-500` is `oklch(68.5% 0.169 237.323)`, `sky-400`
  `oklch(74.6% 0.16 232.661)` [TW].
- `--color-voice-input-surface` / `--color-voice-input-wave`: `#e0f2fe` /
  `#0284c7` light, `#082f49` / `#7dd3fc` dark.
- `--color-remote-continuity-panel` family, dark in both themes: `#202124`,
  `#2c2d30`, `#f8f8f8`, `#a7a7ad`.
- `--color-feedback-privacy-hint`: `var(--color-yellow-600)` light,
  `var(--color-yellow-300)` dark (declared in the Zai blocks, but the values are
  Tailwind steps).

### 1.4 The fallback themes

`:root` and `.dark` are "fallback foundations" that no theme menu reaches
(ZC-DS 6.3). They are built from Tailwind palette steps instead of hex:
background `var(--color-neutral-50)` / `var(--color-neutral-900)`; sidebar
`var(--color-neutral-100)` / `var(--color-neutral-950)`; card, popover, menu
and input `var(--color-white)` / `var(--color-neutral-800)` (menu `neutral-950`,
input-focused `neutral-950`); brand and primary `var(--color-sky-400)` /
`var(--color-sky-500)` and `var(--color-neutral-950)` / `var(--color-neutral-50)`;
border `color-mix(in oklab, var(--color-neutral-950) 10%, transparent)` /
`color-mix(in oklab, var(--color-neutral-50) 10%, transparent)`; success
`green-600` / `green-500`; warning `yellow-600` / `yellow-500`; destructive
`red-600` / `red-500` [ZC-CSS 280–456, 458–634][high]. A phone UI styled on
ZCode should take the Zai values, not these.

### 1.5 Resolved values and contrast (my arithmetic, not ZCode's)

ZCode ships translucent neutrals and oklch steps rather than flat hex. For a
native phone UI the designer needs the blended result. I converted the Tailwind
steps to sRGB and blended the translucent tokens over the Zai backgrounds with
my own script (kept outside the clone; it reproduces Tailwind's published hex
for the steps it covers, e.g. `sky-600` `#0084d1`, the value the ZCode comment
at ZC-CSS 288 also quotes) [high for the inputs, medium for the output: a
browser's oklch conversion may differ in the last digit].

| Token | Zai Light, resolved | Zai Dark, resolved |
|---|---|---|
| `--color-foreground` | `#171717` | `#f5f5f5` |
| `--color-foreground-subtle` on the page / card / sidebar | `#5a5a5a` / `#5d5d5d` / `#585858` | `#888888` / `#909090` / `#8c8c8c` |
| `--color-foreground-subtlest` on the page / card | `#9e9e9e` / `#a2a2a2` | `#4f4f4f` / `#5e5e5e` |
| `--color-border` on the page / card | `#e0e0e0` / `#e7e7e7` | `#2d2d2d` / `#404040` |
| `--color-border-hover` on the page / card | `#d5d5d5` / `#dbdbdb` | `#393939` / `#4b4b4b` |
| `--color-hover` and `--color-selected` on the card | `#f3f3f3` | `#2d2d2d` (hover is 5 %: `#222222`) |
| `--color-surface` on the card | `#f8f8f8` | `#222222` |
| `--color-warning-surface` on the card | `rgba(224, 123, 0, 0.12)`, looks `#fbefe0` | `rgba(255, 138, 48, 0.16)`, looks `#4d3a2c` |
| `--color-destructive-surface` on the card | `rgba(224, 49, 49, 0.1)`, looks `#fceaea` | `rgba(255, 92, 92, 0.16)`, looks `#4d3333` |
| `--color-progress-surface` / `-foreground` | `#eff6ff` / `#1447e6` | `rgba(70, 130, 240, 0.16)` / `#8ec5ff` |
| `--color-workspace-admission-unread` | `#00a6f4` | `#00bcff` |

WCAG contrast of the pairs ZCode actually puts together, computed the same way:

- Zai Light: primary text 15.7:1 to 17.9:1; secondary 6.2:1 to 6.6:1; tertiary
  2.5:1. `--color-remote-foreground-muted` `#595959` is 6.6:1 on the page and
  7.0:1 on a card. White on `--color-warning` `#e07b00` is 3.00:1; white on
  `--color-success` `#1e8a3e` is 4.41:1; white on `--color-destructive`
  `#e03131` is 4.51:1. The surface pairs pass: `#914e00` on the warning surface
  5.63:1, `#b42020` on the destructive surface 5.73:1, `#166b32` on the success
  surface 5.98:1.
- Zai Dark: primary text 13.0:1 to 16.6:1; secondary 4.46:1 on a card (`#2b2b2b`)
  and 4.85:1 to 5.10:1 elsewhere; tertiary 2.2:1. White on `--color-destructive`
  `#ff5c5c` is 3.03:1; black on success is 8.96:1 and on warning 8.93:1. Surface
  pairs on the page: warning 6.93:1, destructive 6.26:1, success 8.21:1.

What this means for a phone screen: tertiary text (`--color-foreground-subtlest`)
is decorative by WCAG terms in both themes and should carry placeholders, not
facts; the solid warning fill cannot carry small white text; the `*-surface` plus
`*-surface-foreground` pairs are the safe way to show a status in words, which
is also what ZC-DS 6.4 prescribes.

### 1.6 Typography

Font families [ZC-CSS 174–186, 229–250, 255–259][TW][high]:

- `font-sans` is not set by ZCode except for a Japanese interface; it is
  Tailwind's default `ui-sans-serif, system-ui, sans-serif, 'Apple Color Emoji',
  'Segoe UI Emoji', 'Segoe UI Symbol', 'Noto Color Emoji'`. So the UI face is
  the platform system font: SF Pro on macOS and iOS, Segoe UI on Windows, the
  system sans on Linux and Android. No webfont is shipped for interface text.
- `font-mono` is overridden: `ui-monospace, SFMono-Regular, Menlo, Monaco,
  Consolas, "Liberation Mono", "Courier New", "Microsoft YaHei UI", "Microsoft
  YaHei", "PingFang SC", "Noto Sans CJK SC", monospace`, with Japanese and
  Korean variants under `:root:lang(ja)` and `:root:lang(ko)`.
- `:root:lang(ja)` puts two local-only faces, "ZCode Han JP" and "ZCode Han SC",
  in front of `system-ui` so that Han characters pair correctly
  (ZC-DOC-UI/ja-locale-han-font-pairing.md).

Type scale [ZC-CSS 92, 261–277][ZC-FONTSIZE][high]. The scale is one variable,
`--ui-font-size`, default `14px`, set by the Appearance setting between `12px`
and `20px` inclusive (`DEFAULT_UI_FONT_SIZE_PX = 14`, `MIN_UI_FONT_SIZE_PX = 12`,
`MAX_UI_FONT_SIZE_PX = 20`, rounded to an integer). No `--text-ui-*--line-height`
token exists for the scale; only the two settings titles carry one.

| Token | Utility | Formula | Default | Line-height |
|---|---|---|---|---|
| `--text-ui-settings-title` | `text-ui-settings-title` | `calc(var(--ui-font-size) + 10px)` | 24px | `calc(4 / 3)`, 32px |
| `--text-ui-settings-title-lg` | `lg:text-ui-settings-title-lg` | `calc(var(--ui-font-size) + 16px)` | 30px | `1.2`, 36px |
| `--text-ui-xl` | `text-ui-xl` | `calc(var(--ui-font-size) + 4px)` | 18px | none set |
| `--text-ui-lg` | `text-ui-lg` | `calc(var(--ui-font-size) + 2px)` | 16px | none set |
| `--text-ui-base` | `text-ui-base` | `var(--ui-font-size)` | 14px | none set |
| `--text-ui-caption` | `text-ui-caption` | `calc(var(--ui-font-size) - 1px)` | 13px | none set |
| `--text-ui-sm` | `text-ui-sm` | `calc(var(--ui-font-size) - 2px)` | 12px | none set |
| `--text-ui-xs` | `text-ui-xs` | `calc(var(--ui-font-size) - 4px)` | 10px | none set |
| `--text-ui-2xs` | `text-ui-2xs` | `calc(var(--ui-font-size) - 5px)` | 9px | none set; graph axis furniture only |
| `--text-mobile-input-safe` | `text-mobile-input-safe` | fixed | 16px | none set; iOS focus-zoom guard |

Line-height and weight are separate utilities, not part of the token:

- "none set" means the element inherits `line-height: 1.5` from Tailwind's
  preflight on `html` [TW preflight.css lines 28–30][high]: 14px text sits on a
  21px line.
- The `/relaxed` modifier, as in `text-ui-base/relaxed`, sets `--leading-relaxed`
  `1.625` [TW][high]: 22.75px at the default size. It is the commonest
  combination in controls (section 2). Other Tailwind leading tokens, unscaled
  by ZCode: `leading-tight` 1.25, `leading-snug` 1.375, `leading-normal` 1.5,
  `leading-relaxed` 1.625, `leading-loose` 2; `leading-none` is 1 and `Label`
  uses it.
- Weights are Tailwind's: `font-normal` 400, `font-medium` 500, `font-semibold`
  600, up to `font-black` 900. ZC-DS says "Prefer `font-medium` for headings and
  labels". In the primitives, `Label`, `CardTitle`, `Badge` and the tab trigger
  are `font-medium`; `Button` and `Input` set no weight and inherit 400
  (section 2).
- Letter spacing: Tailwind defaults (`tracking-tight` -0.025em …
  `tracking-wider` 0.05em); ZCode adds only `--tracking-wf-label: 0.09em` for
  the workflow graph.

Roles (ZC-DS 6.6, restated for convenience): `text-ui-base` is body copy,
buttons, section titles; `text-ui-sm` secondary copy, helper text, tooltip copy;
`text-ui-xs` badges, counters, very weak metadata; `text-ui-caption` compact
supporting copy; `text-ui-lg` and `text-ui-xl` reading headings; monospace for
paths, commands, identifiers and hashes, usually at `text-ui-base`.

### 1.7 Spacing

ZCode does not define a spacing scale of its own; it uses Tailwind's
`--spacing: 0.25rem` [TW][high], so one unit is 4px at the default root size
(`p-1` 4px, `p-1.5` 6px, `p-2` 8px, `px-2.5` 10px, `p-3` 12px, `p-4` 16px, `p-6`
24px). The rhythm ZC-DS 6.7 names: `4px` tight icon/text spacing; `8px` compact
control padding and inline gaps; `12px` dense list items and menu rows; `16px`
standard card and panel padding; `20px` to `24px` larger sections and dialog
interiors [high].

### 1.8 Radius

ZCode does not override Tailwind's radius scale either [TW lines 397–404][high]:
`--radius-xs` `0.125rem` (2px), `--radius-sm` `0.25rem` (4px), `--radius-md`
`0.375rem` (6px), `--radius-lg` `0.5rem` (8px), `--radius-xl` `0.75rem` (12px),
`--radius-2xl` `1rem` (16px), `--radius-3xl` `1.5rem` (24px), `--radius-4xl`
`2rem` (32px); `rounded-full` is a pill or circle. The largest rounded
containers in ZCode's own CSS are hard-coded: the composer layout
`border-radius: 32px` and the user bubble `border-radius: 24px` (with
`border-top-right-radius: 12px` when `corner-shape: squircle` is unsupported)
[ZC-CSS 2428–2451][high]; scroll thumbs and lamp glows use `9999px`.
Which radius goes on which element is a rule, not a token; section 3.4 gives it.

### 1.9 Shadows and elevation

ZCode defines two shadows of its own and otherwise uses Tailwind's [ZC-CSS 90–91,
637][TW lines 406–412][high]:

| Name | Value | Where |
|---|---|---|
| `--shadow-status-panel` | `0 4px 20px rgb(0 0 0 / 8%)` | composer status popover, all themes |
| `--shadow-composer-soft` | Zai Light `0 1px 3px rgb(0 0 0 / 4%), 0 6px 18px rgb(0 0 0 / 4%)`; every other theme `0 0 #0000` (none) | composer shell |
| `shadow-2xs` | `0 1px rgb(0 0 0 / 0.05)` | Tailwind |
| `shadow-xs` | `0 1px 2px 0 rgb(0 0 0 / 0.05)` | Tailwind |
| `shadow-sm` | `0 1px 3px 0 rgb(0 0 0 / 0.1), 0 1px 2px -1px rgb(0 0 0 / 0.1)` | Tailwind |
| `shadow-md` | `0 4px 6px -1px rgb(0 0 0 / 0.1), 0 2px 4px -2px rgb(0 0 0 / 0.1)` | menus, popovers, dialogs (ZC-DS 6.11) |
| `shadow-lg` | `0 10px 15px -3px rgb(0 0 0 / 0.1), 0 4px 6px -4px rgb(0 0 0 / 0.1)` | toast, important floating cards (ZC-DS 6.11) |
| `shadow-xl` | `0 20px 25px -5px rgb(0 0 0 / 0.1), 0 8px 10px -6px rgb(0 0 0 / 0.1)` | Tailwind |
| `shadow-2xl` | `0 25px 50px -12px rgb(0 0 0 / 0.25)` | Tailwind |

Shadows are not re-tuned per theme: the same black shadow is used in Zai Dark.

### 1.10 Motion

ZCode declares no global duration or easing token. What exists [high unless
marked]:

- Tailwind defaults, which therefore govern every `transition-*` utility:
  `--default-transition-duration: 150ms`, `--default-transition-timing-function:
  cubic-bezier(0.4, 0, 0.2, 1)`, plus `--ease-in: cubic-bezier(0.4, 0, 1, 1)`,
  `--ease-out: cubic-bezier(0, 0, 0.2, 1)`, `--ease-in-out: cubic-bezier(0.4, 0,
  0.2, 1)` [TW lines 434–436, 492–493]. The primitives use `transition-colors`
  most (14 of the files under `components/ui`), `transition-opacity`,
  `transition-transform` and, for overlays, `duration-100` [ZC-C; counted with
  grep][medium for the count].
- Overlay entrance and exit come from TWA: `animate-in` is `enter` at
  `var(--tw-animation-duration, var(--tw-duration, .15s))` with `ease`, so 150ms
  unless a `duration-*` utility is given; `fade-in-0` starts at opacity 0,
  `zoom-in-95` at scale 0.95, `slide-in-from-top-2` at translateY(-0.5rem). The
  Select panel combines them with `duration-100` (ZC-C/select.tsx line 106).
- Streaming text tokens in ZC-CSS 1199–1204: `--zcode-reveal-duration: 300ms`,
  `--zcode-reveal-ease: ease-out`, `--zcode-enter-duration: 260ms`,
  `--zcode-enter-ease: cubic-bezier(0.16, 1, 0.3, 1)`. The comment explains the
  choice under the heading "DESIGN.md 的 Motion 要求 fast / low-drama".
- One-off curves in ZC-CSS: draft prompt waterfall `260ms
  cubic-bezier(0.22, 1, 0.36, 1)`; turn navigator `180ms ease-out`; collapsible
  close `300ms ease-in-out`; reaction pop `450ms cubic-bezier(0.34, 1.56, 0.64,
  1)` with particles `560ms cubic-bezier(0.16, 1, 0.3, 1)` after `60ms`; alarm
  ring `600ms ease-in-out` infinite; update charge sweep `1.15s
  cubic-bezier(0.65, 0, 0.35, 1)`; breathing states `900ms` and `1.8s`
  `ease-in-out` infinite.
- The dynamic-workflow timeline is the only feature with a named motion scale,
  scoped under `.wf-motion` (ZC-CSS 1657–1665): `--wf-t-fast: 120ms`,
  `--wf-t-base: 160ms`, `--wf-t-enter: 200ms`, `--wf-t-ink: 320ms`,
  `--wf-ease: cubic-bezier(0.22, 0.61, 0.36, 1)`, `--wf-beat: 1.6s`.
- Eleven files under `packages/ui/src` drive animation with the `motion`
  library; the durations I counted there are `150` and `200`, `280` and `420`
  (milliseconds, for special effects), and fractions of a second for ambient
  loops [grep; medium].
- Every animation in ZC-CSS has a `prefers-reduced-motion: reduce` branch that
  removes it [high].

For a phone screen the defensible reading is: colour and opacity transitions
of 150ms with `cubic-bezier(0.4, 0, 0.2, 1)`; overlays enter in 100ms to 150ms
by fading and scaling from 0.95; nothing bounces except the one like/dislike
reaction.

### 1.11 Z-index layers

There is no named layer token; the primitives use bare Tailwind numbers
[grep over `packages/ui/src`; high for the classes, medium for the grouping]:

| Layer | Value | Used by |
|---|---|---|
| in-flow stacking | `z-0`, `z-10`, `z-20`, `z-30`, `z-40` | content above siblings (57, 29, 15 and 8 uses of each) |
| overlays | `z-50` | dialog, alert dialog, popover, hover card, tooltip |
| interactive menus | `z-[60]` | dropdown menu, context menu, Select panel; the comment at ZC-C/select.tsx 105: "可操作的 Select 必须高于 z-50 tooltip，避免提示遮住选项" |
| odd ones | `z-[61]`, `z-[100]`, `z-[9998]` | one use each |
| toast | `z-[9999]` | toast viewport and items |

So a tooltip (50) sits under an open menu (60) and everything sits under a
toast (9999). ZC-DS 6.10 states the same rule in words.

### 1.12 Tokens the components name that the theme never defines

Several primitives still carry class names from upstream shadcn whose variables
exist nowhere in ZCode's stylesheet, in Tailwind's theme or in SHADCN [grep of
the whole tree for a definition; high]: `--color-ring`, `--color-muted`,
`--color-muted-foreground`, `--color-secondary-foreground`. The repository
knows: ZC-C/ai-elements/shimmer.tsx line 63 says "当前主题没有定义 ai-elements
默认依赖的 --color-muted-foreground". Classes affected: `ring-ring`,
`border-ring`, `outline-ring`, `text-muted-foreground`, `bg-muted`,
`text-secondary-foreground`, in `Textarea`, `RadioGroup`, `Tabs`, `Badge`,
`Progress` and about forty other files. A reader of section 2 should treat
those classes as inert, not as a style to copy, and take the focus and muted
colours from the tokens that do resolve: `--color-input-border-focused` for
focus, `--color-foreground-subtle` / `-subtlest` for muted text.

## 2. Component inventory

### 2.1 What exists, where, and what does not

- The primitives are shadcn-style React components on Radix (`radix-ui@1.4.3`),
  styled with Tailwind utility classes; `packages/ui/components.json` records
  `"style": "radix-mira"`, `"baseColor": "neutral"`, `"iconLibrary": "lucide"`
  [ZC-C/../components.json][high]. The class strings are the spec: there is no
  separate design file per component.
- Present in `packages/ui/src/components/ui/` (ZC-C): accordion, alert,
  alert-dialog, avatar, badge, button, button-group, card, carousel, chart,
  checkbox, collapsible, command, context-menu, dialog, dropdown-menu,
  hover-card, input, input-group, kbd, label, popover, progress, radio-group,
  resizable, scroll-area, select, separator, spinner, switch, tabs, textarea,
  toast, tooltip, plus previewers (code, diff, PDF, PPTX) that a phone UI will
  not need. `packages/ui/src/components/mobile-ui/bottom-sheet.tsx` is the one
  phone-specific primitive. `packages/ui/src/components/ai-elements/` is
  Vercel's AI Elements adapted by ZCode (file headers say so; Apache-2.0).
- Absent, so nothing to copy: sheet, skeleton, slider, table, toggle,
  toggle-group, breadcrumb, pagination, navigation-menu. Loading is a
  `LoaderCircle` spinner or `animate-pulse`; sliders are bespoke (section 2.13);
  tabs double as segmented controls (2.9).
- Below, Tailwind classes are quoted and px given at the default root size
  (`h-7` 28px, `px-2` 8px, `gap-1.5` 6px, `rounded-md` 6px, `rounded-lg` 8px,
  `rounded-xl` 12px, `rounded-2xl` 16px). Everything is [ZC-C/<file>][high]
  unless marked. Classes that name undefined tokens (section 1.12) are marked
  "(undefined)" and should be ignored.
- Global reset that affects every component [ZC-CSS 140–154][high]:
  `*:focus, *:focus-visible { outline: none !important; }` and the same for
  `box-shadow`, except the composer status popover. A visible focus style
  therefore exists only where a component sets one itself.

### 2.2 Button (`button.tsx`)

Base: `inline-flex shrink-0 items-center justify-center rounded-md border
border-transparent bg-clip-padding text-ui-base/relaxed whitespace-nowrap
transition-colors outline-none select-none disabled:pointer-events-none
disabled:opacity-50 aria-invalid:border-destructive aria-invalid:ring-2
aria-invalid:ring-destructive/20`.

| Variant | Rest | Hover | Expanded (`aria-expanded`) | Focus |
|---|---|---|---|---|
| `default` (primary) | `bg-primary text-primary-foreground` | `bg-primary/80` | same as rest | none set |
| `outline` | `border-border text-foreground` | `border-border-hover bg-input/50` | `bg-input/50` | none set |
| `secondary` | `bg-secondary text-foreground` | `bg-secondary/80` | `bg-secondary` | none set |
| `ghost` | `text-foreground` | `bg-hover` | `bg-hover` | none set |
| `destructive` | `bg-destructive text-destructive-foreground` | `bg-destructive/90` | `bg-destructive` | `border-destructive/40 ring-destructive/20` |
| `warning` | `bg-warning text-warning-foreground` | `bg-warning/90` | `bg-warning` | `border-warning/40 ring-warning/20` |
| `link` | `text-primary underline-offset-4` | underlined | n/a | none set |

| Size | Box | Radius | Padding | Icon |
|---|---|---|---|---|
| `xs` | `h-5` 20px | `rounded-sm` 4px | `px-2` 8px, `gap-1` | `size-2.5` 10px |
| `sm` | `h-6` 24px | `rounded-md` 6px | `px-2`, `gap-1`, `text-ui-base/relaxed` | `size-3` 12px |
| `default` | `h-7` 28px | `rounded-md` 6px | `px-2`, `gap-1`, `text-ui-base/relaxed` | `size-3.5` 14px |
| `lg` | `h-8` 32px | `rounded-lg` 8px | `px-2.5` 10px, `gap-1` | `size-4` 16px |
| `icon` | `size-7` 28px square | `rounded-md` | none | `size-4` |
| `icon-xs` | `size-5` 20px | `rounded-sm` | none | `size-2.5` |
| `icon-sm` | `size-6` 24px | `rounded-md` | none | `size-3` |
| `icon-md` | `size-7` 28px | `rounded-lg` | none | `size-4` |
| `icon-lg` | `size-8` 32px | `rounded-lg` | none | `size-4` |

- With an inline icon the padding on the icon side drops to `pl-1.5` / `pr-1.5`
  (6px; 8px on `lg`).
- Weight is not set, so a button label is regular (400) at 14px on a 22.75px
  line. Callers add `font-medium` when they want it (the toast action does).
- States the code has: rest, hover, expanded, disabled (50 % opacity, no
  pointer events), invalid (destructive border and 20 % ring). **There is no
  pressed (`active:`) state and no focus ring on the five everyday variants.**
  `aria-expanded` keeps the hover fill. Transition is colours only, 150ms.
- Where ZC-DS and the code disagree: ZC-DS 6.10 says buttons default to
  `rounded-lg`; the code's base is `rounded-md`, with `rounded-lg` on `lg`,
  `icon-md` and `icon-lg` and `rounded-sm` on `xs` and `icon-xs`. ZC-DS 6.9
  lists `warning` under nothing; the code has it.
- Touch target precedent: the destructive confirm dialog gives its two buttons
  `h-auto min-h-11` (44px) and `px-4` below the `sm:` breakpoint and `h-9`
  (36px) above it [ZC `packages/ui/src/ConfirmDialog.tsx` lines 190–204][high].

### 2.3 Input (`input.tsx`), Textarea (`textarea.tsx`), Label (`label.tsx`)

Input base: `w-full min-w-0 border border-input-border bg-input text-foreground
transition-colors outline-none placeholder:text-foreground-subtlest
hover:border-input-border-hover focus-visible:border-input-border-focused
focus-visible:bg-input-focused focus-visible:ring-0
disabled:pointer-events-none disabled:cursor-not-allowed disabled:opacity-50`
plus the invalid pair `border-destructive` / `ring-2 ring-destructive/20`.

| Size | Height | Radius | Padding | Type |
|---|---|---|---|---|
| `xs` | `h-5` 20px | `rounded-sm` | `px-2 py-0.5` | `text-ui-base` |
| `sm` | `h-6` 24px | `rounded-md` | `px-2 py-0.5` | `text-ui-base/relaxed` |
| `default` | `h-7` 28px | `rounded-md` | `px-2 py-0.5` | `text-ui-base` (`/relaxed` from `md:`) |
| `lg` | `h-8` 32px | `rounded-lg` | `px-3 py-1.5` | `text-ui-base` |

In the Zai themes an input is therefore a 28px white (light) or `#2b2b2b`
(dark) field with a 1px 10 % border that becomes 15 % on hover and on focus;
the fill does not change on focus (section 1.2). Placeholder text is tertiary.

Textarea (not migrated to ZCode tokens): `flex field-sizing-content min-h-16
w-full resize-none rounded-md border border-input bg-input/20 px-2 py-2
text-ui-base transition-colors outline-none placeholder:text-muted-foreground
(undefined) focus-visible:border-ring (undefined) focus-visible:ring-2
focus-visible:ring-ring/30 (undefined) disabled:cursor-not-allowed
disabled:opacity-50 aria-invalid:border-destructive aria-invalid:ring-2
aria-invalid:ring-destructive/20 md:text-ui-base/relaxed`. Useful from it:
minimum height 64px, radius 6px, padding 8px. Take border, fill, placeholder
and focus from `Input`, not from this file.

Label: `text-ui-base font-medium leading-none
peer-disabled:cursor-not-allowed peer-disabled:opacity-70`.

`input-group.tsx` composes them: shell `flex h-7 w-full min-w-0 items-center
rounded-md border border-input bg-input/20`, addons `py-2 text-ui-base/relaxed
font-medium text-muted-foreground (undefined)`, inner input `flex-1 rounded-none
border-0 bg-transparent`. The command palette search uses it.

### 2.4 Select (`select.tsx`)

Trigger base: `flex w-fit items-center justify-between gap-1.5 border
whitespace-nowrap transition-colors outline-none disabled:cursor-not-allowed
disabled:opacity-50 data-placeholder:text-foreground-subtlest`.

| Variant | Rest | Hover and focus |
|---|---|---|
| `input` (default) | `border-input-border bg-input text-foreground` | hover `border-input-border-hover`; focus `border-input-border-focused bg-input-focused ring-0` |
| `default` | `bg-primary text-primary-foreground` | `bg-primary/80` |
| `outline` | `border-border bg-transparent text-foreground` | `bg-input/50`; expanded `bg-selected` |
| `secondary` | `bg-secondary text-foreground` | `bg-secondary/80` |
| `ghost` | `bg-transparent text-foreground` | `bg-hover` |
| `destructive` | `bg-destructive text-destructive-foreground` | `bg-destructive/90` |

Sizes: `xs` `h-5 rounded-sm pl-2 pr-1`, `sm` `h-6 rounded-md`, `default` `h-7
rounded-md pl-2 pr-1 text-ui-base/relaxed`, `lg` `h-8 rounded-lg pl-3 pr-2`.
The chevron is `ChevronDownIcon size-3.5 text-foreground-subtle` (14px).

Panel (`SelectContent`): `relative z-[60] min-w-32 origin-(…) overflow-y-auto
rounded-lg border border-popover-border bg-menu p-1 text-foreground shadow-md
duration-100`, opens `fade-in-0 zoom-in-95` plus a 0.5rem slide from its side,
128px minimum width, height capped by the available space. Option stack: `flex
flex-col gap-0.5` (2px). Item: `relative flex min-h-7 w-full cursor-default
items-center gap-2 rounded-md px-2 py-1 text-ui-base/relaxed text-foreground`,
highlighted `bg-menu-hover text-foreground`, disabled
`text-foreground-subtlest` at full opacity, selected shown by `CheckIcon size-4
text-foreground-subtle` at the trailing edge (`right-2`). Label: `px-2 py-1.5
text-ui-base text-foreground-subtlest`. Separator: `my-1 h-px bg-border`. Rich
option (`SelectRichItem`): `min-h-13 gap-3 py-2 pr-8 pl-2`, an 18px icon slot
(`size-4.5`), title `text-ui-base`, description `text-ui-sm text-foreground-subtle`.

### 2.5 Switch (`switch.tsx`), Checkbox (`checkbox.tsx`), Radio (`radio-group.tsx`)

Switch: track `rounded-full p-px`, `default` 32×18px (`h-[18px] w-[32px]`),
`sm` 28×16px (`h-[16px] w-[28px]`); checked `bg-primary`, unchecked
`bg-primary/30`; thumb `rounded-full bg-primary-foreground`, 16px (`size-4`) or
14px (`size-3.5`), travels `translate-x-[calc(100%-2px)]` (14px or 12px) with
`transition-transform`; focus `ring-2 ring-input-border-focused/30`; disabled
`opacity-50`; invalid `ring-2 ring-destructive/20`; hit area extended 12px
sideways and 8px vertically by an `after:` pseudo-element (`after:-inset-x-3
after:-inset-y-2`). Transition on the track is `transition-all` (150ms). In the
Zai themes: on = black track with a white thumb (light) or white track with a
black thumb (dark); off = 30 % black or 30 % white track. No hover state.

Checkbox: `size-4` (16px) `rounded-sm border border-input-border bg-input
text-primary-foreground`; checked and indeterminate `border-primary bg-primary`;
check `Check size-3`, indeterminate `Minus size-3`; focus `ring-2
ring-input-border-focused/30`; disabled `opacity-50`; `transition-colors`; no
hover state.

Radio (not migrated): group `grid gap-2`; item `aspect-square h-4 w-4
rounded-full border border-border text-primary`, indicator a filled `Circle
h-2.5 w-2.5` (10px) in `text-primary`. Take focus styling from Checkbox.

### 2.6 Badge (`badge.tsx`)

`inline-flex h-5 w-fit shrink-0 items-center justify-center gap-1 overflow-hidden
rounded-full border border-transparent px-2 py-0.5 text-ui-xs font-medium
whitespace-nowrap transition-all`, child icons `size-2.5` (10px). So a pill,
20px tall, 8px side padding, 10px medium text. Variants: `default` `bg-primary
text-primary-foreground`; `secondary` `bg-secondary` (its foreground token is
undefined; use `text-foreground`); `destructive` `bg-destructive/10
text-destructive` (dark `bg-destructive/20`); `outline` `border-border
bg-input/20 text-foreground`; `ghost`; `link`.

ZCode's own status pills, seen in the quota UI, are closer to what a phone
screen needs:
- Sidebar plan badge: `min-w-0 max-w-20 shrink truncate rounded-full border
  border-border bg-surface px-1 py-px text-ui-xs font-medium leading-normal
  text-foreground-subtle` [ZC `packages/ui/src/WorkspaceSidebarFooterUsageSummary.tsx`
  502][high]: 1px 10 % border, 3 % surface fill, 10px medium secondary text.
- Audience tag: `rounded-full border border-border bg-surface px-2 py-0.5
  text-ui-xs font-medium leading-none text-foreground-subtle`
  [ZC `CodingPlanUsageRemainingPanel.tsx` 318][high].
- Attention badge: `h-5 border-transparent bg-success/14 px-2 text-ui-base
  font-medium text-success` (dark `bg-success/18`) [ZC `TaskListItem.tsx` 723].
- Task tag: `h-5 border-transparent bg-warning-surface px-2 text-ui-xs
  font-medium text-warning-surface-foreground` [ZC `TaskListItem.tsx` 452]:
  the `*-surface` plus `*-surface-foreground` pairing ZC-DS 6.4 prescribes.

### 2.7 Progress (`progress.tsx`) and ZCode's quota meters

Primitive: track `relative flex h-1 w-full items-center overflow-x-hidden
rounded-md bg-muted` (undefined, so no fill unless a caller passes one);
indicator `h-full rounded-full bg-primary transition-[width]`; indeterminate is
a 35 % wide `absolute inset-y-0` bar. The toast passes `bg-surface-hover` for
the track.

The meter ZCode actually uses for Coding Plan quota is hand-built
[ZC `packages/ui/src/chat-input-toolbar/CodingPlanContextUsage.tsx` 88–172;
ZC-DOC-UI/chat-input-context-coding-plan-usage.md][high]:

- Card: `min-w-0 space-y-1.5`; label row `flex min-h-5 items-center gap-1`,
  label `text-ui-sm text-foreground-subtle`, truncated, not bold.
- Value row: `text-ui-sm tabular-nums`; the value in `font-mono text-foreground`
  (12px monospace); then `" · "` and the reset time in `text-ui-xs
  text-foreground-subtle`; the time is hidden by measuring the row when it does
  not fit.
- Track: `h-1.5 overflow-hidden rounded-full bg-surface-hover` (6px, pill).
- Fill: `h-full rounded-full transition-[width] duration-500 ease-out
  motion-reduce:transition-none`, `min-w-1.5` when above zero, width = the
  remaining percentage.
- Colour per meter, from the chart palette: five-hour `--color-usage-chart-1`
  (blue), weekly `-2` (green), tool calls `-3` (purple), MCP `-5` (orange).
- Grid: `grid gap-2`, one to three columns, inside a popover of fixed `w-80`
  (320px).
- States: loading is `LoaderCircle size-3.5 animate-spin` with
  `text-ui-base text-foreground-subtle`; a failure or "no plan" is a
  `rounded-lg bg-surface px-2.5 py-2` row with `InfoIcon size-3.5 text-warning`,
  the message in `text-foreground` and an optional 24px refresh icon button
  (`rounded-md text-foreground-subtle hover:bg-hover hover:text-foreground`)
  [ZC `chat-input-toolbar/CodingPlanUsageNotice.tsx`][high]; a hard error is
  `rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2
  text-ui-base text-destructive`.
- A compact list form also exists (`UsageLimitRow`, same panel file): `grid
  grid-cols-[minmax(0,1fr)_auto] items-center gap-3 py-1.5`, label `text-ui-sm
  text-foreground`, value `font-medium text-foreground`, reset time
  `text-foreground-subtle`, the value group capped at `max-w-36`.

The context ring next to it [ZC `components/ai-elements/context.tsx`
20–24, 81–110][high]: an SVG `size-3.5` (14px) on a 24-unit viewBox, circle
radius 10, stroke 4 (about 2.3px on screen), track `currentColor` at opacity
0.25, progress `currentColor` at opacity 0.7 with round caps, rotated −90°,
dash offset by the used share. Its hover card is `!w-64 rounded-lg border
border-border bg-tooltip p-0 text-tooltip-foreground shadow-none`.

### 2.8 Tabs (`tabs.tsx`) and segmented controls

Tabs: root `group/tabs flex` (column when horizontal). List: `inline-flex w-fit
items-center justify-center rounded-lg p-[3px] text-muted-foreground
(undefined)`, 32px tall (`h-8`); variant `default` adds `bg-muted` (undefined,
so the list has no fill of its own), variant `line` `gap-1 bg-transparent
rounded-none`. Trigger: `h-[calc(100%-1px)] flex-1 gap-1.5 rounded-md border
border-transparent px-1.5 py-0.5 text-ui-base font-medium whitespace-nowrap
text-foreground/60 hover:text-foreground`; active `bg-background text-foreground`;
in `line` style an underline `after:` bar of `h-0.5 bg-foreground` fades in
`after:bottom-[-5px]`. So the default tab is a 27px, 6px-radius, medium-weight
label at 60 % ink that gets a page-coloured pill when active; ZC-DS: "Active
tabs use a stronger surface contrast, not brand-fill blocks."

Segmented control, two patterns in use (no primitive):

- `SettingsSegmentedTabs` [ZC `packages/ui/src/settings/SettingsSegmentedTabs.tsx`][high]:
  a pill track `flex h-8 rounded-full bg-surface p-0.5` holding triggers `h-7
  flex-none rounded-full px-2.5 text-ui-base font-medium text-foreground-subtle`;
  active `bg-background text-foreground`, no shadow. The comment calls it the
  shared compact segmented switch for settings detail pages.
- Provider switcher [ZC `CodingPlanUsageRemainingPanel.tsx` 339–369][high]:
  track `flex min-w-0 items-center rounded-lg bg-surface p-0.5`; items `size-6
  rounded-md`; active `bg-card text-foreground shadow-sm`; inactive
  `text-foreground-subtle hover:bg-menu-hover hover:text-foreground`.
- A third, seen in the Gen UI screenshots (section 4): a rounded-rect track with
  a lighter active segment.

### 2.9 Dialog (`dialog.tsx`), Alert dialog (`alert-dialog.tsx`), Bottom sheet

Dialog overlay: `fixed inset-0 isolate z-50 bg-black/60 duration-100
supports-backdrop-filter:backdrop-blur-xs` (4px blur), fades in and out.
Dialog content: `fixed top-1/2 left-1/2 z-50 grid w-full
max-w-[calc(100%-2rem)] -translate-x-1/2 -translate-y-1/2 gap-4 rounded-2xl
border border-popover-border bg-popover p-4 text-ui-base/relaxed text-foreground
shadow-md duration-100`, enters `fade-in-0 zoom-in-95`: a centred card with
16px radius, 1px 10 % border, 16px padding and row gap, 16px margin to the
viewport edges, `shadow-md`, 100ms fade and 5 % zoom. Header `flex flex-col
gap-1`; footer `flex flex-col-reverse gap-2 sm:flex-row sm:justify-end` (so on
a narrow screen the buttons stack with the primary on top); title `text-ui-base
font-medium text-foreground`; description `text-ui-base/relaxed
text-foreground-subtle`; close button is a ghost `icon-sm` (24px) at `top-4
right-4` with `hover:bg-surface-hover`.

Alert dialog (confirmation): content `fixed … z-50 grid w-full
max-w-[calc(100%-2rem)] gap-5 rounded-2xl border-none bg-popover/98 p-5
text-ui-base/relaxed text-foreground ring-border shadow-2xl duration-100 …
sm:max-w-md`: no border but a 1px ring in `--color-border`, 98 % opaque
popover fill, 20px padding and gap, `shadow-2xl`, 448px from the `sm:`
breakpoint. Header `flex flex-col gap-2 text-left`; title `text-ui-lg
font-semibold`; description `whitespace-pre-line pt-0.5 text-ui-base leading-6
text-foreground-subtle`; action is a `Button`, cancel defaults to `outline`.
The shared `ConfirmDialog` [ZC `packages/ui/src/ConfirmDialog.tsx`][high] puts
a `TriangleAlertIcon size-5` before the title, a list `divide-y divide-border
rounded-xl bg-surface px-3` of rows `flex items-center gap-3 py-2` with `size-5`
icons, and on narrow screens a two-column footer of `size="lg"` buttons at least
44px tall; the permission dialog uses a borderless shell (`rounded-2xl p-0
ring-border shadow-2xl sm:max-w-xl`) with `secondary` and `default` `lg`
buttons and a mono `esc` hint.

Bottom sheet (`components/mobile-ui/bottom-sheet.tsx`), the phone primitive
[high]: overlay `fixed inset-0 z-50 bg-black/45 duration-150`; content `fixed
inset-x-0 bottom-0 z-50 mx-auto flex max-h-[85dvh] w-full max-w-md flex-col
rounded-t-2xl border-t border-popover-border bg-popover
pb-[calc(env(safe-area-inset-bottom)+12px)] text-foreground shadow-2xl
duration-200`, slides in from the bottom; a grab handle `mx-auto mt-2 h-1 w-9
rounded-full bg-foreground-subtlest` (36×4px); header `px-4 pb-2 pt-3`; title
`text-ui-lg font-semibold`; description `mt-1 text-ui-sm text-foreground-subtle`.
The file comment says it reuses the dialog tokens because an earlier version
"误用卡片表面和圆角" (mistakenly used the card surface and radius).

### 2.10 Menus: dropdown (`dropdown-menu.tsx`), context (`context-menu.tsx`), command palette (`command.tsx`)

Dropdown content: `z-[60] flex flex-col gap-0.5 min-w-32 overflow-y-auto
rounded-lg border border-popover-border bg-menu p-1 text-foreground !shadow-md
duration-100`, 0.5rem slide from its side, `sideOffset = 2`, `align = "start"`.
Item: `relative flex min-h-7 cursor-default items-center gap-2 rounded-md px-2
py-1 text-ui-base/relaxed text-foreground`; highlighted `bg-menu-hover
text-foreground`; `inset` `pl-7.5` (30px); `variant="destructive"` `text-destructive`
and, when highlighted, a solid `bg-destructive text-destructive-foreground`;
disabled `text-foreground-subtlest` at `opacity-100`; leading icons `size-4`.
Checkbox and radio items: `py-1.5 pr-8 pl-2 text-ui-base` with `CheckIcon size-4
text-foreground-subtle` at `right-2`. Label: `px-2 py-1.5 text-ui-base
font-medium text-foreground-subtlest`. Separator: `-mx-1 my-1 h-px bg-border`.
Shortcut hint: `ml-auto text-ui-xs tracking-widest text-foreground-subtlest`.
Sub-trigger: item plus `ChevronRightIcon size-4 text-foreground-subtle`; sub-menu
content repeats the shell (a new 8px-radius panel).

Context menu: same language; content `z-[60] … min-w-44 rounded-lg border
border-popover-border bg-menu p-1 text-foreground shadow-md duration-100`;
items identical to dropdown items.

Command palette (cmdk) [ZC-C/command.tsx][high]: root `flex size-full flex-col
overflow-hidden rounded-xl bg-popover p-1 text-popover-foreground`; search row
`p-1 border-b border-border` holding an input group `h-8 border-0
!bg-transparent` with `SearchIcon size-4 text-foreground-subtlest`; list
`max-h-72 scroll-py-1`; group `p-1` with heading `px-2.5 py-1.5 text-ui-base
font-medium text-foreground-subtle`; item `min-h-7 gap-2 rounded-lg px-2.5
py-1.5 text-ui-base/relaxed`, selected or hovered `bg-menu-hover
text-foreground`, icons `size-3.5`, a trailing `CheckIcon size-4
!text-foreground-subtle` when checked; shortcut `text-ui-xs tracking-widest
text-foreground-subtlest`; separator `-mx-1 my-1 h-px bg-border/50`; empty
state `py-6 text-center text-ui-base/relaxed`. `CommandDialog` places it in a
dialog at `top-1/3` with `p-0`.

### 2.11 Popover (`popover.tsx`), Hover card (`hover-card.tsx`), Tooltip (`tooltip.tsx`)

Popover: `z-[60] flex w-72 flex-col gap-4 rounded-xl bg-popover p-2.5
text-ui-base text-popover-foreground shadow-md border border-border
overflow-hidden duration-100` (`sideOffset = 4`): 288px wide, 12px radius, 10px
padding, 16px gaps, `border` colour rather than `popover-border`. Header `flex
flex-col gap-1`; title `text-ui-base font-medium`.

Hover card: `z-50 w-72 rounded-lg bg-popover p-2.5 text-ui-base/relaxed
text-popover-foreground shadow-md ring-1 ring-foreground/10 duration-100`:
8px radius, 1px 10 % ring instead of a border.

Tooltip: `z-50 inline-flex w-fit max-w-xs items-center gap-1.5 rounded-lg border
border-border bg-tooltip px-3 py-1.5 text-ui-sm text-tooltip-foreground`, fades
and zooms from 95 %, `sideOffset = 0`, no shadow; default `delayDuration = 0`
(so it appears at once) unless the provider is given `alwaysDelay`. Type per
ZC-DS: titles and descriptions `text-ui-sm`, shortcut keys `text-ui-xs`.
Shortcut key cap (`ControlShortcutBadge.tsx`, used by `Kbd`): `rounded-md h-4
inline-flex items-center bg-tooltip-tag px-1.5 text-ui-xs font-medium
text-tooltip-tag-foreground`, monospace off Apple platforms.

### 2.12 Toast and notification (`toast.tsx`)

Shell: `rounded-2xl border bg-toast/60 text-ui-base shadow-lg
backdrop-blur-xl transition-[transform,opacity] duration-200
ease-[cubic-bezier(0.77,0,0.175,1)]`: a 16px-radius card of 60 % toast colour
with a 24px backdrop blur and `shadow-lg`. Default duration 3000ms, exit
transition 200ms; positions `top-center` (`top-16`, centred), `top-right`
(`right-4 top-16`), `bottom-center` and `bottom-left` (`bottom` =
`1rem + env(safe-area-inset-bottom)`); stacks `flex flex-col gap-2`;
`z-[9999]`. Entry: `scale-[0.98]` and a 4px offset to full, or from the right
for `top-right`.

Variants:
- `default`: `border-border px-4 py-3 text-foreground whitespace-pre-line`.
- notice (`info`, `warning`, `success`): `w-[min(536px,calc(100vw-2rem))]
  border-border`; body `flex min-w-0 items-center gap-4 px-4`, inner `py-3
  leading-5`; icon `size-4`: `TriangleAlert text-warning` for warning,
  `CircleCheck text-foreground-subtle` for success, `Info text-foreground-subtle`
  for info; first line `text-foreground`, further lines `text-foreground-subtle`;
  action as underlined `font-medium leading-snug text-foreground` text that
  dims on hover; dismiss `size-6 rounded-md text-foreground-subtle
  hover:bg-hover hover:text-foreground` with `X size-3.5`.
- with `progress`: spinner, then `Progress` on a `bg-surface-hover` track
  (`bg-foreground-subtle`, or `bg-destructive` when `tone: "destructive"`) and a
  `text-ui-sm tabular-nums text-foreground-subtle` label.
- `update`: `w-[min(300px,calc(100vw-1rem))] border-popover-border`, a `size-2
  rounded-full bg-primary/80 ring-4 ring-accent` status dot, title `text-ui-base
  font-medium`, body `text-ui-base leading-4 text-foreground-subtle`, action
  `h-7 rounded-md bg-secondary px-2 text-ui-base font-medium text-foreground`.
- `source-server-update`: `w-[min(480px,…)] border-popover-border`, dot
  `bg-primary ring-4 ring-accent`, action `h-8 rounded-md bg-primary px-3
  text-ui-base font-medium text-primary-foreground hover:bg-primary/90`.

In-app banner (`alert.tsx`) [ZC-C/alert.tsx][high]: `grid w-full gap-0.5
rounded-lg border px-2 py-1.5 text-left text-ui-base/relaxed`, icons
`size-3.5`; variants `default` (`border-card-border bg-card text-foreground`),
`warning` (`border-warning/40 bg-warning/10 text-warning`), `destructive`
(solid `bg-destructive text-destructive-foreground`); title `font-medium`;
description `text-ui-base/relaxed text-foreground-subtle`; action pinned
`absolute top-1.5 right-2`.

### 2.13 List rows, cards, panels, dividers, small parts

List row (sidebar task item) [ZC `TaskListItem.tsx` 629–637][high]: `flex
cursor-pointer gap-2 rounded-lg pl-2.5 pr-1 py-1
transition-[background-color,border-color,box-shadow]`, 32px by default, no
divider lines between rows (the comment says `divide-y` was removed in favour of
whitespace plus the row's own rounded state); active `bg-selected`, hover
`bg-surface-hover`; a 16px leading slot (`size-4`) holding a 6px error dot
(`h-1.5 w-1.5 rounded-full bg-destructive`), a 7px unread dot (`size-[7px]
rounded-full bg-icon-blue`) or a 14px spinner in `text-foreground-subtle`; title
`text-ui-base text-foreground` with a right-edge fade instead of an ellipsis;
metadata line `h-6 text-ui-base text-foreground-subtle`.

Card (`card.tsx`): `flex flex-col gap-4 overflow-hidden rounded-xl border
border-card-border bg-card py-4 text-ui-base/relaxed text-foreground`, `sm`
size `gap-3 py-3`; header `grid auto-rows-min items-start gap-1 px-4
rounded-t-xl` (`px-3` on `sm`), with an action slot `grid-cols-[1fr_auto]`; title
`text-ui-base font-medium`; description `text-ui-base/relaxed
text-foreground-subtle`; content `px-4`; footer `flex items-center px-4
rounded-b-xl`. No shadow; no hover state.

Other shells in the quota and settings UI [ZC `CodingPlanUsageRemainingPanel.tsx`;
ZC `ConfirmDialog.tsx` 154; ZC-DOC-UI/settings-list-card-colors.md][high]:
section header `border-b border-border px-3 py-2.5` with title `text-ui-base
font-medium`; body `px-3 py-2`; footer `border-t border-border px-3 py-2
text-ui-xs font-normal`; an inset list `divide-y divide-border rounded-xl
bg-surface px-3`. Settings list pages (Memory, Skills, Commands, Subagents,
MCP, Hooks, installed plugins) share one contract: container `bg-card`, row
hover `bg-hover`, border `border-border`.

Divider (`separator.tsx`): `shrink-0 bg-border`, `h-px` horizontal or `w-px`
vertical. Spinner (`spinner.tsx`): `LoaderCircle size-4 animate-spin` (1s).
Avatar (`avatar.tsx`): circle, `size-8` (32px; `sm` 24px, `lg` 40px) with a 1px
`border-border` ring drawn by `after:`; badge dot 8px (`size-2`), 10px, 12px by
size on `bg-primary text-primary-foreground ring-2 ring-background`. Key cap:
see 2.11. Scroll areas (`scroll-area.tsx`): 8px rail (`w-2`, `p-[2px]`), thumb
`rounded-full bg-border`. Collapsible (`collapsible.tsx`): height animation
`duration-300 ease-in-out` with a fade on the inner block. Accordion
(`accordion.tsx`): `rounded-md border`, trigger `p-2 text-ui-base/relaxed
font-medium` with chevrons, open item tinted `bg-muted/50` (undefined).
Alert: see 2.12.

Slider: no primitive. The composer's thinking-effort slider
[ZC `chat-input-toolbar/composer-thought-slider.css`][high] is the reference:
thumb `28px` circle in `--color-white`, track `32px` high hit area, fill
`--color-success` (blue `--color-blue-500` at the top setting), stops in
`--color-foreground-subtlest` turning white at 30 % when filled, transitions
`120ms ease-out`.

Table: no primitive; the chat renders Markdown tables
(`ai-elements/markdown-table.tsx`) and Gen UI ships a `.viz-table` style (section
5.3).

### 2.14 Chart primitive (`chart.tsx`)

A thin wrapper over Recharts (`recharts@^3.8.0`) [ZC-C/chart.tsx][high]:
container `flex aspect-video justify-center text-ui-sm`; cartesian grid lines
`stroke-border/50`; tooltip cursor `stroke-border`; tooltip card `grid min-w-32
gap-1.5 rounded-lg border border-border/50 bg-background px-2.5 py-1.5
text-ui-sm/relaxed shadow-xl` with a 10px indicator (`h-2.5 w-2.5
rounded-[2px]`) and values `font-mono font-medium text-foreground tabular-nums`;
legend row `flex items-center justify-center gap-4 pt-3` with 8px swatches
(`h-2 w-2 rounded-[2px]`). Series colours come from the tokens of section 1.2
(`--color-usage-chart-1…6`, `--color-context-breakdown-1…7`,
`--color-usage-heatmap-0…4`); the per-series palette is applied for Zai Light
and Zai Dark through the theme blocks, not through the `THEMES` constant in the
file, which still names only `light` and `dark`.

### 2.15 Icons

- The set is Lucide (`lucide-react@1.17.0`), outline icons drawn with
  `stroke="currentColor"`; `components.json` records `"iconLibrary": "lucide"`
  [high].
- Default stroke width is `1.5`, injected once with `LucideProvider` in
  `packages/ui/src/Root.tsx` (`DEFAULT_LUCIDE_STROKE_WIDTH = 1.5`)
  [ZC-DOC-UI/lucide-stroke-width.md][high]; an individual icon may pass its own
  `strokeWidth`.
- Default size: `size-4` (16px) is "the default UI icon baseline" [ZC-DS 6.9].
  The scale in use is `size-3` 12px, `size-3.5` 14px, `size-4` 16px, `size-5`
  20px, `size-6` 24px; buttons scale their icon with size (2.2). Chevron
  indicators are 14px in `text-foreground-subtle`; menu item icons 16px; badge
  icons 10px; list-row state dots 6–7px.
- Colour hierarchy for icons [ZC-DS 6.5 "Lucide 前景透明度"; ZC
  `packages/ui/lucide-colors.mjs`][high]: an icon in `text-foreground-subtle`
  is drawn opaque and then blended at 60 %; in `text-foreground-subtlest` at
  40 % (light) or 30 % (dark) via `--lucide-subtlest-opacity`. The Tailwind
  plugin does it with `stroke: rgb(from currentColor r g b / 1)` and
  `filter: opacity(…)`, so overlapping paths do not darken where they cross.
- A few custom icons exist (`components/icons/windowIcons.ts` made with
  `createLucideIcon`, `GlmMonochromeIcon.tsx`, `ZCodeAboutLogo.tsx`), and the
  app logo art is `public/logo/icons/1024x1024.png` plus
  `packages/ui/src/assets/Z.svg` and `components/mobile-ui/ZCodeAppLogo.tsx`.

## 3. Layout principles

### 3.1 What the repository states

- Character: "calm, dense, and operational rather than decorative", built for
  "long sessions" and "high information density"; avoid "oversized
  marketing-style spacing", gradients and "bright full-surface brand fills"
  [ZC-DS 6.2][high].
- Depth: "Layer primarily through background contrast, borders, and radius
  before relying on heavy shadows"; "Background layering is usually more
  important than shadow strength" [ZC-DS 6.11][high].
- Hierarchy: "Prefer text hierarchy to create information density before adding
  more borders or colors"; page roots `bg-background + text-foreground`,
  containers `bg-card` or `bg-surface`, overlays `bg-popover` or `bg-menu`
  [ZC-DS 6.5][high].
- Sizing: fluid widths for content; fixed widths only for menus, popovers,
  dialogs and stable side panels; `min-w-0` / `min-h-0` on anything that must
  shrink or scroll [ZC-DS 6.7, 6.9][high].
- Responsive: desktop-first; breakpoints only change layout, width,
  visibility and density, "Do not change the semantic meaning of components
  across breakpoints" [ZC-DS 6.14][high].
- The settings page restates the same tokens as a page contract: outer
  container `bg-background + border-border`, navigation `bg-sidebar`, setting
  cards `bg-card + border-border`, row dividers `border-border`, controls
  `bg-input / border-input-border / bg-hover / bg-selected`, "避免页面局部再拼新的中性色值"
  (do not mix new neutral values locally) [ZC-DOC-UI/settings-sidebar-layout.md][high].

### 3.2 Density and whitespace, as the code shows it

- Control heights are small by phone standards: a default button and a default
  input are 28px (`h-7`); `sm` 24px, `lg` 32px; menu rows `min-h-7`; tab triggers
  27px in a 32px list; badges 20px; list rows 32px; section headers 48px
  (`h-12`) [ZC-C; ZC `WorkspaceHeader.tsx` 163; ZC-DOC-UI/workspace-sidebar-navigation.md][high].
- The rhythm ZC-DS names is followed literally: 4px between an icon and its
  text (`gap-1`), 8px inside controls (`px-2`, `gap-2`), 12px for list and
  header padding (`px-3 py-2.5`, `p-3`), 16px for cards and dialog interiors
  (`p-4`, `gap-4`), 20px for confirmation dialogs (`p-5 gap-5`), 32px between
  page blocks (`gap-8` on the settings page) [ZC-C; ZC `SettingsPage.tsx`
  1790–1794][high].
- Hairlines: the big frames use a half-pixel border (`border-[0.5px]` on the
  conversation frame, the side pane frame and the composer shell) and dividers
  inside headers at half strength (`border-border/50`), while components use
  the plain 1px `border-border` [ZC `app-shell/WorkspaceShellLayout.tsx` 2832;
  ZC `app-shell/AnimatedSidePanePanel.tsx` 978; ZC `prompt-editor/ChatPromptEditor.tsx`
  424; ZC `WorkspaceHeader.tsx` 164][high].
- Truncation is by measurement or fade, not by an ellipsis where it can be
  avoided: task titles fade at the right edge (`TaskTitleOverflowText`), side
  pane tabs mask their overflow, and the quota meter hides the reset time when
  the row cannot hold it [ZC `TaskListItem.tsx` 712; ZC-DOC-UI/workspace-independent-panels.md;
  ZC `CodingPlanContextUsage.tsx` 110–128][high].
- Text hierarchy carries density: a section title is `text-ui-base font-medium`,
  secondary copy `text-ui-base text-foreground-subtle`, group headings in the
  sidebar `text-ui-base font-medium text-foreground-subtlest` [ZC-DOC-UI/workspace-sidebar-navigation.md][high].

### 3.3 Borders against shadows, and dark mode

- Resting surfaces have no shadow: cards, list rows, inputs, the sidebar. The
  frame shadow is `shadow-xs` (`0 1px 2px 0 rgb(0 0 0 / 0.05)`). Shadows appear
  only on overlays: `shadow-md` for menus, popovers, dialogs;
  `shadow-2xl` for the alert dialog, the bottom sheet and the mobile drawer;
  `shadow-lg` for toasts and floating notices [ZC-C; ZC `bottom-sheet.tsx`;
  ZC `WebRemoteControlMobileShell.tsx` 220][high].
- Layering is by fill and a 10 % border: page `#f8f8f8` / `#161616`; card,
  popover and input one step lighter (`#ffffff` / `#2b2b2b`); the sidebar in
  light is one step darker than the page (`#f0f0f0`) and equal to the page in
  dark (`#161616`); panels `#ffffff` / `#202020` [ZC-CSS 640–661, 805–826][high].
- Dark mode is a class swap on `<html>`, not a media query: the class `dark`
  plus `theme-zai-dark` (section 1.1) redefines the same custom properties, so
  components never branch on the theme except where a `dark:` utility was left
  in (button invalid ring, badge destructive, avatar blend mode, tabs active
  background). It is neutral-only: no tinted surfaces, the accent `#001d3d` is
  reserved, and status colours are the same hues at higher lightness with
  translucent `*-surface` fills instead of pastel ones [ZC-CSS 802–966][high].
- Borders in dark are white at 10 %, so a card on the page reads as a lighter
  rectangle with a faint lighter edge rather than an outlined one; shadows are
  the same black as in light and are barely visible [ZC-CSS 820, TW][high for
  the values; medium for the reading].
- macOS gets `-webkit-font-smoothing: antialiased` only behind a
  `font-smoothing-enabled` class; the window background is transparent so the
  OS vibrancy shows through (`html, body, #root { background: transparent
  !important; }`) [ZC-CSS 79–87, 105–107][high].

### 3.4 The radius rule

ZC-DS 6.8 makes radius a function of nesting, and the code has been migrated
toward it (comments in `dialog.tsx`, `dropdown-menu.tsx`, `context-menu.tsx`
and `select.tsx` say "圆角规范迁移"): [ZC-DS 6.8; ZC-C][high]

| Element | Radius | Where set |
|---|---|---|
| first rounded container (card, popover, panel frame, command root, inset list) | `rounded-xl` 12px | `card.tsx`, `popover.tsx`, `command.tsx`, shell frames |
| nested container | `rounded-lg` 8px → `rounded-md` 6px → `rounded-sm` 4px | per nesting |
| basic control: button, input, select trigger | `rounded-md` 6px in the code (`rounded-lg` in ZC-DS; `rounded-lg` on `lg` sizes, `rounded-sm` on `xs`) | `button.tsx`, `input.tsx`, `select.tsx` |
| menu, context menu and Select panel shell | `rounded-lg` 8px | `dropdown-menu.tsx`, `context-menu.tsx`, `select.tsx` |
| menu item, option | `rounded-md` 6px | same files |
| dialog shell and alert dialog shell | `rounded-2xl` 16px | `dialog.tsx`, `alert-dialog.tsx` |
| toast shell | `rounded-2xl` 16px | `toast.tsx` |
| composer shell | `rounded-2xl` 16px, or 32px with a squircle when the browser supports `corner-shape` | `ChatPromptEditor.tsx` 424; ZC-CSS 2435–2438 |
| user chat bubble | 24px squircle (12px top-right corner) | ZC-CSS 2429–2451 |
| status pills, switch, badges, scroll thumbs | `rounded-full` | `badge.tsx`, `switch.tsx` |
| tooltip, hover card, quota notice, alert banner, chart tooltip | `rounded-lg` 8px | `tooltip.tsx`, `hover-card.tsx`, `alert.tsx`, `chart.tsx` |
| settings navigation button | `rounded-xl` 12px | `SettingsPage.tsx` 290 |
| workspace panel frames | `rounded-xl` 12px on Linux and Web; `rounded-md` 6px on Windows and macOS Sequoia; 12px on macOS Tahoe | ZC-DOC-UI/design/workspace-independent-panels.md |
| bottom sheet | top corners `rounded-t-2xl` 16px | `bottom-sheet.tsx` |

So the language is: small for controls (6px), medium for menus (8px), large
for cards and frames (12px), extra large only for dialogs, the composer, the
toast and the bottom sheet (16px), and pills only for pills. `rounded-full`
on a button would be a defect by ZC-DS 6.8; the two exceptions in the code are
the pill segmented control and the round composer send button seen in the
composer screenshot (section 4).

### 3.5 How the desktop app's main surfaces are composed

Structure as `docs/design/workspace-independent-panels.md` draws it, with the
classes from the code [ZC-DOC-UI/design/workspace-independent-panels.md 21–55;
ZC `app-shell/WorkspaceShellLayout.tsx` 2772–2838; ZC `project-sidebar/index.tsx`
243–267; ZC `WorkspaceHeader.tsx` 159–249; ZC `prompt-editor/ChatPromptEditor.tsx`
411–470][high]:

```text
+------------+------------------------------------------+--+---------------------------+
| Sidebar    | conversation frame                       |  | side pane frame           |
| (fixed,    |   WorkspaceHeader (h-12, border-b)       |  |   tab bar (ghost tabs)    |
|  264px)    |   conversation column                    |  |   preview / browser / ... |
|            |     (max-w-6xl, centred, px-4 / px-6)    |  |                           |
|            |   composer dock (sticky bottom-0, px-2)  |  |                           |
|            +------------------------------------------+  |                           |
|            | 4px resize handle                        |  |                           |
|            +------------------------------------------+  |                           |
|            | terminal frame (optional)                |  |                           |
+------------+------------------------------------------+--+---------------------------+
         4px        3px between the two frames
```

- Window root: macOS `bg-background-alt`, other platforms `bg-background-win-alt`;
  the frames sit on it with a 4px inset (6px on Windows) [ZC-DS 6.5; ZC-DOC-UI/design/workspace-independent-panels.md][high].
- Sidebar (`<aside class="flex h-full min-h-0 flex-col overflow-hidden">`): a
  48px drag strip at the top; the primary navigation `flex flex-col gap-1 px-2
  py-3`, whose rows are ghost buttons `size="lg"` `w-full justify-start gap-2`
  with a 16px icon and get `bg-selected text-foreground` when active; then the
  task list region `flex min-h-0 flex-1 flex-col border-t border-border/50
  pt-3`, headed by a list header with the view switcher; rows are 32px
  `rounded-lg` items 10px from the left edge; a project row is 32px plus 8px
  spacing, `h-8 px-2.5 gap-2`; five tasks are shown before "show more"; at the
  bottom the footer (avatar, user name, settings menu) with `pl-4 pr-3`
  [ZC `project-sidebar/ProjectSidebarNavigation.tsx` 35–47; ZC `TaskListItem.tsx`
  630; ZC-DOC-UI/workspace-layout.md; ZC-DOC-UI/workspace-sidebar-footer.md][high].
- Workspace header (`<header class="relative flex w-full shrink-0 h-12
  border-b border-border/50">`, inner row `flex h-12 flex-1 min-w-0
  items-center justify-between gap-2 overflow-hidden p-2`): left a ghost
  workspace icon button, the task title as the primary line, the project path
  as `text-ui-sm font-normal text-foreground-subtle`; right icon-only buttons
  (editor, terminal, side pane, help) with 8px padding and 2px between
  [ZC `WorkspaceHeader.tsx` 163, 179; ZC `WorkspaceHeaderSections/WorkspaceContextPath.tsx`
  32][high].
- Conversation frame (`<section class="relative flex h-full min-h-0 flex-1
  flex-col overflow-hidden bg-background rounded-[var(--workspace-panel-radius)]
  border border-border border-[0.5px] shadow-xs">`): the header is inside the
  frame; the message column is `w-full max-w-6xl` for a bound session and
  `max-w-2xl` for a new draft, centred, 16px side padding per turn (24px from
  the container `md` query); 16px bottom padding outside the scroll port
  [ZC `app-shell/WorkspaceShellLayout.tsx` 2816–2838; ZC-DOC-UI/chat-view-composition.md][high].
- Composer: a dock `px-2` that is `sticky bottom-0` inside the scroll port; the
  shell `[data-composer-layout]` is `relative flex flex-col gap-3
  overflow-hidden rounded-2xl border-[0.5px] border-input-border bg-input p-3
  shadow-(--shadow-composer-soft) transition-colors hover:border-input-border-hover
  focus-within:!border-input-border-focused focus-within:bg-input-focused`;
  drag-over `border-brand bg-input-focused ring-1 ring-brand/30`. Its toolbar
  is `flex items-end gap-3`: leading actions `gap-1` on the left, trailing
  actions `ml-auto gap-1.5` on the right (mode switch, context ring, model
  select, effort, send) [ZC `prompt-editor/ChatPromptEditor.tsx` 419–470][high].
  In the composer screenshot (section 4) the shell is a large rounded
  rectangle slightly lighter than the page, the context chip is a pill, the
  send button is a white circle with a black arrow, and the mode label is the
  only coloured text.
- Side pane (`h-full overflow-hidden bg-background border-[0.5px] shadow-xs`
  plus the platform radius): its own tab bar of ghost tabs (default fill as the
  header, hover `bg-hover`, selected `bg-selected`, no outline border, close
  button only when selected, hovered or focused, overflow masked not
  ellipsised, `gap-1` between tabs, 8px header padding), then the tab content
  [ZC `app-shell/AnimatedSidePanePanel.tsx` 965–981; ZC-DOC-UI/design/workspace-independent-panels.md
  44–52][high].
- Status capsules (Goal, Todo, Git, Activity) sit in a row above the composer
  inside the named `conversation` container; the conversation status pill is
  `grid h-8 max-w-64 gap-1.5 rounded-full border-[0.5px] border-input-border
  bg-input backdrop-blur-md pl-2 pr-2.5 text-ui-base
  shadow-(--shadow-composer-soft)` [ZC-DOC-UI/chat-view-composition.md; ZC
  `v4/ConversationStatusPanel.tsx` 253][high].
- Settings page: a two-column desktop layout. Left navigation `bg-sidebar`
  (264px text column at `lg` and above, a 64–68px icon rail below); right a
  panel frame `relative flex flex-col min-h-0 h-full border border-border
  bg-background rounded-xl` (6px on Windows) with a 48px header row for the
  breadcrumb, then a scrolling `main` whose content is `mx-auto w-full
  max-w-4xl px-4 pb-8 lg:px-8 lg:pb-10` in `flex flex-col gap-8`; the page
  head is `flex flex-wrap items-center justify-between gap-3` with an `h2`
  `text-ui-settings-title font-semibold tracking-tight text-foreground
  lg:text-ui-settings-title-lg`, an optional title badge `inline-flex h-6
  items-center rounded-md border border-border px-2 text-ui-xs font-semibold
  text-foreground`, and for Usage a provider tab row beside the title
  [ZC `SettingsPage.tsx` 1721–1832; ZC `settings/SettingsPageParts.tsx` 22–23;
  ZC-DOC-UI/settings-sidebar-layout.md][high]. Section 7.3 gives the row.

### 3.6 What is desktop-only, and what `compact-web` corrects

Plainly, for a phone translation [high unless marked]:

- Desktop-only surfaces and affordances, as the repository says: self-drawn
  window controls on Windows and Linux (macOS keeps native traffic lights)
  [ZC-DS 6.3]; resizable panels and their drag handles [ZC-DS 6.13]; the side
  pane as a docked right column (on the phone it is an overlay drawer, below);
  hover tooltips and hover cards (pointer devices); extension slots, "Desktop
  only. Web and phone remote control render no slot" [ZC-DS 6.10]; interactive
  UI plugin pages, "Web, mobile, and remote workspaces ... interactive panels
  are not supported on those paths yet" [ZC-UIP-EN][high]; the Settings page
  itself has no entry on the phone remote (`/remote`): "手机 `/remote` 当前没有设置页入口"
  [ZC-DOC-UI/settings-sidebar-layout.md]; the Automations and Plugin store
  entries are hidden on the phone remote [ZC `ProjectSidebarNavigation.tsx`
  42–69]; the sidebar's 48px drag strip is hidden there (`max-md:hidden`) and
  the primary navigation gets `max-md:pt-11` to clear the device header.
- `compact-web` is a Tailwind variant defined in ZC-CSS 44–55: it matches only
  when the viewport is narrower than `40rem` (640px) and `<html>` carries none
  of `platform-mac-desktop`, `platform-windows-desktop`,
  `platform-linux-desktop`. The comment explains why: the desktop minimum
  window is 480px, so a plain `max-sm` would also hit narrow desktop windows.
  "只在 CSS 中使用；不要在 JS 中复制它的判据" (CSS only; do not copy its
  condition into JavaScript) [ZC-DOC-UI/settings-narrow-layout.md][high].
- What it changes, from the code and that document [high]:
  - Settings navigation turns into a horizontal strip under the page top: the
    aside becomes `compact-web:flex-row compact-web:items-center`; the search
    shrinks (`compact-web:py-1.5 compact-web:pr-0`); the nav list becomes
    `compact-web:overflow-x-auto compact-web:overflow-y-hidden
    compact-web:py-1.5` with the groups inline (`compact-web:flex
    compact-web:items-center compact-web:gap-2`), separated by a left border
    (`compact-web:border-l compact-web:pl-2`) and their headings hidden; each
    section button keeps its icon and label at 32px
    (`compact-web:h-8 compact-web:w-auto compact-web:px-2.5
    compact-web:not-sr-only`) [ZC `SettingsPage.tsx` 1558–1700, 289–304].
  - `SettingsRow` stops using its fixed 192px control column and becomes a
    wrapping flex row: `compact-web:flex compact-web:flex-wrap
    compact-web:gap-x-4 compact-web:gap-y-3`; the text column takes the line
    (`compact-web:flex-[999_1_10rem]`, at least 10rem); a switch or short
    button stays at the right end of the same line, a select or long button
    wraps under the text, right-aligned (`compact-web:w-auto
    compact-web:max-w-full compact-web:flex-auto`) [ZC `SettingsPage.tsx`
    141–161].
  - Resource header actions stay on one line and the description wraps.
- Other phone corrections are ordinary `max-md:` utilities in the remote
  shell, not `compact-web`: the body panel group stacks
  (`max-md:!flex-col`), the conversation column takes the full width
  (`max-md:!w-full max-md:!min-w-0`), and the conversation frame loses its
  radius and side borders (`max-md:rounded-none max-md:border-x-0
  max-md:border-b-0`) [ZC `app-shell/WorkspaceShellLayout.tsx` 2777–2835][high].
- The sidebar itself turns into a top band in that stacked remote layout:
  `max-md:!h-[var(--web-remote-navigation-height)] max-md:!w-full
  max-md:!flex-none max-md:border-b max-md:border-border max-md:bg-sidebar`
  [`WorkspaceShellLayout.tsx` 2679–2689][high]; 7.5 gives the whole shell.
- The phone's own shell is `WebRemoteControlMobileShell` [ZC 161–243][high]: a
  single column `relative flex h-full min-h-0 min-w-0 flex-col bg-background`
  with two pages, `home` (the shared project sidebar as a full-screen list) and
  `chat`; the chat page is a 44px header (`flex h-11 shrink-0 items-center
  gap-2 border-b border-border bg-header px-2`: a 24px ghost back button with
  `ArrowLeft size-4`, the title `text-ui-base font-medium`, a theme menu), a
  device header, then the chat surface; the side pane is a right-hand overlay
  drawer `absolute top-0 right-0 h-full w-[min(88vw,28rem)] max-w-full
  border-l border-border bg-background shadow-2xl` sliding in over a scrim of
  `bg-background/60 backdrop-blur-[1px]`, both at 200ms `ease-out`; a
  reconnect notice floats at `top-3` as `rounded-lg border border-border
  bg-toast px-3 py-2 text-ui-base text-foreground shadow-lg`. "手机远控保持单列/覆盖抽屉路径"
  (the phone remote keeps the single-column and overlay-drawer path)
  [ZC-DOC-UI/design/workspace-independent-panels.md 54][high].
- Phone primitives that exist and can be copied as they are: the bottom sheet
  (2.9) and `text-mobile-input-safe` (16px inputs against iOS focus zoom).
  Touch targets: the only explicit one I found is the 44px minimum on dialog
  buttons below the `sm` breakpoint [ZC `ConfirmDialog.tsx` 190–204]; the
  Switch enlarges its hit area by 12px × 8px with a pseudo-element.
- ZCode's own Android package is not a style reference: `packages/android` is
  a WebView shell for the remote page with a stock Material 3 theme (slate
  greys `#F8FAFC`, `#FFFFFF`, `#111827`, `#64748B`; dark `#111827`, `#1F2937`,
  `#F9FAFB`, `#CBD5E1`; a blue brand `#2563EB` / `#93C5FD`; only `bodyLarge`
  overridden at 16sp/24sp; a 48dp top bar with 12dp side padding)
  [ZC `packages/android/app/src/main/java/com/example/zcode_mobile/ui/theme/Color.kt`,
  `Theme.kt`, `Type.kt`, `ui/RemoteControlApp.kt` 607–612; ZC-DOC `docs/mobile-remote-control-android.md`][high].
  Its colours do not match the Zai themes; the phone UI that carries the
  design system is the Web remote page.

## 4. Pictures

The repository holds twelve interface screenshots and one logo; there is no
screenshot of the usage views, of the Settings page, or of the light theme
[list of image files in the tree; grep of markdown for image links][high].
Raw URL pattern, checked 2026-11-27 (HTTP 200 for the three I tried):
`https://raw.githubusercontent.com/zai-org/ZCode/a4b4445141eb7d3b3e99eada9292775383bfc44e/<path>`;
the GitHub page is `https://github.com/zai-org/ZCode/blob/a4b4445141eb7d3b3e99eada9292775383bfc44e/<path>`.

| Path | Size | What it shows |
|---|---|---|
| `docs/images/ui-plugins/excalidraw-canvas-en.png` | 2344×1416 | The real app in Zai Dark: left conversation column (user bubble as a slightly lighter rounded rectangle, a "Worked for 5m 14s" disclosure row, a tool row "MCP Excalidraw · Export diagram", an "Open in side pane" button, assistant text with a heading and an inline file chip) beside a right side pane with the title "Differential Equations — Quick Understanding (English)", "Saved" and "Export"; a hairline divides the two. The canvas itself is the plugin's, not ZCode's. |
| `docs/images/ui-plugins/excalidraw-context-question-en.png` | 1386×334 | The composer in Zai Dark: a large rounded shell slightly lighter than the page, a pill "Plugin context" chip, the prompt text, a toolbar row ("+", a shield icon with the only coloured label "Full access ˅", a green context ring, "GLM-5.3-Flash ˅", a brain icon "Max ˅") and a round white send button with a black arrow. |
| `docs/images/ui-plugins/excalidraw-reference-selection-en.png` | 1018×790 | The plugin's context menu over the canvas (plugin UI). |
| `docs/images/gen-ui/components.png` | 1750×1362 | A generated page: a segmented tab strip on top with a lighter active segment; four stat tiles (small grey label, large white number, small grey caption); a progress bar as a thin white bar; small blue pill badges; a table with hairline row dividers, key on the left and value on the right, monospace chips on a lighter fill. |
| `docs/images/gen-ui/controls.png` | 1722×838 | A slider with a round grey thumb on a thin line, a switch, a tick box, buttons (one white primary, two dark), a bar chart with white bars and a dashed grey line. |
| `docs/images/gen-ui/charts.png` | 1736×1440 | A two-series line chart (white and orange lines, hairline grid, axis ticks, a legend with dot swatches) over a bar chart with white bars and value labels above them. |
| `docs/images/gen-ui/calendar.png` | 1752×1348 | A day calendar with translucent coloured event blocks (green, blue, purple, brown, yellow) and a red "now" line. |
| `docs/images/gen-ui/state.png` | 1750×1126 | A select with a chevron, a slider, a switch, a monospace JSON block on a lighter rounded fill, two buttons. |
| `docs/images/gen-ui/design.png` | 1770×1120 | A phone-shaped music-player mock-up with a gradient square, a progress bar and a round primary button, inside a carousel. |
| Chinese versions of the three Excalidraw shots | `excalidraw-canvas.png` 3040×1756, `excalidraw-context-question.png` 1382×324, `excalidraw-reference-selection.png` 794×658 | Same scenes in Chinese. |

- The six Gen UI pictures are referenced by `UI_PLUGIN.en.md` under "Gen UI
  in Pictures", with the caveat "they are not fixed application screens"
  [ZC-UIP-EN lines 109–126][high]: they show pages the Agent generated with the
  `viz-*` kit of section 5.3, rendered in the host theme, so they are evidence
  of that kit and of Zai Dark, not of ZCode's own primitives.
- My reading of the pictures (the images, viewed at reduced size; medium for
  anything not stated in the text): every screenshot is Zai Dark, a near-black
  page with slightly lighter rounded cards, white primary text, grey secondary
  text, hairline dividers, monochrome primary actions (white on black), and
  colour only in status or data (blue badges, green ring, orange series and
  label, translucent event blocks). That matches the token values in section 1.
- `docs/product-capability-map-preview.png` (1920×1080) is the preview of
  `docs/product-capability-map.md`, a capability map, not an interface
  picture. `public/logo/icons/1024x1024.png` (and 16 to 512 px) is the app
  icon shown in the README. Design assets that are not screenshots:
  `packages/ui/src/assets/Z.svg`, `packages/ui/src/assets/highspeed/share-card.svg`
  and `share-card-light.svg`, `packages/ui/src/assets/highspeed/zai-logo.png`,
  `packages/ui/src/assets/plugin-icons/*.png`, `provider-icons/*.svg`
  [tree listing][high].
- Not in the repository but relevant: the official docs screenshots of the
  usage page recorded in the sibling note (`2026-11-25-glm-coding-plan-ui-facts.md`,
  keys SHOT1–SHOT3 under `https://zcode.z.ai/content/docs/v2/screenshots/20261019-usage/`).
  I did not fetch them again for this report.

## 5. Reuse

### 5.1 What a third party can take, and what does not exist

| Channel | Exists? | Where / what |
|---|---|---|
| Tokens as CSS variables | yes | ZC-CSS. Tailwind v4 `@theme` emits every `--color-*`, `--text-ui-*`, `--shadow-composer-soft`, `--shadow-status-panel` on `:root`; `--ui-font-size` is a plain custom property. Radius, default shadows, leading and easing are Tailwind's own variables (`--radius-sm` … `--radius-4xl`, `--shadow-2xs` … `--shadow-2xl`, `--leading-*`, `--ease-*`), not redeclared by ZCode [TW][high]. |
| Theme file | one file, four blocks | No separate theme file. Light and dark live in ZC-CSS as `:root` / `.dark` (fallback) and `.theme-zai-light` / `.theme-zai-dark` (shipped). Switching is a class swap on `<html>` by `applyTheme()` [ZC-THEME 58–70]; the store default is `zai-dark` [ZC `packages/ui/src/store/index.ts` 314][high]. |
| Published package | no | `packages/ui/package.json`: `"name": "@zcode/ui"`, `"private": true`, no `publishConfig`. Of the packages under `packages/`, only `@zcode-dev/plugin-api` has a `publishConfig` (and `@zcode/rpc` is not marked private); neither carries the design system [python read of every `packages/*/package.json`][high]. |
| Workspace exports of `@zcode/ui` | yes, inside the monorepo | `"."`, `./button`, `./dialog`, `./alert-dialog`, `./dropdown-menu`, `./select`, `./useTheme`, `./conversation-share-readonly`, `./oauth-provider-icon`, `./app-logo`, `./bottom-sheet`, `./device-platform-icon`, `./message`, `./e2e-store-bridge`, `./remote-workspace-session-store`, `./styles.css`, `./replay` [ZC `packages/ui/package.json` 5–24][high]. |
| Storybook | no | No Storybook, Chromatic or Ladle configuration and no `*.stories.tsx` in the tree; the only "storybook" files are two unrelated icon SVGs under `packages/desktop/src/renderer/public/material-icons/` and one under `packages/web/public/material-icons/` [tree search][high]. |
| Figma | not in the repository | ZC-DS 6.4 refers to "the Figma `icon/blue` role" and "`icon/purple`", and ZC-DOC-UI/zai-themes.md maps Figma-style names (`bg/page`, `bg/bg`, `bg/surface`, `text/primary`, `border/default`, `interactive/bg/primary/default`) to tokens, but there is no link or export. `docs/design/zcode-tokens.md` is named in a comment at `packages/ui/src/plugin-ui/domain/pluginUiStyleVariables.ts` line 4 and is not in the public tree [high]. |
| shadcn registry file | yes | `packages/ui/components.json`: schema `https://ui.shadcn.com/schema.json`, `"style": "radix-mira"`, `"baseColor": "neutral"`, `"cssVariables": true`, `"iconLibrary": "lucide"`, CSS at `src/styles.css`, and a registry `@ai-elements` at `https://ai-sdk.dev/elements/api/registry/{name}.json` [high]. The primitives are source files, so they can be copied; they resolve only against the tokens of section 1. |
| Design docs | yes | `DESIGN.md` (ZC-DS), `docs/specs/gen-ui-styles.md`, `docs/design/*.md`, `docs/ui/*.md` (about 180 notes, many on one component), `docs/settings-narrow-layout.md`. |

Licence: the repository is Apache-2.0 (`LICENSE` at the root). The Gen UI kit's
own `LICENSE.md` states it is under the repository's Apache-2.0 licence and
that its vendored libraries keep theirs (Floating UI MIT; Lucide and D3 ISC)
[ZC `apps/zcode-cli/packages/visualize-plugin/skills/visualize/LICENSE.md`][high].
The `ai-elements` folder is Vercel's AI Elements under Apache-2.0, adapted by
ZCode (file headers). `NOTICE.md` at the root is the owner's notice for the
open-source code and third-party components (Chinese; I read only its first
lines, as garbled console output, so I do not paraphrase it).

### 5.2 What a plugin page is given (`UI_PLUGIN.md`)

- A UI plugin is an ordinary plugin whose MCP server returns an HTML resource
  as `text/html;profile=mcp-app`; the page uses the official
  `@modelcontextprotocol/ext-apps` SDK. "They do not need a separate ZCode
  Plugin SDK" [ZC-UIP-EN 16–32][high]. Interactive pages run only in local
  desktop workspaces.
- Theme: the host presets `data-theme="light"` or `"dark"` on the page's
  `<html>` before the handshake, then `hostContext.theme` is the source of
  truth and `onhostcontextchanged` reports changes [ZC-UIP-EN 430;
  ZC `docs/plugins/plugin-ui-initial-theme.md`][high].
- No component kit is handed over. What the host injects is a set of CSS
  custom properties, the standard MCP Apps style variables, each mapped from a
  ZCode token with a literal fallback [ZC `packages/ui/src/plugin-ui/domain/pluginUiStyleVariables.ts`][high].
  ZC-DS 6.10 says the same for extension views: "Theme and locale reach the
  page through the MCP Apps host context (style variables), not through shell
  CSS." This table is the cleanest named vocabulary ZCode exposes, so it is
  reproduced whole:

| Variable | ZCode token | Fallback |
|---|---|---|
| `--color-background-primary` | `--color-background` | `#ffffff` |
| `--color-background-secondary` | `--color-panel` | `#f5f5f5` |
| `--color-background-tertiary` | `--color-surface` | `#ededed` |
| `--color-background-inverse` | `--color-primary` | `#0a0a0a` |
| `--color-background-ghost` | `--color-hover` | `#e5e5e5` |
| `--color-background-info` | `--color-accent` | `#f0f9ff` |
| `--color-background-danger` / `-success` / `-warning` | `--color-destructive` / `--color-success` / `--color-warning` | `#dc2626` / `#16a34a` / `#ca8a04` |
| `--color-background-disabled` | `--color-secondary` | `#d4d4d4` |
| `--color-text-primary` | `--color-foreground` | `#404040` |
| `--color-text-secondary` | `--color-foreground-subtle` | `#737373` |
| `--color-text-tertiary` / `-ghost` / `-disabled` | `--color-foreground-subtlest` | `#a3a3a3` |
| `--color-text-inverse` | `--color-primary-foreground` | `#fafafa` |
| `--color-text-info` | `--color-brand` | `#38bdf8` |
| `--color-text-danger` / `-success` / `-warning` | the matching status colour | `#dc2626` / `#16a34a` / `#ca8a04` |
| `--color-border-primary` | `--color-border` | `rgba(10, 10, 10, 0.1)` |
| `--color-border-secondary` | `--color-border-hover` | `rgba(10, 10, 10, 0.2)` |
| `--color-border-tertiary` | `--color-card-border` | `rgba(10, 10, 10, 0.1)` |
| `--color-border-inverse` | `--color-primary` | `#0a0a0a` |
| `--color-border-ghost` | `--color-surface` | `rgba(10, 10, 10, 0.03)` |
| `--color-border-info` | `--color-brand` | `#38bdf8` |
| `--color-border-danger` / `-success` / `-warning` | the matching status colour | `#dc2626` / `#16a34a` / `#ca8a04` |
| `--color-border-disabled` | `--color-secondary` | `#d4d4d4` |
| `--color-ring-primary` / `-info` | `--color-brand` | `#38bdf8` |
| `--color-ring-secondary` | `--color-border-hover` | `rgba(10, 10, 10, 0.2)` |
| `--color-ring-inverse` | `--color-primary` | `#0a0a0a` |
| `--color-ring-danger` / `-success` / `-warning` | the matching status colour | `#dc2626` / `#16a34a` / `#ca8a04` |
| `--font-sans` | `--font-sans` | `ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "PingFang SC", "Microsoft YaHei", sans-serif` |
| `--font-mono` | `--font-mono` | `ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", "Courier New", monospace` |
| `--font-weight-normal` / `-medium` / `-semibold` / `-bold` | none | `400` / `500` / `600` / `700` |
| `--font-text-xs-size` | `--text-ui-xs` | `10px` |
| `--font-text-sm-size` | `--text-ui-sm` | `12px` |
| `--font-text-md-size` | `--text-ui-base` | `14px` |
| `--font-text-lg-size` | `--text-ui-lg` | `16px` |
| `--font-heading-xs-size` | `--text-ui-lg` | `16px` |
| `--font-heading-sm-size` | `--text-ui-xl` | `18px` |
| `--font-heading-md-size` / `-lg` / `-xl` / `-2xl` / `-3xl-size` | none | `20px` / `24px` / `30px` / `36px` / `48px` |
| `--font-text-*-line-height` | none | `1.5` |
| `--font-heading-xs` / `-sm` / `-md-line-height` | none | `1.25` |
| `--font-heading-lg` / `-xl-line-height` | none | `1.2` |
| `--font-heading-2xl` / `-3xl-line-height` | none | `1.1` |
| `--border-radius-xs` / `-sm` / `-md` / `-lg` / `-xl` | `--radius-xs` … `--radius-xl` | `2px` / `4px` / `6px` / `8px` / `12px` |
| `--border-radius-full` | none | `9999px` |
| `--border-width-regular` | none | `1px` |
| `--shadow-hairline` | none | `0 0 0 1px rgba(0, 0, 0, 0.05)` |
| `--shadow-sm` | none | `0 1px 2px rgba(0, 0, 0, 0.05)` |
| `--shadow-md` | none | `0 4px 6px -1px rgba(0, 0, 0, 0.1)` |
| `--shadow-lg` | none | `0 10px 15px -3px rgba(0, 0, 0, 0.1)` |

The fallbacks are the upstream MCP defaults, not the Zai values; inside ZCode
the token wins. Note that this table names a `--color-ring-*` family while the
app's own stylesheet defines no `--color-ring` (section 1.12).

- Gen UI pages get the same standard variables plus fifteen private ones,
  `--gen-ui-<token>` for `primary`, `primary-foreground`, `secondary`,
  `foreground-subtlest`, `card`, `card-border`, `input`, `input-focused`,
  `input-border`, `input-border-hover`, `input-border-focused`, `hover`,
  `selected`, `border`, `border-hover`, and font sizes derived from
  `--ui-font-size` (`--font-text-md-size` = base, `-sm` = base − 2px,
  `--font-heading-xs-size` = base, `-sm` = base + 2px, `-md` = base + 4px)
  [ZC `packages/ui/src/gen-ui/adapters/theme.ts`][high].

### 5.3 The Gen UI kit: ZCode's look as one standalone stylesheet

This is the only place where the system exists outside the Tailwind build.

- Files: `apps/zcode-cli/packages/visualize-plugin/skills/visualize/assets/visualize.css`
  (1,330 lines; the kit), `…/skills/visualize/SKILL.md` (the authoring rules
  and class catalogue, 281 lines), `…/tweak.md` (design controls), contract in
  `docs/specs/gen-ui-styles.md`, projection in
  `packages/ui/src/gen-ui/adapters/theme.ts`. The same stylesheet serves the
  in-app sandbox and the standalone HTML export [ZC-DOC `docs/specs/gen-ui-styles.md`,
  diagram section][high].
- It is written so that host variables win and `light-dark()` literals are
  the standalone defaults [visualize.css 1–145][high]:

| Variable | Standalone light | Standalone dark |
|---|---|---|
| `--background` | `#ffffff` | `rgb(24 24 24)` `#181818` |
| `--foreground` | `rgb(26 28 31)` `#1a1c1f` | `#ffffff` |
| `--card` | `#ffffff` | `#2b2b2b` |
| `--popover` | `#ffffff` | `rgb(45 45 45)` `#2d2d2d` |
| `--primary` / `--primary-foreground` | `#000000` / `#ffffff` | `#ffffff` / `#000000` |
| `--secondary` | `rgb(230 230 230)` `#e6e6e6` | `rgb(54 54 54)` `#363636` |
| `--muted` | `color-mix(in srgb, var(--foreground) 10%, transparent)` | same rule |
| `--muted-foreground` | `rgb(26 28 31 / 49.4%)` | `rgb(255 255 255 / 49.8%)` |
| `--accent` / `--accent-foreground` | `rgb(229 242 255)` `#e5f2ff` / `rgb(51 156 255)` `#339cff` | `rgb(13 39 63)` `#0d273f` / `rgb(131 195 255)` `#83c3ff` |
| `--destructive` | `rgb(226 85 7)` `#e25707` | `rgb(255 133 73)` `#ff8549` |
| `--border` | `rgb(26 28 31 / 8%)` | `rgb(255 255 255 / 8.2%)` |
| `--input` | `rgb(26 28 31 / 11.8%)` | `color-mix(in oklab, rgb(0 0 0) 10%, transparent)` |
| `--ring` | `rgb(51 156 255)` | `rgb(131 195 255 / 76%)` |
| `--blue` | `rgb(51 156 255)` | same |
| `--orange` | `rgb(226 85 7)` | `rgb(251 106 34)` |
| `--green` | `rgb(0 162 64)` | `rgb(64 201 119)` |
| `--red` | `rgb(224 46 42)` | `rgb(255 103 100)` |
| `--purple` | `rgb(146 79 247)` | `rgb(173 123 249)` |
| `--yellow` | `rgb(255 195 0)` | `rgb(255 210 64)` |
| `--viz-series-1` … `-6` | accent, `rgb(243 136 59)`, `rgb(93 201 119)`, `rgb(235 119 177)`, `rgb(155 121 236)`, `rgb(58 185 177)` | accent, `rgb(245 154 86)`, `rgb(116 213 139)`, `rgb(240 143 192)`, `rgb(170 145 239)`, `rgb(90 203 194)` |
| `--radius-sm` / `-md` / `-lg` / `-xl` | `4px` / `6px` / `8px` / `12px`; `--control-radius` is `--radius-lg`; `--radius-full: 9999px` | same |
| type | base `14px`; tooltip base − 1px; small base − 2px; h1 base + 4px; h2 base + 2px; h3 base; line-height 1.5 (small: size + 4px); weights 400 and 500; `--icon-size: 16px` | same |
| `--shadow-sm` | `0 1px 2px -1px rgb(0 0 0 / 8%)` | same |

  These defaults are close to but not equal to the Zai themes (dark page
  `#181818` against `#161616`, light text `#1a1c1f` against neutral-900, accent
  `#e5f2ff` against `#ebf4ff`, secondary text at about 50 % instead of 70 % /
  60 %). For a ZCode-styled phone UI the section 1 values are the reference;
  this kit matters for its rules.

- Rules the kit states [SKILL.md 70–93, 166–247; ZC-DOC `docs/specs/gen-ui-styles.md`][high]:
  body and controls at the body size, h1 +4px, h2 +2px, h3 to h6 at the body
  size; "Use only weights `400` and `500`"; supporting text never below 11px;
  radii step `xl` → `lg` → `md` → `sm` through visible card nesting and
  wrappers add no level; `.card` is "the only card-like HTML surface", no
  nested cards, charts unframed; "Never add decorative borders, outlines, or
  strokes to progress tracks, meters, bars"; `--viz-series-1` for one measure
  or the active state, other series colours only for persistent identity;
  primary controls neutral, links and chart series keep their accent; tables
  have horizontal dividers only; "Keep chart grids and inactive structure thin
  and neutral"; support widths down to 320px by stacking.
- Touch rules, the only explicit ones in the repository [visualize.css
  1212–1305; SKILL.md 176][high]: under `@media (pointer: coarse)` every
  `.btn`, `.nav-link`, `.form-control` and `.form-select`, including the `xs`,
  `sm` and `lg` sizes, gets `min-width: 44px; min-height: 44px`; text fields
  and selects use `font-size: max(16px, var(--font-size-normal))` against iOS
  focus zoom; `.form-check` rows and their labels are at least 44px tall; the
  range input is 44px high; the colour input is 44×44px. The rule in words:
  "On coarse pointers, provide non-overlapping effective targets about 44px by
  44px without breaking 320px layouts; visible icons and marks may stay small."
- Class catalogue with values [visualize.css; grep and block extraction][high]:
  - `.btn`: `min-height: 28px; padding: 0 8px; gap: 4px; border: 1px solid
    var(--input); border-radius: var(--control-radius); color: var(--foreground);
    background: transparent` (outline by default); `.btn-xs` 20px, `.btn-sm`
    24px, `.btn-lg` 32px with `padding-inline: 10px`; icons 14px (10px on `xs`,
    12px on `sm`); `.btn-primary` `--primary` / `--primary-foreground`, hover 80 %;
    `.btn-secondary` `--secondary`, hover 80 %; `.btn-ghost` transparent, hover
    `--hover`.
  - `.nav.nav-pills`: `display: flex; gap: 4px`; `.nav-link` as the button above
    with a transparent border and `--muted-foreground` text; `.active`
    `--foreground` on `--muted`; `.nav-justified` makes them share the row.
  - `.card`: `padding: 12px; border: 1px solid var(--card-border); border-radius:
    var(--radius-xl); background: var(--card)`; `.widget`: no border, a 0.5px
    ring `box-shadow: 0 0 0 0.5px var(--border)`, radius `xl`.
  - `.viz-stat`: a column with `gap: 2px`; `.viz-stat-value` at the h2 size,
    weight 500, line-height 1.25.
  - `.viz-grid`: `repeat(auto-fit, minmax(max(180px, 24%), 1fr)); gap: 10px`;
    `.viz-row`: wrapping flex, `gap: 10px`; `.viz-controls`: wrapping row,
    `gap: 8px`.
  - `.progress`: `height: 8px; border-radius: var(--radius-full); background:
    var(--muted)`; `.progress-bar` in `--viz-series-1`.
  - `.viz-badge`: `padding: 3px 8px; border-radius: 9999px; color:
    var(--accent-foreground); background: var(--accent)`, small size, weight 500.
  - `.tooltip`: `padding: 4px 8px; border: 1px solid var(--border); border-radius:
    var(--radius-lg); background: var(--popover)`, no shadow, tooltip size.
  - `.table`: cells `padding-block: 10px; padding-inline: 0 24px; border-bottom: 1px
    solid var(--border)`, head cells 8px and weight 600 with a 16 % bottom rule,
    `.table-sm` 6px; end-aligned cells get tabular figures.
  - `code:not(pre code)`: `padding: 1px 6px; border-radius: var(--radius-sm);
    background: var(--muted)`, mono at the small size.
  - fields: `.form-control` and `.form-select` 36px by default, `-sm` 28px,
    `-xs` 24px [SKILL.md 231]; checkbox 16px; `.form-switch` 32×18px with a
    16px thumb [ZC-DOC `docs/specs/gen-ui-styles.md`].
- The screenshots of section 4 under `docs/images/gen-ui/` show this kit.

### 5.4 Design workbench skill (not the app's system)

`apps/zcode-cli/packages/design-plugin/skills/design/` is a general design
workflow for HTML drafts, prototypes and slides. It can import a project's
system as a Markdown design-system file with a script
(`scripts/import-design-system.mjs`, reading CSS custom properties and Tailwind
config) and lint a page against it (`scripts/design-lint.mjs`), and it carries
craft notes and page skeletons, one of them an "ai-assistant-mobile-dashboard"
[ZC `…/design/references/design-system.md`; directory listing][high]. I did
not run either script. It does not contain ZCode's own tokens.

### 5.5 What reuse comes down to

A third party cannot install the system. It can (1) take the token values from
section 1 and the class strings from sections 2 and 7, both Apache-2.0, and
re-implement them in its own toolkit; (2) if it builds an HTML page for a ZCode
plugin or a Gen UI page, consume the variables of 5.2 or the kit of 5.3 and
inherit the theme; (3) copy `visualize.css` as a standalone starting point,
knowing its defaults differ slightly from Zai Light and Zai Dark.

## 6. `DESIGN.md` in full

ZC-DS calls itself "Portable design system for AI-assisted UI work in this
repository" and "the single source of truth for design rules and token intent",
and says it "is meant for coding agents". It hands every numeric colour value to
`packages/ui/src/styles.css` ("do not maintain a separate copy of their numeric
color values in documentation"), so the values are in section 1 of this report,
not here. Two passages are written in Chinese ("Lucide 前景透明度" and the last
paragraph); the rest is English. Everything below is what the document states
[ZC-DS][high]; where I also read the code it describes, sections 1 to 3 say
whether the code agrees.

### 6.1 Highest-priority UI constraint (lines 12–24)

The `text-ui-*` scale is "a mandatory repository-wide constraint for application
interface typography":

- UI components must use `text-ui-xl`, `text-ui-lg`, `text-ui-base`,
  `text-ui-caption`, `text-ui-sm` or `text-ui-xs`; the Settings page heading may
  use `text-ui-settings-title` / `lg:text-ui-settings-title-lg`.
- Tailwind's built-in `text-base`, `text-sm`, `text-xs` and arbitrary sizes such
  as `text-[13px]` or inline `font-size` are banned for application UI.
- The only exceptions are code, Diff and terminal rendering, which have their
  own numeric font-size settings; their surrounding controls still use
  `text-ui-*`.
- Mobile Web inputs that must prevent iOS focus zoom use the fixed
  `text-mobile-input-safe` (16px), "not a general UI hierarchy token".
- Interface font scaling changes only `--ui-font-size`, never the `html` font
  size.

"Treat violations of this section as design-system defects, not stylistic
preferences."

### 6.2 Product Character (lines 26–46)

"ZCode is a desktop-first and web-compatible AI workspace. The interface should
feel calm, dense, and operational rather than decorative." Design for long
sessions, high information density, readable chat and tool output,
keyboard-driven workflows, desktop and web parity, macOS, Windows and Linux,
internationalisation and variable text length, and light and dark themes "plus
Zai variants". Avoid "oversized marketing-style spacing", "playful gradients as
the default UI language", "bright full-surface brand fills" and "ambiguous
hierarchy between background, card, and popover surfaces".

### 6.3 Theme Modes (lines 48–67)

- The user-facing theme choices are exactly three: System; Light Theme, "backed
  by Zai Light"; Dark Theme, "backed by Zai Dark".
- "Default light and dark CSS variables still exist as fallback foundations, but
  new UI should be validated against Zai Light and Zai Dark as the active
  light/dark experiences."
- Sub-section "Full-page desktop overlays" (lines 50–59): Login, Coding Plan
  upgrade and Rewards surfaces must keep minimise, maximise/restore and close
  controls at the top right on Windows and Linux, reusing `DesktopWindowControls`,
  outside scrolling content; macOS keeps native traffic lights; ordinary Web and
  mobile Web hide desktop controls.

### 6.4 Color Palette (lines 69–236)

The document defines roles, not values:

- **Core semantic colors** (71–108): `--color-brand` ("key emphasis, important
  links, active indicators, and brand-accented actions. Never use as a full-page
  background"); `--color-icon-blue` (browser-style links and blue icon emphasis,
  Figma `icon/blue` role); `--color-icon-purple` (Highspeed duration emphasis,
  Figma `icon/purple` role); `--color-highspeed-composer-border-idle` with
  `--color-highspeed-glow-*` (only the active Highspeed composer shell);
  `--color-accent` ("weak emphasis blocks, selected highlights, and low-intensity
  branded surfaces"); `--color-background`; `--color-background-alt`;
  `--color-header`, `--color-panel`, `--color-sidebar` ("Structural layout
  surfaces only. Do not reuse as generic card colors"); `--color-surface`
  ("Low-elevation container surface"); `--color-surface-hover`;
  `--color-remote-continuity-panel` family (reserved for one first-connect
  comparison, "stays dark in both themes"); `--color-card`; `--color-card-selected`;
  `--color-popover` ("Dialog, popover, and floating panel background");
  `--color-menu`; `--color-menu-hover`; `--color-input`; `--color-input-focused`.
- **Text colors** (110–119): `--color-foreground` (main reading text);
  `--color-foreground-subtle` (metadata, descriptions, supporting labels);
  `--color-foreground-subtlest` (placeholders, weak hints, disabled-adjacent
  copy); `--color-foreground-inverse` (text on dark, branded or state-coloured
  fills).
- **Border colors** (121–135): `--color-resize-handle` (sky-500 in light themes,
  sky-400 in dark themes; desktop resize indicators only); voice-input tokens
  `--color-voice-input-surface` (sky-100 `#e0f2fe` light, sky-950 `#082f49` dark)
  and `--color-voice-input-wave` (sky-600 `#0284c7` light, sky-300 `#7dd3fc`
  dark), held as hex "because Tailwind 4's oklch sky palette renders slightly
  different colors"; then `--color-border`, `--color-border-hover`,
  `--color-card-border`, `--color-popover-border`, `--color-input-border`,
  `--color-input-border-hover`, `--color-input-border-focused`.
- **Semantic feedback colors** (137–154): `--color-workspace-admission-unread`
  (sky-500 light / sky-400 dark, for Hook and MCP pending-review dots, "Keep
  this reminder accent independent of the monochrome brand color");
  `--color-success`, `--color-warning`, `--color-destructive`, each with a
  `-foreground`; `--color-success-surface`, `--color-warning-surface`,
  `--color-destructive-surface`, each with a `-surface-foreground`;
  `--color-idle-task` with `--color-idle-task-surface`; `--color-diff-added` and
  `--color-diff-removed` with foregrounds. Rules: "Use semantic colors only for
  actual semantic states"; `*-surface` is for "translucent state chips and
  banners" paired with the matching foreground, "never add ad-hoc alpha in a
  component"; surface foregrounds "must preserve at least 4.5:1 contrast across
  shipped themes".
- **Blocking interaction colors** (156–163): ask tokens are legacy; confirmation
  tokens `--color-interaction-confirmation-surface` / `-foreground` are "used
  for all waiting badges". "Waiting badges use one green confirmation treatment
  ... Do not substitute `--color-success` for a waiting confirmation."
- **Workflow timeline colors** (165–185): a feature-scoped family,
  `--color-workflow-rule`, `--color-workflow-trace`,
  `--color-workflow-trace-strong`; lamps use the semantic status colours; agent
  avatars use "the fixed nine-color HEX palette defined in the workflow spec".
- **Overlay and utility colors** (187–203): `--color-toast` (the shared toast
  uses `bg-toast/60` with background blur and a `rounded-2xl` shell),
  `--color-tooltip`, `--color-tooltip-foreground`, `--color-tooltip-tag`,
  `--color-tooltip-tag-foreground`, `--color-tag`, `--color-find-highlight`,
  `--color-find-highlight-active`, `--color-hover`, `--color-selected`,
  `--color-primary`, `--color-primary-foreground`, `--color-secondary`.
- **Specialized color tokens** (205–236): a table of `--color-markdown-inline-code`
  (mapped to `--color-tag`), `--color-popover-header`, `--color-tab`,
  `--color-tab-active`, `--color-tab-border`, `--color-feedback-privacy-hint`,
  eight `--color-git-*` statuses (none, modified, added, deleted, renamed,
  untracked, ignored, descendant), and the mention-node triplets
  `--color-file-node*`, `--color-skill-node*`, `--color-command-node*` (each
  with `-hover` and `-foreground`). Git statuses "must use `text-git-*` /
  `bg-git-*`, rather than borrowing diff or warning tokens."

### 6.5 Color Usage Rules (lines 238–261)

- "Use semantic tokens, not raw one-off color values."
- Page roots: `bg-background + text-foreground`. Content containers: `bg-card` or
  `bg-surface`. Overlays: `bg-popover` or `bg-menu` with `border-popover-border`
  or `border-border`. Hover: `bg-hover`; selection: `bg-selected`. Default
  primary button: `bg-primary text-primary-foreground`.
- "Prefer text hierarchy to create information density before adding more
  borders or colors." "Keep brand color usage sparse and intentional."
- Never mix `bg-background`, `bg-card` and `bg-surface` "without a clear layering
  reason"; never replace semantic tokens with "ad hoc values like
  `text-white/60`, `border-white/10`, or arbitrary neutral alpha fills".
- `DesktopWindowFrame` uses `bg-background-alt` on macOS desktop; Windows, Linux
  and Web keep `bg-background-win-alt`.
- Linux desktop: a `16px` outer window-shell radius around the `12px` workspace
  panels with a `4px` outer inset; maximised windows use `0px`.
- Sub-section "Lucide 前景透明度" (254–261, Chinese): a Lucide icon in secondary or
  tertiary foreground is drawn "with an opaque stroke as a complete icon, then
  blended with the background as a whole, to avoid darkening where several paths
  cross". Secondary is 60 %; tertiary is 40 % in the light theme and 30 % in the
  dark theme. Text keeps the original translucent colours. Hover, group-hover,
  focus, disabled and data states must keep the icon level in step. The entry
  point is standard Lucide `stroke="currentColor"`; percentage modifiers such as
  `/50` and `fill-current` solid icons are supported. Acceptance is at 390px and
  1200px in Zai Light and Zai Dark.

### 6.6 Typography (lines 263–352)

- **Font families** (265–268): `font-sans` "for almost all interface text";
  `font-mono` "for paths, commands, code, identifiers, shortcuts, commit hashes,
  model IDs, and terminal-like data".
- **UI font tokens** (270–305): each `text-ui-*` utility maps to a `--text-ui-*`
  CSS token. The Appearance setting controls `--ui-font-size`, default `14px`.
  `text-ui-xl` = +4px (18px), `text-ui-lg` = +2px (16px), `text-ui-base` = base
  (14px), `text-ui-caption` = −1px (13px), `text-ui-sm` = −2px (12px),
  `text-ui-xs` = −4px (10px), `text-ui-2xs` = −5px (9px, "a restricted exception
  ... only for graph axis furniture", never content, labels or metadata).
  `text-ui-settings-title` / `lg:text-ui-settings-title-lg` = +10px / +16px (24px
  / 30px) with line-height ratios 4/3 and 1.2 (32px / 36px), reserved for the
  Settings page heading. `text-mobile-input-safe` is a fixed 16px. "Icons,
  spacing, radii, and other `rem`-based geometry must not scale with the
  interface font setting."
- **Type roles** (307–325): `text-ui-xl` for Markdown `h1`; `text-ui-lg` for
  `h2`; `text-ui-base` for `h3`–`h6`, body copy, common buttons, workspace and
  section titles; `text-ui-caption` for compact supporting copy one step below
  body; `text-ui-sm` for secondary copy, helper text, Tooltip copy and Markdown
  inline code; `text-ui-xs` for tooltip shortcuts, badges, compact labels,
  counters, "very weak metadata". Markdown `h3`–`h4` `font-semibold`, `h5`
  `font-medium`, `h6` `font-normal`. "Font size and color hierarchy are
  independent decisions": secondary copy pairs with `text-foreground-subtle`,
  weak metadata with `text-foreground-subtlest`. A legacy 13px UI size migrates
  to `text-ui-base` unless a compact-caption role is deliberate.
- **Markdown type scale** (327–343): message containers, body, links, code block
  header, tables and `h3`–`h6` are `text-ui-base`; inline code is
  `font-mono text-ui-sm`; code block body defaults to 14px and is configurable.
- **Typography rules** (345–352): "Prefer `font-medium` for headings and labels;
  avoid heavy weights unless there is a strong reason." Monospace "only where the
  content is inherently technical". Layouts must tolerate i18n expansion, and
  truncation must not be the only way a component survives translation.

### 6.7 Spacing (lines 354–372)

"Base spacing unit is `4px`." Recommended rhythm: `4px` tight icon/text spacing;
`8px` compact control padding and inline gaps; `12px` dense list items and menu
rows; `16px` standard card and panel padding; `20px` to `24px` larger sections or
dialog interiors. Rules: "Keep dense operational UI compact by default"; prefer
"a small set of repeated gaps and paddings instead of arbitrary values"; add
`min-w-0` where truncation or shrink is needed and `min-h-0` where scrolling must
be allowed; prefer `w-full + max-w-*` over hard-coded widths.

### 6.8 Radius (lines 374–434)

"Radius follows the nesting of visible rounded containers, not component
importance or layout depth." The document calls these rules "the target
specification; existing component defaults may still need migration."

- **Container hierarchy** (378–384): layout regions, wrappers and separators do
  not count. "The first rounded container starts at `rounded-xl`"; nested
  containers step down `rounded-lg` → `rounded-md` → `rounded-sm`, the minimum.
  "Cards, chat bubbles, tool blocks, and ordinary composite input shells follow
  this hierarchy; size or importance alone does not justify `rounded-2xl`."
- **Approved 2xl exceptions** (386–398): the main chat input shell
  (`ChatPromptEditor`); the conversation status floating panel; the Side Pane
  full-view floating composer, its drawer and answer bubble; the toast shell;
  brand icon backplates (welcome-screen brand art, plugin-detail icons).
- **Basic controls** (400–410): buttons, menu triggers, Input, Textarea and
  Select triggers default to `rounded-lg`. Control radius by nearest rounded
  parent: none or `rounded-xl` and above → `rounded-lg`; parent `rounded-lg` →
  `rounded-md`; parent `rounded-md` or `rounded-sm` → `rounded-sm`. "Control size
  and primary/secondary action emphasis do not independently change radius."
- **Dialogs** (412–417): dialog shells, including alert and confirmation
  dialogs, use `rounded-2xl`; only three preview dialogs (chat attachment
  preview, feedback screenshot preview, CUA screenshot preview) keep
  `rounded-xl`. The shell does not count toward the content hierarchy, which
  restarts at `rounded-xl`.
- **Menus and selection overlays** (419–426): dropdown menus, context menus,
  Select panels and the `@` / `/` suggestion panel use `rounded-lg` shells; menu
  items and option hover/selected backgrounds `rounded-md`; things nested inside
  an option `rounded-sm`; each submenu restarts at `rounded-lg`. "Other
  standalone popover containers follow the ordinary container hierarchy,
  starting at `rounded-xl`."
- **Shape exceptions and consistency** (428–434): "`rounded-full` is reserved
  exclusively for deliberate pill shapes or circles"; buttons, tags, counters and
  icon buttons "do not qualify for `rounded-full` merely because of their
  component type"; no arbitrary radius values and no bare `rounded` utility;
  same rules on desktop and mobile Web, across platforms and themes.

### 6.9 Sizing (lines 436–455)

- Icon sizes `size-3`, `size-3.5`, `size-4`, `size-5`, `size-6`; control heights
  `h-6`, `h-7`, `h-8`, `h-9`; square icon buttons `size-6`, `size-7`, `size-8`,
  `size-9`.
- "`size-4` is the default UI icon baseline" (16px).
- Button size variants are "a contract": `default(h-7)`, `xs(h-5)`, `sm(h-6)`,
  `lg(h-8)`; "Regular inputs prefer `h-9`; compact filters and inline inputs may
  use `h-7` or `h-8`."
- Fluid widths for content; fixed widths are acceptable for menus, popovers,
  dialogs and stable side panels (`w-52`, `w-64`, `w-80`, or
  `max-w-sm/md/lg/xl`). "Avoid arbitrary `w-[...]` and `h-[...]` for ordinary
  business UI." Page roots `h-full` or `min-h-screen`.

### 6.10 Components (lines 457–572)

- **Buttons** (459–483): six variants. Primary `bg-primary text-primary-foreground`;
  Outline "border-based, neutral surface, subtle hover"; Secondary
  `bg-secondary text-foreground`; Ghost "transparent until hover"; Destructive
  "semantic destructive fill"; Link "text-only with underline on hover". Sizes
  `xs`, `default`, `sm`, `lg`, `icon-*`. Rules: "Do not promote every action to
  primary"; "Keep icon-only buttons square"; "Preserve a clear action hierarchy
  within each panel."
- **Inputs** (485–497): default `bg-input border-input-border text-foreground`;
  hover `border-input-border-hover`; focus `border-input-border-focused` and
  `bg-input-focused`; `rounded-lg` by default. "Inputs should feel calm and
  integrated, not glowing by default." "Do not style ordinary inputs like
  cards."
- **Cards and Panels** (499–510): `bg-card border-card-border`, radius from
  `rounded-xl`; low-emphasis containers `bg-surface`; selected `bg-card-selected`;
  "Main content cards usually use `16px` horizontal padding". Cards "sit above
  the page background but below overlays".
- **Menus, Popovers, Dialogs** (512–543): menus use `bg-menu`, "compact rows",
  `rounded-lg`, `shadow-md`, `border border-popover-border` and "typically
  `p-1`"; option rows have a fixed `2px` vertical gap (`gap-0.5`); popovers and
  dialogs use `bg-popover` and `border-popover-border`; toasts use `bg-toast`,
  "compact padding, and stronger shadow". Overlay rules include: interactive
  overlays render above passive tooltips; menu rows "compact height,
  `rounded-md`, `px-2`, `gap-2`, and `text-ui-base`"; hover `bg-menu-hover`;
  "Disabled items should keep their layout and hierarchy, and usually only drop
  to a weaker text color"; "For selected items, prefer checkmarks, radio
  indicators, or trailing state markers over strong full-row selection fills";
  composite triggers use "a segmented shell: main action on the left, menu reveal
  on the right"; "Menu items should read as compact action rows, not miniature
  buttons."
- **Tabs and Selection States** (545–549): "Default inactive tabs remain
  neutral"; "Active tabs use a stronger surface contrast, not brand-fill
  blocks"; `bg-selected` for selected list rows or tabs.
- **Chat, Tooling, and Developer UI** (551–556): chat bubbles from `rounded-xl`;
  technical values in monospace; Diff UI uses diff-specific colours, not
  success/destructive; "Dense operational panels are preferred over
  marketing-card styling."
- **Extension slots** (558–572): shell-owned positions where extensions supply
  data only; "a plugin never provides HTML, SVG, or CSS for a slot". Slots:
  `composer.status`, the side pane launcher "Extensions" section, launcher view
  items, extension view tabs and logs tab, `nav.primary`, file viewer tabs,
  `composer.mention`, extension permissions. Icons come only from a Lucide
  whitelist of 27 names (`activity`, `bell`, `bot`, `chart-bar`, `chart-pie`,
  `clock`, `cpu`, `database`, `eye`, `file-text`, `gauge`, `git-branch`,
  `git-merge`, `git-pull-request`, `globe`, `info`, `layers`, `list`, `log-in`,
  `log-out`, `message-square`, `puzzle`, `sparkles`, `terminal`, `timer`,
  `zap`); anything else falls back to `PuzzleIcon`. Desktop only.

### 6.11 Elevation and Depth (lines 574–590)

"ZCode should use restrained depth. Layer primarily through background contrast,
borders, and radius before relying on heavy shadows." Levels: **Base** no
shadow; **Surface** "very subtle border-led separation"; **Overlay** `shadow-md`
for menus, popovers, dialogs; **Composer status panels** `--shadow-status-panel`
("a soft, broadly diffused shadow without a heavy bottom edge"); **Attention**
`shadow-lg` "only for toast, important floating cards, or rare emphasized
panels". "Background layering is usually more important than shadow strength."

### 6.12 Motion (lines 592–597)

"Keep transitions fast and low-drama." "Favor subtle fade, zoom, and directional
slide for overlays." "Motion should clarify state change, not decorate the
screen." "Avoid long, springy, or playful animations in the main workspace." The
document gives no durations or easing curves; section 1 says what the code has.

### 6.13 Workspace layout (lines 599–601)

"Desktop and wide Web workspace content uses independent conversation, bottom
terminal, and Side Pane frames." The conversation frame holds `WorkspaceHeader`
and the conversation; frames "use their own background and border, with 4px
resizable gaps matching the macOS outer inset". Resize handles have a transparent
4px hit area and show a 2px `foreground-subtlest/50` line on hover, focus or
drag. "Layout frames do not count toward content radius levels." "Mobile remote
control retains its single-column and drawer presentation." Points to
`docs/design/workspace-independent-panels.md`.

### 6.14 Responsive Behavior (lines 603–631)

"The product is desktop-first, but UI must remain functional on smaller
screens." Start from a stable base layout, then add breakpoints; use them "mainly
for layout, width, visibility, and density changes"; never change a component's
semantic meaning across breakpoints; "Preserve primary actions at all
breakpoints". Breakpoint roles: `sm:` dialog width, button arrangement;
`md:` grid columns and form layout; `lg:` desktop toolbar visibility and
secondary information density; `xl:` chat and complex content; `2xl:` wide-screen
reading-width caps; `compact-web:` "Phone and narrow Web (`< 40rem` without a
desktop platform class) layout corrections that must not change narrow desktop
windows; CSS only".

### 6.15 Accessibility and Internationalization (lines 633–640)

Keyboard navigation "as a first-class interaction path"; keep the repo's
established focus styling, with no shared `!important` outline on dialog
descendants, remote controls or settings navigation, also in forced-colors mode;
"Ensure contrast remains safe in light, dark, and Zai modes"; layouts tolerate
longer translations; "Avoid icon-only meaning when a text label is practical";
"Use semantic status colors together with readable text, never by color alone."

### 6.16 Implementation Guidance (lines 642–648)

Reuse semantic Tailwind utilities before adding tokens; reuse
`packages/ui/src/components/ui/` before inventing one-off variants; "Match
current density and component proportions"; classify a new need as structure,
surface, interaction or state before choosing tokens; "When in doubt, prefer
quieter UI and stronger information hierarchy."

### 6.17 Do (lines 650–659)

Use semantic colour tokens consistently; keep background, card and overlay
surfaces distinct; keep controls compact and operational; express density
through text hierarchy; monospace for technical values; support all shipped
themes; design for desktop, web and cross-platform constraints; account for
localisation and long labels.

### 6.18 Don't (lines 661–669)

No raw one-off colours; no large brand-colour fills; no arbitrary radii,
shadows, widths or heights "without a stable system reason"; do not make menus
and dialogs airy; no semantic error or success colours as decoration; no
components that "only look correct in one theme"; no trading "clarity for visual
novelty in tool-heavy screens".

### 6.19 Remote connection progress (RDUX-03) (lines 671–677)

`--color-progress-surface` / `--color-progress-surface-foreground` express work
in progress. Remote state mapping: connected → success; connecting or updating →
progress; disconnected → neutral surface with subtle foreground; needs attention
→ warning; failed → destructive. SSH, WSL and Docker tokens are "reserved for
connection type labels, never connection status"; "Always include visible status
text outside the connected state". Last paragraph (Chinese):
`--color-remote-foreground-muted` (`text-remote-foreground-muted`) is the
readable secondary text level for remote wizards, device cards, logs, sidebar
device labels and settings navigation, light `#595959`, dark `#b3b3b3`, at least
4.5:1 on sidebar, popover, surface, card, selected and background; the Zai Light
SSH type-label foreground is `#0867ce` on `#ebf4ff`, at least 4.5:1.

## 7. How ZCode's own interface presents usage and quota

Scope: the code paths, read 2026-11-27 and 2026-11-28 at commit `a4b4445`. Paths
in this section are relative to `packages/ui/src/` unless they start with
`docs/`. Classes are quoted as the code has them; px at the default root size.
Everything is [high] (read in the source) unless marked.

### 7.1 The Coding Plan usage and upgrade surfaces

**Where quota is shown.** Three surfaces are mounted in the current code, plus
a badge and a dialog:

| Surface | Mounted at | Form |
|---|---|---|
| Composer context panel (hover on the ring) | `chat-input-toolbar/contextUsage.tsx` line 1077 renders `ChatCodingPlanUsageRemainingPanel` (`chat-input-toolbar/CodingPlanContextUsage.tsx`) | compact meters, 320px popover |
| Settings › Usage stats › Coding Plan tab | `settings/UsageStatsSection.tsx` › `settings/usage-stats/CodingPlanUsagePanel.tsx` | tiles, activity strip, charts |
| Settings › Models › provider detail, the plan card | `settings/model-provider-section/Detail.tsx` lines 600 and 720 › `CodingPlanStatusPanel` in `StatusCards.tsx` | plan card with meters |
| Sidebar account menu | `WorkspaceSidebarFooter.tsx` line 287 | plan badge beside the user name, two menu items |
| Reset dialog | `components/coding-plan-quota-reset/CodingPlanQuotaResetDialog.tsx` | opened from any of the first three |

`CodingPlanUsageRemainingPanel.tsx` (header, audience tag, compact rows) is
**not rendered anywhere** in this commit: a search for
`<CodingPlanUsageRemainingPanel` finds no call site. Its helpers are reused by
the composer panel, and its layout is still described in
`docs/ui/sidebar-coding-plan-usage.md`. I record it last, as a dormant pattern.

#### 7.1.1 Composer context panel

Host: a hover card of fixed width `!w-80` (320px) [`contextUsage.tsx` 399;
`docs/ui/chat-input-context-coding-plan-usage.md`].

```text
ChatCodingPlanUsageRemainingPanel            ["border-t border-border pt-2" when separated]
├─ header  <div class="flex min-w-0 items-center mb-2 gap-3">
│  ├─ <span class="min-w-0 truncate text-ui-base font-medium text-foreground">  剩余额度 / Usage remaining
│  ├─ CodingPlanQuotaResetOpportunity  placement="tooltip"      (only while a reset is available)
│  └─ CodingPlanUsageHeaderAction       (state icon, then a "更多 / More" link)
└─ <div class="grid gap-2 grid-cols-{1|2|3}">
   ├─ ChatCodingPlanUsageMeter × N      (five-hour, weekly, tool calls)
   └─ ChatCodingPlanMcpUsageMeter       (col-span-3 row, only when the MCP quota exists)
```

- Column rule (`chat-input-toolbar/contextQuotaMeterGrid.ts`): one item →
  `grid-cols-1`, two → `grid-cols-2`, three or more → `grid-cols-3`; gap 8px.
- Header action (`chat-input-toolbar/CodingPlanUsageHeaderAction.tsx`): a
  24px state slot: loading `LoaderCircle size-3.5 animate-spin` in
  `text-foreground-subtle`; refreshed `CheckIcon size-3.5` in `text-success`;
  failed `InfoIcon size-3.5` in `text-warning`; then the link
  `inline-flex h-6 shrink-0 items-center gap-0.5 text-ui-sm text-foreground-subtle
  hover:text-foreground hover:underline` with `ChevronRightIcon size-3.5`.
- Meter (`ChatCodingPlanUsageMeter`, `CodingPlanContextUsage.tsx` 88–172), in
  tree order:
  1. `min-w-0 space-y-1.5`
  2. label row `flex min-h-5 min-w-0 items-center gap-1` inside
     `min-w-0 space-y-0.5 text-ui-sm`; label `min-w-0 truncate
     text-foreground-subtle` (12px, regular); optional reset action (7.1.5)
  3. value row `relative min-w-0 overflow-hidden whitespace-nowrap text-ui-sm
     tabular-nums`: value `font-mono text-foreground`, then `" · "` and the
     reset time in `text-ui-xs text-foreground-subtle`; the time is removed by
     measurement when the row cannot hold it
  4. track `h-1.5 overflow-hidden rounded-full bg-surface-hover` (6px);
     fill `h-full rounded-full transition-[width] duration-500 ease-out
     motion-reduce:transition-none`, `min-w-1.5` when above zero, width =
     remaining percentage
- MCP full row (`ChatCodingPlanMcpUsageMeter.tsx` 87): `col-span-3 mt-1 flex
  min-w-0 items-center gap-2 border-t border-border pt-1.5 text-ui-sm`; label
  with a 16px info button (`inline-flex size-4 ... rounded-full
  text-foreground-subtle hover:text-foreground`); value pushed right
  (`ml-auto ... text-ellipsis`); same bar.
- States: loading `flex items-center gap-2 p-2 text-ui-base
  text-foreground-subtle` with a 14px spinner and "同步中... / Syncing...";
  failed or unavailable → `CodingPlanUsageNotice`
  (`chat-input-toolbar/CodingPlanUsageNotice.tsx`): `col-span-full flex w-full
  min-w-0 items-center gap-2 rounded-lg bg-surface px-2.5 py-2 text-ui-base
  text-foreground-subtle`, `InfoIcon size-3.5 text-warning`, message in
  `text-foreground` truncated, optional 24px refresh `button` `rounded-md
  text-foreground-subtle hover:bg-hover hover:text-foreground`.

#### 7.1.2 Settings › Usage stats › Coding Plan

The page head carries the section title and, beside it, the source tabs
(`SettingsUsageProviderTabs`, `SettingsPage.tsx` 176–222): a row `flex items-
center gap-1.5` of `SegmentPill` buttons (`settings/PluginStoreListView.tsx`):
`rounded-full px-3 py-1 text-ui-base font-medium transition-colors`, active
`bg-selected text-foreground`, inactive `text-foreground-subtle hover:bg-hover
hover:text-foreground`. Labels: "应用用量 / App usage", then "个人套餐 /
Individual Plan" or each team's organisation name [`docs/ui/coding-plan-usage-quota-title.md`].

Component tree of `CodingPlanUsagePanel.tsx`:

```text
CodingPlanUsagePanel                                  <div class="space-y-5">
├─ UsageStatsErrorNotice                              (only on error; inline, no container)
├─ UsageEmptyState                                    (loading, or no connected plan)
└─ with a snapshot:
   ├─ CodingPlanQuotaCards                            <section class="space-y-4">          lines 319–555
   │  ├─ header <div class="flex flex-wrap items-center justify-between gap-3">
   │  │  ├─ left <div class="flex min-w-0 flex-wrap items-center gap-2">
   │  │  │  ├─ <h3 class="text-ui-lg font-medium text-foreground">      剩余额度 / Quota remaining
   │  │  │  └─ CodingPlanQuotaResetOpportunity placement="inline"
   │  │  └─ right <div class="flex flex-wrap items-center justify-end gap-2 text-ui-base text-foreground-subtle">
   │  │     ├─ 最近刷新时间：{time} / Last refreshed: {time}
   │  │     └─ Button ghost icon-sm  (RefreshCw size-3.5)
   │  └─ cards <div class="flex flex-col gap-3 lg:flex-row">
   │     └─ quota tile × N <div class="min-w-0 flex-1 rounded-xl bg-surface/70 p-4">
   │        ├─ title row  <div class="flex min-h-5 min-w-0 items-center gap-1">
   │        │   ├─ <span class="min-w-0 truncate text-ui-base text-foreground">
   │        │   ├─ info button (MCP only): inline-flex size-4 rounded-full text-foreground-subtle hover:text-foreground, InfoIcon size-3.5
   │        │   └─ reset action (five-hour and weekly only)
   │        ├─ value row  <div class="mt-1 flex min-w-0 items-baseline gap-1.5">
   │        │   ├─ <span class="text-ui-xl font-semibold text-foreground">        e.g. 87%
   │        │   └─ <span class="min-w-0 truncate text-ui-base text-foreground-subtle">  reset date and time
   │        └─ meter      <div class="mt-3 h-2 overflow-hidden rounded-full bg-background">
   │            └─ <div class="min-w-2 h-full rounded-full transition-[width] duration-500 ease-out motion-reduce:transition-none">
   ├─ CodingPlanActivitySection                       <section class="space-y-4">          lines 583–658
   │  ├─ <h3 class="text-ui-lg font-medium text-foreground">           活跃度 / Activity
   │  ├─ stat strip <div class="flex flex-col overflow-hidden rounded-xl bg-surface sm:flex-row sm:items-center">
   │  │  ├─ item × 5 <div class="min-w-0 flex-1 px-4 py-3 text-center">
   │  │  │  ├─ value <div class="truncate text-ui-lg font-medium text-foreground">
   │  │  │  └─ label <div class="mt-1 flex min-w-0 items-center justify-center gap-1 text-ui-base text-foreground-subtle">
   │  │  └─ divider between items <div class="hidden h-7 w-px bg-border sm:block">
   │  └─ UsageHeatmap
   └─ CodingPlanUsageTrendsSection                    <section class="space-y-5">          lines 557–581
      ├─ header: <h3 class="text-ui-lg font-medium text-foreground"> 用量趋势 / Usage trends
      │          + CodingPlanRangeSelector (SegmentedTabs: 近 7 日 / 近 30 日)
      ├─ CodingPlanUsageDetailSection                 <section class="space-y-4">          lines 660–867
      │  ├─ CodingPlanUsageDetailSummary              <div class="grid gap-3 sm:grid-cols-3">
      │  │  └─ tile × 3 <div class="rounded-xl bg-surface/70 p-4">
      │  │     ├─ value <div class="truncate text-ui-lg font-medium text-foreground">
      │  │     └─ label row <div class="mt-1 flex min-w-0 items-center gap-2 text-ui-base text-foreground-subtle">
      │  │        └─ trend <span class="shrink-0 text-ui-base text-success | text-destructive">
      │  └─ panel <div class="rounded-xl bg-surface/70 p-3">
      │     ├─ controls <div class="flex flex-wrap items-center gap-2">  SegmentedTabs (积分消耗 | 用量消耗) · <div class="h-4 w-px bg-border"> · SegmentedTabs (模型 | 工具)
      │     ├─ legend  <div class="mt-3 flex flex-wrap items-center gap-3 text-ui-sm">  (toggle buttons, 7.2)
      │     └─ <div class="mt-3"> CodingPlanUsageBarChart
      └─ CodingPlanHealthSection                      <section class="space-y-4">          lines 977–1024
         ├─ header: <h3 class="text-ui-lg font-medium text-foreground"> 系统健康度 / System health
         │          + <span class="text-ui-sm text-foreground-subtle"> 近 7 日 / Last 7 days
         └─ panel <div class="rounded-xl bg-surface/70 p-3"> CodingPlanUsageLineChart
```

Quota tiles, in words [ZC `CodingPlanUsagePanel.tsx` 374–552]:

- Which tiles: only limits the API really returns. Five-hour =
  `TOKENS_LIMIT` (or `CREDIT_LIMIT`) with `unit` 3, `number` 5; weekly = `unit`
  6; tool calls = `TIME_LIMIT` `unit` 5, `number` 1; MCP = `mcpQuota.aggregate`
  [`lib/codingPlanQuotaPresentation.ts`]. A tile list of length zero hides the
  whole section.
- Labels: "5 小时剩余 / 5-hour remaining", "每周剩余 / Weekly remaining",
  "工具调用 / Tool calls", "ZCode MCP".
- Fill colour per tile, in that order: `var(--color-usage-chart-1)` (blue),
  `-2` (green), `-3` (purple), `-5` (orange).
- The tile has no border and no shadow: `rounded-xl bg-surface/70 p-4`, the
  page showing 30 % through. The bar's track is the page colour
  (`bg-background`), 8px tall, so the bar reads as a cut-out in the tile.
- Order on the page: quota, activity, trends. The panel's top-level blocks are
  20px apart (`space-y-5`); each section puts 16px between its heading and its
  content (`space-y-4`), except the trends section, which uses 20px.
- Responsive rule stated in the code (line 438–440): the group is "either all
  vertical or all horizontal" — `flex flex-col gap-3 lg:flex-row`; it never
  breaks into an n+1 arrangement. The doc adds: "窄屏需要自动降到单列" (narrow
  screens drop to one column).
- The number is the **remaining** share. `getQuotaRemainingPercentage`
  returns `100 - limit.percentage` because the API's `percentage` is the used
  share; `formatQuotaRemainingPercentage` prints `--` when unknown, otherwise
  no decimal at 10 % and above, one decimal below, followed by `%`
  [`lib/codingPlanQuotaPresentation.ts` 72–96].
- Reset time formats (`formatQuotaResetTime`): `date` = short month and day;
  `adaptive` = clock time if the reset is today, otherwise the date; the Usage
  page uses the full date and time (`format: "dateTime"`), the plan card uses
  time-or-date for the five-hour limit and date for the others, the composer
  panel uses clock time for five-hour and date for the rest.
- Refresh: the header shows "最近刷新时间：{time} / Last refreshed: {time}"
  with a full date-time, and a 24px ghost refresh button. The policy
  [`docs/usage-remaining-refresh-policy.md`; `docs/ui/coding-plan-usage-quota-title.md`]:
  "缓存优先 + 用户访问时校正" (cache first, corrected when the user opens a
  surface): no periodic polling and no `nextResetTime` timer; the cached
  snapshot is shown at once and loading appears only with no cache; requests
  share a 1-minute freshness window per account and plan; a manual refresh, a
  login or token change and a completed purchase bypass that window; failures
  back off 30 s, 60 s, 120 s, 300 s; quota is core data (its failure is an
  error), trends and activity are optional (a failed one is just cleared).
- Activity strip: five centred cells in one rounded strip (stacked below the
  `sm` breakpoint, side by side above it, 28px vertical hairlines between):
  累计 Token 数 / Total tokens, 峰值 Token 数 / Peak tokens (date behind an info
  icon), 累计使用时长 / Total usage duration, 当前连续天数 / Current streak,
  最长连续天数 / Longest streak. Value 16px medium, label 14px secondary.
- Summary tiles (only with credit data): Cache 命中率 / Cache hit rate, 积分总数
  / Credits total, 日均积分 / Average daily credits, each with a signed
  percentage trend in `text-success` or `text-destructive`.

#### 7.1.3 The plan card (Settings › Models)

[`settings/model-provider-section/StatusCards.tsx` 64–105, 722–1049;
`CodingPlanStatusMeta.tsx`; `CodingPlanStatusActions.tsx`]

```text
PlanStatusCardSurface                         <div class="rounded-xl border border-border bg-surface p-4">
├─ header <div class="flex min-w-0 items-center justify-between gap-3 max-sm:flex-col max-sm:items-stretch">
│  ├─ left <div class="min-w-0 space-y-1">
│  │  ├─ <div class="flex min-w-0 flex-wrap items-center gap-1">
│  │  │  ├─ <h3 class="min-w-0 truncate text-ui-lg font-semibold leading-5 text-foreground">   plan name
│  │  │  └─ title accessory (billing-discount badge)
│  │  └─ meta <div class="mt-1 flex min-w-0 flex-wrap items-center gap-x-2 gap-y-1">
│  │     └─ CodingPlanStatusMeta <span class="flex flex-wrap items-center gap-1.5 text-ui-base text-foreground-subtle">
│  │        status · "{date} 到期 / Expires {date}" or renew date · link actions
│  └─ right (trailing action) <div class="shrink-0 max-sm:flex max-sm:w-full max-sm:[&>button]:w-full">
│     buttons size="lg": Login / Disconnect / Upgrade
├─ divider <div class="my-4 border-t border-border">
└─ usage content
   └─ CodingPlanUsageSummaryCards             <div class="space-y-2">
      ├─ <div class="flex min-w-0 flex-wrap items-center gap-1">
      │  ├─ <h4 class="text-ui-base font-medium text-foreground">      剩余额度 / Quota remaining
      │  └─ CodingPlanQuotaResetOpportunity placement="inline"
      └─ <div class="flex w-full gap-2 max-sm:flex-col">
         └─ PlanUsageMetricCard × N <div class="min-w-0 flex-1 rounded-lg bg-surface p-3">
            ├─ title row <div class="flex min-h-6 min-w-0 items-center gap-1">
            │  ├─ <span class="min-w-0 truncate text-ui-base font-medium text-foreground">
            │  ├─ info button (MCP), reset action (five-hour, weekly)
            ├─ model line (token limits) <div class="truncate text-ui-xs text-foreground-subtle mt-1">
            ├─ value row <div class="mt-2 flex min-w-0 items-baseline gap-1.5">
            │  ├─ <span class="text-ui-lg font-semibold leading-none text-foreground">
            │  └─ <span class="min-w-0 truncate text-ui-sm text-foreground-subtle">
            └─ meter <div class="mt-2 h-1.5 overflow-hidden rounded-full bg-secondary">
```

- Meta line pieces are separated by a middle dot `·`
  (`CodingPlanMetaSeparator`); link actions are `text-ui-base font-medium
  text-brand underline-offset-2 hover:text-brand/80 hover:underline`
  ("管理 / Manage", "解除绑定 / Disconnect"). Subscription date: short month
  and day, the year only when it differs from the current one.
- Trailing actions: `Button size="lg"`; the upgrade button is a
  `CodingPlanEntryButton size="lg"` with `RocketIcon size-3.5`; when a
  billing discount is active it becomes `button-gradient rounded-full
  pr-[5px] text-white` (gradient `linear-gradient(to bottom right, #191a1d,
  #747689)`, ZC-CSS 1030–1032) with a discount pill. Below `sm` the action
  goes full width under the title.
- Title sizes step by level: card title `text-ui-lg font-semibold`, section
  heading inside the card `text-ui-base font-medium`, tile label
  `text-ui-base font-medium`, tile value `text-ui-lg font-semibold`.
- A Start Plan variant of the same card shows a pending line in `text-success`
  and a refresh chip `Button outline xs` with `rounded-full
  border-success/30 bg-success/14 px-2.5 font-medium text-success`
  [`CodingPlanStatusMeta.tsx` 144–180].

#### 7.1.4 The same meter at three sizes

| | Composer panel `ChatCodingPlanUsageMeter` | Plan card `PlanUsageMetricCard` | Usage page quota tile |
|---|---|---|---|
| Container | none | `rounded-lg bg-surface p-3` (8px, 12px) | `rounded-xl bg-surface/70 p-4` (12px, 16px) |
| Label | `text-ui-sm text-foreground-subtle` (12px, regular) | `text-ui-base font-medium text-foreground` | `text-ui-base text-foreground` (regular) |
| Value | `font-mono text-foreground` at `text-ui-sm` | `text-ui-lg font-semibold leading-none` (16px) | `text-ui-xl font-semibold` (18px) |
| Reset time | `text-ui-xs text-foreground-subtle`, after `" · "` | `text-ui-sm text-foreground-subtle` | `text-ui-base text-foreground-subtle` |
| Gap value to bar | 6px (`space-y-1.5`) | `mt-2` 8px | `mt-3` 12px |
| Track | `h-1.5 bg-surface-hover` (6px) | `h-1.5 bg-secondary` (6px) | `h-2 bg-background` (8px) |
| Fill | `rounded-full`, width = remaining %, `duration-500 ease-out` | same | same, `min-w-2` |
| Colour | `--color-usage-chart-1/2/3/5` | same | same |
| Layout | 1–3 equal columns, `gap-2` | `flex gap-2 max-sm:flex-col` | `flex flex-col gap-3 lg:flex-row` |

So the canonical ZCode quota meter is: a small label, a large bold percentage
on the same baseline as a small secondary reset time, and a thin pill bar in a
chart colour whose length is the remaining share. Only the composer variant
sets the number in monospace; the two Settings variants use the sans face,
semibold.

#### 7.1.5 Reset Card surfaces

ZCode's own words for it are "重置额度 / reset available" and the dialog title
"可重置额度 / Resettable quota" (strings `codingPlan.quotaReset.*`).

- Opportunity pill (`CodingPlanQuotaResetOpportunity.tsx` 72–89): `inline-flex
  h-5 shrink-0 items-center overflow-hidden whitespace-nowrap rounded-full
  bg-interaction-confirmation-surface px-1.5 text-ui-sm font-medium
  text-interaction-confirmation-foreground`, a `GiftIcon size-3`, and the label
  "{count} 次重置额度 / {count} reset available" (with several: "获得{count}次重置额度
  / Get {count} reset quotas"). It is the green confirmation pair, not brand
  black or white. Inline placement adds the countdown `ml-2 shrink-0
  font-normal text-interaction-confirmation-foreground/80 tabular-nums`
  ("剩余 {time} / Expires in {time}"); tooltip placement puts the countdown in
  a tooltip. It opens by growing from `max-w-0 px-0 opacity-0` to `max-w-64
  opacity-100` over 200ms, so it never jumps the row.
- Inline action beside a meter label (`CodingPlanQuotaResetAction.tsx`
  176–253): idle `Button ghost xs` with `rounded-md bg-interaction-confirmation-surface
  px-1 text-ui-sm text-interaction-confirmation-foreground` and the label "重置
  / Reset"; processing: the same with a 12px spinner; just completed: `Button
  ghost xs` `rounded-md px-1 text-ui-sm text-success` with a zooming
  `CheckIcon size-3`; completed earlier: plain text `inline-flex min-h-5
  items-center text-ui-xs text-foreground-subtlest tabular-nums` ("已重置 /
  Reset", tooltip with the time). All three are 20px tall so the meter rows
  stay aligned. On all three surfaces this action only opens the dialog; the
  reset itself is performed by the dialog's green button (comment at
  `CodingPlanContextUsage.tsx` 389: "额度标题旁入口只打开统一弹窗；真正核销由弹窗内对应类型按钮触发").
  Confetti (`burstCodingPlanQuotaResetConfetti`) bursts from the action's
  "已重置" text when the composer panel opens after an automatic or operational
  reset, and from the clicked button on a direct reset (`autoCelebrateCompletedAt`,
  `onCelebrate`).
- Countdown units: "{days}d {hours}h", "{hours}h {minutes}m", "{minutes}m
  {seconds}s" (zh: "{days} 天 {hours} 小时", "{hours} 小时 {minutes} 分",
  "{minutes} 分 {seconds} 秒").
- Reminder in the composer (`chat-input-toolbar/contextQuotaResetOpportunityReminder.tsx`
  142–192): `inline-flex items-center gap-1.5 text-ui-sm` with `GiftIcon
  size-3.5 text-success`; its expiring state shows an `AlarmClock size-3.5
  animate-zcode-alarm-ring text-warning` (±10° rock, 600ms) beside a warning
  pill `inline-flex h-3.5 items-center rounded-full bg-warning/10 px-1.5
  text-ui-xs font-medium tabular-nums text-warning` and a `rounded-full
  text-foreground-subtle` dismiss button.
- Status text (`CodingPlanQuotaResetStatus.tsx`): `inline-flex items-center
  gap-1.5 text-ui-base`: processing = spinner + "正在重置 5 小时额度…";
  done = `CheckIcon size-3.5` + "5 小时额度已重置" in `text-success`.

Dialog (`CodingPlanQuotaResetDialog.tsx` 259–511), built on the shared
`Dialog`:

```text
DialogContent  class="w-[min(480px,calc(100vw-2rem))] max-w-none gap-5"    (+ rounded-2xl, border, bg-popover, p-4, shadow-md)
├─ title row <div class="flex min-w-0 items-center gap-1.5 pr-8">
│  ├─ (confirm step) Button ghost icon-sm -ml-1.5, ArrowLeftIcon size-4
│  └─ DialogTitle class="min-w-0 truncate text-ui-lg font-medium text-foreground"
├─ list step
│  ├─ section "剩余额度 / Remaining quota": <div class="grid gap-2 grid-cols-{1|2|3} max-sm:grid-cols-1">
│  │  └─ tile <div class="min-w-0 rounded-lg bg-surface p-3">
│  │     ├─ label <div class="truncate text-ui-sm text-foreground-subtle">
│  │     ├─ value row <div class="mt-2 flex min-w-0 items-baseline gap-1.5">  text-ui-lg font-semibold leading-none + text-ui-xs reset time
│  │     └─ meter <div class="mt-2 h-1.5 overflow-hidden rounded-full bg-background/50">
│  └─ section "可重置额度 / Available resets"
│     └─ <div class="relative">  scroll list max-h-[262px] overflow-y-auto overscroll-contain pr-1, 32px fade masks from bg-popover
│        └─ row <div class="pb-2"> <div class="flex min-w-0 items-center gap-3 rounded-lg bg-surface p-3 hover:bg-surface-hover">
│           ├─ left <div class="min-w-0 flex-1">
│           │  ├─ <div class="flex min-w-0 items-center gap-1.5">  text-ui-base title ("5 小时额度重置" / "周额度重置") + count pill h-5 rounded-full bg-interaction-confirmation-surface px-1.5 text-ui-sm ("×{count}")
│           │  └─ <div class="mt-0.5 truncate text-ui-sm text-foreground-subtle tabular-nums">  "{time}后过期" / "Soonest expires in {time}"
│           └─ Button default sm class="bg-success text-success-foreground hover:bg-success/80"   "重置 / Reset"; spinner while processing; "已重置" with a check on success; the row then collapses (grid-rows 1fr → 0fr, 200ms)
└─ confirm step <section class="flex flex-col gap-5 animate-in fade-in-0 duration-150">
   ├─ tile <div class="rounded-lg bg-surface p-4">: label text-ui-sm text-foreground-subtle; <div class="mt-2 flex items-center gap-2 tabular-nums">
   │     current value (text-ui-lg font-semibold leading-none text-foreground-subtle) → ArrowRightIcon size-4 text-foreground-subtlest → "100%" (same size, text-foreground)
   ├─ <p class="text-ui-sm text-foreground-subtle">  会用掉 1 次重置机会（{date}到期），重置后无法撤销。
   └─ actions <div class="flex justify-end gap-2">  Button outline sm (取消) + Button default sm bg-success text-success-foreground (重置)
```

Behaviour that shapes the layout: the confirm button only acts 500ms after the
step opens (`CONFIRM_ARM_DELAY_MS`); Esc on the confirm step returns to the
list; a success state shows for 600ms and the row takes 820ms to collapse; the
reset button is green (`bg-success`) in both themes, the only green primary
action in the quota UI.

#### 7.1.6 Sidebar account menu

`WorkspaceSidebarFooter.tsx` 262–300 and `WorkspaceSidebarFooterUsageSummary.tsx`
485–509: the menu head is `flex max-w-80 items-center gap-2 px-2 py-1.5` with
an avatar (`AvatarFallback bg-background text-foreground`), the name
`truncate text-ui-base font-medium`, the plan badge wrapped so that it shows
"浅边框、透明底色和常规字重" (`flex shrink-0 [&>span]:border-border/50
[&>span]:bg-transparent [&>span]:font-normal`), and under it `flex min-w-0
items-center gap-1 text-ui-sm text-foreground-subtle` with "ID: {id}" and a
copy icon button [`docs/ui/workspace-sidebar-footer.md`]. The badge itself
(`WorkspaceSidebarFooterPlanBadge`): `min-w-0 max-w-20 shrink truncate
rounded-full border border-border bg-surface px-1 py-px text-ui-xs font-medium
leading-normal text-foreground-subtle`; it names the level (Pro / Max) or
"团队 / Team". Then a divider and two `DropdownMenuItem`s with `size-4` icons:
"使用统计 / Usage stats" (`BarChart3Icon`) and "升级 / Upgrade" or "续期 /
Renew" (`RocketIcon`). The quota itself is not shown in this menu any more
("避免同一信息在头像菜单里形成重复入口").

Dormant compact form (`CodingPlanUsageRemainingPanel.tsx` 306–433, not
mounted): section header `border-b border-border px-3 py-2.5` with the title
`text-ui-base font-medium`, an audience pill `rounded-full border border-border
bg-surface px-2 py-0.5 text-ui-xs font-medium leading-none text-foreground-subtle`
("个人 / Individual", "团队 / Team"), a "更多" link button `h-6 gap-0.5 px-0
text-ui-sm`, and an icon segmented switch `rounded-lg bg-surface p-0.5` whose
items are `size-6 rounded-md` (active `bg-card text-foreground shadow-sm`); body
`px-3 py-2` with rows `grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3
py-1.5` (label `text-ui-sm text-foreground`, value `font-medium
text-foreground`, reset time `text-foreground-subtle`, value group `max-w-36`);
states: loading row, red error box, notice paragraph.

#### 7.1.7 Exhaustion

`ChatErrorBanner.tsx` 284–443: a centred row `flex w-full justify-center`
holding `w-full flex flex-wrap items-center gap-2 rounded-xl bg-surface
backdrop-blur-md border-[0.5px] border-border py-2 pl-3 pr-2`; content `flex
min-w-0 flex-1 items-center gap-2 text-ui-base text-foreground` with
`InfoIcon size-4` (or `AnchorIcon` for a blocked hook) and the message
`min-w-0 font-medium truncate`; actions are `Button variant="secondary"
size="sm"` (the upgrade one carries `RocketIcon size-3.5`); dismiss is `Button
ghost icon-sm` with `X size-4`. So exhaustion is a neutral surface banner with
medium-weight text and secondary buttons, not a red block. The message for a
Coding Plan limit is `chat.quota.providerLimited`: "当前账户额度或套餐已达到使用限制。请升级或调整套餐后继续。"
/ "The current account quota or plan limit has been reached. Upgrade or adjust
the plan to continue." The trigger codes and the Start Plan variants are in the
sibling note (CP6); I did not re-derive them.

#### 7.1.8 Upgrade and purchase

- Entry points: the plan card's `size="lg"` upgrade button (7.1.3), the sidebar
  menu item, and the exhaustion banner's secondary button. Entry copy by
  state: `Buy plan` with no paid plan, `Upgrade` on Start Plan or when a
  higher tier exists, `Change plan` otherwise [`docs/coding-plan-purchase-panel-flow.md`
  63–70].
- The purchase page itself is the official website in an embedded webview:
  `CodingPlanUpgradeDialog.tsx` only mounts `CodingPlanEmbeddedWebviewDialog`
  (`settings/CodingPlanEmbeddedWebviewDialog.tsx`), a full-cover surface
  `fixed inset-0 z-50 flex flex-col overflow-hidden bg-background pt-12
  text-foreground` with a hidden-scrollbar column; its own chrome is limited to
  a notice card `mb-3 flex items-center justify-between gap-3 rounded-xl border
  border-border bg-surface p-3 text-ui-base text-foreground-subtle` with a
  `Button sm outline` refresh action, and an error card `rounded-xl border
  border-border bg-surface p-4` with `text-ui-base text-foreground-subtle`, a
  `font-medium text-foreground` title, a `text-ui-sm` detail and `sm` outline
  and ghost buttons [`settings/CodingPlanEmbeddedWebviewDialog.tsx` 473–527].
  So there is no ZCode-native pricing UI to copy: plan cards, billing-cycle
  choice and payment are the website's.
- The flow document describes five states (plan, billing cycle, payment
  confirmation, payment, success) on "a page surface covering the settings
  content", with back and close icon buttons of `size-8` and `rounded-xl`
  [`docs/coding-plan-purchase-panel-flow.md` 21–60]. Its ASCII sketch of the
  plan card is dated 2026-06-14 and no longer matches 7.1.3.

#### 7.1.9 Peak hours

ZCode's interface has no dedicated Peak Hours surface. Searching the English
and Chinese locales for "peak" and "高峰" finds only:

- a Max-plan benefit line in the purchase copy: "高峰资源优先 / Peak-time
  resource priority" (BigModel) and "高峰期优先保障 / Peak-time priority"
  (Z.ai) (`settings.modelProvider.codingPlan.*.purchase.plan.max.detail3`);
- the two health series "Max&Pro 高峰期平均 Decode 速度 / Max&Pro peak average
  decode speed" and "Lite 高峰期平均 Decode 速度 / Lite peak average decode
  speed", fixed to the last 7 days;
- app-usage metrics "峰值时段 / Peak hour", "峰值日期 / Peak day", "峰值强度
  / Peak intensity" (`settings.usage.peakHour`, `dailyChart.peak`,
  `heatmap.intensity`);
- the idle-time task warning "此任务会在高峰时段运行，可能导致执行出错。"
  (`offPeak.edit.peakHoursWarning`).

No string states the peak window itself. A phone app that shows Peak Hours
must take the window from the sibling note (OV), not from ZCode.

#### 7.1.10 Official strings for a quota screen

From `i18n/locales/zh-CN.ts` and `en-US.ts` [high for the strings]:

| Id | zh-CN | en-US |
|---|---|---|
| `sidebar.usage.plan.title` | 剩余额度 | Usage remaining |
| `settings.usage.quotaTitle` | 剩余额度 | Quota remaining |
| `sidebar.usage.plan.fiveHour` / `settings.usage.entitlementFiveHourUsage` | 5 小时 / 5 小时剩余 | 5 hours / 5-hour remaining |
| `sidebar.usage.plan.weekly` / `settings.usage.entitlementWeeklyUsage` | 每周 / 每周剩余 | Weekly / Weekly remaining |
| `sidebar.usage.plan.toolCalls` / `settings.usage.entitlementMonthlyMcpUsage` | 工具调用 | Tool calls |
| `sidebar.usage.plan.zcodeMcp` | ZCode MCP | ZCode MCP |
| `sidebar.usage.plan.zcodeMcpDescription` | ZCode 预置插件 MCP 每日合计额度 | Daily aggregate quota for ZCode built-in plugin MCPs |
| `settings.usage.lastRefreshTime` | 最近刷新时间：{time} | Last refreshed: {time} |
| `sidebar.usage.plan.loading` | 同步中... | Syncing... |
| `settings.usage.loadingTitle` | 正在统计中 | Computing usage |
| `sidebar.usage.plan.refreshing` | 正在更新额度 | Updating quota |
| `sidebar.usage.plan.updated` | 额度已更新 | Quota updated |
| `sidebar.usage.plan.updateFailed` | 可能网络原因，更新失败 | Possible network issue |
| `sidebar.usage.plan.refresh` | 刷新额度 | Refresh quota |
| `settings.usage.refresh` | 刷新 | Refresh |
| `sidebar.usage.plan.noPlan` | 暂无有效编程套餐 | No active Coding Plan |
| `sidebar.usage.plan.noLimits` | 暂无可展示的额度明细。 | Quota details unavailable. |
| `sidebar.usage.plan.unavailable` | 暂无可展示的权益数据。 | No available entitlement data yet. |
| `sidebar.usage.plan.loginRequired` | 登录后查看剩余额度。 | Login to view plan usage. |
| `settings.usage.emptyTitle` | 还没有可展示的数据 | No usage data yet |
| `settings.usage.emptyDescription` | 当前区间暂无可展示的用量数据。 | The selected range has no usage data yet. |
| `settings.usage.activityTitle` | 活跃度 | Activity |
| `settings.usage.trendsTitle` | 用量趋势 | Usage trends |
| `settings.usage.healthTitle` | 系统健康度 | System health |
| `settings.usage.healthRange.7d` | 近 7 日 | Last 7 days |
| `settings.usage.codingPlanRange.7d` / `.30d` | 近 7 日 / 近 30 日 | 7 days / 30 days |
| `settings.usage.codingPlanMetric.credits` / `.usage` | 积分消耗 / 用量消耗 | Credits / Usage |
| `settings.usage.codingPlanSubject.model` / `.tool` | 模型 / 工具 | Models / Tools |
| `settings.usage.codingPlanLegendTotal` | 消耗总量 | Total |
| `settings.usage.creditUnit` / `tokenUnit` | 积分 / tokens | credits / tokens |
| `settings.usage.lifetimeTotalTokens` | 累计 Token 数 | Total tokens |
| `settings.usage.lifetimePeakTokens` | 峰值 Token 数 | Peak tokens |
| `settings.usage.currentStreak` / `longestStreak` | 当前连续天数 / 最长连续天数 | Current streak / Longest streak |
| `settings.usage.duration.day` | 天 | d |
| `codingPlan.quotaReset.opportunity` | {count} 次重置额度 | {count} reset available |
| `codingPlan.quotaReset.expiresIn` | 剩余 {time} | Expires in {time} |
| `codingPlan.quotaReset.dialog.title` | 可重置额度 | Resettable quota |
| `codingPlan.quotaReset.dialog.fiveHour` / `week` | 5 小时额度重置 / 周额度重置 | 5-hour quota reset / Weekly quota reset |
| `codingPlan.quotaReset.dialog.expiresIn` | {time}后过期 | Expires in {time} |
| `codingPlan.quotaReset.confirmTitle` / `Week` | 重置 5 小时额度？ / 重置本周额度？ | Reset your 5-hour quota? / Reset this week's quota? |
| `codingPlan.quotaReset.dialog.confirmHint` | 会用掉 1 次重置机会（{date}到期），重置后无法撤销。 | This uses 1 reset (expires {date}) and can't be undone. |
| `codingPlan.quotaReset.reset` / `completed` | 重置 / 已重置 | Reset / Reset |
| `codingPlan.quotaReset.processing` / `done` | 正在重置 5 小时额度… / 5 小时额度已重置 | Resetting 5-hour quota… / 5-hour quota reset |
| `codingPlan.quotaReset.failed` | 重置失败，请重试 | Reset failed. Please try again. |
| `chat.quota.providerLimited` | 当前账户额度或套餐已达到使用限制。请升级或调整套餐后继续。 | The current account quota or plan limit has been reached. Upgrade or adjust the plan to continue. |
| `chat.quota.action.upgrade` / `renew` | 升级 / 续期 | Upgrade / Renew |

### 7.2 The usage dashboard and its chart panels

Sources: `settings/usage-stats/*` and ZC-DOC-UI `settings-usage-stats.md`.
[high unless marked]

**Library and wrapper.** Recharts (`recharts@^3.8.0`) through the thin
`ChartContainer` of `components/ui/chart.tsx` (2.14). Each chart is
lazy-loaded and wrapped in `UsageChartLoadBoundary`
(`settings/usage-stats/UsageChartLoadBoundary.tsx`); an empty data set renders
`UsageEmptyState` instead of the plot.

**Where the three token families are used**

| Token family | Steps | Used by |
|---|---|---|
| `--color-usage-chart-1` … `-6` | blue, green, purple, red, orange, cyan | quota meters (1, 2, 3, 5); the detail bar chart (`CODING_PLAN_DETAIL_SERIES_COLORS`, up to 6 series, 3 selected at most); the model trend lines and the model pie (`appUsageChartPalette.ts`, more than six models merge into "其他模型 / Other models") |
| `--color-context-breakdown-1` … `-7` | one blue ramp | the composer context breakdown popover only |
| `--color-usage-heatmap-0` … `-4` | 0 %, 18 %, 36 %, 58 %, 82 % of the blue in the surface (light) | `UsageHeatmapCells.tsx` |

**How a chart panel is composed** (Coding Plan detail, the fullest example;
`CodingPlanUsagePanel.tsx` 757–865):

```text
panel                      <div class="rounded-xl bg-surface/70 p-3">
├─ controls                <div class="flex flex-wrap items-center gap-2">   pill tabs + <div class="h-4 w-px bg-border"> + pill tabs
├─ legend and series toggles <div class="mt-3 flex flex-wrap items-center gap-3 text-ui-sm">   (7.4, "legend toggle with value")
└─ chart                   <div class="mt-3"> → <div class="px-3 py-3"> → <ChartContainer class="h-64 w-full">
```

- Bar chart (`CodingPlanUsageBarChart.tsx` 365–397): `<BarChart
  accessibilityLayer margin={{ top: 8, right: 24, left: 24 }}>`;
  `<CartesianGrid vertical={false} strokeDasharray="3 3" />` (horizontal
  dashed rules only); `<XAxis dataKey="label" tickLine={false} axisLine={false}
  tickMargin={8} />` with labels thinned by a rule so they never overlap;
  `<YAxis hide domain={[0, maxValue]} />` (no y axis drawn, the top is the
  largest single value); `<ChartTooltip cursor={false} content={…} />`; bars
  `fill="var(--color-<key>)"`, `maxBarSize={24}`, stacked segments with the
  top one rounded `radius={[4, 4, 0, 0]}`.
- Line chart (`CodingPlanUsageLineChart.tsx` 185–223; health, 7 days): same
  frame and axes; an in-panel legend first: `mb-3 flex flex-wrap items-center
  gap-x-3 gap-y-2` with `role="list"`, items `flex min-w-0 items-center gap-2
  text-ui-sm`, a `size-2 shrink-0 self-center rounded-full` dot in the series
  colour and the name `truncate text-foreground-subtle`; lines
  `strokeWidth={2}`.
- App usage trend (`AppUsageDailyModelTrendChart.tsx` 239–293): a titled
  section `space-y-3 rounded-xl bg-surface p-4` with `h3 text-ui-base
  font-medium text-foreground`, the chart wrapper `px-3 py-3`, a legend whose
  swatches are squares `size-2.5 shrink-0 rounded-sm`, and `ChartContainer
  h-60` (240px).
- Tick labels are 12px (`text-ui-sm` on the container). Their colour is set as
  `fill-muted-foreground`, a token the theme does not define (1.12); I could
  not run the app to see how ticks render in Zai Dark. For a phone UI the
  intended colour is the secondary text token.
- Tooltip, custom content on `ChartTooltipContent`: card `grid min-w-32
  gap-1.5 rounded-lg border border-border/50 bg-background px-2.5 py-1.5
  text-ui-sm/relaxed shadow-xl`; the Coding Plan tooltip is `max-w-96 min-w-72`
  and reads, top to bottom [bar chart 278–352]: the period label in
  `text-foreground-subtle`; a total row `mt-3 flex items-center justify-between
  gap-8` ("消耗总量:" on the left, value `font-mono font-medium tabular-nums`
  and unit `text-foreground-subtle` on the right); a rule `mt-3 border-t
  border-border`; then one row per series: dot `size-2 shrink-0 self-center
  rounded-full`, name `min-w-0 flex-1 truncate text-foreground-subtle`, value
  `font-mono font-medium tabular-nums` in `text-foreground`, unit
  `text-foreground-subtle`. No cursor line or highlight on the plot
  (`cursor={false}`).
- Numbers in tooltips and legends: monospace medium for the figure, sans in
  the secondary colour for the unit ("数字保持等宽字体，单位使用 UI Sans");
  compact localised units (K / M / B, 万 / 亿) with a `tokens` suffix
  [ZC-DOC-UI/settings-usage-stats.md].

**Model share (donut)** (`AppUsageModelUsagePieChart.tsx` 67–127):
`section space-y-3 rounded-xl bg-surface p-4`; `h3 text-ui-base font-medium
text-foreground`; body `grid gap-4 px-3 py-3 md:grid-cols-2`. Left: the plot
`relative mx-auto h-56 w-full max-w-64 self-center md:h-64 md:max-w-72`
(224px tall on a phone, 256px from `md`, never wider than 288px); slices
`fill="var(--color-<key>)"` separated by `stroke="var(--color-surface)"
strokeWidth={2}`; a centre label `text-ui-sm font-semibold text-foreground`
over `text-ui-sm text-foreground-subtle`. Right: `role="list"` of key-value
rows (7.4). A description line for assistive tech names the top model.

**Heatmap** (`UsageHeatmap.tsx` 340–392, `UsageHeatmapCells.tsx`): panel
`rounded-xl bg-surface px-3 py-3`; header `mb-3 flex items-center
justify-between gap-3`: `h3 min-w-0 truncate text-ui-base font-medium
text-foreground` ("Token 活动 / Token activity") and the range pill tabs
(每日 / 每周 / 累计); the grid `grid w-full gap-x-0.5` with 52 equal columns
(`repeat(52, minmax(0, 1fr))`, one per week, the first row of each column
being Sunday), each column `flex min-w-0 flex-col gap-1`; a cell `aspect-square
w-full min-w-0 rounded-[4px] border transition-transform hover:scale-110
hover:border-border-hover`, with a
`border-border` when it has usage and no border when empty; five fill levels
from `--color-usage-heatmap-0` to `-4`; month labels in a second grid `mt-3`
as `min-w-0 truncate text-ui-sm text-foreground-subtle`; hovering a column
highlights it and a tooltip gives the date or week, token count and message or
tool count. It never scrolls sideways.

**App usage tab order** (`AppUsagePanel.tsx` 83–127): `space-y-5` → lifetime
stat strip → heatmap → a range row `flex flex-wrap items-center
justify-between gap-2` (label `text-ui-base font-medium` "时间范围 / Time
range" on the left, the 7-day / 30-day pill tabs on the right) → error notice
→ daily token trend → model share → a refresh row `flex justify-end` with a
`Button className="h-8 rounded-md bg-background"` (`RefreshCcw size-3.5`).

**Stat strip** (both tabs; `AppUsagePanel.tsx` 163–171,
`CodingPlanUsagePanel.tsx` 622–647): one strip, not separate cards:
`flex flex-col overflow-hidden rounded-xl bg-surface sm:flex-row sm:items-center`;
cells `min-w-0 flex-1 px-4 py-3 text-center` with the value `truncate text-ui-lg
font-medium text-foreground` over the label `mt-1 truncate text-ui-base
text-foreground-subtle`; between cells a 28px hairline `hidden h-7 w-px
bg-border sm:block`. The strip stacks below the `sm` breakpoint. App usage
cells: 估算 token, 会话数, 活跃天数, 最常用模型, 最长会话, 连续活跃天数.

**Dense rows of numbers**, summarised from 7.4: key on the left in the
secondary colour, value on the right in the primary colour; figures
`tabular-nums`, monospace where they are data (charts, legends, the composer
meter), sans semibold where they are headline figures (tiles); units never in
monospace; a row of figures sits in `gap-1.5` on one baseline
(`items-baseline`).

### 7.3 The Settings page

Sources: `SettingsPage.tsx` (root of `packages/ui/src`),
`settings/SettingsPageParts.tsx`, `settings/BrowserSettingsSection.tsx` as a
worked example, and ZC-DOC-UI `settings-sidebar-layout.md`,
`settings-header-breadcrumb.md`, `settings-form-layout.md`,
`settings-empty-state.md`, `settings-narrow-layout.md`. [high]

```text
SettingsPage
├─ <aside class="min-w-0">                                   navigation column, bg-sidebar
│  ├─ <div class="h-12 [app-region:drag]">                   48px drag strip (hidden on compact-web)
│  ├─ back button  m-1 w-[calc(100%-0.5rem)] justify-start gap-2 rounded-xl bg-surface px-1.5
│  │                text-remote-foreground-muted hover:bg-surface-hover hover:text-foreground   (ArrowLeft size-4)
│  ├─ search entry   px-3 pb-3 pt-3
│  └─ <nav class="flex-1 overflow-y-auto px-2 pb-3">
│     └─ groups  space-y-4
│        ├─ group heading  px-2.5 pb-1 text-ui-sm font-medium text-remote-foreground-muted
│        └─ items  space-y-1 → SettingsSidebarButton
└─ <section data-settings-content-frame class="flex min-h-0 flex-col">   (+ pr-1 pb-1 / pr-1.5 pb-1.5 on desktop)
   ├─ top inset  h-1 (h-1.5 on Windows)
   └─ <div data-settings-panel-frame class="relative flex flex-col min-h-0 h-full border border-border bg-background rounded-xl">
      ├─ help button (absolute top-0 right-0 h-10 w-10)
      ├─ header row  <div class="flex h-12 shrink-0">  → SettingsHeaderBreadcrumb
      └─ <main class="min-h-0 flex-1 overflow-y-auto [scrollbar-gutter:stable]">
         └─ content  mx-auto w-full max-w-4xl px-4 pb-8 lg:px-8 lg:pb-10   flex flex-col gap-8
            ├─ page head  <div class="flex flex-wrap items-center justify-between gap-3">
            │  ├─ <h2 class="text-ui-settings-title font-semibold tracking-tight text-foreground lg:text-ui-settings-title-lg">
            │  ├─ title badge (optional)  inline-flex h-6 items-center rounded-md border border-border px-2 text-ui-xs font-semibold text-foreground
            │  └─ usage source tabs (Usage only)  flex items-center gap-1.5 → SegmentPill
            └─ sections  <div class="space-y-8">
               └─ section body (typical)  <div class="space-y-5">
                  └─ <section class="space-y-3">
                     ├─ group heading (optional)  <div class="text-ui-base font-medium text-foreground-subtle">
                     └─ SettingsGroupCard  → SettingsRow, SettingsRow, …
```

- Navigation column: `bg-sidebar`; a text column of 264px at `lg` and above,
  an icon rail of 64–68px below it (labels `max-lg:sr-only`, buttons
  `max-lg:mx-auto max-lg:size-10 max-lg:justify-center max-lg:px-0`). Groups:
  Basic (General, Interface, Models, Browser, Computer control, Remote devices,
  Keyboard shortcuts), Agent skills (Personalization, Behaviour and tools,
  Memory, Subagents, Plugins, MCP servers, Skills, Commands, Hooks), Data and
  statistics (Index, Usage stats) [ZC-DOC-UI/settings-sidebar-layout.md].
- Nav item (`SettingsSidebarButton`, `SettingsPage.tsx` 269–308): `flex h-8
  w-full items-center gap-2 rounded-xl px-2.5 text-left transition-colors`;
  active `bg-surface-hover text-foreground`; inactive
  `text-remote-foreground-muted hover:bg-surface-hover hover:text-foreground`;
  icon `size-4 text-foreground`; label `truncate text-ui-base text-foreground`.
  Note the 12px radius on navigation buttons against 6–8px on controls.
- Page head: the title is the only place the two reserved type tokens are used
  (24px / 32px line, 30px / 36px from `lg`), weight 600, `tracking-tight`. An
  optional intro line is `mt-2 max-w-2xl text-ui-base text-foreground-subtle`.
  Usage stats and Models keep the big title and have no breadcrumb; other
  sections hide the title once a breadcrumb of two or more levels exists
  [ZC-DOC-UI/settings-header-breadcrumb.md].
- Breadcrumb (`settings/SettingsHeaderBreadcrumb.tsx`): `ol flex min-w-0
  items-center gap-0 overflow-hidden text-ui-base/relaxed`; separators
  `ChevronRight size-3.5 text-foreground-subtlest`; parents are ghost buttons
  `text-foreground-subtle`; the current level is plain primary text; container
  `px-2.5`.
- Group heading: no larger size, only weight and colour — `text-ui-base
  font-medium text-foreground-subtle`, 12px above its card (`space-y-3`).
  Some pages use `h3 text-ui-lg font-medium text-foreground` or
  `text-ui-xl font-semibold` instead (counts of 4, 4 and 4 among `h3` elements
  under `settings/`), so there is no single section-heading component
  [grep; medium].
- Section = one group card of rows. `SettingsGroupCard` is the `Card` with
  `overflow-hidden rounded-xl border border-border bg-card py-0 shadow-none`
  and `CardContent space-y-0 px-0`; rows inside are `SettingsRow`
  (7.4): `border-t border-border px-4 py-3 first:border-t-0`, label column
  flexible, control column 192px, 16px gap. A worked example is
  `settings/BrowserSettingsSection.tsx` 241–392: page body `space-y-5`,
  sections `space-y-3`, cards with two to four rows, a row `detail` line under
  the control (`text-ui-base text-destructive` for an error,
  `text-foreground-subtle` for a result), and a full-width notice inside a
  section `rounded-lg border border-border bg-surface px-4 py-3 text-ui-base
  text-foreground-subtle`.
- Form pages keep the card boundary but drop the fill: `rounded-xl border
  border-border p-4` with no `bg-card`; field labels `text-ui-base font-medium
  text-foreground-subtle`; controls at `size="lg"`; the shared settings
  textarea is `rounded-lg border border-input-border bg-input px-2 py-2
  text-ui-base shadow-none placeholder:text-foreground-subtlest
  hover:border-input-border-hover focus-visible:border-input-border-focused
  focus-visible:bg-input-focused focus-visible:ring-0`
  (`settings/SettingsFormTextarea.tsx`); action bar `flex flex-col gap-2 pt-1
  sm:flex-row sm:items-center` with the buttons right-aligned (`gap-2
  sm:ml-auto`), cancel `ghost`, save `default`; back button `Button size="lg"
  variant="ghost" className="-ml-2"` with `ArrowLeft size-4`
  [ZC-DOC-UI/settings-form-layout.md; `settings/SettingsFormActions.tsx`;
  `settings/SettingsBackButton.tsx`].
- Resource lists share one contract: container `bg-card`, row hover `bg-hover`,
  border `border-border`; group header `flex flex-wrap items-baseline
  justify-between gap-x-3 gap-y-1 px-1` with title `truncate text-ui-base
  font-medium text-foreground` and count `text-ui-base text-foreground-subtlest`
  [ZC-DOC-UI/settings-list-card-colors.md; `settings/SettingsResourceGroupHeader.tsx`].
- Empty state: `border-dashed border-border`, no fill, list form `rounded-xl
  px-4 py-3`; no decorative icon [ZC-DOC-UI/settings-empty-state.md].
- Spacing summary: 32px between page head and sections and between top-level
  blocks (`gap-8`, `space-y-8`); 20px between sections of one page (`space-y-5`);
  12px from a group heading to its card (`space-y-3`); 12px vertical inside a
  row; 16px horizontal inside cards and rows.
- Phone: there is no Settings page on the phone remote. The only phone rules
  are the `compact-web` corrections in 3.6 (horizontal nav strip; the row's
  fixed 192px control column becomes a wrapping flex).

### 7.4 The primitives these are built from

Exact classes as the code has them; px at the default root size. Section 2 has
the longer form of each. All in `packages/ui/src/components/ui/` unless a path
is given. Colours are tokens; their Zai Light and Zai Dark values are in
section 1.2. [high]

**Card** (`card.tsx`)

| Part | Classes |
|---|---|
| `Card` | `flex flex-col gap-4 overflow-hidden rounded-xl border border-card-border bg-card py-4 text-ui-base/relaxed text-foreground`; `size="sm"` adds `gap-3 py-3` and switches the paddings below to 12px |
| `CardHeader` | `grid auto-rows-min items-start gap-1 rounded-t-xl px-4` (`px-3` on `sm`); with an action slot `grid-cols-[1fr_auto]`; `has-data-[slot=card-description]:grid-rows-[auto_auto]`; a bordered header gets `pb-4` |
| `CardTitle` | `text-ui-base font-medium` |
| `CardDescription` | `text-ui-base/relaxed text-foreground-subtle` |
| `CardAction` | `col-start-2 row-span-2 row-start-1 self-start justify-self-end` |
| `CardContent` | `px-4` (`px-3` on `sm`) |
| `CardFooter` | `flex items-center rounded-b-xl px-4`; a bordered footer gets `pt-4` |

Height follows content. States: none (no hover). Radius 12px, border 1px
`card-border`, fill `card`, no shadow. Variants used by the usage surfaces, all
without the primitive: settings group `overflow-hidden rounded-xl border
border-border bg-card py-0 shadow-none` with `CardContent space-y-0 px-0`
(`settings/SettingsPageParts.tsx` 174; `border-border` instead of
`border-card-border`); plan card `rounded-xl border border-border bg-surface p-4`
(`settings/model-provider-section/StatusCards.tsx` 78); usage panels
`rounded-xl bg-surface p-4`, `rounded-xl bg-surface/70 p-4`, `rounded-xl
bg-surface/70 p-3`, `rounded-xl bg-surface px-3.5 py-3`, all borderless; inset
tiles `rounded-lg bg-surface p-3`; list container `divide-y divide-border
rounded-xl bg-surface px-3` (`ConfirmDialog.tsx` 154).

**Progress** (`progress.tsx`)

| Part | Classes |
|---|---|
| root | `relative flex h-1 w-full items-center overflow-x-hidden rounded-md bg-muted` (undefined token; callers pass a track, e.g. `bg-surface-hover`) |
| indicator | `h-full rounded-full transition-[width]` (150ms); `bg-primary`, or transparent when `segments` are given; indeterminate: `absolute inset-y-0` at 35 % width |

The quota meters do not use it; they are four divs with the classes in 7.1.4
and 2.7. The rule they share: track `h-1.5` or `h-2`, `rounded-full`, a neutral
token; fill `h-full rounded-full`, width = value, `transition-[width]
duration-500 ease-out motion-reduce:transition-none`, a minimum visible width
(`min-w-1.5` or `min-w-2`) when above zero; no border and no shadow on a bar.

**Badge** (`badge.tsx`): base `inline-flex h-5 w-fit shrink-0 items-center
justify-center gap-1 overflow-hidden rounded-full border border-transparent
px-2 py-0.5 text-ui-xs font-medium whitespace-nowrap transition-all`, icons
`size-2.5`; focus `border-ring ring-[3px] ring-ring/50` (undefined tokens);
invalid `border-destructive ring-destructive/20`.

| Variant | Classes |
|---|---|
| `default` | `bg-primary text-primary-foreground` |
| `secondary` | `bg-secondary text-secondary-foreground` (foreground token undefined; pass `text-foreground`) |
| `destructive` | `bg-destructive/10 text-destructive`, dark `bg-destructive/20` |
| `outline` | `border-border bg-input/20 text-foreground`, dark `bg-input/30` |
| `ghost` | transparent, `hover:bg-muted hover:text-muted-foreground` (undefined) |
| `link` | `text-primary underline-offset-4 hover:underline` |

Pills that the usage UI builds by hand instead (all `rounded-full`):

| Use | Classes | Source |
|---|---|---|
| Plan level beside the user name | `min-w-0 max-w-20 shrink truncate rounded-full border border-border bg-surface px-1 py-px text-ui-xs font-medium leading-normal text-foreground-subtle` | `WorkspaceSidebarFooterUsageSummary.tsx` 502 |
| Audience tag | `shrink-0 rounded-full border border-border bg-surface px-2 py-0.5 text-ui-xs font-medium leading-none text-foreground-subtle` | `CodingPlanUsageRemainingPanel.tsx` 318 |
| Attention | `h-5 border-transparent bg-success/14 px-2 text-ui-base font-medium text-success` | `TaskListItem.tsx` 723 |
| Task tag | `h-5 border-transparent bg-warning-surface px-2 text-ui-xs font-medium text-warning-surface-foreground` | `TaskListItem.tsx` 452 |
| Reset available | `inline-flex h-5 shrink-0 items-center overflow-hidden whitespace-nowrap rounded-full bg-interaction-confirmation-surface px-1.5 text-ui-sm font-medium text-interaction-confirmation-foreground` | `CodingPlanQuotaResetOpportunity.tsx` 73 |
| Reset count | `inline-flex h-5 shrink-0 items-center rounded-full bg-interaction-confirmation-surface px-1.5 text-ui-sm text-interaction-confirmation-foreground` | `CodingPlanQuotaResetDialog.tsx` 420 |
| Settings title badge | `inline-flex h-6 items-center rounded-md border border-border px-2 text-ui-xs font-semibold tracking-normal text-foreground` | `SettingsPage.tsx` 1810 |
| SettingsBadge (6px radius, not a pill) | `rounded-md bg-surface px-2.5 py-1 text-ui-base font-medium text-foreground-subtle` | `settings/SettingsPageParts.tsx` 182 |
| Scope badge | primitive `secondary` with `rounded-full border-border bg-surface text-ui-sm`, icon `size-3.5` | `settings/SettingsScopeBadge.tsx` |
| Expiring reminder | `inline-flex h-3.5 items-center rounded-full bg-warning/10 px-1.5 text-ui-xs font-medium tabular-nums text-warning` | `contextQuotaResetOpportunityReminder.tsx` 170 |

**Tabs** (`tabs.tsx`)

| Part | Classes |
|---|---|
| `Tabs` | `group/tabs flex`, `flex-col` when horizontal |
| `TabsList` | `inline-flex w-fit items-center justify-center rounded-lg p-[3px] text-muted-foreground (undefined)`, 32px tall (`group-data-horizontal/tabs:h-8`); `default` adds `bg-muted` (undefined, so no fill); `line`: `gap-1 bg-transparent rounded-none` |
| `TabsTrigger` | `relative inline-flex h-[calc(100%-1px)] flex-1 items-center justify-center gap-1.5 rounded-md border border-transparent px-1.5 py-0.5 text-ui-base font-medium whitespace-nowrap text-foreground/60 transition-all hover:text-foreground`; active `bg-background text-foreground`; line style adds an underline `after:` bar `h-0.5 bg-foreground` at `bottom-[-5px]` |
| `TabsContent` | `flex-1 text-ui-base outline-none` |

How the usage screens style them (class constants in
`settings/usage-stats/usageStatsUiParts.tsx` 8–11):

| Use | List | Trigger |
|---|---|---|
| Usage ranges and metric switches (`SegmentedTabs`) | `flex h-7 rounded-full bg-surface p-0.5` (28px pill track, 2px inset) | `h-6 flex-none justify-center rounded-full border-transparent bg-transparent px-2.5 py-0 text-ui-sm font-medium text-foreground-subtle`; active `bg-background text-foreground` (24px, 12px text) |
| Settings sections (`settings/SettingsSegmentedTabs.tsx`) | `flex h-8 rounded-full bg-surface p-0.5` (32px) | `h-7 flex-none rounded-full border-transparent bg-transparent px-2.5 text-ui-base font-medium text-foreground-subtle`; active `bg-background text-foreground shadow-none` |
| Provider switcher (dormant panel) | `flex min-w-0 items-center rounded-lg bg-surface p-0.5` | `flex size-6 items-center justify-center rounded-md`; active `bg-card text-foreground shadow-sm`; inactive `text-foreground-subtle hover:bg-menu-hover hover:text-foreground` |
| Range or mode switch on forms | `h-8 rounded-lg border border-border bg-background p-1` | active `data-active:bg-secondary data-active:text-foreground` [ZC-DOC-UI/settings-form-layout.md] |
| Usage source tabs (`SegmentPill`, `settings/PluginStoreListView.tsx`) | none; row `flex items-center gap-1.5` | `rounded-full px-3 py-1 text-ui-base font-medium transition-colors`; active `bg-selected text-foreground`; inactive `text-foreground-subtle hover:bg-hover hover:text-foreground` |

**Select** (`select.tsx`)

| Part | Classes |
|---|---|
| trigger base | `flex w-fit items-center justify-between gap-1.5 border whitespace-nowrap transition-colors outline-none disabled:cursor-not-allowed disabled:opacity-50 data-placeholder:text-foreground-subtlest` |
| `variant="input"` (default) | `border-input-border bg-input text-foreground`; hover `border-input-border-hover`; focus `border-input-border-focused bg-input-focused ring-0` |
| `default` | `bg-primary text-primary-foreground hover:bg-primary/80` |
| `outline` | `border-border bg-transparent text-foreground hover:bg-input/50`; expanded `bg-selected` |
| `secondary` | `bg-secondary text-foreground hover:bg-secondary/80` |
| `ghost` | `bg-transparent text-foreground hover:bg-hover` |
| `destructive` | `bg-destructive text-destructive-foreground hover:bg-destructive/90` |
| sizes | `xs` `h-5 rounded-sm pl-2 pr-1`; `sm` `h-6 rounded-md`; `default` `h-7 rounded-md pl-2 pr-1 text-ui-base/relaxed`; `lg` `h-8 rounded-lg pl-3 pr-2 text-ui-base` |
| chevron | `ChevronDownIcon size-3.5 text-foreground-subtle` |
| `SelectContent` | `relative z-[60] min-w-32 overflow-y-auto rounded-lg border border-popover-border bg-menu p-1 text-foreground shadow-md duration-100`, opens `fade-in-0 zoom-in-95` plus a 0.5rem slide |
| `SelectItem` | `relative flex min-h-7 w-full cursor-default items-center gap-2 rounded-md px-2 py-1 text-ui-base/relaxed text-foreground`; highlighted `bg-menu-hover text-foreground`; disabled `text-foreground-subtlest`; selected = `CheckIcon size-4 text-foreground-subtle` at the right |
| `SelectLabel` | `px-2 py-1.5 text-ui-base text-foreground-subtlest` |
| `SelectSeparator` | `my-1 h-px bg-border` |

**Switch** (`switch.tsx`): root `rounded-full p-px transition-all`,
`default` 32×18px, `sm` 28×16px; checked `bg-primary`, unchecked
`bg-primary/30`; thumb `block rounded-full bg-primary-foreground
transition-transform`, 16px / 14px, travels `calc(100% - 2px)`; focus `ring-2
ring-input-border-focused/30`; invalid `ring-2 ring-destructive/20`; disabled
`opacity-50`; hit area `after:-inset-x-3 after:-inset-y-2`; no hover state.

**Tooltip** (`tooltip.tsx` and `ControlHintTooltip.tsx` at the package root)

| Part | Classes |
|---|---|
| `TooltipContent` | `z-50 inline-flex w-fit max-w-xs items-center gap-1.5 rounded-lg border border-border bg-tooltip px-3 py-1.5 text-ui-sm text-tooltip-foreground`, fade and zoom from 95 %, `sideOffset = 0`, no shadow, `z-50` |
| `TooltipProvider` | `delayDuration = 0`; the sidebar variant waits 300ms (`delayDuration={300} alwaysDelay disableHoverableContent`) |
| `ControlHintTooltip` defaults | `side="top" align="center" sideOffset={2}` |
| its content, no description | primitive plus `max-w-[min(28rem,calc(100vw-1rem))] items-center gap-2 px-2.5 py-1 text-left`; title `text-ui-sm font-medium whitespace-pre-line break-words text-tooltip-foreground` |
| its content, with description | `max-w-72 flex-col items-start gap-1.5 px-3 py-2 text-left`; title row `flex w-full items-start justify-between gap-3`, title `text-ui-sm font-medium leading-4`; description `max-w-64 text-ui-sm/relaxed text-tooltip-foreground/80` |
| key cap (`ControlShortcutBadge.tsx`) | `rounded-md h-4 inline-flex items-center bg-tooltip-tag px-1.5 text-ui-xs font-medium text-tooltip-tag-foreground`, monospace off Apple platforms |

Type: titles `text-ui-sm`, shortcuts `text-ui-xs` (ZC-DS 6.6).

**Separator** (`separator.tsx`): `shrink-0 bg-border`; horizontal `h-px w-full`,
vertical `w-px self-stretch`. Menu separators: `-mx-1 my-1 h-px bg-border`. The
usage UI uses bare divs: `h-7 w-px bg-border` (between stat cells), `h-4 w-px
bg-border` (between switches), `my-4 border-t border-border` (plan card),
`border-t border-border` (composer panel, MCP row).

**Collapsible** (`collapsible.tsx`): content `overflow-hidden`, opening
`animate-collapsible-down`, closing `animate-collapsible-up` with
`[animation-fill-mode:forwards]`, `duration-300 ease-in-out`; the inner block
fades in or out at the same time; CSS transitions are disabled on it
(`transition-none`) so only the keyframe animations run. Project rows in the
sidebar fold with it (300ms) [ZC `project-sidebar/CONTRACT.md`].

**Table**: no primitive in `components/ui`. Two exist elsewhere:

| Where | Classes |
|---|---|
| Markdown table in the chat (`components/ai-elements/markdown-table.tsx` 1229–1470) | frame `relative w-full overflow-hidden rounded-xl border border-border`; `table` `w-max min-w-full border-separate border-spacing-0 text-ui-base`; `th` `border-border border-b px-3 py-2 text-left font-normal text-foreground-subtlest min-w-16 max-w-md`; `td` `border-border border-b px-3 py-2 text-foreground align-top min-w-16 max-w-md`; row `transition-colors last:[&>td]:border-b-0 hover:bg-hover/20` |
| Gen UI kit (5.3) | `.table` cells `padding-block: 10px; padding-inline: 0 24px; border-bottom: 1px solid var(--border)`, head weight 600, `.table-sm` 6px |

So a ZCode table is a 12px-radius bordered frame, hairline row rules only,
12px side and 8px top padding per cell, the header in tertiary text at regular
weight.

**Dense rows and key-value rows** (no shared primitive; five patterns)

| Pattern | Classes | Source |
|---|---|---|
| Settings row: label, description, trailing control | row `border-t border-border px-4 py-3 first:border-t-0`; grid `grid items-center gap-4 grid-cols-[minmax(0,1fr)_192px]` (`wide`: `grid-cols-1 sm:grid-cols-[minmax(0,1fr)_280px]`); label `text-ui-base font-medium text-foreground`; description `mt-1 text-ui-base leading-6 text-foreground-subtle`; control cell `flex w-full flex-nowrap items-center justify-end gap-2`; detail `mt-3`; search highlight `bg-accent ring-1 ring-inset ring-input-border-focused` | `settings/SettingsPageParts.tsx` 110–170 |
| Usage stat tile | `min-w-0 rounded-xl bg-surface px-3.5 py-3`; label row `flex min-w-0 items-center gap-2 text-ui-base text-foreground-subtle` with `Icon size-3.5`; value `mt-2 truncate font-semibold text-foreground` at `text-ui-base`, `text-ui-lg`, `text-lg` or `text-3xl`; helper inline on the baseline or below at `mt-0.5`, `text-ui-base text-foreground-subtle` | `usageStatsUiParts.tsx` 94–149 |
| Legend toggle with value | `flex min-w-0 items-center gap-2 rounded-md px-2 py-1 text-ui-sm`, `aria-pressed`; 16px box `flex size-4 items-center justify-center rounded border` (off: `bg-input border-border text-transparent`; on: filled with the series colour, `text-primary-foreground`, `Check size-3`); name `truncate text-foreground-subtle` + `:`; value `font-mono font-medium` in `text-foreground`; unit `text-foreground-subtle` | `CodingPlanUsagePanel.tsx` 780–835 |
| Key-value list row (pie detail) | `grid grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-x-2 gap-y-1 border-b border-border/70 py-2 last:border-b-0`; swatch `size-2.5 rounded-sm`; key `min-w-0 truncate font-mono text-ui-sm text-foreground`; value `font-mono text-ui-sm text-foreground-subtle tabular-nums`; second line `col-start-2 text-ui-sm text-foreground-subtle` | `AppUsageModelUsagePieChart.tsx` 113–126 |
| Compact quota row (dormant) | `grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 py-1.5`; label `text-ui-sm text-foreground`; value `font-medium text-foreground`; reset `text-foreground-subtle`; group `max-w-36` | `CodingPlanUsageRemainingPanel.tsx` 72–80 |

Rule for numbers across all of them: figures that must line up are
`tabular-nums`; values in charts and legends are `font-mono font-medium`; units
stay in the sans face and the secondary colour ("数字保持等宽字体，单位使用 UI
Sans", ZC-DOC-UI/settings-usage-stats.md); a key sits on the left in the
secondary colour and its value on the right in the primary colour.

**Two more that the usage page needs**

- Empty state (`usageStatsUiParts.tsx` 151–163): `rounded-xl border
  border-dashed border-border px-4 py-10 text-center`; title `text-ui-base
  font-medium text-foreground`; description `mt-2 text-ui-base
  text-foreground-subtle`. Dashed border, no fill, no icon
  [ZC-DOC-UI/settings-empty-state.md].
- Error notice (`usage-stats/UsageStatsErrorNotice.tsx` 18–56): inline, no
  container: `flex w-fit min-w-0 items-center gap-1.5 text-ui-base`; icon
  `size-3`: `text-warning` for a business or credential problem,
  `text-destructive` for a hard failure; text `truncate` in `text-warning`,
  `text-foreground` or `text-destructive`; optional `Button size="sm"
  variant="outline" className="h-7 shrink-0 rounded-md bg-background"`.

### 7.5 The shell: sidebar, header, composer, side pane

Sources: `app-shell/WorkspaceShellLayout.tsx`, `project-sidebar/index.tsx`,
`project-sidebar/ProjectSidebarNavigation.tsx`, `TaskListItem.tsx`,
`WorkspaceHeader.tsx`, `prompt-editor/ChatPromptEditor.tsx`,
`v4/ConversationComposer.tsx`, `v4/ConversationStatusPanel.tsx`,
`app-shell/AnimatedSidePanePanel.tsx`, `WebRemoteControlMobileShell.tsx`, and
ZC-DOC-UI `workspace-layout.md`, `workspace-sidebar-navigation.md`,
`workspace-header-structure.md`, `workspace-sidebar-footer.md`,
`design/workspace-independent-panels.md`. [high] The picture of the whole
frame is in 3.5.

**Sidebar** (264px wide by default: 256px of content plus 8px of safety margin;
at most 50 % of the window)

```text
panel wrapper   w-[var(--workspace-sidebar-panel-width)] max-w-[50%] flex-none overflow-hidden
                transition-[width,opacity] duration-200 ease-out        (200ms width animation on toggle)
└─ <aside class="flex h-full min-h-0 flex-col overflow-hidden">
   ├─ drag strip        h-12 shrink-0 [app-region:drag]                 (hidden on the phone remote)
   ├─ scroll region     relative min-h-0 flex-1 overflow-clip
   │  └─ panel          absolute inset-0 flex min-h-0 flex-col  [data-project-sidebar-panel="navigation"]
   │     ├─ ProjectSidebarNavigation   flex flex-col gap-1 px-2 py-3
   │     │  ├─ NewTaskButtonGroup
   │     │  └─ nav rows: Button variant="ghost" size="lg"  w-full justify-start gap-2  + icon size-4
   │     │     active: bg-selected text-foreground  (aria-pressed)
   │     │     (Automations, Plugin store, extension rows; hidden on the phone remote)
   │     └─ task list region   flex min-h-0 flex-1 flex-col border-t border-border/50 pt-3
   │        ├─ ProjectSidebarListHeader   ("Task list" title + view switcher)
   │        └─ list  flex min-h-0 flex-1 flex-col  (scrolls vertically only)
   │           ├─ group heading   text-ui-base font-medium text-foreground-subtlest   (Pinned / Projects / Tasks)
   │           ├─ project row     h-8 px-2.5 gap-2, 32px + 8px spacing, icon size-3.5
   │           └─ task row        group flex cursor-pointer gap-2 rounded-lg pl-2.5 pr-1 py-1, 32px
   │              active bg-selected; hover bg-surface-hover; no dividers between rows
   └─ footer (account)   avatar + name, pl-4 pr-3; settings menu with language, theme, login
```

- Rows show five tasks, then "显示更多 / show more" adds five at a time
  [ZC-DOC-UI/workspace-sidebar-navigation.md].
- A task row's parts (2.13): a 16px leading slot (error dot 6px
  `bg-destructive`, unread dot 7px `bg-icon-blue`, or a 14px spinner), the
  title `text-ui-base text-foreground` fading at the right edge, a status
  badge, and a 24px metadata line `text-ui-base text-foreground-subtle`.
- Surface: `--color-sidebar` (`#f0f0f0` light, `#161616` dark); on the phone
  remote at `max-md` the panel becomes a top band:
  `max-md:!h-[var(--web-remote-navigation-height)] max-md:!w-full
  max-md:!flex-none max-md:border-b max-md:border-border max-md:bg-sidebar`,
  with the body stacked below it (`max-md:flex-col`), because "264px 侧栏 +
  320px 内容区会直接超过视口宽度" (a 264px sidebar plus the content would
  overflow a phone) [`WorkspaceShellLayout.tsx` 2667–2691].

**Workspace header** (inside the conversation frame, 48px)

```text
<header class="@container/workspace-header relative flex w-full shrink-0 h-12 border-b border-border/50">   (draft: border-transparent)
└─ <div class="flex h-12 flex-1 min-w-0 items-center justify-between gap-2 overflow-hidden p-2 [app-region:drag]">
   ├─ title section (left)
   │  ├─ workspace icon button (ghost; Folder or Cloud)
   │  ├─ task title          primary line, text-foreground
   │  └─ project path        min-w-0 break-words text-ui-sm font-normal text-foreground-subtle
   └─ action section (right): icon-only buttons with 2px between them
      editor (split), terminal toggle, side pane toggle, help, window controls
```

Left is identity (task, then project as the secondary line); right is
icon-only switches. A new draft shows no full header; on the phone remote the
header keeps only the back arrow, a title and a theme menu (below)
[ZC-DOC-UI/workspace-header-structure.md].

**Composer** (bottom of the conversation column, inside the scroll port)

```text
region        chat-composer-region z-20 w-full shrink-0 @container/composer, inside a dock px-2 that is sticky bottom-0
└─ shell [data-composer-layout]   relative flex flex-col gap-3 overflow-hidden rounded-2xl
                                  border-[0.5px] border-input-border bg-input p-3
                                  shadow-(--shadow-composer-soft) transition-colors
                                  hover:border-input-border-hover
                                  focus-within:!border-input-border-focused focus-within:bg-input-focused
   (32px squircle radius where corner-shape is supported)
   ├─ attachments and context chips (above the text)
   ├─ editor (the prompt text)
   └─ toolbar   group/toolbar flex items-end gap-3
      ├─ leading   flex min-w-0 flex-1 items-center → flex shrink-0 items-center gap-1   ("+", mode switch)
      └─ trailing  ml-auto flex shrink-0 items-center justify-end gap-1.5
                   (context ring 14px, model select, effort, send)
```

- Fill `--color-input`, a hairline border that strengthens on hover and focus,
  12px padding, 12px between its rows. In the screenshot (section 4) it is the
  lightest large shape on the page.
- Send button (`v4/ConversationComposer.tsx` 2765–2778): `Button size="icon-md"`
  with `cursor-pointer gap-1 rounded-full bg-brand text-ui-base
  text-foreground-inverse hover:bg-brand/80`, icon `ArrowUpIcon size-4`: a
  28px circle, brand fill (black in Zai Light, white in Zai Dark), disabled
  when nothing can be sent. Stop: `variant="secondary" size="icon-md"
  className="rounded-full"` with a filled square icon.
- Status capsule row above the composer
  (`v4/ConversationStatusPanel.tsx` 253): `grid h-8 min-w-min max-w-64 gap-1.5
  rounded-full border-[0.5px] border-input-border bg-input backdrop-blur-md
  pl-2 pr-2.5 text-ui-base shadow-(--shadow-composer-soft)`.
- Context panel (7.1.1) opens above the ring as a 320px hover card.

**Side pane** (right column; optional)

```text
frame         h-full overflow-hidden bg-background  + platform radius  + border-[0.5px] shadow-xs   [data-workspace-side-frame]
├─ tab bar    header with 8px side padding; tabs gap-1; ghost tabs
│             default: same fill as the header; hover bg-hover; selected bg-selected; no outline border
│             close button only when the tab is selected, hovered or focused; overflow fades (no ellipsis)
└─ content    preview, browser, file viewer, plugin page …
```

Separated from the conversation frame by a 3px transparent gap that doubles as
the drag handle; the conversation frame and the terminal frame (below the
conversation) use 4px gaps. Dividers inside headers are `border-border/50`
[ZC-DOC-UI/design/workspace-independent-panels.md 33–52].

**Phone shell** (`WebRemoteControlMobileShell.tsx` 161–243): one column
`relative flex h-full min-h-0 min-w-0 flex-col bg-background` with two pages.
`home` is the sidebar list full-screen. `chat` is, top to bottom: a 44px bar
`flex h-11 shrink-0 items-center gap-2 border-b border-border bg-header px-2`
holding a 24px ghost back button (`ArrowLeft size-4`), the title
`min-w-0 flex-1 truncate text-ui-base font-medium`, and a theme menu; then the
device header; then the chat surface (header, messages, composer). The side
pane becomes a drawer over the right edge: `absolute top-0 right-0 h-full
w-[min(88vw,28rem)] max-w-full border-l border-border bg-background shadow-2xl`,
sliding in at 200ms `ease-out` under a scrim `bg-background/60
backdrop-blur-[1px]`. Floating notices are pills: `rounded-lg border
border-border bg-toast px-3 py-2 text-ui-base text-foreground shadow-lg`.
The bottom sheet (2.9) serves second-level choices.

**What a phone screen can take from the shell**: the 44px top bar with a
ghost back arrow, a 14px medium title and one trailing action; page background
`background`, bars `header` with a `border-b border-border`; a single column
of 32px `rounded-lg` rows without dividers, active row `bg-selected`; cards as
12px-radius `surface` tiles; the composer as the one large rounded shape with
a hairline border; overlays as dialogs with a 60 % black scrim and a 4px blur,
or as the bottom sheet.

### 7.6 Pictures of the usage views and the Settings page

There are none in the repository. The twelve interface screenshots are listed
in section 4; none shows Usage stats, the plan card, the context panel, the
reset dialog or the Settings page, and none shows Zai Light. I could not run
the application, so every layout in section 7 is read from class strings, not
from a rendering. The E2E suites store their screenshots outside the tree
(`packages/desktop/.e2e-artifacts/`, named in ZC-DOC-UI notes such as
`settings-sidebar-layout.md`), so they are not available from the clone
[tree search; high]. The closest official renderings are the docs screenshots
recorded in the sibling note under keys SHOT1 to SHOT3 (section 4), which I
did not fetch again.

## Vocabulary check against GLOSSARY.md

One conflict to decide, and two notes.

- **Reset Card.** The glossary names the granted benefit a Reset Card. ZCode's
  interface never says "card": it says "{count} 次重置额度 / {count} reset
  available", titles the dialog "可重置额度 / Resettable quota", and calls the
  rows "5 小时额度重置 / 5-hour quota reset" and "周额度重置 / Weekly quota
  reset" (7.1.5). _Contradicts GLOSSARY.md (Reset Card), but it is the official
  wording of the product whose style is being copied._ A screen that reuses
  ZCode's strings will not contain the glossary's term; a screen that keeps
  the glossary's term will differ from ZCode's wording. The owner should pick
  one; I have used "Reset Card" for the concept and quoted ZCode's strings as
  strings.
- **Usage Credit and "quota".** In this report "quota" is ZCode's own word for
  a limit and its remaining share ("Quota remaining", the `quota/limit`
  endpoint, `UsageQuotaLimit`), never the unit. The unit is the Usage Credit,
  which ZCode writes 积分 / credits (the `credits` switch on the trend chart).
- **Five-Hour Window, Weekly Cycle, Peak Hours.** ZCode's labels are "5 小时 /
  5 hours" and "每周 / Weekly" on meters, "5 小时剩余 / 5-hour remaining" on
  tiles, "周额度重置 / Weekly quota reset" on the reset row; these match the
  glossary's periods. ZCode has no label or surface for Peak Hours (7.1.9), so
  nothing there confirms or contradicts the glossary.

## Facts a UI can rely on

Merged state on 2026-11-28. Source keys are resolved in "Source keys".

| Fact | Value | Source |
|---|---|---|
| Where the tokens are | CSS custom properties in `packages/ui/src/styles.css`, in Tailwind v4 `@theme` blocks: `:root`, `.dark` (fallbacks), `.theme-zai-light`, `.theme-zai-dark` (shipped) | ZC-CSS [high] |
| Themes a user can pick | System, Light (Zai Light), Dark (Zai Dark); default with nothing stored is Zai Dark; classes `dark` + `theme-zai-*` on `<html>` | ZC-DS 6.3, ZC-THEME [high] |
| Brand is monochrome | `--color-brand` and `--color-primary` `#000000` light / `#ffffff` dark; no accent fill for large surfaces | ZC-CSS 643, 722, 808, 887 [high] |
| Page and surfaces | background `#f8f8f8` / `#161616`; card, popover, input `#ffffff` / `#2b2b2b`; sidebar `#f0f0f0` / `#161616`; header and panel `#ffffff` / `#202020` | ZC-CSS [high] |
| Text | `--color-foreground` ≈ `#171717` / `#f5f5f5`; secondary 70 % / 60 % of it; tertiary 40 % / 30 % | ZC-CSS [high for the rule; medium for the hex] |
| Border and states | `--color-border` `rgba(13,13,13,0.1)` / `rgba(255,255,255,0.1)`; hover and selected 5 % / 5–10 % neutral | ZC-CSS [high] |
| Status colours | success `#1e8a3e` / `#46bf72`; warning `#e07b00` / `#ff8a30`; destructive `#e03131` / `#ff5c5c`; each with a `-foreground` and a translucent `-surface` pair | ZC-CSS [high] |
| Focus | no accent ring colour: `--color-input-border-focused` = `--color-border-hover` (15 % neutral); inputs focus by border only, controls ring it at 30 % | ZC-CSS 676, 841; ZC-C/input.tsx, switch.tsx [high] |
| Contrast to respect | tertiary text ≈ 2.5:1 light and 2.2:1 dark; white on warning `#e07b00` 3.0:1; `*-surface` pairs 4.9:1 and above | my arithmetic over ZC-CSS [medium] |
| Type scale | one variable `--ui-font-size` (default 14px, range 12–20px): `text-ui-xl` 18, `-lg` 16, `-base` 14, `-caption` 13, `-sm` 12, `-xs` 10, `-2xs` 9 (graph furniture only); weights mostly 400 and 500 | ZC-CSS 261–277; ZC-FONTSIZE; ZC-DS 6.6 [high] |
| Fonts | system sans (`ui-sans-serif, system-ui, …`); monospace for identifiers, hashes and data figures | ZC-CSS 174–186, 255–259; TW [high] |
| Line height | 1.5 inherited; `/relaxed` 1.625 on buttons and inputs | TW; ZC-C [high] |
| Spacing and radius | 4px unit; radii 4 / 6 / 8 / 12 / 16px; controls 6px, menus 8px, cards and frames 12px, dialogs, composer, toast and bottom sheet 16px; `rounded-full` only for pills and circles | TW; ZC-DS 6.7–6.8; ZC-C [high] |
| Shadows | none at rest; `shadow-xs` on frames; `shadow-md` overlays; `shadow-lg` toast; `shadow-2xl` confirm dialog, bottom sheet, drawer; layering by fill and 10 % border | ZC-C; ZC-DS 6.11 [high] |
| Motion | colour and opacity 150ms `cubic-bezier(0.4, 0, 0.2, 1)`; overlays fade and zoom from 95 % in 100–150ms; bars 500ms `ease-out`; every animation has a reduced-motion branch | TW; TWA; ZC-CSS [high] |
| Button | `default` `h-7` 28px `rounded-md` `px-2` `text-ui-base/relaxed`; variants default, outline, secondary, ghost, destructive, warning, link; sizes xs 20, sm 24, default 28, lg 32, icon 20–32; disabled 50 %; no pressed state; focus ring only on destructive and warning | ZC-C/button.tsx [high] |
| Touch targets | the only stated rule is the Gen UI kit: 44×44px on coarse pointers, 16px minimum for editable fields; the confirm dialog uses `min-h-11` buttons below `sm` | ZC-GENUI visualize.css 1212–1305; ZC ConfirmDialog.tsx [high] |
| Input, Select, Switch, Checkbox | input `h-7 rounded-md px-2`, focus by border; select same sizes with a 14px chevron and an 8px-radius menu panel; switch 32×18 (28×16) pill, thumb 16 (14); checkbox 16px `rounded-sm` | ZC-C [high] |
| Quota meter (ZCode's own) | label → large semibold percentage with a small reset time on the same baseline → thin pill bar, width = remaining share, colours `--color-usage-chart-1/2/3/5` (blue, green, purple, orange); three sizes (7.1.4) | ZC CodingPlanContextUsage.tsx, CodingPlanUsagePanel.tsx, StatusCards.tsx [high] |
| Quota page order | quota tiles, activity strip, trends; tiles `rounded-xl bg-surface/70 p-4`, no border; group all-vertical or all-horizontal | ZC CodingPlanUsagePanel.tsx [high] |
| Quota number | remaining = `100 − percentage`; `--` when unknown; no decimal at 10 % and above, one below | ZC lib/codingPlanQuotaPresentation.ts [high] |
| Reset time formats | five-hour: clock time if today; other limits: short month and day; Usage page: full date and time | same file [high] |
| Reset entry | green pill `bg-interaction-confirmation-surface` with a gift icon and "N 次重置额度 / N reset available"; dialog with quota tiles, a list of reset rows and a two-step confirm; confirm button `bg-success` | ZC coding-plan-quota-reset/* [high] |
| Exhaustion | neutral banner `rounded-xl bg-surface border-[0.5px] border-border`, 16px icon, medium-weight text, secondary buttons | ZC ChatErrorBanner.tsx [high] |
| Peak Hours | no surface and no window stated in ZCode's interface | ZC-I18N [high] |
| Settings row | `border-t border-border px-4 py-3 first:border-t-0`, label 14px medium, description 14px/24px secondary, control right-aligned in a 192px column; section = one `rounded-xl border border-border bg-card` card of rows | ZC settings/SettingsPageParts.tsx [high] |
| Chart panel | Recharts; `rounded-xl bg-surface/70 p-3`; 256px plot; horizontal dashed grid only; no y axis; 2px lines; bars at most 24px wide with 4px top corners; custom tooltip card; monospace figures, sans units | ZC settings/usage-stats/* [high] |
| Numbers in rows | `tabular-nums`; data figures `font-mono font-medium`; headline figures sans semibold; key left in secondary colour, value right in primary | ZC [high] |
| Shell | sidebar 264px of 32px rows without dividers; 48px header inside the conversation frame; composer `rounded-2xl` with a 0.5px border and 12px padding, 28px round send button; side pane 3px from the frame | ZC app-shell, project-sidebar, prompt-editor [high] |
| Phone layout | single column; 44px bar `bg-header border-b border-border` with a 24px ghost back button; side pane is a right drawer `w-[min(88vw,28rem)] shadow-2xl`; bottom sheet `rounded-t-2xl` with a 36×4px handle | ZC WebRemoteControlMobileShell.tsx, bottom-sheet.tsx [high] |
| `compact-web` | narrower than 640px and no desktop platform class; Settings nav becomes a horizontal strip; the settings row's fixed control column becomes a wrapping flex | ZC-CSS 44–55; ZC-DOC docs/settings-narrow-layout.md [high] |
| Desktop-only in ZCode | window controls, resizable panels, docked side pane, hover tooltips, extension slots, interactive plugin pages, the Settings page on the phone remote | ZC-DS 6.3, 6.10, 6.13; ZC-UIP-EN; ZC-DOC-UI [high] |
| Reuse | no published package (`@zcode/ui` is private), no storybook, no Figma link; tokens as CSS variables; plugin pages get the MCP Apps variables mapped in `plugin-ui/domain/pluginUiStyleVariables.ts`; the Gen UI kit `visualize.css` is the one standalone stylesheet; all Apache-2.0 | ZC packages/ui/package.json; tree search [high] |
| Android | ZCode's `packages/android` is a WebView shell with a stock Material 3 theme in slate and blue; it does not carry the Zai themes | ZC packages/android [high] |

## Could not verify

1. **Rendering.** Nothing was built or run. Every component in sections 2 and
   7 is read from class strings; I did not see one pixel of the result. Sizes
   assume a 16px root; real sizes move with the user's browser or desktop zoom
   and with `--ui-font-size` for text.

2. **Classes that name undefined tokens.** `--color-ring`, `--color-muted`,
   `--color-muted-foreground` and `--color-secondary-foreground` are not
   defined in ZCode's stylesheet, Tailwind's theme or the shadcn import
   (1.12). I could not see what the browser draws for `Textarea`, `RadioGroup`,
   `Tabs`, `Badge`, `Progress` and the chart axis where these are used: whether
   the focus ring, the tab track and the progress track are transparent or take
   a fallback colour. In particular the chart tick colour (`fill-muted-foreground`)
   in Zai Dark is unknown.

3. **Focus visibility.** The base `Button` has `outline-none`, no
   `focus-visible` ring on five of seven variants, and the global reset removes
   the browser outline. Whether anything else supplies a visible focus
   indicator for those buttons was not traced.

4. **Pressed states.** `Button` has no `active:` style. I did not survey every
   component for pressed states; the workflow timeline uses `scale(0.985)` on
   its pills, which is feature-scoped.

5. **`docs/design/zcode-tokens.md`.** Named in a code comment
   (`plugin-ui/domain/pluginUiStyleVariables.ts` line 4) as a token document;
   absent from the public tree.

6. **Figma.** `DESIGN.md` refers to Figma roles (`icon/blue`, `icon/purple`)
   and `docs/ui/zai-themes.md` to Figma-style names; no file or link exists in
   the repository.

7. **Light theme in pictures.** All twelve screenshots are Zai Dark. Zai Light
   is known only from token values.

8. **The composer context panel's container.** Only its width (`!w-80`) and
   its content were read; the popover's own padding and border classes in
   `chat-input-toolbar/contextUsage.tsx` (1,103 lines) were not.

9. **The composer itself.** `v4/ConversationComposer.tsx` (3,204 lines) was
   read only around the send and stop buttons; the toolbar's model and effort
   controls are known from a screenshot, not from code.

10. **Exhaustion triggers.** The banner's look and its Coding Plan message were
    read; which business codes map to it was taken from the sibling note (CP6)
    and not re-derived.

11. **Peak Hours.** Confirmed absent from ZCode's interface; the window itself
    is not in this repository.

12. **The dormant compact panel.** `CodingPlanUsageRemainingPanel.tsx` has no
    call site at this commit, so its look is recorded from code that may never
    render.

13. **Upgrade and purchase.** The current surface is an embedded webview of
    the official site; I did not view that site's purchase page, so its plan
    cards, period switch and payment steps are unknown here. The flow document's
    ASCII sketch is from June 2026.

14. **oklch to hex.** The conversions in 1.5 are mine; a browser's own
    conversion and gamut mapping may differ in the last digit.

15. **Dependencies not fetched.** `@tailwindcss/typography`,
    `tailwind-scrollbar-hide` and `radix-ui` were not read; a definition of the
    missing tokens there is unlikely but was not ruled out.

16. **Licence notice.** `NOTICE.md` and `THIRD-PARTY-NOTICES.md` were not read
    beyond the first lines (garbled in the console); what a redistributed phone
    UI must carry under Apache-2.0 was not assessed.

17. **Official docs screenshots.** SHOT1 to SHOT3 of the sibling note were not
    fetched again and are not described here.

18. **Gen UI pictures.** That the six `docs/images/gen-ui/*.png` are rendered
    in Zai Dark is my reading of the images, not a statement in the repository.

19. **Platform frame radii.** Windows 6px, macOS 6px or 12px by version, Linux
    and Web 12px: from a design note, not from the platform function
    `resolveWorkspaceShellWindowChromeClass`, which I did not read.

20. **E2E screenshots.** The desktop suites write screenshots to
    `packages/desktop/.e2e-artifacts/`, which is not in the clone, so no
    rendered Settings, Usage or plan-card view could be checked against section 7.

21. **`motion` library animations.** Eleven files use it; only the duration
    literals were counted, not what they animate.







