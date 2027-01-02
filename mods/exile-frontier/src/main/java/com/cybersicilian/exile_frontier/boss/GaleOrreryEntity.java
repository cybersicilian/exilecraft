package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.Lee;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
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
 * The Gale Orrery, the rung 5 sky boss (#181): a drifting brass orrery of the old artificer order, built to read the
 * stars before they fell, now spinning wild in storms. It is called with a Storm Lens on a lightning rod above a
 * mountain peak in a thunderstorm ({@link StormLensItem}).
 *
 * <p>It comes down into the fight and travels (Ian, 2026-12-03: fights that don't feel flat; it had hung eleven blocks
 * up, turning like a turret): low over the party, its plumb bob in a sword's reach, gliding an epicycle round them
 * ({@link OrreryCourse}). Its moves run in strings that branch on the dodge ({@link OrreryCombos}): a quick sweep of
 * its gale ring and a heavy downdraft for whoever is near or under it ({@link OrreryBlows}), a low pass down a marked
 * lane for whoever keeps off ({@link OrreryPass}); after a heavy move it settles low and askew, the window to punish it.
 * Every blow is marked on the ground before it lands. Its rings also sweep gusts on their own beat: a gust is
 * telegraphed a second early (a stream of wind through everyone in reach, showing which way it will blow); when it
 * lands it shoves everyone hard sideways, meant to throw people off the peak. Crouching on the ground braces against
 * most of it, and lee shelters you from nearly all of it ({@link Lee}, #1130): <b>you are in lee when the wind's ray
 * to you is blocked</b>, by a crag, a wall you built, a sail, a planet, the boss or a friend.
 *
 * <p>Phase two (half health): its orbit whips two planets loose, and it takes a fifth of the damage while any circles
 * it (but not while it sags in a lull). The planets are actors ({@link OrreryPlanets}): thrown down a marked lane, or
 * swept wide through a marked band round it. The storm walk joins its strings ({@link OrreryStorm}: bolts down a line of
 * marked rings out to whoever stands far back), and now and then its great strike ({@link OrrerySyzygy}): it rises out
 * of reach, its planets line up on one bearing, and the storm runs down the marked lane; then it comes down spent. It
 * passes through walls, and when the thunderstorm ends it flees and is gone. Its death ({@link OrreryDeath}) jams its
 * gears, drops its planets and then itself, and breaks the storm; it sets the {@code boss/gale_orrery} world flag.
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: it calls lightning down on
 * players, every bolt on a ring marked on the ground a moment first. In a Hollow world it punishes the brace: anyone
 * who stays still on the ground for three seconds gets a gust aimed straight at them.
 *
 * <p>Its look is a GeckoLib armillary ({@code geo/entity/gale_orrery.geo.json}, {@code GaleOrreryGeoModel}): the gale
 * ring turns about the upright, the gimbal rocks inside it while its hoop turns through its pins (#2043), each planet
 * rides its own arm, and the weathervane on top swings on a spring in the wind and settles on the way the next gust
 * will shove you ({@link #VANE}, set as its tell starts). Between gusts the vane locks on one player and lances a bolt
 * of wind down the line it points ({@link OrreryLance}). Each move is an entity event
 * (the {@code *_CUE} ids) that plays its clip on the "action" controller ({@link #CLIPS}), cut to the server's timing:
 * the ring opens through the gust's one-second tell and claps shut as it lands, the storm gathers through a strike's
 * call and cracks as the bolt falls, and at half health the orbit whips its planets loose ({@link #RELEASE_TICKS}).
 * Its reveal plays the summon clip on B08's beat (docs/score-and-scenes.md).
 *
 * <p>Its body is Monster Expansion's part hitboxes on that model's bones ({@link #PARTS}, #1953): the storm glass a
 * weak spot that cracks and shatters, baring the storm (Ian, 2026-12-03: "The orrery's glass middle should be
 * destructible as should the planets"), eight gale-ring slabs that break off and weaken every gust, the two arm planets, which never fly loose
 * if broken off first, the plumb bob, the low target, the weathervane (broken off, no lance), and every segment of its
 * fine rings ({@link OrreryRings}): a gap
 * in the gimbal leaves a lane of still air, a gap in a planet's track derails it. The idle runs on the world clock
 * ({@link WorldClockController}), so the spinning ring's hitboxes stand where it is drawn.
 */
public class GaleOrreryEntity extends PartedBoss implements GeoEntity {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    public static final String FLAG = "boss/gale_orrery";
    /** The world yaw (degrees) the next or last gust blows toward; the vane points it. */
    private static final EntityDataAccessor<Float> VANE =
            SynchedEntityData.defineId(GaleOrreryEntity.class, EntityDataSerializers.FLOAT);
    /** How far below level the vane's head dips (degrees): 0 but while the lance aims down at someone. */
    private static final EntityDataAccessor<Float> VANE_DIP =
            SynchedEntityData.defineId(GaleOrreryEntity.class, EntityDataSerializers.FLOAT);
    public static final byte GUST_WINDUP_CUE = 70;
    public static final byte GUST_CUE = 71;
    public static final byte LIGHTNING_CUE = 72;
    public static final byte RELEASE_CUE = 73;
    public static final byte SUMMON_CUE = 74;
    /** The vane locks on for a lance: its head lights (no clip of its own; {@link OrreryLance}). */
    public static final byte LANCE_CUE = 75;
    /** The moves of its strings and its lull (Ian, 2026-12-03: fights that don't feel flat), each with its clip. */
    public static final byte SWEEP_CUE = 76;
    public static final byte DOWNDRAFT_CUE = 77;
    public static final byte PASS_CUE = 78;
    public static final byte SYZYGY_CUE = 79;
    public static final byte SETTLE_CUE = 80;
    /** Each cue's clip ({@code animation.gale_orrery.<clip>}), by cue id less {@link #GUST_WINDUP_CUE} (the lance: none). */
    private static final String[] CLIPS = {"gust_windup", "gust", "lightning_call", "release", "summon", null, "sweep",
            "downdraft", "pass", "syzygy", "settle"};
    /** The summon clip's length in ticks (24 beats of B08 at 150 bpm); a shorter reveal plays the gust's tell. */
    static final int SUMMON_TICKS = 192;
    /** Ticks from the release cue to the planets flying loose: the orbit's whip in the release clip (0.45 s). */
    static final int RELEASE_TICKS = 9;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.gale_orrery.idle");
    /** The storm's bolts flicking on and off in the glass (#2003), on a controller of its own. */
    private static final RawAnimation CRACKLE = RawAnimation.begin().thenLoop("animation.gale_orrery.crackle");
    static final int TELEGRAPH_TICKS = 20;
    static final int STRIKE_TELEGRAPH_TICKS = 30;
    /** What its lulls let through: blows land this much harder while it sags low ({@link OrreryCourse#settle}). */
    private static final float SETTLED = 1.25F;

    private int fadeTicks;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** Client: the tick each cue last arrived (by id less {@link #GUST_WINDUP_CUE}). */
    private final int[] cueTicks = IntStream.generate(() -> -1000).limit(CLIPS.length).toArray();
    /** Server: the vane lance (#2043). */
    private final OrreryLance lance = new OrreryLance(this);
    /** Server: its gusts, the shove, lee and the Hollow's aimed gust. */
    private final OrreryGusts gusts = new OrreryGusts(this);
    /** Server: its flight, its moves and their strings, its planets, its storm and its death. */
    private final OrreryCourse course = new OrreryCourse(this);
    private final OrreryBlows blows = new OrreryBlows(this);
    private final OrreryPass pass = new OrreryPass(this);
    private final OrreryStorm storm = new OrreryStorm(this);
    private final OrreryPlanets planets = new OrreryPlanets(this);
    private final OrrerySyzygy syzygy = new OrrerySyzygy(this);
    private final OrreryCombos combos = new OrreryCombos(this);
    private final OrreryDeath death = new OrreryDeath(this);
    /** Client: the vane on its spring toward {@link #VANE} and {@link #VANE_DIP} (#2043). */
    private final OrreryVane vaneSpring = new OrreryVane();
    private int lancedAt = -1000;

    // Parts (BossParts): Monster Expansion's part hitboxes on the model's bones (#1953, after the Regent's, #890),
    // specified and answered in OrreryBody.
    /** The weathervane: broken off, the Orrery has no lance and its gusts' tell is the wind alone. */
    static final String VANE_PART = "vane";
    /** The storm glass at its heart: once it shatters the storm runs loose ({@link LooseStormEntity}), striking on its own. */
    static final String GLASS = "glass";
    /** Every zone that is drawn gone once broken ({@code BossWear}): the glass, slabs, planets and ring segments. */
    public static final List<String> WORN = Stream.of(List.of(GLASS, VANE_PART), OrreryBody.SLABS, OrreryBody.PLANETS,
            OrreryRings.ALL).flatMap(List::stream).toList();
    /** Server: its body's breaks, the loose storm and the planets flying loose. */
    private final OrreryBody body = new OrreryBody(this);

    @Override
    protected BossParts.Spec partSpec() {
        return OrreryBody.SPEC;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (level() instanceof ServerLevel level) body.broken(level, zone, at);
    }

    /** A planet on its arm that runs onto a broken quarter of its track flies loose ({@link OrreryBody#derail}). */
    void derail(ServerLevel level) {
        body.derail(level);
    }

    /** Each gust's strength left, by the slabs still on its gale ring ({@link OrreryBody#gustShare}). */
    double gustShare() {
        return body.gustShare();
    }

    /** A save from before parts (or mid-fight) past the release has its planets loose, so their hitboxes don't return. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (phase() >= 2) body.planetsGone();
    }

    public GaleOrreryEntity(EntityType<? extends GaleOrreryEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10, 32.0);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VANE, -90.0F); // gustDir's first (1, 0, 0)
        builder.define(VANE_DIP, 0.0F);
    }

    /** Solo max health 5200: inside its act's boss window in docs/progression/balance/yardstick.md (Act 5, 5154-10308; Ian's Q1, 2026-12-16; was 2100), before party scaling. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 5200.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.FOLLOW_RANGE, 80.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8.0);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
        if (level().isClientSide) swingVane();
    }

    /** Client: the vane swings on its spring toward its bearing ({@link OrreryVane#swing}). */
    private void swingVane() {
        vaneSpring.swing(entityData.get(VANE), entityData.get(VANE_DIP), lanceLit(), gustTold(), tickCount, getId());
    }

    /** Client: the weathervane's world yaw, where the next gust will shove (or the last one did, or the lance aims). */
    public float vaneYaw(float partialTick) {
        return vaneSpring.yaw(partialTick);
    }

    /** Client: how far below level the vane's head dips, in degrees (it aims down a lance's line). */
    public float vaneDip(float partialTick) {
        return vaneSpring.dip(partialTick);
    }

    /** Client: the vane's arrowhead is lit, from locking on for a lance until the bolt flies. */
    public boolean lanceLit() {
        return tickCount - lancedAt <= OrreryLance.TELL && parts().wear(VANE_PART) < 3;
    }

    /** Server: the vane locks on along {@code dir} for a lance; every client lights its head. */
    void lockVane(Vec3 dir) {
        entityData.set(VANE, OrreryLance.yaw(dir));
        entityData.set(VANE_DIP, OrreryLance.dip(dir));
        level().broadcastEntityEvent(this, LANCE_CUE);
    }

    /** Server: the vane settles on the coming gust's bearing (world yaw, degrees) as its tell starts. */
    void pointVane(float yaw) {
        entityData.set(VANE, yaw);
    }

    /** Server: the lance has flown (or the vane is gone): it levels out. */
    void unlockVane() {
        entityData.set(VANE_DIP, 0.0F);
    }

    /** The vane lance, for tests. */
    OrreryLance lance() {
        return lance;
    }

    /** Client: ticks since cue {@code cue} last arrived, or a large number. */
    private int sinceCue(byte cue) {
        return tickCount - cueTicks[cue - GUST_WINDUP_CUE];
    }

    /** Client: the gale ring's lips glow from a gust's tell until it lands. */
    public boolean gustTold() {
        int told = sinceCue(GUST_WINDUP_CUE);
        return told < sinceCue(GUST_CUE) && told <= TELEGRAPH_TICKS + 5;
    }

    /** Client: the planets have left their arms (phase two, once the release clip has whipped them loose). */
    public boolean planetsLoose() {
        return phase() >= 2 && sinceCue(RELEASE_CUE) >= RELEASE_TICKS;
    }

    /**
     * Client: the big fork of lightning shows in the storm glass as a strike lands, as its great strike discharges, and
     * on the summon's beat 6. Between them the glass crackles with its own small bolts ({@link #crackle}).
     */
    public boolean flashing() {
        int strike = sinceCue(LIGHTNING_CUE) - STRIKE_TELEGRAPH_TICKS;
        int discharge = sinceCue(SYZYGY_CUE) - OrrerySyzygy.LANDS;
        int summon = sinceCue(SUMMON_CUE) - 48;
        return (strike >= -1 && strike <= 3) || (discharge >= -1 && discharge <= 4) || (summon >= 0 && summon <= 4);
    }

    /**
     * Client: how hard the storm crackles in its glass (#2003), 0 at full health to 1 near death. More of its bolts
     * strike ({@code GaleOrreryGeoModel}) and the crackle clip runs faster, up to twice its pace.
     */
    public float crackle() {
        return Mth.clamp(1.0F - getHealth() / getMaxHealth(), 0.0F, 1.0F);
    }

    /** Client: the summon is playing, so the clockwork waits for it (the idle holds off). */
    public boolean summoning() {
        return sinceCue(SUMMON_CUE) < SUMMON_TICKS;
    }

    /** Server: plays a move's clip on every client, and on its part hitboxes. */
    void cue(byte cue) {
        level().broadcastEntityEvent(this, cue);
        String clip = CLIPS[cue - GUST_WINDUP_CUE];
        if (clip != null) parts().play(clip);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == LANCE_CUE) {
            lancedAt = tickCount;
            return;
        }
        if (id >= GUST_WINDUP_CUE && id <= SETTLE_CUE) {
            triggerAnim("action", CLIPS[id - GUST_WINDUP_CUE]);
            cueTicks[id - GUST_WINDUP_CUE] = tickCount;
            if (id == GUST_CUE) vaneSpring.kick(25.0F); // the gust spins it round, and the spring brings it back
            return;
        }
        if (id == EntityEvent.DEATH) {
            triggerAnim("action", "death");
        }
        super.handleEntityEvent(id);
    }

    /** The reveal: the summon clip when the scene plays whole, the gust's tell when it is short. */
    @Override
    protected void onReveal(int ticks) {
        cue(ticks >= SUMMON_TICKS ? SUMMON_CUE : GUST_WINDUP_CUE);
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(SUMMON_CUE);
        return true;
    }

    @Override
    protected String musicTrack() {
        return "B08";
    }

    /** Its death ({@link OrreryDeath}, on its 5 s clip) plays out before it goes. */
    @Override
    protected int deathTicks() {
        return OrreryDeath.TICKS;
    }

    @Override
    protected void deathBeat(int deathTime) {
        if (level() instanceof ServerLevel level) death.beat(level, deathTime);
    }

    @Override
    protected void deathEnd(ServerLevel level) {
        death.end(level);
    }

    /**
     * The phases' beats: at half health its orbit winds back and whips the planets loose (the release, the planets'
     * hitboxes bare); Dissonant, the storm breaks open on it with a crack of lightning. Either cuts off what it was doing.
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        cutOff();
        if (to == 2) {
            playSound(SoundEvents.BEACON_ACTIVATE, 4.0F, 0.6F);
            cue(RELEASE_CUE);
            windup(RELEASE_TICKS, () -> body.spawnPlanets(level, getTarget()));
            reel(RELEASE_TICKS + 16);
            BossImpact.shake(level, position(), 32.0, 0.55F, 20);
        } else if (to == 3) {
            playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 5.0F, 0.6F);
            cue(LIGHTNING_CUE);
            OrreryStorm.flash(level, position()); // it strikes the Orrery itself: drawn only, harmless
            reel(24);
            BossImpact.shake(level, position(), 32.0, 0.6F, 24);
        }
    }

    /** Ends every string and move at once (a phase, its death): its course takes it from where it is. */
    private void cutOff() {
        combos.stop();
        stopMoves();
        syzygy.stop();
        planets.stop();
        storm.stop();
        course.reset();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(this, "move", 6,
                state -> summoning() ? PlayState.STOP : state.setAndContinue(IDLE)));
        // The glass crackles faster as the Orrery is hurt; once it shatters the storm, bolts and all, has run loose.
        controllers.add(new AnimationController<>(this, "crackle", 0, state -> {
            if (parts().wear(GLASS) >= 3) return PlayState.STOP;
            state.getController().setAnimationSpeed(1.0 + crackle());
            return state.setAndContinue(CRACKLE);
        }));
        // No transition: GeckoLib blends into a triggered clip over it before starting, which would put each gust and
        // strike behind its cue and the server's hit (docs/bosses/README.md, #1993).
        AnimationController<GaleOrreryEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        for (String clip : CLIPS) {
            if (clip != null) action.triggerableAnim(clip, RawAnimation.begin().thenPlay("animation.gale_orrery." + clip));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.gale_orrery.death"));
        controllers.add(BossFx.on(action)); // the gale's draw and burst: boss_drafts/gale_orrery.effects.json
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** The armillary reaches well past its hitbox (5.6 blocks across, the vane 6 up): draw it while any of it shows. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5, 3.5, 1.5);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();

        if (!Sky.thunderingAt(level, blockPosition())) {
            // The storm has passed: it climbs away on the last of the wind, to be called again in another storm.
            setDeltaMovement(getDeltaMovement().scale(0.9).add(0, 0.08, 0));
            if (++fadeTicks > 100) {
                level.sendParticles(FX.get("stormcloud"), getX(), getY(), getZ(), 60, 2, 1, 2, 0.05);
                level.getServer().getPlayerList().broadcastSystemMessage(
                        Component.translatable("exile_frontier.boss.gale_orrery.fled"), false);
                discard();
            }
            return;
        }
        fadeTicks = 0;
        if (tickCount % 40 == 0 && parts().broken(GLASS) && !body.stormLoose()) {
            body.letStormLoose(level, position().add(0.0, 2.25, 0.0)); // from the glass, after a reload
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            course.tick(null, true);
            return;
        }
        long now = level.getGameTime();

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            setPhase(2); // the release (phaseBeat)
        }
        if (phase() == 1 && tickCount % 2 == 0) {
            derail(level);
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && (Resonance.dissonant(level.getServer()) || com.cybersicilian.exile_frontier.boss.Recurrence.evolved(this))) {
            setPhase(3);
        }

        int period = gusts.period();
        boolean gustTold = gusts.told(period);

        // Its moves: strings of them (OrreryCombos), its great strike (OrrerySyzygy) and its planets' sweep, in the
        // gusts' quiet. A move that carries it (the pass, the downdraft's drop) moves it itself; otherwise its course
        // does, holding its ground while a move plants it.
        combos.tick();
        syzygy.tick(level);
        planets.tick(level);
        boolean carried = pass.fly(level) | blows.tick(level);
        if (!carried) course.tick(target, moving(now));
        if (!engaged(now) && !gustTold && !windingUp() && !revealing()
                && !(syzygy.due() && syzygy.start(level, target))) {
            combos.pressure(level, target);
        }

        gusts.tick(level, now, period); // the gust clock, then the vane lance

        if (phase() >= 3) {
            storm.called(level);
        }
        storm.tick(level);
        if (Resonance.hollow(level.getServer())) {
            gusts.punishStillness(level);
        }
    }

    // Its moves' hooks (OrreryCourse, OrreryBlows, OrreryPass, OrreryStorm, OrreryPlanets, OrrerySyzygy, OrreryCombos).

    OrreryCourse course() {
        return course;
    }

    OrrerySyzygy syzygy() {
        return syzygy;
    }

    OrreryBlows blows() {
        return blows;
    }

    OrreryPass pass() {
        return pass;
    }

    OrreryStorm storm() {
        return storm;
    }

    OrreryPlanets planets() {
        return planets;
    }

    /** A move is playing that plants or carries it: a sweep, a downdraft, a pass, a perihelion, its great strike. */
    boolean moving(long now) {
        return blows.busy(now) || pass.busy() || planets.busy() || syzygy.busy();
    }

    /** A move is playing, or a string runs between its links: no lance now. */
    boolean engaged(long now) {
        return moving(now) || combos.running();
    }

    /** Ends the sweep, downdraft or pass under way (the next link cuts its recovery short); a blow winding still lands. */
    void stopMoves() {
        blows.stop();
        pass.stop();
    }

    /** Turns it to face {@code at} at once, for a move aimed there; the yaw it now faces. */
    float turnTo(Vec3 at) {
        float yaw = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        return yaw;
    }

    /** Carries its body to {@code at} this tick (a move that flies it). */
    void carryTo(Vec3 at) {
        setDeltaMovement(Vec3.ZERO);
        setPos(at.x, at.y, at.z);
        hasImpulse = true;
    }

    /** Whether its blows can strike {@code e}: anyone alive but itself, its planets and those out of the game. */
    boolean canStrike(LivingEntity e) {
        return e != this && e.isAlive() && !(e instanceof OrreryPlanetEntity)
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    /** A move's blow struck {@code victim}: the string won't strike them again. */
    void drewBlood(LivingEntity victim) {
        combos.drewBlood(victim);
    }

    /** The players in the fight: near enough, and neither creative nor spectating. */
    List<Player> playersInReach() {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(24.0, 32.0, 24.0),
                p -> !p.isCreative() && !p.isSpectator());
    }

    /** Its gusts: the shove, bracing and lee, for tests. */
    OrreryGusts gusts() {
        return gusts;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_LIGHTNING)) {
            return false; // its own storm
        }
        if (!level().isClientSide && course.settling()) {
            amount *= SETTLED; // sagging in its lull, unshielded: the window to punish it
        } else if (phase() >= 2 && !level().isClientSide && planets.any()) {
            amount *= 0.2F;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        cutOff();
        super.die(source);
        if (level() instanceof ServerLevel server) {
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG); // and its Dissonant kill, for Updraft (#1019)
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.gale_orrery.defeated"), false);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Its passives: its row of docs/bosses/wreck-and-passives.md (#2717). */
    @Override
    protected List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return com.cybersicilian.exile_frontier.boss.passive.PassiveRows.galeOrrery(this);
    }
}
