package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.api.OffhandUse;
import net.neoforged.neoforge.common.ItemAbilities;

/** Vanilla use actions that accept either hand, including modded stacks advertising the same ability. */
public final class OffhandActions {
    private OffhandActions() {}

    public static void init() {
        OffhandUse.register("exile_core.ledger.offhand.shield", WornShield::isShield);
        OffhandUse.register("exile_core.ledger.offhand.strip", s -> s.canPerformAction(ItemAbilities.AXE_STRIP));
        OffhandUse.register("exile_core.ledger.offhand.till", s -> s.canPerformAction(ItemAbilities.HOE_TILL));
        OffhandUse.register("exile_core.ledger.offhand.path", s -> s.canPerformAction(ItemAbilities.SHOVEL_FLATTEN));
        OffhandUse.register("exile_core.ledger.offhand.harvest", s -> s.canPerformAction(ItemAbilities.SHEARS_HARVEST));
    }
}
