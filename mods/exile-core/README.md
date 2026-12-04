# Exile Core

A NeoForge 21.1 mod for Minecraft 1.21.1, made in Modlab for Minecraft.

- `gradle wrapper` once (or open in IntelliJ IDEA), then `./gradlew runClient` for a dev client.
- `./gradlew build` builds `build/libs/` and copies the jar to `dist/exile_core.jar`.
- Modlab's Install links `dist/exile_core.jar` into the instance's `mods/` folder; Uninstall removes only that link.

## Jev, the judge (server only)

On server start (dedicated or integrated) Exile Core installs Jev, TypeSafe System One, as `ExileServices.judge()`
(`jev/JevSetup`, client in `libs/exile-rules` `judge/`). It needs `TYPESAFE_API_KEY` in the server's environment;
without it the judge is off and the rules decide. The key is never in config, logs or the pack. Tunables (endpoint,
model, timeouts, 50 calls a day, cache) are in `serverconfig/exile_core-server.toml` under `jev`.

## Kill cam

`killcam/`. Every so often a particularly spectacular kill gets a two-and-a-half-second cinematic: the view cuts to a
slow orbit around the victim (the player's own body in shot), letterbox bars come in, and the shot is named under
them ("Long shot · 62 m", "Triple kill", "The Wither falls"), with the other feats small beneath ("headshot · from
the air"). It is a view only: the world keeps running, nothing slows, and the cam ends at once if the player is hit
or presses any key they were not already holding.

- **What counts** (`libs/exile-rules` `killcam/KillShot`, tested): a killing blow scores points for its feats and
  needs 60. A boss's last blow is 100; a projectile kill from 40 blocks is 40, plus a point a block (so 60 blocks
  alone counts); a headshot from 12 blocks or more is 25; one blow that kills a 30-plus-health victim from full is
  25 to 55; a streak of 3, 4, 5 hostile kills within 2 seconds of each other is 35, 50, 65; falling or gliding is 20.
  So a 45-block headshot, a mace smash that one-shots a 100-health mob, or five kills in a breath each make it.
- **When it shows** (`KillCams`, server): facts are read as the blow lands (`LivingDamageEvent.Pre`) and judged
  when the victim really dies. Nothing is sent while another mob within 16 blocks is still targeting the killer, so
  a streak plays on the kill that ends the fight. Fake players (deployers, turrets) never earn one.
- **How often** (`client/KillCamConfig`, `config/exile_core-killcam.toml`, each player's own): on by default, 50
  ticks long, at least 240 seconds between cams. A boss's cam ignores the cooldown and runs half again as long.
- The camera is placed by `mixin/KillCamCameraMixin` after vanilla's setup; the hand, block outline and HUD (but not
  chat) are hidden while it plays.
- Other mods can hear every kill shot with `KillCams.listen((player, shot) -> …)` (a chronicle entry, a title).
- `/exile killcam preview` (op) plays it on the nearest living thing within 32 blocks, ignoring the cooldown.
- `KillCamGameTest`: a 55-block arrow to a zombie's head is a long shot with a headshot; a sword at arm's length is
  nothing; the same arrow while another zombie hunts the archer sends nothing.

## Shop

`shop/`. Vanilla's trade screen is replaced, for every merchant (wandering traders, Legends' road peddlers, any
mod's `Merchant` that opens the vanilla screen; villagers become Commons townspeople in the pack), by a Terraria-style shop: a grid of tiles, "For sale"
then "Will buy" (offers that pay coins), five to a row, each tile the item with its price under it as coin icons
with counts (Ian: icons, not letters; the two largest coins on the tile, every coin in the tooltip's price line,
`shop/client/CoinLine`). Barter goods (the book for an enchanted book) show as small icons beside the coins. The
window shrinks to the shop's offers, up to five rows, and scrolls past that.

- **Click** a tile to trade once; **shift-click** to trade as many times as the purse, goods, stock and room allow
  (at most 64). **Shift-click an item in your inventory** that the merchant buys to sell all of it; such slots are
  tinted green. A trade that can't be made plays the villager's "no".
- Tiles you can't afford are dimmed; sold-out tiles turn red and say "sold". The tooltip has the item's own tooltip,
  the exact price, what you have, stock left, trader XP, and the click hints. The header keeps the trader's level and
  XP bar; hovering a tile previews the XP it would add.
- How it works: the screen (`shop/client/ShopScreen`, swapped in by `ShopClient` on `ScreenEvent.Opening`) sits on
  vanilla's `MerchantMenu`, hides the two payment slots and the result slot, and moves the inventory under the grid.
  A click sends `Shop.Trade`; the server selects the offer, fills the payment from the purse and inventory
  (`MerchantPurseMixin`, plus `Shop.topUp` for demand-raised prices), takes the result exactly as vanilla's result
  slot does (so stock, demand, gossip, trader XP and `TradeWithVillagerEvent` all work), puts coin results in the
  purse, empties the payment slots, and sends back each offer's uses (`Shop.Uses`).
- A mod's own subclass of the trade screen, or a merchant menu with extra slots, keeps its own screen.
- `ShopGameTest`: a click trades once, a shift-click trades until the goods or the stock run out, a barter missing
  one good takes nothing, and the payment slots are always left empty.
- Lens tour `mods/exile-lens/tours/shop.json` shoots it with a wandering trader's spread of offers. Villagers don't reach it in the pack: Exile Commons turns them into townspeople, whose counter trading is #26/#28 (it should open this screen).

## Ammo slots ([#460](https://github.com/cybersicilian/friendsgiving-mc-27/issues/460))

Dedicated worn slots for ammunition outside the 18-slot bag, so a full pack never leaves a bow or gun dry. Two rows,
one per `Ammo.Kind`: **Ammo** (arrows and rockets, Curios slot `ammo`) and **Bullets** (gun ammo, Curios slot
`bullets`). Rules in `libs/exile-rules` `Ammo`; the Minecraft side is `gear/AmmoSlots` (store-agnostic),
`compat/curios/CuriosAmmo` (the store, loaded only with Curios) and `compat/guns` (the gun adapters).

- Every player starts with **1** slot of each kind; Leatherworker's **Quivers** (`tailoring.quivers`) and Outfitter's
  **Pouches** (`tailoring.pouches`) perks each open one more of each, to **3**. Growth is a transient Curios slot
  modifier (`exile_core:ammo_growth`) re-applied once a second, so it follows perks and survives relogs.
- What fits: `#curios:ammo` (`#minecraft:arrows`, Tinkers' arrow included, and firework rockets) and `#curios:bullets`
  (Iron's Arms bullets and bullet box; Create: Gunsmithing rounds, nails, paper cartridges and rockets; all optional
  entries, so the tag loads without the gun mods). Slots: `data/exile_core/curios/slots/{ammo,bullets}.json` (size 1 =
  `Ammo.BASE`), given to players by `data/exile_core/curios/entities/ammo.json`; icons
  `textures/slot/empty_{ammo,bullets}_slot.png`.
- Bows (`LivingGetProjectileEvent`): ammo held in a hand first (a deliberate pick), then the ammo slots in order,
  then the bag. Vanilla bows and crossbows and Tinkers' launchers all ask through `getProjectile`. The slots take
  what a hand may hold, so a crossbow fires rockets from them (vanilla takes rockets only from a hand).
- Guns, bullet slots before the bag: Iron's Arms through `mixin/guns/IronsArmsBulletSlotMixin` (its
  `GunplayManager.countBullets` counts the slots too, `consumeBullets` spends them first; a bullet box in a slot counts
  and drains its contents); NTGL, Create: Gunsmithing's runtime, through `mixin/guns/NtglBulletSlotMixin` (answers
  `InventoryUtil.findPlayerAmmo` from the first slot the gun's ammo holder accepts). Both are `@Pseudo` with
  `require = 0`: they apply only when the mod is there. The gun mods are pinned on branch `claude/gunsmithing`, not
  yet on `main`, so these hooks are untested in a game until it merges.
- Pickups (`mixin/AmmoPickupMixin` on `Inventory.add(-1, stack)`, server only): items and arrows top up a slot of
  either kind already holding the same item before the bag; the rest goes to the bag. An empty slot never fills itself.
- Supplementaries' quiver keeps its own Curios belt slot; it is not ammo-slot ammo.
- `AmmoSlotGameTest` (Curios is in Core's dev run): growth 1 to 3 and back for both kinds, draw order for bow and
  crossbow, arrow top-up, and the bullet slot's count, spend and top-up (the gun mods are not in the dev run).

## Ammo stores and turrets (`docs/ammo-and-turrets.md`)

- **Ammo stores** are storage boxes with a `holds` tag (`storage/StorageBoxBlock`): the **arrow rack** (Act 0,
  `#exile_core:ammo/arrows` = `#curios:ammo`), **ammo crate** (Act 1, `ammo/bullets` = `#curios:bullets`) and
  **munitions rack** (Act 3, `ammo/munitions` = Create Big Cannons' munition tags). One row of nine, all open. A box
  with `holds` takes that tag and nothing else, placeable or not (CBC's shells are blocks). They are in
  `#exile_core:items_only`, so nearby storage reads, takes from and stacks into them.
- **Refill:** opening an arrow rack or ammo crate (`refills` kind) tops up the worn slots of that kind first
  (`gear/AmmoRefills`, rules in exile-rules `AmmoRefill`): held slots take more of the same, then an empty slot takes
  what the store holds most of. Empty slots are filled through `AmmoSlots.Store.put`.
- **Turrets** (`defense/`): `TurretBlock` with a `Kind` and a `Launcher`; `TurretBlockEntity` re-aims every
  `Turrets.Profile.interval` ticks, picks the target (`Turrets.pick`: in range and sight, invaders and raiders first,
  then nearest), aims (`Turrets.aim`, low ballistic arc) and draws a round from the containers touching it.
  - **Arrow turret** (Act 1, `ArrowLauncher`): fires the drawn arrow as a dispenser would (`ProjectileItem`), 16 blocks,
    once a second; tipped and spectral arrows keep their effects; arrows have no owner, so kills train nothing.
  - **Fire control** (Act 3, `CannonFireControl`): placed on a CBC cannon mount's firing side, it aims the mount
    (`compat/cbc/CbcMounts`, by reflection) and powers it while it has a target, loading it from munitions racks
    through the mount's item handler. Pack-run check pending (#477).
- Tests: exile-rules `AmmoRefillTest`, `TurretsTest`; GameTests `AmmoStoreGameTest` (tags, nearby storage, refill)
  and `TurretGameTest` (one batch each, off the template's barrier-roofed column: the turret hits a spider with an
  arrow from its rack, holds fire with no ammo, fire control stays idle without a mount). A block on a turret's top blinds it. Textures: `tools/textures/ammo_and_turrets.py`.

## Dry fields ([#475](https://github.com/cybersicilian/friendsgiving-mc-27/issues/475), `docs/irrigation-and-water.md`)

`world/FieldWater`. In a dry place (the outdoor band `RoomClimate.Wetness.DRY`: deserts, savannas, badlands),
watering a field costs water. Only crops on farmland count; cactus, cane and saplings are untouched.

- **Parched:** a crop on dry farmland (vanilla moisture 0) keeps a third of vanilla's growth (`CropGrowEvent.Pre`
  set to `DO_NOT_GROW` two times in three), unless it is in `#exile_core:crops/dry` (empty for now).
- **Watered:** moist farmland grows at full speed; each stage grown (`CropGrowEvent.Post`) adds 25 mB (38 when hot)
  to the chunk's ledger (`FieldWaterData`, `data/exile_core_field_water.dat`), and each 1,000 mB owed drinks the
  nearest still or waterlogged water block within 4 of the farmland, then within 8. With none in reach the debt waits.
- Moderate and wet places: nothing changes.
- Numbers: `exile/finite_world/rules.json`, `irrigation` (`parched_growth`, `stage_mb`, `hot_factor`, `source_mb`);
  the rule is `libs/exile-rules` `Irrigation` (`IrrigationTest`).
- `FieldWaterGameTest` (batch `field_water`) paints its plot desert or plains with `FillBiomeCommand.fill` and paints
  the old biome back before it ends.

## Vanity (2026-11-29)

Cosmetic slots in the survival inventory. Four vanity places (head, chest, legs, feet) mirror the armour column to
the right of the player preview, and a cape slot sits under the crafting grid; the offhand moves beside it (152,62).
What sits in a vanity place is drawn instead of the armour under it and gives nothing.

- Storage: the `exile_core:vanity` attachment (`vanity/VanityItems`, copied on death), read through
  `VanityContainer` by five slots the menu gets after vanilla's 46 (`mixin/vanity/InventoryMenuVanityMixin`), so no
  vanilla index moves. Shift-click out of a vanity slot goes to the bag; a vanity-only item shift-clicked from the bag
  goes to its place. The creative inventory leaves the slots out (it lays slots out by index).
- Drawing: `ArmorLayerVanityMixin` and `HeadLayerVanityMixin` swap the stack the armour and head layers draw.
  `VanityPayload` sends a player's vanity to everyone tracking them on start-tracking and on every change.
- Cloaks: `exile_core:cloak` carries a banner's `base_color` and `banner_patterns`. Design the banner at the loom,
  then craft it with one `#exile_core:cordage` (special recipe `exile_core:cloak`). `CloakLayer` draws the banner flag
  at cape size with vanilla's cape motion; a worn cloak hides the account cape. Cloaks are `#exile_core:capes`, the
  only thing the cape slot takes.
- `#exile_core:vanity_only` (written by the fauna generator): cosmetic hats and hoods from the mob mods. Put on as
  armour, one moves to its vanity place, or back to the bag if that place is full.
- `VanityGameTest`: the menu has the five slots after vanilla's with the offhand moved, vanity is shown over armour
  and only cloaks go on the back, and a banner plus cordage makes a cloak of its design.
- Not checked in a client yet: the slot frames, the cloak's look (pattern side and mirroring), and how other players
  see it.

## Broken gear (issue #37, partial)

Ordinary items using `ItemStack.hurtAndBreak` retain their stack and a persistent broken marker at the break point;
Tinkers items keep their own behavior. Broken standard item use, attack, harvesting and normal equipment modifiers
are suppressed, and a tooltip identifies the state. With the item in the main hand and a valid vanilla repair material
in the off hand, use an anvil to repair it; Smithing reduces the maximum-durability loss on broken repairs. One
material restores a quarter of maximum durability. This is an initial forge path, not the completed station system:
other skill stations, mod-specific durability and Curios effects, the crack overlay and in-client acceptance remain
in #37. Items without an `isValidRepairItem` material need a data-driven repair definition before they are covered.

## Crafting at Act 0 (issue #20)

`crafting/` (registered by `CraftingRegistry.init`). Your own grid is one cell: the inventory's 2x2 keeps only its
top-left slot (the other three are inactive and drawn as inlaid wood). A log there makes a crafting stump, one block
per wood (`CraftingRegistry.WOODS`; assets and data from `tools/gen_crafting_stumps.py`). The stump is worked in the
world, not in a menu: its 3x3 grid is inlaid on its top (`StumpRenderer`), starting with the 2x2.

- Use an owned cell with an item to lay one on it (sneak: the whole stack); with an empty hand to take it back.
- Sneak-use a bare cell to inlay it with coins (ring 3: 3 of `#exile_core:coins/copper`); it must touch an owned
  cell (`CraftGrid` in `libs/exile-rules`). The cells stay on the item when the stump is broken (`exile_core:craft_cells`).
- Use a side to work the recipe on the grid (sneak with an empty hand: as many as the grid allows); the result floats
  over the grid while it matches. Every craft trains the station's skill (Construction) through `ExileXp`.
- With nothing laid out, using a side opens the recipe-card rack (`RackScreen`, the one menu, for choosing only):
  cards lit when everything is in your inventory or containers within 4 blocks, dimmed when one ingredient short.
  Click lays a set out on the owned cells (`CraftGrid.place`, sliding and mirroring); shift-click as many as you can.

Stations come from `data/<ns>/exile/stations/*.json` (`StationAssignments`): recipe ids (or `prefix*`), output tags
and mods per station, with a default station for the rest. A recipe crafts only at its station; your own grid
(`exile_core:hand`, also any vanilla crafting menu, via `CraftingMenuStationMixin`) makes the recipes named for it
plus any one-ingredient recipe nothing names. The vanilla crafting table no longer opens; it is a part, made on a stump.

## Resonance faces (issue #384, part of #382)

Magic's vessels expose Liquid Resonance, so Create pipes, pumps, spouts and drains reach them (design:
`docs/progression/magic-roots.md`, Hold). Rates and rounding are exile-rules `units/ResonanceUnit`: 1 mB = 100 Botania
mana = 1 Source = 1 LP, and only whole mB cross a face (a pool with 250 mana gives 2 mB; the 50 left stay for the
spreaders), so a pump loop can never make or lose Resonance.

- `compat/resonance/`: the generic part. `ResonanceStore` is a vessel in its own unit; `ResonanceFluidHandler` turns
  any store into a one-tank `IFluidHandler`; `LiquidResonance` is the fluid, CEI's `create_enchantment_industry:experience`
  (anything in `#c:experience` is accepted on the way in, CEI's comes out). The Ars jar and Neo Vitae altar adapters
  still to do on #384 are one `ResonanceStore` each.
- `compat/botania/ManaPools` (loaded only with Botania and CEI): every mana pool, diluted and fabulous included, gets the
  face through Botania's public `ManaPool` API. The creative pool gets none: it always reads full, so it would be an
  endless tap. A full mana pool is 10,000 mB (10 buckets); a diluted one is 100 mB.
- Tests: exile-rules `ResonanceUnitTest`; `ResonancePoolGameTest` (a Create tank pumps 1000 mB into a pool = 100,000
  mana and back out, whole-mB rounding, a full diluted pool refuses the rest, no face on the creative pool). Botania,
  Patchouli, Create, Create Dragons Plus and CEI are in the dev run only with `./gradlew :exile-core:runGameTestServer
  -PwithBotania`; without it these tests pass as skipped. The transfer uses `FluidUtil.tryFluidTransfer` between the
  tank's and the pool's capabilities, the same capability a Create pump uses; a real pipe run is checked in the pack.
