package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.Tethers;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * A peg of the Splinter Matriarch's web ({@link MatriarchWeb}): a crystal spike driven into the hollow's wall, or onto a
 * crystal post of its own, holding one end of a strand. It takes {@link #SHARE} of her max health to snap (from anyone
 * but her: her own shards and the world's fire don't touch it), cracking in three stages on the way; snapped, its
 * strand falls with a twang, the strand's other peg comes out of the wall, and if she was on that strand she is Dropped.
 * The low peg of each strand draws it, from itself round the knot to the high peg, and the web's silk on its side of
 * the hub (client {@code WebSilk}).
 */
public class StrandPegEntity extends Entity {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** Its box, 0.6 blocks a side. */
    public static final float SIZE = 0.6F;
    /** A peg's health as a share of hers, so pegs scale with her (#13's plan: 6%). */
    static final float SHARE = 0.06F;
    /** Its health when she can't be found to measure by. */
    private static final float ALONE = 12.0F;
    /** Ticks it waits with her hollow loaded and her nowhere in it before it lets go: a web left over from a kill unloaded. */
    private static final int ORPHAN = 1200;
    /** Crack stages it shows before it snaps. */
    public static final int STAGES = 3;

    private static final EntityDataAccessor<Integer> CRACK = SynchedEntityData.defineId(StrandPegEntity.class,
            EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POST = SynchedEntityData.defineId(StrandPegEntity.class,
            EntityDataSerializers.INT);
    private static final EntityDataAccessor<Direction> FACING = SynchedEntityData.defineId(StrandPegEntity.class,
            EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Boolean> DRAWS = SynchedEntityData.defineId(StrandPegEntity.class,
            EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3f> KNOT = SynchedEntityData.defineId(StrandPegEntity.class,
            EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> FAR = SynchedEntityData.defineId(StrandPegEntity.class,
            EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> HUB = SynchedEntityData.defineId(StrandPegEntity.class,
            EntityDataSerializers.VECTOR3);

    private @Nullable UUID owner;
    private int strand = -1;
    private float taken;
    private int orphaned;
    /** Her hollow's centre, where the orphan check looks for her. */
    private Vec3 hollow = Vec3.ZERO;

    public StrandPegEntity(EntityType<? extends StrandPegEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Drives it for strand {@code strand} of {@code owner}'s web; the strand's low peg is given the rest of its line. */
    void anchor(SplinterMatriarchEntity owner, int strand, Direction facing, int post, @Nullable Vec3 knot, @Nullable Vec3 far) {
        this.owner = owner.getUUID();
        this.strand = strand;
        Vec3 centre = owner.web().centre();
        hollow = centre == null ? owner.position() : centre;
        entityData.set(HUB, hollow.add(0, MatriarchWeb.KNOT_HEIGHT, 0).toVector3f());
        entityData.set(FACING, facing);
        entityData.set(POST, post);
        entityData.set(DRAWS, knot != null && far != null);
        if (knot != null && far != null) {
            entityData.set(KNOT, knot.toVector3f());
            entityData.set(FAR, far.toVector3f());
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CRACK, 0);
        builder.define(POST, 0);
        builder.define(FACING, Direction.UP);
        builder.define(DRAWS, false);
        builder.define(KNOT, new Vector3f());
        builder.define(FAR, new Vector3f());
        builder.define(HUB, new Vector3f());
    }

    /** How cracked it is, 0 whole to {@link #STAGES} about to snap. */
    public int crack() {
        return entityData.get(CRACK);
    }

    /** How tall the post it stands on is, in blocks (0: it is in a wall). */
    public int post() {
        return entityData.get(POST);
    }

    /** The way its point faces, out of the wall. */
    public Direction facing() {
        return entityData.get(FACING);
    }

    /** Whether this peg draws its strand (the low one does). */
    public boolean draws() {
        return entityData.get(DRAWS);
    }

    /** The strand's point on the knot, and its far end (the high peg's middle). */
    public Vec3 knot() {
        return new Vec3(entityData.get(KNOT));
    }

    public Vec3 far() {
        return new Vec3(entityData.get(FAR));
    }

    /** The middle of the web's hub ring, which every strand's knot point circles: the pegs of one web share it. */
    public Vec3 hub() {
        return new Vec3(entityData.get(HUB));
    }

    /** The middle of its box, where its strand is tied. */
    public Vec3 eye() {
        return position().add(0, SIZE / 2, 0);
    }

    int strand() {
        return strand;
    }

    private @Nullable SplinterMatriarchEntity owner(ServerLevel level) {
        return owner != null && level.getEntity(owner) instanceof SplinterMatriarchEntity her && her.isAlive() ? her : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && tickCount % 20 == 0) {
            boolean looked = level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(hollow)));
            if (!looked || owner(level) != null) {
                orphaned = 0;
            } else if ((orphaned += 20) >= ORPHAN) {
                pull();
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity by = source.getEntity();
        if (!(level() instanceof ServerLevel level) || isRemoved() || by == null || by instanceof SplinterMatriarchEntity
                || isInvulnerableTo(source)) {
            return false;
        }
        SplinterMatriarchEntity her = owner(level);
        if (her != null && her.hollow().clinks(level, source, eye())) return false; // from too far out: it clinks off
        take(level, amount * Tethers.against(source)); // Unbinding cuts a peg at double (#2050)
        return true;
    }

    /** One of her shatter-runs went along its strand: it cracks by {@code share} of its health (§ Phase two). */
    void fray(float share) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        SplinterMatriarchEntity her = owner(level);
        take(level, share * (her == null ? ALONE : her.getMaxHealth() * SHARE));
    }

    /** Takes {@code amount}: cracks it by stages, and at its whole health snaps its strand. */
    private void take(ServerLevel level, float amount) {
        SplinterMatriarchEntity her = owner(level);
        float health = her == null ? ALONE : her.getMaxHealth() * SHARE;
        taken += amount;
        int stage = Math.min(STAGES, (int) (taken / health * (STAGES + 1)));
        Vec3 at = eye();
        boolean wider = stage > crack();
        entityData.set(CRACK, stage);
        level.sendParticles(FX.get("shard"),
                at.x, at.y, at.z, wider ? 16 : 5, 0.2, 0.2, 0.2, 0.1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, wider ? 1.6F : 0.9F,
                0.8F + 0.15F * stage);
        if (taken >= health) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.HOSTILE, 3.0F, 0.5F);
            if (her != null) {
                her.strandSnapped(strand);
            } else {
                pull();
            }
        }
    }

    /** Comes out of the wall: its strand is down (or the web is), and it shatters where it was. */
    void pull() {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            Vec3 at = eye();
            level.sendParticles(FX.get("shard"),
                    at.x, at.y, at.z, 24, 0.25, 0.25, 0.25, 0.15);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.5F, 0.9F);
        }
        discard();
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    /** The strand it draws is seen whenever any of it is in view, not only the peg. */
    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling();
        if (!draws()) return box;
        // Its silk runs out to the spiral between its arms and the next ones round, anywhere over the hollow.
        return box.minmax(new AABB(knot(), far()).inflate(0.2)).minmax(new AABB(hub(), hub()).inflate(16.0, 8.0, 16.0));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        strand = tag.getInt("Strand");
        taken = tag.getFloat("Taken");
        hollow = new Vec3(tag.getDouble("HollowX"), tag.getDouble("HollowY"), tag.getDouble("HollowZ"));
        entityData.set(CRACK, tag.getInt("Crack"));
        entityData.set(POST, tag.getInt("Post"));
        entityData.set(FACING, Direction.from3DDataValue(tag.getInt("Facing")));
        entityData.set(DRAWS, tag.getBoolean("Draws"));
        entityData.set(KNOT, new Vector3f(tag.getFloat("KnotX"), tag.getFloat("KnotY"), tag.getFloat("KnotZ")));
        entityData.set(FAR, new Vector3f(tag.getFloat("FarX"), tag.getFloat("FarY"), tag.getFloat("FarZ")));
        // A peg saved before the hub was kept takes the hollow's middle at the knot's height.
        entityData.set(HUB, tag.contains("HubX")
                ? new Vector3f(tag.getFloat("HubX"), tag.getFloat("HubY"), tag.getFloat("HubZ"))
                : hollow.add(0, MatriarchWeb.KNOT_HEIGHT, 0).toVector3f());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Strand", strand);
        tag.putFloat("Taken", taken);
        tag.putDouble("HollowX", hollow.x);
        tag.putDouble("HollowY", hollow.y);
        tag.putDouble("HollowZ", hollow.z);
        tag.putInt("Crack", crack());
        tag.putInt("Post", post());
        tag.putInt("Facing", facing().get3DDataValue());
        tag.putBoolean("Draws", draws());
        Vector3f knot = entityData.get(KNOT), far = entityData.get(FAR);
        tag.putFloat("KnotX", knot.x);
        tag.putFloat("KnotY", knot.y);
        tag.putFloat("KnotZ", knot.z);
        tag.putFloat("FarX", far.x);
        tag.putFloat("FarY", far.y);
        tag.putFloat("FarZ", far.z);
        Vector3f hub = entityData.get(HUB);
        tag.putFloat("HubX", hub.x);
        tag.putFloat("HubY", hub.y);
        tag.putFloat("HubZ", hub.z);
    }
}
