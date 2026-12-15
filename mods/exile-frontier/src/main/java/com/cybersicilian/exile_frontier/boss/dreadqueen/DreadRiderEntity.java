package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity.Blow;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.PartedMob;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * One of the Dread Queen's riders (docs/bosses/29-dread-queen.md § Attacks, § Adds): a dead knight on a black horse,
 * carrying one of her standards, one model ({@code dread_rider}). It walks the track round her dais until she sends it
 * down a lane in the Charge ({@link #charge}). It cannot die while she lives; it can be <b>unseated</b>
 * ({@link #unseat}), the fight's verb, three ways:
 * <ul>
 *   <li>strike the standard's cloth until it tears away ({@link #STANDARD}, a {@link #STANDARD_SHARE} of its health);</li>
 *   <li>break a foreleg ({@link #LEG_FL}, {@link #LEG_FR});</li>
 *   <li>set a block in its lane: the horse cannot cross it and falls.</li>
 * </ul>
 * The pole is iron and takes nothing (×0). An unseated knight fights on foot {@link #UNSEATED} ticks
 * ({@link #UNSEATED_SOLO} for a lone player; the knight on foot is {@link DreadCourts}'), then lifts the pole again
 * and remounts, its standard and legs whole, unless its court's colours were taken ({@link DreadCourts#mayRemount}).
 * Its court's colour ({@link #colour}) is synced: its cloth glows in it. In the Review ({@link DreadReview}) it rides
 * the track in single file at a gallop ({@link #review}). A horse with a broken foreleg hobbles on three legs
 * ({@code hobble_left}, {@code hobble_right}) once its knight is up again and until the leg mends. It is never saved: the
 * Queen calls her riders out again on loading.
 */
public class DreadRiderEntity extends PartedMob implements GeoEntity {
    static final String MODEL = "dread_rider";
    static final String HORSE = "rider_horse", KNIGHT = "rider_knight", STANDARD = "rider_cloth", POLE = "rider_pole",
            LEG_FL = "rider_leg_fl", LEG_FR = "rider_leg_fr", LEG_BL = "rider_leg_bl", LEG_BR = "rider_leg_br";
    static final float STANDARD_SHARE = 0.25F, FORELEG_SHARE = 0.2F;

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), 1.0F,
            List.of(BossParts.Hitbox.of(HORSE), BossParts.Hitbox.of("rider_neck", HORSE),
                    BossParts.Hitbox.of("rider_head", HORSE),
                    BossParts.Hitbox.of(LEG_FL), BossParts.Hitbox.of("rider_shin_fl", LEG_FL),
                    BossParts.Hitbox.of(LEG_FR), BossParts.Hitbox.of("rider_shin_fr", LEG_FR),
                    BossParts.Hitbox.of(LEG_BL), BossParts.Hitbox.of("rider_shin_bl", LEG_BL),
                    BossParts.Hitbox.of(LEG_BR), BossParts.Hitbox.of("rider_shin_br", LEG_BR),
                    BossParts.Hitbox.of(KNIGHT), BossParts.Hitbox.of("rider_helm", KNIGHT),
                    BossParts.Hitbox.of(POLE), BossParts.Hitbox.of(STANDARD)),
            List.of(BossParts.Zone.breaks(HORSE, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(KNIGHT, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(POLE, 0.0F, DreadQueenRig.NEVER, 0.0F),
                    BossParts.Zone.breaks(STANDARD, 1.0F, STANDARD_SHARE, 0.0F),
                    BossParts.Zone.breaks(LEG_FL, 1.0F, FORELEG_SHARE, 0.0F).chips(Blocks.BONE_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(LEG_FR, 1.0F, FORELEG_SHARE, 0.0F).chips(Blocks.BONE_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(LEG_BL, 1.0F, 0.0F, 1.0F),
                    BossParts.Zone.breaks(LEG_BR, 1.0F, 0.0F, 1.0F)),
            Blocks.BLACKSTONE.defaultBlockState(), SoundEvents.SKELETON_HORSE_HURT, SoundEvents.CHAIN_BREAK);

    /**
     * The horse's legs as limbs (#2094). A broken foreleg throws the knight and lames the horse, which this class does
     * itself ({@link #onPartBroken}, {@link #lame}), so the loss slows nothing more here; the hind legs wound and
     * never break.
     */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .legs(0.0F, LEG_FL, LEG_FR, LEG_BL, LEG_BR)
            .build());

    /** The lane's half width (4 wide), the gallop's speed in blocks a tick, and the walk round the track's. */
    static final double LANE_HALF = 2.0, GALLOP = 1.1, WALK = 0.12;
    static final int UNSEATED = 240, UNSEATED_SOLO = 320, RERAISE_TICKS = 40;
    private static final byte UNSEAT = 110, RERAISE = 111, SHY = 112;
    /** Ticks between two shies: a flurry of blows makes it shy once, not on every one. */
    private static final int SHY_EVERY = 16;
    /** The Review's gallop round the track, in blocks a tick, and how fast it takes its place in the file before it. */
    static final double REVIEW_SPEED = 0.9, FILE_SPEED = 0.5;
    /** What stands in a horse's way: nothing, the hall's own stone (it pulls up), or a block a player set (the lever). */
    private enum Way { CLEAR, STONE, LEVER }
    private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(DreadRiderEntity.class,
            EntityDataSerializers.INT);
    /** Which foreleg it hobbles on: 0 none, 1 the left, 2 the right (its move controller's clip). */
    private static final EntityDataAccessor<Integer> LAME = SynchedEntityData.defineId(DreadRiderEntity.class,
            EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable DreadQueenEntity queen;
    private Vec3 track = Vec3.ZERO;
    private double angle;
    private boolean mounted = true;
    private int down;
    private int orphaned;
    private boolean released;
    private int lastShy = -SHY_EVERY;
    /** A Charge: its lane, ticks of its tell left, how far it has galloped, and who it has ridden down. */
    private @Nullable GroundLane lane;
    private int tell, tellTotal;
    private double ridden;
    private final Set<UUID> trampled = new HashSet<>();
    /** The Review: true while it rides the file, and the ticks it still takes its place before the gallop. */
    private boolean reviewing;
    private int filing;

    public DreadRiderEntity(EntityType<? extends DreadRiderEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 160.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return PARTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLOUR, 0);
        builder.define(LAME, 0);
    }

    @Override
    protected void registerGoals() {
    }

    void serve(DreadQueenEntity queen, Vec3 track, double angle, int colour) {
        this.queen = queen;
        this.track = track;
        this.angle = angle;
        entityData.set(COLOUR, colour);
    }

    /** Its court's colour: 0 to 3 her four courts, {@link DreadCourts#WHITE} the Review's fifth. */
    public int colour() {
        return entityData.get(COLOUR);
    }

    /** The colour its cloth glows in, as RGB ({@link DreadCourts#DYE}). */
    public int dye() {
        return DreadCourts.DYE[Mth.clamp(colour(), 0, DreadCourts.DYE.length - 1)];
    }

    /** Where it is on the track, as an angle about the hall's centre. */
    double angle() {
        return angle;
    }

    boolean mounted() {
        return mounted;
    }

    boolean charging() {
        return lane != null;
    }

    // ---- the Charge ----

    /** Sent down {@code lane}: it wheels onto the lane's start over {@code tellTicks} (drawn), then gallops it. */
    void charge(GroundLane lane, int tellTicks) {
        this.lane = lane;
        this.tell = tellTicks;
        this.tellTotal = Math.max(1, tellTicks);
        this.ridden = 0.0;
        trampled.clear();
    }

    private void tickCharge(ServerLevel level, GroundLane run) {
        Vec3 along = run.to().subtract(run.from());
        double length = Math.sqrt(along.x * along.x + along.z * along.z);
        along = new Vec3(along.x / length, 0.0, along.z / length);
        face(along);
        if (tell > 0) {
            run.draw(level, 1.0 - tell / (double) tellTotal);
            getMoveControl().setWantedPosition(run.from().x, run.from().y, run.from().z, 2.0);
            tell--;
            return;
        }
        Way way = ahead(level, along);
        if (way == Way.LEVER) {
            thrown(level); // the lever: it cannot cross a block set in its lane
            return;
        }
        if (way == Way.STONE) { // a pillar or the wall: the horse pulls up short, and the pillar was cover
            lane = null;
            angle = Math.atan2(getZ() - track.z, getX() - track.x);
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
            return;
        }
        setDeltaMovement(along.x * GALLOP, getDeltaMovement().y, along.z * GALLOP);
        ridden += GALLOP;
        if (tickCount % 3 == 0) {
            level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_SPARK), getX(), getY() + 0.1, getZ(), 3, 0.5, 0.05, 0.5, 0.05);
        }
        trample(level, along);
        if (ridden >= length || horizontalCollision) {
            lane = null;
            angle = Math.atan2(getZ() - track.z, getX() - track.x);
        }
    }

    /**
     * What stands a stride ahead of the horse, at its feet or its chest: a block a player set during the fight
     * ({@link DreadQueenEntity#laid}) is the lever; anything else solid is the hall's stone.
     */
    private Way ahead(ServerLevel level, Vec3 along) {
        Way way = Way.CLEAR;
        for (double d = 0.4; d <= LOOK_AHEAD; d += 0.4) { // every block of the stride: a gallop's step must not skip one
            Vec3 ahead = position().add(along.scale(d));
            BlockPos foot = BlockPos.containing(ahead.x, getY() + 0.2, ahead.z);
            for (BlockPos at : List.of(foot, foot.above())) {
                if (level.getBlockState(at).getCollisionShape(level, at).isEmpty()) continue;
                if (queen != null && queen.laid(at)) return Way.LEVER;
                way = Way.STONE;
            }
        }
        return way;
    }

    /** How far ahead of its feet a horse reads the ground: past one stride at the gallop. */
    private static final double LOOK_AHEAD = 2.0;

    /** The horse met a block set in its way and went down over it: its knight is thrown. */
    private void thrown(ServerLevel level) {
        BossImpact.shake(level, position(), 12.0, 0.4F, 10);
        BossSound.play(this, "entity.dread_queen.unseat", 2.0F, 0.7F);
        unseat();
    }

    // ---- the Review ----

    /**
     * The Review: it takes its place in the file at {@code slot} (an angle on the track) over {@code fileTicks}, then
     * gallops the track in single file until {@link #endReview}. A block set in the track throws it, as in a lane.
     */
    void review(double slot, int fileTicks) {
        if (!mounted) return;
        lane = null;
        reviewing = true;
        filing = fileTicks;
        angle = slot;
        trampled.clear();
    }

    void endReview() {
        reviewing = false;
        filing = 0;
    }

    private void tickReview(ServerLevel level) {
        Vec3 slot = onTrack(angle);
        if (filing > 0) { // to its place in the file, at a canter
            filing--;
            ride(slot, FILE_SPEED);
            return;
        }
        angle += REVIEW_SPEED / DreadQueenEntity.TRACK;
        Vec3 next = onTrack(angle);
        Vec3 along = new Vec3(-Math.sin(angle), 0.0, Math.cos(angle));
        face(along);
        if (ahead(level, along) == Way.LEVER) {
            thrown(level);
            return;
        }
        ride(next, REVIEW_SPEED);
        if (tickCount % 3 == 0) {
            level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_SPARK), getX(), getY() + 0.1, getZ(), 3, 0.5, 0.05, 0.5, 0.05);
        }
        trample(level, along);
    }

    private Vec3 onTrack(double a) {
        return track.add(Math.cos(a) * DreadQueenEntity.TRACK, 0.0, Math.sin(a) * DreadQueenEntity.TRACK);
    }

    /** Rides straight at {@code to} at up to {@code speed} blocks a tick, never past it. */
    private void ride(Vec3 to, double speed) {
        Vec3 d = new Vec3(to.x - getX(), 0.0, to.z - getZ());
        double far = d.length();
        if (far < 1.0E-3) {
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
            return;
        }
        Vec3 step = d.scale(Math.min(speed, far) / far);
        face(step);
        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
    }

    /** Everyone under its hooves, once a ride each: the Charge's blow, thrown clear to the side. */
    private void trample(ServerLevel level, Vec3 along) {
        if (queen == null) return;
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(LANE_HALF, 1.0, LANE_HALF),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            if (trampled.add(p.getUUID())) {
                queen.strike(p, Blow.CHARGE, DreadQueenAttacks.CHARGE, new Vec3(-along.z, 0.0, along.x), 0.9);
            }
        }
    }

    // ---- unseated ----

    /**
     * The knight is down and fights on foot ({@link DreadCourts#unseated}: its court's standard is struck once every
     * seat of it is empty, and the queen staggers for it); the horse stands where it is.
     */
    void unseat() {
        if (!mounted || !(level() instanceof ServerLevel level)) return;
        mounted = false;
        lane = null;
        reviewing = false;
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        boolean solo = queen != null && queen.players(DreadQueenEntity.PRESENT).size() <= 1;
        down = solo ? UNSEATED_SOLO : UNSEATED;
        level.broadcastEntityEvent(this, UNSEAT);
        BossSound.play(this, "entity.dread_queen.unseat", 2.5F, 0.9F);
        if (queen != null) queen.courts().unseated(level, this);
    }

    /**
     * The standard is lifted now, whatever is left of its lying: Call the Banners (a thrall raised it), the Review
     * (every standard flies), Dissonant (the wrong colour was unhorsed).
     */
    void raise() {
        if (mounted || !isAlive()) return;
        if (down > RERAISE_TICKS) down = RERAISE_TICKS;
        level().broadcastEntityEvent(this, RERAISE);
    }

    private void tickDown() {
        if (down > RERAISE_TICKS + 1 || down <= RERAISE_TICKS) {
            down--;
        } else if (queen != null && queen.courts().mayRemount(this)) { // the colours still lie: the knight climbs back
            down--;
            level().broadcastEntityEvent(this, RERAISE);
        }
        if (down <= 0) {
            mounted = true;
            parts().mend(STANDARD);
            if (queen != null) queen.courts().remounted(this);
        }
    }

    /**
     * A foreleg mends {@link #LEG_MENDS} ticks after its knight is back in the saddle; until then the horse hobbles on
     * the other three and cannot be sent down a lane.
     */
    static final int LEG_MENDS = 200;
    private int mending;

    private void tickLegs() {
        boolean left = parts().broken(LEG_FL), right = parts().broken(LEG_FR);
        int lame = left ? 1 : right ? 2 : 0;
        if (entityData.get(LAME) != lame) entityData.set(LAME, lame);
        if (lame == 0 || !mounted) {
            mending = 0;
        } else if (++mending >= LEG_MENDS) {
            parts().mend(LEG_FL);
            parts().mend(LEG_FR);
            mending = 0;
        }
    }

    /** True while it hobbles on a broken foreleg: it walks the track at half pace and is not sent to charge. */
    boolean lame() {
        return entityData.get(LAME) != 0;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_DUST), at.x, at.y, at.z, 20, 0.4, 0.4, 0.4, 0.05);
        if (zone.equals(STANDARD) || zone.equals(LEG_FL) || zone.equals(LEG_FR)) unseat();
    }

    // ---- its round ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || released) return;
        if (queen == null || queen.isRemoved() || !queen.isAlive()) {
            if (++orphaned > 40) discard();
            return;
        }
        orphaned = 0;
        tickLegs();
        if (!mounted) {
            tickDown();
            return;
        }
        if (reviewing) {
            tickReview(level);
            return;
        }
        if (lane != null) {
            tickCharge(level, lane);
            return;
        }
        boolean lame = lame();
        angle += (lame ? WALK * 0.5 : WALK) / DreadQueenEntity.TRACK;
        Vec3 next = onTrack(angle);
        getMoveControl().setWantedPosition(next.x, track.y, next.z, lame ? 0.3 : 0.6);
    }

    private void face(Vec3 along) {
        float yaw = (float) (Mth.atan2(along.z, along.x) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** A blow that doesn't unseat it: the horse shies and the knight rocks in the saddle (the shy clip). */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && mounted && lane == null && !reviewing && !level().isClientSide && tickCount - lastShy >= SHY_EVERY) {
            lastShy = tickCount;
            level().broadcastEntityEvent(this, SHY);
        }
        return hit;
    }

    /** Never killed while she lives: a blow that would is held at one health (its seat is what breaks). */
    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        if (!released) amount = Math.min(amount, Math.max(0.0F, getHealth() - 1.0F));
        super.actuallyHurt(source, amount);
    }

    /** Its queen is dead: the knight slumps and the horse goes down with it. */
    void fall() {
        released = true;
        if (isAlive()) kill();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // ---- its clips (animation.dread_rider.<clip>) ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim("idle"));
    private static final RawAnimation LOOP_GALLOP = RawAnimation.begin().thenLoop(anim("charge"));
    private static final RawAnimation LOOP_HOBBLE_FL = RawAnimation.begin().thenLoop(anim("hobble_left"));
    private static final RawAnimation LOOP_HOBBLE_FR = RawAnimation.begin().thenLoop(anim("hobble_right"));

    /** It stands (idle) or rides: the gallop at a walk's pace round the track, at full in a Charge. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(this, "move", 5, state -> {
            boolean moving = state.isMoving();
            int lame = entityData.get(LAME);
            if (moving && lame != 0) { // three legs: the broken one is carried, at the clip's own pace
                state.getController().setAnimationSpeed(1.0);
                return state.setAndContinue(lame == 1 ? LOOP_HOBBLE_FL : LOOP_HOBBLE_FR);
            }
            state.getController().setAnimationSpeed(cadence(getDeltaMovement().horizontalDistance()));
            return state.setAndContinue(moving ? LOOP_GALLOP : LOOP_IDLE);
        }));
        AnimationController<DreadRiderEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        action.triggerableAnim("unseat", RawAnimation.begin().thenPlayAndHold(anim("unseat")));
        action.triggerableAnim("reraise", RawAnimation.begin().thenPlay(anim("reraise")));
        action.triggerableAnim("shy", RawAnimation.begin().thenPlay(anim("shy")));
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold(anim("death")));
        controllers.add(BossFx.on(action)); // sparks off its hooves, dust off its cloth: dread_rider.effects.json
    }

    /** One gallop cycle of the clip, in seconds, and the ground a stride covers at a canter round the track and flat out. */
    private static final double CYCLE = 0.6, STRIDE_CANTER = 3.0, STRIDE_FULL = 8.0;

    /**
     * The gallop's playback speed for {@code perTick} blocks a tick, so its hooves keep pace with the ground: a stride
     * that lengthens with speed, from a canter's to a full gallop's (Ian, 2026-12-09: feet that don't slide).
     */
    static double cadence(double perTick) {
        double perSecond = perTick * 20.0;
        double stride = Mth.clampedLerp(STRIDE_CANTER, STRIDE_FULL, (perTick - WALK) / (GALLOP - WALK));
        return Mth.clamp(perSecond * CYCLE / stride, 0.25, 2.0);
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case UNSEAT -> triggerAnim("action", "unseat");
            case RERAISE -> triggerAnim("action", "reraise");
            case SHY -> triggerAnim("action", "shy");
            case EntityEvent.DEATH -> {
                triggerAnim("action", "death");
                super.handleEntityEvent(id);
            }
            default -> super.handleEntityEvent(id);
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
