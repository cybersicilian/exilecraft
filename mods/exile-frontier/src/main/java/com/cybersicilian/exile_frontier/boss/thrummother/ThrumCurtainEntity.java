package com.cybersicilian.exile_frontier.boss.thrummother;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How a curtain of bees is shown ({@link ThrumCurtains}, #2581): an effect at the arena's centre with no hitbox, its
 * arm's angle, gap, next gap, peels and stand synced, so every client draws the same wall of bees from the dance
 * floor's edge to the wall, its gap glowing gold and the gap's next place glowing before it moves. The queen keeps the
 * state and moves it; this only carries it. Its render box is the whole arena, so the wall is drawn when she is off
 * screen. Drawn twice over: its body by {@code client/ThrumCurtainRenderer} (#2652), a translucent wall of moving
 * bees with its gap glowing gold, and its loose bees as the swarm's particles; a lit pot's smoke parts both.
 */
public class ThrumCurtainEntity extends Entity {
    private static final EntityDataAccessor<Float> ANGLE = SynchedEntityData.defineId(ThrumCurtainEntity.class,
            EntityDataSerializers.FLOAT);
    /** Gap band, next gap band (0 when not yet warned) and the peeled bands, packed; bit 12 is the stand. */
    private static final EntityDataAccessor<Integer> GAPS = SynchedEntityData.defineId(ThrumCurtainEntity.class,
            EntityDataSerializers.INT);
    private static final int STAND = 1 << 12;

    public ThrumCurtainEntity(EntityType<? extends ThrumCurtainEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Server: this tick's curtain. */
    void show(float angle, int gapBand, int nextGap, int peels, boolean standing) {
        entityData.set(ANGLE, angle);
        entityData.set(GAPS, gapBand | nextGap << 4 | (peels & 0x1F) << 6 | (standing ? STAND : 0));
    }

    public float angle() {
        return entityData.get(ANGLE);
    }

    public int gapBand() {
        return entityData.get(GAPS) & 0xF;
    }

    public int nextGap() {
        return entityData.get(GAPS) >> 4 & 0x3;
    }

    public boolean peeled(int band) {
        return (entityData.get(GAPS) >> 6 & 1 << band) != 0;
    }

    public boolean standing() {
        return (entityData.get(GAPS) & STAND) != 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) draw();
    }

    // ---- its shape, for the renderer (client/ThrumCurtainRenderer, #2652) ----

    /** What a slice of the arm at a radius is: bees, its glowing gap, the gap's next place (warned), or open. */
    public enum Slice { BEES, GAP, WARNED, OPEN }

    /** From the dance floor's edge to the wall, blocks from the centre. */
    public static final double FROM = ThrumCurtains.INNER, TO = ThrummotherEntity.WALL, THICK = ThrumCurtains.THICK;

    /** The wall's height {@code r} out: floor to dome, lower toward the wall as the dome is. */
    public static double height(double r) {
        return ThrumCurtains.HEIGHT * (1.0 - 0.4 * r / ThrummotherEntity.WALL);
    }

    /** The unit vector along its arm, and across it. */
    public Vec3 arm() {
        return ThrumDance.alongDegrees(angle());
    }

    /** The slice {@code r} out: a peel opens it, its gap glows, the gap's next place glows before it moves. */
    public Slice slice(double r) {
        if (peeled(ThrumDance.bandOf(Vec3.ZERO, new Vec3(r, 0.0, 0.0)))) return Slice.OPEN;
        if (Math.abs(r - ThrumCurtains.mid(gapBand())) <= 1.5) return Slice.GAP;
        if (nextGap() != 0 && Math.abs(r - ThrumCurtains.mid(nextGap())) <= 1.5) return Slice.WARNED;
        return Slice.BEES;
    }

    /** Whether a lit smoke pot parts it at {@code at} (#2580): its pots' blocks say, on a client too. */
    public boolean smoked(Vec3 at) {
        return RoyalChamber.smokeAt(level(), BlockPos.containing(position()), at);
    }

    /** Client: the wall as a cloud of bees, thick where it is whole, gold glints in its gap and where it will open. */
    private void draw() {
        RandomSource random = level().getRandom();
        Vec3 centre = position();
        Vec3 arm = ThrumDance.alongDegrees(angle());
        Vec3 side = new Vec3(-arm.z, 0.0, arm.x);
        int bees = standing() ? 50 : 36;
        for (int i = 0; i < bees; i++) {
            double r = ThrumCurtains.INNER + random.nextDouble() * (ThrummotherEntity.WALL - ThrumCurtains.INNER);
            Slice slice = slice(r);
            if (slice == Slice.OPEN) continue;
            double across = (random.nextDouble() - 0.5) * ThrumCurtains.THICK;
            double up = random.nextDouble() * height(r);
            Vec3 at = centre.add(arm.scale(r)).add(side.scale(across)).add(0.0, up, 0.0);
            if (smoked(at)) continue; // smoke parts it
            if (slice != Slice.BEES) {
                if (random.nextInt(3) == 0) level().addParticle(ThrumRig.SHIMMER, at.x, at.y, at.z, 0.0, 0.0, 0.0);
            } else {
                level().addParticle(ThrumRig.fx(ThrumRig.P_SWARM), at.x, at.y, at.z,
                        side.x * 0.05 * (random.nextDouble() - 0.5), 0.01, side.z * 0.05 * (random.nextDouble() - 0.5));
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ANGLE, 0.0F);
        builder.define(GAPS, 2);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(ThrummotherEntity.WALL + 2.0, ThrumCurtains.HEIGHT, ThrummotherEntity.WALL + 2.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
