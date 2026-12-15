# The Splinter Matriarch

**Rung / act / level band:** rung 2 / Act 2 (fought with Act 1 gear; boss level 12, drops item level 12 to 20).
**Fight:** about 2.5 min, 2 phases (3 in Dissonant). **Status:** slice 1 built, not yet seen in a game (#2046):
her look, the web, phase one's volley and drop-bite, snapping and Dropped; the rest is #2047 to #2050, the arena #13.
**Signature verb:** unstring her: snap the pegs that hold her web, choosing which lanes she keeps, and snap the one
she is riding to bring her down.

## Who it is

The order strung the heart hollows with tuning lines, glass drawn thin as silk, to bleed sour Resonance off the
Discord Hearts. Something took to the lines. She keeps them taut, she keeps them fed, and she lays her brood where
the hum is loudest. Break enough hearts and the lines go slack, and she comes down to see who did it. Ledger margin:
"Cut a line and she drops. Mind what's under it."

## Summon and arena

- **Call.** Discord Hearts sit at the bottom of heart hollows in the Dissonance and chime when a player is within
  12 blocks. A world counter (`DiscordHearts`, SavedData) counts hearts broken since she last fell; the third one
  calls her to the hollow it sat in. She arrives 100 ticks later (a rising chord, the hollow's crystals flicker),
  drops from the sky on a silk line and strings her web (the arrival scene, 120 ticks, invulnerable, no attacks).
  **Built** (#3004): the `discord_heart` block and item (`dissonance/DiscordHeartBlock`, chimes within 12 blocks,
  drops itself; one a player set down counts for nothing), the counter and the call (`dissonance/HeartCall`, reset by
  her death), the rising chord, and Act 2's required `discord_hearts` node before `matriarch`. Its sounds are
  synthesised (`tools/sounds/discord_heart_sounds.py`). Still owed: the hollows that grow the hearts (#3003) and the
  heart's own block art (it wears the depleted Resonance crystal's texture until then).
- **The hollow.** A terraced bowl (worldgen structure owned by the Dissonance work in #13): rim 31 blocks across,
  floor 19 across, 14 deep, Dissonance stone. Three terraces 2 blocks wide at +4, +8 and +12 above the floor, so
  melee players can climb to high pegs and ranged players have perches.
- **The web.** Six strands, each a straight chord across the bowl from a low peg (wall above the +4 terrace, 2 to 3
  blocks up) to a high peg on the far wall (above the +8 terrace), 6 to 12 blocks above the floor. The strands pass
  around a hub ring 3 blocks across at the centre, 9 blocks up: the knot. Every peg is reachable in melee from a
  terrace and by any ranged attack from the floor. It is drawn as an orb web (Ian, 2026-12-07: "should look more like
  a web"): the strands are its twelve spokes, with a hub of fine rings at the knot and a sagging capture spiral from
  spoke to spoke out to near the pegs. A snapped strand takes its spokes and the spiral across them, so tears show.
- **Arena rule.** Damage from a player more than 20 blocks from the hollow's centre does nothing (a dull clink and
  a grey spark, so the rule is learned at once). She moves only on her web graph (strands, walls, floor), so she
  can't be dragged, and the leash is the bowl itself.
- **Pillaring and digging.** While she lives the hollow's stone is held by the hum: mining speed there is ×0.05,
  with violet sparks off the pick. A block placed within 16 blocks of the centre sours: it shows crack stages over
  60 ticks and shatters at 100, giving the item back. A pillar is a crack timer, not a safe spot.
- **Reset.** No living player within 24 blocks for 200 ticks: she climbs to the knot, heals to full and restrings
  every peg. After 2400 ticks alone she leaves and the heart counter drops to two, so one more heart calls her.
- **Hollow mode** seals the rim with a shardglass wall 4 blocks tall (#183's seal).
- **If the walls are gone** (a group pre-dug the bowl), she spits crystal posts 3 blocks tall to anchor on, so the
  web always has six strands.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** The hollow's stone is held by the hum. **At
rest** (at the knot after a reset, or alone before she leaves) she spins: she walks her strands and lays the capture
spiral again between them, silk glinting. **In the fight** the splinters she sheds land as small chiming crystal
clusters on the floor that chime when a player passes within 2. They are her own crystal, fight blocks gone at her
death or a reset, and they never grow on a terrace or within 2 blocks of a peg, so every peg stays in reach.

## Model

**Silhouette:** a long-legged crystal spider, ink-violet chitin, a swollen abdomen crowned with five leaning glass
spires, legs ending in clear crystal tips. About 5.2 blocks across the legs, 4.4 long, 3.0 tall to the tallest spire.

Part tree (model pixels, vanilla coordinates: y down, ground at y 24; pivots are offsets from the parent):

| Part | Parent | Box size (w × h × d) | Pivot | Notes |
| --- | --- | --- | --- | --- |
| thorax | root | 18 × 12 × 16 | (0, 0, 0) | body centre 1.5 blocks up |
| head | thorax | 12 × 10 × 10 | (0, -1, -8) | box from z -10 |
| eyes | head | 2 × 2 × 1 (×4), 1 × 1 × 1 (×4) | on the face | glow |
| fang_l / fang_r | head | 3 × 6 × 3 | (±3, 4, -9) | crystal; rotate for the bite |
| palp_l / palp_r | head | 2 × 2 × 8 | (±4, 3, -8) | |
| abdomen | thorax | 26 × 20 × 30 | (0, -2, 8) | box from y -12, z 0 |
| core_window | abdomen | 8 × 2 × 8 | (0, 8, 15) | underside plate; the Splinter Core shows here; glow |
| spire_a | abdomen | 6 × 16 × 6 | (0, -12, 12), x -15° | glow core 2 × 10 × 2 inside a 1 px gap |
| spire_b1 / b2 | abdomen | 4 × 12 × 4 | (±7, -12, 8), z ±20° | |
| spire_c1 / c2 | abdomen | 3 × 9 × 3 | (±5, -12, 20), x 25° | |
| spinneret_l / r | abdomen | 4 × 4 × 4 | (±3, -2, 30) | silk comes from here |
| leg_N_femur (×8) | thorax | 20 × 4 × 4 | (±9, 0, z = -6, -2, 2, 6) | knees up 35° |
| leg_N_tibia | femur | 22 × 3 × 3 | (±20, 0, 0) | down 70° |
| leg_N_tip | tibia | 12 × 2 × 2 | (±22, 0, 0) | clear crystal; last 4 px glow |

- **Texture:** 256 × 128, Box UV, every leg sharing one UV set (mirrored for the right side). Glow layer
  `splinter_matriarch_glow.png` at the same size: eyes, spire cores, leg tips, core window, and the crack lines
  (a second glow sheet, `_cracks`, faded in from synced data during tells).
- **Palette:** chitin ink-violet #241b36, #3a2b55, #56407a (the Dissonance's stone); crystal cloudy lilac #b9a9e6
  to #e4dcfa, non-emissive; every emissive pixel is Resonance's soft blue-white (#dfe9ff), flickering when she is
  hurt. Soured Resonance is still Resonance, so it keeps the one colour; the sourness is in the violet around it.
- **Multipart:** yes. She hangs upside down from strands and stands sideways on walls, so one axis-aligned box can't
  fit her. Three hit parts (NeoForge `PartEntity`, as the Ender Dragon does) follow the head (0.75 × 0.65),
  thorax (1.1 × 0.75) and abdomen (1.7 × 1.25) through every pose. Legs are drawn thin (2 to 4 px) and never deal
  contact damage; only the fangs bite. Since 2026-12-03 each femur is a hit part of its own that breaks off (Ian:
  "respond to the loss of limbs", `MatriarchBody.LIMBS`). A stump stays, she reels and slows 6% for each leg lost, and
  her body leans toward the side she lost them on. **Legs are her grip** (Ian, 2026-12-03): with four gone she can't
  hold a strand or a wall, so she falls Dropped (only to the floor within the drop lock) and fights from the floor; the
  shatter's reform grows them back (`MatriarchBody.GRIP_LEGS`, `Limbs.regrow`).
- **Pose** is synced data `ORIENT` (FLOOR, HANG, WALL_N/E/S/W); the renderer turns the whole model to it.
- **Strands** render as a vanilla leash-style ribbon 2 px wide between peg pairs, Resonance blue-white when lit.
- **Peg:** a crystal spike driven into the wall: shaft 6 × 6 × 12, collar 8 × 8 × 2, silk eye 2 × 2 × 2 (glow),
  32 × 32 sheet, three crack stages from synced data. Hit box 0.6 × 0.6.

```
side view, standing                        hanging from a strand
            /\  /\                          =====o=======o=====   strand
     ___   /  \/  \_                         \  /\ ____ /\  /
    / o \_/  abdomen \                        \/  /    \  \/      legs gripping
   /_head_|_thorax____\__                        / core \
  /  /  \   /   \  \    \                        \______/          core window down
```

## As built (slice 1, 2026-12-03)

- **Look:** `tools/textures/boss_drafts/splinter_matriarch_rig.py` writes her GeckoLib model, materials and choreography;
  `bosses.py --only splinter_matriarch` paints her (`violet_chitin`, `shardglass` and Resonance ramps), bakes 19 clips
  with their effects and cuts her crack map (her chitin splits along glowing Resonance lines, `geo_cracks.py`'s
  `resonant` style). `pounce`/`land`, `spit` and `web_shot` are for the wall, jump, venom and web abilities. The
  splinterling's model is built too, and her egg sac (`egg_sac`: a see-through gel sac, a glowing clutch, a cut silk
  tether; `pulse` and `hatch`, bursting at 0.7 s). See her in the geo viewer:
  `tools/textures/geo_viewer/?model=splinter_matriarch`.
- **Hanging:** she hangs inverted, legs up to the strand, spires pointing down at the floor, her Splinter Core facing
  the strand. The `hang` clip (the root turned over and lifted 3 blocks) plays on its own controller under every other
  clip, and on her server hitboxes, so they hang with her. Dropped, she lies on her back and the core faces the sky.
  (The sketch above draws the core under her; as built it is bared by dropping her, or from a high terrace.)
- **Parts:** head, thorax and abdomen are one plain zone (`carapace`, cracking with her health); the core is a weak spot
  (×2); each spire breaks at 4% of her health taken on it, and a spire lost is a shard fewer in every volley.
- **Web:** `MatriarchWeb` lays six strands from rays at 6 and 10 blocks over her feet; a wall nearer than 5 blocks or
  none within 16 gets a crystal post 3 blocks tall at 11 or 13 blocks out. Pegs are `StrandPegEntity` (6% of her
  health, three crack stages, drawn as an amethyst cluster chipping down to a small bud); the low peg draws the strand.
- **Classes:** `boss/matriarch/` `SplinterMatriarchEntity` (modes ARRIVE, RIDE, DROP, FLOOR, DROPPED, CLIMB),
  `MatriarchRider` (crawl, knot, climb), `MatriarchAttacks`, `MatriarchWeb`, `StrandPegEntity`, `MatriarchShard`;
  client `SplinterMatriarchGeoModel`, `StrandPegRenderer`, `WebSilk` (spokes, hub, spiral; each low peg draws its
  share, in one leash strip). GameTests in `MatriarchGameTest`.

Walls and strikes (2026-12-03, Ian's abilities: climbing, a jump, venom, web, eggs):

- **Walls and ceiling:** with no strand standing she scrambles to a wall or the ceiling near her target (`SurfaceCrawl`,
  `MatriarchWalls`), clings 4 to 7 s, then pounces or drops. Her model and hitboxes turn to the surface (`BodyTurn`,
  applied by the renderer and `BossParts`); her legs plant by IK (`client/legs/LegIk`, `Gait`: a tetrapod gait, feet
  found by raycast, stride 0.9). 8% of her health taken within 3 s knocks her off, and she falls onto her back.
- **Pounce:** from a wall or the floor. A 22-tick tell (the crouch, and a 1.5-block ring where she will land), a leap
  of 4 to 14 blocks; anyone in the ring takes 7 and a 1-block shove. She then stays on the floor for 2 s.
- **Venom spit:** a 21-tick tell, then a glob from her head: 3 and 3 s of Poison on a hit, and a 2-block puddle for
  6 s (Poison 2 s).
- **Web shot:** a 21-tick tell, then a glob from her spinnerets that leaves a 2.5-block web patch for 8 s: Slowness II
  while you stand in it. It slows and never roots.
- **Brood** (the brood half of #2048): a 20-tick lay tell and an egg sac on the floor, at most 2 at once. Each hatches 3
  splinterlings at 5 s, at most 6 alive, and 2 hits pop one. A splinterling has 10 health, bites for 1.5 and climbs
  walls; its crystal is a weak spot, and each leg knocked off slows it.
- **Classes:** `Surface`, `SurfaceCrawl`, `Leap`, `MatriarchWalls`, `MatriarchStrikes`, `MatriarchGlob`,
  `MatriarchBody`, `EggSac`, `SplinterlingEntity`; client `MatriarchLegs`, `SplinterlingGeoModel`, `client/legs`.
  Modes add WALL and LEAP; acts add LAY, POUNCE, LAND, SPIT and WEB_SHOT (events 75 to 79, 70 + the act's ordinal).

The shatter and phase two (2026-12-03, #2047):

- **The shatter:** at half health, once any blow she has shown lands, she runs to the knot (60 ticks at most; to the
  floor's centre if no strand stands), every standing strand glints and the hum climbs a fifth while she plays her 6 s
  `shatter` clip, unhurt, and she bursts into 24 splinters on its 5.55 s frame: two thirds pour down the standing
  strands to their low pegs, the rest out over the floor. They skitter 200 ticks (0.25 block/tick, one hit each); the
  knot flares 20 ticks; then each splinter within 8 blocks of a standing strand's low peg runs up its line and home at
  0.6 block/tick, the rest crawl home at 0.15. Any still away after 100 ticks breaks. She reforms (30 ticks). Each
  splinter broken, by a blow or left away, takes 0.5% of her max health through a `SplitPool`, 12% at most. Only a
  blow or her own call breaks one: never a wall, water or a fall.
- **Phase two** (`MatriarchSwarm`, one attack per 40 ticks; she no longer crawls her web or climbs it, and leaves a wall
  only by shattering):
  - *Shatter-run:* a 1 s `burst` clip while the path lights faintly and its end flares and chimes (`GroundPath`); then
    she streams along it at 0.8 block/tick (round the knot to another strand, up a wall to a strand's low peg, or, 30%
    of the time or with no other strand, down to the floor 4 blocks short of her target) and reforms. The stream hurts
    3.4 (12%) within a block of it; the reform 2.3 (8%) and a shove within 2 blocks. Both pegs of every strand a run goes
    along crack by a tenth of their health.
  - *Volley II:* her volley with two shards more, fired twice 15 ticks apart.
  - *Converge* (at most every 300 ticks): she bursts; 12 shielded splinters run to points round the walls (40 ticks);
    a ring 2.5 blocks across follows one player with a rising chord off by a semitone, and a line runs from every
    splinter to it (30 ticks; the ring locks for the last 10); the splinters fly their lines (6 ticks, 2.8 to anyone
    on one) and she reforms in the ring (8.5 and a 1.5-block shove).
  - On the floor with someone at her fangs, her bite; otherwise her brood. Pounce, venom and web are phase one's
    (Ian's card, 2026-12-03, below).
  - For 30 ticks after any reform she takes ×1.25 from every blow (the plan has it for runs; the converge's reform
    shares it).
- **Splinters:** `SplinterEntity`, drawn from the splinterling's model without legs or back crystal round its tall
  `shard` bone (`SplinterGeoModel`), 1 health, never saved; no bestiary page (a piece of her, not a creature).
- **Classes:** `MatriarchShatter`, `MatriarchSwarm`, `SplinterEntity`; `MatriarchUnstring` (pegs, drops and the drop
  lock, moved out of her entity) and the shared `boss/SplitPool` and `boss/GroundPath`. Modes add SHATTER and
  STREAM; acts add SHATTER, REFORM and BURST. GameTest: `brokenSplintersTakeHerHealth`.

Refined by Ian's cards (2026-12-03):

- **Stances.** Each place she fights from has its own moves, so which strands a group leaves standing decides which of
  her moves it faces. On her web: volley, pluck, restring, drop-bite and brood. Off it, on a wall or the floor:
  pounce, venom spit, web shot and brood, and on the floor her bite. She no longer volleys from the floor or spits and
  webs from a strand (`MatriarchAttacks.fromFloor`, `MatriarchStrikes.fromWeb`).
- **Legs are her grip** (above, under Multipart): four legs gone and she falls, so melee has its own road to Dropped
  beside snapping pegs. The shatter regrows them, so phase two starts whole. Replaces #2096's "no pounce on four".
- **Phase two is the swarm's own:** shatter-run, volley II, converge, pluck, brood, and her bite when you're at her
  fangs (`MatriarchSwarm.start`). GameTest: `fourLegsGoneDropHer`.

- **Fangs and spinnerets break (#2059):** both fangs gone and she can't spit and her bites do half; both spinnerets
  gone and she can't shoot web (`MatriarchBody.fangless`, `dry`).
- **Drops and reveal (#2050):** Splinter Core, Shardglass 5 to 7 (it fills `c:gems/shardglass`, so the Tinkers
  material works) and the Fang at 20%; the reveal scene `splinter_matriarch_reveal` on her arrive clip's 120 ticks.
  First-kill and repeat tables (2026-12-09, #2050): Shardglass 9 / 5 to 7, the Fang 1 / 20%, a chipped Apotheosis gem
  (`splinter_matriarch_gems`) 1 / 50%, 12 topaz beads / 8 to 10 topaz beads, all keyed on `boss/splinter_matriarch`
  (`exile_frontier:first_kill`). Shardglass is now a Tinkers binding and plating material too (Act 2 plating: armour
  2 / 5 / 4 / 1.5, no toughness), its trait **Unbinding** (`exile_tinkers:unbinding`, data): double damage to
  `#exile_tinkers:tethers` (the Tolling Ring's bells, the Orrery's planets) and cobweb (`#exile_tinkers:silk`) cut at
  once. Her pegs and leashed mobs take the double too (2026-12-13, uncompiled: Frontier's `Tethers` asks Tinkers'
  `Unbinding.on`; a hand-to-hand hit only). The armour half (2026-12-13, uncompiled): an effect in
  `#exile_tinkers:holds` (Slowness, Iron's Spells' Rooted and Slowed) laid on a wearer of an Unbinding piece lasts half
  as long. Standing in cobweb is a block, not an effect, and is not halved.
- **Pluck, restring and ridges (#2048, 2026-12-09, uncompiled):** `MatriarchStrands`. *Pluck* (on her web, both
  phases; tried before a volley 40% of the time): she hooks the standing strand whose shadow passes within 8 blocks of
  her target; for 30 ticks it glows from her end outward, glitter falls under it and lies along its shadow, and its
  note bends up (four rising chimes); on the clip's 1.5 s release shards rain down the shadow, 3 blocks wide: 7 (25%)
  to anyone on the top floor under it (a terrace over you takes it instead). *Restring* (on her web, phase one, fewer
  than four strands, two tries a fight, a failed one spent): her spinnerets aim and the wall point sparkles for 40
  ticks, then a new strand with two fresh pegs fires across the widest gap in her web (the bearing, of 24, farthest from
  every standing strand); 5% of her health dealt in the window snaps the line instead. *Ridges*: a snapped strand lies
  along the floor and terraces under it as `exile_frontier:shard_ridge` (`ShardRidgeBlock`: a full block, breaks in
  about 0.45 s by hand, drops nothing), skipping any block a player or she stands in. A converge splinter whose line
  meets a ridge breaks on it; her shatter-run smashes through every ridge on its path. A ridge with no living Matriarch
  within 48 blocks crumbles (it looks every 100 ticks), so the hollow clears after the fight. Drawn with vanilla
  amethyst for now, as her pegs are. Acts add PLUCK and RESTRING (events 83 and 84). GameTest:
  `snappedStrandLaysARidge`.
- **Arena rules, reset and the straddle (#2049, 2026-12-10, uncompiled):** `MatriarchHollow` keeps her hollow's rules
  round her web's centre (synced as `HOLLOW`, so a client digs as slowly as the server allows): 16 blocks out flat, 4
  under the floor to 20 over it. A player's blow or shot from more than 20 blocks out clinks off her and her pegs (her
  slivers and a dull amethyst note). Digging there goes at ×0.05 with her glitter off the block (ridges and placed
  blocks spared). A block a player sets there cracks from 40 ticks and shatters at 100, its item given back. Nobody
  living within 24 blocks for 200 ticks: she heals to full, regrows her legs, goes back to phase one, restrings all six
  strands (`MatriarchWeb.restringAll`) and climbs to the knot; after 2400 alone she leaves and the heart count drops to
  two (`HeartCall.left`). Hollow's seal is anchored at the web's centre. **Hollow straddle** (`MatriarchUnstring`):
  after her first Dropped, a strand snapped under her is caught by her second line (the standing strand nearest her)
  and she crawls onto it; a second snap within 40 ticks drops her. GameTests: `farDamageClinksOff`,
  `placedBlockSours`, `resetsWhenAlone`.
- **Phase three (#2049, #3130, 2026-12-13, uncompiled):** `MatriarchDiscord`. In Dissonant and Hollow, at 25% of her
  health and whole, she screams, the four anchor points of two new strands sparkle 40 ticks, the lines fire across the
  widest gaps left in her web (`MatriarchWeb.gap`), and she holds still to the end of the 60-tick scene. She plays it
  where she stands (on her web, a wall or the floor), not only at the knot. Then phase two goes on with: the *harp
  run* (`MatriarchStrands.harp`, from her web, 400 ticks apart: every standing strand from hers round the web lights
  40 ticks ahead with a note a step higher than the last and falls 12 ticks after the one before; the web plays
  itself, so she fights on through it, and a strand snapped before its turn never falls); the *reform burst*
  (`MatriarchSwarm.reformBurst`: a low ring of light under her through the 30-tick reform, then 16 shards flat at knee
  height for 12 blocks, 4.3 each; a ridge stops them and a jump clears them); and the *brood trail* (two splinterlings
  dropped a third and two thirds along each shatter-run, up to the brood's cap of six). GameTests
  `phaseThreeInDissonant`, `noPhaseThreeInStandard`, `hollowStraddleCatchesHer`.
- **Omen and stagger (#3130, 2026-12-13):** `playSummon` plays her arrival, so her omen shows her coming down her line.
  A leg, fang, spinneret or spire snapped off, and her finisher broken, play `stagger` (0.9 s, event 85) unless a blow
  of hers is winding. Her idle's loop closes with no seam.
- **Not yet:** the straddle's split-leg pose on the model, and her spinning at rest; a redrawn body with more mass
  (#3130's model note); her own finisher clips; the peg's own model and the rest of Unbinding (#2050). Until the hollows land (#3003) she is called by her egg or `/summon` and strings her web where she stands.

## Animations

Server-sent entity events (Frontier's numbers from 70) or synced data; every client sees the same tell on the same
tick.

| Animation | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always | loop 80 | palps twitch, spires sway 2°, abdomen breathes |
| walk | limb swing | loop 16 | her crawl: legs in two alternating sets of four |
| arrive | event 70 | 120 | drops on silk, legs unfold, spinnerets fire six lines |
| volley | event 71 | 20 + 10 | abdomen rears 30°, spires light, then a jolt per shot |
| pluck | event 72 | 30 | a front leg hooks the strand and draws back, releases at 30 |
| drop_bite | event 73 | 25 + 8 + 12 | legs fold, silk pays out, lands, fangs snap |
| bite | vanilla 4 | 12 | fangs close |
| dropped | event 74 | 80 | on her back, legs kicking, then rolls upright |
| lay | event 75 | 20 | abdomen dips, a sac on a silk drop |
| burst | event 82 | 20 | her cracks crackle and glow, and she bursts on the last frame (a shatter-run's and the converge's tell) |
| stagger | event 85 | 18 | struck hard (a limb snapped off, her finisher broken): she jolts back, legs splayed, and gathers herself |
| shatter | event 76 | 120 | at the knot: legs splay, cracks spread, burst at 120 |
| reform | event 77 | 30 | the shatter run backwards: thorax, head and abdomen fly in tumbling along the burst's lines and lock low on the ground (by tick 9); the legs grow out folded, unfold front pair first and push her up, feet kept on the ground (ticks 9 to 21); the spires grow from their roots, she settles once and flicks her fangs; at rest by tick 29 |
| restring | event 78 | 40 | spinnerets aim at a wall point, line fires at 40 |
| death | vanilla 3 | 60 | legs curl in, spires snap off one at a time, core window dims |

## Attacks

Damage is a share of an on-band player's health. Rung 2 tells are 20 to 40 ticks. Every tell has a sound (volume
3.0, so it carries from behind). The scheduler (below, under Difficulty and fairness) caps what can land at once.

**Snapping (the verb, all phases).** A peg has 6% of her max health. A snapped peg drops its strand with a twang:
the strand whips down and lies as a **shardglass ridge** (1 block high and wide) along the floor and terraces
beneath it, skipping any block a player stands in. Ridges block her shards and her swarm's lines, can be jumped,
and break in half a second by hand. Snap the strand she is riding and she is **Dropped**: she falls, takes 5% of her
max health, lies on her back for 80 ticks taking ×1.5 damage, then scrambles to the nearest wall. She can't be
dropped again for 300 ticks (she clings to the wall, shown by her legs gripping the stone).

### Phase one: the web (100% to 50%)

She dwells on a strand 80 to 140 ticks, then crawls by strand, knot or wall to another. One attack starts at most
every 50 ticks. Her moves depend on where she is (Ian, 2026-12-03): the web's below, then the walls' and floor's. Every
strand a group snaps moves more of the fight to the second table.

**On her web**

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Shard volley | rears, spires light, rising glass chime, 20 ticks | five crystal shards in a 10° fan at one player, 1.0 block/tick | strafe out of the fan; get a ridge or terrace edge between you | 12% per shard, two at most |
| Pluck | strand glows from her end outward, a thin sheet of glittering dust falls under it, the strand's note bends up, 30 ticks | shards rain down the whole strand's shadow, 3 blocks wide, on floor and terraces | step off the dust line; fewer strands, fewer lines | 25% |
| Drop-bite | she stops, a silk line pays out, a shadow ring 2.5 blocks across under her target, 25 ticks | she drops onto the ring and bites; then stays on the floor 60 ticks before climbing | leave the ring; then it is the melee window | 30% in the ring, 1.5 block shove |
| Brood | lay animation, a sac drops on silk and pulses, faster near hatching, 100 ticks | three splinterlings hatch (cap six alive) | pop the sac (one or two hits) | splinterling bite 5% |
| Restring | spinnerets aim, the target wall point sparkles, 40 ticks | a new strand and two fresh pegs, only when fewer than four strands stand, twice per phase | deal 5% of her health during the 40 ticks and the line fails | none |

**Off her web** (a wall, the ceiling or the floor: cut down, Dropped, or with no strand standing)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Pounce | crouch, a ring 1.5 blocks across under her target, 22 ticks | a leap of 4 to 14 blocks into the ring; she stays down 40 ticks | leave the ring; then it is the melee window | 25%, 1-block shove |
| Venom spit | head rears, fangs flare, 21 ticks | a glob at one player; a puddle 2 blocks across for 6 s | sidestep the glob, step out of the puddle | 11% and Poison 3 s |
| Web shot | abdomen curls under, 21 ticks | a glob that lies as a web patch 2.5 blocks across for 8 s | sidestep; walk round the patch | none; Slowness II in it, never a root |
| Bite (floor) | a ring before her fangs, 20 ticks | she lunges into it | step out of the ring | 21% |
| Brood | as on her web | as on her web | as on her web | 5% |

**Her grip.** She holds on with her legs. Each breaks at 3% of her health; with four gone she falls as from a snapped
strand and stays off her web and walls until the shatter regrows them. Snapping pegs and breaking legs are two roads
to the same Dropped: ranged players and terrace climbers take the pegs, melee takes the legs.

### The shatter (the transition at 50%)

Shown telegraphs still land; no new ones start. She runs to the knot (up to 60 ticks), every strand tightens and
the hollow's hum climbs a fifth, cracks race over her (60 ticks, invulnerable), then she bursts into 24 splinters
that pour down every strand and wall. For 200 ticks they scatter and skitter (harmless, 0.25 block/tick, one hit
each); each one killed takes 0.5% of her max health. Then the knot flares (20 ticks) and the rest stream home: fast
along standing strands (0.6 block/tick), slowly down walls (0.15). Any still away after 100 ticks dies, and counts.
She reforms at the knot (30 ticks). At most 12% comes off this way, and an unstrung web gives the swarm only slow
wall routes home.

### Phase two: the swarm (50% to 0%)

She no longer crawls; she moves by shattering. One attack starts at most every 40 ticks. Her moves are the swarm's
own, plus her bite when you're at her fangs; pounce, venom and web shot stay in phase one, so the shatter starts a new
fight (Ian, 2026-12-03).

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Shatter-run | cracks glow and crackle 20 ticks; the destination node flares and chimes, the path lights faintly | she bursts into a stream that runs the lit path (a strand, a wall, the floor) and reforms there, breaking any ridge it crosses (3 blocks of it); each run cracks that strand's pegs by 10% | stay 1 block off the lit path; wait at the destination, she takes ×1.25 for 30 ticks after reforming | 12% from the stream, 8% shove at the reform |
| Shard volley II | as phase one, 20 ticks | seven shards in a fan, fired twice 15 ticks apart | ridges are cover now | 12% per shard, two at most per fan |
| Converge | she shatters fully; 12 splinters run to points round the walls (40 ticks); one player gets a ring of blue-white dust 2.5 blocks across and a rising discordant chord; a thin line is drawn from every splinter to the ring, 30 ticks; the ring's place locks 10 ticks before landing | the splinters fly the lines and she reforms in the ring | the marked player runs out and away from the group; others step off the lines; a ridge on a line stops that splinter, taking 1% of her max health | 30% in the ring, 10% on a line |
| Pluck | as phase one, tell 25 ticks | as phase one | as phase one | 25% |
| Brood | as phase one | four splinterlings (cap six) | as phase one | 5% |

**Arena change.** Phase one's snapped strands are phase two's cover, and every shatter-run frays the web further,
so late in the fight she runs walls and floor, where her paths are easy to read. With one strand or none, pluck
stops and she lives on the walls.

### Phase three, Dissonant only (25% to 0%)

A 60-tick scene: she screams at the knot and fires two new strands (anchor points sparkle 40 ticks first). Phase two
continues, plus:

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Harp run | every strand lights in the order it will fall, each 40 ticks ahead, one note per strand | every strand plucks in turn, 12 ticks apart | read the order; stand where a curtain has already fallen | 25% each |
| Reform burst | the reform animation, plus a low ring of light at her feet, 30 ticks | 16 shards fly out flat at knee height, 12 blocks | stand behind a ridge, stand beyond 12 blocks, or jump it | 15% |
| Brood trail | none of its own | each shatter-run leaves two splinterlings (cap six) | kill them as they land | 5% |

## The memorable moment

**The shatter.** At half health she climbs to the knot, the whole web goes taut and sings one chord, and she bursts
into two dozen glittering splinters that pour down the strands like beads of light. For ten seconds the group hunts
them across the bowl. Then the knot flares and every survivor races home, and the group watches her rebuild leg by
leg. How much of her comes back depends on how they unstrung her: a web they cut down leaves the swarm crawling the
walls, and they catch it there. The second story players tell is the first time someone snaps the strand she is
riding and she crashes into the middle of the group.

Built from the shared split-pool primitive (her health shared with the fragments), the rail graph (routes home and
their speeds) and the reform animation (keyframes only, no new geometry).

## Difficulty and fairness

**Scheduler.** One shared attack scheduler, the same for every boss: at most two attacks land in any 20-tick
window; never two on the same player within 15 ticks; an aimed attack (drop-bite, converge) never places its ring
within 3 blocks of a curtain landing in the same 10 ticks; and after any hit of 25% or more a player has 20 ticks of
grace from her and her brood. From full health, nothing she can combine in 40 ticks deals more than 60%. No stun,
root or pull anywhere in the fight; the drop-bite shove is 1.5 blocks.

**A first attempt** (on-band four, Act 1 gear): the group snaps pegs at random, often the ones nearest, leaving the
strands over the floor centre. Deaths come from a pluck curtain falling on a player working the terrace under its
strand, a drop-bite ring ignored while someone fights a peg, and in phase two a marked player running into the
group for a converge, with no ridges to block volley II. A group that leaves splinterlings alive loses on attrition.
Expected result: a wipe between 40% and 25%.

**Mastery.** Snap the strands over the floor first to build cover; keep two far strands so her routes are known;
snap the strand she rides twice in phase one (about 20% of her health in drop windows); kill 16 or more splinters
in the shatter; lead converges across ridges. A skilled four finishes in about 110 s and takes about a third of the
damage of a first attempt.

**Why each death reads as yours.** Every lane she can hurt you in is a strand you can see, and you chose which
strands stayed. Every tell is shown in the world where it lands (dust lines, rings, drawn lines) with a sound; the
hit area is the drawn area plus 0.3 blocks at most; no attack comes from a place you couldn't see coming without a
chime first. Melee gets drop windows and reforms; ranged gets the high pegs and the knot; nothing only punishes one.

**The hardest combination:** in phase three, a converge on you while a harp run is lighting and volley II is
charging. Way out: the scheduler keeps your ring off the next curtain lines, so run perpendicular to the lit strands
into a lane that has already fallen, and put a ridge between you and the volley. A full Adrenaline meter (on in Dissonant) turns the next roll into a burst through any one of the three.

## Adds

| Add | What it does | Model | Cap |
| --- | --- | --- | --- |
| Splinterling (brood) | crawls the floor and walls, bites legs; 10 health raw | body 6 × 4 × 7, head 4 × 3 × 4, back crystal 2 × 3 × 2 (glow), 8 legs 1 × 1 × 6; 32 × 32 sheet; hit box 0.7 × 0.45 | six alive |
| Splinter (fragment) | the shatter and converge pieces; harmless while scattered; one hit; dies into her health pool | the splinterling model without legs, crystal 3 × 5 × 3; same entity, `FRAGMENT` flag | 24 |
| Egg sac (not living) | hatches brood after 100 ticks | sac 8 × 10 × 8 translucent, inner glow 4 × 5 × 4, silk 1 × 6 × 1 | two at once |

Splinterling bites hit the legs (Exile Core's body system); curtains hit head and arms; shards hit the torso, so a
healer's limb wards have a job.

## Resonance modes

- **Dissonant:** phase three at 25% (above). Drop: **Snapline**, a Tinkers modifier for bows and thrown blades
  found nowhere else: a shot that hits a block strings a line from it to the nearest enemy within 4 blocks, holding
  it 40 ticks (bosses: slowed 30% instead). Guaranteed on the first Dissonant kill, 25% after.
- **Hollow:** the arena seals, and she learns: **drop her once and she straddles.** After her first Dropped, she
  rides two strands at once (legs visibly split across both), so bringing her down takes snapping both within 40
  ticks.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| Splinter Core (opens the Harmonizer and Shardglass parts; it hums, so its tooltip and lore say so) | 1 | 1 |
| Shardglass, Tinkers binding and armor material. Trait **Unbinding**: a Shardglass binding deals double damage to anything that tethers or shields another creature (her pegs, the Tolling Ring's bells, the Orrery's planets, leashed mobs) and cuts cobweb and silk at once; Shardglass armor halves holds on you (webs, roots, pulls, slows) | 9 | 5 to 7 |
| Trophy: the Splinter Fang, a Shardglass small-blade part with its own model | 1 | 20% |
| A Dissonant gem (Apotheosis) | 1 | 50% |
| Beads | 12 topaz beads | 8 to 10 topaz beads |

Her death sets `boss/splinter_matriarch`. On the first kill the cocoon hanging under the knot cracks and the
Gemcutter climbs out (the roster's "found bound in the Dissonance"); the web falls and its ridges fade after 60 s.

## Sound

All `exile_frontier:boss.splinter_matriarch.*` unless named otherwise.

| Event | What it's like |
| --- | --- |
| ambient | glassy chitter over a low sour hum |
| hurt / death | crystal cracking / a long crack, then spires dropping one by one |
| arrive | a chord rising, then silk zipping six times |
| volley_charge / volley_fire | rising glass chime / sharp glass spits |
| pluck_warn / pluck | a string note bending up / a harp twang and a hiss of falling glass |
| drop_warn / drop_land | silk paying out / a heavy thump and a bite |
| dropped | a crash and glass skittering |
| shatter | the web's chord swells, then a burst like a dropped chandelier |
| reform | the burst played backwards |
| converge_mark | a discordant chord rising on the marked player |
| restring | a silk line firing and catching stone |
| `peg.hit` / `peg.snap` | a clink / a loud twang and a whip |
| `splinterling.skitter`, `egg_sac.pulse`, `egg_sac.hatch` | small glass legs; a soft throb; a wet crack |
| `discord_heart.chime` / `discord_heart.break` | a sour bell at a distance / a chord breaking |

## Build plan

**Classes** (`boss/matriarch/`, each under 600 lines):

- `SplinterMatriarchEntity`: phases, synced data (`PHASE`, `ORIENT`, `CRACKING`, `STRAND`), boss bar
  (purple, notched 12), Resonance hooks, death flag. Attacks live in `MatriarchAttacks`, the web in `MatriarchWeb`.
- `MatriarchWeb`: six strands over the shared rail graph; peg placement by raycast from the centre; posts when walls
  are missing; ridge placing; fray.
- `StrandPegEntity` (a shared weak-point), `SplinterlingEntity` (brood and fragment), `EggSacEntity`,
  `MatriarchShardProjectile`, `ShardRidgeBlock`, `DiscordHearts` (SavedData counter; the heart block itself is #13's).
- Client: `SplinterMatriarchModel` and `Animations` (typed `HierarchicalModel`, `Keys` builders from
  `claude/frontier-art-14`), `SplinterlingModel`, `StrandPegModel`, `EggSacModel`, `StrandRenderer` (leash-style
  ribbon), glow layers.

**Data:** `data/exile_frontier/exile/boss/splinter_matriarch.json` (every tell, period, damage share, cap and the
scheduler budget, so tuning is data); loot tables for the kill and the Dissonant extra; bestiary pages for the
Matriarch and the splinterling; `tools/bestiary/species.csv`: a new genus *Vitraranea* (Animalia, Arachnida,
Araneae, Vitraraneidae), the Matriarch *Vitraranea dissona*, the splinterling a form of her species; both in
`BestiaryCheck.LIVING`.

**Shared boss primitives** (a `boss/kit/` package, so the Matriarch's class stays thin and later bosses reuse them;
the built four can move onto them one at a time):

- `BossTelegraph`: shape (circle, line or capsule, ring with gaps, cone), ticks, sound, particles; lands exactly as
  shown; capsule hit tests for strands and lines.
- `AttackScheduler`: cooldowns plus the landing budget and per-player grace above.
- `BossArena`: centre, radius, the far-damage clink rule, placed-block souring, mining hum, reset, Hollow seal hook.
- `BossPhases`: synced phase, transition scenes with invulnerability, "shown telegraphs still land".
- `MultipartBoss`: `PartEntity` hit parts that follow model bones.
- `RailGraph`: nodes and edges with per-edge speed; the Arc Tyrant riding lightning between spires wants the same.
- `WeakPoint`: a breakable linked entity with crack stages (pegs now; bells and planets later).
- `SplitPool`: a boss health pool shared with fragment entities (the Ooze Regent's shed slimes want it too).

**GameTests:** a snapped peg removes its strand and lays a ridge that skips a player's block; snapping her strand
drops her (×1.5, 5%, 300-tick lockout); damage from beyond 20 blocks is ignored; a placed block shatters at 100
ticks and returns its item; killing N fragments in the shatter removes N × 0.5% (capped at 12%); the scheduler never
lands three attacks in 20 ticks over a 6000-tick soak with four fake players; no telegraph in the data file is under
20 ticks; phase three only in Dissonant; Hollow straddle after the first drop; reset after 200 ticks alone.

**Scaling.** Solo base 200 health raw (before Exile Core's level multiplier, ×1.62 at level 12), so 650 for four players (code holds 360 solo, 1,170 for four; tuned in playtest). One player:
200, brood cap three, converge and volley on the one player, two attacks never land within 30 ticks. Eight: 1250
(×6.25), eight strands, two converge marks at least 8 blocks apart, two volley targets, brood cap eight. Pegs stay at
6% of her max health, so they scale with her.

## Open questions

**Confirmed by Ian, 2026-12-03** (question cards; they were defaults from 2026-11-29, #566):

- Arena: a fixed terraced heart-hollow at every Discord Heart (needs #13's worldgen).
- Shatter payoff: killed fragments take her health, up to 12%.
- Shardglass role: Unbinding (x2 against tethers and shields, holds halved).

The questions as the planning pass left them:

1. **The arena.** (a) A fixed heart-hollow structure at every Discord Heart (this plan: tuned terraces and peg
   heights, needs #13's worldgen), or (b) she strings whatever chasm the third heart sits in (no structure, but peg
   reach and fight shape vary).
2. **The shatter's payoff.** (a) Fragments killed take her health (this plan, up to 12%), (b) they only delay her
   reform (time, not health), or (c) survivors heal her back.
3. **Shardglass's one role.** (a) Unbinding: double damage to tethers and shields, holds halved on you (this plan,
   ties to her verb and to the other bosses' shield adds), or (b) a burst cap: armor that turns any hit over 30%
   into 30% at a durability cost.
