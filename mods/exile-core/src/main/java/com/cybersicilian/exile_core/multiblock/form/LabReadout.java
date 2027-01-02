package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.pottery.CrucibleBlockEntity;
import com.cybersicilian.exile_core.workshop.ApplianceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import javax.annotation.Nullable;

/** Passive readings from the native owner; never owns, moves, or advances a batch. */
final class LabReadout {
    private LabReadout() {}

    static @Nullable String read(String path, BlockEntity owner) {
        if (path.equals("crucible") && owner instanceof CrucibleBlockEntity c) {
            return "Molten " + c.amount() + " mB • Capacity " + CrucibleBlockEntity.CAPACITY + " mB"
                    + (c.charge().isEmpty() ? "" : " • Charge " + c.charge().getCount());
        }
        if (!(owner instanceof ApplianceBlockEntity a)) return null;
        return switch (path) {
            case "cupel_hearth", "roasting_hearth", "retort", "leaching_tub" -> {
                var batch = a.batch();
                if (batch != null) yield "Batch remaining " + batch.ticksLeft() + " ticks";
                yield a.shownDone().isEmpty() ? "Appliance idle" : "Output waiting";
            }
            default -> null;
        };
    }
}
