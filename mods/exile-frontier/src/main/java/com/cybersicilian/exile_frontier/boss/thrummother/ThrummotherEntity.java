package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrumRig.Act;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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

/**
 * The Thrummother (docs/bosses/04-thrummother.md): Act 2's side boss beside the Splinter Matriarch, the hive queen
 * of the Waxen Hollow, with a cathedral of old comb grown over her back and a Starfall shard humming in it. Her verb is
 * the group's: <b>read her dance</b> ({@link ThrumDance}), a spoke and a count of buzzes that say where the swarm
 * lands. She charges down lanes that never move ({@link ThrumCharge}), thrums anyone who camps her and pipes up her
 * guards ({@link GuardDroneEntity}); her sequencer runs one tell at a time ({@link ThrumAttacks}).
 *
 * <p>At half health comes the Swarming ({@link #SWARMING}): her coat of bees covers her and takes no damage, the royal
 * cells on her back crack, the swarm boils into the dome, honey pours round band 4 ({@link ThrumFlood}) and the
 * curtain stands on spoke 0 ({@link ThrumCurtains}); she comes out of it faster, and the curtain turns from then on. A
 * Dissonant world's third phase, the Cluster ({@link #CLUSTER}), stands a second curtain opposite and floods band 3's
 * outer half; a Hollow world's queen dances where you dodged twice ({@link ThrumHabits}). No player takes two hits of
 * 20% or more within {@link #BIG_GRACE} ticks of each other.
 *
 * <p>Her home is the Royal Chamber ({@link RoyalChamber}, #2580): the Uncapping Knife opens its Sealed Royal Comb and
 * she crawls out to fight on its dial, where smoke pots calm her bees, the Swarming dims the dome, her honey turns the
 * royal wax and the door fills with soft wax ({@link ThrumChamber}); a reset sends her back into the comb. The spawn
 * egg still wakes her anywhere, the arena's centre where she woke, with the danced spoke drawn on the floor and her
 * honey only a state of the dial.
 */
public class ThrummotherEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/thrummother";
    static final float SWARM_AT = 0.5F;
    /** The chamber's wall (she never passes it), how far players count, the leash and the Hollow seal. */
    static final double WALL = 16.0, PRESENT = 24.0, LEASH = 16.0, SEAL = 18.0, FLOOR = 4.0;
    static final int SWARMING = 100, RESET = 200, CLUSTER = 40, BIG_GRACE = 20;
    static final float CLUSTER_AT = 0.25F, BIG_HIT = 0.2F;

    private static final EntityDataAccessor<Boolean> FLYING =
            SynchedEntityData.defineId(ThrummotherEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> GLOW =
            SynchedEntityData.defineId(ThrummotherEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> HOT =
            SynchedEntityData.defineId(ThrummotherEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final ThrumDance dance = new ThrumDance(this);
    private final ThrumCharge charge = new ThrumCharge(this);
    private final ThrumAttacks attacks = new ThrumAttacks(this);
    private final ThrumCurtains curtains = new ThrumCurtains(this);
    private final ThrumFlood flood = new ThrumFlood(this);
    private final ThrumHabits habits = new ThrumHabits();
    private final ThrumChamber chamber = new ThrumChamber(this);
    private final ThrumHeat heat = new ThrumHeat(this);
    /** When each player last took a hit of 20% or more from her (game time). */
    private final Map<UUID, Long> bigHits = new HashMap<>();
    private @Nullable Resonance.Mode testMode;
    private int cluster = -1, clusterSpoke;
    private @Nullable Leap hop;
    private int hopTick, swarming = -1, empty, glowFor;
    private boolean woke, testing;

    public ThrummotherEntity(EntityType<? extends ThrummotherEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /**
     * Act 2's side boss, between the Ooze Regent (900) and the Matriarch (1150) by the yardstick (README § Boss
     * health), solo base; the plan's 160 predates it. Her attack damage is a charge, 30% of an on-band player at
     * level 18.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1050.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 7.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return ThrumRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLYING, false);
        builder.define(GLOW, 0.35F);
        builder.define(HOT, false);
    }

    // ---- what her parts ask ----

    ThrumDance dance() {
        return dance;
    }

    ThrumCharge charge() {
        return charge;
    }

    ThrumCurtains curtains() {
        return curtains;
    }

    ThrumFlood flood() {
        return flood;
    }

    ThrumHabits habits() {
        return habits;
    }

    ThrumChamber chamber() {
        return chamber;
    }

    ThrumHeat heat() {
        return heat;
    }

    ThrumAttacks attacks() {
        return attacks;
    }

    /** Whether she has woken (a player came near since she came out or reset). */
    boolean awake() {
        return woke;
    }

    /** The world's Resonance, or the one a GameTest set on her. */
    private Resonance.Mode mode() {
        return testMode != null ? testMode : Resonance.mode(level().getServer());
    }

    boolean dissonant() {
        return mode().compareTo(Resonance.Mode.DISSONANT) >= 0;
    }

    boolean hollow() {
        return mode() == Resonance.Mode.HOLLOW;
    }

    /** Wings blurred: a charge, a flight home. */
    public boolean flying() {
        return entityData.get(FLYING);
    }

    /** Her glow layer's strength: 0.35 at rest, 1 on a buzz, rising over a Thrum's charge. */
    public float glow() {
        return entityData.get(GLOW);
    }

    void pulseGlow() {
        entityData.set(GLOW, 1.0F);
        glowFor = 6;
    }

    void chargeGlow(float share) {
        entityData.set(GLOW, Mth.clamp(0.35F + 0.65F * share, 0.35F, 1.0F));
        glowFor = 2;
    }

    /** A heat dance runs or a heat ball is up (#2651): her glow turns orange. */
    public boolean hot() {
        return entityData.get(HOT);
    }

    public boolean swarmingNow() {
        return swarming >= 0;
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    Vec3 centre() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    boolean onDanceFloor() {
        Vec3 c = centre();
        return Math.hypot(getX() - c.x, getZ() - c.z) <= FLOOR - 1.0;
    }

    /** Back to the dance floor on the wing. */
    void flyHome() {
        if (hop != null) return;
        Vec3 c = centre();
        hop = Leap.hop(position(), new Vec3(c.x, getY(), c.z));
        hopTick = 0;
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 8.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** Her mark: her target if it is still in the chamber, else the nearest player. */
    @Nullable Player target() {
        if (getTarget() instanceof Player p && p.isAlive() && p.distanceTo(this) <= PRESENT) return p;
        return players(PRESENT).stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(this))).orElse(null);
    }

    int guards() {
        return level().getEntitiesOfClass(GuardDroneEntity.class, getBoundingBox().inflate(PRESENT * 2),
                d -> d.isAlive() && d.serves(this)).size();
    }

    /** 4 for four in phase one (3 in phase two), 2 solo, 6 for eight. */
    int guardCap() {
        int n = players(PRESENT).size();
        if (n <= 1) return 2;
        int base = phase() >= 2 ? 3 : 4;
        return Mth.clamp(base + (n - 4) / 2, 2, 6);
    }

    /**
     * A blow on {@code victim}: its share of a charge, and a throw along {@code away}. True when it landed. A blow of
     * 20% or more within {@link #BIG_GRACE} ticks of the last one on them is held back (§ Attacks: grace).
     */
    boolean strike(LivingEntity victim, float weight, Vec3 away, double strength) {
        return strike(victim, "thrummother", weight, away, strength);
    }

    /** As {@link #strike(LivingEntity, float, Vec3, double)}, as the named blow {@code blow} (its damage type, #1483). */
    boolean strike(LivingEntity victim, String blow, float weight, Vec3 away, double strength) {
        float amount = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight;
        boolean big = amount >= victim.getMaxHealth() * BIG_HIT;
        long now = level().getGameTime();
        if (big && bigHits.getOrDefault(victim.getUUID(), Long.MIN_VALUE) + BIG_GRACE > now) return false;
        if (!victim.hurt(BossDamage.blow(this, blow), amount)) return false;
        if (big) bigHits.put(victim.getUUID(), now);
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (strength > 0.0 && flat.lengthSqr() > 1.0E-4) {
            victim.knockback(strength, -flat.x, -flat.z);
            victim.hurtMarked = true;
        }
        return true;
    }

    /** GameTests: wakes her with no one near, so a dance can be run by hand. */
    void wakeForTest() {
        woke = true;
        testing = true;
    }

    /** GameTests: fights as if the world were in {@code mode}, leaving the world's own alone. */
    void resonanceForTest(Resonance.Mode mode) {
        testMode = mode;
    }

    // ---- her fight ----

    /** Under her coat of bees in the Swarming, nothing reaches her. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return swarming >= 0 || super.isInvulnerableTo(source);
    }

    /**
     * No Heat Ball under her coat of bees, in her cluster, on the wing, mid-dance or mid-charge, or with a heat ball
     * already up ({@link ThrumFinisher}).
     */
    @Override
    protected boolean canFinish() {
        return woke && swarming < 0 && cluster < 0 && hop == null && !flying() && !dance.running() && !charge.running()
                && !heat.up() && super.canFinish();
    }

    /** A player's blow on her while she dances her finisher's count throws it: the swarm scatters off who it balled. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && heat.counting() && source.getEntity() instanceof Player) finisher().free();
        return hit;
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
        if (arena.centre().equals(BlockPos.ZERO)) arena.setCentre(blockPosition()); // where she woke
        if (!woke) {
            if (players(PRESENT).isEmpty()) return;
            reveal();
            woke = true;
            chamber.wake(level); // the door fills with soft wax
        }
        if (revealing()) return;
        if (resetIfEmpty(level)) return;
        if (glowFor > 0 && --glowFor == 0) entityData.set(GLOW, 0.35F);
        tickHop();
        curtains.tick(level);
        flood.tick(level);
        chamber.tick(level);
        heat.tick(level);
        heat.finishing(level);
        entityData.set(HOT, heat.up() || heat.counting() || dance.running() && dance.heat());
        if (swarming >= 0) {
            tickSwarming(level);
            return;
        }
        if (cluster >= 0) {
            tickCluster(level);
            return;
        }
        if (phase() >= 2 && !curtains.up()) restoreCurtains(level); // loaded mid-fight: the curtains stand again
        dance.tick(level);
        charge.tick(level);
        if (!attacks.busy() && phase() < 2 && getHealth() / getMaxHealth() <= SWARM_AT) {
            setPhase(2);
            return;
        }
        if (!attacks.busy() && phase() == 2 && dissonant() && getHealth() / getMaxHealth() <= CLUSTER_AT) {
            setPhase(3);
            return;
        }
        attacks.tick(level);
        entityData.set(FLYING, charge.flying() || hop != null);
        if (attacks.busy() || hop != null) return;
        Player target = target();
        if (target != null) face(target.position());
    }

    private void tickHop() {
        if (hop == null) return;
        hop.carry(this, ++hopTick);
        if (hopTick >= hop.ticks()) {
            Leap.release(this);
            hop = null;
        }
    }

    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level) || to < 2) return;
        dance.stop();
        charge.stop();
        director().clear();
        if (to == 3) { // the Cluster: she pipes, and bees rain on the spoke opposite the curtain
            cluster = 0;
            clusterSpoke = curtains.up() ? (int) Math.round(curtains.all().get(0).angle / 30.0) + 6 : 6;
            act(Act.PIPE);
            ThrumRig.sound(level, position(), "pipe", 4.0F, 1.4F);
            return;
        }
        swarming = 0;
        act(Act.SWARMING);
        ThrumRig.sound(level, position(), "pipe", 4.0F, 1.8F); // the loudest sound in the fight
    }

    /** The Swarming's 100 ticks (§ The memorable moment): the pipe, the coat, the cells crack, the swarm into the dome. */
    private void tickSwarming(ServerLevel level) {
        Vec3 c = centre();
        if (swarming < 20) {
            level.sendParticles(ThrumRig.fx(ThrumRig.P_SWARM), getX(), getY() + 1.5, getZ(), 20, 1.6, 1.0, 1.6, 0.02);
        } else if (swarming < 60) {
            if (swarming == 40) ThrumRig.sound(level, position(), "swarming", 3.0F, 0.6F);
            if (swarming == 20) chamber.lights(level, true); // the swarm covers the dome's lights: 12 to 4
            level.sendParticles(ThrumRig.fx(ThrumRig.P_SWARM), getX(), getY() + 2.5, getZ(), 30, 1.0, 3.0, 1.0, 0.15);
        } else if (swarming >= 80) {
            Vec3 north = c.add(ThrumDance.along(0).scale(10.0));
            level.sendParticles(ThrumRig.fx(ThrumRig.P_SWARM), north.x, north.y + 4.0, north.z, 30, 1.5, 4.0, 1.5, 0.05);
        }
        if (swarming >= 30 && swarming <= 90 && swarming % 10 == 0) { // honey round band 4, both ways from spoke 0
            int k = (swarming - 30) / 10;
            flood.flood(level, ThrumDance.BANDS, k);
            flood.flood(level, ThrumDance.BANDS, -k);
            Vec3 front = c.add(ThrumDance.along(k).scale(14.0));
            ThrumRig.sound(level, front, "honey", 1.5F, 0.7F);
        }
        if (swarming == 80) curtains.raise(level, 0, SWARMING - 80); // bees rain on spoke 0, and the curtain stands
        if (swarming % 10 == 0) BossImpact.shake(level, position(), 30.0, 0.25F, 10);
        if (++swarming >= SWARMING) {
            swarming = -1;
            attacks.restart();
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(0.3);
        }
    }

    /** The Cluster's 40 ticks: bees rain on the spoke opposite, then a second curtain stands there and band 3 floods. */
    private void tickCluster(ServerLevel level) {
        Vec3 at = centre().add(ThrumDance.along(clusterSpoke).scale(10.0));
        level.sendParticles(ThrumRig.fx(ThrumRig.P_SWARM), at.x, at.y + 4.0, at.z, 30, 1.5, 4.0, 1.5, 0.05);
        if (++cluster < CLUSTER) return;
        cluster = -1;
        if (curtains.up()) {
            ThrumCurtains.Curtain first = curtains.all().get(0);
            ThrumCurtains.Curtain second = curtains.raise(level, first.angle / 30.0 + 6.0, 0); // both turn together
            second.dir = first.dir;
            second.gapBand = first.nextGap();
        } else {
            curtains.raise(level, clusterSpoke, 0);
        }
        for (int s = 0; s < ThrumDance.SPOKES; s++) flood.flood(level, 3, s);
        attacks.restart();
    }

    /** A queen loaded past her Swarming has no curtains (they aren't saved): they stand again where the dial begins. */
    private void restoreCurtains(ServerLevel level) {
        curtains.raise(level, 0, 0);
        if (phase() >= 3) curtains.raise(level, 6, 0);
    }

    /** Her curtains come down and her honey drains: her reset, her death, her leaving the world. */
    private void clearArena(ServerLevel level) {
        curtains.clear();
        flood.dry(level);
        habits.clear();
        heat.end(level);
        bigHits.clear();
        cluster = -1;
    }

    /** Unloaded, she keeps her chamber's blocks as they are (they're saved with her); killed or discarded, it ends. */
    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel level) {
            clearArena(level);
            if (reason.shouldDestroy()) chamber.end(level);
        }
        super.remove(reason);
    }

    private boolean resetIfEmpty(ServerLevel level) {
        empty = players(PRESENT).isEmpty() && !testing ? empty + 1 : 0;
        if (empty < RESET) return false;
        empty = 0;
        dance.stop();
        charge.stop();
        if (hop != null) Leap.release(this);
        hop = null;
        swarming = -1;
        clearArena(level);
        director().clear();
        attacks.restart();
        level.getEntitiesOfClass(GuardDroneEntity.class, getBoundingBox().inflate(PRESENT * 2), d -> d.serves(this))
                .forEach(GuardDroneEntity::discard);
        if (chamber.on()) { // she climbs back into the royal comb, and it seals behind her; the arena resets later
            chamber.retreat(level);
            discard();
            return true;
        }
        setHealth(getMaxHealth());
        ThrumRig.LIMBS.regrow(this, parts()); // her legs grow back with her health
        setPhase(1);
        Vec3 c = centre();
        setPos(c.x, c.y, c.z);
        woke = false;
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ThrumRig.fx(ThrumRig.P_WAX), at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.1);
            reel(10);
            // A leg off while she stands on the comb with nothing else playing: she flinches onto the stump.
            if (ThrumRig.LIMBS.loss(zone) != null && canFinish()) act(Act.STAGGER);
        }
    }

    /** She crawls out over the royal comb's lip, wings tight, and shakes them out. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (level() instanceof ServerLevel level) ThrumRig.sound(level, position(), "wake", 2.5F, 0.8F);
        if (ticks < ThrumRig.SUMMON_TICKS) windup(ThrumRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        charge.stop();
        if (level() instanceof ServerLevel server) {
            clearArena(server);
            chamber.end(server); // the comb seals again: the knife can wake her another day
            server.getEntitiesOfClass(GuardDroneEntity.class, getBoundingBox().inflate(PRESENT * 2), d -> d.serves(this))
                    .forEach(d -> d.kill());
            ThrumRig.sound(server, position(), "death", 3.0F, 0.5F);
            if (dissonant()) spawnAtLocation(ThrumRegistry.QUEENS_PIPE.get()); // Piping, Dissonant kills only (#2651)
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.thrummother.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return ThrumRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!ThrumRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 2.0, 4.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        attacks.save(tag);
        flood.save(tag);
        chamber.save(tag);
        tag.putBoolean("Woke", woke);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        attacks.load(tag);
        flood.load(tag);
        chamber.load(tag);
        woke = tag.getBoolean("Woke");
        Leap.release(this); // a charge or a flight is not saved: she stands where she was
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        ThrumRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** Its passives: its row of docs/bosses/wreck-and-passives.md (#2717). */
    /** The hive's round at rest (#2717): four posts on the comb, {@value #ROUND} blocks out from the dial's centre. */
    private static final int ROUND = 5;

    private List<BlockPos> combPosts() {
        BlockPos c = arena.centre();
        if (c.equals(BlockPos.ZERO)) return List.of();
        return List.of(c.offset(ROUND, 0, 0), c.offset(0, 0, ROUND), c.offset(-ROUND, 0, 0), c.offset(0, 0, -ROUND));
    }

    @Override
    protected List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return com.cybersicilian.exile_frontier.boss.passive.PassiveRows.thrummother(this, this::combPosts);
    }
}
