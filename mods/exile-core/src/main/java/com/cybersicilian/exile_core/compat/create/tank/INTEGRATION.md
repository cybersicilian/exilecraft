# Tier Tank Integration (#3897)

The coordinator must call `TankTiers.init(modBus)` from `CreateCompat.init`, while Create is present, and register `TierTankGameTest.class` in its existing `RegisterGameTestsEvent` listener. Add `create.TankPlacementMixin`, `create.TankJoinMixin`, and `create.TankSplitMixin` to `exile_core.compat.mixins.json` under the existing Create-gated mixin configuration. These hooks are required before the restored block, item and block entity IDs can load. They are intentionally outside this package's ownership.

Run both `reinforcedLegacyReloadTwice` and `laminatedLegacyReloadTwice`, then verify disposable populated .10.2 saves on integrated and dedicated servers, including two save/restart cycles, joined tanks, item-held shares and a direct version skip. The constructed tags are regression inputs, not evidence that real legacy worlds loaded.
