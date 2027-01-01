package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.SpecimenProcesses;
import com.cybersicilian.exile.rules.matter.SpecimenProcesses.*;
import com.cybersicilian.exile_core.workshop.*;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;

/** Shared server-side quote. The returned stack is detached. Never cache by item type:
 * all specimens use the same item. Never turn an unknown reference into a local one. */
public final class SpecimenMachines {
    private SpecimenMachines() {}
    public static boolean sample(ItemStack stack) {
        return MaterialBlocks.ENABLED && stack.is(SpecimenBlock.ITEM.get());
    }
    public static boolean intact(ServerLevel level,ItemStack stack) {
        return sample(stack) && SpecimenBlock.read(level,stack).filter(s->ItemStack.isSameItemSameComponents(
                stack,SpecimenBlock.stack(s.id(),s.product().phase()))).isPresent();
    }
    public record Quote(ItemStack result,Plan plan) {}
    public static Optional<Quote> quote(ServerLevel level,ItemStack stack,Station station,Conditions env) {
        if (!sample(stack)) return Optional.empty();
        return SpecimenBlock.read(level,stack).flatMap(s->{
            if (!ItemStack.isSameItemSameComponents(stack,SpecimenBlock.stack(s.id(),s.product().phase())))
                return Optional.empty(); // no laundering of attached or charged stock
            return SpecimenProcesses.plan(s.product(),station,env)
                    .map(plan->new Quote(SpecimenBlock.stack(s.id(),plan.output().phase()),plan));
        });
    }
    public static ItemStack grind(ServerLevel level,ItemStack stack) {
        return quote(level,stack,Station.MILL,Conditions.COLD).map(Quote::result).orElse(ItemStack.EMPTY);
    }
    public static Optional<Station> station(BlockState state) {
        if (!MaterialBlocks.ENABLED) return Optional.empty();
        if (state.is(Workshops.RETORT.get())) return Optional.of(Station.RETORT);
        if (state.is(Workshops.LEACHING_TUB.get())) return Optional.of(Station.TUB);
        if (state.is(Workshops.ROASTING_HEARTH.get())) return Optional.of(Station.HEARTH);
        if (state.is(Workshops.CUPEL_HEARTH.get())) return Optional.of(Station.CUPEL);
        if (state.is(Workshops.ELECTROLYSIS_CELL.get())) return Optional.of(Station.CELL);
        return Optional.empty();
    }
    public static Optional<Quote> appliance(ApplianceBlockEntity be,ItemStack stack,boolean water) {
        if (!sample(stack) || !(be.getLevel() instanceof ServerLevel level) || be.isRemoved() || be.busy())
            return Optional.empty();
        var station=station(be.getBlockState());
        if (station.isEmpty()) return Optional.empty();
        int heat=0;
        for (var dir:Direction.values())
            heat=Math.max(heat,LabApparatus.sourceHeat(level,be.getBlockPos().relative(dir)));
        return quote(level,stack,station.get(),new Conditions(heat,water,be.powered()));
    }
}
