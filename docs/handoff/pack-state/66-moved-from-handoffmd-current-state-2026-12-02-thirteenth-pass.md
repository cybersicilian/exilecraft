Entries moved out of `HANDOFF.md` § Current state to keep the hand-off under its size limit. They were true when written.

2026-12-02: **Tooltips in icons** (Ian; 1b5c0a0c, [#1733](https://github.com/cybersicilian/exilecraft/issues/1733)): Tinkers tool modifiers, gun parts, spell components and fuel draw as icons and figures, Alt for words, through Exile Core's `ui/client/IconLine`. My classes compile alone; **the Gradle build fails in another session's uncommitted Look page edits (`Appearance`, `LookKit`)**, so not built whole, not seen.

2026-12-02: **Explosions should no longer black out the screen** (Ian; 9d944437, [#1738](https://github.com/cybersicilian/exilecraft/issues/1738)): Perception's chromatic aberration is off; not seen in a client.

2026-12-02: **Boons, flaws, species and backgrounds on one scale** (Ian: "more unique and interesting … more balanced"; 717ce8c7, [#1644](https://github.com/cybersicilian/exilecraft/issues/1644); [characters.md](docs/characters.md) § Boons and flaws): 29 boons and 20 flaws all act, each background has its own, three new backgrounds. Rules tests and `tools/skills/check_traits.py` pass; exile-core builds; not booted ([#1645](https://github.com/cybersicilian/exilecraft/issues/1645)).
