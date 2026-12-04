package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BodyTurn;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * glass lines across a heart hollow and hangs under them. Her verb is the player's: <b>unstring her</b>. Each strand
 * hangs between two {@link StrandPegEntity pegs}; snap a peg and its strand falls, so the group chooses which lanes she
 * keeps, and snap the one she is riding and she is <b>Dropped</b>: she falls on her back, takes 5% of her health, and
 * for most of the next 80 ticks takes half again from every blow, her Splinter Core bared to the sky. She can't be
 * dropped again for 300 ticks; a strand cut under her meanwhile, she clings and crawls on to another.
 *
 * <p>She arrives on a silk line from the sky and strings her web ({@link MatriarchWeb}), invulnerable for its 120 ticks,
 * then climbs to it. On the web she dwells 80 to 140 ticks, then crawls by the knot to another strand; from it she
 * throws shard volleys and drops on whoever stands under her ({@link MatriarchAttacks}). Dropped, or with no strand
 * left, she takes to the walls and ceiling ({@link MatriarchWalls}: her body turned to the surface, her legs planted by
 * the client's IK); from wall, floor or web she pounces, spits venom, shoots web and lays egg sacs
 * ({@link MatriarchStrikes}).
 *
 * <p>Her body is monster parts ({@link MatriarchBody}): her Splinter Core is a weak spot, bared on her back when
 * Dropped, and a spire broken off is a shard fewer in every volley. She hangs upside down by the {@code hang} clip on
 * its own controller (her hitboxes follow it on the server). Her death sets {@code boss/splinter_matriarch}.
 *
 * <p>Built so far: phase one (slice 1) and her walls, pounce, venom, web and brood. Until the Dissonance's heart
 * hollows (#13) she is called by her egg or {@code /summon}, and strings her web wherever she stands: pegs go into
 * whatever walls rays from her find, and onto crystal posts where none are near.
 */
public class SplinterMatriarchEntity extends PartedBoss implements GeoEntity, BodyTurn {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    public static final String FLAG = "boss/splinter_matriarch";
    /** Her entity hangs this far under the point she grips (the hang clip lifts her feet up to it). */
    static final double HANG = 3.0;
    /** The arrival clip's length, and when it strings each line (3.8 s, then every 0.35 s). */
    private static final int ARRIVE_TICKS = 120, STRING_AT = 76, STRING_EVERY = 7;
    /** Dropped: how long she lies, when she rolls back over (no longer bared), and what it costs her. */
    private static final int DROPPED_TICKS = 80, ROLL_AT = 63, DROP_LOCK = 300;
    private static final float DROPPED_HURT = 1.5F, DROP_COST = 0.05F;
    /** Ticks she stays on the floor after a drop-bite (the melee window), and after rolling over from Dropped. */
    static final int FLOOR_AFTER_BITE = 60, FLOOR_AFTER_DROP = 20;
    /** On the floor with no web, she won't chase anyone farther than this from her hollow's centre. */
    private static final double LEASH = 18.0;

    /** Where she is: arriving, riding her web, dropping on a bite, on the floor, Dropped, climbing up, on a wall, pouncing. */
    enum Mode { ARRIVE, RIDE, DROP, FLOOR, DROPPED, CLIMB, WALL, LEAP }

    /** What the clients play, each by an entity event: a clip of the same name on her "action" controller. */
    enum Act {
        ARRIVE("arrive"), VOLLEY("volley"), DROP_BITE("drop_bite"), BITE("bite"), DROPPED("dropped"), LAY("lay"),
        POUNCE("pounce"), LAND("land"), SPIT("spit"), WEB_SHOT("web_shot");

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

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private final MatriarchWeb web = new MatriarchWeb();
    private final MatriarchAttacks attacks = new MatriarchAttacks(this);
    private final MatriarchRider rider = new MatriarchRider(this, web);
    private final MatriarchWalls walls = new MatriarchWalls(this);
    private final MatriarchStrikes strikes = new MatriarchStrikes(this, walls);
    private Mode mode = Mode.ARRIVE;
    private boolean started;
    /** Ticks in the current mode; for the arrival, ticks since its clip began (-1 before the reveal starts it). */
    private int timer = -1;
    private int dropLock;
    private int floorFor;
    private Vec3 dropFrom = Vec3.ZERO, dropTo = Vec3.ZERO;
    /** Server: whether her hitboxes are playing the hang. Client: when her last volley's tell began. */
    private boolean hangOn;
    int volleyAt = -100;
    /** Her spires' glow at rest; a volley's tell brings it to full. */
    public static final float SPIRES_IDLE = 0.55F;

    public SplinterMatriarchEntity(EntityType<? extends SplinterMatriarchEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_12, 16.0);
    }

    /** Rung 2: a little over the Tolling Ring's 320, before party and level scaling. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 360.0)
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
        windup(ticks, mark, land);
    }

    /** Plays one of her clips everywhere: on every client by its event, and on her hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event());
        parts().play(act.clip);
    }

    /** The drop-bite lets go: she falls from her strand onto {@code ring}. */
    void letGo(Vec3 ring) {
        mode = Mode.DROP;
        timer = 0;
        dropFrom = position();
        dropTo = ring;
        rider.off();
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

    // ---- her life ----

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (!started) {
            started = true;
            web.layOut(level, position(), random);
            reveal();
        }
        if (mode == Mode.ARRIVE && timer >= 0) arrive(level); // runs through the reveal's hold, as her clip does
    }

    /** The reveal: she comes down her silk line and strings her web, on her arrival clip's beat. */
    @Override
    protected void onReveal(int ticks) {
        timer = 0;
        act(Act.ARRIVE);
    }

    private void arrive(ServerLevel level) {
        timer++;
        int i = (timer - STRING_AT) / STRING_EVERY;
        if (timer >= STRING_AT && (timer - STRING_AT) % STRING_EVERY == 0 && web.string(level, i, this)) {
            MatriarchWeb.Strand s = web.strand(i);
            level.playSound(null, s.low.x, s.low.y, s.low.z, SoundEvents.TRIPWIRE_ATTACH, SoundSource.HOSTILE, 3.0F, 0.7F);
            MatriarchRider.dust(level, s, FX.get("glint"), 1);
        }
        if (timer >= ARRIVE_TICKS) climb(level, position().add(0, MatriarchWeb.KNOT_HEIGHT, 0));
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || mode == Mode.ARRIVE;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source)
                || (mode == Mode.ARRIVE && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (dropLock > 0) dropLock--;
        timer++;
        switch (mode) {
            case RIDE -> ride(level);
            case DROP -> drop();
            case FLOOR -> floor(level);
            case DROPPED -> dropped();
            case CLIMB -> climbing(level);
            case WALL -> wall(level);
            case LEAP -> {
                Mode next = strikes.leaping(level);
                if (next != mode) enter(next);
            }
            default -> { }
        }
        attacks.tick(level);
        if (tickCount % 40 == 0) checkPegs(level);
    }

    /** On the web: no weight on the ground, no walls in her way; off it, an ordinary body. */
    private void onWeb(boolean on) {
        noPhysics = on;
        setNoGravity(on);
        if (on) setDeltaMovement(Vec3.ZERO);
    }

    private void ride(ServerLevel level) {
        onWeb(true);
        if (!rider.ride()) strandGone(level);
    }

    private void drop() {
        onWeb(true);
        pose(false, false);
        double t = Math.min(1.0, (double) timer / MatriarchAttacks.DROP_FALL);
        Vec3 at = dropFrom.lerp(dropTo, t * t);
        setPos(at.x, at.y, at.z);
        if (timer >= MatriarchAttacks.DROP_FALL) {
            mode = Mode.FLOOR;
            timer = 0;
            floorFor = FLOOR_AFTER_BITE;
            onWeb(false);
        }
    }

    private void floor(ServerLevel level) {
        onWeb(false);
        if (floorFor > 0) {
            floorFor--;
            pose(false, false);
            return;
        }
        if (web.anyWhole() && !windingUp()) {
            climb(level, position());
            return;
        }
        if (!windingUp() && walls.scramble()) { // no strand left: she lives on the walls and ceiling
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
        if (timer >= DROPPED_TICKS) {
            mode = walls.scramble() ? Mode.WALL : Mode.FLOOR; // she rolls over and scrambles for a wall
            timer = 0;
            floorFor = FLOOR_AFTER_DROP;
        }
    }

    /** Sets out up a silk line to the strand nearest {@code from}; with none standing she stays on the floor. */
    private void climb(ServerLevel level, Vec3 from) {
        mode = rider.climbFrom(level, from) ? Mode.CLIMB : Mode.FLOOR;
        timer = 0;
    }

    private void climbing(ServerLevel level) {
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

    /** A peg of strand {@code i} snapped: the strand falls, and her with it if she is on it. */
    void strandSnapped(int i) {
        if (!(level() instanceof ServerLevel level) || !web.snap(level, i)) return;
        MatriarchRider.dust(level, web.strand(i), FX.get("shard"), 3);
        finisher().free(); // Spun Up lets go when any strand of hers snaps (docs/bosses/finishers.md)
        boolean onIt = rider.strand() == i;
        if (mode == Mode.CLIMB && onIt) {
            climb(level, position());
        } else if (mode == Mode.RIDE && onIt) {
            strandGone(level);
        } else if (mode == Mode.RIDE) {
            rider.cut(i); // a strand ahead of her on her crawl: she stops short of it and thinks again
        }
    }

    /**
     * Her strand is gone from under her. Within {@link #DROP_LOCK} of her last drop she clings, and crawls by the knot to
     * another; otherwise (or with nothing to cling to) she is Dropped.
     */
    private void strandGone(ServerLevel level) {
        if (dropLock > 0 && rider.cling()) return;
        rider.off();
        boolean fair = dropLock <= 0;
        if (fair) hurt(damageSources().fall(), getMaxHealth() * DROP_COST);
        mode = fair ? Mode.DROPPED : Mode.FLOOR;
        timer = 0;
        floorFor = FLOOR_AFTER_DROP;
        dropLock = DROP_LOCK;
        onWeb(false);
        pose(false, false);
        if (fair) {
            act(Act.DROPPED);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 3.0F, 1.3F);
        }
    }

    /** Bared on her back until she rolls over, she takes half again from every blow. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (mode == Mode.DROPPED && timer < ROLL_AT && !level().isClientSide && source.getEntity() != null) {
            amount *= DROPPED_HURT;
        }
        boolean hit = super.hurt(source, amount);
        if (hit && dropLock <= 0 && walls.gripBroken(amount) && level() instanceof ServerLevel level) {
            walls.letGo(); // 8% of her health in three seconds on a wall: her grip breaks, as a strand snapped under her
            strandGone(level);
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
        if (level() instanceof ServerLevel level) MatriarchBody.broken(level, zone, at);
    }

    /** A peg gone without snapping (killed, its chunk lost): its strand is down. */
    private void checkPegs(ServerLevel level) {
        for (int i = 0; i < web.size(); i++) {
            MatriarchWeb.Strand s = web.strand(i);
            if (s.whole && (MatriarchRider.missing(level, s.lowPeg, s.low) || MatriarchRider.missing(level, s.highPeg, s.high))) {
                strandSnapped(i);
            }
        }
    }

    // ---- death and the rest ----

    @Override
    public void die(DamageSource source) {
        super.die(source);
        walls.letGo();
        pose(false, false);
        onWeb(false);
        if (level() instanceof ServerLevel server) {
            web.clear(server);
            FoundryData.get(server.getServer()).setFlag(FLAG);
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
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) web.clear(server);
        super.remove(reason);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!MatriarchBody.play(this, id)) super.handleEntityEvent(id);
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
        tag.putInt("DropLock", dropLock);
        tag.putInt("FloorFor", floorFor);
    }

    /** Loaded mid-arrival, she skips the rest of it: the strands strung so far stand, and she climbs to them. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        started = true;
        web.load(tag.getCompound("Web"));
        try {
            mode = Mode.valueOf(tag.getString("Mode"));
        } catch (IllegalArgumentException e) {
            mode = Mode.FLOOR;
        }
        if (mode != Mode.RIDE && mode != Mode.DROPPED) mode = Mode.FLOOR; // she takes up her web or walls from the floor
        timer = tag.getInt("Timer");
        dropLock = tag.getInt("DropLock");
        floorFor = tag.getInt("FloorFor");
        rider.load(tag, mode == Mode.RIDE);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        MatriarchBody.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
