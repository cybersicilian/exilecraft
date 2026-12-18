package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichEntity;
import com.cybersicilian.exile_frontier.boss.dreadlich.GraveLidBlock;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A prisoner of the Fortress of Solitude (docs/places/fortress-of-solitude.md § The prisoners), let out of a gibbet.
 * For {@link #FOLLOWS} ticks they stand with whoever is nearest, and so keep that player company ({@link Company},
 * which the Cupbearer reads); then they are gone. On the Pale Court they do the one thing the Dread Lich's fight asks
 * of anybody: they go to the nearest open grave and push its lid shut, one lid every {@link #REST} ticks, as a
 * player's hand would. They never strike him. Nothing a player does hurts them; he and his dead can kill them. Not
 * saved: a court raised again has its prisoners back in their gibbets.
 */
public class CourtPrisoner extends PathfinderMob {
    static final int FOLLOWS = 800;
    /** Between one lid and the next: slower than a player who knows the fight, so they help and never carry it. */
    static final int REST = 100;
    private static final double NEAR = 24.0, REACH = 2.5;
    private int rested = REST;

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
        rested++;
        if (tickCount >= FOLLOWS) {
            if (level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
            }
            discard();
            return;
        }
        if (tickCount % 10 != 0 || !(level() instanceof ServerLevel level)) return;
        BlockPos lid = rested >= REST ? openLid(level) : null;
        if (lid != null) {
            if (lid.distToCenterSqr(position()) > REACH * REACH) {
                getNavigation().moveTo(lid.getX() + 0.5, lid.getY() + 1.0, lid.getZ() + 0.5, 1.2);
            } else if (GraveLidBlock.push(level, lid)) {
                swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                rested = 0;
            }
            return;
        }
        Player near = level.getNearestPlayer(this, NEAR);
        if (near == null || near.isSpectator()) return;
        if (distanceToSqr(near) > 6.0) getNavigation().moveTo(near, 1.0);
        else getNavigation().stop();
    }

    /** The nearest open lid of the Dread Lich's nine, while he is being fought within reach. */
    private @Nullable BlockPos openLid(ServerLevel level) {
        BlockPos best = null;
        for (DreadLichEntity lich : level.getEntitiesOfClass(DreadLichEntity.class, getBoundingBox().inflate(2 * NEAR))) {
            for (BlockPos mouth : lich.graveMouths()) {
                BlockState state = level.getBlockState(mouth);
                if (state.getBlock() instanceof GraveLidBlock && state.getValue(GraveLidBlock.STAGE) == 0
                        && (best == null || mouth.distToCenterSqr(position()) < best.distToCenterSqr(position()))) {
                    best = mouth;
                }
            }
        }
        return best;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
