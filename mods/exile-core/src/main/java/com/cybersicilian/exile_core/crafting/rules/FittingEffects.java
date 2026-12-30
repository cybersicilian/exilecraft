package com.cybersicilian.exile_core.crafting.rules;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

/** Read the crafted stack on the server. Old equipment and unknown metals have iron's neutral behavior. */
public final class FittingEffects {
    private FittingEffects() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FittingEffects::damage);
        NeoForge.EVENT_BUS.addListener(FittingEffects::knockback);
    }

    public static FittingMetal metal(ItemStack stack, String form) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return FittingMetal.resolve(form, data == null ? "" : data.copyTag().getString("exile_" + form));
    }

    private static void damage(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        int percent = 0;
        if (event.getEntity() instanceof ServerPlayer player) {
            boolean lightning = source.is(DamageTypes.LIGHTNING_BOLT);
            if (lightning || source.is(DamageTypeTags.IS_FIRE)) {
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS}) {
                    var m = metal(player.getItemBySlot(slot), slot == EquipmentSlot.LEGS ? "wire" : "foil");
                    percent += lightning ? m.conductivity() : m.heat();
                }
            } else if (source.is(DamageTypeTags.IS_FALL)) {
                percent += metal(player.getItemBySlot(EquipmentSlot.FEET), "spring").impact();
            }
        }
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            ItemStack weapon = source.getWeaponItem();
            if (weapon != null) percent += metal(weapon, "wire").bow();
        }
        if (percent != 0) event.setAmount((float) (event.getAmount() * FittingMetal.factor(percent)));
    }

    private static void knockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isBlocking()) {
            var spring = metal(player.getUseItem(), "spring");
            if (spring.impact() != 0)
                event.setStrength((float) (event.getStrength() * FittingMetal.factor(spring.impact())));
        }
    }
}
