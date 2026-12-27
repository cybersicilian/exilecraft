# Exile Core

A NeoForge 21.1 mod for Minecraft 1.21.1, made in Modlab for Minecraft.

- `gradle wrapper` once (or open in IntelliJ IDEA), then `./gradlew runClient` for a dev client.
- `./gradlew build` builds `build/libs/` and copies the jar to `dist/exile_core.jar`.
- Modlab's Install links `dist/exile_core.jar` into the instance's `mods/` folder; Uninstall removes only that link.

## Progression on advancements (2026-11-30)

The Leads quest book is gone; progression is recorded in vanilla advancements, one tab per act and per trade, with the
player's act read from the act tabs' roots (`progress/`: `Acts`, `Progress`, `ProgressTriggers`, `ProgressTabs`,
`ActCard`). The Ledger's Tree bookmark opens the advancement screen. Guide:
[docs/progression/advancements.md](../../docs/progression/advancements.md).

## Server API keys

Open **Esc → API Keys** in a world. The local owner can use it without cheats. Multiplayer requires an
explicit OP entry and an encrypted connection. Only enter keys on a host you trust with them.

- Paste into Jev, OpenAI or Claude. **Test** checks access to the configured model from the host.
  A blank field checks the current key. A draft never changes the running service until confirmed.
- **Save** applies Jev. **Save+use** selects a writer and saves its key. **Use** switches to an existing key.
  **Clear** removes a saved override and restores the corresponding environment key if present.
  Changes apply to new requests. Existing text stays in the world.
- Jev checks claims for both writers. Writing also needs `[ai] enabled` and remaining budget.
  Model access does not guarantee permission or credit for generation. See [Exile AI](../../docs/exile-ai.md#server-api-keys).

## Jev, the judge (server only)

On server start (dedicated or integrated) Exile Core installs Jev, TypeSafe System One, as `ExileServices.judge()`
(`jev/JevSetup`, client in `libs/exile-rules` `judge/`). It needs a saved Jev key or `TYPESAFE_API_KEY`;
without it the judge is off and the rules decide. The key is never in config, logs or the pack. Tunables (endpoint,
model, timeouts, 50 calls a day, cache) are in `serverconfig/exile_core-server.toml` under `jev`.
That daily budget is the pack's only one: mods that ask the judge (Commons' room typer) keep no cap of their own (#79).

**Live check (#79):** on the server host, with the key in the environment, run from the mods folder
`java -cp exile_core-<version>.jar com.cybersicilian.exile.rules.judge.JevLiveCheck` (add `--image room.png` for real
room pictures, `--probe-rejection` to learn which code refuses a bad picture). It asks one room question as text and
once with pictures, uncompressed, prints each status and answer (never the key), and exits 0 when both are valid
choices. It spends two or three calls of the key's quota.

## Kill cam

`killcam/`. Every so often a particularly spectacular kill gets a two-and-a-half-second cinematic: the view cuts to a
slow orbit around the victim (the player's own body in shot), thin letterbox bars come in, and the shot is named over
the lower one ("Long shot · 62 m", "Triple kill", "The Wither falls"), with the other feats small beneath ("headshot · from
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
- The camera is placed by `mixin/KillCamCameraMixin` after vanilla's setup. While it plays (and while a scene or act
  card does) nothing else is on the screen: `scene/client/Cinematics` draws the frame as if F1 were pressed and
  `mixin/CinematicScreenMixin` replaces the whole GUI, chat included; the bars and names are `scene/client/Letterbox`
  (each bar 5% of the screen).
- Other mods can hear every kill shot with `KillCams.listen((player, shot) -> …)` (a chronicle entry, a title).
- `/exile killcam preview` (op) plays it on the nearest living thing within 32 blocks, ignoring the cooldown.
- `KillCamGameTest`: a 55-block arrow to a zombie's head is a long shot with a headshot; a sword at arm's length is
  nothing; the same arrow while another zombie hunts the archer sends nothing.

## Shop

`shop/`. Vanilla's trade screen is replaced, for every merchant (wandering traders, Legends' road peddlers, any
mod's `Merchant` that opens the vanilla screen; villagers become Commons townspeople in the pack), by a Terraria-style shop: a grid of tiles, "For sale"
then "Will buy" (offers that pay coins), five to a row, each tile the item with its price under it as coin icons
with counts (Ian: icons, not letters; the two largest coins on the tile, every coin in the tooltip's price line,
`shop/client/ShopDraw.coinLine`, an `IconLine`). Barter goods (the book for an enchanted book) show as small icons beside the coins. The
window shrinks to the shop's offers, up to five rows, and scrolls past that.

- **Click** a tile to trade once; **shift-click** to trade as many times as the purse, goods, stock and room allow
  (at most 64). A trade that can't be made plays the villager's "no".
- **The counter** (Ian, 2026-11-29: "buy and sell and use coins to fill the gaps"): nine slots under the grid.
  **Shift-click** a stack onto it (or back off it); the header shows what the counter's goods fetch as credit, with
  **Sell** (cash it into the purse; goods nobody buys stay) and **Return**. **Clicking a tile while the counter holds
  goods is a barter**: goods the offer itself asks for go back to the inventory to pay as goods, the rest is sold,
  the purse covers any gap and takes the change; nothing is sold if the deal still can't be paid. The tile tooltip
  shows "Counter covers / Purse pays / Change". **Ctrl-click** an inventory stack sells it at once. Whatever is on
  the counter when the window closes goes back to the inventory.
- **What sells** (`shop/ShopValues`): coins at face value; the merchant's "will buy" offers (by vanilla's trade, so
  stock, demand and XP apply); then registered `ShopValues.Buyer`s. Exile Commons registers `MarketBuyer`: its
  commodities (the market goods) **always sell, at the best rate** (Ian: "especially privileged"): each unit to the
  town's market at its price when the player stands in a town that wants it (the Export Post's rule: stock rises,
  the treasury pays), else at a traveller's cut (0.6 × base value). A merchant offer that pays less than the market
  is passed over. Market goods are tinted gold in the inventory and on the counter, with a "Market good" tooltip
  line; goods the merchant buys are green; counter goods nobody buys are red. Quotes come from the server
  (`CounterTrade.Ask`/`Quotes`), asked again whenever the inventory or counter changes.
- Tiles you can't afford are dimmed; sold-out tiles turn red and say "sold". The tooltip has the item's own tooltip,
  the exact price, what you have, stock left, trader XP, and the click hints. The header keeps the trader's level and
  XP bar; hovering a tile previews the XP it would add.
- How it works: the screen (`shop/client/ShopScreen`, swapped in by `ShopClient` on `ScreenEvent.Opening`) sits on
  vanilla's `MerchantMenu`, hides the two payment slots and the result slot, and moves the inventory under the grid.
  A click sends `Shop.Trade`; the server selects the offer, fills the payment from the purse and inventory
  (`MerchantPurseMixin`, plus `Shop.topUp` for demand-raised prices), takes the result exactly as vanilla's result
  slot does (so stock, demand, gossip, trader XP and `TradeWithVillagerEvent` all work), puts coin results in the
  purse, empties the payment slots, and sends back each offer's uses (`Shop.Uses`). The counter is a container
  `MerchantCounterMixin` adds to every `MerchantMenu` (slots 39–47, both sides; vanilla's shift-click ranges stop
  at 39), driven by `shop/CounterTrade` (move, settle, sell now, barter, quotes); `shop/client/CounterView` draws it.
- A mod's own subclass of the trade screen, or a merchant menu with other extra slots, keeps its own screen.
- `ShopGameTest`: a click trades once, a shift-click trades until the goods or the stock run out, a barter missing
  one good takes nothing, and the payment slots are always left empty; the counter sells what is bought and keeps
  the rest, Return gives it back, a buy sells the counter and hands back what the offer takes, and a buy that
  can't be made sells nothing (a test buyer stands in for Commons' market).
- Lens tour `mods/exile-lens/tours/shop.json` shoots it with a wandering trader's spread of offers, goods dragged
  onto the counter, and hovers over a counter slot, a barter tile and a market good. Villagers don't reach it in the pack: Exile Commons turns them into townspeople, whose counter trading is #26/#28 (it should open this screen).

## Ammo slots ([#460](https://github.com/cybersicilian/exilecraft/issues/460))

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
- **Made goods** (`gear/Wares`): `Wares.make(item, count)` is a new stack as its maker hands it over. Anything that
  hands out made goods in code (a relic forged on a tool, a shopkeeper's offer) asks here, not `new ItemStack`;
  compat registers a `Maker` per kind (Exile Tinkers' `compat/TinkersWares` builds Tinkers tools from iron heads
  and wood handles, so no tool is handed over as an empty shell).
- **Turrets** (`defense/`): `TurretBlock` with a `Kind` and a `Launcher`; `TurretBlockEntity` re-aims every
  `Turrets.Profile.interval` ticks, picks the target (`Turrets.pick`: in range and sight, invaders and raiders first,
  then nearest), aims (`Turrets.aim`, low ballistic arc) and draws a round from the containers touching it.
  - **Arrow turret** (Act 1, `ArrowLauncher`): fires the drawn arrow as a dispenser would (`ProjectileItem`), 16 blocks,
    once a second; tipped and spectral arrows keep their effects; arrows have no owner, so kills train nothing.
  - **Musket turret** (Act 1, `GunLauncher`, #478): draws loose Iron's Arms bullets (`#irons_artifice:ammo` within
    `#exile_core:ammo/bullets`) from the ammo crates touching it and fires Iron's Arms' own bullet with a musket's shot
    profile, 24 blocks, every two seconds. `compat/guns/IronsArmsTurret` installs the shot when Iron's Arms is loaded;
    without it the turret holds fire. Built from a musket (recipe on `irons_artifice` being loaded).
  - **Fire control** (Act 3, `CannonFireControl`): placed on a CBC cannon mount's firing side, it aims the mount
    (`compat/cbc/CbcMounts`, by reflection) and powers it while it has a target, loading it from munitions racks
    through the mount's item handler. Pack-run check pending (#477).
- Tests: exile-rules `AmmoRefillTest`, `TurretsTest`; GameTests `AmmoStoreGameTest` (tags, nearby storage, refill)
  and `TurretGameTest` (one batch each, off the template's barrier-roofed column: the turret hits a spider with an
  arrow from its rack, holds fire with no ammo, fire control stays idle without a mount; the musket turret's case runs
  only with Iron's Arms, as in the pack run). A block on a turret's top blinds it. Models: `tools/textures/works_models_arms.py`
  (written by `working_blocks.py`).

## Dry fields ([#475](https://github.com/cybersicilian/exilecraft/issues/475), `docs/irrigation-and-water.md`)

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

## Clean room ([#450](https://github.com/cybersicilian/exilecraft/issues/450), part of #447)

`world/CleanRooms`, rule `libs/exile-rules` `CleanRoom` (`CleanRoomTest`). Precision parts
(`#exile_core:clean_room_products`: AE2's logic, calculation and engineering processors; CelesTech's implants) are
made only in a room the one room scanner judges clean. Three tests, in build order, named by `/exile scanroom`:

- **Sealed:** enclosed, with at most 2 doors (an airlock).
- **Filtered:** one air filter per 64 open blocks, at least one. A filter is Create's encased fan built into the
  shell, or furniture with the `cleanroom` room hint inside (none yet). A fan is not a furniture row because the
  scanner walks through furniture, so a fan in a wall would open the room.
- **Surfaces:** no crops, and 80% of the shell (filters aside) concrete, glass, plastic, sheet metal or iron and
  steel blocks (block path globs).

Numbers, materials and the ghost each failed test shows are data: `exile/clean_room/clean_room.json`. AE2's inscriber
(`mixin/compat/ae2/InscriberCleanRoomMixin`, by class name, applied only with AE2) gets no task for a product outside
a clean room; the players within 8 blocks get `Cue.want` with the ghost of what the room lacks (an iron door, a fan,
white concrete), at most once per 100 ticks, the verdict's cache life. An inscriber that went idle wakes on its next
inventory change. CelesTech's implant table is not hooked yet. No judge call: the tests are exact.

## Vanity (2026-11-29)

Cosmetic slots in every inventory menu. Four vanity places (head, chest, legs, feet) mirror the armour rows, four
more stand beside them (face, neck, waist, hands; 2026-12-03) for what armour has no slot for, and a cape place holds a
cloak, each with its row's dye slot; what sits in a vanity place is drawn instead of the armour under it and gives
nothing. Each place has an eye left of it that hides its row (`VanityHidePayload`, the `Hidden` bits of
`VanityItems`): a hidden row draws nothing, not even the armour under it, and still gives its resistances. Each view places them by its `vanity/VanityLayout` (#1564):

- Exile's inventory (`ExileInventoryMenu`, what survival opens): a four-column strip right of the panel, each place
  beside its armour row with its dye, the places beside the armour in the second pair of columns, the cape's pair last
  (`InventoryLayout.VANITY`, `VanityLayout.strip`).
- A worn backpack's (`PackInventoryMenu`): the same strip beside the body band for the four body rows (the band holds
  four; Sophisticated's settings tabs start below it), the cape's pair in the band's free row under the arrow and result.
- Vanilla's (`InventoryMenuVanityMixin`, rarely shown now; no room for the face, neck, waist and hand places, whose
  slots are inactive there): the places right of the narrowed preview, the dyes left of
  them, the cape's pair under the crafting grid and the offhand moved beside it (152,62). Its recipe-book button,
  which stood over the cape's dye, is gone (the Ledger shows recipes; `InventoryScreenDyeMixin`).

- Storage: the `exile_core:vanity` attachment (`vanity/VanityItems`, copied on death), read through
  `VanityContainer` by eighteen slots (`Vanity.slots`) each menu adds after its own, so none of its indices move.
  Shift-click is one rule for all three (`Vanity.quickMove`): out of a vanity or dye slot to the bag; from the bag a
  vanity-only cosmetic or a cloak to its free place, a dye to the first empty dye slot, one per click. A double-click
  gathering a stack leaves them alone. The creative inventory leaves the slots out (it lays slots out by index).
- Frames, empty-slot tooltips and the strip's backing (`vanity/client/VanityClient`, the strip's pieces in Exile's
  inventory texture from `tools/gui/dusk_textures.py`) follow every `InventoryViews` view; the strip's width is the
  views' right inset, so the nearby-storage sheet keeps clear of it.
- Drawing: `ArmorLayerVanityMixin` and `HeadLayerVanityMixin` swap the stack the armour and head layers draw.
  `VanityPayload` sends a player's vanity to everyone tracking them on start-tracking and on every change.
- Cloaks: `exile_core:cloak` carries a banner's `base_color` and `banner_patterns`. Design the banner at the loom,
  then craft it with one `#exile_core:cordage` (special recipe `exile_core:cloak`). `CloakLayer` draws the banner flag
  at cape size with vanilla's cape motion; a worn cloak hides the account cape. Shears recut it (special recipe
  `exile_core:cloak_cut`, the shears kept): cape, short, long, mantle, wide, round again (`CloakItem.Cut`, the
  `exile_core:cloak_cut` component). Cloaks are `#exile_core:capes`, the
  only thing the cape slot takes.
- Clothes ([docs/characters.md](../../docs/characters.md) § The Clothes page): 157 items for the other eight places
  (`Clothes`, read from `exile_core/clothes.json` in the jar; `ClothesItem`, using one wears it; `DyeClothesRecipe`).
  `ClothesLayer` draws them as three-dimensional meshes (`look/client/WornMesh`), each row in its dye. Written by
  `tools/skins/clothes.py`.
- `#exile_core:vanity_only` (written by the fauna generator): the clothes, and cosmetic hats and hoods from the mob mods. Put on as
  armour, one moves to its vanity place, or back to the bag if that place is full.
- `VanityGameTest`: the menu has the eighteen slots after vanilla's with the offhand moved; survival's inventory has them
  last and shift-clicks a dye into the first empty dye slot, a cloak onto the back, never a helmet into a vanity
  place, and a dye back out; vanity is shown over armour and only cloaks go on the back; a banner plus cordage makes
  a cloak of its design, and shears recut it; a hidden row shows nothing; the places beside the armour take their own
  clothes.
- Not checked in a client yet: the slot frames, the cloak's look (pattern side and mirroring), and how other players
  see it.

## Wearable dyes (2026-12-01)

Nine dye slots, one per vanity row, and the `exile_core:wearable_dye` vial ([docs/dyes.md](../../docs/dyes.md), #1534,
#1535). The kinds are data written by `tools/progression/gen_dyes.py`; the vial art by `tools/textures/layered_drafts.py`.

- `vanity/dye/Dyes`: registration (item, `dye_kind` and `dye_blend` components, the blend recipe, the synced
  `exile_core:dye_kind` registry), what fits a dye slot, a stack's plain dye colour.
- `vanity/dye/DyeKind`: a kind (name, program, palette, act, what a status dye reads) and its registry codec.
- `vanity/dye/DyeProgram`: the eighteen programs in the shader's order, and which are per-vertex or see-through.
- `vanity/dye/DyeBlend`: a blend's two to four colours, a gradient feet to head.
- `vanity/dye/WearableDyeItem`: the vial: its name from the kind (or the blend's colours), its look as a tooltip.
- `vanity/dye/BlendRecipe`: two to four plain dyes and a glass bottle make a blend (grid order); anything else in the
  grid leaves it to the generated kind recipes.
- `vanity/dye/DyeSlot`: a row's dye slot in the inventory menu (after the vanity slots; `VanityItems` keeps the dyes
  at 5-9, so older saves load).
- `vanity/dye/DyeGameTest`: the kinds load, a row dye keeps through save and the payload, shift-click finds the first
  empty dye slot, a mordant recipe makes its kind, the blend recipe makes its colours in grid order.
- `vanity/dye/client/DyeShader`: the `exile_core:rendertype_dyed_armor` core shader and the uniforms each look sets.
- `vanity/dye/client/DyeLook`: a look's program and palette, the key dyed render types are cached by.
- `vanity/dye/client/DyedRenderTypes`: dyed copies of textured entity render types (glint and scrolling types left
  alone), read through `mixin/vanity/CompositeRenderTypeAccessor` and `CompositeStateAccessor`.
- `vanity/dye/client/DyedBuffers`: the buffer source a dyed row draws through (armour via `mixin/vanity/
  ArmorLayerDyeMixin`, the cloak via `CloakLayer`); a blend's height per vertex; the shader-pack fallback.
- `vanity/dye/client/TintingConsumer`: recolours vertices for per-vertex looks and the shader-pack tint.
- `vanity/dye/client/RowDye`: the dye on one row as drawn this frame.
- `vanity/dye/client/StatusReadings`: a status dye's colour from its wearer's health, depth, hour, warmth or speed.
- `vanity/dye/client/CapturedBuffers`: points Tinkers' captured armour buffer at the dyed one while a row draws.
- `vanity/dye/client/ShaderPacks`: whether an Iris shader pack is in use (reflection).
- `vanity/dye/client/DyeClient`: registers the shader and the vial's liquid tint.
- `mixin/vanity/InventoryScreenDyeMixin`: narrows vanilla's player preview for the dye column (`VanityClient.narrowPreview`).

## One stamina wheel (2026-11-29)

Paragliders and ParCool spend from Exile Core's stamina meter (`stamina/Stamina`), so one bar covers sprinting,
swimming, jumping, melee, gliding and parkour, and Agility's `agility.stamina_cost` discount applies to all of them.
Both are soft dependencies (`compileOnly`; `-PwithMovement` adds them to the dev run).

- `compat/movement/SharedWheel`: the bridge. Their units are scaled by 0.1 (a 1000-point Paraglider wheel is Exile's
  100-point bar). A run-dry latch keeps a mod's "empty" state until the bar is full again, as Paraglider always did.
  `Spend` is the client-to-server payload for ParCool's client-side costs; the server clamps it to the bar.
- `compat/movement/ParagliderStamina`: a `@ParagliderPlugin` stamina factory; Paraglider finds it by annotation.
  Its takes become spends on the server; its gives are refused (Exile regenerates); its wheel is hidden.
- `compat/movement/ParCoolStamina`: ParCool's stamina type `exile_core:stamina` (selected in
  `pack/config/parcool-server.toml`). It registers on ParCool's own mod bus, so Exile Core must load before ParCool
  (`ordering="BEFORE"` in `neoforge.mods.toml`) and `ExileCompat` must call `ParCoolStamina.init`.
- `assets/paraglider/lang/en_us.json`: the Deku Leaf is the Leaf Glider, Goddess Statues are Wayside Statues, and
  their styles are Timber, Gilt and Flower.
- Not checked in a game yet: the ParCool bus order, the glide drain and the hidden wheels.

## See-through portals ([#48](https://github.com/cybersicilian/exilecraft/issues/48))

Every way into another dimension is a seamless, see-through Immersive Portals doorway: you see the far side and walk
or fall through with no loading screen. Without Immersive Portals each keeps its old teleport.

| Way in | Where | How |
|---|---|---|
| The Descent (Overworld to Nether) | Exile Frontier `foundry/DescentDrop` | Opening the gate after the Keeper falls breaks the dais into a 3x3 floor portal; you drop out of the Nether sky onto the landing, unhurt. The Ascent gate is still a teleport. |
| The Twilight Forest pool | `compat/twilight/TwilightPools` (`mixin/TwilightPortalLitMixin`) | When Twilight Forest lights a pool, its own teleporter places (or finds) the far pool, then both become holes under a floor portal at the water line, turned over: look in and see the far side's sky, drop in and come up out of the far pool, and `/exile hop` lands you on the grass rim. The far pool takes the near one's outline (mirrored north-south). Twilight Forest's per-player lock (`portalUnlockedByAdvancement`, the Keeper's in this pack) is a `PortalGates` gate. |
| The End portal | `pack/config/immersive_portals.json` | Immersive Portals' own `endPortalMode: normal`: the lit frame looks down on the End; you fall from above the main island with slow falling. |
| Nether portals | Exile Frontier `world/NetherPortalLockout` | Never light (`netherPortalMode` stays `vanilla` so the lockout's event still fires). |

- API: `compat/portals/SeeThroughPortals` (`get()` is empty without a portal mod; `open(Link)` returns the portal ids,
  `close` removes one and its way back). A `Link` is a `Face` (a rectangle, or a set of floor cells), a destination, a
  `Turn` (`NONE`, or `FLIP` to come up out of a floor), both ways or one, a tag and commands run on each arrival. Only
  `ImmersivePortalsBridge` names Immersive Portals' classes.
- `PortalGates.gate(tag, player -> ...)`: who may cross a tagged portal, checked on the server through
  `mixin/PortalGateMixin` (a refused player is sent back; creative and spectators always pass).
- `PortalHop` (`/exile hop`, permission 2): throws the executing entity up and onto the nearest ground with two clear
  blocks above, within 6 blocks.
- Builds against Immersive Portals 6.0.7 from Modrinth; the pack ships the Sodium/Iris/DH compat fork of 6.0.7 (#425),
  whose portal classes are identical.
- Checks: Frontier's `DescentDropGameTest` (`./gradlew :exile-frontier:runGameTestServer -PwithImmersivePortals`); the
  Lens tour `mods/exile-lens/tours/portals.json` lights a Twilight pool in the full pack and drops through it.
- Limits: a converted pool is permanent (breaking its rim doesn't close it); a refused player briefly sees the far
  side before the server sends them back; two pools lit near each other share Twilight Forest's placement and may meet
  at nearby far pools.

## Broken gear (issue #37, partial)

Ordinary items using `ItemStack.hurtAndBreak` retain their stack and a persistent broken marker at the break point;
Tinkers items keep their own behavior. Broken standard item use, attack, harvesting and normal equipment modifiers
are suppressed, and a tooltip identifies the state. With the item in the main hand and a valid vanilla repair material
in the off hand, use an anvil to repair it; Smithing reduces the maximum-durability loss on broken repairs. One
material restores a quarter of maximum durability. This is an initial forge path, not the completed station system:
other skill stations, mod-specific durability and Curios effects, the crack overlay and in-client acceptance remain
in #37. Items without an `isValidRepairItem` material need a data-driven repair definition before they are covered.

## Crafting at Act 0 (issue #20)

`crafting/` (registered by `CraftingRegistry.init`). You start with no grid of your own (Ian, 2026-12-02): vanilla's 2x2
is shut, and `inventory/HandGrid` starts at ring 0, drawn blocked, until Construction's Joinery opens it 2x2 and Fine
Work 3x3 (`hand_grid.ring` grants). The first bench is a knife used on the top of a log, which turns it into that
wood's crafting stump (`LogStumps`; the knife's side is Exile Tinkers' `act0/StumpCut`; the stump has no recipe and
drops itself). One stump block
per wood (`CraftingRegistry.WOODS`; assets and data from `tools/gen_crafting_stumps.py`). The stump is worked in the
world, not in a menu: its 3x3 grid is inlaid on its top (`StumpRenderer`), starting with the 2x2.

- Use an owned cell with an item to lay one on it (sneak: the whole stack); with an empty hand to take it back.
- Sneak-use a bare cell to inlay it with coins (ring 3: 3 of `#exile_core:coins/garnet`); it must touch an owned
  cell (`CraftGrid` in `libs/exile-rules`). The cells stay on the item when the stump is broken (`exile_core:craft_cells`).
- Use a side to work the recipe on the grid (sneak with an empty hand: as many as the grid allows); the result floats
  over the grid while it matches. Every craft trains the station's skill (Construction) through `ExileXp`.
- With nothing laid out, using a side stands the recipe-card rack up on the stump (`CardRack`, a `WorldBoard`: no
  screen opens): cards lit when everything is in your inventory or containers within 4 blocks, in shade when one
  ingredient short. Point at a card and it ghosts on the grid; use it to lay a set out on the owned cells
  (`CraftGrid.place`, sliding and mirroring), sneaking for as many as you can; a short card shows what it wants.

Stations come from `data/<ns>/exile/stations/*.json` (`StationAssignments`): recipe ids (or `prefix*`), output tags
and mods per station, with a default station for the rest. A recipe crafts only at its station; your own grid
(`exile_core:hand`, also any vanilla crafting menu, via `CraftingMenuStationMixin`) makes the recipes named for it
plus any one-ingredient recipe nothing names. The vanilla crafting table no longer opens; it is a part, made on a stump.

A few recipes belong to a skill, not their station: `data/<ns>/exile/recipe_skills/*.json` (`RecipeSkills`) names
recipes (ids or globs) with a skill, a level and optionally XP per craft. The level is soft (`ReachRules` in
`libs/exile-rules`; soft by default, progression README rule 12): below it each craft may botch, spending the set
for nothing but the XP, 6% a level short up to 60%, for players and station workers alike; `"hard": true` refuses it
below the level instead, with a line saying what it needs. Recipes a rule names train its skill instead of the
station's (its `xp`, or the station's per-ingredient XP). Opt-in, recipe by recipe: the ledger's skill and level
columns are not enforced here. Grafting (`fruitsdelight:graft/*`, Farming 10, #696) was the first; the pacing keys
(`recipe_skills/pacing/`, written by `tools/progression/pacing.py`) are the rest.
Picking pays too: a `"use"` entry in `exile/skill_xp` pays when a right-click changes a block in the named state
(fruit on leaves, a ripe bush), and breaking it pays nothing.

### Big grids (issue #700)

The stump is one `StationKind` of the grid station block (`CraftingStumpBlock`, `CraftingStumpBlockEntity`; one block
entity type for all). The others are the workbench (4x4, Act 1, made on a stump), the engineering bench (5x5, Act 4, a
4x4 recipe made at the workbench) and the grand assembly table (6x6, Act 7, a 5x5 recipe made at the engineering
bench). Each grows from its 2x2 by bought cells exactly as the stump does; cell costs per ring are in its station file
(ring 4 silver, ring 5 gold, ring 6 diamond coins). Each also makes the smaller stations' recipes (`"also"`).

Recipes up to 6x6 are `exile_core:shaped` (`GridShapedRecipe`: vanilla's shaped JSON with that type; NeoForge's
pattern limit is raised to 6x6 in `CraftingRegistry.init`). A recipe's ring is its longer side
(`StationAssignments.ring`); one too big for the station it was assigned to goes to the smallest station that fits it
(`StationKind.forRing`), unless its file's station is big enough. The Ledger draws them on a `side` x `side` page per station
(`StationPages.Grid.side`). `BigGridGameTest` covers parsing, routing and a placed workbench. Retooled third-party
recipes come from `tools/progression/big_recipes.py`, which also writes each one's Create mechanical-crafting mirror.
Not yet: multiblock caps, skill-level and part gates on rings 4-6, and drawn art (#723).

## Recipe rules (2026-11-29)

The pack removes recipes with rule files (`data/<ns>/exile/recipe_rules/**.json`: `remove`, `remove_types`, `remove_outputs`, `keep`), applied inside the recipe load by `mixin/RecipeManagerRulesMixin` and `crafting/rules/RecipeRuleFiles`; the matcher is `RecipeRules` in libs/exile-rules. Core's own file removes vanilla's brewing stand and cauldron (`RecipeRulesGameTest`). A rule beats a data pack file at the same id. Reference: [docs/recipe-rules.md](../../docs/recipe-rules.md).

## Resonance faces (issue #384, part of #382)

Magic's vessels expose Liquid Resonance, so Create pipes, pumps, spouts and drains reach them (design:
`docs/progression/magic-roots.md`, Hold). Rates and rounding are exile-rules `units/ResonanceUnit`: 1 mB = 100 Botania
mana = 1 Source = 1 LP, and only whole mB cross a face (a pool with 250 mana gives 2 mB; the 50 left stay for the
spreaders), so a pump loop can never make or lose Resonance.

- `compat/resonance/`: the generic part. `LiquidResonance` is the fluid, CEI's `create_enchantment_industry:experience`
  (anything in `#c:experience` is accepted on the way in, CEI's comes out). Two ways to make a face:
  - `ResonanceStore` + `ResonanceFluidHandler`, for a vessel that holds Resonance in its own unit and has no fluid
    handler of its own: one tank, with the unit's rates, rounding and the store's per-transfer limits.
  - `RelabelledFluidHandler`, for a vessel that already pipes its own fluid at 1 mB = 1 R: its own handler does the
    work (tanks, rates), and only the fluid's name changes (Resonance in becomes its fluid; what drains is Resonance).
- `compat/botania/ManaPools`: every mana pool, diluted and fabulous included (a store over Botania's `ManaPool` API).
  A full pool is 10,000 mB, a diluted one 100 mB.
- `compat/ars/SourceJars`: the Source jar (a store over Ars' `ISourceCap`), 10,000 mB. Pipes are what fills a jar
  now that the sourcelinks are cut.
- `compat/vitae/AltarFaces`: Neo Vitae's altar (Ara Vitae) relabelled: pipes fill its input tank with Resonance as
  Essentia Vitae and drain its output tank as Resonance; Essentia Vitae still goes in, and comes out when asked for by
  name. Neo Vitae registers its own fluid handler there, and NeoForge asks providers in registration order, so
  Core's `neoforge.mods.toml` loads Core `BEFORE` Neo Vitae (an optional dependency).
- No face on the creative pool or the creative jar: they would be endless taps. Each adapter loads only with its mod
  and CEI (`ExileCompat`).
- Tests: exile-rules `ResonanceUnitTest`; `compat/resonance/ResonanceFaceGameTest`, with each mod's bodies in its own
  package (`ResonancePoolChecks`, `SourceJarChecks`, `AltarChecks`): a Create tank moves Resonance into each vessel and
  back out at the rates (the altar after its own tick moves blood to its output tank, with nothing made or lost), the
  pool's whole-mB rounding, full pools and jars refuse the rest, no face on either creative vessel, the altar's face is
  Core's (the ordering works), and Essentia Vitae still goes into the altar. Run with
  `./gradlew :exile-core:runGameTestServer -PwithMagic` (adds Botania, Ars Nouveau, Neo Vitae, Patchouli, GeckoLib,
  Modonomicon, Create, Create Dragons Plus and CEI); without it these pass as skipped, and the congruency audit fails
  on the magic mods' blocks by design with it. The transfers use `FluidUtil.tryFluidTransfer` between the tank's and
  the vessel's capabilities, the capability a Create pump uses; a powered pipe run is checked in the pack.

## The Ledger's recipes ([#253](https://github.com/cybersicilian/exilecraft/issues/253), [#1758](https://github.com/cybersicilian/exilecraft/issues/1758))

The Ledger is the pack's recipe viewer; there is no other. `recipes/` is the mechanism: a `Thing` (item, fluid, effect), a
`Leaf` (one recipe as drawn), a `PageKind`, and `RecipeBook`, which joins the pack's own pages with other mods' recipes
read through JEI (`compat/jei`; JEI's own screens are off). `recipes/page` draws the pack's pages, `recipes/found` asks the
server for loot and ores, `ledger/client/{CataloguePage,RecipesPage,PlanPage,RecipeKeys}` are the pages and keys. The
Plan's arithmetic and the Catalogue's search language are pure (`libs/exile-rules` `rules/recipes`). Another mod adds pages
with `RecipeBook.add(writer -> …)`, screens it can fill or read with `RecipeBook.screens`, and written lists with
`RecipeBook.lists`.

Every hands-on process gets a page, so a player can look up a verb the way they look up a recipe. For a new system:

- Extend `recipes/page/Page`, or lay one out with `LaidPage` (it draws the paper; you draw the rest with `Paper`'s ink).
- Read the numbers from the system's own data table, never copies of them, so the page follows a datapack change.
- Add the page in `CorePages` (or a new `PageKind`), with the block or tool as the maker or catalyst, and its text under
  `exile_core.recipes.*` (a kind's name under `recipe_kind.<ns>.<path>`) in `en_us.json`.
- A page that is a verb rather than a recipe is left out of the Plan (`Leaf.plans`).

Pages so far: stations and the crafting stump (`StationPages`, including `Inlay`, buying the outer ring),
pottery, the camp (fire lighting, salt pan, stockpiles), kitchen, guides, and alchemy (`AlchemyPages`: brews,
finishes, `Salt`, a salt's turn of the map, and `Grind`, the mortar's grinding). Exile Tinkers adds knapping and a
`Wear` page per hammerstone (its `hammer_uses`).

## Alchemy map ([#1334](https://github.com/cybersicilian/exilecraft/issues/1334))

The Exile Alchemy Map (a private Claude artifact for Ian: the 3D cauldron, every brew, ingredient and finish) is built
from the alchemy tables by `tools/alchemy_map/build.py`. The page sources are in `tools/alchemy_map/page/`; the
fields the tables don't hold (Terraria names, ingredient groups, herb habitats, which brews are new since the last
map) are in `tools/alchemy_map/carried.json`.

- `python3 mods/exile-core/tools/alchemy_map/build.py` writes the page and its `data.js` to `build/alchemy-map/`
  (not committed). Publish that folder as the artifact, at the same URL.
- `--check` exits 1 when a brew names an ingredient no table holds, an ingredient has no group, or `carried.json`
  names something the tables dropped. Run it after `gen_alchemy.py`.
- `--settle`, once the page is published, rewrites `carried.json` so the next refresh rings only what changed after
  it (the old way was copying the published `data.js` to `oldD.json`).
