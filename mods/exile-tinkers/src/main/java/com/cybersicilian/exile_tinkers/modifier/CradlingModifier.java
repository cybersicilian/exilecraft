package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Cradling, the Gleam Consort's Dissonant-only drop (#3147; docs/bosses/12-gleam-consort.md § Resonance modes): its
 * fight is won by cutting a friend out, and this keeps the lesson. Once each {@link #EVERY} ticks, when an ally within
 * {@link #REACH} blocks takes a hit worth more than {@link #OVER} of their health, the wearer takes half of it in
 * their place. Its one role is to share a hit. Set from its own modifier crystal, one level, on a chestplate.
 */
public final class CradlingModifier extends NoLevelsModifier {
    static final int EVERY = 2400;
    static final double REACH = 8.0;
    static final float OVER = 0.3F, SHARE = 0.5F;
    private static final String NEXT = "exile_tinkers:cradling_next";
    /** Set while a shared half is being dealt, so the share is never shared again. */
    private static boolean sharing;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CradlingModifier::onIncomingDamage);
    }

    /** Whether a hit of {@code amount} on someone with {@code max} health is one worth cradling. */
    static boolean heavy(float amount, float max) {
        return amount > max * OVER;
    }

    static boolean wears(Player p) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && ModifierUtil.getModifierLevel(chest, TinkersModifiers.CRADLING) > 0;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (sharing || !(event.getEntity() instanceof Player hit) || !(hit.level() instanceof ServerLevel level)) return;
        float amount = event.getAmount();
        if (!heavy(amount, hit.getMaxHealth())) return;
        long now = level.getGameTime();
        for (Player ally : level.getEntitiesOfClass(Player.class, hit.getBoundingBox().inflate(REACH),
                p -> p != hit && p.isAlive() && !p.isSpectator() && p.distanceTo(hit) <= REACH && wears(p))) {
            if (ally.getPersistentData().getLong(NEXT) > now) continue;
            ally.getPersistentData().putLong(NEXT, now + EVERY);
            float half = amount * SHARE;
            event.setAmount(amount - half);
            sharing = true;
            try {
                ally.hurt(event.getSource(), half);
            } finally {
                sharing = false;
            }
            level.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 1.0, ally.getZ(), 12, 0.4, 0.5, 0.4, 0.02);
            return;
        }
    }
}
