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

    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> HEAD =
            COMPONENTS.registerComponentType("intact_tool_head", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    public static boolean intactHead(ItemStack gear) {
        return isBroken(gear) && Boolean.TRUE.equals(gear.get(HEAD));
    }

    public static boolean fits(ItemStack gear, ItemStack material) {
        return !material.isEmpty() && (intactHead(gear) && material.is(net.minecraft.world.item.Items.STICK)
                || gear.getItem().isValidRepairItem(gear, material));
    }

    public static void init(IEventBus bus) { COMPONENTS.register(bus); }
    public static boolean isBroken(ItemStack stack) { return Boolean.TRUE.equals(stack.get(BROKEN)); }
    public static boolean managed(ItemStack stack) {
        return !(stack.getItem() instanceof com.cybersicilian.exile_core.explosive.SlowMatch)
                && !FoodTable.INSTANCE.durabilityServings(stack)
                && !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("tconstruct");
    }
    /** Repair one unit of material after the caller has validated its station and skill. */
    public static boolean repair(ItemStack gear, ItemStack material, int skillLevel) {
        if (!gear.isDamageableItem() || !gear.isDamaged() || !managed(gear)
                || !fits(gear, material)) return false;
        if (intactHead(gear) && material.is(net.minecraft.world.item.Items.STICK)) {
            gear.setDamageValue(0);
            gear.remove(HEAD);
            gear.remove(BROKEN);
            com.cybersicilian.exile_core.skills.OddmentPerks.repaired(gear);
            return true;
        }
        int purity = com.cybersicilian.exile_core.chemistry.ChemistryPerks.assayGrade(material);
        return restore(gear, skillLevel, Math.clamp(purity, 0, 3));
    }

    /** A needle closes a torn seam using thread instead of an armour plate. */
    public static boolean darn(ItemStack gear, int skillLevel) {
        return isBroken(gear) && gear.isDamageableItem() && gear.isDamaged() && managed(gear)
                && restore(gear, skillLevel, 0);
    }

    /** Each assay grade repairs another quarter. Capacity loss still follows the repairer's skill. */
    private static boolean restore(ItemStack gear, int skillLevel, int purity) {
        gear.remove(HEAD);
        int maximum = GearRepair.repairedMaximum(gear.getMaxDamage(), isBroken(gear), skillLevel);
        int damage = gear.getDamageValue();
        for (int pass = 0; pass <= purity; pass++) damage = GearRepair.repairedDamage(maximum, damage);
        gear.set(DataComponents.MAX_DAMAGE, maximum);
        gear.setDamageValue(damage);
        gear.remove(BROKEN);
        com.cybersicilian.exile_core.skills.OddmentPerks.repaired(gear);
        return true;
    }

    /** Preserve the tool itself as the head. No second copy of a named or enchanted tool is created. */
    public static void breakItem(ItemStack stack, net.minecraft.world.entity.LivingEntity user) {
        if (com.cybersicilian.exile_core.skills.SmithingMakePerks.saveShell(stack)) return;
        breakItem(stack);
        if (stack.has(DataComponents.TOOL) && user instanceof net.minecraft.server.level.ServerPlayer p
                && com.cybersicilian.exile_core.skills.FeatKit.feat(p, "tinker_s_luck")) stack.set(HEAD, true);
    }

    public static void breakItem(ItemStack stack) {
        stack.set(BROKEN, true);
        var brew = stack.get(AlchemyRegistry.BREW);
        if (brew != null) stack.set(AlchemyRegistry.BREW, brew.withCharges(0));
    }
}
