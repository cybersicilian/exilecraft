package com.cybersicilian.exile_frontier.boss.lichlord;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * A prisoner of the Pale Court (docs/bosses/33-lich-lord.md § Adds), let out of a gibbet: for {@link #FOLLOWS} ticks
 * they keep to the nearest player, and so keep that player company ({@link Company}); then they are gone. Nothing a
 * player does hurts them. Not saved: a court left empty puts its prisoners back in their gibbets.
 */
public class CourtPrisoner extends PathfinderMob {
    static final int FOLLOWS = 800;
    private static final double NEAR = 24.0;

    public CourtPrisoner(EntityType<? extends CourtPrisoner> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.FOLLOW_RANGE, NEAR);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !(source.getEntity() instanceof Player) && super.hurt(source, amount);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount >= FOLLOWS) {
            if (level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
            }
            discard();
            return;
        }
        if (tickCount % 10 != 0) return;
        Player near = level().getNearestPlayer(this, NEAR);
        if (near == null || near.isSpectator()) return;
        if (distanceToSqr(near) > 6.0) getNavigation().moveTo(near, 1.0);
        else getNavigation().stop();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
