package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity.Blow;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedMob;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * The pole is iron and takes nothing (×0). An unseated knight lies {@link #UNSEATED} ticks ({@link #UNSEATED_SOLO}
 * for a lone player), then lifts the pole again and remounts, its standard and legs whole. Fighting on foot and
 * taking the colours are the next slice (#3113). It is never saved: the Queen calls her riders out again on loading.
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

    /** The lane's half width (4 wide), the gallop's speed in blocks a tick, and the walk round the track's. */
    static final double LANE_HALF = 2.0, GALLOP = 1.1, WALK = 0.12;
    static final int UNSEATED = 240, UNSEATED_SOLO = 320, RERAISE_TICKS = 40;
    private static final byte UNSEAT = 110, RERAISE = 111, SHY = 112;
    /** Ticks between two shies: a flurry of blows makes it shy once, not on every one. */
    private static final int SHY_EVERY = 16;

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
    protected void registerGoals() {
    }

    void serve(DreadQueenEntity queen, Vec3 track, double angle) {
        this.queen = queen;
        this.track = track;
        this.angle = angle;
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
        Vec3 ahead = position().add(along.scale(1.2));
        BlockPos foot = BlockPos.containing(ahead.x, getY() + 0.2, ahead.z);
        if (!level.getBlockState(foot).getCollisionShape(level, foot).isEmpty()
                || !level.getBlockState(foot.above()).getCollisionShape(level, foot.above()).isEmpty()) {
            BossImpact.shake(level, position(), 12.0, 0.4F, 10); // the lever: it cannot cross a block in its lane
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SKELETON_HORSE_DEATH, SoundSource.HOSTILE, 2.0F, 0.7F);
            unseat();
            return;
        }
        setDeltaMovement(along.x * GALLOP, getDeltaMovement().y, along.z * GALLOP);
        ridden += GALLOP;
        if (tickCount % 3 == 0) {
            level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_SPARK), getX(), getY() + 0.1, getZ(), 3, 0.5, 0.05, 0.5, 0.05);
        }
        if (queen != null) {
            for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(LANE_HALF, 1.0, LANE_HALF),
                    p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
                if (trampled.add(p.getUUID())) {
                    queen.strike(p, Blow.CHARGE, DreadQueenAttacks.CHARGE, new Vec3(-along.z, 0.0, along.x), 0.9);
                }
            }
        }
        if (ridden >= length || horizontalCollision) {
            lane = null;
            angle = Math.atan2(getZ() - track.z, getX() - track.x);
        }
    }

    // ---- unseated ----

    /** The knight is down: the queen staggers ({@link DreadQueenEntity#unseated}) and it lies a while. */
    void unseat() {
        if (!mounted || !(level() instanceof ServerLevel level)) return;
        mounted = false;
        lane = null;
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        boolean solo = queen != null && queen.players(DreadQueenEntity.PRESENT).size() <= 1;
        down = solo ? UNSEATED_SOLO : UNSEATED;
        level.broadcastEntityEvent(this, UNSEAT);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, 2.5F, 0.5F);
        if (queen != null) queen.unseated(this);
    }

    private void tickDown() {
        if (--down == RERAISE_TICKS) {
            level().broadcastEntityEvent(this, RERAISE);
        } else if (down <= 0) {
            mounted = true;
            for (String zone : List.of(STANDARD, LEG_FL, LEG_FR)) parts().mend(zone);
        }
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
        if (!mounted) {
            tickDown();
            return;
        }
        if (lane != null) {
            tickCharge(level, lane);
            return;
        }
        angle += WALK / DreadQueenEntity.TRACK;
        Vec3 next = track.add(Math.cos(angle) * DreadQueenEntity.TRACK, 0.0, Math.sin(angle) * DreadQueenEntity.TRACK);
        getMoveControl().setWantedPosition(next.x, track.y, next.z, 0.6);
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
        if (hit && mounted && lane == null && !level().isClientSide && tickCount - lastShy >= SHY_EVERY) {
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

    /** It stands (idle) or rides: the gallop at a walk's pace round the track, at full in a Charge. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(this, "move", 5, state -> {
            boolean moving = state.isMoving();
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
