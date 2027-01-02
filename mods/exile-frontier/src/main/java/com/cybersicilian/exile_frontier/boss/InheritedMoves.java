package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Each later rung takes a move from the preceding one. The regular director schedules the tell and
 * the normal boss wind-up cancels the strike if the boss falls. No arena props or extra loot are copied. */
final class InheritedMoves {
    private static final int TELL = 30;
    private static final int RANGE = 6;
    private InheritedMoves() {}

    static void tick(ServerLevel level, FrontierBoss boss, int stage) {
        if (stage <= 0 || !boss.isAlive() || boss.windingUp() || boss.tickCount % 200 != 0) return;
        var target = boss.getTarget();
        if (target == null || !target.isAlive() || target.distanceToSqr(boss) > 32 * 32) return;
        if (!boss.director().admit(target.getUUID(), level.getGameTime(), TELL)) return;
        var point = target.position();
        level.playSound(null, target.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1, 0.75f);
        level.sendParticles(ParticleTypes.END_ROD, point.x, point.y + 0.2, point.z, 40, 2, 0.08, 2, 0);
        boss.windup(TELL, () -> land(level, boss, stage, point));
    }

    private static void land(ServerLevel level, FrontierBoss boss, int stage, Vec3 point) {
        for (var player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || !boss.hasLineOfSight(player)
                    || player.position().distanceToSqr(point) > RANGE * RANGE) continue;
            switch (stage) {
                case 1 -> {
                    // The toll travels along the floor. Jump clear of it.
                    if (player.onGround()) player.hurt(boss.damageSources().mobAttack(boss), 6);
                }
                case 2 -> player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                case 3 -> {
                    Vec3 pull = boss.position().subtract(player.position()).normalize().scale(0.85);
                    player.setDeltaMovement(player.getDeltaMovement().add(pull));
                    player.hurtMarked = true;
                }
                case 4 -> player.igniteForSeconds(3);
                case 5 -> player.hurt(boss.damageSources().lava(), 4);
                case 6 -> {
                    if (player.isShiftKeyDown() && player.onGround()) continue;
                    Vec3 gust = player.position().subtract(boss.position()).normalize().scale(1.2);
                    player.setDeltaMovement(player.getDeltaMovement().add(gust.x, 0.35, gust.z));
                    player.hurtMarked = true;
                }
                default -> { }
            }
        }
    }
}
