package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BodyTurn;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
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
import org.joml.Quaternionf;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Splinter Matriarch, rung 2 (docs/bosses/03-splinter-matriarch.md): a long-legged crystal spider who strings six
 * glass lines across a heart hollow and hangs under them. Her verb is the player's: <b>unstring her</b>
 * ({@link MatriarchUnstring}): snap a peg and its strand falls, so the group chooses which lanes she keeps; snap the
 * one she rides and she is Dropped, on her back with her Splinter Core bared to the sky.
 *
 * <p>She arrives on a silk line from the sky and strings her web ({@link MatriarchWeb}), invulnerable for its 120 ticks,
 * then climbs to it. On the web she dwells 80 to 140 ticks, then crawls by the knot to another strand; from it she
 * throws shard volleys, plucks a strand to rain shards down its shadow, restrings a thinned web and drops on whoever
 * stands under her ({@link MatriarchAttacks}). Dropped, or with no strand
 * left, she takes to the walls and ceiling ({@link MatriarchWalls}: her body turned to the surface, her legs planted by
 * the client's IK); from wall, floor or web she pounces, spits venom, shoots web and lays egg sacs
 * ({@link MatriarchStrikes}).
 *
 * <p>Her body is monster parts ({@link MatriarchBody}): her Splinter Core is a weak spot, bared on her back when
 * Dropped, and a spire broken off is a shard fewer in every volley. She hangs upside down by the {@code hang} clip on
 * its own controller (her hitboxes follow it on the server). Her death sets {@code boss/splinter_matriarch}.
 *
 * <p>At half health she {@link MatriarchShatter shatters} into two dozen splinters, each broken a little of her
 * health; in phase two she moves only by shattering ({@link MatriarchSwarm}: shatter-runs, volley II, converge).
 * In Dissonant, at a quarter health, comes phase three ({@link MatriarchDiscord}): two strands more, the harp run, the
 * reform burst and the brood trail.
 * The third Discord Heart broken since she last fell calls her to its hollow
 * ({@link com.cybersicilian.exile_frontier.dissonance.HeartCall}, #3004); until the hollows themselves land (#3003) she
 * also comes by her egg or {@code /summon}. She strings her web wherever she stands: pegs go into whatever walls rays
 * from her find, and onto crystal posts where none are near.
 */
public class SplinterMatriarchEntity extends PartedBoss implements GeoEntity, BodyTurn {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    public static final String FLAG = "boss/splinter_matriarch";
    /** Her entity hangs this far under the point she grips (the hang clip lifts her feet up to it). */
    static final double HANG = 3.0;
    /** Ticks she stays on the floor after a drop-bite (the melee window), and after rolling over from Dropped. */
    static final int FLOOR_AFTER_BITE = 60, FLOOR_AFTER_DROP = 20;
    /** On the floor with no web, she won't chase anyone farther than this from her hollow's centre. */
    private static final double LEASH = 18.0;

    /** Where she is: arriving, riding, dropping, on the floor, Dropped, climbing, on a wall, pouncing; shattering, a stream. */
    enum Mode { ARRIVE, RIDE, DROP, FLOOR, DROPPED, CLIMB, WALL, LEAP, SHATTER, STREAM }

    /** What the clients play, each by an entity event: a clip of the same name on her "action" controller. */
    enum Act {
        ARRIVE("arrive"), VOLLEY("volley"), DROP_BITE("drop_bite"), BITE("bite"), DROPPED("dropped"), LAY("lay"),
        POUNCE("pounce"), LAND("land"), SPIT("spit"), WEB_SHOT("web_shot"), SHATTER("shatter"), REFORM("reform"),
        BURST("burst"), PLUCK("pluck"), RESTRING("restring"), STAGGER("stagger");

        final String clip;

        Act(String clip) {
            this.clip = clip;
        }

        byte event() {
            return (byte) (70 + ordinal());
        }
    }

    /** Her pose for the model: bit 1 hanging, bit 2 moving, bits 3 to 5 the surface she clings to (0 none). */
    static final EntityDataAccessor<Byte> POSE_BITS = SynchedEntityData.defineId(SplinterMatriarchEntity.class,
            EntityDataSerializers.BYTE);
    /** Her hollow's floor centre ({@link MatriarchHollow}), synced so a client digs there as slowly as the server lets it. */
    static final EntityDataAccessor<BlockPos> HOLLOW = SynchedEntityData.defineId(SplinterMatriarchEntity.class,
            EntityDataSerializers.BLOCK_POS);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private final MatriarchWeb web = new MatriarchWeb();
    private final MatriarchAttacks attacks = new MatriarchAttacks(this);
    private final MatriarchRider rider = new MatriarchRider(this, web);
    private final MatriarchWalls walls = new MatriarchWalls(this);
    private final MatriarchStrikes strikes = new MatriarchStrikes(this, walls);
    private final MatriarchUnstring unstring = new MatriarchUnstring(this, web, rider);
    private final MatriarchShatter shatter = new MatriarchShatter(this, web);
    private final MatriarchSwarm swarm = new MatriarchSwarm(this, web, attacks);
    private final MatriarchHollow hollow = new MatriarchHollow(this);
    private final MatriarchDiscord discord = new MatriarchDiscord(this, web);
    private Mode mode = Mode.ARRIVE;
    private boolean started;
    /** Ticks in the current mode; for the arrival, ticks since its clip began (-1 before the reveal starts it). */
    private int timer = -1;
    private int floorFor;
    /** Her tick count until which a blow of her own winds up: its clip is its tell, so nothing plays over it. */
    private int blowUntil;
    /** Server: whether her hitboxes are playing the hang. Client: when her last volley's tell began. */
    private boolean hangOn;
    int volleyAt = -100;
    /** Her spires' glow at rest; a volley's tell brings it to full. */
    public static final float SPIRES_IDLE = 0.55F;

    public SplinterMatriarchEntity(EntityType<? extends SplinterMatriarchEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_12, 16.0);
    }

    /** Rung 2: a little over the Tolling Ring's 1000, at the low end of Act 2's boss window in docs/progression/balance/yardstick.md (solo, 3-6 minutes at 40% uptime; Ian, 2026-12-06). */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1150.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 6.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return MatriarchBody.PARTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POSE_BITS, (byte) 0);
        builder.define(HOLLOW, BlockPos.ZERO);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected @Nullable String musicTrack() {
        return "B03";
    }

    // ---- what the model reads ----

    /** Whether she hangs upside down under her web. */
    public boolean hanging() {
        return (entityData.get(POSE_BITS) & 1) != 0;
    }

    /** Client: her spires' glow, rising through a volley's tell to full as the shards leave. */
    public float spireGlow(float partial) {
        float t = (tickCount + partial - volleyAt) / MatriarchAttacks.VOLLEY_TELL;
        return t < 0 || t > 1.25F ? SPIRES_IDLE : SPIRES_IDLE + (1.0F - SPIRES_IDLE) * Math.min(1.0F, t);
    }

    /** Whether she is crawling, climbing or walking, for the walk clip. */
    public boolean moving() {
        return (entityData.get(POSE_BITS) & 2) != 0;
    }

    /** The surface she clings to: UP standing (or hanging under her web), a side on a wall, DOWN on a ceiling. */
    public Direction surface() {
        return walls.surface();
    }

    @Override
    public Quaternionf bodyTurn(float partial) {
        return walls.turn(partial);
    }

    @Override
    public Vec3 bodyFooting(float partial) {
        return walls.footing(partial);
    }

    void pose(boolean hang, boolean move) {
        entityData.set(POSE_BITS, (byte) (entityData.get(POSE_BITS) & ~3 | (hang ? 1 : 0) | (move ? 2 : 0)));
        // Her hitboxes hang with her: the hang clip is one held pose, so playing it afresh now and then costs nothing
        // and catches a rig built after she took hold.
        if (hang && (!hangOn || tickCount % 20 == 0)) parts().hold("hang");
        if (!hang && hangOn) parts().stop("hang");
        hangOn = hang;
    }

    // ---- what her attacks and pegs ask ----

    MatriarchHollow hollow() {
        return hollow;
    }

    /** Her hollow's floor centre, or null before her web is laid out. */
    @Nullable BlockPos hollowCentre() {
        BlockPos c = entityData.get(HOLLOW);
        return c.equals(BlockPos.ZERO) ? null : c;
    }

    /** Her hollow is round {@code centre}: its rules and Hollow's seal stand there. */
    private void settle(Vec3 centre) {
        entityData.set(HOLLOW, BlockPos.containing(centre));
        seal.anchorAt(centre);
    }

    MatriarchWeb web() {
        return web;
    }

    Mode mode() {
        return mode;
    }

    boolean crawling() {
        return rider.crawling();
    }

    /** On the floor and free to fight there (the melee window after a drop is over). */
    boolean floorReady() {
        return mode == Mode.FLOOR && floorFor <= 0;
    }

    /** The point she grips: her strand while she hangs. */
    Vec3 grip() {
        return position().add(0, HANG, 0);
    }

    void setGrip(Vec3 p) {
        setPos(p.x, p.y - HANG, p.z);
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        blowUntil = Math.max(blowUntil, tickCount + ticks);
        windup(ticks, mark, land);
    }

    /** Plays one of her clips everywhere: on every client by its event, and on her hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event());
        parts().play(act.clip);
    }

    /** She lets go of her web and walls, into {@code next}: a drop-bite's fall, her shatter, a stream. */
    void loose(Mode next) {
        walls.letGo();
        rider.off();
        enter(next);
    }

    /** Into {@code next}: from her walls, or in and out of a pounce. */
    void enter(Mode next) {
        mode = next;
        timer = 0;
    }

    /** She stays on the floor {@code ticks} (a melee window) before she climbs or scrambles off it. */
    void stayDown(int ticks) {
        floorFor = ticks;
    }

    MatriarchStrikes strikes() {
        return strikes;
    }

    MatriarchSwarm swarm() {
        return swarm;
    }

    MatriarchShatter shatter() {
        return shatter;
    }

    MatriarchUnstring unstring() {
        return unstring;
    }

    int strandHeld() {
        return rider.strand();
    }

    void splinterLost() {
        shatter.lost();
    }

    /** Whole again: hanging on strand {@code i} at {@code s} while it stands, else standing where she is. */
    void reform(int i, double s) {
        setInvisible(false);
        if (web.whole(i)) {
            rider.mount(i, s);
            enter(Mode.RIDE);
            return;
        }
        enter(Mode.FLOOR);
        pose(false, false);
    }

    // ---- her life ----

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (!started) {
            started = true;
            web.layOut(level, position(), random);
            settle(position());
            reveal();
        }
        hollow.tick(level);
        if (isRemoved()) return; // she left
        if (mode == Mode.ARRIVE && timer >= 0) arrive(level); // runs through the reveal's hold, as her clip does
    }

    /** The reveal: she comes down her silk line and strings her web, on her arrival clip's beat. */
    @Override
    protected void onReveal(int ticks) {
        timer = 0;
        act(Act.ARRIVE);
    }

    private void arrive(ServerLevel level) {
        if (web.stringOnBeat(level, ++timer, this, FX.get("glint"))) climb(level, position().add(0, MatriarchWeb.KNOT_HEIGHT, 0));
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || mode == Mode.ARRIVE;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || ((mode == Mode.ARRIVE || mode == Mode.SHATTER || mode == Mode.STREAM)
                && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        timer++;
        if (shatter.due()) { // half her health gone: she shatters, and phase two begins
            setPhase(2);
            loose(Mode.SHATTER);
            shatter.begin(level);
        }
        if (discord.due(level)) { // Dissonant, a quarter of her health left: she screams and strings two lines more
            setPhase(3);
            discord.begin(level);
        }
        switch (mode) {
            case RIDE -> ride(level);
            case DROP -> attacks.fall();
            case FLOOR -> floor(level);
            case DROPPED -> dropped();
            case CLIMB -> climbing(level);
            case WALL -> wall(level);
            case LEAP -> {
                Mode next = strikes.leaping(level);
                if (next != mode) enter(next);
            }
            case SHATTER -> {
                onWeb(true);
                int i = shatter.strand();
                if (shatter.tick(level)) reform(i, web.whole(i) ? web.strand(i).lowLength() : 0.0);
            }
            case STREAM -> {
                onWeb(true);
                swarm.tick(level);
            }
            default -> { }
        }
        attacks.tick(level);
        attacks.strands().tick(level); // a harp run plays on whatever she does meanwhile
        unstring.tick(level);
    }

    /** On the web: no weight on the ground, no walls in her way; off it, an ordinary body. */
    void onWeb(boolean on) {
        noPhysics = on;
        setNoGravity(on);
        if (on) setDeltaMovement(Vec3.ZERO);
    }

    private void ride(ServerLevel level) {
        onWeb(true);
        if (MatriarchBody.gripless(this)) unstring.gripLost(level); // four legs gone: she can't hold the strand
        else if (!rider.ride()) unstring.strandGone(level);
    }

    private void floor(ServerLevel level) {
        onWeb(false);
        if (floorFor > 0) {
            floorFor--;
            pose(false, false);
            return;
        }
        if (MatriarchBody.gripless(this)) {
            // four legs gone: no strand or wall holds her, so she fights from the floor till the shatter regrows them
        } else if (web.anyWhole()) {
            if (!windingUp() && phase() < 2) { // in phase two she goes back up only by shattering
                climb(level, position());
                return;
            }
        } else if (!windingUp() && walls.scramble()) { // no strand left: she lives on the walls and ceiling
            enter(Mode.WALL);
            return;
        }
        LivingEntity target = getTarget();
        Vec3 centre = web.centre();
        boolean chase = target != null && !windingUp()
                && (centre == null || target.position().distanceTo(centre) < LEASH);
        if (chase && distanceTo(target) > 2.5) {
            getNavigation().moveTo(target, 1.0);
        } else {
            getNavigation().stop();
        }
        pose(false, getNavigation().isInProgress());
    }

    private void dropped() {
        onWeb(false);
        pose(false, false);
        if (timer >= MatriarchUnstring.DROPPED_TICKS) {
            mode = !MatriarchBody.gripless(this) && walls.scramble() ? Mode.WALL : Mode.FLOOR; // rolls over, scrambles for a wall
            timer = 0;
            floorFor = FLOOR_AFTER_DROP;
        }
    }

    /** Sets out up a silk line to the strand nearest {@code from}; with none standing she stays on the floor. */
    void climb(ServerLevel level, Vec3 from) {
        mode = rider.climbFrom(level, from) ? Mode.CLIMB : Mode.FLOOR;
        timer = 0;
    }

    private void climbing(ServerLevel level) {
        if (MatriarchBody.gripless(this)) {
            unstring.gripLost(level);
            return;
        }
        onWeb(true);
        Mode next = rider.climb(level);
        if (next != mode) {
            mode = next;
            timer = 0;
            if (next == Mode.FLOOR) onWeb(false);
        }
    }

    /** On a wall or ceiling, or making for one; back up to her web from it, or down to the floor. */
    private void wall(ServerLevel level) {
        if (MatriarchBody.gripless(this)) {
            walls.letGo();
            unstring.gripLost(level);
            return;
        }
        Mode next = walls.tick(level, windingUp());
        if (next == Mode.CLIMB) climb(level, position());
        else if (next != mode) enter(next);
    }

    // ---- unstringing her ----

    /** Her finisher only with a strand standing to snap (its way out), and never arriving, falling or Dropped. */
    @Override
    protected boolean canFinish() {
        return web.anyWhole() && (mode == Mode.RIDE || mode == Mode.FLOOR || mode == Mode.WALL);
    }

    /** A peg of strand {@code i} snapped (its peg calls this). */
    void strandSnapped(int i) {
        if (level() instanceof ServerLevel level) unstring.strandSnapped(level, i);
    }

    /** Bared on her back until she rolls over, she takes half again from every blow. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel server && hollow.clinks(server, source, getBoundingBox().getCenter())) return false;
        if (mode == Mode.DROPPED && timer < MatriarchUnstring.ROLL_AT && !level().isClientSide && source.getEntity() != null) {
            amount *= MatriarchUnstring.DROPPED_HURT;
        }
        if (swarm.exposed() && !level().isClientSide) amount *= MatriarchSwarm.EXPOSED_HURT; // just reformed
        boolean hit = super.hurt(source, amount);
        if (hit && !unstring.locked() && walls.gripBroken(amount) && level() instanceof ServerLevel level) {
            walls.letGo(); // 8% of her health in three seconds on a wall: her grip breaks, as a strand snapped under her
            unstring.strandGone(level);
        }
        return hit;
    }

    /** Her own venom and web don't touch her. */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect);
    }

    /** On a wall her yaw is her heading on its plane: head and body keep to it (vanilla would turn them by the world). */
    @Override
    protected float tickHeadTurn(float yRot, float animStep) {
        if (surface() == Direction.UP) return super.tickHeadTurn(yRot, animStep);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        return animStep;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        MatriarchBody.broken(level, zone, at);
        // A limb snapped off staggers her (she reels, Limbs): shown, unless a blow of hers is winding, whose clip is its tell.
        boolean standing = mode == Mode.RIDE || mode == Mode.FLOOR || mode == Mode.WALL;
        if (standing && tickCount >= blowUntil && MatriarchBody.LIMBS.loss(zone) != null) act(Act.STAGGER);
    }

    // ---- alone in her hollow (MatriarchHollow) ----

    /** Nobody came: she climbs to the knot, heals to full and restrings every peg, and the fight starts over. */
    void rest(ServerLevel level) {
        Vec3 centre = web.centre();
        if (centre == null) return;
        walls.letGo();
        shatter.clear();
        swarm.clear();
        attacks.strands().clear();
        rider.off();
        director.clear();
        setInvisible(false);
        setTarget(null);
        setPhase(1);
        MatriarchBody.LIMBS.regrow(this, parts());
        setHealth(getMaxHealth());
        web.restringAll(level, this, random);
        level.playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.TRIPWIRE_ATTACH,
                net.minecraft.sounds.SoundSource.HOSTILE, 3.0F, 0.6F);
        climb(level, centre.add(0, MatriarchWeb.KNOT_HEIGHT, 0));
    }

    /** Alone too long: she goes, her web with her, and one more heart broken calls her back. */
    void leave(ServerLevel level) {
        Vec3 at = getBoundingBox().getCenter();
        level.sendParticles(FX.get("silk"), at.x, at.y, at.z, 24, 0.8, 1.2, 0.8, 0.05);
        level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.TRIPWIRE_DETACH,
                net.minecraft.sounds.SoundSource.HOSTILE, 3.0F, 0.6F);
        com.cybersicilian.exile_frontier.dissonance.HeartCall.left(level.getServer());
        discard();
    }

    // ---- death and the rest ----

    @Override
    public void die(DamageSource source) {
        super.die(source);
        walls.letGo();
        shatter.clear();
        swarm.clear();
        attacks.strands().clear();
        pose(false, false);
        onWeb(false);
        if (level() instanceof ServerLevel server) {
            web.clear(server);
            hollow.end(server);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            com.cybersicilian.exile_frontier.dissonance.HeartCall.fell(server.getServer()); // the hearts count again
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.splinter_matriarch.defeated"), false);
        }
    }

    /** Her death clip (3 s: her legs curl, her spires snap off one by one) plays out first. */
    @Override
    protected int deathTicks() {
        return 60;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            web.clear(server);
            hollow.end(server);
            shatter.clear();
            swarm.clear();
        }
        super.remove(reason);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!MatriarchBody.play(this, id)) super.handleEntityEvent(id);
    }

    /** Her omen (#3130): the copy an omen draws comes down its silk line and strings its web, as she does. */
    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.ARRIVE.event());
        return true;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    /** Her legs reach 2.6 blocks out, and hanging she reaches 3 blocks over her box: draw her while any of it shows. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.8, 3.6, 2.8);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Web", web.save());
        tag.putString("Mode", mode.name());
        tag.putInt("Timer", timer);
        rider.save(tag);
        unstring.save(tag);
        tag.putInt("FloorFor", floorFor);
        hollow.save(tag);
    }

    /** Loaded mid-arrival, she skips the rest of it: the strands strung so far stand, and she climbs to them. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        started = true;
        setInvisible(false); // loaded mid-shatter or mid-run, she stands up whole (her pieces are never saved)
        web.load(tag.getCompound("Web"));
        try {
            mode = Mode.valueOf(tag.getString("Mode"));
        } catch (IllegalArgumentException e) {
            mode = Mode.FLOOR;
        }
        if (mode != Mode.RIDE && mode != Mode.DROPPED) mode = Mode.FLOOR; // she takes up her web or walls from the floor
        timer = tag.getInt("Timer");
        unstring.load(tag);
        floorFor = tag.getInt("FloorFor");
        rider.load(tag, mode == Mode.RIDE);
        hollow.load(tag);
        if (web.centre() != null) settle(web.centre());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        MatriarchBody.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** Its passives: its row of docs/bosses/wreck-and-passives.md (#2717). */
    /** Whether {@code pos} is within two blocks of either end of a strand (a peg) or of the knot: no cluster there. */
    private boolean byAPeg(net.minecraft.core.BlockPos pos) {
        Vec3 at = Vec3.atCenterOf(pos);
        for (int i = 0; i < web.size(); i++) {
            MatriarchWeb.Strand s = web.strand(i);
            if (s != null && (at.distanceToSqr(s.low) < 4.0 || at.distanceToSqr(s.high) < 4.0 || at.distanceToSqr(s.knot) < 4.0)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected java.util.List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return com.cybersicilian.exile_frontier.boss.passive.PassiveRows.splinterMatriarch(this, this::byAPeg);
    }
}
