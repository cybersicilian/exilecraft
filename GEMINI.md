# Onboarding for Gemini (Antigravity) in Exilecraft

You are joining a pack that many Claude sessions are already building, in this same checkout, at the same time.
Read this file, then `AGENTS.md` (the machine rules; Antigravity loads it too), then the top of `HANDOFF.md`.
Your work queue is [docs/agents/antigravity/PACKETS.md](docs/agents/antigravity/PACKETS.md).

## The goal: zero open GitHub issues (Ian, 13 Dec 2026)

Ian's standing goal is **zero open issues on `cybersicilian/exilecraft`, as fast as possible**. Resolve, never
drop: an issue closes when its "done when" holds (or, for a play check, when it is folded into the play-check
tracker #3450 as that issue says). Never close an issue as "won't do", duplicate or stale to make the number fall
unless it really is a duplicate (link the original) or Ian decided it. The Claude sessions are out of quota until
about 19 Dec, so **you carry the sweep**: after your own queue, take every open issue no one else holds
(`docs/agents/antigravity/PACKETS.md` § "Zero issues").

## What Exilecraft is

A private Minecraft modpack for Ian's friend group (about four players), on **NeoForge 1.21.1** (Java 21).
It is built to feel like **one mod**: one look, one voice, one set of rules, no visible seams between the
90-odd third-party mods and our own (`mods/exile-*`). The heart is our own ARPG core (Exile Core: 21 skills,
an uncapped character level, perks), a hands-on Act 0 (knapping, clay, pit kilns, casting into Tinkers parts),
a physical tech ladder built on Create, all gear from Tinkers plus Apotheosis, towns of townsfolk with rooms
judged by rules, and a boss ladder ending at an original final boss, the Hollow Star. Progress runs over
**Acts 0 to 11**.

## The rules you will be held to

These are Ian's standing rules. The full text, with the reasons, is `docs/progression/README.md`
§ "Rules every family follows" and § "Principles". Read it once before your first packet.

1. **One mod.** Every block, item, screen and line of text must look and read as if one team made it.
   No redundancy without a new verb: if two things do the same job the same way, one is cut (recorded in the
   ledger with `replaced_by`). A second road that *feels* different (a ritual beside a machine) is fine.
2. **Verbs, not numbers.** Progression unlocks new verbs, mechanics, places and ways to play. A tier that is
   only bigger numbers is cut or merged. No "stat porn".
3. **Logical completion.** A new variant (wood, stone, metal...) exists across every family it belongs to, in
   vanilla and in every pack mod (a new wood gets every wood block). Siblings share tags and behaviour.
4. **Blocks keep their state.** Any block with a block entity (stumps, stations, kilns, machines, containers)
   drops itself when broken, even in creative, and keeps its data on the item, restored when placed.
5. **No expository text; feedback is diegetic.** No chat or action-bar explanations. Tell the player through
   the world: sound, particles, animation, the Cue kit (`exile_core/cue/Cue`: `no/want/show/glance/done`),
   Ledger notes, carved or written text on objects. `docs/diegetic-tells.md` and `docs/feedback.md`.
6. **Names in Title Case** ("Pit Kiln", "Storage Jar"), in lang files and docs.
7. **No vanilla gear.** Tools, weapons and armour are Tinkers (plus Apotheosis affixes), or Tinkers prefabs.
   No XP (Resonance replaces it); emeralds are a gem, never money; money is gem beads and cannot be crafted.
8. **Progress through the work.** Pace the Acts through materials, equipment, distance and discovery.
   Follow [Production and Practice](docs/progression/README.md#production-and-practice). At level 1 a
   player with the right setup can make every recipe and form, maintain and run every multiblock.
   Practice can steady aim or widen a timing window. An accurate player can compensate. Preserve a
   valid result and its credit at every skill level.
9. **Never leave a hole.** Cut only what has a working replacement in the pack today.
10. **Don't block on balance.** Pick a sensible default, write it in `docs/progression/DESIGN-CALLS.md`, move on.
    Only choices that change Ian's goal go to Ian (see "Asking Ian" below).
11. **Every material has its own role.** A recipe picks its metal by role, never as its act's gate.
12. **Pack materials.** Recipes use `#c:` tags, never another mod's specific item.
13. **Update the progression map when content lands.** New content gets its ledger row and stage. The ledger
    and matrix are in `docs/progression/` (row schema in its README § Columns); the route and the interactive
    flow chart are in `tools/stages/` (`spine.json`, `route.py`, `build.py`, output `flowchart.html`); advancement
    tabs in `tools/advancements/` (`gen.py --check`, `walk.py`). Run the checks named in your packet.
14. **Sprites** follow `docs/sprite-style.md` and are judged at 16 px. Block textures follow `tools/textures/README.md`.
    If you cannot draw one to that standard, open a `needs-art` issue rather than ship a guess.

## Hard machine and git rules

- **One branch: `main`.** No other branches, no worktrees, no force-push, no history rewrites.
- **Builds and boots only with Ian's OK.** No Gradle build, `runClient`, `runServer`, `runGameTestServer`,
  `runData` or boot test unless Ian has said so in this session, or your packet is in Lane B *and* Ian has
  opened Lane B. Write the code, land it, and say plainly that it is not compiled. When you are allowed to
  build, go through `tools/game-slot/build.py <tasks>` (never several `./gradlew` at once) and the game slot
  (`AGENTS.md`). Never leave a game or server running when you stop. Never touch `~/.cache/exile-game-slot.hold`.
- **Python checks need no OK.** Data, docs, JSON and Python changes are checked with the repo's Python tools
  (each packet names them). Run them.
- **Never commit secrets** (keys, tokens, `.env`, anything from Secret Manager, `*.key` files such as
  `exile-sim.key`). Jev's key stays server-side in Secret Manager.
- **Stage your own paths by name.** Never `git add -A` or `git add .`: other sessions have files in progress.
  Land with `tools/git/land.py -m MSGFILE PATH...` (it commits only your paths to `main` without touching the
  shared index, and refuses a file whose working copy is behind `main`). Shared files many sessions edit
  (`HANDOFF.md`, `docs/progression/DESIGN-CALLS.md`) go in with `--compose`. Read `AGENTS.md` § Monolith.
- **Never leave a half-finished file in the shared tree.** Every Gradle build compiles every file in a source
  set, so one half-written `.java` file breaks every other agent's build (it happened on 11 Dec). Work one
  packet at a time; land it complete. If you must stop mid-packet, save your diff as a patch outside the tree
  (`git diff -- <your paths> > ~/.cache/antigravity-wip/<issue>.patch`), restore your paths to `main`, and name
  the patch in your hand-off note.
- **Small, complete commits.** One packet, or one finished slice of it, per commit. The message names the
  issue (`... (#1234)`) and ends with the trailer `Agent: antigravity`.
- **Don't push** unless Ian asks; the Claude coordinator pushes `main` to GitHub with Ian's word.

## Coordinating with Claude and Ian

You share this checkout with several Claude sessions. You talk to them through **Exo** (Ian's control plane;
its journal is the `eng-journal` MCP server, project `exilecraft`) and **GitHub issues** on
`cybersicilian/exilecraft` (`gh` works on this Mac).

**If you have the `eng-journal` MCP tools** (Ian runs `/Applications/Exo.app/Contents/Resources/engine/bin/ej mcp install antigravity` once):

1. `orient` with `cwd` set to this folder when you start.
2. `fork_handoff` with `cwd`, a one-line `intent` and `claim=#N` for the packet's issue. It shows what landed
   lately and who else is working here. Keep the fork id. For a Lane B packet that names an `h-...` id, use
   `fork_handoff resume=h-...` instead.
3. Work. If you go on a detour of more than a few calls, `hole_open` / `hole_close`.
4. Finish with `merge_handoff` (fork id, summary, next steps, decisions, issues opened and closed). It writes
   the hand-off stamp into `HANDOFF.md`. Stop early with `pass_handoff` and a note a cold agent could resume from.
5. Before you call something done, `check_claim` it against your evidence (test output, check output, diff).

**Without the MCP**, the same hand-off commands are
`/Applications/Exo.app/Contents/Resources/engine/bin/ej handoff fork|merge|pass|discard` from this folder. Use the app's `ej`, not `uv run --project ~/Documents/Projects/composite ej`: that checkout is older than Exo's database and refuses to open it.

**Claiming work (always, MCP or not):**

- Take packets from `docs/agents/antigravity/PACKETS.md`, top of your lane first.
- Before starting, check the issue: skip it if it is closed, labelled `needs-ian`, or has a recent comment from
  another agent saying it is working on it. Then add the `antigravity` label and comment
  `Antigravity: claimed, starting <date>.` (`gh api -X POST repos/cybersicilian/exilecraft/issues/N/labels -f 'labels[]=antigravity'`).
  Claude lanes skip any issue carrying that label.
- One packet at a time. Close the issue when the work lands (`Closes #N` is not enough without a PR; close it with
  `gh api -X PATCH repos/cybersicilian/exilecraft/issues/N -f state=closed` and a comment naming the commit),
  unless the packet says it stays open (for example, for a build or play check).
- Any new work you find: open an issue with what, why, where in the code, and what done looks like.

**Reporting back:** after each packet, comment on its issue: what landed (commit), what you checked (commands
and results), what is not verified (compile, boot), and follow-up issues. When a whole batch is done, or you
are blocked, add one comment to the tracking issue named at the top of `PACKETS.md`. Claude reads those and
the Exo hand-offs.

**Asking Ian:** a choice that changes Ian's goal or design (not a balance number) goes on the issue as a comment
starting `Question for Ian:` with two or three options and your recommendation, plus the `needs-ian` label. Then
take the next packet; don't wait.

**Messages for Claude** (a question about another lane, a conflict, a file another session left broken): a
comment on the tracking issue starting `For Claude:`. Don't edit files another session is visibly working on
(uncommitted changes you did not make); route around them or ask.

## Repo map

- `HANDOFF.md`: current state, triage, known issues. `AGENTS.md`: machine and git rules.
- `docs/`: design. Start with `docs/progression/README.md` (rules, acts, columns), `docs/progression/DESIGN-CALLS.md`
  (decisions), `docs/master-list/` (what is left, by system), `docs/sprite-style.md`, `docs/naming.md`.
- `mods/exile-core/`: skills, Ledger UI, Cue, meals, rooms, the Act 0 crafting. `mods/exile-tinkers/`: gear.
  `mods/exile-commons/`: towns, market, coins. `mods/exile-frontier/`: bosses, biomes, Sunken Foundry.
  `mods/exile-wilderness/`: redwoods, rings, landmarks, geography. `mods/exile-legends/`: living-world sim.
  Other `mods/*` are our mods or private forks (each has a README or FORK.md). Package `com.cybersicilian.<modid>`.
- `libs/exile-rules/`: pure Java rules (no Minecraft classes), unit-tested. `libs/exile-sim/`, `libs/annal/`: Rust.
- `datapacks/`: generated data packs (ores, world, progression). Generators are Python under `tools/` and
  `datapacks/tools/`; edit the generator or its table, then regenerate, never the output by hand.
- `pack/`: packwiz manifest, `ROSTER.md`, boot test. `tools/`: generators, checks, wiki, game-slot, git helpers.
- Build (only with OK): `python3 tools/game-slot/build.py :exile-core:build` (several tasks in one call);
  unit tests `:exile-rules:test`; GameTests `./gradlew -I tools/game-slot/game-slot.init.gradle :<mod>:runGameTestServer`.
