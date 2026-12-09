package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Updraft, the Gale Orrery's Dissonant-only drop (#1019; docs/bosses/08-gale-orrery.md, DESIGN-CALLS bosses 11), set
 * in boots: jump while crouching and the wind throws you about five blocks straight up, once every {@value #COOLDOWN}
 * ticks, with no fall damage from that launch. Movement is the client's, so each side launches its own player: the
 * client moves, the server remembers the launch to forgive the fall.
 */
public final class UpdraftModifier extends NoLevelsModifier {
    /** Upward speed of the launch: about five blocks of rise under vanilla gravity and drag. */
    static final double LAUNCH = 0.95;
    static final int COOLDOWN = 200;
    private static final String AT = "exile_tinkers:updraft_at", UP = "exile_tinkers:updraft_up";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(UpdraftModifier::onJump);
        NeoForge.EVENT_BUS.addListener(UpdraftModifier::onFall);
    }

    static boolean worn(Player player) {
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
        return !feet.isEmpty() && ModifierUtil.getModifierLevel(feet, TinkersModifiers.UPDRAFT) > 0;
    }

    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player) || !player.isShiftKeyDown() || !worn(player)) return;
        CompoundTag data = player.getPersistentData();
        long now = player.level().getGameTime();
        if (data.contains(AT) && now - data.getLong(AT) < COOLDOWN) return;
        data.putLong(AT, now);
        data.putBoolean(UP, true);
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x, LAUNCH, v.z);
        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_JUMP,
                    SoundSource.PLAYERS, 0.8F, 1.2F);
            level.sendParticles(ParticleTypes.GUST, player.getX(), player.getY(), player.getZ(), 1, 0, 0, 0, 0);
        }
    }

    /** The launch's own fall is forgiven; the next fall is not. */
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        CompoundTag data = player.getPersistentData();
        if (!data.getBoolean(UP)) return;
        data.remove(UP);
        event.setDistance(0);
        event.setDamageMultiplier(0);
    }
}
