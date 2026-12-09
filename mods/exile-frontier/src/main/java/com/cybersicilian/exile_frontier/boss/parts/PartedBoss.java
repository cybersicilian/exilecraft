package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A {@link FrontierBoss} whose body is split into Monster Expansion's part hitboxes ({@link BossParts}): it names its
 * model, hitboxes and zones in {@link #partSpec}, and answers a broken zone in {@link #onPartBroken}. Every hit that
 * lands, on a part or on its own box, shows Monster Expansion's damage number to the player who struck it, larger
 * and brighter on a weak spot, the way its large monsters show theirs ({@link PartBlows}). An ordinary monster gets
 * the same through {@link PartedMob}. Its lost legs change how it moves ({@link Gait}): it hobbles on a knee, or falls on its
 * face and crawls.
 */
public abstract class PartedBoss extends FrontierBoss implements Parted {
    /**
     * Each zone's crack level ({@link BossParts#level}), four bits a zone in the order the spec lists them, sixteen
     * zones a long: {@link BossParts#MAX_ZONES} in all.
     */
    public static final List<EntityDataAccessor<Long>> PART_CRACKS = List.of(
            SynchedEntityData.defineId(PartedBoss.class, EntityDataSerializers.LONG),
            SynchedEntityData.defineId(PartedBoss.class, EntityDataSerializers.LONG));

    /** The game time its last leg broke and it fell ({@link Gait.GameClock}), or {@link Gait#NEVER}. */
    public static final EntityDataAccessor<Long> FELL = SynchedEntityData.defineId(PartedBoss.class, EntityDataSerializers.LONG);

    private @Nullable BossParts parts;
    private @Nullable Cracks cracks;
    private @Nullable Gait gait;

    protected PartedBoss(EntityType<? extends PartedBoss> type, Level level, BossEvent.BossBarColor color,
            BossEvent.BossBarOverlay overlay, double sealRadius) {
        super(type, level, color, overlay, sealRadius);
    }

    /** The boss's model, hitboxes and zones. Called once, after construction. */
    protected abstract BossParts.Spec partSpec();

    /** A zone just broke at {@code at}: by a blow ({@code source}), or shattered outright (null). Server only. */
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {}

    /**
     * Where the part on {@code bone} is while it is away from the body (a bell out on the wing), or null while it is on
     * it. Server only. Meanwhile its hitbox comes off the body, and its cracks and break land where it is
     * ({@link BossParts#hurtAway}).
     */
    protected @Nullable Vec3 partAway(String bone) {
        return null;
    }

    @Override
    public BossParts parts() {
        if (parts == null) {
            parts = new BossParts(this, new PartHooks<>(this, PART_CRACKS, this::partAway, this::onPartBroken), partSpec());
        }
        return parts;
    }

    /** How far its damage cracks have spread, for the renderer (client side; see {@link Cracks}). */
    @Override
    public Cracks cracks() {
        if (cracks == null) cracks = new Cracks(this, parts());
        return cracks;
    }

    @Override
    public Gait gait() {
        if (gait == null) gait = new Gait(this, () -> entityData.get(FELL));
        return gait;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        for (EntityDataAccessor<Long> cracks : PART_CRACKS) builder.define(cracks, 0L);
        builder.define(FELL, Gait.NEVER);
    }

    /**
     * Server: its last leg is gone and it falls on its face ({@link Gait}). Every blow it was winding is called off and
     * whoever it held is let go; where its body will land is marked on the floor ({@link #fallTell}) and lands
     * {@link Fall#IMPACT} ticks on ({@link Gait#land}); it starts nothing until it has pushed itself up onto its arms.
     */
    public void topple() {
        if (!(level() instanceof ServerLevel level) || entityData.get(FELL) != Gait.NEVER || !isAlive()) return;
        dropBlows();
        getNavigation().stop();
        entityData.set(FELL, level.getGameTime());
        Vec3[] lands = gait().landing();
        float attack = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        windup(Fall.IMPACT, new GroundLane(lands[0], lands[1], getBbWidth() / 2.0, fallTell()), () -> gait().land(level, attack));
        reel(Fall.RISEN);
    }

    /** What the floor where it will fall is marked in: the dust of what it is made of, unless it has its own. */
    protected ParticleOptions fallTell() {
        return new BlockParticleOption(ParticleTypes.DUST_PILLAR, parts().spec().debris());
    }

    /** The strike from the floor's two seconds (gait.py's {@code prone_strike}), and the rest it takes after one. */
    private static final int FLOOR_LENGTH = 40, FLOOR_REST = 20;
    /** It strikes only at what lies this many degrees either side of its facing: it hauls itself round slowly. */
    private static final float FLOOR_ARC = 35.0F;
    /** Its striker lost, the stump comes down this share of the way out, in a ring this much smaller, this much weaker. */
    private static final double STUMP_REACH = 0.55, STUMP_RING = 0.6;
    private static final float STUMP_WEIGHT = 0.6F;
    private long struckFromFloor = Long.MIN_VALUE / 2;

    /**
     * Server: fallen and up on its arms, its one blow ({@link Gait#STRIKE}): the {@code striker} arm raised off the floor
     * and brought down far ahead, where the clip's {@code striker} bone lands ({@link #floorStrikeAt}), through the ring
     * marked there in {@code mark}; whoever is in it is hit for {@code strike}'s weight ({@link Kneel#lands}). Only at a
     * target in the ring and before it; it lies still through the clip and rests after. Called by the melee goal and
     * by the boss's own step, since the arm reaches well past its box. {@code cue} plays the clip.
     */
    protected boolean strikeFromFloor(Entity target, String striker, Kneel.Strike strike, Runnable cue,
            ParticleOptions mark, ParticleOptions dust) {
        long now = level().getGameTime();
        if (!gait().risen() || windingUp() || now - struckFromFloor < FLOOR_LENGTH + FLOOR_REST
                || !gait().ahead(target, FLOOR_ARC)) return false;
        Vec3 at = floorStrikeAt(striker, strike);
        boolean stump = parts().broken(striker);
        double radius = strike.radius() * (stump ? STUMP_RING : 1.0);
        double dx = target.getX() - at.x, dz = target.getZ() - at.z;
        if (dx * dx + dz * dz > (radius + 0.5) * (radius + 0.5)) return false;
        Kneel.Strike blow = new Kneel.Strike(strike.reach(), radius, strike.weight() * (stump ? STUMP_WEIGHT : 1.0F));
        cue.run();
        windup(Gait.STRIKE_TELL, new GroundMark(at, radius, mark), () -> Kneel.lands(this, blow, at, dust));
        holdOnFloor();
        return true;
    }

    /**
     * Where its {@code striker} comes down from the floor: the bone's spot on the strike clip's blow frame, as its
     * fallen body lies ({@code strike}'s reach before it until its hitboxes are built); lost, its stump, short of there.
     */
    protected Vec3 floorStrikeAt(String striker, Kneel.Strike strike) {
        Vec3 head = parts().boneAt(Gait.STRIKE, Gait.STRIKE_TELL, striker);
        Vec3 at = head != null ? new Vec3(head.x, getY(), head.z) : strike.at(this);
        return parts().broken(striker) ? position().add(at.subtract(position()).scale(STUMP_REACH)) : at;
    }

    /** It lies still through a strike from the floor (or a move it starts with one), and rests after. */
    protected void holdOnFloor() {
        struckFromFloor = level().getGameTime();
        windup(FLOOR_LENGTH, () -> {});
    }

    /** Fallen, it seizes nobody: its finishers are stood up, and its arms hold it off the floor. */
    @Override
    protected boolean canFinish() {
        return !gait().prone() && super.canFinish();
    }

    /** Hobbling or crawling, it steps by its stride ({@link Gait#travel}). */
    @Override
    public void travel(Vec3 input) {
        if (level().isClientSide) super.travel(input);
        else gait().travel(input, super::travel);
    }

    /** Lying down, its box is as low as it lies. */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions standing = super.getDefaultDimensions(pose);
        return parts == null ? standing : gait().dimensions(standing);
    }

    /** Down on a knee or on its face, it can't jump. */
    @Override
    public void jumpFromGround() {
        if (gait().stance() == Limbs.Stance.STAND) super.jumpFromGround();
    }

    /** Lying on the floor, nothing shoves it. */
    @Override
    public void knockback(double strength, double x, double z) {
        if (!gait().lying()) super.knockback(strength, x, z);
    }

    /** Lying on the floor, it hauls itself over a block at most. */
    @Override
    public float maxUpStep() {
        return gait().prone() ? Math.min(1.0F, super.maxUpStep()) : super.maxUpStep();
    }

    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        return part instanceof BossPartEntity<?> hitbox && parts().hurt(hitbox, source, amount);
    }

    /**
     * Every blow, once the boss's own rules (its subclass's {@code hurt}) have had it: it lands on the part its line
     * meets, and the striker sees its damage number ({@link BossParts#struck}).
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return parts().struck(source, amount, super::hurt);
    }

    @Override
    public void tick() {
        boolean held = stopped(); // a hit-stop holds this tick's step (FrontierBoss.aiStep), so its clip holds too (#2162)
        super.tick();
        gait().tick();
        // Back on its feet (a body that regrows its legs): the next fall is a fall of its own.
        if (!level().isClientSide && entityData.get(FELL) != Gait.NEVER && !gait().prone()) entityData.set(FELL, Gait.NEVER);
        if (!level().isClientSide) parts().tick(held);
        else cracks().tick();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        parts().save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        parts().load(tag);
    }
}
