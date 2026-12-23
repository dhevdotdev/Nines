---
status: accepted
---

# Score displays as a plain percentage, rounded down

**Decision**: Score shows as a whole percentage rounded down, with one decimal from 99% up, and stops at 99.9% (`scoreLabel`). Rounding to the nearest showed 100% to people who had missed days. A moving average only approaches 100, so the display never claims it.

## Background

Nines' name and framing are built on literal SRE "nines" of uptime (99%, 99.9%, 99.99%). But at roughly one loggable event per day, a target in the 99.9%+ range allows effectively zero misses over any realistic window — statistically meaningless at this event rate, unlike a service handling thousands of requests per second. Displaying Score on that literal scale would make the product's own core metric read as either permanently perfect or catastrophically failing, with no meaningful middle.

**What was open**: whether the user-facing Score scale should compress into a more usable range (e.g. 90/95/99/99.5%) while keeping the "nines" *name* and conceptual framing (EWMA decay, error-budget-style misses — see `docs/adr/0002-score-and-streaks-are-derived.md`), or whether the literal uptime-percentage framing needs to be dropped or reworked for the stats/scoring UI specifically.
