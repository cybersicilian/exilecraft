# Magic: the Resonant Art

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). Design lives in
[magic-roots.md](../progression/magic-roots.md) (the Resonant Art, #382), [spellcraft.md](../progression/spellcraft.md)
(one bar, schools, stains, cards and decks), [magic-by-act.md](../progression/magic-by-act.md) (the act ladder),
[magic-industry.md](../progression/magic-industry.md) (Resonance as power, #558) and
[thaumaturgy.md](../progression/thaumaturgy.md) (scan, taps, backlash, steady, #2507). The roadmap rows are
`docs/progression/plan-100.csv` (Kind=System, Item "Magic: the Resonant Art").

## What the system is

Resonance is the pack's one magic substance: Iron's mana bar is the body's store (`spellcraft/SpellBody`,
`compat/irons/IronsSpellcraft`), Liquid Resonance the fluid (`compat/resonance`), and Ars Nouveau's Source, Botania's
mana and NeoVitae's essence read and fill the same bar or fluid (`compat/ars`, `compat/botania`, `compat/vitae`). Nine
schools open by act; casting banks school marks, stains react with schools, a same-school focus dual-casts, and circles
gate spell level (`spellcraft/CircleGate`). Spellcraft's cards, wands and decks lay Iron's spells and Ars sentences on a
wand (`spellcraft/deck`). Thaumcraft's ideas join as mechanics only: magic that overreaches leaves Backlash on the
place, which salt lines soak (`spellcraft/Backlash`).

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | The core is built and landed: one bar, schools and marks, stains, dual-cast, circles, fallen stars, overflow, decks and wands, scroll forge, unravel and wash, Resonance fluid and faces, Ars/Botania/Vitae bridges | Done in code; uncompiled pieces named in their issues |
| 2 | Thaumaturgy (#2507): Backlash from overreaching casts and unsteadied apparatus crafts, soaked by salt lines | Done 2026-12-11 (`spellcraft/Backlash`, `BacklashGameTest`), uncompiled; the lens shows it as dark wisps (`Scan.wisps`, 2026-12-13, uncompiled); hot Resonance machines are not a cause, by default (DESIGN-CALLS § thaumaturgy, call 4) |
| 3 | Thaumaturgy (#2507): Scan with the Focus lens, and Resonance seeps with a tap | Scan's verb done 2026-12-11 (`spellcraft/Scan`, `ScanGameTest`), uncompiled; the Focus lens item, sprite, recipe and ledger row landed 2026-12-13 (`exile_core:focus_lens`, #3344), uncompiled; seeps and taps built 2026-12-11 (`spellcraft/Seeps`: a crater's sky stone drains Liquid Resonance to a pump, 5 mB a tick, 1,000 a day), uncompiled; the lens shows a seep's day as motes of light (2026-12-13, uncompiled) |
| 4 | Every school has its family members or a cut with its reason (holy and blood wand, staff, construct, sentry, pages) | Ian's call 2026-12-11 applied (#1831): any wand or staff with the school's crystal, pages are its spell cards. Holy wand, staff, pages and constructs filled; blood wand and staff wait on the shard bath (#1123); sentries on #3398 |
| 5 | Spellcraft's last pieces: written named cards (#3041), tomes hold cards as pages (#735) | #3041 done 2026-12-11 (Ian: a known spell's scroll spends no charges, no new items), uncompiled; #735 open |
| 6 | Act ladder cells all filled: Act 1 scribe cell (#1528), gem staves (#1515, Antigravity), shard bath (#1123, waits on Starglass #948), Act 9 mana implants (#2990, waits on Ian's #2969), Celestisynth (#1454, Antigravity), Arcana perk verbs (#1819, Antigravity) | Open, owners named |
| 7 | The magic GameTests pass with `-PwithMagic` (#2922, Antigravity lane) | Waits on Ian's build |
| 8 | Seen in play: edit and cast a wand deck, Acts 1-3 schools (#2489) | Waits on Ian's play check |
| 9 | Docs current: this page, thaumaturgy.md, spellcraft.md, magic-by-act.md | Done 2026-12-11 |

## Where it stands

About 48% at the start of the lane (2026-12-11): the core is built in code, but four rows wait on Ian's calls, five
on the Antigravity lane, and nothing magic has been compiled with `-PwithMagic` and seen in play, which is the last 20%.

About 52% after the lane's first pass (2026-12-11): Backlash, Steady and Scan landed uncompiled (9cbb2829, a63252d9),
with Warp cut by default (DESIGN-CALLS § thaumaturgy). Seeps landed after (spellcraft/Seeps). #2507 is closed (2026-12-13): the lens reads foul air and seeps, and the third cause and the tap block are cut by default. Next for an agent: tomes that hold
cards as pages (#735). For Ian:
#2969 then #2990 (where mana implants live), and the `-PwithMagic` build and play check
(#2922, #2489).
