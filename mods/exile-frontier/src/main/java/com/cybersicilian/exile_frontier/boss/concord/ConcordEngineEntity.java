package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile.rules.boss.ConcordRules;
import com.cybersicilian.exile.rules.boss.ConcordRules.Coupling;
import com.cybersicilian.exile.rules.boss.ConcordRules.Engine;
import com.cybersicilian.exile.rules.boss.ConcordRules.Lever;
import com.cybersicilian.exile.rules.boss.ConcordRules.State;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.BossLoot;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.concord.ConcordRig.Act;
import com.cybersicilian.exile_frontier.boss.concord.ConcordYard.Third;
import com.cybersicilian.exile_frontier.boss.foreman.CraneForemanEntity;
import com.cybersicilian.exile_frontier.boss.harrier.IronHarrierEntity;
import com.cybersicilian.exile_frontier.boss.leviathan.SapperLeviathanEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
 * The Concord Engine, Threefold Colossus (docs/bosses/25-concord-engine.md, #2074): the Sapper Leviathan, the Crane
 * Foreman and the Iron Harrier coupled into one machine in the Muster Yard. Its verb is <b>take it apart in order</b>:
 * three couplings lock the three engines together, each springs only by its own engine's lever (a stall, a knot, an
 * overreach), and each locked coupling is cover for another engine ({@link ConcordRules.Couplings}).
 *
 * <p>This entity is the fourth of the fight's four: the one bar, the couplings and the fight's stages. The engines are
 * the three bosses themselves, yoked ({@link Muster}), drawn by their own models and fighting with their own attacks;
 * this one's model is the coupling hardware between them ({@link ConcordRig}). It rides the crane's footing on the
 * worm's collar. Blows on a coupled engine are passed to this bar (each engine is held whole); at the Split
 * ({@link ConcordRules#SPLIT_AT}) what is left of the bar is handed to the engines in equal shares and each fights on
 * its own third (the Muster); at the horn ({@link ConcordRules#recouples}) whoever was not kept out by its own lever
 * recouples and fights on faster, with what a missing engine covered left bare.
 *
 * <p>Not compiled, never booted (#2074). Its numbers are flat until a playtest.
 */
public class ConcordEngineEntity extends PartedBoss implements GeoEntity, BossLoot.Fight {
    public static final String FLAG = "boss/concord_engine";
    /** Each engine's health at the Split, of its own: the top of its own phase two, so its own set piece opens it. */
    static final float SPLIT_POOL = 0.5F;
    /** Dissonant: the recoupled body splits a second time at this much of the bar (an agent default, DESIGN-CALLS). */
    static final float SECOND_SPLIT_AT = 0.30F;
    /** The crane's footing over the worm's collar, and the Harrier's perch over the crane's footing. */
    static final double COLLAR_UP = 3.0, MAST_UP = 9.5;
    /** How far the bedplate's spring throws the crane toward its own third. */
    static final double THROWN = 10.0;
    static final double SEAL = ConcordYard.HALF;
    static final int RESET = 200, MARK_HOLD = 100, SORTIE_TICKS = 200, RIM_TICKS = 40;
    /** Hollow: two pulls of a lever within this many blocks of each other are the same road. */
    static final double ROAD = 6.0;
    /** The horn sounds this long before the engines that reached the cradle march in. */
    static final int HORN_TICKS = ConcordRules.COUPLE_TICKS - MusterDirector.MARCH_IN;

    /** The fight's stages. */
    enum Stage {
        /** The dais has taken the three couplings: the bays open and the engines wake. */
        CALL,
        /** The yard's hoists couple them over the cradle (and the recouple's last steps in). */
        COUPLING,
        /** One machine: phase one, or the recoupled body. */
        COUPLED,
        /** The couplings throw open. */
        SPLITTING,
        /** Apart, each on its own third: the Muster. */
        MUSTER,
        /** The horn: the engines turn for the cradle. */
        RECOUPLING,
        /** What reached the cradle could not couple: it fights on alone to the end of the bar. */
        ALONE
    }

    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(ConcordEngineEntity.class, EntityDataSerializers.INT);
    /** Two bits a coupling (its {@link State}), bit 6 the bared bolts, bit 7 hanging open, bits 8 to 10 which it has. */
    private static final EntityDataAccessor<Integer> COUPLINGS = SynchedEntityData.defineId(ConcordEngineEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final MusterDirector muster = new MusterDirector(this);
    private @Nullable ConcordYard yard;
    private @Nullable ConcordRules.Couplings couplings;
    private final Set<Engine> body = EnumSet.allOf(Engine.class);
    private final Map<Coupling, State> shown = new EnumMap<>(Coupling.class);
    private final List<UUID> marked = new ArrayList<>();
    private final Map<UUID, Integer> overRim = new HashMap<>();
    /** Hollow: where each lever was last pulled, and how many times running it was pulled there. */
    private final Map<Lever, Vec3> roads = new EnumMap<>(Lever.class);
    private final Map<Lever, Integer> roadRuns = new EnumMap<>(Lever.class);
    private int stageTicks, recouples, empty, stagger, markLeft, markIn = ConcordRules.MARK_EVERY, sortieIn = ConcordRules.SORTIE_EVERY, sortie;
    private boolean thrown, marching;

    public ConcordEngineEntity(EntityType<? extends ConcordEngineEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
        setNoGravity(true);
    }

    /** Past all three engines; flat numbers until a playtest. The bar is all it has: it strikes through its engines. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 27000.0)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 30.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STAGE, Stage.CALL.ordinal());
        builder.define(COUPLINGS, 0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return ConcordRig.PARTS;
    }

    // ---- the call ----

    /**
     * The Muster Yard's dais has taken the three couplings: the Concord is set over the cradle of the yard whose dais
     * stands at {@code dais}, facing {@code facing} into it, and the three bays open. Null where it cannot be made.
     */
    public static @Nullable ConcordEngineEntity call(ServerLevel level, @Nullable Player caller, BlockPos dais, Direction facing) {
        return callAt(level, caller, ConcordYard.ofDais(dais, facing));
    }

    /** The same, in a yard given outright (the call table, a GameTest). */
    public static @Nullable ConcordEngineEntity callAt(ServerLevel level, @Nullable Player caller, ConcordYard yard) {
        ConcordEngineEntity concord = ConcordRegistry.CONCORD_ENGINE.get().create(level);
        if (concord == null) return null;
        Vec3 at = yard.middle().add(0.0, COLLAR_UP, 0.0);
        concord.moveTo(at.x, at.y, at.z, yard.ahead().toYRot(), 0.0F);
        concord.yard = yard;
        concord.setPersistenceRequired();
        level.addFreshEntity(concord);
        concord.muster.call(level, yard);
        concord.stage(Stage.CALL);
        level.broadcastEntityEvent(concord, Act.SUMMON.event);
        ConcordRig.sound(level, yard.middle(), ConcordRig.S_MUSTER, 6.0F, 1.0F);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.concord_engine.summoned"), false);
        return concord;
    }

    // ---- what both sides read ----

    Stage stage() {
        return Stage.values()[Math.floorMod(entityData.get(STAGE), Stage.values().length)];
    }

    private void stage(Stage to) {
        entityData.set(STAGE, to.ordinal());
        stageTicks = 0;
    }

    /** The coupling's state, as the clients were last told: its lamp, its sprung pose. A body without it reads sprung. */
    public State coupling(Coupling c) {
        int bits = entityData.get(COUPLINGS);
        if ((bits >> (8 + c.ordinal()) & 1) == 0) return State.SPRUNG;
        return State.values()[bits >> (2 * c.ordinal()) & 3];
    }

    /** Whether the body has the coupling at all (a recoupled body may be missing an engine). */
    public boolean hasCoupling(Coupling c) {
        return (entityData.get(COUPLINGS) >> (8 + c.ordinal()) & 1) != 0;
    }

    /** Whether the bedplate's bolts stand bared (an overreach has stretched them). */
    public boolean boltsBare() {
        return (entityData.get(COUPLINGS) >> 6 & 1) != 0;
    }

    /** Whether it hangs open: every coupling sprung at once. */
    public boolean hangingOpen() {
        return (entityData.get(COUPLINGS) >> 7 & 1) != 0;
    }

    /** Whether the yard's hoists are down on it: the couple, the Split, the recouple. */
    public boolean hoisted() {
        Stage s = stage();
        return s == Stage.CALL || s == Stage.COUPLING || s == Stage.SPLITTING;
    }

    /** Whether the coupling hardware is drawn at all: not while the engines are apart. */
    public boolean coupledNow() {
        Stage s = stage();
        return s == Stage.COUPLED || s == Stage.SPLITTING || s == Stage.COUPLING;
    }

    private void syncCouplings() {
        int bits = 0;
        if (couplings != null) {
            for (Coupling c : Coupling.values()) {
                if (!couplings.has(c)) continue;
                bits |= 1 << (8 + c.ordinal());
                bits |= couplings.state(c).ordinal() << (2 * c.ordinal());
            }
            if (couplings.boltsBare()) bits |= 1 << 6;
            if (couplings.hanging()) bits |= 1 << 7;
        }
        entityData.set(COUPLINGS, bits);
    }

    // ---- what the engines ask (Muster) and the director needs ----

    @Nullable ConcordYard yard() {
        return yard;
    }

    @Nullable ConcordRules.Couplings couplings() {
        return couplings;
    }

    MusterDirector musterDirector() {
        return muster;
    }

    Set<Engine> body() {
        return body;
    }

    int recouples() {
        return recouples;
    }

    /** Players in the fight: alive in the yard, from under its floor to far over its rim. */
    List<Player> players() {
        if (yard == null) return List.of();
        ConcordYard y = yard;
        Vec3 c = y.middle();
        return level().getEntitiesOfClass(Player.class, new AABB(c, c).inflate(ConcordYard.HALF + 2.0, 100.0, ConcordYard.HALF + 2.0),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && y.holds(p.position()));
    }

    @Override
    public int fighters() {
        return Math.max(1, players().size());
    }

    /** The crane's place in a body of {@code body}: over the worm's collar at {@code coil}, or the cradle with no worm. */
    Vec3 seat(Set<Engine> body, Vec3 coil) {
        if (body.contains(Engine.LEVIATHAN)) return coil.add(0.0, COLLAR_UP, 0.0);
        return yard != null ? yard.middle() : position();
    }

    /** The Harrier's perch over the crane's footing at {@code seat}: the mast top. */
    Vec3 perch(Vec3 seat) {
        return seat.add(0.0, MAST_UP, 0.0);
    }

    /** Where the bedplate's spring (and the Split) sets the crane down: {@link #THROWN} toward its own third, on the floor. */
    Vec3 thrownTo(ConcordYard yard, Vec3 from) {
        Vec3 to = yard.ground(Third.WORK);
        Vec3 way = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        double far = way.length();
        Vec3 flat = far < 1.0E-3 ? to : from.add(way.scale(Math.min(far, THROWN) / far));
        return new Vec3(flat.x, yard.middle().y, flat.z);
    }

    /** Whether {@code engine} may start a blow now: the director's one wind-up at a time, and what its couplings let it. */
    boolean mayAct(FrontierBoss engine, Engine kind) {
        if (empty >= RESET || stagger > 0 || feeds()) return false;
        switch (stage()) {
            case COUPLED:
                if (couplings == null || !body.contains(kind) || !couplings.attacks(kind)) return false;
                if (kind == Engine.HARRIER && couplings.holds(Coupling.PERCH) && sortie <= 0) return false; // on its perch
                return muster.mayStart(engine, recouples > 0
                        ? (int) (ConcordRules.TELL_GAP / ConcordRules.RECOUPLED_PACE) : ConcordRules.TELL_GAP);
            case MUSTER:
            case ALONE:
                return muster.mayStart(engine, ConcordRules.TELL_GAP);
            case RECOUPLING:
                return !marching && muster.mayStart(engine, ConcordRules.TELL_GAP);
            default:
                return false;
        }
    }

    /** Whether its own finisher (Fed to the Worm) has the body: the engines' own finishers wait. */
    boolean feeds() {
        return finisher().busy();
    }

    /** Whether a blow lands at all: not through a scene, not from outside the yard. */
    boolean takesBlows(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        Stage s = stage();
        if (s == Stage.CALL || s == Stage.COUPLING || s == Stage.SPLITTING || marching) return false;
        Entity from = source.getEntity();
        return yard == null || from == null || yard.holds(from.position());
    }

    /** An engine's share of the bar is spent: it lies in its third, steam off its couplings. */
    void spentNow(Engine kind) {
        FrontierBoss e = muster.engine(kind);
        if (e == null || !(level() instanceof ServerLevel level)) return;
        Vec3 at = e.getBoundingBox().getCenter();
        level.sendParticles(ConcordRig.fx(ConcordRig.P_STEAM), at.x, at.y, at.z, 40, 2.0, 1.5, 2.0, 0.05);
        ConcordRig.sound(level, at, ConcordRig.S_SPRING, 5.0F, 0.6F);
        BossImpact.shake(level, at, 24.0, 0.6F, 20);
    }

    /**
     * An engine's lever was pulled at {@code at}. A stall springs the perch and a knot the reins; an overreach only
     * counts on the spoil third, and bares the bedplate's bolts for blows to shear ({@link #hurtPart}).
     */
    void pulled(Lever lever, Vec3 at) {
        if (stage() != Stage.COUPLED || couplings == null || !(level() instanceof ServerLevel level)) return;
        if (lever == Lever.OVERREACH && yard != null && yard.third(at) != Third.SPOIL) return;
        if (guarded(level, lever, at)) return;
        boolean bare = couplings.boltsBare();
        if (couplings.pull(lever)) {
            sprung(level, lever == Lever.STALL ? Coupling.PERCH : Coupling.REINS);
        } else if (!bare && couplings.boltsBare()) { // the bolts stretch out of the collar, lit
            ConcordRig.sound(level, position(), ConcordRig.S_RELOCK, 4.0F, 1.6F);
            level.sendParticles(ConcordRig.BOLTS, getX(), getY() + 0.3, getZ(), 30, 1.6, 0.2, 1.6, 0.0);
        }
        syncCouplings();
    }

    /**
     * Hollow: use the same road twice and it guards it. A lever pulled twice running within {@link #ROAD} blocks of
     * the same place is refused there the third time, marked red, and the count starts over. The road is read as the
     * place the lever was pulled (the bait hook, the crossing, the quarry over the rim).
     */
    private boolean guarded(ServerLevel level, Lever lever, Vec3 at) {
        if (!Resonance.hollow(level.getServer())) return false;
        Vec3 last = roads.get(lever);
        boolean same = last != null && last.distanceToSqr(at) <= ROAD * ROAD;
        int runs = same ? roadRuns.merge(lever, 1, Integer::sum) : 1;
        if (!same) roadRuns.put(lever, 1);
        roads.put(lever, at);
        if (runs < 3) return false;
        roadRuns.put(lever, 0);
        roads.remove(lever);
        level.sendParticles(ConcordRig.MARK, at.x, at.y + 0.2, at.z, 40, 1.5, 0.1, 1.5, 0.0);
        ConcordRig.sound(level, at, ConcordRig.S_RELOCK, 4.0F, 0.6F);
        return true;
    }

    /** Whom the worm's lunge goes for: the lamp's mark while the perch holds, else its own (the warmest in reach). */
    @Nullable LivingEntity quarry(@Nullable LivingEntity own) {
        if (!sees()) return own;
        for (UUID id : marked) {
            Player p = level().getPlayerByUUID(id);
            if (p != null && p.isAlive() && (yard == null || yard.holds(p.position()))) return p;
        }
        return own;
    }

    /** Whether the Harrier sees for the worm: the perch holds, so bait does not draw the lunge. */
    boolean sees() {
        return stage() == Stage.COUPLED && couplings != null && body.contains(Engine.HARRIER)
                && couplings.lungeQuarry() == ConcordRules.Quarry.MARK;
    }

    // ---- blows ----

    /** Its own body is hardware: blows land on its engines. Only what nothing may refuse reaches it here. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        return false;
    }

    /** The reins and the perch clang. The bedplate's bolts take blows while an overreach has bared them, and shear. */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || !(part instanceof BossPartEntity<?> hit)) return false;
        if (!takesBlows(source)) return false;
        if (ConcordRig.BEDPLATE.equals(hit.bone()) && couplings != null && couplings.boltsBare() && stage() == Stage.COUPLED) {
            boolean sheared = couplings.hitBolts(amount / getMaxHealth());
            level.sendParticles(ConcordRig.BOLTS, part.getX(), part.getY() + 0.5, part.getZ(), 8, 0.6, 0.3, 0.6, 0.0);
            take(amount, source, null);
            if (sheared) sprung(level, Coupling.BEDPLATE);
            syncCouplings();
            return true;
        }
        level.playSound(null, part.getX(), part.getY(), part.getZ(), SoundEvents.ANVIL_PLACE, getSoundSource(), 1.0F, 1.4F);
        return false;
    }

    /** A blow on a coupled engine since last tick is passed to the bar, and the engine is made whole. */
    private void forward(FrontierBoss e, Engine kind) {
        float lost = e.getMaxHealth() - e.getHealth();
        if (lost <= 0.0F) return;
        e.setHealth(e.getMaxHealth());
        double worth = lost * (couplings != null ? couplings.weak(kind) : 1.0) * ConcordRules.missingBonus(3 - body.size());
        take((float) worth, e.getLastDamageSource(), e);
    }

    /** {@code amount} off the bar. With a split still to come the bar is never emptied by one blow. */
    private void take(float amount, @Nullable DamageSource source, @Nullable FrontierBoss through) {
        if (!isAlive() || amount <= 0.0F) return;
        if (through != null && through.getKillCredit() instanceof Player p) setLastHurtByPlayer(p);
        else if (source != null && source.getEntity() instanceof Player p) setLastHurtByPlayer(p);
        float floor = splitDue() ? getMaxHealth() * 0.05F : 0.0F;
        float left = Math.max(floor, getHealth() - amount);
        setHealth(left);
        if (left <= 0.0F) die(source != null ? source : damageSources().generic());
    }

    private boolean splitDue() {
        boolean dissonant = Resonance.dissonant(level().getServer());
        return stage() == Stage.COUPLED && (recouples == 0 || dissonant && recouples == 1);
    }

    private float bar() {
        return getHealth() / getMaxHealth();
    }

    // ---- the couplings ----

    /** A coupling sprang: its clip, steam and clank, the whole engine staggers, and what it covered is bare. */
    private void sprung(ServerLevel level, Coupling c) {
        level.broadcastEntityEvent(this, Act.spring(c).event);
        ConcordRig.sound(level, position(), ConcordRig.S_SPRING, 6.0F, c == Coupling.PERCH ? 1.3F : c == Coupling.REINS ? 1.0F : 0.7F);
        level.sendParticles(ConcordRig.fx(ConcordRig.P_STEAM), getX(), getY() + 1.0, getZ(), 50, 2.0, 1.5, 2.0, 0.08);
        BossImpact.shake(level, position(), 32.0, 0.5F, 16);
        stagger = ConcordRules.STAGGER_TICKS;
        dropBlows(); // whoever hangs from the hook is let go: any coupling sprung is the way out of Fed to the Worm
        level.broadcastEntityEvent(this, Act.STAGGER.event);
        for (Engine kind : body) {
            FrontierBoss e = muster.engine(kind);
            if (e != null) e.reel(ConcordRules.STAGGER_TICKS);
        }
        if (c == Coupling.BEDPLATE && yard != null) { // the crane is thrown off the collar onto the floor
            CraneForemanEntity crane = muster.crane();
            Muster m = muster.muster(Engine.FOREMAN);
            if (crane != null && m != null) {
                crane.musterRide(thrownTo(yard, crane.position()), crane.getYRot());
                crane.setCentre(yard.ground(Third.WORK));
                m.hold(false);
                thrown = true;
            }
        }
        if (c == Coupling.PERCH) {
            Muster m = muster.muster(Engine.HARRIER);
            if (m != null) m.hold(false); // it lies where its stall dropped it
            sortie = 0;
        }
        if (couplings != null && couplings.hanging()) { // all three at once: it hangs open
            level.sendParticles(ConcordRig.fx(ConcordRig.P_ARC), getX(), getY() + 2.0, getZ(), 60, 3.0, 3.0, 3.0, 0.1);
            ConcordRig.sound(level, position(), ConcordRig.S_MUSTER, 6.0F, 0.6F);
        }
    }

    /** The couplings' clock, and each change of state told to the clients: a relock's tell, a relock, going cold. */
    private void tickCouplings(ServerLevel level) {
        if (couplings == null) return;
        couplings.tick();
        for (Coupling c : Coupling.values()) {
            if (!couplings.has(c)) continue;
            State now = couplings.state(c), was = shown.put(c, now);
            if (was == null || was == now) continue;
            if (now == State.RELOCKING) {
                level.broadcastEntityEvent(this, Act.relock(c).event);
                ConcordRig.sound(level, position(), ConcordRig.S_RELOCK, 5.0F, 1.0F);
            } else if (now == State.LOCKED || now == State.COLD) {
                ConcordRig.sound(level, position(), ConcordRig.S_COUPLE, 5.0F, now == State.COLD ? 0.5F : 1.0F);
                level.sendParticles(ConcordRig.fx(now == State.COLD ? ConcordRig.P_PALL : ConcordRig.P_PULSE),
                        getX(), getY() + 1.0, getZ(), 20, 1.5, 1.0, 1.5, 0.02);
            }
        }
        syncCouplings();
    }

    // ---- its fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || yard == null) return;
        setDeltaMovement(Vec3.ZERO);
        muster.tick();
        if (stagger > 0) stagger--;
        stageTicks++;
        if (tickCount % 20 == 0) aim();
        switch (stage()) {
            case CALL -> {
                if (stageTicks >= ConcordRig.SUMMON_TICKS) {
                    muster.marchFrom(body);
                    level.broadcastEntityEvent(this, Act.COUPLE.event);
                    stage(Stage.COUPLING);
                }
            }
            case COUPLING -> {
                muster.march(yard, body, (double) stageTicks / ConcordRules.COUPLE_TICKS);
                if (stageTicks >= ConcordRules.COUPLE_TICKS) couple(level);
            }
            case COUPLED -> {
                if (resetIfEmpty(level)) return;
                coupled(level);
            }
            case SPLITTING -> {
                if (stageTicks % 5 == 0) {
                    level.sendParticles(ConcordRig.fx(ConcordRig.P_STEAM), getX(), getY() + 1.0, getZ(), 12, 2.5, 2.0, 2.5, 0.06);
                }
                if (stageTicks >= ConcordRules.SPLIT_TICKS) {
                    muster.split(level, yard, body, bar());
                    couplings = null;
                    shown.clear();
                    syncCouplings();
                    setPhase(2);
                    stage(Stage.MUSTER);
                }
            }
            case MUSTER -> {
                if (resetIfEmpty(level)) return;
                apart(level);
                if (isAlive() && ConcordRules.recouples(bar(), Resonance.dissonant(level.getServer()), recouples)) {
                    marching = false;
                    ConcordRig.sound(level, yard.middle(), ConcordRig.S_MUSTER, 7.0F, 0.8F); // the horn
                    stage(Stage.RECOUPLING);
                }
            }
            case RECOUPLING -> {
                if (!marching) {
                    apart(level);
                    if (isAlive() && stageTicks >= HORN_TICKS) hornEnds(level);
                } else {
                    muster.march(yard, body, (double) (stageTicks - HORN_TICKS) / MusterDirector.MARCH_IN);
                    if (stageTicks >= ConcordRules.COUPLE_TICKS) couple(level);
                }
            }
            case ALONE -> {
                if (resetIfEmpty(level)) return;
                apart(level);
            }
        }
    }

    /** It looks at the nearest player in the yard, so its finisher has someone to mark. */
    private void aim() {
        Player near = null;
        for (Player p : players()) if (near == null || p.distanceToSqr(this) < near.distanceToSqr(this)) near = p;
        setTarget(near);
    }

    /** The hoists let go: the body is one machine, every coupling it has locked. */
    private void couple(ServerLevel level) {
        ConcordYard y = yard;
        if (y == null) return;
        marching = false;
        thrown = false;
        sortie = 0;
        marked.clear();
        markIn = ConcordRules.MARK_EVERY;
        sortieIn = ConcordRules.sortieEvery(players().size());
        couplings = new ConcordRules.Couplings(body, Resonance.dissonant(level.getServer()));
        shown.clear();
        for (Coupling c : Coupling.values()) if (couplings.has(c)) shown.put(c, State.LOCKED);
        syncCouplings();
        Vec3 anchor = y.middle();
        for (Engine kind : body) {
            FrontierBoss e = muster.engine(kind);
            Muster m = MusterDirector.musterOf(e);
            if (e == null || m == null) continue;
            m.couple();
            if (e instanceof SapperLeviathanEntity worm) {
                worm.musterAnchor(anchor, y.aheadWay());
                m.hold(false);
            } else if (e instanceof CraneForemanEntity crane) {
                crane.musterCouple();
                crane.setCentre(y.middle());
                m.hold(body.contains(Engine.LEVIATHAN));
            } else if (e instanceof IronHarrierEntity harrier) {
                harrier.musterCouple();
                m.hold(body.contains(Engine.FOREMAN));
            }
        }
        ConcordRig.sound(level, position(), ConcordRig.S_COUPLE, 7.0F, 1.0F);
        level.sendParticles(ConcordRig.fx(ConcordRig.P_PULSE), getX(), getY() + 1.0, getZ(), 40, 2.5, 2.0, 2.5, 0.04);
        BossImpact.shake(level, position(), 40.0, 0.6F, 20);
        setPhase(recouples == 0 ? 1 : 3);
        stage(Stage.COUPLED);
    }

    /** One machine: the cover each locked coupling gives, the blows passed to the bar, the lamp's marks, the sorties. */
    private void coupled(ServerLevel level) {
        ConcordYard y = yard;
        ConcordRules.Couplings held = couplings;
        if (y == null || held == null) return;
        tickCouplings(level);
        SapperLeviathanEntity worm = body.contains(Engine.LEVIATHAN) ? muster.worm() : null;
        CraneForemanEntity crane = body.contains(Engine.FOREMAN) ? muster.crane() : null;
        IronHarrierEntity harrier = body.contains(Engine.HARRIER) ? muster.harrier() : null;

        // It drives: the reins check every lunge short.
        if (worm != null) worm.musterRein(held.lungeReach(1.0));
        // It carries: the crane rides the worm's collar, and reaches the whole yard from there.
        Vec3 seat = seat(body, worm != null ? worm.position() : y.middle());
        if (crane != null && worm != null) {
            Muster m = crane.muster();
            if (held.carried()) {
                if (thrown) { // relocked: hoisted back onto the collar
                    thrown = false;
                    crane.setCentre(y.middle());
                }
                m.hold(true);
                crane.musterRide(seat, worm.getYRot());
            } else {
                m.hold(false);
            }
        }
        if (crane != null && !crane.muster().held()) seat = crane.position();
        // It sees: the Harrier sits folded on the mast between sorties.
        if (harrier != null && crane != null) {
            Muster m = harrier.muster();
            if (held.holds(Coupling.PERCH) && sortie <= 0 && (m.held() || harrier.musterFree())) {
                m.hold(true);
                harrier.musterPerch(perch(seat), crane.getYRot());
            } else {
                m.hold(false);
            }
        }
        // The hardware rides the crane's footing.
        Vec3 at = crane != null ? crane.position() : seat;
        setPos(at.x, at.y, at.z);
        if (crane != null) {
            setYRot(crane.getYRot());
            setYBodyRot(crane.getYRot());
        }

        for (Engine kind : body) {
            FrontierBoss e = muster.engine(kind);
            if (e != null) forward(e, kind);
        }
        if (!isAlive()) return;
        if (held.boltsBare() && tickCount % 4 == 0) {
            level.sendParticles(ConcordRig.BOLTS, getX(), getY() + 0.3, getZ(), 4, 1.6, 0.1, 1.6, 0.0);
        }

        if (harrier != null) {
            marks(level, held, worm);
            sorties(held, harrier);
            rim(y, harrier);
        }

        boolean dissonant = Resonance.dissonant(level.getServer());
        boolean splits = recouples == 0 ? ConcordRules.splits(bar(), held.hungOpen())
                : dissonant && recouples == 1 && bar() <= SECOND_SPLIT_AT;
        if (splits && !held.hanging() && muster.quiet() && !feeds()) {
            for (Engine kind : body) {
                FrontierBoss e = muster.engine(kind);
                Muster m = MusterDirector.musterOf(e);
                if (e == null || m == null) continue;
                e.dropBlows();
                m.hold(true);
            }
            level.broadcastEntityEvent(this, Act.SPLIT.event);
            ConcordRig.sound(level, position(), ConcordRig.S_SPRING, 7.0F, 0.5F);
            BossImpact.shake(level, position(), 48.0, 0.8F, 30);
            stage(Stage.SPLITTING);
        }
    }

    /** The lamp sweeps and marks: the worm's next lunges go for whom it marked, shown in the Harrier's red. */
    private void marks(ServerLevel level, ConcordRules.Couplings held, @Nullable SapperLeviathanEntity worm) {
        if (!held.lit(Coupling.PERCH)) {
            marked.clear();
            return;
        }
        if (markLeft > 0 && --markLeft == 0) marked.clear();
        if (--markIn <= 0) {
            markIn = ConcordRules.MARK_EVERY;
            marked.clear();
            List<Player> ps = new ArrayList<>(players());
            for (int i = ConcordRules.marks(ps.size()); i > 0 && !ps.isEmpty(); i--) {
                marked.add(ps.remove(getRandom().nextInt(ps.size())).getUUID());
            }
            markLeft = MARK_HOLD;
            if (!marked.isEmpty()) ConcordRig.sound(level, position(), ConcordRig.S_RELOCK, 3.0F, 2.0F);
        }
        if (tickCount % 4 != 0) return;
        for (UUID id : marked) {
            Player p = level.getPlayerByUUID(id);
            if (p == null) continue;
            level.sendParticles(ConcordRig.MARK, p.getX(), p.getY() + p.getBbHeight() + 0.6, p.getZ(), 3, 0.15, 0.1, 0.15, 0.0);
            level.sendParticles(ConcordRig.MARK, p.getX(), p.getY() + 0.1, p.getZ(), 4, 0.5, 0.0, 0.5, 0.0);
        }
        Player first = marked.isEmpty() ? null : level.getPlayerByUUID(marked.get(0));
        if (worm != null && first != null) worm.setTarget(first);
    }

    /** Between marks the Harrier leaves its perch for a sortie of its own attacks, and comes back. */
    private void sorties(ConcordRules.Couplings held, IronHarrierEntity harrier) {
        if (!held.holds(Coupling.PERCH)) return;
        if (sortie > 0) {
            sortie--;
            return;
        }
        if (--sortieIn <= 0) {
            sortieIn = ConcordRules.sortieEvery(players().size());
            sortie = SORTIE_TICKS;
            harrier.muster().hold(false);
        }
    }

    /** Whoever stands over the rim and is not its quarry (the highest) is stooped on, as in its own fight. */
    private void rim(ConcordYard y, IronHarrierEntity harrier) {
        Player highest = null;
        List<Player> over = new ArrayList<>();
        for (Player p : players()) {
            if (!y.overRim(p.position())) continue;
            over.add(p);
            if (highest == null || p.getY() > highest.getY()) highest = p;
        }
        overRim.keySet().removeIf(id -> over.stream().noneMatch(p -> p.getUUID().equals(id)));
        for (Player p : over) {
            int ticks = overRim.merge(p.getUUID(), 1, Integer::sum);
            if (p == highest || ticks < RIM_TICKS) continue;
            if (harrier.musterStoop(p)) {
                harrier.muster().hold(false);
                sortie = Math.max(sortie, SORTIE_TICKS / 2);
                overRim.put(p.getUUID(), 0);
            }
        }
    }

    /** Apart: the bar is what is left of the engines' shares; when the last share is spent it falls. */
    private void apart(ServerLevel level) {
        ConcordYard y = yard;
        if (y == null) return;
        if (tickCount % 20 == 0) muster.steer(y);
        Vec3 over = y.middle().add(0.0, COLLAR_UP, 0.0);
        setPos(over.x, over.y, over.z);
        float left = muster.barApart();
        if (left <= 0.0F && muster.standing().isEmpty()) {
            setHealth(0.0F);
            DamageSource last = getLastDamageSource();
            for (Engine kind : Engine.values()) {
                FrontierBoss e = muster.engine(kind);
                if (e == null) continue;
                if (e.getKillCredit() instanceof Player p) setLastHurtByPlayer(p);
                if (last == null) last = e.getLastDamageSource();
            }
            die(last != null ? last : damageSources().generic());
            return;
        }
        setHealth(Math.max(1.0F, left * getMaxHealth()));
    }

    /** The horn has ended: who reached the cradle couples again (it takes two); one alone fights on by itself. */
    private void hornEnds(ServerLevel level) {
        float left = bar();
        Set<Engine> in = muster.reached();
        recouples++;
        body.clear();
        body.addAll(in);
        if (ConcordRules.couples(in)) {
            for (Engine kind : in) {
                FrontierBoss e = muster.engine(kind);
                Muster m = MusterDirector.musterOf(e);
                if (e == null || m == null) continue;
                e.dropBlows();
                m.hold(true);
            }
            muster.marchFrom(in);
            marching = true;
            level.broadcastEntityEvent(this, Act.COUPLE.event);
        } else {
            muster.alone(in, left);
            setPhase(3);
            stage(Stage.ALONE);
        }
        ConcordRig.sound(level, position(), ConcordRig.S_COUPLE, 6.0F, 0.8F);
    }

    /**
     * Nobody in the yard for {@link #RESET} ticks: the fight starts over. The engines are hoisted back over the
     * cradle whole, the bar is full and the yard is put back as it was built.
     */
    private boolean resetIfEmpty(ServerLevel level) {
        empty = players().isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        if (empty == RESET) restart(level);
        return true;
    }

    private void restart(ServerLevel level) {
        dropBlows();
        body.clear();
        body.addAll(EnumSet.allOf(Engine.class));
        recouples = 0;
        couplings = null;
        shown.clear();
        marked.clear();
        overRim.clear();
        syncCouplings();
        setHealth(getMaxHealth());
        for (Engine kind : body) {
            FrontierBoss e = muster.engine(kind);
            Muster m = MusterDirector.musterOf(e);
            if (e == null || m == null) continue;
            e.dropBlows();
            m.couple();
            m.hold(true);
        }
        if (yard != null) yard.restore(level);
        muster.marchFrom(body);
        marching = false;
        level.broadcastEntityEvent(this, Act.COUPLE.event);
        setPhase(1);
        stage(Stage.COUPLING);
    }

    // ---- its finisher, its end ----

    /** Fed to the Worm needs the crane on the worm's collar: the hook and the jaws in one body, the bedplate locked. */
    @Override
    protected boolean canFinish() {
        return super.canFinish() && stage() == Stage.COUPLED && stagger <= 0 && couplings != null
                && body.contains(Engine.LEVIATHAN) && body.contains(Engine.FOREMAN) && couplings.holds(Coupling.BEDPLATE);
    }

    /** Fed to the Worm is the crane's hook and the worm's jaws: they play its beats too (their {@code shared_*} clips). */
    @Override
    protected List<FrontierBoss> finisherPartners() {
        List<FrontierBoss> out = new ArrayList<>(2);
        for (Engine kind : new Engine[] {Engine.FOREMAN, Engine.LEVIATHAN}) {
            FrontierBoss e = muster.engine(kind);
            if (e != null) out.add(e);
        }
        return out;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel level)) return;
        for (Engine kind : Engine.values()) {
            Muster m = muster.muster(kind);
            if (m != null) m.fall();
        }
        ConcordRig.sound(level, position(), ConcordRig.S_SPRING, 8.0F, 0.4F);
        FoundryData.get(level.getServer()).setFlag(FLAG);
        Resonance.bossFell(level.getServer(), FLAG);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.concord_engine.defeated"), false);
    }

    @Override
    protected int deathTicks() {
        return ConcordRig.DEATH_TICKS;
    }

    @Override
    protected void deathBeat(int deathTime) {
        if (!(level() instanceof ServerLevel level) || deathTime % 10 != 0) return;
        for (Engine kind : Engine.values()) {
            FrontierBoss e = muster.engine(kind);
            if (e == null) continue;
            Vec3 at = e.getBoundingBox().getCenter();
            level.sendParticles(ConcordRig.fx(ConcordRig.P_STEAM), at.x, at.y, at.z, 10, 2.0, 1.5, 2.0, 0.05);
        }
    }

    @Override
    protected void deathEnd(ServerLevel level) {
        for (Engine kind : Engine.values()) {
            FrontierBoss e = muster.engine(kind);
            if (e == null) continue;
            BossImpact.shake(level, e.getBoundingBox().getCenter(), 40.0, 0.8F, 30);
            e.discard();
        }
        super.deathEnd(level);
    }

    /** A discard (a wipe, a command): the engines go with it. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !isDeadOrDying() && !level().isClientSide) {
            for (Engine kind : Engine.values()) {
                FrontierBoss e = muster.engine(kind);
                if (e != null) e.discard();
            }
        }
        super.remove(reason);
    }

    // ---- plumbing ----

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!ConcordRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    /** The reins run down to the worm's jaws and the perch stands on the mast: draw it from well outside its box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(16.0, 14.0, 16.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (yard != null) yard.save(tag);
        muster.save(tag);
        tag.putString("Stage", stage().name());
        tag.putInt("StageTicks", stageTicks);
        tag.putInt("Recouples", recouples);
        tag.putBoolean("Marching", marching);
        int in = 0;
        for (Engine kind : body) in |= 1 << kind.ordinal();
        tag.putInt("Body", in);
    }

    /** The couplings are not saved: a body loaded coupled has every coupling it has locked afresh. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        yard = ConcordYard.load(tag);
        muster.load(tag);
        Stage stage;
        try {
            stage = Stage.valueOf(tag.getString("Stage"));
        } catch (IllegalArgumentException unknown) {
            stage = Stage.COUPLED;
        }
        entityData.set(STAGE, stage.ordinal());
        stageTicks = tag.getInt("StageTicks");
        recouples = tag.getInt("Recouples");
        marching = tag.getBoolean("Marching");
        if (tag.contains("Body")) {
            body.clear();
            for (Engine kind : Engine.values()) if ((tag.getInt("Body") >> kind.ordinal() & 1) != 0) body.add(kind);
        }
        if (stage == Stage.COUPLED) {
            couplings = new ConcordRules.Couplings(body, level().getServer() != null && Resonance.dissonant(level().getServer()));
            for (Coupling c : Coupling.values()) if (couplings.has(c)) shown.put(c, State.LOCKED);
            syncCouplings();
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        ConcordRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
