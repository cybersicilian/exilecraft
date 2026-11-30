---
name: art-pipeline
description: How pack art is made: Codex+PixelLab runs via Composite start_agent in ~/Documents/Projects/fg27-art; rules, gallery, status
metadata:
  type: project
---

- Dispatch path: eng-journal `call_tool start_agent` with harness codex, account codex-df, access edit, cwd `/Users/iancaltabiano/Documents/Projects/fg27-art`. 
- fg27-art (not a git repo) holds STYLE_BRIEF.md, palette.json (shared ramps), tools/check.py (size, binary alpha, palette), quantize.py, preview.py, MANIFEST.md, batches/01..06. Copy also in project files `art/`.
- Related: [[friendsgiving-mc-27]]
- Ian 2026-11-28 art rules: "make it pretty before we do more" (art is top priority); animations, glow, 3D protrusions supported; sky follows lore; skeuomorphic machine UI, NO MENUS (in-world panels); Ledger is a held book.
- Gallery: https://claude.ai/artifact/AeDEpHVCRMw4ndtsvEsoJ7 (source /mnt/project-files/art/gallery/index.html); db `items` {area,title,caption,kind,batch,status,image,pixel,createdAt}; images = artifact assets /_blob/<id>; Ian verdicts in verdict/verdictNote.
- Ian 2026-11-28 20:42: 3D models must be Minecraft style (boxes, Box UV, 1/16 texel, no mixels); machine panels are dynamic (drawn live from machine state via a data-driven panel JSON binding widgets to values).
- 2026-11-28 20:51 Ian: NOT recolors, original iterations in vanilla style (3 per asset, best chosen). 20:45 Ian rejected round one ("style, detail, all of it is shit; doesn't feel good OR Minecraft"; coins must grow in size and ornateness with value). All batches stopped. METHOD_V2.md (fg27-art and project files art/): textures derived from vanilla 1.21.1 textures (vanilla ramps/shading), no image_gen pixels, judged in-game beside vanilla.
- In-game shots: boss thread's harness on the Mac (RCON scene + screencapture). One game window at a time; send pack path + scene commands.
- Harness gotcha: NeoForge mod_resources sits above packs; enable ["vanilla","mod_resources","file/S1-pack","file/S1-shim"] or the mod's placeholder models win. Final fix: the art PR replaces the mod's own item models.
- PixelLab: HTTP MCP `pixellab` on the Mac, async (poll get_*), spends Ian credits. Superseded for drafts by ChatGPT image gen (2026-11-29); see below.
- 2026-11-28 23:07 Ian: "leverage as many parallel jobs as you can; start filling in known content". Domain batches in fg27-art/batches/S4/ (COMMON.md + one per domain), outputs out/S4/<domain>/. Brick B (out/S2b/foundry_bricks_FINAL.png) is the style anchor.
- Alchemy: Ian wanted alchemy art first, as one set; the brewing map became a hand-inked parchment chart, Potion-Craft-like in concept only, all art original. Delivered in PR #155. Details: [[art-pipeline-history]].
- 2026-11-28 23:41 Ian: "don't await my review; these look good" -> I review and ship myself; gallery is for visibility, not a gate. Herbs need crop growth-stage tiles (alchemy_B2).
- Older batch history and queued art needs: [[art-pipeline-history]]
- 2026-11-29 04:20 Ian: PixelLab assets look bad in game; use ChatGPT image gen instead. Codex native tool image_gen.imagegen works on codex-df/codex-tpd (Composite get_provider_capabilities; chatgpt_image_generation tool). Pipeline: batches/G1-gpt-image.md (1024px draft, area-downscale, adaptive 6-12 colours, outline), out/G1/.
- 2026-11-29: start_agent Codex runs end when the model ends its turn (sub-agents or "waiting for jobs" pauses kill them). Every art prompt must start "Read batches/KEEP_GOING.md and obey it". Chart + alchemy art landed in PR #155 (claude/alchemy-art); handoff copy at project-files art/alchemy-handoff/.
- 2026-11-29 04:39 Ian: wants specular and depth on blocks. LabPBR _n/_s maps via batches/P1-pbr-maps.md (out/P1/); format agreed with the shader-pack thread cmsg_01AZSPaERnumVnx9knty95JWPfq8trqzJDTXsu3qELxm5f.
