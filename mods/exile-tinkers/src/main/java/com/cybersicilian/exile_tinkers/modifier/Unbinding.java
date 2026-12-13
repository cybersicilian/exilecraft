package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * The part of Shardglass's Unbinding that data can't say (#2050). The modifier itself is data
 * ({@code tinkering/modifiers/unbinding.json}: double melee damage to {@code #exile_tinkers:tethers}, cobweb cut at
 * once). Here: a mob on a lead is a tether too, whatever its type, so a hand-to-hand hit on it with an Unbinding tool
 * is doubled; and {@link #on} is the test Exile Frontier's strand pegs ask through {@code Tethers} (they aren't
 * living, so no damage module sees them). Not yet: the armour half (holds on the wearer halved).
 */
public final class Unbinding {
    public static final ModifierId UNBINDING = new ModifierId(ExileTinkers.id("unbinding"));
    /** Living tethers the data module already doubles against; a leashed one isn't doubled twice. */
    static final TagKey<EntityType<?>> TETHERS = TagKey.create(Registries.ENTITY_TYPE, ExileTinkers.id("tethers"));
    /** What a hit on a leashed mob is worth: the same double the data gives against the tether tag. */
    static final float LEASHED = 2.0F;

    private Unbinding() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Unbinding::onIncomingDamage);
    }

    /** Whether {@code stack} is a tool with Unbinding. */
    public static boolean on(ItemStack stack) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, UNBINDING) > 0;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Mob mob && mob.isLeashed()
                && !mob.getType().is(TETHERS)
                && event.getSource().getEntity() instanceof LivingEntity by
                && event.getSource().getDirectEntity() == by && on(by.getMainHandItem())) {
            event.setAmount(event.getAmount() * LEASHED);
        }
    }
}
