package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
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
 * A planet of the Gale Orrery, set loose in its second phase (or derailed off its arm in the first). While any planet
 * orbits, the Orrery takes a fifth of the damage, so they have to be knocked out first.
 *
 * <p>The planets are actors, not homing balls (Ian, 2026-12-03: fights that don't feel flat): the Orrery directs them
 * ({@link OrreryPlanets}). In orbit they circle it harmlessly; from there:
 * <ul>
 *   <li><b>Transit</b> ({@link #transit}): a planet stops, rises and shudders ({@link #AIM_CUE}, the "aim" clip,
 *   {@link #AIM_TICKS}) while a lane is marked on the ground from under it, through its target and on past them; then
 *   it is thrown down the lane, low, striking whoever is in it, and swings back into orbit.</li>
 *   <li><b>Perihelion</b> ({@link #widen}): the orbit widens through the players' ground and the planets sweep a lap
 *   of it at waist height, then draw in again (the Orrery marks the band first).</li>
 *   <li><b>Alignment</b> ({@link #align}): they leave orbit and line up with the Orrery on one bearing, the tell of its
 *   great strike ({@link OrrerySyzygy}), and go back to orbit after it.</li>
 *   <li><b>Falling</b> ({@link #fall}): as the Orrery dies they drop out of the sky one by one and thud into the ground.</li>
 * </ul>
 * It is the planet that rode the Orrery's arm ({@code geo/entity/orrery_planet.geo.json}): {@link #LOOK} 0 the green
 * one, 1 the blue one with its moon, each crackling with the storm's light so it reads through the rain. It cracks as it
 * is hurt; knocked out, it tumbles and drops, and bursts apart (Ian, 2026-12-03: the planets "should be destructible").
 */
public class OrreryPlanetEntity extends Monster implements GeoEntity {
    /** The Orrery's own particles, which its planets throw too. */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    private static final int LIFETIME = 3600;
    static final double ORBIT_RADIUS = 4.5;
    /** The aim clip's length: a transit's tell. */
    static final int AIM_TICKS = 25;
    public static final byte AIM_CUE = 70;
    /** A transit: blocks a tick down its lane, how far either side it strikes, its feet over the ground on the run. */
    private static final double RUN_SPEED = 1.1;
    private static final double RUN_HALF = 1.3;
    private static final double RUN_HEIGHT = 0.5;
    private static final float RUN_SHARE = 1.0F;
    private static final float SWEEP_SHARE = 0.7F;
    /** How far from it a widened sweep strikes: the half width of the band the Orrery marks for it. */
    static final double SWEEP_REACH = 1.4;
    /** Ticks it lies where it fell before it bursts. */
    private static final int LIES = 40;
    private static final EntityDataAccessor<Integer> LOOK =
            SynchedEntityData.defineId(OrreryPlanetEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.orrery_planet.idle");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private enum Mode { ORBIT, AIM, RUN, ALIGN, FALL }

    /** The Orrery it circles, by entity id; looked up again by distance after a reload. */
    private int orreryId = -1;
    private double orbitOffset;
    private int lostTicks;
    private Mode mode = Mode.ORBIT;
    private int modeTicks;
    /** Its orbit's radius now and the one it eases to, and the ground a widened orbit sweeps (NaN: at the Orrery's). */
    private double orbitRadius = ORBIT_RADIUS;
    private double orbitGoal = ORBIT_RADIUS;
    private double sweepY = Double.NaN;
    private int widened;
    /** A transit's lane on the ground, its tell, and where it is aligned or falls to. */
    private Vec3 laneFrom = Vec3.ZERO;
    private Vec3 laneTo = Vec3.ZERO;
    private @Nullable GroundLane lane;
    private Vec3 spot = Vec3.ZERO;
    private double fallFrom;
    private final Set<UUID> struck = new HashSet<>();

    public OrreryPlanetEntity(EntityType<? extends OrreryPlanetEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    public void setOrbit(GaleOrreryEntity orrery, double offset, int look) {
        this.orreryId = orrery.getId();
        this.orbitOffset = offset;
        entityData.set(LOOK, look);
    }

    /** Which planet it is: 0 the green, 1 the blue with its moon. */
    public int look() {
        return entityData.get(LOOK);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Look", look());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(LOOK, tag.getInt("Look"));
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == AIM_CUE) {
            triggerAnim("action", "aim");
            return;
        }
        if (id == EntityEvent.DEATH) {
            triggerAnim("action", "knockout");
        }
        super.handleEntityEvent(id);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> state.setAndContinue(IDLE)));
        // No transition, so the aim starts on its cue rather than a blend later (#1993).
        controllers.add(BossFx.on(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("aim", RawAnimation.begin().thenPlay("animation.orrery_planet.aim"))
                .triggerableAnim("knockout",
                        RawAnimation.begin().thenPlayAndHold("animation.orrery_planet.knockout"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
    }

    private GaleOrreryEntity orrery() {
        Entity e = orreryId >= 0 ? level().getEntity(orreryId) : null;
        if (e instanceof GaleOrreryEntity o && o.isAlive()) {
            return o;
        }
        if (tickCount % 20 == 0) {
            for (GaleOrreryEntity o : level().getEntitiesOfClass(GaleOrreryEntity.class, getBoundingBox().inflate(64.0))) {
                orreryId = o.getId();
                return o;
            }
        }
        return null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (mode == Mode.FALL) { // its Orrery is dying: it drops out of the sky, thuds in, lies a moment, and bursts
            falling(level);
            return;
        }
        if (tickCount > LIFETIME || !Sky.thunderingAt(level, blockPosition())) {
            discard();
            return;
        }
        GaleOrreryEntity orrery = orrery();
        if (orrery == null) {
            // Its Orrery is gone; it drifts a while and then falls apart.
            setDeltaMovement(getDeltaMovement().scale(0.8));
            if (++lostTicks > 100) {
                discard();
            }
            return;
        }
        lostTicks = 0;
        modeTicks++;
        switch (mode) {
            case AIM -> aiming(level);
            case RUN -> running(level, orrery);
            case ALIGN -> steer(spot, 0.25);
            default -> orbiting(level, orrery);
        }
    }

    /** In orbit round its Orrery, its radius eased toward the goal; widened, it sweeps the ground band at waist height. */
    private void orbiting(ServerLevel level, GaleOrreryEntity orrery) {
        if (widened > 0 && --widened == 0) {
            orbitGoal = ORBIT_RADIUS;
            sweepY = Double.NaN;
        }
        orbitRadius += Mth.clamp(orbitGoal - orbitRadius, -0.35, 0.35);
        double a = tickCount * Math.PI / 30.0 + orbitOffset; // once around every 60 ticks
        if (Double.isNaN(sweepY)) {
            steer(new Vec3(orrery.getX() + Math.cos(a) * orbitRadius, orrery.getY() + 1.0 + Math.sin(a * 2.0) * 0.5,
                    orrery.getZ() + Math.sin(a) * orbitRadius), 0.12);
            return;
        }
        // Widened, it runs the circle exactly, so it strikes only in the band the Orrery marked, and only once it is out
        // in the band.
        Vec3 on = new Vec3(orrery.getX() + Math.cos(a) * orbitRadius, sweepY, orrery.getZ() + Math.sin(a) * orbitRadius);
        setDeltaMovement(on.subtract(position()));
        if (Math.abs(orbitRadius - orbitGoal) < 0.3) strikeNear(level, orrery, SWEEP_REACH, SWEEP_SHARE, Vec3.ZERO);
    }

    /** A transit's tell: it holds where it stopped, rising as the aim clip has it, while its lane is drawn. */
    private void aiming(ServerLevel level) {
        setDeltaMovement(getDeltaMovement().scale(0.6));
        if (lane != null && modeTicks % 3 == 0) lane.draw(level, Math.min(1.0, modeTicks / (double) AIM_TICKS));
        if (modeTicks >= AIM_TICKS) {
            mode = Mode.RUN;
            modeTicks = 0;
            struck.clear();
            playSound(SoundEvents.BREEZE_SHOOT, 2.5F, 0.7F);
        }
    }

    /** Thrown down its lane, low and fast, striking whoever is in it; at the lane's end it swings back into orbit. */
    private void running(ServerLevel level, GaleOrreryEntity orrery) {
        Vec3 run = laneTo.subtract(laneFrom);
        double length = run.length();
        double along = Math.min(length, modeTicks * RUN_SPEED);
        Vec3 at = length < 1.0E-3 ? laneTo : laneFrom.add(run.scale(along / length));
        // Down from where it aimed to the lane in the first few ticks, then skimming it.
        double drop = Math.min(1.0, modeTicks / 5.0);
        Vec3 goal = new Vec3(at.x, Mth.lerp(drop, getY(), at.y + RUN_HEIGHT), at.z);
        setDeltaMovement(goal.subtract(position()));
        Vec3 dir = length < 1.0E-3 ? Vec3.ZERO : run.scale(1.0 / length);
        strikeNear(level, orrery, RUN_HALF, RUN_SHARE, dir);
        level.sendParticles(FX.get("gale"), getX(), getY() + 0.5, getZ(), 0, -dir.x, 0.02, -dir.z, 0.5);
        if (along >= length) {
            mode = Mode.ORBIT;
            modeTicks = 0;
            BossImpact.shake(level, position(), 10.0, 0.25F, 8);
            level.sendParticles(FX.get("stormcloud"), getX(), getY() + 0.3, getZ(), 12, 0.4, 0.1, 0.4, 0.08);
        }
    }

    /** Eases toward {@code goal}, at most {@code pull} added a tick. */
    private void steer(Vec3 goal, double pull) {
        Vec3 toGoal = goal.subtract(position());
        double d = toGoal.length();
        Vec3 add = d < 1.0E-4 ? Vec3.ZERO : toGoal.scale(Math.min(pull, d * 0.1) / d);
        setDeltaMovement(getDeltaMovement().scale(0.75).add(add));
    }

    /**
     * Everyone within {@code reach} of it, seen from above and near its height, is struck once a move and thrown along
     * {@code along} (or out from it) and up.
     */
    private void strikeNear(ServerLevel level, GaleOrreryEntity orrery, double reach, float share, Vec3 along) {
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1.5, reach),
                e -> orrery.canStrike(e) && !struck.contains(e.getUUID())
                        && Mth.square(e.getX() - getX()) + Mth.square(e.getZ() - getZ()) <= reach * reach)) {
            struck.add(e.getUUID());
            if (!e.hurt(BossDamage.shot(this, orrery, "gale_orrery_planet"), damage)) continue;
            Vec3 out = new Vec3(e.getX() - getX(), 0.0, e.getZ() - getZ());
            Vec3 push = along.lengthSqr() > 0.0 ? along.scale(0.8).add(out.normalize().scale(0.5)) : out.normalize();
            e.push(push.x, 0.35, push.z);
            e.hurtMarked = true;
            orrery.drewBlood(e);
            BossImpact.shake(level, e.position(), 8.0, 0.3F, 8);
            level.sendParticles(FX.get(look() == 1 ? "cobalt_chip" : "copper_chip"), e.getX(), e.getY() + 1.0, e.getZ(),
                    6, 0.3, 0.3, 0.3, 0.1);
            playSound(SoundEvents.ANVIL_LAND, 1.2F, 1.4F);
        }
    }

    /** Whether it circles its Orrery, free to be sent on a move. */
    boolean free() {
        return isAlive() && mode == Mode.ORBIT && widened == 0;
    }

    /** Whether it is {@code orrery}'s. */
    boolean circles(GaleOrreryEntity orrery) {
        return orreryId == orrery.getId();
    }

    /** Whether it holds a place in a line-up. */
    boolean aligned() {
        return mode == Mode.ALIGN;
    }

    /** Whether it is dropping out of the sky, its Orrery dying. */
    boolean falling() {
        return mode == Mode.FALL;
    }

    /**
     * A transit at {@code target}: it stops and aims while a lane is marked from under it, through where they stand and
     * {@code past} blocks on, on the ground at {@code groundY}; then it is thrown down the lane.
     */
    void transit(LivingEntity target, double groundY, double past, double longest) {
        Vec3 from = new Vec3(getX(), groundY, getZ());
        Vec3 run = new Vec3(target.getX() - from.x, 0.0, target.getZ() - from.z);
        double d = Math.max(1.0E-3, run.length());
        laneFrom = from;
        laneTo = from.add(run.scale(Math.min(longest, d + past) / d));
        lane = new GroundLane(laneFrom, laneTo, RUN_HALF, FX.get("tell"));
        mode = Mode.AIM;
        modeTicks = 0;
        level().broadcastEntityEvent(this, AIM_CUE);
    }

    /** Perihelion: its orbit widens to {@code radius}, sweeping the ground at {@code groundY} for {@code ticks}. */
    void widen(double radius, double groundY, int ticks) {
        orbitGoal = radius;
        sweepY = groundY + RUN_HEIGHT + 0.3;
        widened = ticks;
        struck.clear();
    }

    /** Leaves its orbit to hold at {@code at}, lined up with its Orrery, until {@link #release}. */
    void align(Vec3 at) {
        spot = at;
        mode = Mode.ALIGN;
        modeTicks = 0;
    }

    /** Back into its orbit. */
    void release() {
        if (mode != Mode.FALL && isAlive()) {
            mode = Mode.ORBIT;
            modeTicks = 0;
        }
    }

    /** Its Orrery is dying: it drops out of the sky to the ground below. */
    void fall() {
        if (!isAlive() || mode == Mode.FALL) return;
        mode = Mode.FALL;
        modeTicks = 0;
        fallFrom = getY();
        HitResult floor = level().clip(new ClipContext(position(), position().subtract(0.0, 48.0, 0.0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        spot = floor.getType() == HitResult.Type.MISS ? position().subtract(0.0, 12.0, 0.0) : floor.getLocation();
        playSound(SoundEvents.BEACON_DEACTIVATE, 2.0F, 0.8F);
    }

    private void falling(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        int drop = (int) Mth.clamp(Math.sqrt(Math.max(0.0, fallFrom - spot.y)) * 4.0, 6.0, 18.0);
        modeTicks++;
        if (modeTicks <= drop) {
            double u = modeTicks / (double) drop;
            setPos(spot.x, Mth.lerp(u * u, fallFrom, spot.y), spot.z);
            hasImpulse = true;
            if (modeTicks == drop) { // the thud
                BossImpact.shake(level, spot, 18.0, 0.4F, 12);
                level.sendParticles(FX.get("stormcloud"), spot.x, spot.y + 0.2, spot.z, 14, 0.8, 0.1, 0.8, 0.06);
                level.sendParticles(FX.get("filings"), spot.x, spot.y + 0.4, spot.z, 12, 0.5, 0.2, 0.5, 0.15);
                BossSound.play(level, spot, "entity.gale_orrery.planet_thud", 2.0F, 0.5F);
            }
        } else if (modeTicks >= drop + LIES) {
            level.sendParticles(FX.get(look() == 1 ? "cobalt_chip" : "copper_chip"), getX(), getY() + 0.45, getZ(),
                    40, 0.35, 0.35, 0.35, 0.15);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 1.2F, 1.2F);
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_LIGHTNING)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            // Knocked out of orbit.
            server.sendParticles(FX.get("stormcloud"), getX(), getY(), getZ(), 20, 0.5, 0.5, 0.5, 0.1);
        }
    }

    /** As its knockout tumble ends it bursts apart in its own metal, cobalt enamel or verdigris copper. */
    @Override
    protected void tickDeath() {
        if (deathTime == 18 && level() instanceof ServerLevel server) {
            server.sendParticles(FX.get(look() == 1 ? "cobalt_chip" : "copper_chip"), getX(), getY() + 0.45, getZ(),
                    50, 0.35, 0.35, 0.35, 0.15);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 1.5F, 1.3F);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5F, 0.8F);
        }
        super.tickDeath();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false; // it has a lifetime and leaves with the storm
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }
}
