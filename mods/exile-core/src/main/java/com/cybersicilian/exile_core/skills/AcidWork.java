package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.chemistry.ChemistryFieldPerks;
import com.cybersicilian.exile_core.chemistry.ChemistryFieldPerks.Reaction;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.lockpick.Locks;
import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Test an exposed spill and trace its connected flow. A tank, machine or waterlogged block is never paving. */
final class AcidWork {
    private AcidWork() {}

    static void init() {
        add("corrosion.litmus", "plain paper and a spill", "Test a spill and trace acid up to eight blocks to its nearest connected source.",
                c -> c.h.is(Items.PAPER) && !c.h.has(DataComponents.CUSTOM_DATA) && !c.h.has(DataComponents.CUSTOM_NAME)
                        && c.pool() != null, AcidWork::trace);
        add("corrosion.neutralise", "ash, lime or bone meal", "Turn one exposed square of acid into a clay stepping stone.",
                c -> (c.h.is(Items.BONE_MEAL) || c.hand("(?:.*_)?(?:ash|ashes|lime|quicklime|slaked_lime)"))
                        && paving(c) != null, c -> {
            BlockPos pos = paving(c);
            if (pos == null || !c.l.setBlockAndUpdate(pos, Blocks.CLAY.defaultBlockState())) return false;
            if (!c.p.isCreative()) c.h.shrink(1);
            sound(c.p, SoundEvents.FIRE_EXTINGUISH, 1);
            return true;
        });
    }

    private static BlockPos paving(PerkAction c) {
        BlockPos pos = c.pool();
        if (pos == null || !allowed(c.p,pos) || Locks.keepsOut(c.l,pos,c.p)) return null;
        return ChemistryFieldPerks.reaction(c.l.getFluidState(pos).getType()) == Reaction.ACID ? pos : null;
    }

    private static boolean trace(PerkAction c) {
        BlockPos pos = c.pool();
        if (pos == null) return false;
        var fluid = c.l.getFluidState(pos).getType();
        boolean acid = ChemistryFieldPerks.reaction(fluid) == Reaction.ACID;
        BlockPos source = null;
        if (acid) {
            var pending = new ArrayDeque<BlockPos>();
            var seen = new HashSet<BlockPos>();
            pending.add(pos);
            seen.add(pos);
            while (!pending.isEmpty() && seen.size() <= 512) {
                var here = pending.remove();
                if (c.l.getFluidState(here).isSource()) { source = here; break; }
                for (var dir : Direction.values()) {
                    if (dir == Direction.DOWN) continue;
                    var next = here.relative(dir);
                    if (pos.distSqr(next) > 64 || !c.l.hasChunkAt(next) || !seen.add(next)) continue;
                    var other = c.l.getFluidState(next);
                    if (!other.isEmpty() && fluid.isSame(other.getType())) pending.add(next);
                }
            }
        }
        if (!c.p.isCreative()) c.h.shrink(1);
        if (source != null) Cue.mark(c.p, source);
        c.p.displayClientMessage(Component.literal(!acid ? "No acid" : source == null ? "Acid · source out of reach"
                : "Acid · source " + source.toShortString()), true);
        ExileXp.awardFirst(c.p, Skill.named("corrosion"), 3.0, "litmus:" + BuiltInRegistries.FLUID.getKey(fluid));
        return true;
    }
}
