package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.BossShot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A girder, the Crane Foreman's Girder Drop ({@code girder}; docs/bosses/14-crane-foreman.md § Phase two, #3000): its
 * own model ({@link BossShot}), let go from the hook over a 2 × 4 shadow and falling straight down onto it. Whoever
 * stands in its shadow when it lands takes 30%. It lies where it fell as sparks and sand; the girder stacks it is lifted
 * from (the Raising Yard's, {@code FightBlocks}) come with the yard.
 */
public class GirderShot extends BossShot {
    static final double GRAVITY = 0.08, HALF_LONG = 2.0, HALF_WIDE = 1.0;

    public GirderShot(EntityType<? extends GirderShot> type, Level level) {
        super(type, level);
    }

    private GirderShot(Level level, CraneForemanEntity owner) {
        super(ForemanRegistry.GIRDER.get(), owner, level);
    }

    /** Lets a girder go at {@code from}, lying along {@code yaw}, to fall straight down. */
    static GirderShot drop(ServerLevel level, CraneForemanEntity owner, Vec3 from, float yaw) {
        GirderShot g = new GirderShot(level, owner);
        g.setPos(from.x, from.y, from.z);
        g.setYRot(yaw);
        g.setDeltaMovement(0.0, -0.2, 0.0);
        level.addFreshEntity(g);
        return g;
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > 100) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return false; // it lands on its shadow, never on whoever is under its flight
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 at = hit.getLocation();
        Vec3 along = Vec3.directionFromRotation(0.0F, getYRot());
        if (getOwner() instanceof CraneForemanEntity crane) {
            for (Player p : crane.players()) {
                Vec3 d = p.position().subtract(at);
                double l = Math.abs(d.x * along.x + d.z * along.z), w = Math.abs(d.x * -along.z + d.z * along.x);
                if (l <= HALF_LONG && w <= HALF_WIDE && Math.abs(d.y) < 3.0) {
                    crane.strike(p, CraneForemanEntity.Blow.GIRDER, ForemanMoves.GIRDER, 0.2, null);
                }
            }
            crane.tally(at);
        }
        server.sendParticles(ForemanRig.fx(ForemanRig.P_SPARK), at.x, at.y + 0.3, at.z, 30, 1.5, 0.2, 0.6, 0.2);
        server.sendParticles(ForemanRig.fx(ForemanRig.P_SAND), at.x, at.y + 0.2, at.z, 30, 1.5, 0.2, 0.6, 0.1);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.0F, 0.5F);
        BossImpact.shake(server, at, 18.0, 0.5F, 10);
        discard();
    }
}
