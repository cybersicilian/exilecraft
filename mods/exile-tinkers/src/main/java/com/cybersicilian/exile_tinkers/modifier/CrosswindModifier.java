package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Crosswind, the Keeper of Winds' Dissonant-only drop (#3455; docs/bosses/aether-side-bosses.md § Keeper of Winds,
 * where the plan called it Windward, the name the Iron Harrier's climb already holds), set in a chestplate: while the
 * wearer sprints, a shot that would strike them is turned aside and flies on past, once each {@value #EVERY} ticks.
 * The Keeper's lesson was to use the wind, not shelter from it; this is the wind used. Arrow Catching takes arrows
 * out of the air by chance and keeps them; this turns any one shot, and only for a runner.
 */
public final class CrosswindModifier extends NoLevelsModifier {
    static final int EVERY = 60;
    /** How far round a turned shot swings, in degrees, and what it keeps of its speed. */
    static final float TURN = 70.0F;
    static final double KEPT = 0.7;
    private static final String NEXT = "exile_tinkers:crosswind_next";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CrosswindModifier::onImpact);
    }

    static void onImpact(ProjectileImpactEvent event) {
        Projectile shot = event.getProjectile();
        if (shot.level().isClientSide || !(event.getRayTraceResult() instanceof EntityHitResult hit)) return;
        if (!(hit.getEntity() instanceof Player runner) || !runner.isSprinting() || shot.getOwner() == runner) return;
        if (!Worn.has(runner.getItemBySlot(EquipmentSlot.CHEST), TinkersModifiers.CROSSWIND)) return;
        long now = runner.level().getGameTime();
        if (!ready(runner.getPersistentData().getLong(NEXT), now)) return;
        runner.getPersistentData().putLong(NEXT, now + EVERY);
        event.setCanceled(true);
        // it swings to the side it was already passing on, so it never turns back through the runner
        Vec3 toRunner = runner.position().subtract(shot.position());
        Vec3 speed = shot.getDeltaMovement();
        boolean left = speed.x * toRunner.z - speed.z * toRunner.x > 0;
        shot.setDeltaMovement(turned(speed, left));
        shot.hurtMarked = true;
        if (runner.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.GUST, runner.getX(), runner.getY(0.6), runner.getZ(), 1, 0, 0, 0, 0);
            level.playSound(null, runner.getX(), runner.getY(), runner.getZ(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, 0.8F, 1.2F);
        }
    }

    /** Whether the wind has gathered again: {@code next} is the game time it may turn a shot. */
    static boolean ready(long next, long now) {
        return now >= next;
    }

    /** A shot's speed swung {@link #TURN} degrees round to one side, a little slower. */
    static Vec3 turned(Vec3 speed, boolean left) {
        return speed.yRot((float) Math.toRadians(left ? TURN : -TURN)).scale(KEPT);
    }
}
