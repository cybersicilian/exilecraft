package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.world.StarfallLanding;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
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
 * The Tolling Ring, the first Frontier boss (docs/bosses/01-tolling-ring.md): a crown of cracked bronze bells on an iron
 * hoop, a tenor bell under its hub, that wakes on clear nights and fades at dawn. Its verb is <i>be off the ground on
 * the beat</i>: a toll ({@link TollingRingNotes}) hits everyone touching the world, a Hush everyone off it, and anyone
 * outside the toll line ({@link TollingRingLine}) is caught by the Peal either way. It orbits its anchor inside that
 * line, rests when nobody is in the fight, and passes through walls. Its death sets {@code boss/tolling_ring}; its first
 * fall brings a Starfall crater down where its stars pointed ({@link StarfallLanding}, #2534).
 *
 * <p>Its phrase (Ian, 2026-12-03: fights that aren't flat): after an odd toll a bell goes out on a sortie
 * ({@link TollingRingSorties}), after an even one a big slow swing, the crown drop ({@link TollingRingDrop}) and the
 * swoop ({@link TollingRingSwoop}) in turn, strung by {@link TollingRingCombos}; its punishes are
 * {@link TollingRingPunish}. Each is told by a low warning toll and a mark on the ground. At half health (the
 * Breaking) four bells break off and hunt ({@link TollingBellEntity}), shielding it while they ring, and the line grinds
 * in; a Dissonant world ({@link Resonance}) adds a third phase and echo tolls, a Hollow one late tolls. At 15% comes
 * the Last Hour ({@link TollingRingLastHour}), once. Its death is {@link TollingRingDeath}.
 *
 * <p>Its body is Monster Expansion's part hitboxes on its GeckoLib model ({@link TollingRingFrame}): each bell, hoop
 * segment and spoke, turning with the ring (its idle runs on the world clock, {@link WorldClockController}). Bell N
 * hangs on hoop segment N, so cutting a segment grounds its bell; a bell knocked off before its phase never rises.
 */
public class TollingRingEntity extends PartedBoss implements GeoEntity {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    public static final String FLAG = "boss/tolling_ring";
    private static final int TELEGRAPH_TICKS = 20;
    /** Dissonant: the echo toll lands this long after the first: a held jump or a second press clears it (plan 01). */
    private static final int ECHO_TICKS = 16;

    private int tollTimer;
    /** Its first fall in this world: once its death plays out, a fresh Starfall crater comes down near it (#2534). */
    private boolean starfallDue;
    private int fadeTicks;
    /** Ticks until the echo toll, or 0 for none. */
    private int echoIn;
    /** Hollow: extra ticks the next toll waits, learned from a toll everyone jumped. */
    private int lateBy;
    /** Client: when the last toll's tell began, and the last bells began to fall. */
    private int tollAt = -100;
    private int breakAt = -100;
    /** Client: when the last big swing's tell began, and how long it runs. */
    private int swingAt = -100;
    /** Client: when the last Hush's tell began. */
    private int hushAt = -100;
    private int swingTell;

    /** Entity event: the telegraph, a second before the toll. Starts the swing. */
    static final byte TOLL_EVENT = 70;
    /** Entity event: the reveal plays whole, so the summon clip runs on its beat. */
    private static final byte SUMMON_EVENT = 71;
    /** The summon clip's length in ticks: 16 beats of B01 at 138 bpm, its reveal scene's clock. */
    private static final int SUMMON_TICKS = 139;
    /** Ticks a beat of B01; the summon tolls on beats 4 and 12. */
    private static final float SUMMON_BEAT = 20.0F * 60.0F / 138.0F;
    private int summonAt = -1000;
    /** Entity events: a crown drop, a swoop (their clips, here and on every client). */
    static final byte DROP_EVENT = 72;
    static final byte SWOOP_EVENT = 73;
    /** It hovers this high over its target between moves: its bells out of a sword's reach. */
    static final double HOVER = 4.5;
    /** A loose bell's lunge lands at least this far from a toll's, and from another bell's lunge. */
    private static final int LUNGE_CLEAR = 12;
    /** The phase beat: it reels this long while every bell on the hoop rings out in turn, a note every two ticks. */
    private static final int PHASE_REEL = 40;
    /** How high over the anchor it hangs through a Falter: low enough for every blade. */
    private static final double FALTER_UP = 1.5;

    private final TollingRingDrop drop = new TollingRingDrop(this);
    private final TollingRingSwoop swoop = new TollingRingSwoop(this);
    private final TollingRingCombos combos = new TollingRingCombos(this, drop, swoop);
    private final TollingRingPunish punish = new TollingRingPunish(this, combos);
    private final TollingRingDeath death = new TollingRingDeath(this);
    private final TollingRingNotes notes = new TollingRingNotes(this);
    /** The toll line and the leash (#2592), and the Last Hour. */
    private final TollingRingLine line = new TollingRingLine(this);
    private final TollingRingLastHour lastHour = new TollingRingLastHour(this, notes, line);
    /** Tolls rung, and the next big swing, taking turns. */
    private int tolls;
    private TollingRingCombos.Move nextSwing = TollingRingCombos.Move.DROP;
    private boolean wasBusy;
    private long nextLungeAt;
    /** Client: the idle's turn of the ring when it died, held through the death clip (the model's). */
    public float deathTurn = Float.NaN;

    /** Bells out on a sortie and the humming bell, for the model ({@link TollingRingSorties#mask}). */
    private static final EntityDataAccessor<Integer> SORTIE = SynchedEntityData.defineId(TollingRingEntity.class,
            EntityDataSerializers.INT);
    private final TollingRingSorties sorties = new TollingRingSorties(this);
    /** Sympathy, the Falter and Dissonant's Chords: the loose bells' part in the Peal (#3097). */
    private final TollingRingResonance resonance = new TollingRingResonance(this, sorties);
    /** Its Last Hour: {@link TollingRingLastHour#NONE}, {@code STRIKING} or {@code STRUCK}, for the model's tenor. */
    private static final EntityDataAccessor<Integer> HOUR = SynchedEntityData.defineId(TollingRingEntity.class,
            EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.tolling_ring.idle");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    /** Each bell's bone, and zone: {@code bell_0} to {@code bell_7}. */
    public static String bell(int index) {
        return "bell_" + index;
    }

    /** Each hoop segment's bone and zone, {@code hoop_0} to {@code hoop_7}; bell N hangs on segment N. */
    public static String hoop(int index) {
        return "hoop_" + index;
    }

    /** Each spoke's bone and zone, {@code spoke_0} to {@code spoke_3}, at 0, 90, 180 and 270 degrees. */
    public static String spoke(int index) {
        return "spoke_" + index;
    }

    public TollingRingEntity(EntityType<? extends TollingRingEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10, 32.0);
        setNoGravity(true);
        noPhysics = true;
    }

    /** Solo max health 1000: the low end of its act's boss window in docs/progression/balance/yardstick.md (solo, 3-6 minutes at 40% uptime; Ian, 2026-12-06), before party scaling. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return TollingRingFrame.PARTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SORTIE, 0);
        builder.define(HOUR, TollingRingLastHour.NONE);
    }

    public int hourState() {
        return entityData.get(HOUR);
    }

    void hourState(int state) {
        entityData.set(HOUR, state);
    }

    /** Client: how far its tenor has dropped on its chain for the Last Hour, 0 to 1. */
    public float tenorDrop(float partial) {
        return lastHour.tenorDrop(partial);
    }

    TollingRingLine line() {
        return line;
    }

    /** It falters now: low and limp, its shield down ({@link TollingRingResonance}). */
    boolean faltering() {
        return resonance.faltering();
    }

    TollingRingSorties sorties() {
        return sorties;
    }

    /** Its big moves, the crown drop and the swoop: a GameTest opens one on a player of its choosing. */
    TollingRingCombos combos() {
        return combos;
    }

    /** Bell {@code i} is out on a sortie, so its hook hangs empty. */
    public boolean bellAway(int i) {
        return TollingRingSorties.away(entityData.get(SORTIE), i);
    }

    /** Bell {@code i} is humming, the tell before it goes out: it shivers and its lip lights. */
    public boolean bellHumming(int i) {
        return TollingRingSorties.humming(entityData.get(SORTIE), i);
    }

    /** Server: a bell out on a sortie is where its entity is, and has no hitbox on the hoop meanwhile. */
    @Override
    protected @Nullable Vec3 partAway(String bone) {
        return sorties.at(bone);
    }

    /** Server: where bell {@code i}'s hook is now, for a bell flying home (the middle of its hitbox there). */
    @Nullable Vec3 hookAt(int i) {
        return parts().restAt(bell(i));
    }

    /** Server: bell {@code i} is home, hanging from its hook again. */
    void rehang(int i) {
        sorties.rehang(i);
    }

    /** Server: a blow on bell {@code i} while it's out lands as a blow on that bell. */
    boolean hurtAway(int i, DamageSource source, float amount) {
        return parts().hurtAway(bell(i), source, amount);
    }

    void syncSortie() {
        entityData.set(SORTIE, sorties.mask());
    }

    /** Server: a big move begins: its clip, here (its hitboxes) and on every client. */
    void cue(byte event, String clip) {
        level().broadcastEntityEvent(this, event);
        parts().play(clip);
    }

    /** Server: a move carries it to {@code at} this tick, in place of its own flight. */
    void carryTo(Vec3 at) {
        setDeltaMovement(Vec3.ZERO);
        setPos(at.x, at.y, at.z);
        hasImpulse = true;
    }

    /** Server: a move's blow struck {@code victim}: the string won't strike them again. */
    void drewBlood(LivingEntity victim) {
        combos.drewBlood(victim);
    }

    /**
     * Server: whether one of its loose bells may lunge at {@code target}, landing {@code tell} ticks from now. One tell at
     * a time for a first boss: never while a drop or swoop is told, never landing within {@link #LUNGE_CLEAR} ticks of a
     * toll (or its echo) or of another bell's lunge, and never past the attack director.
     */
    boolean admitLunge(LivingEntity target, int tell) {
        long now = level().getGameTime();
        if (now < nextLungeAt || combos.telling() || revealing() || !isAlive()) return false;
        if (!combos.busy()) {
            int toToll = tollPeriod() + lateBy - tollTimer;
            if (toToll <= TELEGRAPH_TICKS + lateBy) return false; // the draw: loose bells glow for Sympathy, never lunge
            if (Math.abs(toToll - tell) < LUNGE_CLEAR) return false;
            if (phase() >= 3 && Math.abs(toToll + ECHO_TICKS - tell) < LUNGE_CLEAR) return false;
        }
        if (echoIn > 0 && Math.abs(echoIn - tell) < LUNGE_CLEAR) return false;
        if (!director().admit(target.getUUID(), now, tell)) return false;
        nextLungeAt = now + LUNGE_CLEAR;
        return true;
    }

    /** Hollow: the next toll lands late, so its draw holds and the swing-through waits ({@link #release}). */
    boolean holdsDraw() {
        return lateBy > 0 && !shieldOff();
    }

    /**
     * Hollow's honest tell: the draw held at its top through the late ticks, the toll clip (draw and swing) starts
     * {@code TELEGRAPH_TICKS} before the late impact, so the swing-through always comes the same ticks before it lands.
     */
    private void release(ServerLevel level) {
        level.broadcastEntityEvent(this, TOLL_EVENT);
        parts().play("toll");
        playSound(SoundEvents.BELL_BLOCK, 2.0F, 0.6F);
    }

    private int tollPeriod() {
        return phase() == 1 ? 70 : 50;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Client: a bell broken off at this phase change is still seen falling ({@link TollingRingBells#BREAK_SECONDS}). */
    public boolean bellFalling(int bell) {
        return phase() == TollingRingBells.brokenAt(bell)
                && tickCount - breakAt < (int) (TollingRingBells.BREAK_SECONDS * 20.0F);
    }

    /**
     * Client: a toll is being drawn, so the bells' mouths light and the frame's rims flare (the summon's two tolls as
     * well, and a drop's or a swoop's tell).
     */
    public boolean tollDrawing() {
        int since = tickCount - summonAt;
        for (int beat : new int[] {4, 12}) {
            float lands = beat * SUMMON_BEAT;
            if (since >= lands - TELEGRAPH_TICKS && since < lands) return true;
        }
        return tickCount - tollAt < TELEGRAPH_TICKS || tickCount - hushAt < TELEGRAPH_TICKS || tickCount - swingAt < swingTell;
    }

    /** Client: how far the bells have turned their mouths out for a Hush, 0 to 1, falling back after it lands. */
    public float hushDraw(float partial) {
        float since = tickCount - hushAt + partial;
        if (since < 0.0F || since > TELEGRAPH_TICKS + 12) return 0.0F;
        return since <= TELEGRAPH_TICKS ? Math.min(1.0F, since / 8.0F) : 1.0F - (since - TELEGRAPH_TICKS) / 12.0F;
    }

    /** The reveal: it wakes out of its hang on the scene's beat when the scene plays whole, else it just tolls. */
    @Override
    protected void onReveal(int ticks) {
        boolean whole = ticks >= SUMMON_TICKS;
        level().broadcastEntityEvent(this, whole ? SUMMON_EVENT : TOLL_EVENT);
        parts().play(whole ? "summon" : "toll");
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(SUMMON_EVENT);
        return true;
    }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        // A phase change after spawn snaps bells off; one loaded already broken just shows fewer.
        if (PHASE.equals(key) && level().isClientSide && tickCount > 0 && phase() >= 2) {
            breakAt = tickCount;
            triggerAnim("action", "break_" + Math.min(phase(), TollingRingBells.PHASES));
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == TOLL_EVENT) {
            tollAt = tickCount;
            triggerAnim("action", "toll");
            return;
        }
        if (id == TollingRingNotes.HUSH_EVENT) {
            hushAt = tickCount;
            return;
        }
        if (id == TollingRingLastHour.EVENT) {
            lastHour.began(tickCount);
            triggerAnim("action", "last_hour");
            return;
        }
        if (id == SUMMON_EVENT) {
            summonAt = tickCount;
            triggerAnim("action", "summon");
            return;
        }
        if (id == DROP_EVENT || id == SWOOP_EVENT) {
            swingAt = tickCount;
            swingTell = id == DROP_EVENT ? TollingRingDrop.IMPACT : TollingRingSwoop.TELL;
            triggerAnim("action", id == DROP_EVENT ? TollingRingDrop.CLIP : TollingRingSwoop.CLIP);
            return;
        }
        if (id == EntityEvent.DEATH) {
            triggerAnim("action", "death");
        }
        super.handleEntityEvent(id);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();

        if (!com.cybersicilian.exile_core.sky.LocalSky.nightAt(level, blockPosition())) {
            // It fades with its own dawn (the local sun, #2695): rises and is gone, and has to be called again another night.
            setDeltaMovement(getDeltaMovement().scale(0.9).add(0, 0.06, 0));
            if (++fadeTicks > 100) {
                level.sendParticles(FX.get("peal"), getX(), getY(), getZ(), 60, 2, 1, 2, 0.05);
                discard();
            }
            return;
        }
        fadeTicks = 0;

        boolean dissonant = (Resonance.dissonant(level.getServer()) || com.cybersicilian.exile_frontier.boss.Recurrence.evolved(this));
        boolean resting = line.tick(level, lastHour.restTop(dissonant)); // nobody in the fight: home, healing
        boolean carried = combos.tick(level); // a drop or swoop carries it, its blows already landed this tick
        sorties.tick(level);
        notes.peal(level);
        if (lastHour.due(dissonant)) {
            combos.stop();
            echoIn = 0;
            lateBy = 0;
            lastHour.start(level);
        }
        int toll = tollPeriod();
        boolean drawing = tollTimer >= toll - TELEGRAPH_TICKS && notes.told() == TollingRingNotes.Note.TOLL;
        if (resonance.tick(level, drawing, shieldOff())) { // the Falter: low and limp, no attacks, no shield
            combos.stop();
            echoIn = 0;
            tollTimer = 0;
            steer(line.orbit(0.0, 0.0, FALTER_UP));
            return;
        }
        if (lastHour.tick(level)) { // the twelve: low over the anchor, nothing else
            steer(lastHour.hang());
            return;
        }
        LivingEntity target = getTarget();
        if (resting || target == null || !target.isAlive()) {
            if (!carried) steer(resting ? line.orbit(0.0, 0.0, TollingRingLine.ORBIT_UP) : position());
            return;
        }

        if (!carried && windingUp()) { // reeling (its phase beat): it sways where it hangs
            setDeltaMovement(getDeltaMovement().scale(0.6));
        } else if (!carried) { // round the anchor, once every 180 ticks, never past the line; low once its hour is struck
            Vec3 goal = shieldOff() ? lastHour.hang() : line.orbit(tickCount * Math.PI / 90.0,
                    phase() == 1 ? TollingRingLine.ORBIT : TollingRingLine.ORBIT - 1.0, TollingRingLine.ORBIT_UP);
            steer(goal);
            getLookControl().setLookAt(target, 30.0F, 30.0F);
        }

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            combos.stop();
            setPhase(2);
            line.contract(level, TollingRingLine.BREAKING);
            sorties.spawnLoose(level, target, sorties.loosen(2));
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && dissonant) {
            combos.stop();
            setPhase(3);
            sorties.spawnLoose(level, target, sorties.loosen(3));
        }

        int period = tollPeriod();
        boolean busy = combos.busy();
        if (wasBusy && !busy) tollTimer = Math.max(tollTimer, period - TELEGRAPH_TICKS - 15); // up again: a toll soon
        wasBusy = busy;
        // A move or a reel holds the phrase, but a toll already told always lands.
        if (!(busy || windingUp()) || tollTimer > period - TELEGRAPH_TICKS) {
            tollTimer++;
            if (tollTimer == period - TELEGRAPH_TICKS) {
                notes.telegraph(level);
            }
            if (lateBy > 0 && tollTimer == period + lateBy - TELEGRAPH_TICKS && notes.told() == TollingRingNotes.Note.TOLL) {
                release(level); // Hollow: the held draw swings through on time for the late impact
            }
            if (tollTimer >= period + lateBy) {
                TollingRingNotes.Note struck = notes.told();
                boolean allCleared = notes.strike(level, struck);
                if (struck == TollingRingNotes.Note.TOLL) resonance.sympathy(level);
                lateBy = Resonance.hollow(level.getServer()) && allCleared ? 4 + random.nextInt(8) : 0;
                tollTimer = 0;
                tolls++;
                if (phase() >= 3) {
                    echoIn = ECHO_TICKS;
                }
            } else if (tollTimer == 1 && tolls > 0) { // the beat after a toll: a sortie, or a big swing
                if (tolls % 2 == 1) {
                    sorties.send(level, phase() >= 2);
                } else if (!line.outside(target) && combos.open(target, nextSwing)) { // never past the line
                    nextSwing = nextSwing == TollingRingCombos.Move.DROP ? TollingRingCombos.Move.SWOOP
                            : TollingRingCombos.Move.DROP;
                }
            }
        }
        if (echoIn > 0 && --echoIn == 0) {
            notes.strike(level, notes.told());
            if (notes.told() == TollingRingNotes.Note.TOLL) resonance.sympathy(level);
        }
        // its punishes ({@link TollingRingPunish}), never while a toll is told
        punish.tick(!windingUp() && echoIn == 0 && tollTimer < period - TELEGRAPH_TICKS - 5);
    }

    /**
     * The phase change as a moment: it reels, the ground shakes, the cracked bells break away, and every bell still on
     * the hoop rings out in turn round it, falling in pitch.
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        reel(PHASE_REEL);
        BossImpact.shake(level, position(), 32.0, 0.5F, 30);
        playSound(SoundEvents.BELL_RESONATE, 5.0F, to >= 3 ? 0.4F : 0.6F);
        notes.pealRound();
    }

    /** Flies toward {@code goal}, easing in. */
    private void steer(Vec3 goal) {
        Vec3 toGoal = goal.subtract(position());
        setDeltaMovement(getDeltaMovement().scale(0.7)
                .add(toGoal.normalize().scale(Math.min(0.35, toGoal.length() * 0.1))));
    }

    /** Its shield is off for good: the Last Hour has come. */
    private boolean shieldOff() {
        return lastHour.shieldOff();
    }

    /**
     * A bell knocked off by blows rings out its Resonance and is gone (where it is, if out on a sortie): it won't rise
     * when its phase comes. A hoop segment cut grounds the bell hung on it.
     */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        int i = zone.indexOf('_') < 0 ? -1 : Integer.parseInt(zone.substring(zone.indexOf('_') + 1));
        if (zone.startsWith("hoop_")) {
            sorties.strand(i);
            return;
        }
        if (!zone.startsWith("bell_")) return;
        sorties.knockedOff(i);
        if (source != null && level() instanceof ServerLevel level) {
            level.sendParticles(FX.get("spark"), at.x, at.y, at.z, 30, 0.5, 0.6, 0.5, 0.2);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_RESONATE, getSoundSource(), 2.0F, 0.5F);
        }
    }

    /** Everyone the Ring's tolls reach, and its sorties aim at: everyone in the fight ({@link TollingRingLine}). */
    List<Player> playersInReach() {
        return line.fighters();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (phase() >= 2 && !level().isClientSide && !shieldOff() && sorties.looseRinging()) {
            amount *= 0.2F;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        combos.stop();
        super.die(source);
        if (level() instanceof ServerLevel server) {
            FoundryData data = FoundryData.get(server.getServer());
            starfallDue = !data.hasFlag(FLAG);
            data.setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG); // and its Dissonant kill, for Afterring (#1019)
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.tolling_ring.defeated"), false);
        }
    }

    /**
     * Its death clip plays out first (#2084, {@link TollingRingDeath}): the bells fall silent one by one, the hoop
     * cracks, it crashes to the floor with a last toll, and the wreck breaks apart.
     */
    @Override
    protected int deathTicks() {
        return TollingRingDeath.TICKS;
    }

    @Override
    protected void deathBeat(int deathTime) {
        death.beat((ServerLevel) level(), deathTime);
    }

    @Override
    protected void deathEnd(ServerLevel level) {
        death.end(level);
        if (starfallDue) StarfallLanding.fall(level, position(), lastHour.lastStar(level)); // the crater (#2534), where the stars pointed
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        line.save(tag);
        lastHour.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        line.load(tag);
        lastHour.load(tag);
        // A Ring saved past its Breaking before bells were parts: those bells are already gone.
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            if (TollingRingBells.brokenAt(i) <= phase()) parts().shatter(bell(i), true);
        }
    }

    /** The crown is 6 blocks across and 4 tall over a box the size of its hub and tenor: draw it while any shows. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.2, 1.6, 3.2);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(this, "move", 6, state -> state.setAndContinue(IDLE)));
        AnimationController<TollingRingEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        action.triggerableAnim("toll", RawAnimation.begin().thenPlay("animation.tolling_ring.toll"));
        action.triggerableAnim("last_hour", RawAnimation.begin().thenPlay("animation.tolling_ring.last_hour"));
        action.triggerableAnim("summon", RawAnimation.begin().thenPlay("animation.tolling_ring.summon"));
        for (int phase = 2; phase <= TollingRingBells.PHASES; phase++) {
            action.triggerableAnim("break_" + phase, RawAnimation.begin().thenPlay("animation.tolling_ring.break_" + phase));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.tolling_ring.death"));
        action.triggerableAnim(TollingRingDrop.CLIP, RawAnimation.begin().thenPlay("animation.tolling_ring.drop"));
        action.triggerableAnim(TollingRingSwoop.CLIP, RawAnimation.begin().thenPlay("animation.tolling_ring.swoop"));
        controllers.add(BossFx.on(action)); // the bells' charge, shock and fall: boss_drafts/tolling_ring.effects.json
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Its passives: its row of docs/bosses/wreck-and-passives.md (#2717). */
    @Override
    protected List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return com.cybersicilian.exile_frontier.boss.passive.PassiveRows.tollingRing(this, notes::struck);
    }
}
