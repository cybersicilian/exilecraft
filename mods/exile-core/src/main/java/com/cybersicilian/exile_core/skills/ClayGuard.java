package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

final class ClayGuard {
    private ClayGuard() {}

    static void init() {
        add(OddJobsWaveNinePerks.TERRACOTTA_GUARD,"two clay blocks on a board or a fired figure",
                "Shape a guard, fire it in a kiln and stand it on solid ground to draw the first raid blow.",
                c -> c.edit() && (c.h.is(Items.CLAY) && c.h.getCount() >= 2 && (c.s.is(BlockTags.PLANKS) || c.at(".*board"))
                        || c.h.is(PotteryRegistry.FIRED_GUARD.get()) && c.s.isFaceSturdy(c.l,c.b,Direction.UP)), ClayGuard::shape);
    }

    private static boolean shape(PerkAction c) {
        if (c.h.is(Items.CLAY)) {
            c.h.shrink(1);
            return c.make(new ItemStack(PotteryRegistry.UNFIRED_GUARD.get()));
        }
        var b = c.b.above();
        if (!allowed(c.p,b) || !allowed(c.p,b.above())) return false;
        var guard = PotteryRegistry.GUARD.get().create(c.l);
        if (guard == null) return false;
        guard.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,c.p.getYRot()+180,0);
        guard.setYBodyRot(guard.getYRot());
        guard.setYHeadRot(guard.getYRot());
        if (!c.l.noCollision(guard) || !c.l.addFreshEntity(guard)) return false;
        c.h.shrink(1);
        return true;
    }
}
