Entries moved out of `HANDOFF.md` § Current state to keep the hand-off under its size limit. They were true when written.

2026-12-02: **The Caretaker stands in the Wake Hall** (Ian: "a old, decrepit steampunk robot … that doesn't do much or have much dialogue"; 7cf20674, [#1741](https://github.com/cybersicilian/exilecraft/issues/1741)): `foundry/CaretakerEntity` limps from pod to pod and has four lines; older halls get one on their next start. `Cue.say` takes a speaker's own voice. GameTest `theCaretakerKeepsTheHall` passes; not seen in a client.

2026-12-02: **Buffs on the inventory hang in a parchment tray**, not EMI's frames over the tabs (Ian; a2305e99, [#1745](https://github.com/cybersicilian/exilecraft/issues/1745); [hud-and-inventory.md](docs/handoff/hud-and-inventory.md)); the purse and tabs tidied with it. Compiled and unit-tested; not booted or installed.

2026-12-02: **A stair out of the Wake Hall** (Ian; 40a453c7, [#1739](https://github.com/cybersicilian/exilecraft/issues/1739)): where you can't walk from the door to the land, `foundry/WakeStair` builds a stair to it. New worlds only. Unit tests and GameTest pass; no client look yet.
