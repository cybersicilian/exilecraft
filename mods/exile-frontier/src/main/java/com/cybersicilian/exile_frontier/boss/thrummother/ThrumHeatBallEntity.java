package com.cybersicilian.exile_frontier.boss.thrummother;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A heat ball's body (docs/bosses/04-thrummother.md § Resonance modes, #2651): the swarm balled round a player, a
 * {@value #RADIUS}-block reach round their middle. It doesn't block anyone; it takes hits, melee or arrows, from any
 * player (the victim too, who stands inside it), and {@link ThrumHeat} breaks it at four. Never saved: a queen loaded
 * again has no ball. Every client draws it as a knot of orange bees.
 */
public class ThrumHeatBallEntity extends Entity {
    static final float RADIUS = 1.2F;
    private int hits;

    public ThrumHeatBallEntity(EntityType<? extends ThrumHeatBallEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Hits taken so far. */
    int hits() {
        return hits;
    }

    /** Server, each tick: round its victim's middle (its box runs from 0.3 below their feet). */
    void follow(Player victim) {
        Vec3 at = victim.position();
        setPos(at.x, at.y + victim.getBbHeight() / 2.0 - RADIUS, at.z);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || !(source.getEntity() instanceof Player)) return false;
        hits++;
        level().playSound(null, getX(), getY() + RADIUS, getZ(), SoundEvents.BEEHIVE_SHEAR, SoundSource.HOSTILE, 1.0F,
                0.8F + 0.15F * hits);
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        for (int i = 0; i < 3; i++) {
            double a = random.nextDouble() * Math.PI * 2.0, b = Math.acos(random.nextDouble() * 2.0 - 1.0);
            double x = Math.sin(b) * Math.cos(a) * RADIUS, y = Math.cos(b) * RADIUS, z = Math.sin(b) * Math.sin(a) * RADIUS;
            level().addParticle(ThrumRig.HEAT, getX() + x, getY() + RADIUS + y, getZ() + z, 0.0, 0.0, 0.0);
        }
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
