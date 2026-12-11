package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.Blow;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An Arc Mote (docs/bosses/18-arc-tyrant.md § Adds; #3146): ball lightning thrown off a live Landfall. It drifts at the
 * nearest player at {@link #DRIFT} blocks a tick, {@link #DRIFT_WET} over water; touching someone does 15% and pops it,
 * and one hit of any kind pops it. An earthed jump throws none, so motes punish misses only. Drawn in sparks until its
 * own model; never saved.
 */
public class ArcMote extends Entity {
    static final double DRIFT = 0.12, DRIFT_WET = 0.25, TOUCH = 0.9;
    static final float WEIGHT = 0.6F;
    static final int LIFE = 600;

    private @Nullable UUID tyrant;

    public ArcMote(EntityType<? extends ArcMote> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void spark(ServerLevel level, ArcTyrantEntity owner, Vec3 at) {
        ArcMote m = FrontierRegistries.ARC_MOTE.get().create(level);
        if (m == null) return;
        m.tyrant = owner.getUUID();
        m.moveTo(at);
        level.addFreshEntity(m);
    }

    /** Motes of {@code owner} alive within {@code radius}. */
    static int count(ServerLevel level, ArcTyrantEntity owner, double radius) {
        return level.getEntitiesOfClass(ArcMote.class, owner.getBoundingBox().inflate(radius),
                m -> owner.getUUID().equals(m.tyrant)).size();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        Entity owner = tyrant == null ? null : server.getEntity(tyrant);
        if (!(owner instanceof ArcTyrantEntity t) || !t.isAlive() || tickCount > LIFE) {
            discard();
            return;
        }
        Player near = server.getNearestPlayer(this, 48.0);
        if (near != null && !near.isSpectator()) {
            Vec3 to = near.position().add(0.0, 1.0, 0.0).subtract(position());
            double speed = isInWater() || server.getFluidState(blockPosition().below()).isSource() ? DRIFT_WET : DRIFT;
            double len = to.length();
            if (len > 1.0E-3) setPos(position().add(to.scale(Math.min(speed, len) / len)));
            if (len <= TOUCH + 0.5) {
                t.strike(near, Blow.MOTE, WEIGHT, position(), 0.5);
                pop(server);
                return;
            }
        }
        if (tickCount % 2 == 0) server.sendParticles(TyrantRig.fx(TyrantRig.P_MOTE), getX(), getY(), getZ(), 2, 0.15, 0.15, 0.15, 0.0);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel server && !isRemoved()) pop(server);
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    private void pop(ServerLevel level) {
        level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), getX(), getY(), getZ(), 12, 0.3, 0.3, 0.3, 0.15);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 1.0F, 1.6F);
        discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
