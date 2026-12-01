# Design calls: gemstones

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its file budget. The system is
[docs/gemstones.md](../gemstones.md); the roster is [gems.json](gems.json) ([gems.md](gems.md)). Umbrella #1517.

## Ian's calls (2026-12-01, by question card)

Asked after "Gemstones - we need to flesh out this system substantially. Emeralds, diamonds, etc."

1. **Gem identity.** Options: (a) every Apotheosis gem becomes a mineral whose lore fits its bonus, with the spell
   gems as the quartz family; (b) keep the abstract gems as mob drops and add mineral gems beside them; (c) minerals
   stay bulk materials and the socket gems stay abstract. Recommended (a). **Ian: (a).**
2. **Grades.** Options: (a) two grades: ore drops the bulk item, and a rare gem-quality rough is the socket gem; (b)
   cut any stone: any bulk stone can go on the wheel and come off a gem, several bulk stones a gem; (c) both.
   Recommended (a). **Ian: (b), cut any stone.**
3. **Roster size.** Options: (a) only the minerals that map onto existing gems (about 36); (b) those plus about six
   new kinds; (c) a big catalogue, dozens more, each with its own bonus and home. Recommended (a). **Ian: (c).** The
   roster has 79: 23 renamed, 13 spell gems and 43 new combat gems.
4. **Extras** (multi-select): ruby lasers and sapphire glass; gem pockets; gem critters; gem staves. **Ian: all
   four.**
5. **Grown stones** (in chat, after the cards): "For gems that are useful for other things; we should be able to
   fabricate / lab-grow them." Every gem with a job besides its socket gets a lab road (`grown` in `gems.json`,
   enforced by `check_gems.py`); defaults 14 to 18 below. #1527.
6. **Chromium earlier** (in chat, while #1527 was built): "we probably need an earlier source of chromium for laser
   purposes." Chromium oxide now comes from nickel ore at Act 7 (defaults 19 and 20), so ruby grows beside the laser.

## Defaults applied under those calls (rule 10)

1. **A parcel cuts one gem.** Four of a bulk item, or one specimen or block, cut one gem at the mineral's lowest
   purity. Higher purity comes from finds or from Apotheosis's own upgrade cost (a second gem of the same purity, dust
   and material), where a cut-from-bulk gem counts as the second gem. Options were one bulk stone a gem (too cheap
   once diamonds and amethyst are plentiful) or a parcel sized by the mineral. Four keeps the regrowing crystals
   (budding amethyst, Quark corundum) slow.
2. **Purity sets the pattern.** Cracked and chipped a dome, flawed a table, normal a step cut, flawless a rose,
   perfect a brilliant: Apotheosis 8.9's purities in place of the rarities the gemcutting doc was written against.
   Gemcutting 45's fixed unlock opens step and rose.
3. **Three cut styles.** `facet` follows the ladder; `cabochon` (opaque stones and ones with a play of light) is a dome
   at every purity, with more cells as it rises; `whole` (pearl) is set as found. The early finds are mostly
   cabochons, so a new cutter starts on easy stones.
4. **The mapping is by lore and bonus.** Each of Apotheosis's 23 gems took the mineral whose folklore or physics
   matches what it does (Breach, armour pierce, is the hardest stone; Warlord is ruby, the warrior's stone; Guardian
   is sapphire; Lightning is tourmaline, which charges when heated; Blood Lord is garnet). Any single mapping is easy
   to change in `gems.json` if Ian wants another.
5. **Spell gems are quartzes.** Quartz is the Resonance mineral (certus stores it, amethyst tunes it), and spell gems
   already need electrum. Iron's 3.16.4 ships no spell gem data, only the art, so the 13 ledger rows for
   `apotheosis:gems/<school>` described gems that weren't in play; the quartz family defines them (#1509).
6. **One verb per gem, enforced.** `check_gems.py` fails on a repeated verb. The new gems use verbs no existing gem
   has: attributes Apotheosis's gems leave unused (safe fall, sweeping, jump, sneaking speed, water movement, burning
   time, armour and protection shred, current-health damage, overheal), effects on the target (glowing, levitation,
   wither, grievous wounds, sundering, irradiation, a moment's stillness) and Apothic enchantments (Boon of the
   Earth, Scavenger, Tempting, Nature's Blessing, Life Mending, Stable Footing, Rebounding, Reflective Defenses,
   Shield Bash, Frost Walker, Fire Aspect). Ghost Health is skipped: Apothic Attributes 2.11.0 marks it "Not Yet
   Implemented".
7. **Thirteen verbs need a hook** (#1511), grouped into a few general bonus types rather than one per gem: effect
   ward, worn effect with a condition, by daylight, Sight, aura, calm, mount ward, storm call, skill XP.
8. **Opal's XP bonus.** Splendor gives experience gained on weapons and tools; XP is gone (rule 8), so that line
   becomes Resonance gain, or is dropped if the pack has no attribute for it (#1510).
9. **Homes by geology, acts smoothed.** Each home is a pack place where the mineral really forms. Gems whose home
   spans two acts (the Frontier biomes are Acts 3-4) or fits a later ring were moved later, so the count runs 4, 7,
   18, 18, 14, 5, 4, 3, 3, 2, 1 over Acts 0-10 (it was 26 at Act 3 and thin after). The back half waits on Acts 7-10
   being built (#1380).
10. **Named on find.** A gem's kind shows when it is found. The assay kit (#983) stays for specimens, so gems cost no
    identifying click. A specimen is also a rough: cutting it spends the display piece.
11. **Renewables.** Budding amethyst and Quark corundum regrow as before (#949). Synthetic diamond stays Act 7 (Create
    Diamond Factory). Gem critters regrow nothing before Act 7. Grown corundum, emerald, jade, amethyst and
    ultramarine follow call 5 (defaults 14 to 18), which replaces the separate flame-fusion furnace planned here.
12. **The Gemcutter trades.** Coins for cut gems, by purity, and the rough of the town's ring for coins. Trade is a
    lawful coin source (the coin rule); emerald is never money (rule 8).
13. **Elements the formulas bring.** Boron, fluorine, manganese, strontium, vanadium and zirconium are not on the
    Chemist's Chart. Each takes an isolation act beside the elements its process already makes, or is recorded as a
    trace, by #371's rule (a) (DESIGN-CALLS "Elements only makeups hold"). Part of #1510.

## Defaults applied under call 5 (grown stones)

14. **The real process, on machines the pack has.** Flame fusion for corundum, flux growth for emerald, melt and press
    for jade, and Create's superheated mixer as the one lab for every melt route (it already runs the diamond freeze
    chain). Options were a new crystal furnace block (a machine with one job) or Oritech and CelesTech machines (Act 8
    and later, too late for the Act 7 beam window).
15. **The beam window is colourless.** Alumina alone grows white corundum, which is what real sapphire windows are, so
    sapphire glass takes blue or white corundum and the Act 7 window needs no chromium or titanium. Ruby and emerald
    need chromium: first written as waiting for Act 8, chromium's act then; call 6 brought chromium to Act 7.
16. **Act 7 floor.** A new lab road opens at Act 7 or later (rule 5); the checker enforces it. Roads the pack already
    has (diamond's freeze chain, rose quartz, Nether quartz from diorite, obsidian) are recorded at their own acts.
17. **Grown stones are the same items.** A grown ruby is `quark:red_corundum_cluster` and cuts like any stone, as
    synthetic diamond (`minecraft:diamond`) already does; the option of a separate boule item that only feeds the job
    would have left diamond the odd one out (consistency). Purity above the lowest still needs finds and Apotheosis's
    upgrade, so the lab floods only cracked stones.
18. **Lapis is made as ultramarine.** Its job is the pigment, so the lab makes synthetic ultramarine (one new item and a
    tag rare ink and glazes read), not lapis. Socket-only gems get no lab road: they stay finds, and the checker
    refuses `grown` on a gem with no job.

## Defaults applied while building #1527 (2026-12-01)

19. **Chromium from nickel ore.** The pack had no chromium source (#371 said "reduced from chromite or ruby", and
    there is no chromite). Nickel is the laser's act, and laterite nickel ore carries chromite, so the nickel washing
    (Create, 1 in 4 per crushed ore) and Oritech's water and acid centrifuge (one per clump) give
    `chemlib:chromium_oxide_dust`. Chromium's Chart act moves from 8 to 7, with its oxide as its canonical form.
    Options were a chromite specimen or ore (new worldgen) or a byproduct of platinum (whose reefs are chromitite,
    but platinum is Act 8, too late for the laser).
20. **The floor sits in the feed.** Superheat is reachable from Act 4 (the blaze cake), so a superheated recipe alone
    would grow gems at Act 4. Alumina is the gate: alum spun clean in Oritech's centrifuge (Act 7), then calcined in a
    furnace. Every lab recipe but emerald's takes alumina; emerald's takes chromium oxide (Act 7).
21. **Quantities.** Four alumina grow four corundum (one per bulk crystal, so four to a socket gem); one chromium oxide
    dopes four rubies; one beryl crystal (a specimen, a parcel's worth) with one chromium oxide and a litharge flux,
    which comes back three times in four, grows four emeralds; salt, two alumina and two quartz press two jade; alumina,
    quartz, salt, sulfur and charcoal make two ultramarine. Balance is a later pass (rule 10).
22. **Jade on the press.** Create's compacting (the press over a superheated basin) does "melt, then press" in one
    step, so no intermediate glass item. Ultramarine takes alumina and quartz in kaolin's place, so it shares the floor.
23. **Amethyst needs nothing.** AE2's growth accelerator reads `#c:budding_blocks`, which NeoForge fills with budding
    amethyst, so the road was already in the pack; it is recorded as existing.
