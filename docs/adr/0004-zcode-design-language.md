---
status: accepted
---

# ZCode's design language for every surface

The owner uses ZCode daily and judges the app against it: a tool has one best
design, and his reference is the product he already reads. An earlier design
of mine in Apple's language was a re-skin of the first screens and was
rejected (“二十年前的老安卓程序”, 2026-11-29). We build every surface in ZCode's
design language as its repository defines it (`docs/research/2026-11-27-zcode-design-system.md`):
the near-black and white palette with one accent, the system font at two
weights, surfaces without outlines, the head of a page as a quiet row on the
page colour, and the action a page is about as a button on that page. The
prototype on the branch `prototype/ui` is the reference an implementation is
compared with, screen by screen; it is not shipped.

## Consequences

- Each page takes its layout from that language's real containers, never from
  the first design's; ids and containers are not shared across designs.
- Mounted is a floor: what ZCode shows for usage and quota is the least the
  statistics pages show, and a measure the endpoints return goes on a screen.
- Text survives the largest font size; no numeral is set large and bold.
- The prototype stays outside `main` (ignored there) and is read by branch.
