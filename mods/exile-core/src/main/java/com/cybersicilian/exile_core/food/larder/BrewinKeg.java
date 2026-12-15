package com.cybersicilian.exile_core.food.larder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Brewin' and Chewin's keg on the cellar's board (#2731). Its clock is its {@code fermentTime} of
 * {@code fermentTimeTotal}, both int fields of {@code KegBlockEntity} that count up to the whole (read off Brewin' and
 * Chewin' 4.5.0's class, #2739), and what it ferments is the
 * result of its {@code lastRecipeID}, which {@code KegFermentingMixin} hands over ({@link LastFerment}). A ferment that
 * ends as a fluid is poured by hand into mugs; the courier carries only what the keg's bottom face gives.
 *
 * <p>A keg that has fermented once is kept going (#2739, Ian 2026-12-11, "items and the keg's fluid"): once it stands
 * idle, with its goods taken and any drink poured, the courier lays its last recipe's item inputs back in through the
 * top, one to a slot, and fills its base from buckets, as {@link KegWork}'s worker does; the keg then ferments on its
 * own. The recipe is read as the worker reads it ({@link KegBrews}).
 */
final class BrewinKeg extends Ferment {
    BrewinKeg() {
        super("brewinandchewin", "keg", List.of("fermentTime"), List.of("fermentTimeTotal"));
    }

    @Override
    ItemStack brewing(ServerLevel level, BlockEntity be) {
        ResourceLocation id = be instanceof LastFerment k ? k.exile$lastFerment() : null;
        if (id == null) return ItemStack.EMPTY;
        return level.getRecipeManager().byKey(id)
                .map(h -> h.value().getResultItem(level.registryAccess()).copy())
                .orElse(ItemStack.EMPTY);
    }

    @Override
    List<Predicate<ItemStack>> refill(ServerLevel level, BlockEntity be) {
        BlockPos pos = be.getBlockPos();
        if (!ready(level, pos).isEmpty() || clock(be) != null) return List.of();
        Optional<KegBrews.Brew> brew = KegBrews.byId(level, be instanceof LastFerment k ? k.exile$lastFerment() : null);
        if (brew.isEmpty()) return List.of();   // never started: the courier doesn't pick what a keg makes
        FluidStack tank = KegWork.tank(level, pos);
        // A drink still in the tank is poured by hand first; only the batch's own base may stand in it.
        if (!tank.isEmpty() && brew.get().base().filter(b -> b.holds(tank)).isEmpty()) return List.of();
        Optional<KegWork.Lack> lack = KegWork.lack(level, pos, brew.get(), tank);
        if (lack.isEmpty()) return List.of();
        List<Predicate<ItemStack>> needs = new ArrayList<>();
        for (Ingredient input : lack.get().inputs()) needs.add(input);
        lack.get().base().ifPresent(base -> needs.add(base::fills));
        return needs;
    }

    @Override
    ItemStack load(ServerLevel level, BlockPos at, ItemStack item) {
        if (item.isEmpty()) return ItemStack.EMPTY;
        // Asked again as the keg stands now: what was planned may have been laid in by hand since.
        Optional<KegBrews.Brew> brew = KegBrews.byId(level,
                level.getBlockEntity(at) instanceof LastFerment k ? k.exile$lastFerment() : null);
        Optional<KegWork.Lack> lack = brew.flatMap(b -> KegWork.lack(level, at, b, KegWork.tank(level, at)));
        if (lack.isEmpty()) return ItemStack.EMPTY;
        if (lack.get().inputs().stream().anyMatch(input -> input.test(item))) {
            IItemHandler top = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP);
            if (top == null) return ItemStack.EMPTY;
            for (int slot = 0; slot < top.getSlots(); slot++) {   // an input in an empty slot of its own, as the worker lays it
                if (!top.getStackInSlot(slot).isEmpty() || !top.insertItem(slot, item.copyWithCount(1), false).isEmpty()) continue;
                item.shrink(1);
                level.playSound(null, at, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.4F, 1.4F);
                break;
            }
            return ItemStack.EMPTY;
        }
        if (lack.get().base().filter(base -> base.fills(item)).isEmpty()) return ItemStack.EMPTY;
        // The base: one bucket into the tank, and the emptied bucket comes back.
        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        if (tank == null) return ItemStack.EMPTY;
        FluidActionResult poured = FluidUtil.tryEmptyContainer(item.copyWithCount(1), tank, Integer.MAX_VALUE, null, true);
        if (!poured.isSuccess()) return ItemStack.EMPTY;
        item.shrink(1);
        level.playSound(null, at, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1.0F);
        return poured.getResult();
    }
}
