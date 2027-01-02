package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;

/** One tray write. A simulated level, a failed crop write or a short
 * withdrawal never grants a dose. A source may refuse its own refund.
 * Only that measured excess follows the stove through a rebuild. */
final class TrayDose {
    private TrayDose() {}

    static int held(ServerLevel level, FormedMachine m) {
        return GreenhouseIndex.get(level).returns(m.controllerPos()).stream()
                .filter(f -> f.is(FluidTags.WATER)).mapToInt(FluidStack::getAmount).sum();
    }

    private static void restore(ServerLevel level, BlockPos at, IItemHandler h, int slot, ItemStack item) {
        if (item.isEmpty()) return;
        var left = h.insertItem(slot, item.copy(), false);
        if (!left.isEmpty()) left = ItemHandlerHelper.insertItemStacked(h, left, false);
        if (!left.isEmpty()) Containers.dropItemStack(level, at.getX() + .5, at.getY() + 1, at.getZ() + .5, left);
    }

    /** Choose one component-exact grade. Never mix different tagged fluids. */
    private static FluidStack quote(@Nullable IFluidHandler water, FluidStack stored, int cost) {
        int need = Math.max(0, cost - stored.getAmount());
        if (need == 0) return stored.copyWithAmount(cost);
        if (water == null) return FluidStack.EMPTY;
        for (int i = 0; i < water.getTanks(); i++) {
            var sample = water.getFluidInTank(i);
            if (!sample.is(FluidTags.WATER) || (!stored.isEmpty()
                    && !FluidStack.isSameFluidSameComponents(stored, sample))) continue;
            var draw = water.drain(sample.copyWithAmount(need), SIMULATE);
            if (draw.getAmount() == need && FluidStack.isSameFluidSameComponents(sample, draw))
                return draw.copyWithAmount(cost);
        }
        return FluidStack.EMPTY;
    }

    /** null is an interrupted write, distinct from a missing ingredient. */
    @Nullable
    static HydroponicLoop.Want tryFeed(FormedMachine m, ServerLevel level,
            @Nullable IFluidHandler water, IItemHandler food, BlockPos box, int slot, int cost,
            BlockPos t, BlockState state, BedWork actions) {
        if (cost <= 0 || !level.isLoaded(t) || level.getBlockState(t) != state || !MachineSettings.running(m)
                || !(state.getBlock() instanceof HydroponicTrayBlock)
                || state.getValue(HydroponicTrayBlock.NUTRIENT) > HydroponicTrayBlock.MAX - HydroponicLoop.DOSES) return null;
        var index = GreenhouseIndex.get(level);
        var stove = m.controllerPos();
        var stored = index.returns(stove).stream().filter(f -> f.is(FluidTags.WATER))
                .findFirst().orElse(FluidStack.EMPTY);
        var recipe = quote(water, stored, cost);
        if (recipe.isEmpty()) return HydroponicLoop.Want.WATER;
        var quoted = food.extractItem(slot, 1, true).copy();
        if (quoted.getCount() != 1 || !quoted.is(HydroponicTrays.NUTRIENTS))
            return HydroponicLoop.Want.FERTILISER;
        var item = food.extractItem(slot, 1, false);
        if (item.getCount() != 1 || !ItemStack.isSameItemSameComponents(quoted, item)) {
            restore(level, box, food, slot, item);
            return HydroponicLoop.Want.FERTILISER;
        }
        int credit = Math.min(cost, stored.getAmount());
        int need = cost - credit;
        var drawn = need == 0 || water == null ? FluidStack.EMPTY : water.drain(recipe.copyWithAmount(need), EXECUTE);
        boolean exact = drawn.getAmount() == need && (need == 0 || FluidStack.isSameFluidSameComponents(recipe, drawn));
        if (exact && level.getBlockState(t) == state && MachineSettings.running(m)
                && index.debit(stove, stored, credit)) {
            var full = state.setValue(HydroponicTrayBlock.NUTRIENT,
                    state.getValue(HydroponicTrayBlock.NUTRIENT) + HydroponicLoop.DOSES);
            if (level.setBlock(t, full, Block.UPDATE_CLIENTS)) {
                actions.feed(t, item, BuiltInRegistries.FLUID.getKey(recipe.getFluid()).toString(), need);
                return HydroponicLoop.Want.NONE;
            }
            if (credit > 0) index.keep(stove, stored.copyWithAmount(credit));
        }
        if (!drawn.isEmpty() && water != null) {
            int returned = Math.clamp(water.fill(drawn.copy(), EXECUTE), 0, drawn.getAmount());
            if (returned < drawn.getAmount()) index.keep(stove, drawn.copyWithAmount(drawn.getAmount() - returned));
        }
        restore(level, box, food, slot, item);
        return exact ? null : HydroponicLoop.Want.WATER;
    }
}
