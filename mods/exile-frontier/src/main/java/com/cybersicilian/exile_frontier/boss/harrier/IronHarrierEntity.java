package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.BossLoot;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.HeightQuarry;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.harrier.HarrierFlight.State;
import com.cybersicilian.exile_frontier.boss.harrier.HarrierRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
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
 * The Iron Harrier, Stooping Terror (docs/bosses/15-iron-harrier.md, #3001): an iron ornithopter the size of a barn on
 * four sail-wings, trained to climb after the lure. Its verb is <b>make it stall</b>: get something above its stall line
 * and it chases the climb until its wings lose the air, then tumbles out of the sky onto its back.
 *
 * <p>It flies by its own steering ({@link #fly}), no navigation: it orbits its target at cruise height and throws its
 * blows from there ({@link HarrierMoves}). Every tick in cruise it reads the highest thing it hunts
 * ({@link HeightQuarry}); above the line, with its air ({@link HarrierFlight#drawsClimb}), it climbs after it. Passing
 * the line it stalls (the wail, 20 ticks, a talon rake on a quarry within 4), tumbles 30 ticks onto the crash shadow
 * marked under it, and lies floored (100/80/60 by phase, 140 alone): hull ×1.5, eye ×2 bared. It rights itself with a
 * downbeat and the lamps blink amber {@link HarrierFlight#AIR_BACK} ticks. At half health, the iris scene (120 ticks,
 * unhurt); Dissonant's burn at a quarter. Its finisher is Stooped On ({@link HarrierFinisher}); a climb lets go.
 *
 * <p>In the Eyrie ({@link HarrierEyrie}, bound when the lure is swung from the falconer's post) the fight is the
 * shaft's: the stall line shown in its signal lamps and, in open sky, the mast's beacon; the iris torn open as blocks
 * on the third ram, the hatches banging open and the nets dropping; falls caught by the nets; the Mast Rake; the mast
 * as its roost once it is out. In phase two it launches {@link MerlinEntity merlins} at whoever climbs. Away from the
 * Eyrie (an operator's call) the deck is where the lure was swung and the lamp rows are rings of light.
 */
public class IronHarrierEntity extends PartedBoss implements GeoEntity, BossLoot.Fight {
    public static final String FLAG = "boss/iron_harrier";
    /** Health shares where the iris breaks (phase two) and, in Dissonant, the burn lights (phase three). */
    static final float IRIS_AT = 0.5F, BURN_AT = 0.25F;
    /** Who counts as in the shaft: players this near the deck across; the Hollow seal's radius. */
    static final double PRESENT = 40.0, SEAL = 36.0, SHADOW = 4.0, RAKE_REACH = 4.0;
    static final int RESET = 200;
    static final float RESET_HEAL = 0.02F;

    private static final EntityDataAccessor<Float> AIRSPEED =
            SynchedEntityData.defineId(IronHarrierEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> GROUNDED =
            SynchedEntityData.defineId(IronHarrierEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BAY_OPEN =
            SynchedEntityData.defineId(IronHarrierEntity.class, EntityDataSerializers.BOOLEAN);

    /** Its blows, each its own damage type ({@code exile_frontier:iron_harrier_<name>}), for the death message. */
    enum Blow {
        STOOP, RAKE, BOMB, DOWNBEAT, CRASH, GRAPNEL, WAKE, DEBRIS;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("iron_harrier_" + name().toLowerCase(Locale.ROOT)));
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final HarrierFlight flight = new HarrierFlight();
    private final HarrierMoves moves = new HarrierMoves(this);
    /** Its place in the Concord's fight, when the Muster Yard's dais has yoked it (#2074); idle otherwise. */
    private final com.cybersicilian.exile_frontier.boss.concord.Muster muster =
            new com.cybersicilian.exile_frontier.boss.concord.Muster(this,
                    com.cybersicilian.exile.rules.boss.ConcordRules.Engine.HARRIER);
    /** Ticks the iris scene holds it; ticks the shaft is empty; ticks left in a stall, floored or righting. */
    private int scene, empty, stateTicks, climbTicks;
    private boolean viaPart;
    private @Nullable Entity quarry;
    private Vec3 quarryAt = Vec3.ZERO, crashAt = Vec3.ZERO, velocity = Vec3.ZERO;
    /** A scripted flight it is carried along (a tumble, a dive), the tick it is at, and what happens when it ends. */
    private @Nullable Leap leap;
    private int leapTick;
    private @Nullable Runnable landed;
    /** The Eyrie it fights in, or null over open ground. */
    private @Nullable HarrierEyrie eyrie;
    /** Ticks between two merlins leaving its bay. */
    static final int MERLIN_GAP = 100;

    public IronHarrierEntity(EntityType<? extends IronHarrierEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_20, SEAL);
        setNoGravity(true);
    }

    /**
     * Act 9's second-wave boss, level 80, as flat numbers until the first playtest (base 600 solo before level
     * scaling, in the plan). Its attack damage is the Stoop's (35% of an on-band player's health), the unit its other
     * blows are weighed in; armour 18, no knockback.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 27000.0)
                .add(Attributes.ARMOR, 18.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, 24.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIRSPEED, 0.0F);
        builder.define(GROUNDED, false);
        builder.define(BAY_OPEN, false);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return HarrierRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // ---- what its moves, model and tests ask ----

    HarrierFlight flight() {
        return flight;
    }

    HarrierMoves moves() {
        return moves;
    }

    /** Its yoke into the Concord Engine (#2074). */
    public com.cybersicilian.exile_frontier.boss.concord.Muster muster() {
        return muster;
    }

    /** The Muster Yard's floor is its deck: its stall line is the yard's rim over it ({@link #line}). */
    public void musterDeck(Vec3 deck) {
        flight.deck(deck);
        flight.roost(null);
    }

    /** Called to the Muster Yard: it wakes in its bay with its own summon clip, while the Concord's scene holds it. */
    public void musterWake() {
        onReveal(0);
    }

    /** The Concord couples it afresh: phase one's kit, in the air under its own wings, nothing winding. */
    public void musterCouple() {
        dropBlows();
        moves.cancel();
        bay(false);
        scene = 0;
        leap = null;
        landed = null;
        Leap.release(this);
        setNoGravity(true);
        flight.state(State.CRUISE);
        entityData.set(GROUNDED, false);
        velocity = Vec3.ZERO;
        if (phase() != 1) setPhase(1);
    }

    /** The Concord sets it on its perch at the crane's mast top, folded, looking where the crane looks. */
    public void musterPerch(Vec3 at, float yaw) {
        velocity = Vec3.ZERO;
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(AIRSPEED, 0.0F);
        if (!windingUp()) {
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
    }

    /** Whether it may be taken back onto its perch: cruising, nothing winding, not carried along a dive. */
    public boolean musterFree() {
        return flight.state() == State.CRUISE && !windingUp() && !carried();
    }

    /** A stoop on {@code target}, as its own fight gives one: whoever stands over the yard's rim and is not its quarry. */
    public boolean musterStoop(LivingEntity target) {
        return level() instanceof ServerLevel level && musterFree() && moves.stoopOn(level, target);
    }

    /** Binds the fight to the Eyrie whose post the lure was swung from (null: open ground). */
    void bind(@Nullable HarrierEyrie eyrie) {
        this.eyrie = eyrie;
        if (eyrie == null) return;
        flight.deck(eyrie.deck());
        flight.openLine(HarrierEyrie.BEACON);
        flight.roost(eyrie.opened() ? eyrie.mastRoost() : null);
    }

    @Nullable HarrierEyrie eyrie() {
        return eyrie;
    }

    /** A blow landed at {@code at}: placed blocks within 2 break and drop (the Eyrie's own stand). */
    void breakPlaced(Vec3 at) {
        if (eyrie != null && level() instanceof ServerLevel level) eyrie.breakPlaced(level, at);
    }

    /** Its airspeed, blocks a tick (both sides: synced): the beat's pace. */
    public double airspeed() {
        return entityData.get(AIRSPEED);
    }

    /** True tumbling, floored or righting (both sides): the beat loop rests. */
    public boolean grounded() {
        return entityData.get(GROUNDED);
    }

    /** True while the bomb bay stands open (both sides): its doors take blows. */
    public boolean bayOpen() {
        return entityData.get(BAY_OPEN);
    }

    void bay(boolean open) {
        entityData.set(BAY_OPEN, open);
    }

    boolean floored() {
        return flight.state() == State.FLOORED || flight.state() == State.RIGHT;
    }

    /** The torn wings, each lowering the stall line. */
    int tornWings() {
        return HarrierRig.tornWings(parts()::broken);
    }

    /** The stall line's height now. */
    double line() {
        if (muster.on()) { // the Muster Yard: the rim's lamp row, a row lower for each torn wing
            return flight.deck().y + com.cybersicilian.exile_frontier.boss.concord.ConcordYard.RIM
                    - HarrierFlight.OPEN_STEP * tornWings();
        }
        return flight.line(phase(), tornWings());
    }

    boolean inScene() {
        return scene > 0;
    }

    Vec3 forward() {
        return Vec3.directionFromRotation(0.0F, getYRot()).multiply(1.0, 0.0, 1.0).normalize();
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** Steers toward {@code to} at up to {@code speed} blocks a tick, easing its velocity round (it banks, not snaps). */
    void fly(Vec3 to, double speed) {
        Vec3 d = to.subtract(position());
        double len = d.length();
        Vec3 want = len < 1.0E-3 ? Vec3.ZERO : d.scale(Math.min(speed, len) / len);
        velocity = velocity.add(want.subtract(velocity).scale(0.2));
        move(MoverType.SELF, velocity);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(AIRSPEED, (float) velocity.length());
        if (velocity.horizontalDistanceSqr() > 1.0E-3) face(position().add(velocity));
    }

    /** It hangs where it is, its way bleeding off: through a wind-up it holds its air. */
    void hover() {
        velocity = velocity.scale(0.7);
        move(MoverType.SELF, velocity);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(AIRSPEED, (float) velocity.length());
    }

    /** Carries it along {@code path}, out of the world's physics, then {@code then}. */
    void carry(Leap path, Runnable then) {
        leap = path;
        leapTick = 0;
        landed = then;
        velocity = Vec3.ZERO;
    }

    boolean carried() {
        return leap != null;
    }

    /**
     * Out of a dive or a pass: it pulls up and climbs back to its cruise. Without its tail's vanes it cannot brake:
     * it comes out at half the climb, low over the floor for longer.
     */
    void pullOut() {
        double climb = parts().broken(HarrierRig.TAIL) ? 0.35 : 0.7;
        velocity = new Vec3(velocity.x * 0.5, climb, velocity.z * 0.5);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    /** Plays one of its clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    /** The ground under {@code at}. */
    Vec3 ground(Vec3 at) {
        if (!(level() instanceof ServerLevel level)) return at;
        return new Vec3(at.x, GroundTell.surface(level, at.x, at.y, at.z), at.z);
    }

    /** Players in the fight: within {@link #PRESENT} of its deck across, from below it to far over its roost. */
    List<Player> players() {
        if (muster.on()) return muster.players();
        if (eyrie != null) {
            HarrierEyrie in = eyrie;
            int phase = phase();
            return level().getEntitiesOfClass(Player.class, in.bounds(),
                    p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && in.inFight(p.position(), phase));
        }
        Vec3 c = flight.anchored() ? flight.deck() : position();
        return level().getEntitiesOfClass(Player.class,
                new AABB(c.x - PRESENT, c.y - 8.0, c.z - PRESENT, c.x + PRESENT, c.y + 80.0, c.z + PRESENT),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    @Override
    public int fighters() {
        return Math.max(1, players().size());
    }

    int crowd() {
        return players().size();
    }

    /** A blow on {@code victim}: {@code weight} of the Stoop's damage, thrown {@code up} blocks and away from {@code from}. */
    boolean strike(LivingEntity victim, Blow blow, float weight, double up, @Nullable Vec3 from) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        if (victim.onClimbable()) return true; // nothing throws a player off a ladder
        Vec3 push = Vec3.ZERO;
        if (from != null) {
            Vec3 d = victim.position().subtract(from).multiply(1.0, 0.0, 1.0);
            if (d.lengthSqr() > 1.0E-4) push = d.normalize().scale(0.6);
        }
        if (up > 0.0 || push.lengthSqr() > 0.0) {
            victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.3, 0.0, 0.3)
                    .add(push.x, up > 0.0 ? 0.25 + up * 0.2 : 0.0, push.z));
            victim.hurtMarked = true;
        }
        return true;
    }

    // ---- blows on it ----

    /** Its visor shuts the eye in flight, its bay doors are shut but over a bomb run, its hull is armoured aloft. */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        float scale = 1.0F;
        if (part instanceof BossPartEntity<?> box) scale = HarrierRig.scale(zoneOf(box.bone()), floored(), bayOpen());
        if (scale <= 0.0F) return false;
        viaPart = true;
        try {
            return super.hurtPart(part, source, amount * scale);
        } finally {
            viaPart = false;
        }
    }

    private static String zoneOf(String bone) {
        for (BossParts.Hitbox h : HarrierRig.PARTS.hitboxes()) if (h.bone().equals(bone)) return h.zones().get(0);
        return bone;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (scene > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (muster.refuses(source)) return false; // spent, kept out, or struck from outside the Muster Yard
        if (!level().isClientSide && !muster.on() && source.getEntity() instanceof LivingEntity by && flight.anchored()) {
            Vec3 d = by.position().subtract(flight.deck());
            if (eyrie != null ? !eyrie.inFight(by.position(), phase())
                    : d.x * d.x + d.z * d.z > (PRESENT + 8.0) * (PRESENT + 8.0)) return false; // outside the shaft
        }
        if (!viaPart && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount *= HarrierRig.scale(HarrierRig.HULL, floored(), bayOpen()); // its own box is its hull
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ---- its fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (muster.idles(level)) { // spent or kept out of the Concord's recouple: it lies in its third, on its back
            if (!grounded()) {
                entityData.set(GROUNDED, true);
                act(Act.FLOORED);
            }
            return;
        }
        flight.tick();
        tickCarry();
        moves.tickHazards(level);
        if (tickCount % 10 == 0) drawLine(level);
        if (eyrie != null && phase() >= 2) {
            eyrie.catchFalls(level, players());
            if (scene == 0 && tickCount % MERLIN_GAP == 0 && !flight.down()) launchMerlin(level);
        }
        if (scene > 0) {
            scene--;
            if (!carried()) hover();
            return;
        }
        if (!muster.on() && resetIfEmpty(level)) return; // mustered, the Concord resets the yard
        if (!windingUp() && !flight.down() && muster.ownPhases()) phases(level);
        if (muster.held() && !flight.down() && flight.state() != State.STALL) return; // folded on its perch
        switch (flight.state()) {
            case CRUISE -> cruise(level);
            case CLIMB -> climb(level);
            default -> down(level);
        }
    }

    /** Phase two: a merlin leaves its bay to harry whoever climbs, {@link MerlinEntity#cap} in the air at most. */
    private void launchMerlin(ServerLevel level) {
        int out = level.getEntitiesOfClass(MerlinEntity.class, getBoundingBox().inflate(96.0), MerlinEntity::isAlive).size();
        if (out >= MerlinEntity.cap(crowd()) || players().isEmpty()) return;
        MerlinEntity.launch(level, this);
        HarrierRig.sound(level, position(), HarrierRig.S_BAY, 3.0F, 1.4F);
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() == 1 && share <= IRIS_AT) setPhase(2);
        else if (phase() == 2 && share <= BURN_AT && Resonance.dissonant(level.getServer())) setPhase(3);
    }

    private void tickCarry() {
        Leap l = leap;
        if (l == null) return;
        l.carry(this, ++leapTick);
        if (leapTick < l.ticks()) return;
        Leap.release(this);
        setNoGravity(true);
        leap = null;
        Runnable then = landed;
        landed = null;
        if (then != null) then.run();
    }

    /** Cruise: the lever first (a high quarry draws a climb, or a stoop while it gets its air), then its blows. */
    private void cruise(ServerLevel level) {
        if (carried()) return;
        HeightQuarry.Pick high = HeightQuarry.highest(level, flight.deck(), PRESENT, 8.0, 96.0);
        double line = line();
        if (high != null && (!windingUp() || finisher().busy())
                && flight.drawsClimb(high.at().y, line, level.getGameTime(), crowd())) {
            if (Resonance.hollow(level.getServer()) && flight.perchSpent(high.at())) {
                if (!windingUp() && high.entity() instanceof LivingEntity body) moves.stoopOn(level, body);
            } else {
                startClimb(level, high);
                return;
            }
        }
        if (windingUp()) {
            hover();
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            fly(flight.roost(), 0.4);
            return;
        }
        double t = tickCount * 0.035;
        double alt = Math.min(flight.deck().y + HarrierFlight.CRUISE, line - 3.0);
        Vec3 orbit = new Vec3(target.getX() + Math.cos(t) * 12.0, Math.max(target.getY() + 6.0, alt), target.getZ() + Math.sin(t) * 12.0);
        fly(orbit, HarrierRig.CRUISE * (1.0 - 0.12 * tornWings()));
        if (muster.mayAct()) moves.tick(level, target, high, line); // the Concord's director: one wind-up at a time
    }

    private void startClimb(ServerLevel level, HeightQuarry.Pick high) {
        dropBlows(); // frees whoever Stooped On holds: an ally drew a climb
        moves.cancel();
        quarry = high.entity();
        quarryAt = high.at();
        climbTicks = 0;
        flight.state(State.CLIMB);
        act(Act.CLIMB);
        HarrierRig.sound(level, position(), HarrierRig.S_CLIMB, 5.0F, 0.8F);
    }

    /** Spiralling up after its quarry, its beats quickening then failing, until it passes the line. */
    private void climb(ServerLevel level) {
        climbTicks++;
        if (quarry != null && quarry.isAlive()) quarryAt = quarry.position();
        double line = line();
        double progress = Math.min(1.0, climbTicks / (double) HarrierRig.CLIMB_TICKS);
        double a = climbTicks * 0.25;
        Vec3 aim = new Vec3(quarryAt.x + Math.cos(a) * 4.0, Math.max(line + 2.0, quarryAt.y), quarryAt.z + Math.sin(a) * 4.0);
        fly(aim, 0.9 - 0.4 * progress);
        if (getY() < line - 0.5 && velocity.y < 0.3) move(MoverType.SELF, new Vec3(0.0, 0.3 - velocity.y, 0.0));
        if (tickCount % 6 == 0) {
            level.sendParticles(HarrierRig.fx(HarrierRig.P_SOOT), getX(), getY() + 3.0, getZ(), 4, 0.6, 0.3, 0.6, 0.02);
        }
        if (HarrierFlight.stalls(getY(), line) || climbTicks > HarrierRig.CLIMB_TICKS * 3) stall(level);
    }

    /**
     * Past the line: the horn wails and its beats falter ({@link HarrierRig#STALL_TICKS}), a quarry within
     * {@link #RAKE_REACH} raked as it goes; the crash shadow grows on the floor under it. Then it tumbles.
     */
    private void stall(ServerLevel level) {
        flight.state(State.STALL);
        flight.stalled(level.getGameTime(), quarryAt);
        muster.lever(com.cybersicilian.exile.rules.boss.ConcordRules.Lever.STALL, quarryAt); // yoked: the jess tears the perch out
        stateTicks = HarrierRig.STALL_TICKS;
        crashAt = ground(position());
        if (eyrie != null) crashAt = eyrie.crashFloor(position(), crashAt); // over the open mouth: the nets' frame
        act(Act.STALL);
        HarrierRig.sound(level, position(), HarrierRig.S_HORN, 6.0F, 1.0F);
        Entity q = quarry;
        windup(HarrierRig.STALL_TICKS, null, () -> {
            if (q instanceof LivingEntity body && body.isAlive() && body.distanceTo(this) <= RAKE_REACH + 2.0
                    && HarrierRig.canRake(parts()::broken)) {
                strike(body, Blow.RAKE, HarrierMoves.RAKE, 0.3, position());
            }
        });
        int shadow = HarrierRig.STALL_TICKS + HarrierRig.TUMBLE_TICKS;
        windup(shadow, new GroundMark(crashAt, SHADOW, HarrierRig.TELL), () -> {});
        quarry = null;
    }

    /** Stalled, tumbling, floored or righting: each runs out into the next. */
    private void down(ServerLevel level) {
        switch (flight.state()) {
            case STALL -> {
                hover();
                if (--stateTicks <= 0) tumble(level);
            }
            case FLOORED -> {
                if (tickCount % 40 == 0) HarrierRig.sound(level, position(), HarrierRig.S_FLOORED, 3.0F, 0.9F);
                if (--stateTicks <= 0) right(level);
            }
            case RIGHT -> {
                if (--stateTicks <= 0) {
                    flight.state(State.CRUISE);
                    flight.airBack(crowd() <= 1 ? HarrierFlight.AIR_BACK_SOLO : HarrierFlight.AIR_BACK);
                    entityData.set(GROUNDED, false);
                    velocity = new Vec3(0.0, 0.6, 0.0);
                }
            }
            default -> {
            }
        }
    }

    private void tumble(ServerLevel level) {
        flight.state(State.TUMBLE);
        entityData.set(GROUNDED, true);
        act(Act.TUMBLE);
        HarrierRig.sound(level, position(), HarrierRig.S_TUMBLE, 5.0F, 0.8F);
        carry(new Leap(position(), crashAt, HarrierRig.TUMBLE_TICKS, 0.0), () -> crash(level));
    }

    /** It lands on its back where its shadow was: 25% in the shadow (Dissonant's burn: 30%, a burst ring). */
    private void crash(ServerLevel level) {
        float weight = phase() >= 3 ? HarrierMoves.RAKE : HarrierMoves.CRASH;
        for (Player p : players()) {
            if (p.position().subtract(crashAt).horizontalDistance() <= SHADOW + 0.3 && Math.abs(p.getY() - crashAt.y) < 3.0) {
                strike(p, Blow.CRASH, weight, 0.6, crashAt);
            }
        }
        HarrierRig.sound(level, crashAt, HarrierRig.S_CRASH, 6.0F, 0.7F);
        level.sendParticles(HarrierRig.fx(HarrierRig.P_DUST), crashAt.x, crashAt.y + 0.3, crashAt.z, 60, SHADOW, 0.4, SHADOW, 0.08);
        if (phase() >= 3) level.sendParticles(HarrierRig.fx(HarrierRig.P_FLAME), crashAt.x, crashAt.y + 0.3, crashAt.z, 40, SHADOW, 0.2, SHADOW, 0.1);
        BossImpact.shake(level, crashAt, 32.0, 0.8F, 24);
        breakPlaced(crashAt);
        flight.state(State.FLOORED);
        stateTicks = muster.sprungTicks(HarrierRig.flooredTicks(phase(), crowd())); // yoked: floored while the perch is out
        act(Act.FLOORED);
    }

    /** It heaves over and beats down once: 20% in a ring of 5. Then it climbs off with the lamps blinking amber. */
    private void right(ServerLevel level) {
        flight.state(State.RIGHT);
        stateTicks = HarrierRig.RIGHT_TICKS;
        act(Act.RIGHT);
        Vec3 at = position();
        windup(HarrierRig.RIGHT_TICKS, new GroundMark(at, HarrierMoves.DOWNBEAT_RING, HarrierRig.TELL),
                () -> moves.downbeatAt(level, at));
    }

    /** The lamp rows, drawn: a ring of light at the stall line's height round the deck, red, or amber while it recovers. */
    private void drawLine(ServerLevel level) {
        if (!flight.anchored()) return;
        if (eyrie != null) { // the order's lamps show it: a red row, the beacon in open sky, amber blinking
            eyrie.signal(level, line() - flight.deck().y, flight.recovering(), flight.recovering() && (tickCount / 10) % 2 == 1);
            return;
        }
        Vec3 c = flight.deck();
        double y = line();
        var dust = flight.recovering() ? HarrierRig.LINE_AMBER : HarrierRig.LINE_RED;
        if (flight.recovering() && (tickCount / 10) % 2 == 1) return; // amber blinks
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2.0 / 24;
            level.sendParticles(dust, c.x + Math.cos(a) * SEAL, y, c.z + Math.sin(a) * SEAL, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** Its phase changes are its set pieces: the iris at half, the burn at a quarter. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        dropBlows();
        moves.cancel();
        if (to == 2) iris(level);
        else if (to == 3) {
            HarrierRig.sound(level, position(), HarrierRig.S_AFTERBURNER, 5.0F, 1.0F);
            level.sendParticles(HarrierRig.fx(HarrierRig.P_FLAME), getX(), getY() + 2.0, getZ(), 40, 1.0, 0.5, 1.0, 0.2);
        }
    }

    /**
     * The iris (§ The memorable moment): it climbs to its roost in one spiral and rams the roof three times, debris
     * raining on marked circles below each ram; on the third it bursts through. {@link HarrierRig#IRIS_TICKS} ticks,
     * unhurt; the debris (15%, only on its marks) is its only harm. In the Eyrie the third ram takes the iron
     * roof away as {@code FightBlocks} ({@link HarrierEyrie#open}); over open ground the rams are its own.
     */
    private void iris(ServerLevel level) {
        scene = HarrierRig.IRIS_TICKS;
        Vec3 roost = flight.roost();
        carry(new Leap(position(), roost, 30, 0.0), () -> {});
        for (int ram = 0; ram < 3; ram++) {
            final int n = ram;
            windup(30 + ram * 30, null, () -> {
                act(Act.IRIS_RAM);
                HarrierRig.sound(level, roost, HarrierRig.S_IRIS, 6.0F, 0.6F + n * 0.15F);
                BossImpact.shake(level, roost, 64.0, 0.6F + n * 0.1F, 20);
                moves.debris(level, 3 + n);
                if (n == 2 && eyrie != null) { // the petals tear open: daylight, the hatches, the nets; the mast is its roost
                    eyrie.open(level);
                    flight.roost(eyrie.mastRoost());
                }
            });
        }
    }

    /**
     * Nobody in the shaft for {@link #RESET} ticks: it returns to its roost and heals {@link #RESET_HEAL} a second to
     * the top of its phase. The summon is spent only on a kill.
     */
    private boolean resetIfEmpty(ServerLevel level) {
        if (!flight.anchored()) return false;
        empty = players().isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        if (empty == RESET) {
            dropBlows();
            moves.cancel();
            bay(false);
            flight.state(State.CRUISE);
            entityData.set(GROUNDED, false);
        }
        if (!carried()) fly(flight.roost(), 0.5);
        float top = getMaxHealth() * (phase() == 1 ? 1.0F : phase() == 2 ? IRIS_AT : BURN_AT);
        if (tickCount % 20 == 0 && getHealth() < top) setHealth(Math.min(top, getHealth() + getMaxHealth() * RESET_HEAL));
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(HarrierRig.fx(HarrierRig.P_THREAD), at.x, at.y, at.z, 24, 0.8, 0.6, 0.8, 0.05);
        if (zone.startsWith("sail_")) HarrierRig.sound(level, at, HarrierRig.S_TUMBLE, 2.0F, 1.6F);
        else if (zone.equals(HarrierRig.TAIL) || zone.equals(HarrierRig.CLAWS_L) || zone.equals(HarrierRig.CLAWS_R)) {
            HarrierRig.sound(level, at, HarrierRig.S_CRASH, 2.0F, 1.4F); // iron shearing off it
        }
    }

    /** Stooped On needs it cruising low over the floor: never while it climbs, stalls, lies floored or is carried. */
    @Override
    protected boolean canFinish() {
        return muster.finishes() && flight.state() == State.CRUISE && !carried()
                && getY() - ground(position()).y < 8.0 && super.canFinish();
    }

    /** Yoked into the Concord it fights under the Concord's bar and theme. */
    @Override
    protected String musicTrack() {
        return muster.on() ? null : super.musicTrack();
    }

    /** It drops from its roost and swings round the lure once, close enough to feel (100 ticks, unhurt). */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        velocity = Vec3.ZERO;
        if (ticks < HarrierRig.SUMMON_TICKS) windup(HarrierRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    /** It keeps falling through its death clip: a last stall, the horn's longest wail, a long fall. */
    @Override
    protected void deathBeat(int deathTime) {
        if (!(level() instanceof ServerLevel level)) return;
        if (deathTime == 1) HarrierRig.sound(level, position(), HarrierRig.S_DEATH, 6.0F, 1.0F);
        move(MoverType.SELF, new Vec3(0.0, -Math.min(0.8, 0.05 + deathTime * 0.01), 0.0));
        if (deathTime % 4 == 0) level.sendParticles(HarrierRig.fx(HarrierRig.P_SOOT), getX(), getY() + 3.0, getZ(), 6, 1.0, 0.5, 1.0, 0.02);
    }

    @Override
    public void die(DamageSource source) {
        if (muster.holdsDeath()) return; // its share of the Concord's bar is spent: it lies spent, and drops nothing
        super.die(source);
        if (level() instanceof ServerLevel server) {
            moves.clear();
            if (eyrie != null) eyrie.restore(server);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG);
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.iron_harrier.defeated"), false);
        }
    }

    /** Taken away without a kill (an operator's discard): the Eyrie is given back as it was built. */
    @Override
    public void remove(RemovalReason reason) {
        if (eyrie != null && reason.shouldDestroy() && isAlive() && level() instanceof ServerLevel server) eyrie.restore(server);
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return HarrierRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!HarrierRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Its wings span 16 blocks and its body runs 18. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(12.0, 6.0, 12.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        flight.save(tag);
        muster.save(tag);
        if (eyrie != null) eyrie.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        flight.load(tag);
        muster.load(tag);
        bind(HarrierEyrie.load(tag, level()));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        HarrierRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** S3 The Engine Wakes plays first: dust off the hangar roof, its lamps coming on, its eye lighting (#1257). */
    @Override
    protected net.minecraft.resources.ResourceLocation preludeScene() {
        return com.cybersicilian.exile_frontier.boss.BossScenes.ENGINE_WAKES;
    }
}
