# Keys (#205, #234)

The pack gives a key one meaning at a time, chosen by what the player is doing, instead of spreading dozens of mods'
keys over every modifier combination.

**In the game** Exile Core's `client/keys` puts a context on every binding. Its rules, in
`mods/exile-core/src/main/resources/assets/exile_core/exile_keys/pack.json`, say when a binding applies (holding its
tool, wearing its gear, riding its vehicle, in the air, falling, in a screen, while another key is held) and how
strongly it claims its key. Each tick the strongest live claim gets the key and the others stay quiet; a binding no
rule names claims at 0, so the plain default comes back as soon as a rule stops applying. Examples: R is the spell
wheel, the chisel menu with a Chisels and Bits tool in hand, breakfall while falling, wall run on the way up, route
options on a train. X is the dodge, but cancels a pneumatic tube while you build one and is the console's second key
while seated on a contraption. Controls shows red only for pairs the rules can't tell apart.

Rules are client resources, so a resource pack can add `assets/<ns>/exile_keys/*.json` and F3+T reloads them. The
pure logic (conditions, the arbiter, disjointness) is `libs/exile-rules` `keys/`, tested by `KeysTest`.

**Defaults** Where two always-live bindings share a key, no situation separates them, so one gets a new default:
`REMAP` in `keybinds.py`, written to `pack/config/defaultoptions/keybindings.txt` for the Default Options mod (with
Balm). Default Options sets defaults only: a player's own changed keys stay, Reset returns to the pack's.

## Journal and How-to (#3780)

J opens the Ledger. H recalls the how-to card and holding it plays the associated scene. The generator reserves
these letters across modifiers so sneaking cannot redirect either gesture to another mod. Existing Exile actions
such as confirming an active projection still apply. The shared table in
`mods/exile-core/src/main/resources/exile_core/key_moves.json` gives the .8 shortcuts and their replacements.
The client checks once at startup after options load. It only moves an old shortcut while the original journal or
how-to key is still assigned and the destination is free. Other user choices and unbound keys stay put.

| Action | Shortcut |
| --- | --- |
| Avaritia filter | Alt+Apostrophe |
| MineTorio belt planner / follow ground | Alt+Comma / Alt+Period |
| Goety mount free roam / Superb Warfare loiter settings | Alt+[ / Alt+] |
| Goety brew bag / brew circle | Shift+[ / Shift+] |
| CelesTech impulse | Alt+Semicolon |
| Create jetpack / hover | Alt+K / Alt+U |
| Rocketnautics jetpack / dampeners | Alt+Minus / Alt+Equals |

On foot, use the configured sprint key with any direction. Forward double-tap still starts a normal sprint.
The sprint jump follows travel even when strafing or backing up.

## Files

- `defaults.txt`: every binding's mod default, read from an instance's `options.txt`.
- `contexts.tsv`: each binding's own conflict context. `scan_jars.py <mods dir>` reads it from bytecode (61 of 174
  found; the rest are built at runtime and read as in-game). The game's report is exact: see below.
- `keybinds.py`: checks every binding against the rules and REMAP, refuses ties and any rule that would take a
  vanilla movement, chat or hotbar key, then writes `keybindings.txt`. `--check` also compares the generated text with the shipped file.
- `--check-live <instance>/logs/exile-keys.tsv` checks the current assignments against the source rules.
  It lists new names and reports clashes, including changes made in Controls. It leaves the report, pack
  and instance untouched. Use this first on a fresh profile and then on a profile with custom keys.
  Resource pack overrides can change priorities. Compare those cases with the game's conflict list.
- `disjoint.json`: which pairs of rules can never apply at once. `keybinds.py` only reads it; Skald's L10 proves it
  (`tools/skald/src/keys.ts`, docs/quest-script.md). It carries the hash of the rule files, so after editing a rule
  run `bun src/cli.ts keys` in `tools/skald` and commit the table, or `keybinds.py` stops and says so.

## When mods change

0. `python3 pack/tools/keybinds/scan_jars.py --missing pack-run/client/mods` lists every binding in the jars that
   `defaults.txt` lacks, with the mod's constant default key (`?` where it is not a constant). Append the ones worth
   checking to `defaults.txt` so `keybinds.py` sees their clashes before a boot does (#2219).
1. Launch the pack client once. Exile Core writes `logs/exile-keys.tsv` (every binding, key, default, own context,
   rule) and logs how many pairs still share a key.
2. `python3 pack/tools/keybinds/keybinds.py --report <instance>/logs/exile-keys.tsv` takes the real contexts and adds
   new bindings to `defaults.txt` (check their default is the mod's own).
3. Fix each CLASH with a rule if a situation separates the two, else with a REMAP line; after a rule edit run
   `bun src/cli.ts keys` in `tools/skald`; rerun; `cd pack && packwiz refresh`.

## In-game checks

Use Controlling to search for a binding, rebind it, reload resources, restart and confirm it survives.
Reset that one binding on a disposable profile and compare it with the pack default. F7 selects shaders and F8 toggles them.
Shift+F7 opens camera settings and Shift+F8 opens Punchy. Control+F7 toggles the camera,
backslash switches orbit view, F10 opens emotes and Control+I inspects the held item.
Check both the bare keys and the chords, including with a spell ready and a backpack equipped.

F3 opens the instrument roll in Survival and Adventure. Check it empty and with a GPS. In Creative
and Spectator check BetterF3's geographic lines and the usual chunk diagnostics. Vanilla key chords
and the server's reduced debug info setting still apply, including the F3+C location copy shortcut.
Fast Scrolling uses Kiwi's Control modifier. Check both a long Controls list and small trackpad
movements on the hotbar while sprinting. The mouse settings screen keeps the saved sensitivity.

## Shared on purpose

Left Alt, Left Shift and Left Ctrl as hold keys (Create's toolbelt, Iron's spell bar, Steam 'n' Rails menus; the
tool-specific Alt keys have rules), Space (jump, glider boost, jetpack flight), and the mouse buttons (ParCool hang
and slide near ledges, middle click in storage screens).

Pairs (`PAIRS` in `keybinds.py`) share one key and fire together by design: Superb Warfare's driving keys mirror
W A S D, Immersive Engineering's magnet glove is a double tap of S, and Scholar's page delete and the trash slot's
delete-all live in different screens.

## Limits

A mod that reads the keyboard directly, instead of through its KeyMapping, is not covered; none is known yet. Item
and vehicle ids in the rules were read from the jars' assets; the Create Stats pilot helmet as the owner of
`helmet_visor`, the tube item pattern and the TFMG keys being for driving are inferences to confirm in game (#234).
