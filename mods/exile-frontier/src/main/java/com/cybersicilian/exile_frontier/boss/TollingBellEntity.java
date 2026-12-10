package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
 * A bell off the Tolling Ring, drawn by its GeckoLib model ({@code tolling_bell}): a slow sway, and a lunge (draw back,
 * ring forward) with its mouth lit. Every bell is its Ring's, by the Ring's UUID (saved, so it holds across a reload),
 * and three kinds:
 *
 * <ul>
 *   <li>A <b>loose bell</b>, broken off at a phase change (#2083): it circles its player at a readable distance
 *       ({@link #ORBIT} off, above their head), keeping apart from the other bells and out of every player's face.
 *       When the Ring allows it ({@link TollingRingEntity#admitLunge}: not while a toll or a big move is being told) it
 *       hums and shivers, its lip lit, while a line of sparks runs from it through where the player stood; then it
 *       dashes that line, striking whoever it passes, and rests at the far end, low enough to hit. A dash is its only
 *       blow.
 *   <li>A bell <b>out on a sortie</b> (#2038): it flies the line its hum drew, striking whoever it passes, rests where
 *       it lands (hits on it are hits on that bell of the Ring), then flies home to its hook. Cut its hoop segment while
 *       it's out and it can't go home: it drops and lies silent. A sortie isn't saved: a Ring loaded again has every
 *       bell on its hook.
 *   <li>A bell whose Ring is <b>gone</b> (dead, faded at dawn, or missing for {@link #MISSING_TICKS}): it shivers, drops,
 *       and breaks on the ground in its own shards, within a second or two.
 * </ul>
 */
public class TollingBellEntity extends Monster implements GeoEntity {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    /** Entity event for a melee hit (vanilla's own number for it); starts the lunge clip. */
    private static final byte ATTACK_EVENT = 4;
    /** A blow's share of a struck player's health, a dash's or a sortie's. */
    private static final float STRIKE = 0.2F;
    /** How long a grounded bell lies before it crumbles. */
    private static final int SILENT_TICKS = 100;
    /** A loose bell circles its player this far off, seen from above, this high over their head, and this fast. */
    static final double ORBIT = 4.5;
    private static final double ORBIT_RISE = 1.2;
    private static final double ORBIT_SPEED = 0.035;
    /** Bells keep this far apart, and, but on a dash, this far from any player. */
    private static final double APART = 2.5;
    private static final double CLEAR = 3.0;
    /** A loose bell's lunge: its hum (the tell), its dash and its rest at the far end, ticks. */
    static final int HUM_TICKS = 15;
    static final int DASH_TICKS = 8;
    private static final int REST_TICKS = 30;
    /** A dash runs on this far past where the player stood, and never further than this. */
    private static final double DASH_PAST = 3.0;
    private static final double DASH_MOST = 9.0;
    /** Ticks before its first lunge once loose, and between lunges at least. */
    private static final int FIRST_LUNGE = 40;
    private static final int LUNGE_GAP = 50;
    /** Ticks its Ring may be missing (unloaded, or not yet loaded beside it) before the bell drops. */
    static final int MISSING_TICKS = 30;
    /** A bell whose Ring is gone shivers up to this long before it drops, and breaks after this long falling. */
    static final int FALL_STAGGER = 24;
    static final int FALL_MOST = 60;
    /** What the model draws: plain, humming (lit, shivering), grounded (still), falling (tumbling). */
    private static final byte PLAIN = 0, HUMMING = 1, SILENT = 2, FALLING = 3;
    private static final EntityDataAccessor<Byte> LOOK = SynchedEntityData.defineId(TollingBellEntity.class,
            EntityDataSerializers.BYTE);

    private enum Stage { LOOSE, FLYING, RESTING, HOMING, GROUNDED, FALLING }

    /** A loose bell's hunt: circling, humming its line, dashing it, resting at its end. */
    private enum Hunt { CIRCLE, HUM, DASH, REST }

    private Stage stage = Stage.LOOSE;
    private Hunt hunt = Hunt.CIRCLE;
    private @Nullable UUID owner;
    private @Nullable TollingRingEntity ring;
    private int hook = -1;
    private Vec3 from = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    private int stageTicks;
    private int huntTicks;
    private int lungeIn = FIRST_LUNGE;
    /** Dissonant's Chords: ticks it holds still as one end of a chord line ({@link TollingRingResonance}). */
    private int chordLeft;
    private int missing;
    private int fallIn;
    private double orbit = Double.NaN;
    private final Set<UUID> struck = new HashSet<>();

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.tolling_bell.idle");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** Client: when its last lunge began, and how long it has been falling. */
    private int lungeAt = -100;
    /** Client: when its hum began, or -1 while it isn't humming. */
    private int humAt = -1;
    private int fallTicks;

    public TollingBellEntity(EntityType<? extends TollingBellEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, PLAIN);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Server: this bell is {@code ring}'s, by its UUID. */
    void tether(TollingRingEntity ring) {
        this.ring = ring;
        this.owner = ring.getUUID();
    }

    /** Whether this bell is {@code ring}'s. */
    boolean ownedBy(TollingRingEntity ring) {
        return ring.getUUID().equals(owner);
    }

    /** Server: sends this bell, the Ring's bell {@code hook}, along the line from its hook to {@code to}. */
    void sortie(TollingRingEntity ring, int hook, Vec3 from, Vec3 to) {
        tether(ring);
        this.hook = hook;
        this.from = from;
        this.to = to;
        stage = Stage.FLYING;
        stageTicks = 0;
        moveTo(from.x, from.y, from.z, ring.getYRot(), 0.0F);
    }

    /** Server: its chain has snapped (the Breaking came while it was out): a loose bell from here, still the Ring's. */
    void snapLoose() {
        stage = Stage.LOOSE;
        hunt = Hunt.CIRCLE;
        hook = -1;
        lungeIn = FIRST_LUNGE;
    }

    /** Server: its hoop segment is gone, so it can't go home: it drops where it is and lies silent. */
    void ground() {
        stage = Stage.GROUNDED;
        stageTicks = 0;
        hook = -1;
        setNoGravity(false);
        entityData.set(LOOK, SILENT);
        playSound(SoundEvents.ANVIL_LAND, 1.0F, 0.5F);
    }

    /** Server: the Last Hour calls it home (#2592): it stops hunting and flies back into its Ring. */
    void recall() {
        stage = Stage.HOMING;
        stageTicks = 0;
        hook = -1;
        entityData.set(LOOK, PLAIN);
    }

    /** A loose bell, hunting: the Ring's shield holds while any rings. */
    public boolean ringing() {
        return stage == Stage.LOOSE;
    }

    /** Out on a sortie and resting where it landed: the window to hit it. */
    public boolean resting() {
        return stage == Stage.RESTING;
    }

    /** Dropped silent, its hoop cut while it was out. */
    public boolean grounded() {
        return entityData.get(LOOK) == SILENT;
    }

    /** Humming before a dash: it shivers and its lip lights. */
    public boolean humming() {
        return entityData.get(LOOK) == HUMMING;
    }

    /** Its Ring is gone: it drops and breaks. */
    public boolean falling() {
        return entityData.get(LOOK) == FALLING;
    }

    /** Which of the Ring's bells this is while out on a sortie, else -1. */
    public int hook() {
        return hook;
    }

    @Override
    public void tick() {
        noPhysics = !grounded() && !falling();
        super.tick();
        if (level().isClientSide) {
            fallTicks = falling() ? fallTicks + 1 : 0;
            if (!humming()) humAt = -1;
            else if (humAt < 0) humAt = tickCount;
        }
    }

    /** Client: it is lunging, so its mouth lights. */
    public boolean lunging() {
        return tickCount - lungeAt < 12;
    }

    /**
     * Client: how far it has drawn back, 0 to 1 (#2168). It leans back through the hum, the tell; once the lunge clip
     * starts at the dash the lean hands over to the clip's own draw-back over its first {@link #HANDOVER} ticks, so the
     * bell holds back and swings forward from there instead of springing upright first.
     */
    public float drawnBack(float partial) {
        if (humAt >= 0) return Mth.clamp((tickCount - humAt + partial) / (HUM_TICKS - 3.0F), 0.0F, 1.0F);
        float since = tickCount - lungeAt + partial;
        return since >= 0.0F && since < HANDOVER ? 1.0F - since / HANDOVER : 0.0F;
    }

    /** Ticks the lunge clip takes to reach its own draw-back (its "bell" bone at -30 degrees, 0.25 s). */
    private static final float HANDOVER = 5.0F;

    /** Client: how long it has been falling, for its tumble. */
    public float fallen(float partial) {
        return fallTicks == 0 ? 0.0F : fallTicks + partial;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == ATTACK_EVENT) {
            lungeAt = tickCount;
            triggerAnim("action", "lunge");
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Out on a sortie, a blow lands on the Ring as a blow on this bell; grounded or falling, it's dead metal. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return switch (stage) {
            case LOOSE -> super.hurt(source, amount);
            case GROUNDED, FALLING -> false;
            default -> ring != null && !level().isClientSide && ring.hurtAway(hook, source, amount);
        };
    }

    @Override
    public boolean shouldBeSaved() {
        return stage == Stage.LOOSE && super.shouldBeSaved();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null; // a bell saved before it had one drops and breaks
    }

    /** Its Ring, by its UUID, if it is loaded. */
    private @Nullable TollingRingEntity ring() {
        if (ring != null && !ring.isRemoved()) return ring;
        ring = null;
        if (owner != null && level() instanceof ServerLevel server && server.getEntity(owner) instanceof TollingRingEntity r) {
            ring = r;
        }
        return ring;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        switch (stage) {
            case FALLING -> {
                fall();
                return;
            }
            case GROUNDED -> {
                if (++stageTicks > SILENT_TICKS) breakUp(false);
                return;
            }
            default -> {
            }
        }
        TollingRingEntity r = ring();
        missing = r == null ? missing + 1 : 0;
        if (owner == null || (r != null && r.isDeadOrDying()) || missing > MISSING_TICKS) {
            startFall();
            return;
        }
        if (r == null) { // its Ring hasn't loaded beside it yet: it waits where it is
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }
        if (stage == Stage.LOOSE) {
            hunt(r);
        } else {
            sortieStep(r);
        }
    }

    /** A loose bell free to hold a chord: hunting, circling, not humming, lunging or resting. */
    boolean freeForChord() {
        return stage == Stage.LOOSE && hunt == Hunt.CIRCLE && chordLeft <= 0 && isAlive();
    }

    /** Holds still for {@code ticks} as one end of a chord, its lip glowing. */
    void chord(int ticks) {
        chordLeft = ticks;
        entityData.set(LOOK, HUMMING);
    }

    /** It holds a chord now. */
    boolean chording() {
        return chordLeft > 0;
    }

    /** A loose bell's hunt: circling its player, then a hum, a dash down the line it drew and a rest at its end. */
    private void hunt(TollingRingEntity r) {
        if (chordLeft > 0) { // one end of a chord: still where it stopped until the line fades
            setDeltaMovement(getDeltaMovement().scale(0.5));
            if (--chordLeft == 0) {
                entityData.set(LOOK, PLAIN);
                lungeIn = LUNGE_GAP;
            }
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || target instanceof Player p && (p.isCreative() || p.isSpectator())) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            if (hunt != Hunt.DASH) {
                hunt = Hunt.CIRCLE;
                entityData.set(LOOK, PLAIN);
            }
            return;
        }
        huntTicks++;
        switch (hunt) {
            case CIRCLE -> {
                circle(target);
                if (--lungeIn <= 0 && r.admitLunge(target, HUM_TICKS + DASH_TICKS)) hum(target);
            }
            case HUM -> {
                setDeltaMovement(getDeltaMovement().scale(0.5));
                if (huntTicks % 3 == 0) sparkLine(position().add(0.0, getBbHeight() / 2.0, 0.0),
                        to.add(0.0, getBbHeight() / 2.0, 0.0));
                if (huntTicks >= HUM_TICKS) dash();
            }
            case DASH -> {
                Vec3 at = from.lerp(to, Math.min(1.0, huntTicks / (double) DASH_TICKS));
                setDeltaMovement(Vec3.ZERO);
                setPos(at.x, at.y, at.z);
                hasImpulse = true;
                strike(r);
                if (huntTicks >= DASH_TICKS) {
                    hunt = Hunt.REST;
                    huntTicks = 0;
                    playSound(SoundEvents.BELL_BLOCK, 1.5F, 0.7F);
                }
            }
            case REST -> {
                setDeltaMovement(getDeltaMovement().scale(0.6));
                if (huntTicks >= REST_TICKS) {
                    hunt = Hunt.CIRCLE;
                    huntTicks = 0;
                    orbit = Double.NaN;
                    lungeIn = LUNGE_GAP + random.nextInt(30);
                }
            }
        }
    }

    /**
     * Circles {@code target} at {@link #ORBIT}, over their head, every bell the same way round; it steers clear of the
     * other bells and of every player, so none ever sits in anyone's face.
     */
    private void circle(LivingEntity target) {
        if (Double.isNaN(orbit)) orbit = Math.atan2(getZ() - target.getZ(), getX() - target.getX());
        orbit += ORBIT_SPEED;
        Vec3 goal = target.position().add(Math.cos(orbit) * ORBIT, target.getBbHeight() + ORBIT_RISE,
                Math.sin(orbit) * ORBIT);
        Vec3 steer = goal.subtract(position());
        Vec3 push = Vec3.ZERO;
        for (TollingBellEntity b : level().getEntitiesOfClass(TollingBellEntity.class, getBoundingBox().inflate(APART),
                b -> b != this && b.isAlive())) {
            Vec3 off = position().subtract(b.position());
            double d = off.length();
            push = push.add(d < 1.0E-3 ? new Vec3(random.nextDouble() - 0.5, 0.0, random.nextDouble() - 0.5).scale(0.1)
                    : off.scale((APART - d) / d * 0.08));
        }
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(CLEAR), p -> !p.isSpectator())) {
            Vec3 off = new Vec3(getX() - p.getX(), 0.0, getZ() - p.getZ());
            double d = off.length();
            if (d < CLEAR) push = push.add(d < 1.0E-3 ? new Vec3(0.1, 0.05, 0.0) : off.scale((CLEAR - d) / d * 0.1));
        }
        setDeltaMovement(getDeltaMovement().scale(0.75)
                .add(steer.normalize().scale(Math.min(0.1, steer.length() * 0.04))).add(push));
    }

    /** Starts the hum: the line from it through where {@code target} stands now, fixed once drawn. */
    private void hum(LivingEntity target) {
        hunt = Hunt.HUM;
        huntTicks = 0;
        from = position();
        Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.55 - getBbHeight() / 2.0, 0.0);
        Vec3 line = aim.subtract(from);
        double length = Math.min(DASH_MOST, line.length() + DASH_PAST);
        to = from.add(line.normalize().scale(length));
        to = new Vec3(to.x, Math.max(to.y, target.getY() - 0.2), to.z); // never into the floor
        entityData.set(LOOK, HUMMING);
        playSound(SoundEvents.BELL_RESONATE, 1.5F, 1.7F);
    }

    private void dash() {
        hunt = Hunt.DASH;
        huntTicks = 0;
        struck.clear();
        entityData.set(LOOK, PLAIN);
        level().broadcastEntityEvent(this, ATTACK_EVENT); // the lunge clip: it draws back and rings forward
    }

    /** A sortie: the flight along its line, the rest where it lands, the way home. */
    private void sortieStep(TollingRingEntity r) {
        stageTicks++;
        setDeltaMovement(Vec3.ZERO);
        switch (stage) {
            case FLYING -> {
                if (stageTicks == 1) level().broadcastEntityEvent(this, ATTACK_EVENT);
                Vec3 at = from.lerp(to, Math.min(1.0, stageTicks / (double) TollingRingSorties.FLIGHT_TICKS));
                setPos(at.x, at.y, at.z);
                strike(r);
                if (stageTicks >= TollingRingSorties.FLIGHT_TICKS) {
                    stage = Stage.RESTING;
                    stageTicks = 0;
                    playSound(SoundEvents.BELL_BLOCK, 2.0F, 0.6F);
                }
            }
            case RESTING -> {
                if (stageTicks >= TollingRingSorties.REST_TICKS) {
                    stage = Stage.HOMING;
                    stageTicks = 0;
                }
            }
            case HOMING -> {
                Vec3 hookAt = hook < 0 ? null : r.hookAt(hook); // a recalled loose bell: into the hub
                Vec3 home = hookAt == null ? r.position() : hookAt.subtract(0.0, getBbHeight() / 2.0, 0.0);
                Vec3 way = home.subtract(position());
                if (way.length() < 1.0 || stageTicks > 40) {
                    if (hook >= 0) r.rehang(hook);
                    discard();
                    return;
                }
                Vec3 at = position().add(way.normalize().scale(Math.min(way.length(), 1.4)));
                setPos(at.x, at.y, at.z);
            }
            default -> {
            }
        }
    }

    /** In flight or on a dash: whoever it passes takes the blow, once a flight, from the Ring through this bell. */
    private void strike(TollingRingEntity r) {
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.6),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            if (!struck.add(p.getUUID())) continue;
            DamageSource blow = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(DamageTypes.MOB_ATTACK), this, r);
            if (p.hurt(blow, p.getMaxHealth() * STRIKE)) {
                Vec3 push = to.subtract(from).normalize().scale(0.6);
                p.push(push.x, 0.25, push.z);
                p.hurtMarked = true;
                playSound(SoundEvents.BELL_BLOCK, 2.0F, 1.2F);
            }
        }
    }

    /** Its Ring is gone: it stops where it is, shivers a moment, then drops. */
    private void startFall() {
        stage = Stage.FALLING;
        stageTicks = 0;
        hook = -1;
        fallIn = 1 + random.nextInt(FALL_STAGGER);
        entityData.set(LOOK, FALLING);
    }

    private void fall() {
        if (fallIn > 0) {
            setDeltaMovement(getDeltaMovement().scale(0.6));
            if (--fallIn == 0) {
                setNoGravity(false);
                playSound(SoundEvents.CHAIN_BREAK, 1.2F, 1.3F);
            }
            return;
        }
        if (onGround() || isInWater() || ++stageTicks > FALL_MOST) breakUp(true);
    }

    /** It breaks: shards of bronze and a cracked last clank, or, {@code loud} false, it crumbles quietly where it lay. */
    private void breakUp(boolean loud) {
        if (level() instanceof ServerLevel level) {
            double y = getY() + getBbHeight() / 2.0;
            level.sendParticles(FX.get("shard"), getX(), y, getZ(), loud ? 16 : 8, 0.3, 0.4, 0.3, 0.15);
            level.sendParticles(FX.get("dust"), getX(), getY() + 0.2, getZ(), loud ? 6 : 8, 0.4, 0.1, 0.4, 0.02);
            if (loud) {
                level.sendParticles(FX.get("spark"), getX(), y, getZ(), 8, 0.2, 0.3, 0.2, 0.2);
                playSound(SoundEvents.BELL_BLOCK, 1.6F, 0.5F);
                playSound(SoundEvents.ANVIL_BREAK, 0.8F, 1.3F);
            }
        }
        discard();
    }

    /** Struck down, it bursts into its shards at once rather than lying a second and puffing to dust. */
    @Override
    protected void tickDeath() {
        if (++deathTime == 1 && !level().isClientSide) breakUp(true);
    }

    /** A line of sparks from {@code a} to {@code b}: the path it will fly, the grammar its sorties taught. */
    private void sparkLine(Vec3 a, Vec3 b) {
        if (!(level() instanceof ServerLevel level)) return;
        Vec3 span = b.subtract(a);
        int steps = Math.max(1, (int) Math.ceil(span.length() / 0.6));
        for (int k = 0; k <= steps; k++) {
            Vec3 p = a.add(span.scale(k / (double) steps));
            level.sendParticles(FX.get("spark"), p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4,
                state -> grounded() ? PlayState.STOP : state.setAndContinue(IDLE)));
        // No transition, in step with the server; BossGeoRenderer's CutBlend smooths a cut (#2004).
        controllers.add(BossFx.on(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("lunge", RawAnimation.begin().thenPlay("animation.tolling_bell.lunge"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
