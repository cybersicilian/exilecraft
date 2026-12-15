# Antigravity's work queue

Tracking issue: [#3313](https://github.com/cybersicilian/exilecraft/issues/3313). Rules: [GEMINI.md](../../../GEMINI.md).

Your share is every row of [docs/progression/plan-100.csv](../../progression/plan-100.csv) whose `Who` is
`Antigravity` (137 rows on 11 Dec 2026; the master-list thread keeps the sheet current). List them with:

```sh
python3 -c "import csv;[print(r['Issue'] or '-', '|', r['Item'], '|', r['Task']) for r in csv.DictReader(open('docs/progression/plan-100.csv')) if r['Who']=='Antigravity']"
```

Not yours: rows marked `Claude lane` (today #3217 rooms and #3311 IE villages), `Other thread` (bosses, Annal,
Afterlight and others), `Your call` (Ian decides), `Art (after Dec 15)`, and `Your build` (Ian's builds and boots).
Any issue already labelled `antigravity` by a different session, or `needs-ian`, is also not to be started.

## How to run one packet

Each issue is written to be acted on cold (what, why, where in the code, done when). For each:

1. **Read the issue** in full, plus the docs it names. If the row has no issue, open one first (what, why, where,
   done when), then put its number in your report.
2. **Claim it**: `antigravity` label, a `Antigravity: claimed` comment, and Exo `fork_handoff claim=#N` (GEMINI.md).
3. **Check first** what already exists (`grep -rn`, the mod's README, `docs/progression/DESIGN-CALLS.md`): many
   issues have a half that landed. Reuse the pack's existing hook before adding a new one (rule 1).
4. **Do the work** to the issue's "done when", following the rules in GEMINI.md. Settle open design points with a
   sensible default recorded in `DESIGN-CALLS.md`; only goal-level choices go to Ian.
5. **Wire it in**: lang (Title Case), tags, recipes, loot, the ledger row and stage for new content, and the
   progression map (`tools/stages/`), Ponder or Ledger hint where the family has them.
6. **Run the Python checks** the issue or family names. Common ones: `python3 tools/progression/build.py --check`,
   `python3 tools/advancements/gen.py --check`, `python3 tools/advancements/walk.py`,
   `python3 tools/progression/check_ladder.py`, the family's own `check_*.py` or generator `--check`.
7. **Land** with `tools/git/land.py` (your paths only, message names the issue, trailer `Agent: antigravity`).
8. **Report** on the issue: commit, checks run and their result, what is not verified (compile, GameTest, boot),
   follow-up issues. Close it if nothing but a build or play check remains *and* you opened an issue for that
   check, otherwise leave it open with a comment saying what is left. `merge_handoff` the Exo fork.

A packet whose "done when" needs a compile, GameTest or boot is done to "landed, uncompiled" unless Ian has said
builds are open. When he does, build through `tools/game-slot/build.py` as AGENTS.md says.

## Zero issues (Ian, 13 Dec): the whole backlog after your queue

Goal: zero open issues, resolved not dropped (GEMINI.md § The goal). Order of work:

1. Finish the issues already labelled `antigravity` (your claims), biome audit first.
2. Then take **every other open issue**, oldest first (the Claude sweep works newest first), except: anything labelled `claude` (a Claude session holds it; the sweep restarted on 13 Dec), `needs-ian` (Ian's call; you may add a
   `Question for Ian:` comment with options and a recommended default if it has none), `needs-art` (unless you
   can draw it to `docs/sprite-style.md`), and #3450 (the play-check tracker). Claim each as usual with the
   `antigravity` label. List the candidates:
   `gh issue list -R cybersicilian/exilecraft --state open --limit 400 --json number,labels,title --jq '.[] | select([.labels[].name] | index("antigravity") or index("claude") or index("needs-ian") or index("needs-art") | not) | "\(.number) \(.title)"'`
3. Before each issue, check it is not half-done in the working tree: `git status --short` and `git log -5 --
   <its paths>`. On 13 Dec the Claude sweep stopped mid-wave on a usage limit and left uncommitted changes
   (bosses, story ledger, shops, gear, folk outfits). Do not commit, revert or overwrite files you did not
   change; if an issue needs one of them, comment `For Claude:` on #3313 and take the next issue.
4. An issue whose only remaining step is a compile, GameTest or play check: add its check to #3450 (one line:
   issue, what to look at, what passing looks like) and close it with a comment pointing there. That is how the
   Claude sweep closed play-check tickets, by Ian's choice.
5. Post a batch report on #3313 every 10 issues with the open count before and after.

## Next up: the biome audit (Ian, 12 Dec)

Take these before the rest of Lane A. They are already labelled `antigravity`; comment your claim and fork as usual.
Scoring and context are in `docs/biome-audit.md` and `tools/worldgen/biome_content` (rerun its check after each).

1. #3406 limit the everywhere modifiers to the biomes they fit.
2. #3402 a landmark of its own in each Wilderness biome.
3. #3404 make the Aether's four biomes differ.
4. #3405 things of their own for the End and Moon biomes.
5. #3407 Twilight Forest, the Sift and the Prehistoric biomes.

Not yours: the Dissonance work and #3403 (biome thread), #3393 (Welkin thread).

## Suggested order

Start with Lane A (no build needed to be useful), then Lane B once Ian opens builds.

**Lane A: data, Python and plain Java with a clear finish line.** Take them top down.

1. Biome endemics, one issue each: #3266 gorse, #3267 resin tap, #3268 oak galls, #3270 reindeer lichen,
   #3271 rock flour, #3274 termite clay, #3273 tar pits, #3269 cork oak, #3275 tepui endemics. Each is one
   verb from `docs/biome-expansion.md` § 3b; check for an existing block first. Sprites per
   `docs/sprite-style.md`; if you can't draw one to standard, open a `needs-art` issue and use the family's
   placeholder rule.
2. #3235 widen the Curve laws to the whole pack (`tools/progression/curve_graph.py`, `LAWS.curve`,
   `docs/progression/curve-laws.md`). Python only.
3. #3070 regenerate ledger outputs for the 12-08/09 mods (`regen.sh` on a full index), then #2291's ladder cells and
   pacing (`check_ladder.py`, `pacing.py`) for Acts 1-9.
4. #3239 and #3238 Ponder scenes for the remaining how-to cards and the skills no station trains (scripts in
   `tools/diegetics`; follow the existing scenes' form). Then rerun `gen_form_ponder` and `gen_room_ponder`.
5. #1819 and #1821 perk verbs (Alchemy, Arcana, make skills, odd jobs) and #1818: each perk gets a verb wired to a
   system that exists; rerun the perk checker the issue names.
6. #3306, #3307, #3308 faction rank powers, quartermasters, the Hollowed oath (data first; `CoreFactionHooks`).
7. #3283 the town buys from a player's Salepoint; #3305 room keep, yield, make and coin in the economy database.
8. #3256 Ledger research page, #3257 lab as a replay sink, #3258 last research as a big batch.
9. Food: #3127 meat and fish family, #2231 the 89 same-input recipe pairs, #1792 kitchen follow-ups.
10. Everything else in your rows of the CSV, by act order.

**Lane B: needs builds or GameTests (only after Ian opens builds).** #3213 failing unit tests, #2918, #2920,
#2922, #2916, #3092, #3312. Also the Exo hand-offs waiting for an agent that were stuck only because a
sandboxed agent could not run Gradle: resume them with `fork_handoff resume=<id>` (list them with `orient`):
h-90d55c (#1060 gem crab), h-436875 (#1509 gems), h-6bbc1d (#1513 gem pockets), h-c00292 (#1514/#3282
crystalback), h-9b458d (#1474 one dodge), h-3ecb7b (#1587 GameTest isolation).

## Batch report

After about five packets, or when blocked, comment on #3313: packets landed (issue, commit), checks run, what
needs a build, questions for Ian (with their issue numbers), and anything you found that Claude's lanes should know.
