package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile.rules.body.AirTank;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import static slimeknights.tconstruct.library.tools.capability.fluid.ToolTankHelper.TANK_HELPER;

/**
 * A tank of air (#1299, the Deep's gear road beside Respiration): Tinkers armour with the {@code tconstruct:tank}
 * modifier, filled with a breathing gas ({@code #exile_tinkers:breathable}: ChemLib's oxygen, {@code #c:oxygen}, from
 * electrolysis), gives back each second under water the breath the water took, drowning and the Deep's squeeze
 * alike ({@link AirTank}), until it runs dry. The pressure dose still builds; the tank holds breath, not pressure.
 * No new modifier: Tinkers' own tank, read through its tank helper.
 */
public final class BreathingTank {
    public static final TagKey<Fluid> BREATHABLE = TagKey.create(Registries.FLUID, ExileTinkers.id("breathable"));

    private BreathingTank() {
    }

    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        if (!player.isAlive() || player.isSpectator() || !player.isEyeInFluid(FluidTags.WATER)) return;
        breathe(player, BREATHABLE);
    }

    /** Tops up {@code player}'s breath from worn tanks of a {@code gas}, first piece first; returns the mB spent. */
    public static int breathe(ServerPlayer player, TagKey<Fluid> gas) {
        int spent = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!slot.isArmor() || player.getAirSupply() >= player.getMaxAirSupply()) continue;
            ItemStack stack = player.getItemBySlot(slot);
            if (!(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) continue;
            ToolStack tool = ToolStack.from(stack);
            FluidStack held = TANK_HELPER.getFluid(tool);
            if (held.isEmpty() || !held.is(gas)) continue;
            AirTank.TopUp t = AirTank.topUp(player.getAirSupply(), player.getMaxAirSupply(), held.getAmount(),
                    AirTank.TICKS_PER_MB);
            if (t.mb() <= 0) continue;
            TANK_HELPER.setFluid(tool, held.copyWithAmount(held.getAmount() - t.mb()));
            tool.updateStack(stack);
            player.setAirSupply(player.getAirSupply() + t.air());
            spent += t.mb();
        }
        return spent;
    }
}
