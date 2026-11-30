---
name: repo-visibility
description: Pack repo is public since 2026-11-29; forks (CelesTech, Complicated Bees, Oritech) may be published there
metadata:
  type: project
  modified: 2026-11-29T01:16:02.941Z
---

Ian made cybersicilian/friendsgiving-mc-27 public on 2026-11-29 and decided the forks (CelesTech, Complicated Bees, Oritech) may be public in it. This replaces the older "private forks are never published" rule. mods/oritech/ stays; no history rewrite.

**Why:** Ian's call after a public-repo audit found no secrets (Jev key never committed) and only the Oritech fork source (CC0 upstream) in the repo.
**How to apply:** don't block on fork visibility; still never commit secrets (the Jev key lives in gcloud Secret Manager).

Related: [[pack-manifest]], [[friendsgiving-mc-27]]
