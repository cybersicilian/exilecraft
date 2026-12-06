# UI and diegetics

Part of the [master list](../README.md). CORE = `mods/exile-core/src/main/java/com/cybersicilian/exile_core`,
RULES = `libs/exile-rules/src/main/java/.../rules`, COREDATA = `mods/exile-core/src/main/resources/data/exile_core`.
Surveyed 2026-12-04; nothing booted. Every look in this page is judged by a person in a client: no rendering test exists.

## 0. Findings

1. No automated check renders anything: the HUD, the Dusk UI, the Ledger, WorldBoards, process cards and the alchemy
   scheme are judged by eye through Lens tours (screenshots, no assertions).
2. WorldBoard picking and process cards have no GameTest (#2147).
3. `tools/skills/skill_icons.py --check` and the `tools/gui/*.py --check` art generators are not in CI.
4. Six processes have no how-to card: forge, quench, blast furnace, charcoal pit, pot, keg (#1885).

## 1. The feedback rule and the cue kit

- **Rule:** no action-bar, chat or title text for state; feedback is a cue in the world (`docs/feedback.md`). Allowed
  HUD text: the compass bar, the location tag and level banners.
- **Where:** `docs/feedback.md`; CORE `cue/Cue.java`, `Words.java`, `mixin/ActionBarMixin`, `client/ExileClient.noTutorial`.
- **Checks:** CI `tools/pack-audit/action_bar.py` (#518, #665) with `test_action_bar.py`; `--third-party` scans the
  jars (17 of 32 mods sent action-bar text on 2026-11-29). Dropped keys log as `Dropped action-bar text: <key>` in
  `latest.log`. Kit `cues.mcfunction`; Lens `cues.json`.
- **Test criteria:** a new Java file that calls `displayClientMessage(…, true)` or sends a system chat line fails CI;
  a playthrough's `latest.log` lists every dropped key and each one has a cue in its place (#245).

## 2. WorldBoards (card rack, tally board)

- **Where:** CORE `ui/client/board/`, `ui/board/{BoardSide,BoardRelay}`; RULES `BoardGrid` (6x5); art
  `tools/gui/world_boards.py --check`.
- **Checks:** `BoardGridTest`. No GameTest for picking (#2147).
- **Test criteria:** a pick-list stands in the world, never a flat box; it is searchable, holds a recipe slip, and
  everyone within 24 blocks sees it (#1874). **Balance:** 6x5 cells a page; seen within 24 blocks.
- **Open:** notice board #2146, market board #2123, rack look #1737.

## 3. Process cards and the How-to key (H)

- **Where:** CORE `hints/` (`HintTip`, `HowTo`, `client/HintCards`); COREDATA `hints/processes.json` (19 cards),
  `first_steps.json` (23).
- **Checks:** `HintsTest`. No GameTest.
- **Balance:** readable 5-22 s at about 3 words a second; seen within 24 blocks; stood again after walking more than 6
  blocks off unread.
- **Test criteria:** each diegetic process shows its card once, by the thing, to everyone near; `"tooltip": true`
  hints stay tooltips. Missing cards: #1885.

## 4. Ledger (journal, recipe viewer)

- **Verb:** a drawn journal in eight chapters: Diary, Self, Home, Skills, World, Nature, Craft, Settings. Craft holds
  Catalogue, Recipes and Plan; R, U and A open recipes from any screen. EMI removed; JEI plugins are read unseen (#1758).
  Settings has nine spreads.
- **Where:** CORE `ledger/`, `ledger/client/*`, `recipes/`; art `tools/gui/ledger_sprites.py --check`,
  `tools/gui/body_plates.py --check`.
- **Checks:** `LedgerHereGameTest`, `LedgerPlacesGameTest`; `PlanTest`, `QueryTest`, `SearchTest`. Lens `ledger.json`,
  `recipes.json`. No client test.
- **Test criteria:** every list is searchable and filterable (`ListSearch`); no mod names shown anywhere; lines are
  plain (what it does, with its number); new pages join a chapter; body plates draw the player's species.
- **Open:** drawn look for the alchemy pages #2108.

## 5. Look-at panel (Jade by skill)

- **Where:** `docs/look-at-panel.md`; `assets/exile_core/look_at.json`; RULES `LookAtRules`; CORE
  `compat/jade/{LookAtJade,LookAtMask}`.
- **Checks:** `LookAtRulesTest`.
- **Balance:** first look at a new kind pays 20 Observation XP, up to 1,024 kinds (about level 33); lines open at
  Observation 5, 20, 45, 70; the bonus takes up to 30% off a line's level at 99; health read at 10, crop growth at 5.
  Grass, ferns, vines, moss and shrubs show no Latin until the Herbarium reaches lineage.
- **Open:** perks and a second XP source #2143.

## 6. HUD, Dusk UI, item cards, banners

- **Where:** HUD CORE `hud/client/{HudPlate,CrownLayout,BossBars}`; Dusk `ui/client/dusk/*`, `DuskCard`, `CardFold`,
  `CardStack`, `GearCompare`, `TalkBox`; banners `ledger/client/{LevelBanner,BannerQueue}`; offline sheet
  `tools/gui/DuskSheet.java`, `assets/exile_core/dusk.json`.
- **Checks:** `ProseTest`. Lens `hud.json`, `dusk.json`. No rendering test.
- **Test criteria:** icons before words (icon + figure, words on hover); nested tooltips; gear comparison; rarity
  marks; boss intro bars 12% with the name stamped over a freeze-frame, other cinematics 5%.
- **Open:** icon gaps #1733.

## 7. Creation sheet and inventory panels

CORE `character/`, `docs/characters.md`, RULES `character/`, `ui/client/InventoryViews`. Checks `CharacterRulesTest`,
`CreationTraitsTest`, `VanityGameTest` (7). Seven character checks need a client boot (#1978-#1984). Character picked on
the world or server list (#1844); BG3-style creation (#1704).

## 8. Icons and sprite style

`docs/sprite-style.md`; `tools/textures/{sprite_fit.py,style_audit.py,whole_icons.py,icon_drafts.py}`;
`tools/skills/skill_icons.py --check` (fails on a missing, shared or stale icon; not in CI). Rules: judged at 16 px, at
most 16 colours, 4-6 shades per material, no pure-black outline; ChatGPT draft fitted to the grid.

## 9. Sound, music, score and scenes

`docs/music.md`, `docs/score-and-scenes.md`; CORE `music/`, `scene/`; `tools/music/`, `tools/sounds/`. Heat 1-5 by
act; silence between cues Act 0 4-8 min, Act 6 6-10 min, Acts 9-10 2-3 min. Checks `SceneMathTest`, `CameraTrackTest`.
Open: music director #1256, boss sounds #2163, Kaplan's #2200.
