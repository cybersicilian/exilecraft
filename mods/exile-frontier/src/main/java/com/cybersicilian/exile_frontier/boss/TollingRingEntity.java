package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.world.StarfallLanding;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.level.block.Blocks;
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
 * The Tolling Ring, the first Frontier boss: a crown of cracked bronze bells on an iron hoop, a tenor bell under its
 * hub, that wakes on clear nights.
 *
 * <p>Phase one: it circles its target and tolls. A toll is telegraphed a second early (a low bell and sparks at
 * your feet); anyone standing on the ground when it lands takes a shockwave, so you jump it. Phase two (half
 * health): four bells break off and hunt you, and the ring takes a fifth of the damage while any of them still
 * ring. It passes through walls, so it can't be walled out, and it fades at dawn. Its death sets the
 * {@code boss/tolling_ring} world flag, which lets the Verdant move in; its first fall brings a fresh Starfall crater
 * down near it once its death has played out ({@link StarfallLanding}, #2534).
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: two more bells break off,
 * and every toll rings twice, the echo landing just after you come down from the first. In a Hollow world it
 * learns your timing: after a toll everyone cleared, the next one lands a little late.
 *
 * <p>Its body is Monster Expansion's part hitboxes on its GeckoLib model ({@link #PARTS}): each bell on the hoop is a
 * hitbox, turning with the ring (its idle runs on the world clock, {@link WorldClockController}), and a hit on a bell
 * is a hit on the Ring. The six cracked bells break off at 7.5% of its health taken on them; one broken off before
 * its phase comes never rises as a loose bell, as the Gale Orrery's planets never fly once knocked off.
 *
 * <p>From the first phase its bells go out on sorties ({@link TollingRingSorties}, #2038): one hums, flies the line
 * its sparks drew, rests where it lands and flies home. Its frame is parts too: the eight hoop segments and four
 * spokes crack by their own hits and are destroyed at full damage, and bell N hangs on hoop segment N, so cutting a
 * segment grounds its bell, on the hoop or out on the wing.
 *
 * <p>Its phrase (Ian, 2026-12-03: fights that aren't flat): it hovers {@link #HOVER} over its target, out of a sword's
 * reach, and tolls; the beat after an odd toll it sends a sortie, after an even one a big slow swing, the crown drop
 * ({@link TollingRingDrop}) and the swoop ({@link TollingRingSwoop}) in turn, strung by {@link TollingRingCombos}: one
 * move in phase one, two from the Breaking, three Dissonant. Each is told by a low warning toll and a mark on the
 * ground, and each ends with the Ring hanging low and limp, its bells in reach. Whoever hides under the crown gets the
 * drop; whoever hangs back gets the swoop. Its loose bells are its own by UUID ({@link TollingBellEntity}) and ask it
 * before each lunge ({@link #admitLunge}). Its death is {@link TollingRingDeath}.
 */
public class TollingRingEntity extends PartedBoss implements GeoEntity {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    public static final String FLAG = "boss/tolling_ring";
    private static final int TELEGRAPH_TICKS = 20;
    /** Dissonant: the echo toll lands this long after the first, about when a jump comes down. */
    private static final int ECHO_TICKS = 13;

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
    private int swingTell;

    /** Entity event: the telegraph, a second before the toll. Starts the swing. */
    private static final byte TOLL_EVENT = 70;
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

    private final TollingRingDrop drop = new TollingRingDrop(this);
    private final TollingRingSwoop swoop = new TollingRingSwoop(this);
    private final TollingRingCombos combos = new TollingRingCombos(this, drop, swoop);
    private final TollingRingPunish punish = new TollingRingPunish(this, combos);
    private final TollingRingDeath death = new TollingRingDeath(this);
    /** Tolls rung, and the next big swing, taking turns. */
    private int tolls;
    private TollingRingCombos.Move nextSwing = TollingRingCombos.Move.DROP;
    private boolean wasBusy;
    private long nextLungeAt;
    /** The phase beat's peal round the hoop: notes left. */
    private int pealLeft;
    /** Client: the idle's turn of the ring when it died, held through the death clip (the model's). */
    public float deathTurn = Float.NaN;

    /** Bells out on a sortie and the humming bell, for the model ({@link TollingRingSorties#mask}). */
    private static final EntityDataAccessor<Integer> SORTIE = SynchedEntityData.defineId(TollingRingEntity.class,
            EntityDataSerializers.INT);
    private final TollingRingSorties sorties = new TollingRingSorties(this);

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

    /** The spokes from the hub to the hoop, at 0, 90, 180 and 270 degrees. */
    private static final int SPOKES = 4;
    /**
     * A hoop segment's or spoke's health, as a share of the Ring's: the Slag Regent's plates' 6%, so a group can cut a
     * segment while its bell is out on one sortie.
     */
    private static final float FRAME_SHARE = 0.06F;

    public static String spoke(int index) {
        return "spoke_" + index;
    }

    /**
     * Its body as hitboxes: every bell on the hoop, plain (1.0), so a hit on one is a hit on the Ring. The six that ever
     * break off (cracked, their Resonance showing) break at 7.5% of its health taken on them; bells 3 and 7 never come
     * loose, but are destroyed at full damage like every part (20%, {@link BossParts#WEAK_SPAN}).
     */
    private static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "tolling_ring"), 1.0F, hitboxes(), zones(),
            Blocks.RAW_COPPER_BLOCK.defaultBlockState(), SoundEvents.BELL_BLOCK, SoundEvents.ANVIL_DESTROY);

    private static List<BossParts.Hitbox> hitboxes() {
        List<BossParts.Hitbox> out = new ArrayList<>();
        for (int i = 0; i < TollingRingBells.COUNT; i++) out.add(BossParts.Hitbox.of(bell(i)));
        for (int i = 0; i < TollingRingBells.COUNT; i++) out.add(BossParts.Hitbox.of(hoop(i)));
        for (int i = 0; i < SPOKES; i++) out.add(BossParts.Hitbox.of(spoke(i)));
        return out;
    }

    private static List<BossParts.Zone> zones() {
        List<BossParts.Zone> out = new ArrayList<>();
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            boolean breaks = TollingRingBells.brokenAt(i) != Integer.MAX_VALUE;
            out.add(breaks ? BossParts.Zone.breaks(bell(i), 1.0F, 0.075F, 0.0F) : BossParts.Zone.weak(bell(i), 1.0F));
        }
        // The frame: plain iron (1.0), each bar destroyed once FRAME_SHARE of the Ring's health has landed on it.
        for (int i = 0; i < TollingRingBells.COUNT; i++) out.add(BossParts.Zone.breaks(hoop(i), 1.0F, FRAME_SHARE, 0.0F));
        for (int i = 0; i < SPOKES; i++) out.add(BossParts.Zone.breaks(spoke(i), 1.0F, FRAME_SHARE, 0.0F));
        return out;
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
        return PARTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SORTIE, 0);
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
            if (Math.abs(toToll - tell) < LUNGE_CLEAR) return false;
            if (phase() >= 3 && Math.abs(toToll + ECHO_TICKS - tell) < LUNGE_CLEAR) return false;
        }
        if (echoIn > 0 && Math.abs(echoIn - tell) < LUNGE_CLEAR) return false;
        if (!director().admit(target.getUUID(), now, tell)) return false;
        nextLungeAt = now + LUNGE_CLEAR;
        return true;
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
        return tickCount - tollAt < TELEGRAPH_TICKS || tickCount - swingAt < swingTell;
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

        if (level.isDay()) {
            // It fades with the dawn: rises and is gone, and has to be called again another night.
            setDeltaMovement(getDeltaMovement().scale(0.9).add(0, 0.06, 0));
            if (++fadeTicks > 100) {
                level.sendParticles(FX.get("peal"), getX(), getY(), getZ(), 60, 2, 1, 2, 0.05);
                discard();
            }
            return;
        }
        fadeTicks = 0;

        boolean carried = combos.tick(level); // a drop or swoop carries it, its blows already landed this tick
        sorties.tick(level);
        peal(level);
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            if (!carried) setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }

        if (!carried && windingUp()) { // reeling (its phase beat): it sways where it hangs
            setDeltaMovement(getDeltaMovement().scale(0.6));
        } else if (!carried) {
            double angle = tickCount * Math.PI / 90.0; // once around every 180 ticks
            double radius = phase() == 1 ? 6.0 : 5.0;
            Vec3 goal = target.position().add(Math.cos(angle) * radius, HOVER, Math.sin(angle) * radius);
            Vec3 toGoal = goal.subtract(position());
            setDeltaMovement(getDeltaMovement().scale(0.7)
                    .add(toGoal.normalize().scale(Math.min(0.35, toGoal.length() * 0.1))));
            getLookControl().setLookAt(target, 30.0F, 30.0F);
        }

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            combos.stop();
            setPhase(2);
            spawnBells(level, target, loosen(2));
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            combos.stop();
            setPhase(3);
            spawnBells(level, target, loosen(3));
        }

        int period = tollPeriod();
        boolean busy = combos.busy();
        if (wasBusy && !busy) tollTimer = Math.max(tollTimer, period - TELEGRAPH_TICKS - 15); // up again: a toll soon
        wasBusy = busy;
        // A move or a reel holds the phrase, but a toll already told always lands.
        if (!(busy || windingUp()) || tollTimer > period - TELEGRAPH_TICKS) {
            tollTimer++;
            if (tollTimer == period - TELEGRAPH_TICKS) {
                telegraph(level);
            }
            if (tollTimer >= period + lateBy) {
                boolean allCleared = toll(level);
                lateBy = Resonance.hollow(level.getServer()) && allCleared ? 4 + random.nextInt(8) : 0;
                tollTimer = 0;
                tolls++;
                if (phase() >= 3) {
                    echoIn = ECHO_TICKS;
                }
            } else if (tollTimer == 1 && tolls > 0) { // the beat after a toll: a sortie, or a big swing
                if (tolls % 2 == 1) {
                    sorties.send(level, phase() >= 2);
                } else if (combos.open(target, nextSwing)) {
                    nextSwing = nextSwing == TollingRingCombos.Move.DROP ? TollingRingCombos.Move.SWOOP
                            : TollingRingCombos.Move.DROP;
                }
            }
        }
        if (echoIn > 0 && --echoIn == 0) {
            toll(level);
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
        pealLeft = TollingRingBells.COUNT * 2;
    }

    /** The phase beat's peal: a note every two ticks round the hoop, each lower. */
    private void peal(ServerLevel level) {
        if (pealLeft <= 0) return;
        pealLeft--;
        if (pealLeft % 2 != 0) return;
        int i = TollingRingBells.COUNT - 1 - pealLeft / 2;
        Vec3 at = parts().restAt(bell(i));
        if (at == null || parts().broken(bell(i)) || bellAway(i)) return; // only silence where it hung
        level.sendParticles(FX.get("spark"), at.x, at.y, at.z, 6, 0.2, 0.25, 0.2, 0.12);
        level.sendParticles(FX.get("peal"), at.x, at.y - 0.4, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        playSound(SoundEvents.BELL_BLOCK, 2.5F, 1.4F - i * 0.1F);
    }

    /**
     * Breaks off the bells that go at {@code phase} and are still on the hoop (their fall is the break clip), and
     * returns where each hung: those are the loose bells that rise. A bell already knocked off by blows never rises.
     */
    private List<Vec3> loosen(int phase) {
        List<Vec3> from = new ArrayList<>();
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            if (TollingRingBells.brokenAt(i) == phase && !parts().broken(bell(i))) {
                Vec3 at = parts().restAt(bell(i));
                parts().shatter(bell(i), true);
                if (!sorties.snap(i)) from.add(at != null ? at : position()); // one out on a sortie hunts from where it is
            }
        }
        return from;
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

    /** Everyone the Ring's tolls reach, and its sorties aim at. */
    List<Player> playersInReach() {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(18.0, 24.0, 18.0),
                p -> !p.isCreative() && !p.isSpectator());
    }

    private void telegraph(ServerLevel level) {
        playSound(SoundEvents.BELL_BLOCK, 3.0F, 0.5F);
        level.broadcastEntityEvent(this, TOLL_EVENT);
        parts().play("toll");
        for (Player p : playersInReach()) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8.0;
                level.sendParticles(FX.get("mark"), p.getX() + Math.cos(a) * 1.5, p.getY() + 0.1,
                        p.getZ() + Math.sin(a) * 1.5, 1, 0, 0, 0, 0);
            }
        }
    }

    /**
     * Rings a toll. Returns true if anyone was in reach and nobody was caught on the ground. Every phase's toll strikes
     * alike: the phases add verbs, not damage.
     */
    private boolean toll(ServerLevel level) {
        playSound(SoundEvents.BELL_BLOCK, 5.0F, 0.8F);
        BossImpact.shake(level, position(), 24.0, 0.3F, 8);
        float damage = 6.0F;
        boolean anyone = false;
        boolean caught = false;
        for (Player p : playersInReach()) {
            anyone = true;
            if (p.onGround()) {
                caught = true;
                p.hurt(damageSources().mobAttack(this), damage);
                level.sendParticles(FX.get("peal"), p.getX(), p.getY() + 0.5, p.getZ(), 8, 0.5, 0.3, 0.5, 0.05);
            }
        }
        return anyone && !caught;
    }

    /** The loose bells rise from where each hung ({@code from}), this Ring's by its UUID. */
    private void spawnBells(ServerLevel level, LivingEntity target, List<Vec3> from) {
        for (Vec3 at : from) {
            TollingBellEntity bell = FrontierRegistries.TOLLING_BELL.get().create(level);
            if (bell == null) {
                continue;
            }
            bell.moveTo(at.x, at.y - bell.getBbHeight() / 2.0, at.z, 0.0F, 0.0F);
            bell.tether(this);
            bell.setTarget(target);
            level.addFreshEntity(bell);
        }
    }

    /** Any of its own loose bells still ring: its shield holds. */
    private boolean bellsRinging() {
        return !level().getEntitiesOfClass(TollingBellEntity.class, getBoundingBox().inflate(48.0),
                b -> b.ringing() && b.ownedBy(this)).isEmpty();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (phase() >= 2 && !level().isClientSide && bellsRinging()) {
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
            Resonance.bossFell(server.getServer());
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
        if (starfallDue) StarfallLanding.fall(level, position()); // the fresh crater (#2534)
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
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
}
