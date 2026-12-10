# Foundry Keeper shape revision — 2026-12-09

Completed: rebuild to the approved sheet's narrow silhouette, inspect at least
 two painted rounds beside it, preserve the original rig/heat/channel contracts,
and regenerate the two draft JSON files with all checks passing.

1. `keeper_slim_round1_comparison.png`: rods and clear body gaps established;
   pot still too bucket-like; general soot finish blackened the apron top.
2. `keeper_slim_round2_comparison.png`: graduated octagonal pot courses and dark
   foot, rounder helmet outline, pale layered canvas facing.
3. `keeper_slim_final_comparison.png`: connected ladle mounts, pale stitched
   facing, stepped scorched hem; cuffs project 1–1.25 px past the forearms.
   Also inspected `keeper_slim_final_front_comparison.png` (camera pitch
   cancelled with a preview-only pose), and front/side/back elevations.

Final measurements: 317 cubes; mirror-adjusted sheet cost 8267.125; all 43
required hooks unchanged; minimum arm/body gap 4.25 px including collars and
caps (connecting shoulder yoke excluded); 8×10×7 helmet; 12 px pot mouth tapering
to a 9 px foot, y43–54; 1 px tong rods, 1.5/3 px jaw gaps, tips at y9;
front-only apron 1.25 px thick including soot hem; 2.5×3.5×1 ledger, three links.
Only right_forearm, right_nozzle and right_pilot differ from exact mirrors.

The original checks, additional measurable proportion checks and both
`python3 -m json.tool` validations passed. Output: `keeper_slim_checks.txt`.
No Gradle or git commands were run. Nothing was installed into game assets.

Reproduce from boss_drafts (all preview writes stay here):

```sh
PYTHONDONTWRITEBYTECODE=1 python3 foundry_keeper_chatgpt_build.py
PYTHONDONTWRITEBYTECODE=1 python3 ../geo_paint.py foundry_keeper_chatgpt.geo.json foundry_keeper_chatgpt.materials.json _preview/keeper_slim_final.geo.json _preview/keeper_slim_final_skin.png --density 4
PYTHONDONTWRITEBYTECODE=1 python3 ../geo_preview.py _preview/keeper_slim_final.geo.json _preview/keeper_slim_final_skin.png _preview/keeper_slim_final_painted.png --scale 12 --hide crucible_seam
PYTHONDONTWRITEBYTECODE=1 python3 ../geo_preview.py _preview/keeper_slim_final.geo.json _preview/keeper_slim_final_skin.png _preview/keeper_slim_final_elevations.png --scale 10 --yaws 180,90,0 --hide crucible_seam
PYTHONDONTWRITEBYTECODE=1 python3 _preview/keeper_compare.py keeper_slim_final
PYTHONDONTWRITEBYTECODE=1 python3 _preview/keeper_front_compare.py keeper_slim_final
```

The painter's density 4 resolves quarter-pixel details. The hidden crack is
omitted in the rest previews as it is only visible in the Dissonant third phase.
The draft geometry retains UV [0,0] and its required 128×128 declaration; only
the preview geometry is UV packed. Linen already exists in the shared painter;
it was added to this generator's allowed ramps. The pale apron facing uses
stitching over its soot-tagged linen under-panel and explicit dark hem boxes,
because the shared soot finish applies its stain to a face's top edge.
