package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.SpinePath;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.parts.WalkableBody;
import com.cybersicilian.exile_frontier.boss.wyrm.WyrmRig.Act;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.world.entity.MoverType;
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
 * The Crucible Wyrm, Incandescent Serpent (docs/bosses/17-crucible-wyrm.md): a sea serpent of eighteen glass beads on
 * iron collars behind a crucible head, swimming laps in a basin of molten glass. Its verb is <b>ride it</b>: board a
 * lit bead and run its back while it swims, breaking beads as you go.
 *
 * <p>Slice 1 (#3104, not compiled): the body (one chained model, its bead shells and tail as parts,
 * {@link WyrmRig#PARTS}), its clips and cues, its rise for the omen, its finisher Fired ({@link WyrmFinisher}), and
 * phase one's blows ({@link WyrmAttacks}: the Breach, the Glass Spit of its own {@link KilnGlob}s, the Tail Lash). It
 * swims a lap of {@link #LAP} blocks about its centre at the plan's 0.25 blocks a tick, slowing to hold each tell, and
 * dives under for each phase change.
 *
 * <p>Slice 2 (#3145, not compiled): the ride ({@link WyrmRide}: boarding windows, its back solid underfoot and
 * carrying its riders, the crest, the Roll, the dive and the catch), its beads trailing the path its head swam
 * ({@link SpinePath}: hitboxes by the rig's solver, bones by its model), the damage gate (in the glass it takes
 * nothing, in the air a fifth, ridden or boardable all of it), the basin's working parts ({@link WyrmBasin}: forge
 * decks, bells, rafts, the Strand), the Coil and the Wake slop ({@link WyrmCoil}, {@link WyrmWake}), the Twin Breach
 * and the slagback crabs ({@link WyrmCrabs}).
 *
 * <p>The leftovers (#3453, not compiled): the last ride at 10% ({@link WyrmLastRide}: the beach, the run for the sea
 * gate between setting shelves, the ram, and the body set as the Kiln's monument, {@link WyrmMonument}); Dissonant's
 * tide and cullet rain and Hollow's beaching ({@link WyrmModes}); the catwalks between the decks ({@link WyrmBasin});
 * and a Twin Breach whose every lane is the Wyrm's own body ({@link WyrmAttacks}).
 */
public class CrucibleWyrmEntity extends PartedBoss implements GeoEntity, WalkableBody {
    public static final String FLAG = "boss/crucible_wyrm";
    /** Health shares where phase two (the sea boils) and phase three (the Strand) start. */
    static final float BOILS_AT = 0.65F, STRAND_AT = 0.30F;
    /** Its lap's radius about the basin's centre, its leash, the Hollow seal and who counts as present. */
    static final double LAP = 14.0, LEASH = 30.0, SEAL = 34.0, PRESENT = 40.0;
    static final int RESET = 200;
    /** Its swim, blocks a tick (the plan's ride speed), and while it holds a tell. */
    static final double SWIM = 0.25, HOLD = 0.06;
    /** Ticks it stays under the glass at a phase change (the plan's 100-tick boil). */
    static final int UNDER = 100;
    /** Its body's length along its path (eighteen 2-block beads and the tail), and its back's height above its feet. */
    static final double BODY = 38.0, BACK = 2.125;
    /** What a blow takes of it while it arcs through the air, and a head that jumps this far lays its path afresh. */
    static final float AIRBORNE = 0.2F;
    static final double JUMP = 6.0;
    /** Phase three's first {@link #DRAIN} ticks, the glass draining to the Strand: bubbles only. */
    static final int DRAIN = 500;
    /** Synced: bit 0 its lugs glow (boardable), bit 1 someone rides it, bits 2 to 4 the crest's stage (0 to 4). */
    private static final EntityDataAccessor<Byte> RIDE =
            SynchedEntityData.defineId(CrucibleWyrmEntity.class, EntityDataSerializers.BYTE);

    /** Its blows, each its own damage type ({@code exile_frontier:crucible_wyrm_<name>}), for the death message. */
    enum Blow {
        BREACH, GLOB, LASH, BUBBLE, BREATH, LUNGE, SHRUG, SLOP, COIL, PINCH;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("crucible_wyrm_" + name().toLowerCase(Locale.ROOT)));
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final WyrmAttacks attacks = new WyrmAttacks(this);
    private final WyrmBasin basin = new WyrmBasin();
    private final WyrmRide ride = new WyrmRide(this);
    private final WyrmCrabs crabs = new WyrmCrabs(this);
    private final WyrmCoil coil = new WyrmCoil(this);
    private final WyrmWake wake = new WyrmWake(this);
    private final WyrmLastRide lastRide = new WyrmLastRide(this);
    private final WyrmModes modes = new WyrmModes(this);
    /** The path its head has swum, kept on both sides from its own position; its beads trail it. */
    private final SpinePath spine = new SpinePath(0.5, BODY + 2.0);
    private int empty;
    /** Ticks left under the glass, and of phase three's drain. */
    private int under, draining;

    public CrucibleWyrmEntity(EntityType<? extends CrucibleWyrmEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20, SEAL);
        setNoGravity(true);
    }

    /**
     * Act 10's Reach boss, level 91, set as flat numbers until the first playtest. Its attack damage is the Breach's (30%
     * of an on-band player's health), the unit its other blows are weighed in.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40500.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.FOLLOW_RANGE, 56.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RIDE, (byte) 0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return WyrmRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // ---- what its parts ask ----

    /** Client: the share of its eighteen beads still whole; its glow dwindles bead by bead (the fight's progress). */
    public float beadsLeft() {
        int whole = 0;
        for (int i = 1; i <= WyrmRig.BEADS; i++) if (!parts().broken(WyrmRig.shell(i))) whole++;
        return whole / (float) WyrmRig.BEADS;
    }

    /** Under the glass (a phase change's dive): nothing hits it and it hits nothing. */
    public boolean under() {
        return under > 0;
    }

    WyrmAttacks attacks() {
        return attacks;
    }

    WyrmBasin basin() {
        return basin;
    }

    WyrmRide ride() {
        return ride;
    }

    WyrmCrabs crabs() {
        return crabs;
    }

    WyrmCoil coil() {
        return coil;
    }

    /** The last ride at 10%: the beach, the run for the sea gate, the ram, the set. */
    WyrmLastRide lastRide() {
        return lastRide;
    }

    /** Dissonant's tide and cullet rain, Hollow's beaching. */
    WyrmModes modes() {
        return modes;
    }

    /** The path its head has swum (both sides). */
    public SpinePath spine() {
        return spine;
    }

    /** Its lugs glow: it can be boarded (both sides). */
    public boolean boardable() {
        return (entityData.get(RIDE) & 1) != 0;
    }

    /** Someone rides it (both sides). */
    public boolean ridden() {
        return (entityData.get(RIDE) & 2) != 0;
    }

    /** The crest's stage, 4 (a full ride left) to 0 (both sides). */
    public int crest() {
        return (entityData.get(RIDE) >> 2) & 7;
    }

    /** Its back is out of the glass and solid underfoot: while it can be boarded or is ridden. */
    @Override
    public boolean walkable() {
        return (entityData.get(RIDE) & 3) != 0 && isAlive();
    }

    /** Server: what the ride shows the clients. */
    void syncRide() {
        if (level().isClientSide) return;
        int crest = WyrmRide.crest(ride.left(), ride.total());
        entityData.set(RIDE, (byte) ((ride.boardable() ? 1 : 0) | (ride.ridden() ? 2 : 0) | (crest << 2)));
    }

    /** How far {@code at} is, level, from the nearest of its back. */
    double offSpine(Vec3 at) {
        return Math.sqrt(nearest(at)[1]);
    }

    /** The place on its back nearest {@code at}: how far behind the head (blocks of path), and the level gap squared. */
    private double[] nearest(Vec3 at) {
        double best = Double.MAX_VALUE, bestArc = 0.0;
        for (double arc = 0.0; arc <= BODY; arc += 0.5) {
            Vec3 on = spine.at(arc);
            double dx = on.x - at.x, dz = on.z - at.z, d = dx * dx + dz * dz;
            if (d < best) {
                best = d;
                bestArc = arc;
            }
        }
        return new double[] {bestArc, best};
    }

    /** It goes under the glass for {@code ticks} (a ride's dive), and comes up a quarter-lap on. */
    void goUnder(int ticks) {
        under = Math.max(under, ticks);
    }

    /** Phase three's drain: the glass is still going out, and it only blows bubbles. */
    boolean draining() {
        return draining > 0;
    }

    /**
     * Where a bead's or the tail's hitbox rides, in its own frame ({@link BossParts.Solver}): on its path, as far
     * behind the head as the bone sits in its chain, at the height its clips pose it.
     */
    Vec3 rideBone(String bone, Vec3 posed) {
        double arc = WyrmRig.arcOf(bone);
        if (arc < 0.0 || spine.empty()) return posed;
        Vec3 at = spine.at(arc);
        return new Vec3(at.x - getX(), posed.y, at.z - getZ()).yRot(yBodyRot * Mth.DEG_TO_RAD);
    }

    Vec3 home() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    /** Where its tail is: the end of the chain, along the path its head swam. */
    Vec3 tail() {
        if (spine.empty()) return position().subtract(forward().scale(12.0));
        Vec3 at = spine.at(BODY - 1.0);
        return new Vec3(at.x, getY(), at.z);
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
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 10.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** A blow on {@code victim}: its share of the Breach's damage; thrown {@code up} blocks (never toward the glass). */
    boolean strike(LivingEntity victim, Blow blow, float weight, double up) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        if (up > 0.0) {
            victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.3, 0.0, 0.3).add(0.0, 0.25 + up * 0.2, 0.0));
            victim.hurtMarked = true;
        }
        return true;
    }

    // ---- its fight ----

    @Override
    public boolean isPushable() {
        return false;
    }

    /**
     * The share of a blow that lands (the plan's gate): all of it while its back is out of the glass (ridden,
     * boardable, beached, or held in its finisher), a fifth while it arcs through the air, none while it swims in the
     * glass.
     */
    float exposure() {
        if (walkable() || finisher().busy() || attacks.beached()) return 1.0F;
        return attacks.airborne() ? AIRBORNE : 0.0F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (under > 0) return false;
        if (level().isClientSide) return super.hurt(source, amount);
        float share = exposure();
        attacks.struck(amount); // the head's flinch takes any hit
        if (share <= 0.0F) {
            if (level() instanceof ServerLevel level && source.getEntity() instanceof Player) {
                Vec3 at = source.getSourcePosition() == null ? position() : position().lerp(source.getSourcePosition(), 0.2);
                level.sendParticles(WyrmRig.fx(WyrmRig.P_SPARK), at.x, getY() + 1.0, at.z, 6, 0.4, 0.3, 0.4, 0.05);
                WyrmRig.sound(level, position(), WyrmRig.S_HISS, 1.5F, 1.4F);
            }
            return false;
        }
        return super.hurt(source, amount * share);
    }

    /** A bead a crab is clamped on takes nothing until its crab dies. */
    @Override
    public boolean hurtPart(net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity<?> part, DamageSource source,
            float amount) {
        // On the last ride only the head can still be hurt: the beads are dark, run them up the chain to it.
        if (lastRide.headOnly() && part instanceof com.cybersicilian.exile_frontier.boss.parts.BossPartEntity<?> bead
                && !bead.bone().equals(WyrmRig.HEAD)) {
            if (level() instanceof ServerLevel level) WyrmRig.sound(level, part.position(), WyrmRig.S_HISS, 1.5F, 1.4F);
            return false;
        }
        if (part instanceof com.cybersicilian.exile_frontier.boss.parts.BossPartEntity<?> box && crabs.clamps(box.bone())) {
            if (level() instanceof ServerLevel level) WyrmRig.sound(level, part.position(), WyrmRig.S_CLACK, 1.5F, 1.6F);
            return false;
        }
        return super.hurtPart(part, source, amount);
    }

    /** Both sides: its path grows behind its head, and (client) its back carries whoever stands on it. */
    @Override
    public void tick() {
        Player local = null;
        double arc = 0.0;
        Vec3 before = Vec3.ZERO;
        if (level().isClientSide && walkable() && !spine.empty()) {
            for (Player p : level().players()) {
                if (!p.isLocalPlayer() || p.isSpectator() || p.isPassenger()) continue;
                double[] near = nearest(p.position());
                if (near[1] > WyrmRide.HOLD * WyrmRide.HOLD || p.getY() < getY() + BACK - 1.0 || p.getY() > getY() + BACK + 1.5) continue;
                local = p;
                arc = near[0];
                before = spine.at(arc);
            }
        }
        super.tick();
        Vec3 at = position();
        if (spine.empty() || spine.head().distanceToSqr(at) > JUMP * JUMP) spine.lay(at, forward().scale(-1.0), under > 0);
        else spine.advance(at, under > 0);
        if (local != null) carry(local, before, spine.at(arc));
    }

    /**
     * Client: the stretch of back under {@code rider} moved from {@code before} to {@code now}; the rider goes with it
     * (a player moves on their own client), and a rider sinking into its back is stood on top of it, in case the
     * hitboxes under them lag the model.
     */
    private void carry(Player rider, Vec3 before, Vec3 now) {
        Vec3 by = new Vec3(now.x - before.x, 0.0, now.z - before.z);
        if (by.lengthSqr() > 1.0E-8 && by.lengthSqr() < 4.0) rider.move(MoverType.SELF, by);
        double top = getY() + BACK;
        if (rider.getY() < top && rider.getDeltaMovement().y <= 0.0) {
            rider.setPos(rider.getX(), top, rider.getZ());
            rider.setDeltaMovement(rider.getDeltaMovement().multiply(1.0, 0.0, 1.0));
            rider.setOnGround(true);
            rider.resetFallDistance();
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (arena.centre().equals(BlockPos.ZERO)) arena.setCentre(blockPosition()); // hatched from an egg: here is its basin
        attacks.tickHazards(level);
        basin.tick(level, home(), phase());
        if (under > 0) {
            if (--under == 0) surface(level);
            return;
        }
        if (resetIfEmpty()) return;
        if (!basin.raised() && !players(PRESENT).isEmpty()) basin.raise(level, home());
        if (draining > 0) draining--;
        if (!windingUp()) phases();
        if (lastRide.due(level)) lastRide.begin(level);
        coil.tick(level);
        if (!attacks.leaping() && !lastRide.steering() && !modes.rising()) swim(speed());
        lastRide.tick(level);
        modes.tick(level);
        ride.tick(level);
        crabs.tick(level);
        wake.tick(level);
        attacks.tick(level);
    }

    /**
     * How fast it swims this tick: its ride's pace with someone aboard, still while its lugs glow and nobody has
     * stepped on, the coil's own pace, a crawl through a tell.
     */
    private double speed() {
        if (coil.active()) return coil.speed();
        if (ride.ridden()) return SWIM;
        if (ride.boardable()) return 0.0;
        return windingUp() ? HOLD : SWIM * (1.0F - limbs().slow(parts()));
    }

    /**
     * On round its ring at {@code speed} blocks a tick, its head at the glass: its lap of the basin, or the ring a coil
     * closes on a deck. It makes for the spot a little further round the ring from where it is, so it swims onto a new
     * ring from wherever it was instead of jumping there.
     */
    private void swim(double speed) {
        setDeltaMovement(Vec3.ZERO);
        if (speed <= 0.0) return;
        Vec3 c = coil.active() ? coil.centre() : home();
        double r = coil.active() ? coil.radius() : LAP;
        double a = Math.atan2(getZ() - c.z, getX() - c.x) + Math.max(0.15, speed * 2.0 / r);
        Vec3 goal = new Vec3(c.x + Math.cos(a) * r, home().y, c.z + Math.sin(a) * r);
        Vec3 to = goal.subtract(position());
        double d = to.length();
        Vec3 at = d <= speed ? goal : position().add(to.scale(speed / d));
        if (!windingUp() || ride.ridden() || coil.active()) face(at.add(to.scale(1.0 / Math.max(d, 1.0E-3))));
        setPos(at.x, at.y, at.z);
    }

    private void phases() {
        if (ride.diving()) return;
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= BOILS_AT) setPhase(2);
        else if (phase() < 3 && share <= STRAND_AT) setPhase(3);
    }

    /** Each phase change: the dive tell, and it sinks from tail to head and stays under {@link #UNDER} ticks. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        dropBlows();
        attacks.cancel();
        coil.end();
        ride.throwAll(level); // nobody is taken under: each rider is caught onto footing
        lastRide.end();
        modes.cancel();
        crabs.clear(level);
        if (to >= 3) {
            basin.beachRafts(level, home());
            draining = DRAIN;
        }
        act(Act.DIVE_TELL);
        WyrmRig.sound(level, position(), WyrmRig.S_DIVE_TELL, 4.0F, 0.7F);
        windup(WyrmRig.DIVE_TELL_TICKS, null, () -> {
            act(Act.DIVE);
            under = UNDER + WyrmRig.DIVE_TICKS;
            WyrmRig.sound(level, position(), WyrmRig.S_BOIL, 4.0F, 0.6F);
        });
    }

    /** Up out of the glass a quarter-lap on, as it rose for the omen. */
    private void surface(ServerLevel level) {
        Vec3 c = home();
        double a = Math.atan2(getZ() - c.z, getX() - c.x) + Math.PI / 2.0;
        setPos(c.x + Math.cos(a) * LAP, c.y, c.z + Math.sin(a) * LAP);
        face(new Vec3(c.x + Math.cos(a + 0.2) * LAP, c.y, c.z + Math.sin(a + 0.2) * LAP));
        act(Act.SUMMON);
        windup(WyrmRig.SUMMON_TICKS / 2, null, () -> {});
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), getX(), getY() + 1.0, getZ(), 40, 2.0, 0.5, 2.0, 0.2);
    }

    /** No player near the basin for {@link #RESET} ticks: it swims on and heals 1% a second (the built pattern). */
    private boolean resetIfEmpty() {
        if (arena.centre().equals(BlockPos.ZERO)) return false;
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        if (empty == RESET && level() instanceof ServerLevel level) { // the fight is over: the basin is as it was
            attacks.cancel();
            coil.end();
            ride.end();
            lastRide.end();
            modes.reset();
            crabs.clear(level);
            wake.clear();
            basin.clear(level);
        }
        swim(SWIM);
        if (tickCount % 20 == 0) heal(getMaxHealth() * 0.01F);
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SHARD), at.x, at.y, at.z, 30, 0.8, 0.6, 0.8, 0.2);
        level.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), at.x, at.y, at.z, 20, 0.6, 0.6, 0.6, 0.05);
        if (zone.startsWith("bead_") && zone.compareTo(WyrmRig.shell(4)) < 0) finisher().free(); // a coil bead breaks
        if (zone.startsWith("bead_") && phase() >= 2) basin.raft(level, home(), raftBeside(at)); // its shell, a raft
        act(zone.startsWith("bead_") ? Act.SHATTER : Act.STAGGER);
        reel(10);
    }

    /** Where a shattered bead's shell lands: three blocks out from its body, off the decks. */
    private Vec3 raftBeside(Vec3 at) {
        Vec3 out = at.subtract(home()).multiply(1.0, 0.0, 1.0);
        Vec3 dir = out.lengthSqr() < 1.0E-4 ? forward() : out.normalize();
        return at.subtract(dir.scale(3.0)); // toward the basin's middle: the decks are further out
    }

    /** The reveal: it rises out of the glass over 80 ticks, held still while the bar fills. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (ticks < WyrmRig.SUMMON_TICKS) windup(WyrmRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        under = 0;
        if (level() instanceof ServerLevel server) {
            attacks.clear(server);
            modes.cancel();
            lastRide.set(server); // it stops dead and the glass sets round it: its body and shelves, the monument
            ride.end(); // whoever rode it stands on the set body now: nobody is thrown to the Strand
            endFight(server);
            WyrmRig.sound(server, position(), WyrmRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG);
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.crucible_wyrm.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            attacks.clear(server);
            modes.cancel();
            lastRide.end();
            endFight(server);
        }
        super.remove(reason);
    }

    /** It is dead or gone: riders are set down on footing, its crabs go, and all the basin laid is taken up. */
    private void endFight(ServerLevel server) {
        coil.end();
        ride.landAll(server);
        crabs.clear(server);
        wake.clear();
        basin.clear(server);
    }

    @Override
    protected int deathTicks() {
        return WyrmRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!WyrmRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Its chain trails thirty-eight blocks behind the head, wherever its path led. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(BODY + 2.0, 6.0, BODY + 2.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        basin.save(tag);
        lastRide.save(tag);
        modes.save(tag);
        tag.putInt("Draining", draining);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        basin.load(tag);
        lastRide.load(tag);
        modes.load(tag);
        draining = tag.getInt("Draining");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        WyrmRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
