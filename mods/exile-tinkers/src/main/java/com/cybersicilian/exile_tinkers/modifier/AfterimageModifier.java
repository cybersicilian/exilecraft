package com.cybersicilian.exile_tinkers.modifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Afterimage, the Remembered Fall's Dissonant-only drop (#3454; docs/bosses/21-echoes.md § Resonance modes): its
 * fight shows every blow three seconds early, and this keeps the lesson. Once every {@value #EVERY} ticks, a hit that
 * would take more than {@link #OVER} of the wearer's health lands {@value #LATER} ticks later on the spot where they
 * stood, and misses if they have moved off it. Its one role is to hold a blow. One level, on a chestplate.
 */
public final class AfterimageModifier extends NoLevelsModifier {
    static final int EVERY = 400, LATER = 60;
    static final float OVER = 0.3F;
    static final double SPOT = 1.5;
    private static final String NEXT = "exile_tinkers:afterimage_next";

    private record Held(ServerPlayer who, Vec3 at, DamageSource source, float damage, long due) {}

    private static final List<Held> PENDING = new ArrayList<>();
    /** Set while a held blow lands, so it is not held again. */
    private static boolean landing;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(AfterimageModifier::onDamage);
        NeoForge.EVENT_BUS.addListener(AfterimageModifier::onServerTick);
    }

    static boolean wears(Player p) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && ModifierUtil.getModifierLevel(chest, TinkersModifiers.AFTERIMAGE) > 0;
    }

    /** Whether a held blow still finds its mark: they stand within {@link #SPOT} of where they stood. */
    static boolean finds(Vec3 stood, Vec3 now) {
        return stood.distanceToSqr(now) <= SPOT * SPOT;
    }

    static void onDamage(LivingDamageEvent.Pre event) {
        if (landing || !(event.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        float damage = event.getNewDamage();
        if (damage <= p.getMaxHealth() * OVER || !wears(p)) return;
        long now = level.getGameTime();
        if (p.getPersistentData().getLong(NEXT) > now) return;
        p.getPersistentData().putLong(NEXT, now + EVERY);
        event.setNewDamage(0.0F);
        PENDING.add(new Held(p, p.position(), event.getSource(), damage, now + LATER));
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0, p.getZ(), 16, 0.3, 0.8, 0.3, 0.0);
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        List<Held> due = new ArrayList<>();
        for (Iterator<Held> it = PENDING.iterator(); it.hasNext(); ) {
            Held h = it.next();
            if (h.who.isRemoved() || !h.who.isAlive()) it.remove();
            else if (h.who.level().getGameTime() >= h.due) {
                it.remove();
                due.add(h);
            } else if (h.who.level() instanceof ServerLevel level && level.getGameTime() % 5 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, h.at.x, h.at.y + 1.0, h.at.z, 3, 0.25, 0.7, 0.25, 0.0); // the image
            }
        }
        for (Held h : due) {
            if (!finds(h.at, h.who.position())) continue;
            landing = true;
            try {
                h.who.invulnerableTime = 0;
                h.who.hurt(h.source, h.damage);
            } finally {
                landing = false;
            }
        }
    }
}
