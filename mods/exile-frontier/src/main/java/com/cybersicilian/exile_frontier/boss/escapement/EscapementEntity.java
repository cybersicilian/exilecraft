package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.TimeStop;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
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
 * The Escapement (docs/bosses/16-escapement.md): the Gearward's walking longcase clock, ten blocks tall, its escape
 * wheel on its back like a halo and garnet-tipped anchors for hands. Its verb is <b>walk the stopped moment</b>: it
 * stops time, and whatever was in flight hangs where it was until the clock lets go.
 *
 * <p>Slice 1 (#3103, not compiled): the body, its parts ({@link EscapementRig#PARTS}), its clips and cues, its climb
 * for the omen, its finisher Stopped ({@link EscapementFinisher}), and phase one, the Going Train
 * ({@link EscapementAttacks}: the Pallet Strike, the Tooth Fan of its own {@link EscapementTooth}s, the Winding Step,
 * and the frozen Lock, in which it stands still with everything it threw and banks the hits it takes).
 *
 * <p>Slice 2 (#3144, not compiled): the arena-wide time lock ({@link TimeStop}), the walking lock's Set Strikes and
 * the Tooth Rain ({@link EscapementSetPieces}, with the way-out rule), the Great Dial's turning rings, falling outer
 * ring and catch ({@link GreatDial}), the two transitions as scenes (the Stopped Moment at 65%, the mainspring's snap
 * at 30%: each a lock in which nothing reaches it), the Winders ({@link EscapementWinders}), the mounted third phase
 * with its hands ({@link EscapementHands}) and the Striking Hour at 15% ({@link EscapementHour}), and Hollow's mark on
 * whoever banked the most.
 *
 * <p>The leftovers (#3453, not compiled): Dissonant's fourth phase, the Split Second at 12% ({@link EscapementSplit});
 * the placed-block rule at a lock's start ({@link EscapementPlaced}); and its summon, the Winding Key wound in the
 * dial's keyhole ({@link WindingKeyItem}, {@link DialKeyholeBlock}).
 */
public class EscapementEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/escapement";
    /** Health shares where phase two (the Stopped Moment) and phase three (the mainspring snaps) start. */
    static final float STRIKING_AT = 0.65F, OVERWOUND_AT = 0.30F;
    /** The Great Dial: its radius, its leash and the Hollow seal. */
    static final double LEASH = 24.0, SEAL = 26.0, PRESENT = 32.0;
    static final int RESET = 200;
    /** Its walk, blocks a tick (the plan's 0.18), and its turn toward its mark, degrees a tick. */
    static final double WALK = 0.18;
    private static final float TURN = 5.0F;
    /** Banked hits land at release times this, never more than this share of its max health a lock. */
    static final float BANK_RATE = 1.25F, BANK_CAP = 0.02F, HOUR_BANK_CAP = 0.04F;
    /** The scenes a lock may be: none, the Stopped Moment, the mainspring's snap, the Striking Hour. */
    static final int NO_SCENE = 0, STOPPED_MOMENT = 1, SNAP = 2, STRIKING_HOUR = 3;
    /** The snap's lock: the seams glow, the twelve segments fall, then it mounts the arbor ({@link #MOUNT} ticks). */
    static final int MOUNT = 80, SNAP_TICKS = GreatDial.GLOW + GreatDial.SEGMENTS * GreatDial.FALL_EVERY + MOUNT;
    /** Every tooth on the wheel. */
    static final int ALL_TEETH = (1 << EscapementRig.TEETH) - 1;

    /** Its blows, each its own damage type ({@code exile_frontier:escapement_<name>}), for the death message. */
    enum Blow {
        PALLET, TOOTH, STEP, SET, RAIN, HAND, HOUR;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("escapement_" + name().toLowerCase(Locale.ROOT)));
    }

    /** 0 running, 1 a frozen lock (it stands still with everything else), 2 a lock it moves in (phases 2 and 3). */
    private static final EntityDataAccessor<Byte> LOCK =
            SynchedEntityData.defineId(EscapementEntity.class, EntityDataSerializers.BYTE);
    /** The teeth still on its wheel, a bit each ({@code tooth_0} the lowest); a thrown one is hidden. */
    private static final EntityDataAccessor<Integer> TEETH =
            SynchedEntityData.defineId(EscapementEntity.class, EntityDataSerializers.INT);
    /** How full its mainspring is with banked hits, 0 to 100: the bob glows brighter as it fills. */
    private static final EntityDataAccessor<Byte> BANKED =
            SynchedEntityData.defineId(EscapementEntity.class, EntityDataSerializers.BYTE);
    /** The dial's state, a bit each: 1 its rings turn, 2 the clock is mounted on the arbor. */
    private static final EntityDataAccessor<Byte> DIAL =
            SynchedEntityData.defineId(EscapementEntity.class, EntityDataSerializers.BYTE);
    /** The dial's centre (the arbor), for the clients' ring carry; {@link BlockPos#ZERO}, none. */
    private static final EntityDataAccessor<BlockPos> CENTRE =
            SynchedEntityData.defineId(EscapementEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final int TURNING = 1, MOUNTED = 2;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final EscapementAttacks attacks = new EscapementAttacks(this);
    private final EscapementSetPieces setPieces = new EscapementSetPieces(this);
    private final GreatDial dial = new GreatDial();
    private final EscapementHands hands = new EscapementHands(this);
    private final EscapementHour hour = new EscapementHour(this);
    private final EscapementWinders winders = new EscapementWinders(this);
    private final EscapementSplit split = new EscapementSplit(this);
    private final EscapementPlaced.Note placed = new EscapementPlaced.Note();
    /** What each player banked in this lock; who banked the most in the last one (Hollow's mark, the Stopped Moment). */
    private final Map<UUID, Float> bankBy = new HashMap<>();
    private @Nullable UUID lastTop;
    /** Which scene the lock it is in plays, and whether the Striking Hour has been. */
    private int scene;
    private boolean struckHour;
    private int empty;
    /** Ticks left in the lock it is in, and the damage it has banked in it. */
    private int locked;
    private float bank;
    /** Ticks its escape wheel has run (both sides; it stands still while frozen). The client turns the wheel by it. */
    private int running;

    public EscapementEntity(EntityType<? extends EscapementEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_12, SEAL);
    }

    /**
     * Act 10's Reach boss, level 90, set as flat numbers until the first playtest: above the Selenarch's 4500. Its
     * attack damage is the Pallet Strike's (30% of an on-band player's health), the unit its other blows are weighed in.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40500.0)
                .add(Attributes.ARMOR, 14.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.STEP_HEIGHT, 1.5)
                .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return EscapementRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOCK, (byte) 0);
        builder.define(TEETH, ALL_TEETH);
        builder.define(BANKED, (byte) 0);
        builder.define(DIAL, (byte) 0);
        builder.define(CENTRE, BlockPos.ZERO);
    }

    // ---- what its parts ask ----

    /** Client and server: frozen in a lock (its pendulum stopped dead, its blows held). */
    public boolean frozen() {
        return entityData.get(LOCK) == 1;
    }

    /** Client: ticks its escape wheel has run, which steps it a tooth a second (EscapementGeoModel). */
    public int running() {
        return running;
    }

    @Override
    public void tick() {
        super.tick();
        if (!frozen() && isAlive()) running++;
        if (isAlive()) dial.carry(this); // whoever stands on a turning ring goes round with it
    }

    /** Both sides: in a lock of either kind (the rings' clutches are open). */
    public boolean locking() {
        return entityData.get(LOCK) != 0;
    }

    /** Both sides: the inner and middle rings turn (from the Stopped Moment to the mainspring's snap). */
    public boolean ringsTurning() {
        return (entityData.get(DIAL) & TURNING) != 0;
    }

    /** Both sides: mounted on the arbor (phase three): it does not walk. */
    public boolean mounted() {
        return (entityData.get(DIAL) & MOUNTED) != 0;
    }

    private void setDial(int bit, boolean on) {
        byte was = entityData.get(DIAL);
        entityData.set(DIAL, (byte) (on ? was | bit : was & ~bit));
    }

    /** Both sides: the arbor's foot, the dial's centre; null with no dial (spawned from an egg). */
    @Nullable Vec3 dialCentre() {
        BlockPos c = entityData.get(CENTRE);
        return c.equals(BlockPos.ZERO) ? null : Vec3.atBottomCenterOf(c);
    }

    GreatDial dial() {
        return dial;
    }

    EscapementHands hands() {
        return hands;
    }

    int scene() {
        return scene;
    }

    /** Dissonant's Split Second: one half of the dial stopped, the other running. */
    EscapementSplit split() {
        return split;
    }

    /** What players have placed on its dial since it was wound: all of it breaks when a lock starts. */
    EscapementPlaced.Note placed() {
        return placed;
    }

    /** Client: whether tooth {@code i} is still on its wheel. */
    public boolean hasTooth(int i) {
        return (entityData.get(TEETH) & (1 << i)) != 0;
    }

    /** Client: how full its mainspring is, 0 to 1. */
    public float banked() {
        return entityData.get(BANKED) / 100.0F;
    }

    int teeth() {
        return Integer.bitCount(entityData.get(TEETH));
    }

    /** Takes {@code n} teeth off the wheel, from 12 o'clock on; returns how many it had. */
    int throwTeeth(int n) {
        int mask = entityData.get(TEETH), taken = 0;
        for (int i = 0; i < EscapementRig.TEETH && taken < n; i++) {
            if ((mask & (1 << i)) != 0) {
                mask &= ~(1 << i);
                taken++;
            }
        }
        entityData.set(TEETH, mask);
        return taken;
    }

    void reseatTeeth() {
        entityData.set(TEETH, ALL_TEETH);
    }

    BossArena arena() {
        return arena;
    }

    EscapementAttacks attacks() {
        return attacks;
    }

    /** Busy: winding a blow, lunging or frozen. */
    boolean busy() {
        return windingUp() || locked > 0 || attacks.lunging();
    }

    Vec3 home() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
        entityData.set(CENTRE, centre);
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

    /** Plays one of its clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    /** Players in the fight within {@code radius}. */
    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 8.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** A blow on {@code victim}: its share of the Pallet Strike's damage, thrown {@code back} blocks. */
    boolean strike(LivingEntity victim, Blow blow, float weight, double back) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        if (back > 0.0) {
            Vec3 away = victim.position().subtract(position()).multiply(1.0, 0.0, 1.0).normalize();
            victim.setDeltaMovement(away.scale(back * 0.4).add(0.0, 0.45, 0.0));
            victim.hurtMarked = true;
        }
        return true;
    }

    // ---- the lock ----

    /**
     * Stops time on the dial for {@code ticks} ({@link TimeStop}: everything but players and itself holds still), and
     * banks the hits it takes. {@code moving}, it goes on through the lock (phases 2 and 3); otherwise it stands frozen
     * with its blows held. {@code lays} is what it lays to land at release ({@link EscapementSetPieces}): 2 Set Strikes,
     * 3 Tooth Rain, anything else nothing. The first piece goes to whoever banked the most in the last lock when this
     * is the Stopped Moment, and in Hollow always.
     */
    void lock(int ticks, boolean moving, int lays) {
        locked = ticks;
        bank = 0.0F;
        bankBy.clear();
        entityData.set(LOCK, (byte) (moving ? 2 : 1));
        if (level() instanceof ServerLevel server) {
            placed.breakAll(server); // the stopped moment holds only the clock's own parts
            TimeStop.stop(server, this, home(), LEASH + 2.0, ticks, EscapementRig.fx(EscapementRig.P_TRACE));
        }
        boolean marks = scene == STOPPED_MOMENT || Resonance.hollow(level().getServer());
        setPieces.begin(ticks, lays, marks ? lastTop : null);
        entityData.set(BANKED, (byte) 0);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
    }

    private void tickLock(ServerLevel level) {
        if (scene == SNAP) { // it walks to the hub while the outer ring falls, then climbs onto the arbor
            if (locked > MOUNT) {
                if (tickCount % 10 == 0 && position().distanceTo(home()) > 1.5) {
                    getNavigation().moveTo(home().x, home().y, home().z, WALK / 0.3 * 2.0);
                }
            } else if (locked == MOUNT) {
                getNavigation().stop();
                setPos(home().x, home().y, home().z);
                act(Act.MOUNT_ARBOR);
            }
        }
        int left = --locked;
        if (left > 20 && left % 40 == 0) EscapementRig.sound(level, home(), EscapementRig.S_STOPPED, 2.0F, 1.0F); // the held hum
        if (left == 20 || left == 10 || left == 0) {
            EscapementRig.sound(level, position(), EscapementRig.S_TOCK, 3.0F, left == 0 ? 1.2F : left == 10 ? 1.0F : 0.85F);
        }
        if (left > 0) return;
        entityData.set(LOCK, (byte) 0);
        TimeStop.release(this);
        setPieces.release(level);
        hour.release();
        act(Act.LOCK_RELEASE);
        EscapementRig.sound(level, position(), EscapementRig.S_RELEASE, 3.0F, 1.0F);
        reseatTeeth(); // the wheel winds back to full while it is stopped (slice 1's default)
        int was = scene;
        scene = NO_SCENE;
        lastTop = bankBy.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        bankBy.clear();
        if (was == STOPPED_MOMENT) { // the rings turn for the first time
            setDial(TURNING, true);
            EscapementRig.sound(level, home(), EscapementRig.S_RING_TURN, 4.0F, 1.0F);
        } else if (was == SNAP) { // mounted on the arbor, and the two great hands rise at 12
            setDial(MOUNTED, true);
            hands.rise();
            EscapementRig.sound(level, home(), EscapementRig.S_HAND_SWEEP, 4.0F, 0.7F);
        } else if (was == NO_SCENE) {
            winders.afterLock(level);
        }
        float cap = getMaxHealth() * (was == STRIKING_HOUR ? HOUR_BANK_CAP : BANK_CAP);
        float owed = Math.min(bank * BANK_RATE, cap);
        bank = 0.0F;
        entityData.set(BANKED, (byte) 0);
        if (owed > 0.0F) {
            setHealth(Math.max(1.0F, getHealth() - owed));
            level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), getX(), getY() + 4.0, getZ(), 40, 1.2, 2.0, 1.2, 0.3);
            BossImpact.shake(level, position(), 24.0, 0.4F, 10);
        }
        reel(6);
    }

    // ---- its fight ----

    @Override
    public boolean isPushable() {
        return false;
    }

    /** A transition's lock is a scene: nothing reaches it for its length. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || ((scene == STOPPED_MOMENT || scene == SNAP) && locked > 0
                && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    /** Frozen, a hit lands in its mainspring instead (the bob glows), to strike all at once at release. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (locked > 0 && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (level().isClientSide || amount <= 0.0F) return false;
            bank += amount;
            if (source.getEntity() instanceof Player p) bankBy.merge(p.getUUID(), amount, Float::sum);
            float cap = getMaxHealth() * BANK_CAP / BANK_RATE;
            entityData.set(BANKED, (byte) Mth.clamp(Math.round(bank / cap * 100.0F), 0, 100));
            playSound(net.minecraft.sounds.SoundEvents.ANVIL_PLACE, 0.6F, 1.6F);
            return true;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        attacks.tickHazards(level);
        TimeStop.tickOwner(level, this);
        setPieces.tickFall(level);
        hour.tickCascade(level);
        dial.tick(level, this);
        hands.tick(level, mounted() && locked == 0 && !split.active());
        winders.tick(level);
        split.resume(level);
        split.tick(level);
        markTop(level);
        if (mounted() && scene != SNAP) pin();
        if (locked > 0) {
            setPieces.tick(level);
            hour.tick(level);
            LivingEntity walkTo = getTarget();
            boolean walks = entityData.get(LOCK) == 2 && !mounted() && scene != SNAP; // the Walking Lock
            if (walks && walkTo != null && walkTo.isAlive()) approach(walkTo);
            else if (scene != SNAP) getNavigation().stop();
            tickLock(level);
            return;
        }
        if (resetIfEmpty()) return;
        if (!busy()) phases();
        if (mounted() && !busy() && !struckHour && getHealth() / getMaxHealth() <= EscapementHour.AT) {
            strikeHour(level);
            return;
        }
        if (!mounted() && arena.pullHome(this)) return;
        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && !busy()) {
            if (mounted()) turnTo(target);
            else approach(target);
        }
        attacks.tick(level);
        if (tickCount % 20 == 0 && !busy()) EscapementRig.sound(level, position(), EscapementRig.S_TICK, 1.5F, 1.0F);
    }

    /** Mounted, it stays on the arbor: no step, no shove moves it. */
    private void pin() {
        Vec3 home = home();
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        if (position().distanceToSqr(home) > 0.01) setPos(home.x, home.y, home.z);
    }

    private void turnTo(LivingEntity target) {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
    }

    /** Hollow: a ticking dial hangs over whoever banked the most in the last lock; the next strike is theirs. */
    private void markTop(ServerLevel level) {
        if (lastTop == null || tickCount % 10 != 0 || !Resonance.hollow(level.getServer())) return;
        Player top = level.getPlayerByUUID(lastTop);
        if (top == null || !top.isAlive()) return;
        level.sendParticles(EscapementRig.fx(EscapementRig.P_RING), top.getX(), top.getY() + top.getBbHeight() + 0.6, top.getZ(),
                1, 0.0, 0.0, 0.0, 0.0);
    }

    private void approach(LivingEntity target) {
        turnTo(target);
        if (distanceTo(target) <= 4.5) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, WALK / 0.3 * 2.0);
    }

    private void phases() {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= STRIKING_AT) setPhase(2);
        else if (phase() < 3 && share <= OVERWOUND_AT) setPhase(3);
        // Dissonant: the Split Second, once the Striking Hour has been (it comes at 15%, this at 12%).
        else if (phase() == 3 && mounted() && struckHour && share <= EscapementSplit.AT
                && Resonance.dissonant(level().getServer())) setPhase(4);
    }

    /**
     * Each transition is a scene (§ Phase transitions as scenes): a lock in which nothing reaches it.
     * <ul>
     *   <li><b>The Stopped Moment</b> (to phase two): the same tell and the same clunk as every lock before it; then it
     *   steps out of its frozen pose and walks, and its first Set Strike is laid on whoever banked the most in the last
     *   lock. At release the rings turn for the first time.</li>
     *   <li><b>The mainspring snaps</b> (to phase three): a crack, the outer ring's seams glow and its twelve segments
     *   fall from 12 on while it walks to the hub; it mounts the arbor, and at release the two hands rise.</li>
     * </ul>
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        dropBlows();
        attacks.cancel();
        if (to == 4) { // Dissonant: its wheel comes away and turns the other way, and the second splits
            act(Act.SPLIT_SECOND);
            EscapementRig.sound(level, position(), EscapementRig.S_TOOTH_WHIR, 4.0F, 0.7F);
            windup(EscapementSplit.TELL, null, () -> {
                act(Act.LOCK_CLUNK);
                EscapementRig.sound(level, position(), EscapementRig.S_LOCK, 4.0F, 0.8F);
                split.begin(level);
            });
            return;
        }
        if (to == 2) {
            act(Act.LOCK_WINDUP);
            windup(EscapementRig.LOCK_TELL, null, () -> {
                act(Act.LOCK_CLUNK);
                EscapementRig.sound(level, position(), EscapementRig.S_LOCK, 4.0F, 1.0F);
                scene = STOPPED_MOMENT;
                lock(EscapementAttacks.LOCK_TICKS_2, true, 2);
            });
            return;
        }
        EscapementRig.sound(level, position(), EscapementRig.S_MAINSPRING_SNAP, 5.0F, 1.0F);
        BossImpact.shake(level, position(), 32.0, 0.7F, 20);
        act(Act.LOCK_CLUNK);
        setDial(TURNING, false);
        dial.snap();
        winders.clear(level); // the seams they climbed out of are falling
        scene = SNAP;
        lock(SNAP_TICKS, true, 0);
    }

    /**
     * The Striking Hour, once, at 15%: its arms spread and the hood tolls twelve times; then a long lock in which
     * eleven wedges are lit, all but the one the hour hand points into ({@link EscapementHour}).
     */
    private void strikeHour(ServerLevel level) {
        struckHour = true;
        attacks.cancel();
        act(Act.STRIKING_HOUR);
        int[] tolled = {0};
        GroundTell tolls = (lvl, progress) -> {
            for (int due = (int) (progress * EscapementHour.TOLLS); tolled[0] <= due && tolled[0] < EscapementHour.TOLLS; tolled[0]++) {
                EscapementRig.sound(lvl, position(), EscapementRig.S_STRIKE_HOUR, 4.0F, 0.7F);
            }
        };
        windup(EscapementHour.TELL, tolls, () -> {
            act(Act.LOCK_CLUNK);
            EscapementRig.sound(level, position(), EscapementRig.S_LOCK, 4.0F, 0.9F);
            scene = STRIKING_HOUR;
            hour.begin(hands.hourWedge());
            lock(EscapementHour.LOCK, true, 0);
        });
    }

    /** No player near the dial for {@link #RESET} ticks: it walks home and heals 1% a second (the built pattern). */
    private boolean resetIfEmpty() {
        if (arena.centre().equals(BlockPos.ZERO)) return false;
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        if (!mounted() && position().distanceTo(home()) > 2.0) getNavigation().moveTo(home().x, home().y, home().z, 1.0);
        else if (tickCount % 20 == 0) heal(getMaxHealth() * 0.01F);
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), at.x, at.y, at.z, 30, 0.8, 0.8, 0.8, 0.2);
        level.sendParticles(EscapementRig.fx(EscapementRig.P_DUST), at.x, at.y, at.z, 24, 0.6, 0.6, 0.6, 0.1);
        if (zone.equals(EscapementRig.WHEEL)) finisher().free(); // struck through, its wheel lets go of a stopped player
        if (!frozen()) act(Act.STAGGER); // rocked back on its heels; a lock holds it still through the break
        reel(14);
    }

    /** The reveal: it climbs out of the arbor's shaft over 80 ticks, untargetable, held still while the bar fills. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (ticks < EscapementRig.SUMMON_TICKS) windup(EscapementRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        locked = 0;
        entityData.set(LOCK, (byte) 0);
        TimeStop.release(this);
        setPieces.clear();
        hour.clear();
        dial.clear();
        split.clear();
        placed.clear();
        scene = NO_SCENE;
        setDial(TURNING, false);
        if (level() instanceof ServerLevel server) {
            attacks.clear(server);
            winders.clear(server);
            EscapementRig.sound(server, position(), EscapementRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG);
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.escapement.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            attacks.clear(server);
            winders.clear(server);
        }
        TimeStop.release(this);
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return EscapementRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!EscapementRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Ten blocks tall, the wheel six across and the arms swinging five out. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 2.0, 4.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        tag.putInt("Teeth", entityData.get(TEETH));
        tag.putByte("Dial", entityData.get(DIAL));
        tag.putBoolean("StruckHour", struckHour);
        dial.save(tag);
        hands.save(tag);
        split.save(tag);
        placed.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        if (tag.contains("Teeth")) entityData.set(TEETH, tag.getInt("Teeth"));
        entityData.set(CENTRE, arena.centre());
        entityData.set(DIAL, tag.getByte("Dial"));
        struckHour = tag.getBoolean("StruckHour");
        dial.load(tag);
        hands.load(tag);
        split.load(tag);
        placed.load(tag);
        // A save from before the dial was built, or one cut short mid-scene: the phase says what the dial has done.
        if (phase() == 2) setDial(TURNING, true);
        if (phase() >= 3) {
            setDial(TURNING, false);
            setDial(MOUNTED, true);
            if (!hands.risen()) hands.rise();
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        EscapementRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
