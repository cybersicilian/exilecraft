package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.compat.create.tank.TankTiers;
import com.cybersicilian.exile_core.compat.create.tank.TierTankEntity;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.keep.KeepsStateTable;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Create's fluid tanks keep their fluid when broken (#2861, follow-up of #207). A connected tank holds all its fluid on
 * the controller, so no key list can carry it: each broken block takes its share onto its item instead.
 *
 * <p>The share is what Create's own split loses (checked against Create 6.0.10, {@code FluidTankBlock.onRemove} and
 * {@code ConnectivityHandler.splitMultiAndInvalidate}): breaking one block of a tank of {@code n} blocks holding
 * {@code F} leaves every other block its own one-block tank, filled in order up to {@code C} each (C = the per-block
 * capacity), and drops the rest, so the broken block's share is {@code max(0, F - (n - 1) C)}, the fluid that no longer
 * fits; a lone tank's share is all it holds. The item carries exactly that and the rest stays, so nothing dupes and
 * nothing is lost. Placing the item restores it through Create's own {@code FluidTankItem}, which reads
 * {@code TankContent} (clamped to one block) and drops the rest of the old tank's layout.
 *
 * <p>A player's survival break splits the tank in {@code onRemove} before the loot runs, so the share is read at the
 * break event ({@link KeepsState#changedByRemoval}); explosions, drills and {@code destroyBlock} read it live, before
 * the split. The creative tank is not covered: it holds a setting, not stored fluid.
 */
final class TankShares implements KeepsState {
    static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("create", "fluid_tank");

    private TankShares() {}

    static void init() {
        var shares = new TankShares();
        KeepsStateTable.code(TYPE, shares);
        for (var grade : TankTiers.GRADES) KeepsStateTable.code(grade.id(), shares);
        // Create Encased registers Create's tank entity under one type per casing material.
        for (String material : new String[] {"andesite", "brass", "zinc"})
            KeepsStateTable.code(ResourceLocation.fromNamespaceAndPath("createcasing", material + "_fluid_tank"), shares);
    }

    /** The fluid breaking this block of its tank takes out of the tank: what the rest can't hold. */
    static FluidStack share(FluidTankBlockEntity part) {
        FluidTankBlockEntity controller = part.getControllerBE();
        if (controller == null) return FluidStack.EMPTY;
        FluidStack all = controller.getTankInventory().getFluid();
        if (all.isEmpty()) return FluidStack.EMPTY;
        int blocks = controller.getWidth() * controller.getWidth() * controller.getHeight();
        long stays = (long) Math.max(0, blocks - 1) * controller.getTankSize(0);
        int amount = (int) Math.max(0, all.getAmount() - stays);
        return amount > 0 ? all.copyWithAmount(amount) : FluidStack.EMPTY;
    }

    @Override
    @Nullable
    public CompoundTag travelling(BlockEntity be, CompoundTag saved, HolderLookup.Provider registries) {
        if (!(be instanceof FluidTankBlockEntity part)) return null;
        FluidStack share = share(part);
        if (share.isEmpty()) return null;
        // Written by a FluidTank, as the block entity writes its own TankContent, so Create reads it back unchanged.
        FluidTank holder = new FluidTank(share.getAmount());
        holder.setFluid(share);
        CompoundTag tag = new CompoundTag();
        tag.put("TankContent", holder.writeToNBT(registries, new CompoundTag()));
        if (part instanceof TierTankEntity) tag.putInt("ExileTankShare", share.getAmount());
        return tag;
    }

    @Override
    public boolean changedByRemoval() { return true; }
}
