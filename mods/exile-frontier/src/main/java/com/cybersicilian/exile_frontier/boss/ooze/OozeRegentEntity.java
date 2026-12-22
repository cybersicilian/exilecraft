package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.ArenaSeal;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.BossLoot;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRig.Act;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRig.Gape;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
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
import software.bernie.geckolib.util.GeckoLibUtil;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;

/**
 * The Ooze Regent (docs/bosses/02-ooze-regent.md): Act 1's side boss, a three-tiered drop of island gel with a crystal
 * crown and a nucleus you can see through it. Its verb is <b>go inside</b> ({@link OozeInside}): from outside the gel
 * turns every blow to a quarter, so the group learns its rhythm ({@link OozeCycle}), walks in through the open face and
 * strikes the nucleus before the Clench throws them out. At half health it drinks itself into the island
 * ({@link OozeDrink}) and comes up with two faces open.
 *
 * <p>Slice 2 (#2579): a Sounding Weight lowered into a slime island's pool raises it there ({@link SoundingWeightItem},
 * {@link #sound}), its arena sized from the island; the spawn egg still raises it anywhere, the arena's centre where it
 * rose. It Spits and Sprays its own globs ({@link GelGlobProjectile}), pops gel corks that seat on its open faces
 * ({@link OozeCorks}), and leaves puddles of film ({@link GelFilm}).
 *
 * <p>Slice 3 (#2650): its leash is its own, rim + 4 ({@link BossArena#setLeash}), so a weighed arena reaches the doc's
 * 20; Dissonant wakes its nucleus at 25% for a third phase whose Pulse rides the film ({@link OozePulse}); the Drink
 * drains the pool and leaves a crater ({@link OozeTerrain}); placed blocks soften, a dug hole Seeps full of gel, and
 * Hollow's curtain stands at rim + 1 ({@link OozeGround}). Its sounds are its own ({@link OozeRig#sound}, #3024).
 */
public class OozeRegentEntity extends PartedBoss implements GeoEntity, BossLoot.Fight {
    public static final String FLAG = "boss/ooze_regent";
    /** Its first Dissonant kill, for Gummed's first-kill drop (#2732). */
    public static final String DISSONANT_FLAG = FLAG + "/dissonant";
    static final float DRINK_AT = 0.5F, WAKE_AT = 0.25F;
    /** The pool's rim (its hops stay inside it), its leash, how far players count, and the Hollow seal. */
    static final double RIM = 14.0, LEASH = 20.0, PRESENT = 24.0, SEAL = 16.0;
    /** Ticks with every player out of its ground ({@link OozeGround#holds}) before it sinks and the fight resets. */
    static final int RESET = 100;
    /** After a reset, empty ticks until a weight-raised Regent is gone and leaves its weight at the pool's edge. */
    static final int GONE = 600;
    /** The Sounding Weight's line pays out, goes taut and tugs twice; then the pool heaves (ticks). */
    static final int LINE = 60, HEAVE = 40;
    /** The arena's radius from a weight is the island's top less 2, within these; its leash is rim + 4, its curtain rim + 1. */
    static final double RIM_LEAST = 12.0, RIM_MOST = 20.0, LEASH_PAST = 4.0, CURTAIN_PAST = 1.0;

    /** Its skin: the sky islands' gel or the earth islands' (the same UVs, {@code ooze_regent_earth}). */
    public enum Variant {
        SKY, EARTH;

        public static Variant of(int ordinal) {
            return ordinal == EARTH.ordinal() ? EARTH : SKY;
        }
    }

    private static final EntityDataAccessor<Float> AIM =
            SynchedEntityData.defineId(OozeRegentEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> BENEATH =
            SynchedEntityData.defineId(OozeRegentEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> VARIANT =
            SynchedEntityData.defineId(OozeRegentEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final OozeInside inside = new OozeInside(this);
    private final OozeCycle cycle = new OozeCycle(this);
    private final OozeDrink drink = new OozeDrink(this);
    private final GelFilm film = new GelFilm(this);
    private final OozeCorks corks = new OozeCorks(this);
    private final OozeTerrain terrain = new OozeTerrain(this);
    private final OozeGround ground = new OozeGround(this);
    /** Game time its nucleus is done waking (Dissonant's third phase): untouchable until then. */
    private long wakeUntil;
    private double rim = RIM;
    /** Ticks left of the weight's sounding before it rises (0: risen); whether a weight raised it. */
    private int sounding, gone;
    private boolean weighed;
    private @Nullable Leap hop;
    private int hopTick, hopIn = -1, shadowFor, empty;
    private @Nullable Player shadowOf;
    private double shadowRadius;
    private boolean woke, testing, still;
    /** Nucleus damage from inside since its Subsume marked someone, toward {@link OozeFinisher#SPIT_AT} (#3023). */
    private float struckInside;
    /**
     * Where its body is turning (a quarter) and where its pseudopods are reaching, both world yaw in degrees. It eases to
     * each at {@link #BODY_TURN} and {@link #AIM_TURN} degrees a tick instead of snapping, so it reads as a deliberate
     * turn, not a spin (Ian's playtest, 2026-12-11).
     */
    private float quarterTo = Float.NaN, aimTo = Float.NaN;
    /** Client: the aim drawn last tick and this tick, eased between by the frame (OozeRegentGeoModel). */
    private float aimO, aimNow;
    static final float BODY_TURN = 9.0F, AIM_TURN = 10.0F;

    public OozeRegentEntity(EntityType<? extends OozeRegentEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /**
     * Act 1's side boss, below the Tolling Ring's 1000 by the yardstick (README § Boss health), solo base. Its attack
     * damage is the Settle's landing, a quarter of an on-band player at level 10.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return OozeRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, this::inPlay));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIM, 0.0F);
        builder.define(BENEATH, false);
        builder.define(VARIANT, (byte) 0);
    }

    // ---- what its parts ask ----

    OozeInside inside() { return inside; }
    OozeCycle cycle() { return cycle; }
    GelFilm film() { return film; }
    OozeCorks corks() { return corks; }
    OozeTerrain terrain() { return terrain; }
    OozeGround ground() { return ground; }
    BossArena arena() { return arena; }
    ArenaSeal seal() { return seal; }

    /** Risen, awake and alive: its ground is a fight's (placed blocks soften). */
    boolean fighting() {
        return woke && sounding == 0 && isAlive() && !isDeadOrDying();
    }

    /** The arena's radius: its hops and the film's cap are measured inside it. */
    double rim() {
        return rim;
    }

    public Variant variant() {
        return Variant.of(entityData.get(VARIANT));
    }

    /** Its share {@code weight} of the Settle's blow (25% of an on-band player): the damage every attack scales. */
    float blow(float weight) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight;
    }

    /**
     * Raised by a Sounding Weight from the pool at {@code centre}: its arena that pool's island, {@code rim} out (held to
     * {@link #RIM_LEAST}-{@link #RIM_MOST}), its skin the island's. It waits hidden under the pool while the line pays
     * out and the pool heaves ({@link #LINE} + {@link #HEAVE} ticks), then rises.
     */
    public void sound(BlockPos centre, double rim, Variant variant) {
        arena.setCentre(centre);
        this.rim = Mth.clamp(rim, RIM_LEAST, RIM_MOST);
        arena.setLeash(this.rim + LEASH_PAST);
        seal.setRadius(this.rim + CURTAIN_PAST);
        entityData.set(VARIANT, (byte) variant.ordinal());
        weighed = true;
        sounding = LINE + HEAVE;
        setBeneath(true);
    }

    /** The aim bone's yaw (degrees, world): where its pseudopods reach, apart from the quarter its body faces. */
    public float aim() {
        return entityData.get(AIM);
    }

    /** Gone under the island in the Drink: hidden, untouchable. */
    public boolean beneath() {
        return entityData.get(BENEATH);
    }

    void setBeneath(boolean under) {
        entityData.set(BENEATH, under);
        setInvisible(under);
    }

    boolean alive() {
        return isAlive() && !drink.running();
    }

    /** True while it is in a hop's arc (the cycle holds its beats). */
    boolean flying() {
        return hop != null || hopIn >= 0 || drink.running();
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    Vec3 centre() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    /** {@code at}, pulled in to {@code margin} inside the rim, at its own height. */
    Vec3 inArena(Vec3 at, double margin) {
        Vec3 c = centre();
        Vec3 off = new Vec3(at.x - c.x, 0.0, at.z - c.z);
        double max = Math.max(0.0, rim - margin);
        if (off.length() > max) off = off.normalize().scale(max);
        return new Vec3(c.x + off.x, getY(), c.z + off.z);
    }

    /**
     * Turns its body toward the quarter that brings its front nearest {@code at}; it rests only on quarters, and gets
     * there at {@link #BODY_TURN} degrees a tick (a half turn in 20, inside the gape's 30-tick tell).
     */
    void faceQuarter(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        quarterTo = Math.round(want / 90.0F) * 90.0F;
        aimAt(at);
    }

    /** Its pseudopods reach toward {@code at}, easing there at {@link #AIM_TURN} degrees a tick. */
    void aimAt(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        aimTo = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Server, every tick: the body and the aim ease toward where they were sent. */
    private void tickTurn() {
        if (!Float.isNaN(quarterTo)) {
            float yaw = Mth.approachDegrees(getYRot(), quarterTo, BODY_TURN);
            if (Math.abs(Mth.wrapDegrees(yaw - quarterTo)) < 1.0E-3) {
                yaw = quarterTo;
                quarterTo = Float.NaN;
            }
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
        if (!Float.isNaN(aimTo)) {
            float aim = Mth.approachDegrees(entityData.get(AIM), aimTo, AIM_TURN);
            entityData.set(AIM, aim);
            if (Math.abs(Mth.wrapDegrees(aim - aimTo)) < 1.0E-3) aimTo = Float.NaN;
        }
    }

    /** Client: the aim drawn at {@code partial} of this tick. */
    public float aimDrawn(float partial) {
        return Mth.rotLerp(partial, aimO, aimNow);
    }

    /**
     * A slime has no neck and walks no way but its quarter: its body and head keep to its yaw always, here and on every
     * client, rather than vanilla's body control easing them after its motion between hops.
     */
    @Override
    protected float tickHeadTurn(float yRot, float animStep) {
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        return animStep;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            aimO = aimNow;
            aimNow = Mth.approachDegrees(aimNow, aim(), AIM_TURN * 1.5F); // a late sync never jumps either
        }
    }

    void gape(Gape gape) {
        level().broadcastEntityEvent(this, gape.event);
    }

    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    void windUp(int ticks, Runnable land) {
        windup(ticks, land);
    }

    /** A hop along {@code leap}, leaving the ground {@code delay} ticks from now (its crouch is the clip's). */
    void hopTo(Leap leap, int delay) {
        hop = leap;
        hopTick = 0;
        hopIn = Math.max(0, delay);
    }

    /** The Sky Slam's shadow rides on {@code target} for {@code ticks}, then locks (the cycle's windup takes over). */
    void followShadow(Player target, int ticks, double radius) {
        shadowOf = target;
        shadowFor = ticks;
        shadowRadius = radius;
    }

    /** In the fight: a playing player within the leash of the pool's centre, not of the Regent (#2655). */
    boolean inPlay(LivingEntity e) {
        double r = Math.max(PRESENT, rim + LEASH_PAST);
        return e instanceof Player p && p.isAlive() && !p.isSpectator() && !p.isCreative()
                && p.position().subtract(centre()).horizontalDistanceSqr() <= r * r;
    }

    /** The players in the fight ({@link #inPlay}), so one at the far rim counts however far the Regent is. */
    List<Player> present() {
        Vec3 c = centre();
        double r = Math.max(PRESENT, rim + LEASH_PAST);
        return level().getEntitiesOfClass(Player.class, new AABB(c, c).inflate(r, 12.0, r), this::inPlay);
    }

    /** Its loot's "per player" counts the fight from the pool, as {@link #present} does (#2730). */
    @Override
    public int fighters() { return present().size(); }

    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 8.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** A blow on {@code victim}: its share of the Settle's damage, and a throw along {@code away}. True when it landed. */
    boolean strike(LivingEntity victim, float weight, Vec3 away, double strength) {
        if (!victim.hurt(BossDamage.blow(this, "ooze_regent"), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (strength > 0.0 && flat.lengthSqr() > 1.0E-4) {
            victim.knockback(strength, -flat.x, -flat.z);
            victim.hurtMarked = true;
        }
        return true;
    }

    /** GameTests: raises it with no one near, so its faces can be opened and clenched by hand. */
    void wakeForTest() {
        woke = true;
        testing = true; // nobody near is no reason to reset
    }

    /** GameTests: it keeps its cycle still (no gapes, blows, corks or globs of its own), so a test drives it by hand. */
    void stillForTest() {
        still = true;
    }

    boolean drinking() {
        return drink.running();
    }

    // ---- its fight ----

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return beneath() || sounding > 0 || level().getGameTime() < wakeUntil || super.isInvulnerableTo(source);
    }

    /**
     * The nucleus is reached only from inside: a blow from outside meets the gel first, and the nucleus refuses it. While
     * its Subsume marks or holds, {@link OozeFinisher#SPIT_AT} of its health struck there from inside (the held player's
     * own blows, or a diver's) is its verb: it spits them out.
     */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        boolean nucleus = part instanceof BossPartEntity<?> box && OozeRig.NUCLEUS.equals(box.bone());
        if (nucleus && !inside.holds(source.getEntity())) return false;
        float before = getHealth();
        boolean hit = super.hurtPart(part, source, amount);
        if (hit && nucleus && finisher().busy()) {
            struckInside += Math.max(0.0F, before - getHealth());
            if (struckInside >= getMaxHealth() * OozeFinisher.SPIT_AT) finisher().free();
        }
        return hit;
    }

    /** No Subsume while it sounds, lies beneath, hops, drinks or wakes its nucleus. */
    @Override
    protected boolean canFinish() {
        return sounding == 0 && !beneath() && !flying() && level().getGameTime() >= wakeUntil && super.canFinish();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (arena.centre().equals(BlockPos.ZERO)) arena.setCentre(blockPosition()); // where it rose
        seal.anchorAt(centre()); // the Hollow curtain rings the pool, wherever it first takes a target (#2655)
        film.tick(level);
        if (sounding > 0) {
            tickSounding(level);
            return;
        }
        if (!woke) {
            if (present().isEmpty()) {
                if (weighed && ++gone >= GONE) leaveWeight(level);
                return;
            }
            gone = 0;
            reveal();
            woke = true;
        }
        if (revealing()) return;
        if (!finisher().busy()) struckInside = 0.0F;
        if (resetIfEmpty(level)) return;
        ground.tick(level);
        tickHop();
        tickShadow(level);
        tickTurn();
        if (drink.running()) {
            drink.tick(level);
            return;
        }
        inside.tick(level);
        float health = getHealth() / getMaxHealth();
        if (!windingUp() && phase() < 2 && health <= DRINK_AT) {
            setPhase(2);
            return;
        }
        if (!windingUp() && phase() == 2 && health <= WAKE_AT && Resonance.dissonant(level.getServer())) {
            setPhase(3);
            return;
        }
        if (!still && level.getGameTime() >= wakeUntil) cycle.tick(level); // held while the nucleus wakes
        if (tickCount % 20 == 0 && !windingUp()) {
            arena.pullHome(this);
        }
    }

    /** The weight's sounding, a tick on ({@link SoundingWeightItem#sounding}); at the end it rises. */
    private void tickSounding(ServerLevel level) {
        SoundingWeightItem.sounding(level, centre(), LINE + HEAVE - sounding--);
        if (sounding == 0) setBeneath(false); // it rises: the reveal (the summon clip) runs once a player is near
    }

    /** Nobody came back: it sinks for good, and the weight lies at the pool's edge, so a wipe never costs the summon. */
    private void leaveWeight(ServerLevel level) {
        Vec3 edge = centre().add(4.0, 0.5, 0.0);
        level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, edge.x, edge.y, edge.z,
                new net.minecraft.world.item.ItemStack(OozeRegistry.SOUNDING_WEIGHT.get())));
        clearUp(level);
        corks.dissolve(level);
        discard();
    }

    /** The fight is over (a win, a reset, a discard): everyone out, the film up, the island put back, items returned. */
    private void clearUp(ServerLevel level) {
        inside.release(level);
        film.clear(level);
        terrain.restore(level);
        ground.end(level);
    }

    private void tickHop() {
        if (hop == null) return;
        if (hopIn > 0) {
            hopIn--;
            return;
        }
        hopIn = -1;
        hop.carry(this, ++hopTick);
        if (hopTick >= hop.ticks()) {
            Leap.release(this);
            hop = null;
        }
    }

    private void tickShadow(ServerLevel level) {
        if (shadowOf == null) return;
        if (--shadowFor < 0 || !shadowOf.isAlive()) {
            shadowOf = null;
            return;
        }
        aimAt(shadowOf.position());
        new GroundMark(shadowOf.position(), shadowRadius, OozeRig.SHADOW).draw(level, 0.3);
    }

    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        BossImpact.shake(level, position(), 30.0, 0.5F, 16);
        if (to == 2) {
            director().clear();
            drink.start(level);
        }
        if (to == 3) {
            wakeUntil = level.getGameTime() + OozeRig.WAKE_TICKS; // untouchable while the nucleus wakes
            cycle.wake(level);
        }
    }

    private boolean resetIfEmpty(ServerLevel level) {
        empty = !ground.anyIn(level) && !testing ? empty + 1 : 0;
        if (empty < RESET) return false;
        empty = 0;
        clearUp(level);
        corks.dissolve(level);
        director().clear();
        if (hop != null) Leap.release(this);
        hop = null;
        hopIn = -1;
        setBeneath(false);
        setHealth(getMaxHealth());
        setPhase(1);
        cycle.restart();
        Vec3 c = centre();
        setPos(c.x, c.y, c.z);
        woke = false;
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(OozeRig.fx(OozeRig.P_SPARK), at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.1);
            reel(10);
        }
    }

    /** The rise: the still pool bulges, a dome of gel climbs out of it and stacks into three tiers under its crown. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (level() instanceof ServerLevel level) OozeRig.sound(level, position(), "rise", 2.5F, 0.6F);
        if (ticks < OozeRig.SUMMON_TICKS) windup(OozeRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            clearUp(server);
            corks.pacify();
            OozeRig.sound(server, position(), "death", 3.0F, 0.5F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            if (Resonance.dissonant(server.getServer())) FoundryData.get(server.getServer()).setFlag(DISSONANT_FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.ooze_regent.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            clearUp(server);
            if (!isDeadOrDying()) corks.dissolve(server);
        }
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return OozeRig.DEATH_TICKS;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return OozeRig.soundEvent("squelch");
    }

    /** None of vanilla's: its death cue plays from {@link #die} and its death clip. */
    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!OozeRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.0, 4.0, 3.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        cycle.save(tag);
        film.save(tag);
        terrain.save(tag);
        ground.save(tag);
        tag.putBoolean("Woke", woke);
        tag.putDouble("Rim", rim);
        tag.putByte("Variant", entityData.get(VARIANT));
        tag.putBoolean("Weighed", weighed);
        tag.putInt("Sounding", sounding);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        cycle.load(tag);
        film.load(tag);
        terrain.load(tag);
        ground.load(tag);
        woke = tag.getBoolean("Woke");
        if (tag.contains("Rim")) rim = Mth.clamp(tag.getDouble("Rim"), RIM_LEAST, RIM_MOST);
        entityData.set(VARIANT, tag.getByte("Variant"));
        weighed = tag.getBoolean("Weighed");
        if (weighed) seal.setRadius(rim + CURTAIN_PAST); // the leash comes back with the arena
        sounding = tag.getInt("Sounding");
        Leap.release(this); // a hop or a Drink is not saved: it stands where it was
        setBeneath(sounding > 0);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        OozeRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** Its passives: its row of docs/bosses/wreck-and-passives.md (#2717). */
    @Override
    protected List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return com.cybersicilian.exile_frontier.boss.passive.PassiveRows.oozeRegent(this);
    }
}
