# Sprite style

Ian, 2026-12-02, of the clothes sheet below: "use this as a general style guide for other sprites throughout the modpack please", and of its fitted icons: "(notice the downscaled 16 px sprite version)". The draft sets the look; the 16 px fit is what ships, so judge a sprite there.

| The draft (ChatGPT, 1024 px) | The same pieces fitted to 16 px, in their natural colours, at 8x and 1x |
|---|---|
| ![The clothes draft](art/sprite-style-draft.png) | ![The 16 px icons](art/sprite-style-16px.png) |

## What it covers

Item icons and the 16 px icons of skills, perks, modifiers, traits and buffs, in all our mods. It does not cover:

| Sprite | Its own rule |
|---|---|
| Block textures | [tools/textures/README.md](../tools/textures/README.md): vanilla's bevel and joints, no outline |
| Skins, entities, boats and signs | their UV layout |
| Tinted layers of Tinkers parts | the palette that tints them; the silhouette and rim rules still hold |
| Panels, bars and the Ledger | "The look of a screen" in [feedback.md](feedback.md) |

## The look

| Rule | In the reference |
|---|---|
| **One object, whole, by itself.** No hand, body, background, label or drop shadow. Face on; a long thin thing lies on the diagonal. | The shirt is flat and empty; the bandolier runs corner to corner |
| **Silhouette first.** Each piece of a set is told apart by its outline alone. | Puff sleeves, coat tails, the apron's neck loop, the poncho's point |
| **It fills the cell.** The longer side spans 16 px (about 85% of a cell in the draft). | Pieces are 190 to 230 px of a 205 to 256 px cell |
| **A closed outline, one pixel.** Near-black in the draft; at 16 px the dark shade of the material it bounds, never pure black. | Draft outline about `#171417`; the green tunic's rim at 16 px is dark green |
| **Light from the top left, 4 to 6 clear shades a material.** Shade follows form (folds, seams, cuffs, hems) in clean clusters. No gradients, dithering, noise or blur. | Folds run down from the yoke and gather at the belt |
| **Openings are dark.** An inside or a gap is a flat dark, so the thing reads as hollow. | Collars, the open jacket, the mantle |
| **A quiet body and one or two bright accents.** The accent is a real part (button, buckle, lace, pin, edging) and says which piece it is. | Grey cloth; gold, brown or cream trim |
| **Pack materials.** Gold is the `brass` or `gold` ramp, straps are `leather`, fur and laces are `linen` or `parchment` ([palette.json](../tools/textures/palette.json)). At most 16 colours a sprite. | Gold `#ddb157`, leather `#774622`, cream `#f3dbaa` |

## From the draft to 16 px

1. **Draft a set on one sheet** with ChatGPT's image generation: 1024 px square, flat `#FF00FF`, an even grid, one object a cell, none touching. Ask for "Minecraft-style pixel-art item icons, as if each were a 16x16 item drawn by Mojang and enlarged with hard square pixels", then the rules above, then the numbered list. `tools/skins/clothes_drafts/chest_prompt.txt` is the model prompt.
2. **Dyed or tinted material is pure neutral grey, trim is coloured.** The game tints the grey, so one drawing serves every colour. A thing that is never tinted is drawn in its own colours.
3. **Draw for the fit.** The draft's own grid is about 28 px a piece, so 16 px keeps about half. A detail that must survive is at least two draft pixels wide. Thin laces and rows of small buttons thin out: give them fewer and larger.
4. **Fit by rule, never by a smooth resize.** A cell is solid when its ink covers half of it (alpha is on or off); its colour is the *median* of what it covers; tinted material is stretched over its ramp, so mid-grey does not dye dark; an accent wins a cell it holds a third of; then the one-pixel rim. `tools/textures/sprite_fit.py` does this (the clothes have their own, `tools/skins/clothes_fit.py`, because the game tints them).
5. **Snap to the ramps**, 16 colours or fewer: name each sprite's two to four ramps in `tools/textures/item_drafts/sheets.json`. Avoid purple beside magenta blends: only pure magenta is keyed out.
   A boon's or flaw's icon is drawn **whole**, one picture of its own with no shared shape or corner mark (Ian, 4 Dec 2026: "boons and flaws should each have independent icons"): The Background page's origins are drawn the same way (Ian, 4 Dec 2026: "using chatgpt, backgrounds should have icons"). So are the rest of the Growth page's Feats row, the feats past the boons and the knacks (`feats` sheet). `tools/skills/icons/whole_drafts/` holds the sheets and prompts (`codex exec -m gpt-6.1-sol --image=docs/art/sprite-style-draft.png < <sheet>_prompt.txt`, run in that folder), `tools/textures/whole_icons.py` fits them (each icon's ramps chosen from the palette by what best covers its draft) into `tools/skills/icons/whole/`, and `skill_icons.py` ships a whole picture in place of the composed one.
   Every skill's perks are being drawn whole too (Ian, 4 Dec 2026, [#2247](https://github.com/cybersicilian/exilecraft/issues/2247)): `tools/skills/icons/perk_sheets.py` packs whole skills onto 6x5 sheets from one object a perk (`whole_drafts/perks/objects.json`), draws each missing sheet through codex, and `whole_icons.py` fits whichever sheets have a draft.
   Skill, perk and modifier pictures go through `tools/textures/icon_drafts.py`: a draft replaces a shape's drawing, its letters still name the materials and size, and the corner marks, repaints and outline are added after the fit, so one drawing serves every icon that wears it.
6. **Commit the draft, the prompt and the script** (generation is not repeatable), as `tools/skins/clothes_drafts` and `tools/gui/instrument_roll` do.
7. **Look at it at 1x on a dark slot**, beside vanilla and beside the rest of its set. If the piece is not plain at 1x, simplify the drawing; do not sharpen the fit.

A set is redrawn whole or left alone, never in part. `tools/textures/style_audit.py` measures colours, black and light.
