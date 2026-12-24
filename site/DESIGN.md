# Website design system

Written from the shipped code (`assets/site.css`, `src/scene.js`), 2026-12-24. The direction is "the land the photo was taken on": the app's logo ring and dot stand in a landscape of map contour lines.

## Colour (all from the logo)
| Role | Day | Night |
|---|---|---|
| Text `--fg` | `#0c0e10` ink | `#f5f7f8` |
| Second text `--soft` | `#2d3936` | `#b9c6c0` |
| Page `--bg` | `#f7f6f4` off-white | `#08090a` |
| Panel `--panel` | `#ffffff` | `#12181a` |
| Link `--link` | `#17694a` | `#7fdcb2` |
| Button `--btn` / text | `#0c0e10` / white | `#56cb98` / ink |
| Error `--bad` | `#b3261e` | `#ffb4ab` |

Mint `#56cb98` marks: the dot, selected 3D parts and the active step. No other hue. `html[data-tone]` switches CSS and the 3D scene together. A section with `data-night` turns night by itself, unless the visitor chose day or night.

## Type
- Headings and data: Google Sans Code. Text and controls: Poppins 400, 500, 600. The stamp on photos: Roboto Mono, as in the app.
- All fonts are files in `assets/fonts`. Never load one from another server.

## Layout
- One 12-column grid, 1240 px wide, on every page. Heading in columns 1-4, content in 5-12.
- Dense text (tables, forms, questions) sits on `.panel` or `.sheet`, never directly on the land.
- Phones: one column, the photo above the words, the download button on the first screen.

## 3D
- One canvas `.land` for the whole page. A `[data-stage]` box reserves the place of an object: `photo`, `zero`, `blocks`, `files`.
- Each object answers a real control beside it. Do not add an object that shows nothing.
- It draws only when something changes. With reduced motion it does not travel or swing.
- Data saver, 2 GB phones and browsers without WebGL get the still pictures in `assets/scene`.

## Motion
- One large motion: the photo comes apart on scroll and the ring breaks when the photo is edited. Controls: 0.16-0.2 s. Day/night: 0.5 s, at once on touch devices.

## Words
- Plain, short sentences. Every claim must be true for the released version. "No tracking" always names the GitHub and F-Droid versions.
- Never: tamper-proof, legally valid, certified, court-ready, "nothing leaves your phone", "100% offline". No emoji. No invented reviews or figures.
