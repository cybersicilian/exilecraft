package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vohr Ym Terat's thrown spike ({@code vohr_spike}; docs/bosses/24-vohr-ym-terat.md § Attacks, Pierce): the gold spike
 * she draws out of her shadow, flown as her own body ({@link BossShot}, #2065), no longer faked in gold dust. It has no
 * flight of its own: {@link VohrAttacks} carries it down the lane and back to her hand a tick at a time
 * ({@link #carry}) and keeps the hits, so it never strikes, sticks or falls by itself. Turned along each step, it
 * comes home point first. Left uncarried (she fell, the chunk saved without her) it is gone within a few ticks.
 */
public class VohrSpike extends BossShot {
    /** Ticks it may go uncarried before it is gone. */
    private static final int LOOSE = 3;
    private int carried;

    public VohrSpike(EntityType<? extends VohrSpike> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    private VohrSpike(Level level, VohrYmTeratEntity her) {
        super(FrontierRegistries.VOHR_SPIKE.get(), her, level);
        setNoGravity(true);
    }

    /** Puts her spike in the air at {@code at}, pointed along {@code dir}. */
    static VohrSpike throwFrom(ServerLevel level, VohrYmTeratEntity her, Vec3 at, Vec3 dir) {
        VohrSpike spike = new VohrSpike(level, her);
        spike.setPos(at.x, at.y, at.z);
        spike.face(dir);
        spike.yRotO = spike.getYRot();
        spike.xRotO = spike.getXRot();
        level.addFreshEntity(spike);
        return spike;
    }

    /** One tick of its run: moved to {@code at} and turned along the step from where it was. */
    void carry(Vec3 at) {
        Vec3 step = at.subtract(position());
        if (step.lengthSqr() > 1.0E-6) {
            face(step);
            setDeltaMovement(step);
        }
        setPos(at.x, at.y, at.z);
        carried = tickCount;
    }

    private void face(Vec3 dir) {
        setYRot((float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG));
        setXRot((float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    /** No flight of its own (no drag, no hit test, no step): only the entity's base tick, and gone when let go. */
    @Override
    public void tick() {
        baseTick();
        if (!level().isClientSide && tickCount - carried > LOOSE) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return false;
    }

    @Override
    protected void onHit(HitResult hit) {
        // VohrAttacks strikes the lane; the spike itself passes through.
    }
}
