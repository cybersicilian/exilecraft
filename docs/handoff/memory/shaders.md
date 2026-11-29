---
name: shaders
description: Exile Lantern, the pack's own Iris shader pack (Ian: bespoke, no stock pack), PBR format, tiers and the pack key defaults
metadata:
  type: project
  modified: 2026-11-29T05:01:32.182Z
---

- Ian 2026-11-29: shaders must be "bespoke and custom to this, not a pre-determined shader pack, but handcrafted and artisanal"; also "specular, depth, etc. on tiles and blocks where possible". Never ship Complementary/MakeUp/BSL.
- Exile Lantern lives in repo `shaders/` (source `shaders/exile-lantern/shaders/`, `python3 shaders/build.py all` validates with glslangValidator, writes `pack/shaderpacks/ExileLantern.zip`, refreshes pack/index.toml). PR #235 (branch claude/project-thread-ja2kti). Tiers Candle/Lantern(default)/Hearth/Starglass. Fog/grade per worldgen ring by distance from 0,0 (see [[worldgen]]).
- PBR format agreed with the art thread: LabPBR 1.3, `_n`/`_s` beside each texture in the mod's assets, DirectX normals, height in _n alpha (never 0), F0 255 for alloys and coins, emission in _s alpha. Fallback generated from albedo for other mods.
- Keys: Default Options mod (+Balm) ships `pack/config/defaultoptions/keybindings.txt` from `pack/tools/keybinds/keybinds.py` (fails on any clash; re-read defaults.txt when mods change). Shader keys F8 toggle, F7 picker, Ctrl+F8 reload. R spell wheel, V cast, X Exile dodge, J Ledger, Y chisel menu.
- Not yet run in game as of 2026-11-29 (#231); test only when Ian isn't playing. Instance: ~/Documents/Projects/fg27-build/instances/fg27-first-look. When the game is closed, this thread (not the issues thread) backs up and edits its options.txt: Iris keys to F8/F7/Ctrl+F8, key.exile_core.ledger J, adrenaline_dodge X; copy the zip to shaderpacks and set shaderPack in config/iris.properties. DH programs #232, Reach ids #233, keybind verification #234.
