package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile.rules.GearRepair;
import net.minecraft.core.component.DataComponents;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Persistent, network-synchronized broken state for ordinary damageable items. */
public final class BrokenGear {
    private BrokenGear() {}
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> BROKEN =
            COMPONENTS.registerComponentType("broken", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    public static void init(IEventBus bus) { COMPONENTS.register(bus); }
    public static boolean isBroken(ItemStack stack) { return Boolean.TRUE.equals(stack.get(BROKEN)); }
    public static boolean managed(ItemStack stack) {
        return !FoodTable.INSTANCE.durabilityServings(stack)
                && !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("tconstruct");
    }
    /** Repair one unit of material after the caller has validated its station and skill. */
    public static boolean repair(ItemStack gear, ItemStack material, int skillLevel) {
        if (!gear.isDamageableItem() || !gear.isDamaged() || !managed(gear)
                || material.isEmpty() || !gear.getItem().isValidRepairItem(gear, material)) return false;
        int maximum = GearRepair.repairedMaximum(gear.getMaxDamage(), isBroken(gear), skillLevel);
        int damage = GearRepair.repairedDamage(maximum, gear.getDamageValue());
        gear.set(DataComponents.MAX_DAMAGE, maximum);
        gear.setDamageValue(damage);
        gear.remove(BROKEN);
        return true;
    }

    public static void breakItem(ItemStack stack) {
        stack.set(BROKEN, true);
        var brew = stack.get(AlchemyRegistry.BREW);
        if (brew != null) stack.set(AlchemyRegistry.BREW, brew.withCharges(0));
    }
}
