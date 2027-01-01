# Nightly .9 Release

**2026-12-29 · [Nightly .9](https://github.com/cybersicilian/exilecraft/tree/modpack-v0.1.0-alpha.20261227.9) · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Client `bc98cbc57710` and server `2fb1fccfc65f` live. Seattle runs a new world with separate simulation and map history. Automatic updates remain paused. Tag parent 357e5c966f includes the 12 foundry corrections from 357acffa4. Build inputs and notes live under `pack/release-inputs/20261227.9` on the tag. Signed launcher 1.1.7 build 108 is live and was used for both Standard and Compact. Offline launches checked startup and 173 active labels each. The disposable server passed 27 crafting and tag checks, 12 foundry reads and 213 loaded routes. Multiplayer and visual checks remain under #3798. [Bathhouse tutorial #3836](https://github.com/cybersicilian/exilecraft/issues/3836) lacks an item link.

## Verification Notes

**2026-12-29 · [Launcher 1.1.7 Build 108](https://github.com/cybersicilian/exilecraft/tree/launcher-v1.1.7-b108) · [#3706](https://github.com/cybersicilian/exilecraft/issues/3706)** · Signed update and Nightly .9 history live. Source `18668ab14c`, JAR `3f03662bee07`, ZIP `a2ad1094e15d`. Verified offline 107 → 108, both profile migrations and the installed Mac updater. Keep signing material outside Git.

**2026-12-31 · [Guide #3774](http://exo/office/o-aed73d0a1fc9)** · Private .9 passed 38/38.

**2026-12-29 · [Atlas #3799](https://github.com/cybersicilian/exilecraft/issues/3799)** · New pin and ping radii after .9 are 32/16/8/4/0 blocks. Saved readings persist.

**2026-12-30 · #3709** · .8/.9 traits and lighting off. Private [frame caches](../state-memory.md#frame-caches-and-note-instruments) and [state thresholds](../state-memory.md#block-state-break-even-points). Check reads, frames and RAM via #3750.
