# Exile Compat

`exile_compat`: compatibility patches between mods in the pack. Each patch is a `CompatPatch` entry naming
our mixins and the mods they touch; it applies only when all of them are loaded (`CompatMixinPlugin`, and the same check
in the MixinSquared adjuster and canceller), so the jar is harmless in a pack without them.

MixinSquared (Bawnorton, MIT) is nested in the jar (jar-in-jar), so the pack needs no separate entry for it.

## Patches

| Patch | Mods | What it does |
|---|---|---|
| `SABLE_PORTAL_COLLISION` | Sable, Immersive Portals | Both `@Redirect` `Entity.collide` in `Entity.move`. `PortalCollisionAdjuster` lowers Immersive Portals' redirect to `require = 0` (Sable's wins), and `SableCollidePortalMixin` wraps the vanilla `collide` inside Sable's handler with Immersive Portals' collision step (`PortalCollision`, copied from 6.0.7). |
| `SABLE_PORTAL_TRACKING` | Sable, Immersive Portals | Immersive Portals overwrites `ChunkMap.TrackedEntity.updatePlayer`, so Sable's `TrackedEntityMixin` cannot apply. `CompatCanceller` cancels that one mixin and `SableTrackingPortalMixin` tracks a sub-level entity from the chunk it appears in, inside Immersive Portals' `ip_updateEntityTrackingStatus`. |
| `SABLE_PORTAL_STANDUP` | Sable, Immersive Portals | Client only. Immersive Portals overwrites `Player.canPlayerFitWithinBlocksAndEntitiesWhen` at priority 1000, and Mixin refuses Sable's same-priority `player_standup.PlayerMixin` wrap inside it (client crash at start-up). `CompatCanceller` cancels Sable's mixin and `SableStandupPortalMixin` (priority 1500) applies the same `noCollision` + sub-level check to Immersive Portals' method. |
| `SABLE_PORTAL_ENTITY_GETTER` | Sable, Immersive Portals | Sable replaces the level's entity getter with `SubLevelInclusiveLevelEntityGetter`; Immersive Portals casts the getter to its `IELevelEntityGetterAdapter` accessor in every nearby-portal lookup, so the client crashed with a `ClassCastException` as soon as a portal was in view. `SableEntityGetterPortalMixin` gives Sable's wrapper that accessor, passed through to the vanilla getter it wraps. |
| `NUMISMATICS` | Create: Numismatics, Exile Core, Exile Commons | Numismatics' machines on the pack's four coins (#507), in `numismatics/` and `mixin/numismatics/`. Its six denominations are revalued in copper (`Denominations`: 1c, 10c, 1s, 10s, 1g, 10g, named by our lang keys), so a spur is one copper. Vendor and Brass Depositor prices are paid from the Core purse (`Purse.pay`, which values forged coins at 0) and a Vendor buying pays into it; the Andesite Depositor takes its coin's worth the same way. A machine with no card banks its takings in its owner's account, and a Vendor with no card buys out of it. Every `BankAccount` reads and writes the Town Ledger (`LedgerAccounts`: one id across towns, summed; rises banked where most of it is, falls taken from the richest town first; before any town exists Numismatics keeps the balance and moves it in later). No Numismatics coin is ever made: new accounts start empty, coin slots show and give nothing, and the coins are in `#c:hidden_from_recipe_viewers`. Prices stay as owners set them (not indexed to the price level). GameTests: `./gradlew :exile-compat:runGameTestServer -PwithNumismatics`. |

Pinned against Immersive Portals 6.0.7 and Sable 2.0.6 (`gradle.properties`, the same files as `pack/mods/`). When
either updates, re-read the two upstream mixins (`common.collision.MixinEntity`, `common.entity_sync.MixinTrackedEntity`;
`common.collision.MixinPlayer_Collision`; `entity_sublevel_collision.EntityMixin`, `entity_tracking.TrackedEntityMixin`,
`player_standup.PlayerMixin`), run `pack/tools/mixin-clash/run.sh` for new clashes, and re-run the boot test with
`BOOT_HOLD=120` (pack/BOOT-TEST.md runs 10-12).

Numismatics is pinned at 1.1.0+neoforge-mc1.21.1 with Create 6.0.10 (`gradle.properties`). When it updates, re-read
`SliderStylePriceBehaviour.deduct/pay`, `AndesiteDepositorBlock.useItemOn`, `VendorBlockEntity` and
`AbstractDepositorBlockEntity.addCoin/lazyTick`, `BankAccount.getBalance/setBalance/save`, and the coin slots, then rerun
its GameTests. Not checked in a client yet: the price screens' labels and coin icons, and that our
`assets/numismatics/lang` lines win over Numismatics' own (the `ordering="AFTER"` dependency).

## Build

`./gradlew :exile-compat:build` from the repository root; the jar lands in `mods/exile-compat/dist/exile_compat.jar`.
Sable's API (Sable Companion) is nested inside Sable's jar, so the build extracts it to compile against
(`extractSableCompanion`); Create's nested Flywheel and Ponder are extracted the same way (`extractCreateLibraries`), and
Exile Core and Exile Commons come from the root composite build, so build from the root: `./gradlew :exile-compat:build`.
