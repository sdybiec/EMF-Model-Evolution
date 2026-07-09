# Cambium — brand

<img src="cambium-wordmark.svg" alt="Cambium" width="360">

**Cambium — your EMF models grow; your data keeps up.**

The cambium is the thin living layer of a tree that lays down each new growth ring while every older
ring stays intact. That is the framework: each frozen version is a ring, the migrators are the living
layer that carries persisted data outward to the current ring, and old instances keep loading. The
mark is those growth rings — older rings recede inward, the **living outer ring is the current
version**, and the **bud** on it is the growth point where the next version is added (`freeze-and-bump`).

## Assets

| File | Use |
|---|---|
| [`cambium-mark.svg`](cambium-mark.svg) | logomark (icon), light backgrounds |
| [`cambium-mark-mono.svg`](cambium-mark-mono.svg) | single-ink stamp (weight, not colour, carries hierarchy) |
| [`cambium-favicon.svg`](cambium-favicon.svg) | favicon / small sizes (two rings + bud, reads to 16px) |
| [`cambium-wordmark.svg`](cambium-wordmark.svg) | horizontal lockup (mark + wordmark + tagline), light |
| [`cambium-wordmark-dark.svg`](cambium-wordmark-dark.svg) | horizontal lockup, dark |

## Palette

The one rule that makes it read as *cambium*: **exactly one green — the living layer — against warm
neutral wood.** Never colour the inner rings; their job is to recede.

| Role | Light | Dark |
|---|---|---|
| Living accent (current ring, bud) | `#2E9E7B` | `#46C79A` |
| Old-wood rings (outer → inner) | `#9C907E` → `#B7AD9C` | `#8A7E6C` → `#6E6456` |
| Wordmark text | `#22201D` | `#F2EEE8` |
| Tagline / muted | `#8F8474` | `#A99E8F` |
| Dark background | — | `#1A1815` |

## Typography

"Cambium" is set in a **humanist / flared sans-serif** (Optima-like — organic, faintly calligraphic,
which rhymes with the botanical mark), medium weight, title case, gentle positive tracking. The
tagline is a plain UI sans, semibold, all-caps, wide tracking, in muted taupe.

The SVGs use a system-font stack (`Optima → Gill Sans → Calibri → Segoe UI`) so they render anywhere,
but rendering varies by machine. **For production, set the wordmark in one licensed humanist sans
(Optima, Gill Sans, or a free equivalent such as Work Sans / Fira Sans medium) and convert the letters
to outlines** so it is pixel-identical everywhere.

## Geometry (logomark)

64×64 canvas, centre (32, 32); ring radii **9 / 17 / 25** (even ~8-unit growth spacing); stroke
weights **2.2 / 2.4 / 3.4** (the living ring is heaviest so it dominates); bud at (32, 7) r 3.6, on the
outer ring's top; centre origin dot r ~2.1. Keep clear space ≥ one inner-ring radius around the mark.

## Alternate mark (not yet drawn)

Replace the single bud with a **vertical chain of small nodes** ascending from the centre through each
ring to the accent tip — fusing the tree-rings (growth) with the lineage-graph nodes
(`OK / STUB / GAP / MISSING`). Busier, but a fitting "expert" variant for the Eclipse Lineage view.
