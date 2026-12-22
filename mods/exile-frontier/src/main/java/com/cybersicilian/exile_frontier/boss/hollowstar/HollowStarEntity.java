package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Act;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Force;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Hollow Star, Starving Sun (docs/bosses/20-hollow-star.md): a 24-block cube of Nullium in the Dark Realm with a
 * face for each of the four forces, holding every star it ever drew back. Its verb is the group's: <b>carry the stars
 * home</b>, knocking them loose and running them back to the Homeward Ring against its Draw.
 *
 * <p>Slice 1 (this class): the body, its parts ({@link HollowStarRig#PARTS}: four plates and an emblem on each face,
 * the heart), its synced turn (which face is awake, when the turn began), its three phases by the hoard's share (the
 * Cracking at 24 of 40, the Opening at 12) with their beats, its quarter turns every {@link #TURN_EVERY} ticks, its
 * reveal and omen, its death and flag, and its finisher (Drawn In, {@link HollowStarFinisher}).
 *
 * <p>Slice 2 (#3102): the hoard as stars ({@link HollowHoard}, {@link HoardStarEntity}; its health stands for the stars
 * not yet home, so the bar, its phases and its death follow deliveries), the Draw and the shell ({@link HollowDraw}),
 * its blows under hit grace ({@link HollowStrikes}), the casts and the Lance ({@link HollowForces},
 * {@link HollowCasts}), the advance, the Opened Star's petals and its phase 3 ({@link HollowHeart}), the Underdraw
 * and the reseal. The Landing lies {@link #LANDING} blocks out from its centre along {@link #toLanding}.
 *
 * <p>The rest (#3200): its hitboxes turn with the shell and only the awake face's take a blow ({@link #takes}); its
 * faces come in the order the keys were taken ({@link #forceAt}, {@link HollowKeys}); its ground ({@link DarkRealmArena})
 * and the fight's start off the Landing; phase 3's dark, the stars home and the Sky Fills ({@link HollowDark}); the
 * Hollow motes ({@link HollowMoteEntity.Swarm}); Dissonant's Starless (phase 4, the hoard at a tenth).
 */
public class HollowStarEntity extends PartedBoss implements GeoEntity, com.cybersicilian.exile_frontier.boss.parts.WalkableBody {
    public static final String FLAG = "boss/hollow_star";
    /** Hoard shares where its phases begin: the Cracking (24 of 40) and the Opening (12 of 40). */
    static final float CRACKING = 24.0F / 40.0F, OPENING = 12.0F / 40.0F;
    /** Dissonant's phase 4, Starless: the hoard at a tenth. */
    static final float STARLESS = 0.10F;
    /** It never turns as a mob does: it faces the Landing (north), and only its shell turns. */
    static final float YAW = 180.0F;
    /** Ticks between quarter turns in phase 1 and phase 2. */
    static final int TURN_EVERY = 900, TURN_EVERY_P2 = 600;
    /** Hollow's seal: the arena box's reach from its middle, halfway between the Star and the Landing. */
    static final double SEAL = 60.0;

    private static final EntityDataAccessor<Integer> FACING =
            SynchedEntityData.defineId(HollowStarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TURN_START =
            SynchedEntityData.defineId(HollowStarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> OPEN =
            SynchedEntityData.defineId(HollowStarEntity.class, EntityDataSerializers.BYTE);
    /** Which force sits in each of the shell's four seats, two bits a seat: the order the keys were taken. */
    private static final EntityDataAccessor<Integer> ORDER =
            SynchedEntityData.defineId(HollowStarEntity.class, EntityDataSerializers.INT);
    /** How far a player sees in its dark, in blocks; 0 while the realm is lit. */
    private static final EntityDataAccessor<Integer> SIGHT =
            SynchedEntityData.defineId(HollowStarEntity.class, EntityDataSerializers.INT);
    /** Each force in its own seat: Motion, Heat, Current, Light. */
    private static final int OWN_ORDER = 0b11_10_01_00;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable Vec3 anchor, home;
    private final HollowHoard hoard = new HollowHoard(this);
    private final HollowStrikes strikes = new HollowStrikes(this);
    private final HollowDraw draw = new HollowDraw(this);
    private final HollowCasts casts = new HollowCasts(this);
    private final HollowHeart heartFight = new HollowHeart(this);
    private final DarkRealmArena arena = new DarkRealmArena(this);
    private final HollowDark dark = new HollowDark(this);
    private final HollowMoteEntity.Swarm motes = new HollowMoteEntity.Swarm(this);
    /** While a blow on one of its hitboxes runs through {@link #hurt}; ticks a scene still holds; the last clink. */
    private boolean partBlow, ordered;
    private int sceneLeft;
    private long clinked;
    /** Blocks from its centre to the Landing's, toward the awake face; the box it fights in; its reseal. */
    static final double LANDING = 68.0, ARENA = 60.0;
    static final int ADVANCE = 2, ADVANCES = 4, RESEAL = 1200;
    private int advances, alone;
    /** Ticks to the next quarter turn. */
    private int nextTurn = TURN_EVERY;

    public HollowStarEntity(EntityType<? extends HollowStarEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_20, SEAL);
        setNoGravity(true);
    }

    /** The Act 9 finale's band; the plan's hoard of 40 spills stands as health until slice 2 counts stars. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40500.0)
                .add(Attributes.ARMOR, 16.0)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return HollowStarRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACING, 0);
        builder.define(TURN_START, Integer.MIN_VALUE / 2);
        builder.define(OPEN, (byte) 0);
        builder.define(ORDER, OWN_ORDER);
        builder.define(SIGHT, 0);
    }

    // ---- its state, read by its model ----

    /** Client and server: quarter turns made so far (the shell's yaw is 90 degrees each). */
    public int facing() {
        return entityData.get(FACING);
    }

    /** Client and server: the game tick the latest turn began. */
    public int turnStart() {
        return entityData.get(TURN_START);
    }

    /** Ticks a turn takes in the current phase. */
    public int turnTicks() {
        return phase() >= 2 ? HollowStarRig.TURN_TICKS_P2 : HollowStarRig.TURN_TICKS_P1;
    }

    /** Client and server: the force in seat {@code seat} of the shell (seat 0 faces the Landing before any turn). */
    public Force forceAt(int seat) {
        return Force.values()[entityData.get(ORDER) >> Math.floorMod(seat, 4) * 2 & 3];
    }

    /** Client and server: the seat force {@code f}'s face sits in. */
    public int slot(Force f) {
        for (int seat = 0; seat < 4; seat++) if (forceAt(seat) == f) return seat;
        return f.ordinal();
    }

    private void setOrder(Force[] order) {
        int packed = 0;
        for (int seat = 0; seat < 4; seat++) packed |= order[seat].ordinal() << seat * 2;
        entityData.set(ORDER, packed);
    }

    /** Client and server: the face toward the Landing. */
    public Force awake() {
        return forceAt(facing());
    }

    /** Client and server: how far a player sees in its dark, in blocks; 0 while the realm is lit. */
    public int sight() {
        return entityData.get(SIGHT);
    }

    void sight(int blocks) {
        if (sight() != blocks) entityData.set(SIGHT, blocks);
    }

    /** Client and server: 0 closed, 1 opening, 2 open (the petals are blocks and the model hides them). */
    public int open() {
        return entityData.get(OPEN);
    }

    /** Client: whether a plate or emblem is gone. */
    public boolean gone(String zone) {
        return parts().broken(zone);
    }

    // ---- where things are (slice 2) ----

    HollowHoard hoard() {
        return hoard;
    }

    HollowStrikes strikes() {
        return strikes;
    }

    HollowDraw draw() {
        return draw;
    }

    HollowCasts casts() {
        return casts;
    }

    DarkRealmArena arena() {
        return arena;
    }

    HollowDark dark() {
        return dark;
    }

    HollowMoteEntity.Swarm motes() {
        return motes;
    }

    /** True through the Cracking and the Opening: loose stars and motes freeze where they are. */
    boolean inScene() {
        return sceneLeft > 0;
    }

    /** Where Hollow's seal stands, or null while it is open. */
    @Nullable Vec3 sealedAt() {
        return seal.centre();
    }

    /** The field's walking level: its stone sits two blocks over it. */
    int fieldY() {
        return (int) Math.floor((home != null ? home : position()).y) - 2;
    }

    /** Where feet stand now: the field, or the petals once it has opened. */
    int floorY() {
        return open() >= 2 ? fieldY() + 4 : fieldY();
    }

    /** The cube's middle. */
    Vec3 centre() {
        return position().add(0.0, 12.0, 0.0);
    }

    /** The heart: the centre while closed, 5..11 over the centre square once open. */
    Vec3 heart() {
        return open() >= 2 ? new Vec3(getX(), fieldY() + 8.0, getZ()) : centre();
    }

    AABB shellBox() {
        Vec3 c = centre();
        return new AABB(c.x - 12, c.y - 12, c.z - 12, c.x + 12, c.y + 12, c.z + 12);
    }

    /** Its closed shell can be stood on (#3454): the plates are solid underfoot until it opens and its faces lie as
     * Nullium. Read off the synced {@link #open}, so both sides agree. */
    @Override
    public boolean walkable() {
        return isAlive() && open() == 0;
    }

    /** From the Star toward the Landing (the awake face looks this way; Motion faces north at rest). */
    Vec3 toLanding() {
        return new Vec3(0.0, 0.0, -1.0);
    }

    /** The Landing's middle, fixed where it was summoned (the advance doesn't move it). */
    Vec3 landing() {
        Vec3 h = home != null ? home : position();
        return new Vec3(h.x, fieldY(), h.z).add(toLanding().scale(LANDING));
    }

    /** The Homeward Ring: the Landing's, or in phase 3 the front petal's tip. */
    Vec3 ring() {
        return open() >= 2 ? landing().add(toLanding().scale(-27.0)).add(0, 4, 0) : landing();
    }

    /** The awake face's middle. */
    Vec3 awakeFace() {
        return centre().add(toLanding().scale(12.0));
    }

    /** Face {@code f}'s middle now: a quarter turn round per seat from the awake one. */
    Vec3 faceOf(Force f) {
        int d = Math.floorMod(slot(f) - facing(), 4);
        Vec3 t = toLanding();
        for (int i = 0; i < d; i++) t = new Vec3(-t.z, 0.0, t.x);
        return centre().add(t.scale(12.0));
    }

    /** Where a Lance leaves: the awake face's slit, or the heart once open. */
    Vec3 slit() {
        return open() >= 2 ? heart() : awakeFace();
    }

    boolean dark(Force f) {
        return gone(f.emblem());
    }

    /** The arena's middle, halfway between where it was summoned and the Landing (the advance doesn't move it). */
    Vec3 arenaMid() {
        Vec3 h = home != null ? home : position();
        return h.add(0.0, 12.0, 0.0).add(landing()).scale(0.5);
    }

    /** Whether {@code at} is in the arena box (its sides and top; below it lies the Underdraw, {@link #inFight}). */
    boolean inArena(Vec3 at) {
        return inFight(at) && at.y > fieldY() - 20;
    }

    /** As {@link #inArena}, and the fall under it too: whoever drops past the Underdraw is still the fight's to catch. */
    boolean inFight(Vec3 at) {
        Vec3 mid = arenaMid();
        double dx = at.x - mid.x, dz = at.z - mid.z;
        return dx * dx + dz * dz <= ARENA * ARENA && at.y > fieldY() - 96 && at.y < fieldY() + 60;
    }

    List<Player> fighters(ServerLevel level) {
        return level.getEntitiesOfClass(Player.class, new AABB(centre(), centre()).inflate(ARENA + 34, 110, ARENA + 34),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && inFight(p.position()));
    }

    void mend(String zone) {
        parts().mend(zone);
    }

    void heartPulse(ServerLevel level) {
        heartFight.pulse(level, fighters(level));
    }

    /** A star came home: the bar drops, and the last one ends it. */
    void hoardChanged() {
        dark.delivered();
        if (hoard.delivered() >= HollowHoard.STARS) {
            kill();
            return;
        }
        setHealth(getMaxHealth() * hoard.share());
    }

    // ---- what the fight (slice 2) calls ----

    /** Plays one of its clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    /** Plate {@code k} of face {@code f} pops out: its star leaves through the hole (slice 2 spawns it). */
    void popPlate(Force f, int k) {
        level().broadcastEntityEvent(this, HollowStarRig.plateEvent(f, k));
        parts().shatter(f.plate(k), true);
    }

    /** Face {@code f}'s emblem has spilled its three stars: it goes dark for the rest of phase 2. */
    void darken(Force f) {
        level().broadcastEntityEvent(this, (byte) (HollowStarRig.DARK_EVENT + f.ordinal()));
        parts().shatter(f.emblem(), true);
    }

    // ---- its fight ----

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    /**
     * Damage fills the hoard's spill, not its health: its health stands for the stars not yet home. Nothing lands while
     * it turns or plays a scene, or on the closed heart before the Opening is done.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (!(level() instanceof ServerLevel level) || windingUp() || open() == 1 || hoard.lastOut()) return false;
        if (!partBlow && !meetsAwake(source)) { // the shell itself is never damageable
            clink(level, clinkAt(source));
            return false;
        }
        arena.start(); // a blow that lands starts the fight, wherever its striker stands
        setHealth(getMaxHealth()); // a blow can't kill it: only the last delivery does
        boolean landed = super.hurt(source, amount);
        float lost = getMaxHealth() - getHealth();
        setHealth(getMaxHealth() * hoard.share());
        if (landed && lost > 0) hoard.absorb(level, lost);
        return landed;
    }

    // ---- which of its parts take a blow (#3200) ----

    /**
     * Whether the hitbox on {@code bone} takes a blow now: in phase 1 the awake face's plates, in phase 2 the awake
     * face's emblem, and once it has opened the heart alone. Every other part answers with a dull clink.
     */
    boolean takes(String bone) {
        if (bone.equals(HollowStarRig.HEART)) return phase() >= 3 && open() >= 2;
        Force f = HollowStarRig.force(bone);
        if (f == null || f != awake() || phase() >= 3) return false;
        return phase() == 1 ? bone.contains("_plate_") : bone.equals(f.emblem());
    }

    /** A blow on one of its hitboxes: a part that isn't awake refuses it. */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        if (level().isClientSide || !(part instanceof BossPartEntity<?> box)) return super.hurtPart(part, source, amount);
        if (!takes(box.bone())) {
            if (level() instanceof ServerLevel level && !windingUp()) clink(level, box.getBoundingBox().getCenter());
            return false;
        }
        partBlow = true;
        try {
            return super.hurtPart(part, source, amount);
        } finally {
            partBlow = false;
        }
    }

    /** A hitbox with its face open as blocks is away: nothing is left of it to hit. */
    @Override
    protected @Nullable Vec3 partAway(String bone) {
        return open() >= 2 && HollowStarRig.force(bone) != null ? centre() : null;
    }

    /** A blow's line, from and to, or null when it has none (a blast, the weather): as {@code BossParts} reads one. */
    private static @Nullable Vec3[] line(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile p) {
            Vec3 v = p.getDeltaMovement();
            if (v.lengthSqr() < 1.0E-6) return null;
            Vec3 dir = v.normalize();
            return new Vec3[]{p.position().subtract(dir.scale(2)), p.position().add(dir.scale(Math.max(4, v.length() * 2)))};
        }
        if (direct instanceof LivingEntity striker) {
            double reach = striker instanceof Player player ? player.entityInteractionRange() + 1 : 6;
            Vec3 eye = striker.getEyePosition();
            return new Vec3[]{eye, eye.add(striker.getViewVector(1F).scale(reach))};
        }
        return null;
    }

    /** Whether a blow on its own box runs first through a hitbox that takes blows now. */
    private boolean meetsAwake(DamageSource source) {
        Vec3[] line = line(source);
        if (line == null) return false;
        BossPartEntity<?> nearest = null;
        double best = Double.MAX_VALUE;
        for (BossPartEntity<?> e : parts().hitboxes()) {
            Optional<Vec3> at = e.getBoundingBox().clip(line[0], line[1]);
            if (at.isPresent() && at.get().distanceToSqr(line[0]) < best) {
                best = at.get().distanceToSqr(line[0]);
                nearest = e;
            }
        }
        return nearest != null && takes(nearest.bone());
    }

    private Vec3 clinkAt(DamageSource source) {
        Vec3[] line = line(source);
        if (line != null) {
            Optional<Vec3> at = shellBox().clip(line[0], line[1]);
            if (at.isPresent()) return at.get();
        }
        return source.getSourcePosition() != null ? source.getSourcePosition() : centre();
    }

    /** A dull, dead tap and a spark: that part is dormant, and you did no damage. */
    private void clink(ServerLevel level, Vec3 at) {
        if (level.getGameTime() - clinked < 5) return;
        clinked = level.getGameTime();
        BossSound.play(level, at, HollowStarRig.S_NULL_CLINK, 1.5F, 0.7F);
        level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SPARK), at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.02);
    }

    /** It hangs where it is and faces the Landing: its shell turns, never its body. */
    @Override
    public void tick() {
        setYRot(YAW);
        yRotO = YAW;
        yBodyRot = yBodyRotO = YAW;
        yHeadRot = yHeadRotO = YAW;
        super.tick();
    }

    @Override
    protected void customServerAiStep() {
        if (home != null) seal.anchorAt(arenaMid());
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (anchor == null) anchor = position();
        if (home == null) home = anchor;
        if (!ordered) { // the faces come in the order the group took the keys
            setOrder(HollowKeys.order(level.getServer()));
            ordered = true;
        }
        if (position().distanceToSqr(anchor) > 1.0E-4) setPos(anchor);
        setDeltaMovement(Vec3.ZERO);
        if (sceneLeft > 0) sceneLeft--;
        if (revealing()) return;
        List<Player> fighters = fighters(level);
        arena.tick(level, fighters);
        if (leash(level, fighters)) return;
        if (!arena.begun(level, fighters)) { // at rest: it draws dust and dropped things slowly in
            draw.rest(level, fighters);
            return;
        }
        phases();
        if (phase() < 3 && --nextTurn <= 0) quarterTurn();
        hoard.tick(level);
        draw.tick(level, fighters);
        casts.tick(level, fighters);
        heartFight.tick(level, fighters);
        motes.tick(level, fighters);
        dark.tick(level);
        if (Math.abs(getHealth() - getMaxHealth() * hoard.share()) > 0.01F) setHealth(getMaxHealth() * hoard.share());
    }

    /** Nobody in the arena for {@link #RESEAL} ticks: it reseals, whole again, and the next attempt starts at phase 1. */
    private boolean leash(ServerLevel level, List<Player> fighters) {
        alone = fighters.isEmpty() && arena.started() ? alone + 1 : 0;
        if (alone < RESEAL) return false;
        alone = 0;
        hoard.reseal();
        casts.clear(level);
        heartFight.lower(level);
        motes.clear();
        dark.reset();
        arena.reset(level); // the lamps go dark, and the ground it unmade is laid again
        for (BossParts.Zone z : HollowStarRig.PARTS.zones()) parts().mend(z.name());
        boolean wasOpen = open() > 0;
        entityData.set(OPEN, (byte) 0);
        anchor = home;
        advances = 0;
        sceneLeft = 0;
        setPhase(1);
        setHealth(getMaxHealth());
        nextTurn = TURN_EVERY;
        if (wasOpen) act(Act.WAKE); // its faces seat home again
        return true;
    }

    /** For tests: {@code ticks} it has already stood alone. */
    void aloneForTest(int ticks) {
        alone = ticks;
    }

    private void phases() {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= CRACKING) setPhase(2);
        else if (phase() < 3 && share <= OPENING) setPhase(3);
        else if (phase() == 3 && open() >= 2 && share <= STARLESS && Resonance.dissonant(level().getServer())) setPhase(4);
    }

    /** The turn: a 40-tick tell (the seams flare), then the shell turns a quarter (the model eases it) and settles. */
    private void quarterTurn() {
        nextTurn = (phase() >= 2 ? TURN_EVERY_P2 : TURN_EVERY) + HollowStarRig.TURN_TELL_TICKS + turnTicks();
        act(Act.TURN_TELL);
        if (level() instanceof ServerLevel server) {
            BossSound.play(server, centre(), HollowStarRig.S_TURN_TELL, 4.0F, 1.0F);
            // The rubble its step will unmake flashes through the tell.
            if (phase() == 2 && advances < ADVANCES && anchor != null) {
                arena.flashAhead(server, anchor.add(toLanding().scale(ADVANCE)).add(0.0, 12.0, 0.0));
            }
        }
        windup(HollowStarRig.TURN_TELL_TICKS, () -> {
            Force was = awake();
            entityData.set(FACING, facing() + 1);
            if (level() instanceof ServerLevel server) casts.turned(server, was);
            if (phase() == 2 && advances < ADVANCES && anchor != null) { // it advances 2 blocks on each of its first four
                advances++;
                anchor = anchor.add(toLanding().scale(ADVANCE));
                if (level() instanceof ServerLevel server) arena.unmakeFlashing(server);
            }
            entityData.set(TURN_START, tickCount);
            act(Act.TURN);
            if (level() instanceof ServerLevel level) BossSound.play(level, position(), HollowStarRig.S_TURN, 4.0F, 0.5F);
            windup(turnTicks(), () -> {});
        });
    }

    /**
     * Phase 2, the Cracking: two heavy half-turns (the facing comes round to where it was) and every seam splits.
     * Phase 3, the Opening: the faces fall open, front first; at its last frame the petals are the floor and the lid
     * goes up. Slice 1 plays both scenes on the body; slice 2 places the petal blocks.
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level) || to < from) return;
        if (to >= 4) { // Dissonant's Starless: the fight goes on, and the dark starts to close
            dark.starless(level);
            return;
        }
        casts.clear(level); // every attack cancels
        if (to == 2) {
            sceneLeft = HollowStarRig.CRACKING_TICKS; // loose stars freeze in place
            act(Act.CRACKING);
            BossSound.play(level, centre(), HollowStarRig.S_CRACKING, 6.0F, 1.0F);
            windup(HollowStarRig.CRACKING_TICKS, () -> BossImpact.shake(level, position(), 48.0, 0.6F, 20));
            return;
        }
        // It opens where its fourth step would have stood it, so the bridge always reaches the ring at its tip.
        if (anchor != null && advances < ADVANCES) {
            anchor = anchor.add(toLanding().scale(ADVANCE * (ADVANCES - advances)));
            advances = ADVANCES;
            arena.flashAhead(level, anchor.add(0.0, 12.0, 0.0));
            arena.unmakeFlashing(level);
            setPos(anchor);
        }
        sceneLeft = HollowDark.DARK_AT;
        entityData.set(OPEN, (byte) 1);
        act(Act.OPENING);
        BossSound.play(level, position(), HollowStarRig.S_OPENING, 6.0F, 0.6F);
        for (int latch = 0; latch < 4; latch++) { // four heavy latches as the side faces come free
            windup(40 + latch * 6, () -> BossSound.play(level, centre(), HollowStarRig.S_LATCH, 6.0F, 0.5F));
        }
        windup(HollowStarRig.OPENING_SLAM, () -> {
            BossSound.play(level, awakeFace(), HollowStarRig.S_FACE_FALL, 8.0F, 1.0F);
            arena.crush(level, HollowHeart.HALF, HollowHeart.HALF + HollowHeart.PETAL, -HollowHeart.HALF, HollowHeart.HALF);
            heartFight.slam(level, fighters(level));
        });
        windup(HollowStarRig.OPENING_TICKS, () -> {
            int reach = HollowHeart.HALF + HollowHeart.PETAL; // every outcrop under the cross is crushed
            arena.crush(level, -reach, reach, -HollowHeart.HALF, HollowHeart.HALF);
            arena.crush(level, -HollowHeart.HALF, HollowHeart.HALF, -reach, reach);
            heartFight.lay(level);
            entityData.set(OPEN, (byte) 2);
            act(Act.TOP_LIFT);
            BossImpact.shake(level, position(), 64.0, 0.8F, 30);
        });
        windup(HollowDark.INHALE_AT, () -> dark.inhale(level));
        windup(HollowDark.DARK_AT, () -> dark.fall(level));
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SHARD), at.x, at.y, at.z, 30, 1.0, 1.0, 1.0, 0.15);
        level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), at.x, at.y, at.z, 12, 0.6, 0.6, 0.6, 0.05);
        BossSound.play(level, at, HollowStarRig.S_PLATE_BREAK, 3.0F, 1.0F);
        if (source != null) { // broken by a hit (not by the fight's own pops): it rocks back and rings, and its star leaves
            act(Act.STAGGER);
            hoard.brokeByHits(level, zone);
        }
    }

    /** The reveal: the heart pulses once through the seams and the dust starts to stream in. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.WAKE); // its faces seat home one by one, then the heart's first beat
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.WAKE.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            casts.clear(server);
            motes.clear();
            hoard.dismiss(); // the petals stay through its death: they crumble from their edges (deathBeat)
            BossSound.play(server, position(), HollowStarRig.S_DEATH, 6.0F, 1.0F);
            FoundryData data = FoundryData.get(server.getServer());
            boolean firstKill = !data.hasFlag(FLAG);
            data.setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            if (firstKill) {
                List<net.minecraft.server.level.ServerPlayer> party = server.players().isEmpty()
                        ? server.getServer().getPlayerList().getPlayers()
                        : server.players();
                com.cybersicilian.exile_core.ledger.LastPage.inscribe(server.getServer(), party);
            }
            HollowRift.fell(server.getServer()); // everyone in the Realm wakes in their pod (#3454)
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.hollow_star.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return HollowStarRig.DEATH_TICKS;
    }

    /** The Sky Fills: the petals crumble inward, everyone is carried to the Landing, and the stars rise. */
    @Override
    protected void deathBeat(int deathTime) {
        if (level() instanceof ServerLevel level) dark.death(level, deathTime, heartFight);
    }

    /** Its end is quiet: what is left of the petals goes, and every sky in the world is told the stars are home. */
    @Override
    protected void deathEnd(ServerLevel level) {
        heartFight.lower(level);
        HollowNet.starsHome(level.getServer());
    }

    /** Discarded or unloaded for good with the fight unfinished: what it laid goes with it. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !isDeadOrDying() && level() instanceof ServerLevel level) {
            casts.clear(level);
            heartFight.lower(level);
            motes.clear();
            hoard.dismiss();
        }
        super.remove(reason);
    }

    /** S5 The Sky Fills With Stars is its fall ({@code hollow_star_fall}); the credits roll for all who watched it (#1257). */
    @Override
    protected void afterFall(ServerLevel level, List<net.minecraft.server.level.ServerPlayer> audience) {
        com.cybersicilian.exile_core.credits.Credits.roll(audience);
        HollowRift.home(audience); // the scene hands each of them on to their own pod in the Wake Hall (#3454)
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!HollowStarRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** The cube is 24 blocks; its rays reach 6 past each corner. Opening, its faces fall 24 out and its lid lifts 40. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return open() > 0 ? getBoundingBox().inflate(28.0, 44.0, 28.0) : getBoundingBox().inflate(10.0, 8.0, 10.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchor != null) {
            tag.putDouble("AnchorX", anchor.x);
            tag.putDouble("AnchorY", anchor.y);
            tag.putDouble("AnchorZ", anchor.z);
        }
        tag.putInt("Facing", facing());
        tag.putByte("Open", (byte) open());
        tag.putInt("NextTurn", nextTurn);
        if (home != null) {
            tag.putDouble("HomeX", home.x);
            tag.putDouble("HomeY", home.y);
            tag.putDouble("HomeZ", home.z);
        }
        tag.putInt("Advances", advances);
        if (ordered) tag.putInt("Order", entityData.get(ORDER));
        hoard.save(tag);
        heartFight.save(tag);
        arena.save(tag);
        dark.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorX")) anchor = new Vec3(tag.getDouble("AnchorX"), tag.getDouble("AnchorY"), tag.getDouble("AnchorZ"));
        entityData.set(FACING, tag.getInt("Facing"));
        entityData.set(OPEN, tag.getByte("Open"));
        if (tag.contains("NextTurn")) nextTurn = tag.getInt("NextTurn");
        if (tag.contains("HomeX")) home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        advances = tag.getInt("Advances");
        if (tag.contains("Order")) {
            entityData.set(ORDER, tag.getInt("Order"));
            ordered = true;
        }
        hoard.load(tag);
        heartFight.load(tag);
        arena.load(tag);
        dark.load(tag);
        entityData.set(SIGHT, dark.sight());
        setNoGravity(true);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        HollowStarRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
