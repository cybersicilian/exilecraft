# Moved from HANDOFF.md Current state, 1 Dec 2026 (thirty-first pass)

Entries moved out of `HANDOFF.md` § Current state to keep the hand-off under its size limit. They were true when written.

2026-12-01: **Place names from the name engine** ([docs/naming.md](docs/naming.md) § Place names; compiled and unit-tested, not booted; 3d8fe82a). Ian: "more fantasy and unique names that also still feel grounded and practical". Rivers, lands and landmarks draw their words from Exile Core's cultures (`land`, `place`) through `world/places/PeopleWords`; `voices.json` keeps the forms and fallback tables. Saved worlds keep the names they hold. The globe tool's reference simulation reads the same data (515275c2, #1717); the globe page shows an export's own names.
