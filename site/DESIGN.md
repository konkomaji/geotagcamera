# Website design system

Written from the shipped code (`assets/site.css`, `site.js`, `land.js`, `stamp.js`), 2026-12-29. The website uses the app's own system (`Theme.kt`, `Tokens.kt`). Rule from the app: the stamp is the product, everything else gets out of its way.

## Colour (the app's tokens)
| Role | Day | Night |
|---|---|---|
| Page `--bg` / card `--card` / band `--dim` | `#f7f6f4` / `#fff` / `#efede9` | `#121417` / `#1b1e22` / `#0c0e10` |
| Text `--fg` / second text `--mut` | `#16181a` / `#565b61` | `#f5f7f8` / `#a9afb4` |
| Dot `--dot` / verified `--ok` / changed `--bad` | `#2fa878` / `#1b7f57` / `#c93431` | `#56cb98` / `#56cb98` / `#f0716f` |

Green only means "here" or "verified". `.cam` sections (the check, the footer) are dark in both themes, like the camera. Day or night follows the phone until the visitor chooses.

## Type and shape
- Poppins for words, Roboto Mono (StampMono) for what a stamp or a file prints. Fonts are files in `assets/fonts`; never load one from another server.
- 12 columns, 1200 px. Inner pages: heading in columns 1-4, content in 5-12, on a `.sheet`. Main buttons are pills.
- `.vf` puts viewfinder corners around a picture. They close in once, when the picture comes into view.

## The drawing (`land.js`)
- The same drawing as the app's first page. Home: full width. Support and 404: portrait. Footer: only the land and the power line.
- It stops when it is off screen or the tab is hidden, has a pause button on the home page, and is a still picture with reduced motion. Without scripts: `photos/drawing.webp`.
- Loading screen: home page, first visit of a tab session, not with reduced motion. The mark draws itself with real progress. CSS hides it about 1 s after the first paint at the latest.
- Speed: 1.5 device pixels at most; when the picture stands, 30 frames a second, and none while the page scrolls.

## Motion
- 80 ms down, 200 ms back for controls; 320 ms for a stamp; 460 ms for the viewfinder. Curve `cubic-bezier(.23,1,.32,1)`. Nothing bounces. Pages slide in 24 px (view transitions).

## Gallery of screens and changelog
- `.reel`: the middle phone stands in the viewfinder, the others turn away (scroll-driven CSS). It moves by itself every 3.2 s and stops for a mouse, a touch, the keyboard, the stop button and reduced motion. After each move the row is renumbered, so it has no end.
- `.log`: a survey line follows the reader, every version gets its green point. CSS only.
- The next page is fetched when someone reaches for its link.

## Demonstrations (`stamp.js`)
- The stamp builder uses the names of the app's switches. The check makes a real ECDSA P-256 key and signature in the browser. Do not replace it with a fake.

## Pictures
- Screens come from `assets/readme` at build time. Photos: Kolkata only, CC BY 3.0, credit must stay. `python site/tools/shots.py photos` and `og` make the rest.

## Words
- Position: the free GPS map camera that shows if a photo was changed.
- Headlines give a benefit or a fact. Facts, not adjectives. Every picture has a caption or an alt text that says something. Plain, short sentences.
- Every claim must be true for the released version. "No tracking" always names the GitHub and F-Droid versions.
- Never: tamper-proof, legally valid, certified, court-ready, "nothing leaves your phone", "100% offline". No emoji. No invented reviews or figures.
