# Issue sweep of 2026-12-13 (drive to zero open issues)

Ian: "make a goal out of getting down to zero github issues as rapidly as possible", "fan out subagents". Three waves of ten subagents each worked the open issues from a cloud checkout of `main`, with no Gradle: **everything below is landed uncompiled and unseen in play**. Open issues went from 562 to 259 (107 of those carry Antigravity's `antigravity` label and were not touched).

## Where things stand
- **Play checks:** every issue the sweep closed with code on main has a line on [#3450](https://github.com/cybersicilian/exilecraft/issues/3450) or says what to check in its closing comment; 30 play-check-only tickets were folded into #3450 (Ian's choice). Older trackers: #3091, #2489.
- **First compile is the big risk.** Roughly 250 commits of Java never met a compiler. Named risks: the `EnderDragonPhase.create` invoker mixin (required), `EndPlatformFeature`/`SpikeFeature` signatures, `WitherSkullBlock.checkSpawn` and `WitherBoss.isPowered` targets (#2295, #2293); two blind Create drill mixins (#3295); `ToolRustMixin` is `require = 0` (#982); the `PlaceSync` codec (#2843); the Forged stream codec and `MarkedModels` (#2912); Vampirism's `VulnerableRemainsDummyEntity` name (#3161); Iris class names in the portal pipeline mixin (#1611).
- **Golden histories are stale** (diplomacy, deeds, envoys changed them; they already diverged): #3456.
- **Follow-ups filed for unbuilt leftovers:** #3453 (Escapement, Wyrm, Arc Tyrant), #3454 (Afterlight and Reach bosses), #3455 (boss materials and wiring outside Frontier), #3456 (story and realm), #3457 (stale generators and checks).
- **Label `claude`** marks issues a Claude session holds; Antigravity skips them and sweeps unclaimed issues oldest first. Remove the label when dropping one.
- **Ian's calls** (about 60, each with options and a recommended default) are being imported into the "Your calls" table of the drive-to-100% dashboard; agent defaults taken are all in `docs/progression/DESIGN-CALLS.md` (sections dated 2026-12-13).
- **Only on Ian's Mac, not on GitHub:** #1515 gem staff (branch `ej/20261211-033830-cc8edd`), #3422 crime banner (6ba2629708), #3423 padlock chains (4931fa4968), the perf half of #3439 (42aa89d4).
- **Blocked on pack jars** (not on the cloud machine): #735, #3398, #2739, #3202, #1577, #958, #935 bee-proof, #2952, #2782 ids, #731-#733, #3261, #3262, #567, #1836, #2231.
- **Shared frames added:** `boss/layer/` in exile-frontier (a fight laid over a mob that is not ours; `LayerFights.kind`); `tools/multiblocks/formed_models.py` (every formed machine's model, 203 files); `FormLook` `body`/`dress`/`slide`; `parts/WalkableBody`; `tools/textures/metal_family.py`.
- **Gotchas learned:** `tools/git/land.py` flags deliberate deletions as "behind main" (read its list, then `--behind-ok`); `gen_systema.py` and `gen_dyes.py` have no help mode (any invocation regenerates); `build.py --write` without a content index cannot regenerate the per-family ledger JSON; exile-core's `en_us.json` does not round-trip through `json.dumps` (add lines as text); `git add` by glob swept other sessions' files into commits twice (be530c81f8, a448951579: content correct, attribution off).

## Per-lane notes (closed, left open, leftovers)

### art
```
closed 10: 1145 1425 1508 2070 2200 2294 2548 2649 2656 3344
commits: 7fd2a7e7df a72763f8f8 90128e8642 f8677c3dc6 aa810b71a2 313b9dd80e 319e9dda5f dcfe75c89c
DOABLE WITHOUT ART QUOTA (wave 2): formed-machine cuboid JSON models on existing era sheets: #2550 #2596 #2628 #2634 #2693 #2727 #3118 #3210 (+#2632 formed look, #2773 formed RBMK look); see models/formed/, exile/multiblocks/<id>.json "model", tools/multiblocks/look_check.py --check
code-big, art done: 958 (tie/step variants registration M) 1781 (month model switch M) 2339 (crank BER S-M) 2380 (End tiles block set M-L; ian call rec register+Nullscape) 2912 (profile part variants M) 2529 (L) 3059 (L; ian rec fangs/eyes as Wearer parts only) 2050 armour half S; 2622 GameTest S
play-only: 1794 2710
real art owed (creatures/sprites): 268 1480 1484 1514 1733 2183 2274 2384 2522 2646 2648 2659 2660 2700 2770 2785 2793 2837 2941 2995 3162 3281 3323 3355 2050peg 2622 2773blocks
ian: 1245 music anchors (rec Ian makes in Suno)
stale generators: gen_research.py (12 files), master_list.py (102 pages), gen_systema.py, art_queue.py (#2851 no entry)
```

### ian-calls
```
closed 39 of 52. commits incl 9620f20ff4 9bc773bcfc f348748961 62c4413636 974e491c6f b92aa629c7 dfb2b4fae3 079d497c59 bc7f5c9811 c8f7e3aa5d 6a98b8cff8 (DESIGN-CALLS sweep) 76f2702d86 (HANDOFF)
open: 267(play: ship Oritech fork jar, rec yes next build) 304(big) 567(play) 667(big small, needs jar index) 780(ian: Claude Doc sync; rec repo copies are source of truth) 1809(big) 1971(ian: Skald laws L1-L6,L10-12; rec keep all, L1 comment) 2068(big) 2782(big small w/ jar index) 2952(art golem skins) 2982(waits #557) 3068(play) 3206(play: needs seed 2027 export)
defaults Ian may overrule: #56 guardians cut, #871 no Oh My Meteors (meteor cat goes, against his 30 Nov note), #2975 budget 1.25, #2777 SCRAM stays, #2950 Kaplan off Recurrence, #1964 Maserrinth open, #233 Hollow Star fixed
todo lead: run tools/progression/build.py --write and commit regenerated cuts.md, map/ledger.json, map-data.json, mob_levels/ledger.json once magic.csv edit lands
play-check: 56 79 233 448 1529 1673 1774 1964 2156 2454 2497 2694 2721 2845 2854 2950 2975 3153 (details in report)
```

### plain1
```
commits: f87436a9db (#260) 1f8ff8d467 (#1322) 542a02c96b (#623) 378e0dd6db (#935 partial) 4561e5f537 (#1114)
closed (23): 240 260 265 321 623 1056 1057 1060 1114 1196 1322 1399 1454 1470 1509 1511 1512 1513 1546 1607 ...
play-only open: 1562
big: 475 683 735 982 1108 1123 1175 1420 1428 1472 1478 1576 ; 935 bee-proof left
ian: 1515 gem staff commits only on Mac branch ej/20261211-033830-cc8edd (rec push from Mac); 768 Botania snapshot (rec accept pinned 457-SNAPSHOT, close); 1386 C14 extractor bit (rec keep diamond); C18 implant crystals (rec overcharged crystal every tier); locator eyes (rec ring is gate); Luck (rec silver keeps); duratium verb (rec late machine frames only); 935 bee-proof (rec build after reading jar)
play-check: 240 260 265 321 623 935 1056 1057 1060 1114 1196 1322 1399 1454 1470 1509 1511 1512 1513 1546 1607 (details in agent report)
art: 935 respirator modifier icon; 1056/1057/1060 textures (#3281)
notes: check_ids.py 8 problems (icons on cut minecraft:barrel/chest/crossbow, pickling crock icon, the_sift dimension)
```

### plain2
```
closed 8: 1611 1661 1663 1667 1669 1670 1766 1961
commits: 364f0470e8 7f50e8ed29 8018e73cb2 edd0818720 1f460b6b5f
play-only: 1836 2231
art: 2056 2062 2202 ; 1961 acolyte look
ian frozen (Dec 11 "kept open, not worked"): 1915 1919 1920(rec close completed, rumour piece -> #3168) ; deferred until base seen working: 2239 2240 2242 ; 1766 leftover celestech:stellar_alien page (rec remove)
big: 1656(M-L) 1660(L) 1674(L) 1699(M) 1899(M) 1916-1918(L) 1927(L) 1942(XL) 1970(M, bun available) 2094(umbrella) 2138 2158 2223(XL) 2232(XL) 2280(L) 2281(L)
```

### plain3
```
closed 17: 2311 2312 2313 2346 2482 2490 2507 2725 2843 2851 2867 2873 2928 3003 3036 3079 3094
commits: 21bb24e196 288dfafe36 3206281940 fedde33ba0 45923b9c93 30fee0dd9e 39ee2730af fda4ee31e5
play-only open: 2489(tracker itself) 2853 2866 2919 2993 3010
big: 2324 2328 2331 2337(machine shop, design in report) 2961 2962 3000 3002 3093
art: 2344 shell templates; 2967 worn implant models; 3093 repaint; 3094 Selenarch remodel
ian: 2314/2315/2316 frozen CK3 (rec close not planned, design kept in docs/plans/ck3-layer.md); 3002 Chiavellite verb (rec key/lock)
notes: perk_guides.json stale Fuse Trail entry; magic.csv lines 182-183 malformed (14/16 fields); tracked .pyc files; ledger outputs need regen
play-check: 2311-2313 goldens; 2346; 2482; 2507; 2725; 2843 (PlaceSync codec likeliest compile failure); 2851; 2867; 2873; 2928; 3003; 3036; 3079; 3094
```

### plain5
```
commits: c46a48c7cf (#3209) dbc0f5f9bb (#3202 part) 6124fecb52 (#3158)
closed: 3155 3157 3158 3164 3167 3171 3181 3197 3209 3220 3222 3228 (+1)
play-only open (fold): 3203 3204 3219 3230 3233
play-check for closed: 3155 DelveRisingGameTest; 3157 finisher clips; 3158 StoryHallsTest/DelveGateGameTest; 3181 dyed accessory; 3197 AnnalSeatsTest; 3209 trial chat; 3202(open) run sift_city_centres.py on Mac
big: 3161 3163 3168(claimed elsewhere) 3169 3182 3194 3199 3200 3201 3208 3214 3221 3223 3224 ; 3202 needs Mac jars
ian: 3164 laws K1-K8 (rec K2 only); 3165 waist freeze (rec hold); 3166 dual-run (rec cargo build only, local replay); 3185 Java vs vectors (rec call core via annal-jvm); 3186 bottlenecked lines (rec keep rule, close); 3189 signing (rec keyed BLAKE3); 3201 Hollow counter (rec keep)
art: 3161 mother sprites/Gloamroot; 3199 mirror pane etc; 3200 overlay, Nullium; 3201 Gravewax, Register
new issue needed: ported mods (hbm-ntm, terramity, satiscraftory, monster-expansion, celestisynth) send action-bar lines dropped by ActionBarMixin
```

### plain6
```
closed 26: 3247 3249 3250 3251 3252 3254 3255 3259 3260 3265 3280 3282 3284 3290 3318 3321 3327 3328 3329 3330 3334 3336 3354 3356 3358 3367
commits: 81ff6ef06a 7b382b12cb 974e30fb00 519d0e0b78 a7900b2745 324fb31629 0b4b52b84a ec2062ad01 a036d2a4a9
play-only: 3253 3317
art: 3285 (357 artifact parts) 3247 icons 3255 lab model 3318 Spring House formed model
ian: 3289 Jev artifact names (rec cut)
big: 3261 3262 (need upstream Terramity jar on Mac) 3264 remainder (~2d) 3295 (1d + sprite) 3324 (2d) 3340 (in-game authoring) 3353 (waits #3166)
defaults: #3329 elders full workers; #3334 wall kick straight up; #3264 FORK calls
```

### plain7
```
closed 21 (+3437 by another session): 3368 3369 3386 3387 3396 3403 3409 3411 3412 3428 3429 3434 3435 3436 3438 3439 3440 3441 3442 3443 ...
commits: 6874973050 d0c6f76888 36efb04c29 4f681f0027 d53cdfc16c a8260c4804 2bd1dc67ae 0506598ec1
open big: 3372 3380 3398 3415 ; 3383 (block+art) ; 3431 (fortress/End city)
art: 3383 selenite block + gypsum icon; 3391 dart trap/warding eye (queue row 3.4)
ian: 3422/3423 commits 6ba2629708, 4931fa4968 (and 42aa89d4) not on GitHub -> push from Mac (rec); 3433 fishing minigame bar vs world cues (rec replace with bobber dips after client session); 3431 Wither altar (rec keep YUNG's Better Fortresses, rebuild only End city)
no-issue leftovers: Star Tomb robbers' dig tunnel + Starwatch chart page; TownPlan per-layout memo (lost half of 42aa89d4)
todo: build.py --write for 3 stale generated files
play-check: 3368 3369 3386 3387 3396 3403 3409 3411 3412 3428 3429 3434 3435 3436 3441 3438 3439 3440 3442 3443 (details in report)
```

### playtest
```
commits: 563705e682 (#2677) 056c48d840 (#3020) f6b8f2ebf5 (#2739)
blocked(play) only, candidates to fold into play-check tracker: 986 1346 1408 1483 1489 1580 1596 1686 1790 2165 2241 2367 2532 2677 3020 3070 3322 3332 3337 3343
big (code remains): 731 732 733 1172 1255 1256 1577 1698 1842 2049 2065 2069 2161 2326 2717 2737 2999 3001; 2739 (Vinery barrel refill left)
ian: 984 (lead glass: rec drop), 2531 (bio-fossils in dig sites: rec leave out; Prehistory dimension: rec cut all)
notes: 1172 Sour Moon -> fold into #3003; 3343 walk.py --check exits 2, gen.py --check one stale lang file; DESIGN-CALLS.md had another agent's uncommitted edits
art: 984 lead glass; 1842 works models; 2065 whirligig+shots; 2999/3001 sprites; 731-733 boss layers
```

### w2-annal
```
closed 2: 3214 1970. commits 71d45465eb b41317fdec a4d3c149e1. cargo test 174 pass.
open: 3208 (item 2 needs #3166 socket + Gradle) 3353 (waits 3166) 3169 (5ms check FAILS: p99 26.4ms; ian call: row marks -> rec derived file beside each segment) 2326 2158 3182 3122 3123 3194 3163(tracker) 3168(other session)
ian: 3169 row marks (rec derived file); draft laws M6-M9, S5, S7 (rec accept)
note: cargo test --test golden in libs/exile-sim/rules already fails on main for 7 fixtures (unverified)
```

### w2-bosses1
```
closed 6: 2069 2049 3130 2065 2737 2717
open w/ comment: 3096 3093 3095 (slag wave stays until plan 07 replacements built together) 3099 2094
blocked: 2161 (waits #2962 solver) 731 732 733 (Aether jar) 3380 (ian: which boss Starborn first, rec Mossback; Starborn parts, rec one shared "Starborn plate"; how called, rec automatic after Seal broken)
```

### w2-bosses2
```
closed 3: 3221 3224 3223. commits 760859327f 3721c193ae fe59a85a06 5bfae5c12f
slices, open: 3112 3199 3151
untouched (each L): 3200 3201 3111 3113 3144 3145 3146 3147 2999 3001 3000 1942 3161
leftover no issue: Wakesteel, the Rewake, Pod Log last entry (from #3223)
todo lead: tools/advancements/gen.py stale (6 files); regen ledger map outputs
art: archon_key sprite placeholder; Cold Room pod/ice-glass stand-ins; echo bell look; archon sounds
```

### w2-epics1
```
closed 16: 157 182 316 668 1257 1390 1403 1418 1442 1517 1553 1570 1610 1634 1648 1649
open: 54 (L, needs Complicated Bees API; file per-kingdom children) 381 (L, Sable API) 705 (M-L) 734 (XL four Meridian Keeper fights) 810 (L, depends 54) 1501 (slice bef362250a; remaining forgery papers, tax evasion, GameTest, perk audit) 1716 (waits 1660) 1722 (XL Skald P2-P7, no child issues) 1732 (slice ab3bd16502, waits 1660)
notes: stale Reach-gate text in ladder/power.json l224, matrix/exile.json l363; gen_skills_niche.py --check fails on main (~100 files); master-list exile_commons.md not regenerated
art: forged_paper icon; livestock coat skins
```

### w2-epics2
```
closed 14: 1756 1770 1992 2112 2233 2266 2296 2369 2421 2527 2533 2536 2537 3025
open w/ slice: 2074 (7c2a743182) 2375 (b2c5e142f0) 2487 (b9226e4925) 3078 (3ddb1d400f)
open big: 1826 (113 metal family members; generator, needs vanilla jar for recolour) 1838(art) 2265 2267 (weeks) 2292 2293 2295 (vanilla boss reworks) 2325 (needs gradle fixtures, waits #2324)
ian: 2074 coupling cover (rec yes, applied in plan); 3078 Hundredcar drop opens nothing (rec trophy); 2375 store size/jack slot (rec 63 kinds, Curios head); 2487 automata Systema (rec maker's mark outside Systema); 2292/3/5 route (rec layers on vanilla entities)
art: 1838 set 2 models; 1826 textures; boss rigs; 2487 11 forms; 2527 bombs placeholder
```

### w2-formed
```
closed 11 (913bebfd03): 2550 2596 2628 2634 2693 2727 3118 3210 2632 2773 2614
play-check: compile exile-core, FormGameTest; form each machine in client (rotations, mirrored kilns, plates, slide motion, dressings, fluid level keys brine.amount etc, perf of big models)
art owed: 2614 trip hammer sound + forge_spark sprite; 2773 all hbm rbmk_* textures/models + rod/tritium sprites; 2632 hydroponic tray; per-machine sounds/particles; era-sheet tiles (glass, water/brine, grain, fish, milk, fodder, carcass, Mill fire, latex)
ian: generated cuboid models as the look (rec keep, sculpt hero machines only); loom/cauldron era (rec Foundry as built); latex racks plain fences (rec leave)
```

### w2-gear
```
closed 9: 1809 3295 3002 667 982 3383 2050 2622 1175
open: 304 (smeltery half needs Tinkers jar) 2337 (L, not started) 2912 (M) 958 (needs jars) 2339 (crank renderer S + test) 935 (bee jar) 2782 (ian: thorium road, rec by-product; ids need jars) 2952 (jar+art) 1123 683 3264 (not examined)
ian: 2782 thorium; 304 trip hammer forges flaws in (rec as now)
art: sewing table faces; carbide head sprite; chiavellite sprites; selenite/gypsum; peg model; flail/repeater; respirator icon
```

### w2-systems
```
closed 3: 3120 1108 2331
slices: 3059 (27f006f672) 2223/2232 (ffeb6874f3; pool 1368/1999, 116 new perks deferred until verbs coded) 1656 (49ddc5b1bf pure half)
untouched: 735 3398 2739 3202 (need jars) 2138 1255 1256 1842 2962 2961
```

### w2-towns
```
closed 3: 1899 1916 1917. commits fa8eb118f2 3df243aaf4 428283a088 37116dfd93 5da81efa32
slices, open: 1918 (envoy M left) 3135 (needs 1660) 1420 (banners, boundary stones) 2324 (L) 2280 (M counter wiring)
untouched: 1660 (L; unblocks 1698 1699 3135 1716 1732) 1698 1699 3121 (M) 1472 (M) 3340 2281 (L) 1428 (L); 1927 frozen CK3 C7 (ian, rec keep frozen)
known failures on main: cargo --test golden 7/9 fail; econ::life dawn test fails; bug: death at turn 0 reads alive (ledger.rs) - no issue filed
```

### w2-world
```
closed 8: 2380 1172 3415 1478 475 1781 1576 3431
slices: 3372 (dcb9cefd84, off; ian call latitude: rec keep Wake temperate, move snow act biomes to Outlands) 2328 (d2bb644e5b) 3324 (f973997ae7)
untouched: 1674 (L) 1577 (needs jars) 2529 (art) 2068 (ian: Vohr Ym Terat placement, rec Act 9 side boss on Vigil's shore)
todo: regen ledger outputs; structure_spread.py needs jars
```

### w3-echoes
```
closed 3: 3111 3112 3199
LEFTOVER needing issue: Long Noon hall 25x25 too small for the Belfry (ian: rec enlarge hall); Prism tinted lens, Returning modifier, burst dodge; Archon VENT_MASK client read; missing GameTests; BossCallTable has no prism_choir entry
```

### w3-engines
```
closed 3: 2999 3001 3000 (33da94ebe1, 7555ee51ca, 65e3a1cbb7)
open slices: 2074 (b3dcc242e8; entity, MusterDirector, dais, Muster Yard, rig re-graft left) 3078 (f803f027c6; HundredcarEntity etc left)
note: crane loot drops chemlib:tungsten_ingot vs plan's nethersteel; bestiary generators stale
```

### w3-gear
```
closed 7: 2337 2912 683 1123 3264 2339 3324
note: build.py --check 6 errors in bosses.csv rows (other agents'); generated outputs stale; uncommitted wield/act_9.json from trophies.py regen
```

### w3-hollow
```
closed 3: 3200 3201 3161
LEFTOVER needing issue: Hollow Star arrival (no Dark Realm dimension; Cannon shot/rift/pods handoff); Gravewax as Tinkers material (same as Dreadvelvet); Dread Queen dye points at iceandfire id; boss_checks --drops 23 problems (echo_* slot cells, warden, dread_queen dye)
```

### w3-queen
```
closed 2: 3113 3147 (aea9adda2a, 05bfbbcd24)
open: 1942 Kaplan (slice a448951579; long remainder listed on issue)
ian: Queen colours hand hold; Hall biomes snowy+taiga; Consort loot ladder-wide; Crown lens; second plunge; star glaze only
```

### w3-shops
```
closed 6: 2280 2281 1472 1428 1420 3121
open: 2324 (8e6be7967c; module dawn + game readback + upkeep fees left)
defaults Ian may overrule: hunt purse new coin 800 copper/act; Archive is vanilla books; sacked read from Chronicle words; stones at every barony crossing
```

### w3-story
```
closed 7: 1660 1698 1699 3135 1716 1732 1918
LEFTOVER needing issue: mentor/apprentice ties (1716); saga tenor leading offers needs saga in Rust (1732 item 6); envoy gifts of goods / player gift envoy; 1660 treatise reward, lore-book hooks, feast/strike/errand hooks; stale goldens; econ::life failing test
ian: tracker HUD via Asks.Source.held vs "no HUD tracker" (keep or drop)
```

### w3-systems
```
closed 3: 1255 1256 1842
slices open: 2962 (M) 1656 (M, needs jars) 2328 (L) 1674 (L) 1826 (83 block members left, L)
untouched: 2961 (M) 1501 (L)
ian: silver ore (rec cut ore/raw members); --whole solve (rec keep off)
note: #1674 moves deposits for existing seeds; build.py outputs stale again
```

### w3-vanilla
```
closed 4: 2292 2293 2295 734
LEFTOVER needing issue: advancement-tab nodes + stages/spine.json refs for Sculk Tuning Bell and Tithe Court; Tinkers materials/traits for Warden Carapace (Listening), Tithebone (Denying), Dragon Membrane (Wingbeat); trophy parts; Dissonant modifiers (Tithing, Anchorline, Windward, Undertow, Glare, Lampbearer); fifth harness recipe for Seal Shard; coins paid as diamond_bead (ian: which item)
compile risks: EnderDragonPhase.create invoker mixin (required); EndPlatformFeature/SpikeFeature signatures; WitherSkullBlock.checkSpawn, WitherBoss.isPowered targets
```

### w3-wyrms
```
closed 3: 3144 3145 3146 (5a31c03b6f, 095dcdcc84+c74d627f90, 035d322b6f)
LEFTOVER CODE NEEDING FOLLOW-UP ISSUES: Escapement (Dissonant Split Second, placed-block rule at lock start, Winding Key summon, choreography re-bake); Crucible Wyrm (last ride at 10%, Dissonant+Hollow, catwalks, Twin Breach lanes as body); Arc Tyrant (wiring stands in pairs, pools, causeways, parapet, black sky, Grounding band modifier, Dissonant+Hollow)
ian: Tyrant wheel size (rec move to 24 when Spire Forest built); Wyrm damage gate (rec keep plan's); arena parts laid by boss (rec keep until structures)
```

## Waves 4 and 5 (same day)

- Wave 4 closed 23 issues, wave 5 closed 15; 235 open after both (107 labelled `antigravity`). Play checks for all of them are on #3450's two wave comments. Still nothing compiled.
- Follow-up issues filed: #3459 (boss leftovers), #3461 (perk and feat verbs not in code), #3480 (Olsyippius as a living town), #3481 (Anu art and leftovers), #3482 (Rust story director behind Java's, plus Java rule tests failing on main), #3483 (boss collision counts and two unlanded rebakes), #3484 (delve shell templates).
- Not on main, rerun on the Mac: `bosses.py --only iron_harrier` and `--only mossback_engine` (see #3483); Kaplan's 22 written clips were never baked (#2202, the bake runs over 35 minutes in the cloud).
- `docs/progression/ladder.md` is stale and now split into parts; regenerate it with `check_ladder.py` and re-split on the Mac (the cloud has no `ej handoff split`).
- Blocked on jars (label `claude` removed so a Mac session can take them): #2231, #2375, #3261, #3262. Blocked on Annal: #3353 (needs #3166), #3122 and #3123 (need #3182). Moved to `needs-ian`: #1386, #3372, #3380.
- Lessons: agents must land shared files with `land.py --compose`; one generator run in write mode over hand-edited skill files had to be undone; the lead regenerates map, stage, census and budget outputs once per wave. `tools/stages/out` is gitignored but tracked (`git add -f`).
- Stray files left alone in the cloud checkout: `loose_*.json` models in exile-core, `technology/act3|act4/materials.json`, six `cannon_walker.*` assets (the trio is retired; do not commit them).
