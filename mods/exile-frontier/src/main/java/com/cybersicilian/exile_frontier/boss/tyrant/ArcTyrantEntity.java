package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.tyrant.TyrantRig.Act;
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
 * The Arc Tyrant, Crowned Thunder (docs/bosses/18-arc-tyrant.md): a copper tyrant with a coil for a chest and a crown of
 * lamps, perched on the caps of a forest of spires and riding its own lightning between them. Its verb is <b>earth
 * it</b>: be at the spire it is leaping to as the stroke comes, and it comes down that spire and lies clamped at its
 * foot, where it can be hurt.
 *
 * <p>Slice 1 (#3105, not compiled): the body ({@link TyrantRig#PARTS}: the coil, the claws, the crown's eight
 * segments), its clips and cues, its descent for the omen, its finisher Earthed ({@link TyrantFinisher}), the hunted
 * player, and phase one ({@link TyrantAttacks}: Ride the Arc with its leader, Landfall, the earthing, the Spark Swat and
 * Recoil while earthed, the Busbar Lash). The spires are six caps on a ring about its centre, {@link #CAP_UP} blocks
 * up; the plan's breaker stand at each spire's foot is stood in for by a player standing at the foot as the stroke
 * comes.
 *
 * <p>Slice 2 (#3146, not compiled): the wheel ({@link TyrantWheel}: the spires and the throne as columns, the six
 * breaker stands with their switches and lamps, the Ring Main's live spokes, Live Water), so it is earthed by a thrown
 * breaker and picks only live spires; Backfeed when none is left, the Forked Leader, a crown segment lost to each
 * phase-three earthing ({@link TyrantAttacks}); the Ring Main's closing at 70% and the Crown Charge with its Trips, the
 * Grand Earthing and the Crown Discharge ({@link TyrantCrown}).
 *
 * <p>The leftovers (#3453, not compiled): the wheel's pools, causeways and parapet, and stands wired in pairs with
 * Fulgurium wire ({@link TyrantWheel}, {@link FulguriumWireBlock}); the black sky of the Crown Charge
 * ({@link TyrantSky}, {@link #dark}); the Grounding band (Exile Core's {@code Grounding}, worn as Exile Tinkers'
 * modifier), which halves Live Water and keeps its wearer out of Charged Air; Dissonant's third fork, fourth Trip and
 * Ground Fault at 12% ({@link TyrantFault}); Hollow's hunted lineman ({@link #linemanEarthed}) and sealed parapet.
 */
public class ArcTyrantEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/arc_tyrant";
    /** Health shares where phase two (the Ring Main) and phase three (the Crown) start. */
    static final float RING_MAIN_AT = 0.70F, CROWN_AT = 0.35F;
    /** Its spires: how many, on what ring about its centre, and how high their caps stand. */
    static final int SPIRES = 6;
    static final double SPIRE_RING = 12.0, CAP_UP = 24.0;
    static final double LEASH = 30.0, SEAL = 32.0, PRESENT = 40.0;
    static final int RESET = 200;
    /** Earthed, it takes this much more from every hit. */
    static final float EARTHED_TAKES = 1.5F;
    /** Ticks a hit counts toward who it hunts. */
    static final int HUNT_MEMORY = 200;
    /** Hollow: ticks the player who threw the breaker that earthed it is hunted, over the damage rule. */
    static final int LINEMAN_HUNT = 400;

    /** Its blows, each its own damage type ({@code exile_frontier:arc_tyrant_<name>}), for the death message. */
    enum Blow {
        SWAT, LASH, LANDFALL, STROKE, SAG, MOTE, CHARGE, SPOKE, WATER, BACKFEED, TRIP, DISCHARGE;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("arc_tyrant_" + name().toLowerCase(Locale.ROOT)));
    }

    /** 0 perched, 1 riding an arc (hidden), 2 earthed. */
    private static final EntityDataAccessor<Byte> STATE =
            SynchedEntityData.defineId(ArcTyrantEntity.class, EntityDataSerializers.BYTE);
    /** Its crown's spin, degrees a tick; the client turns the crown by it. */
    private static final EntityDataAccessor<Byte> SPIN =
            SynchedEntityData.defineId(ArcTyrantEntity.class, EntityDataSerializers.BYTE);

    /** The Crown Charge runs: the sky is black on every client near it. */
    private static final EntityDataAccessor<Boolean> DARK =
            SynchedEntityData.defineId(ArcTyrantEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final TyrantAttacks attacks = new TyrantAttacks(this);
    private final TyrantWheel wheel = new TyrantWheel(this);
    private final TyrantCrown crown = new TyrantCrown(this);
    private final TyrantFault fault = new TyrantFault(this);
    /** What players have placed inside the parapet since the wheel went up: it crackles, then pops (#3459). */
    private final TyrantPlaced.Note placed = new TyrantPlaced.Note();
    /** Hollow: the lineman it hunts, and the game time it stops. */
    private @Nullable UUID lineman;
    private long linemanUntil;
    /** Game time the Ring Main's closing ends: until then nothing hurts it. */
    private long closingUntil;
    /** Damage each player dealt it lately, with when: the most of it is hunted. */
    private final Map<UUID, float[]> dealt = new HashMap<>();
    private int empty;
    /** The spire it is on (0 to 5), and the crown's turn on this client (degrees). */
    private int spire;
    private float crownTurn, crownTurnO;

    public ArcTyrantEntity(EntityType<? extends ArcTyrantEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
        setNoGravity(true);
    }

    /**
     * Act 10's Reach boss, level 92, set as flat numbers until the first playtest. Its attack damage is the Landfall's
     * (25% of an on-band player's health), the unit its other blows are weighed in.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40500.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.FOLLOW_RANGE, 56.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 16.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return TyrantRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte) 0);
        builder.define(SPIN, TyrantRig.SPIN_REST);
        builder.define(DARK, false);
    }

    // ---- what its parts ask ----

    public boolean earthed() {
        return entityData.get(STATE) == 2;
    }

    /** Riding an arc: the renderer draws nothing, the leader's line is all there is. */
    public boolean riding() {
        return entityData.get(STATE) == 1;
    }

    /** Client: the crown's turn (degrees) at {@code partial} of this tick. */
    public float crownTurn(float partial) {
        return Mth.lerp(partial, crownTurnO, crownTurn);
    }

    /** The Crown Charge runs: the sky is black (client: {@code TyrantSkyClient}). */
    public boolean dark() {
        return entityData.get(DARK);
    }

    void setDark(boolean dark) {
        entityData.set(DARK, dark);
    }

    TyrantFault fault() {
        return fault;
    }

    /** Whether the player who threw an earthing breaker is hunted for it: Hollow only. */
    static boolean huntsLineman(boolean hollow, @Nullable UUID thrower) {
        return hollow && thrower != null;
    }

    /**
     * It was earthed at spire {@code at}. In Hollow the player who threw that breaker is the hunted for the next
     * {@link #LINEMAN_HUNT} ticks, over the damage rule: its next jump and lash come their way.
     */
    void linemanEarthed(ServerLevel level, int at) {
        UUID by = wheel.thrower(at);
        if (!huntsLineman(Resonance.hollow(level.getServer()), by)) return;
        lineman = by;
        linemanUntil = level.getGameTime() + LINEMAN_HUNT;
        Player p = level.getPlayerByUUID(by);
        if (p != null) TyrantRig.sound(level, p.position(), TyrantRig.S_HUNTED, 2.0F, 0.7F);
    }

    void setState(int state) {
        entityData.set(STATE, (byte) state);
    }

    void spin(byte degreesATick) {
        entityData.set(SPIN, degreesATick);
    }

    @Override
    public void tick() {
        super.tick();
        crownTurnO = crownTurn;
        if (isAlive()) crownTurn = (crownTurn + entityData.get(SPIN)) % 360.0F;
        if (crownTurn < crownTurnO) crownTurnO -= 360.0F; // so the lerp across a wrap turns forward, not back round
    }

    TyrantAttacks attacks() {
        return attacks;
    }

    TyrantWheel wheel() {
        return wheel;
    }

    TyrantPlaced.Note placed() {
        return placed;
    }

    TyrantCrown crown() {
        return crown;
    }

    /**
     * The live spire nearest {@code at}: never the one it is on, never {@code except}, never one whose breaker is
     * thrown (it only picks live spires as a leader starts). -1 when every other spire is grounded: Backfeed.
     */
    int liveSpireNear(Vec3 at, int except) {
        return liveSpireNear(at, except, -1);
    }

    /** The same, never {@code except} nor {@code alsoExcept}: Dissonant's third fork. */
    int liveSpireNear(Vec3 at, int except, int alsoExcept) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < SPIRES; i++) {
            if (i == spire || i == except || i == alsoExcept || wheel.grounded(i)) continue;
            double d = foot(i).distanceToSqr(at.x, foot(i).y, at.z);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** An earthing in phase three costs it a crown segment: the next one still lit goes dark and falls. */
    void loseSegment() {
        for (int i = 0; i < TyrantRig.SEGMENTS; i++) {
            if (parts().broken(TyrantRig.segment(i))) continue;
            parts().shatter(TyrantRig.segment(i), false);
            return;
        }
    }

    Vec3 centre() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    int spire() {
        return spire;
    }

    void setSpire(int i) {
        spire = i;
    }

    /** Spire {@code i}'s cap, where it perches. */
    Vec3 cap(int i) {
        double a = Math.PI * 2.0 * i / SPIRES;
        Vec3 c = centre();
        return new Vec3(c.x + Math.cos(a) * SPIRE_RING, c.y + CAP_UP, c.z + Math.sin(a) * SPIRE_RING);
    }

    /** Spire {@code i}'s foot, where its breaker stand is and where it lies when earthed. */
    Vec3 foot(int i) {
        Vec3 cap = cap(i);
        return new Vec3(cap.x, centre().y, cap.z);
    }

    /** The live spire nearest {@code at}, never the one it is on (the jump rule). */
    int nearestSpire(Vec3 at) {
        int best = (spire + 1) % SPIRES;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < SPIRES; i++) {
            if (i == spire) continue;
            double d = foot(i).distanceToSqr(at.x, foot(i).y, at.z);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** Who it hunts: the player who dealt it the most in the last {@link #HUNT_MEMORY} ticks, else its target. */
    @Nullable Player hunted() {
        long now = level().getGameTime();
        if (lineman != null) { // Hollow: the lineman who earthed it, over the damage rule
            if (now >= linemanUntil) lineman = null;
            else for (Player p : players(PRESENT)) if (p.getUUID().equals(lineman)) return p;
        }
        Player best = null;
        float most = 0.0F;
        for (Player p : players(PRESENT)) {
            float[] d = dealt.get(p.getUUID());
            if (d != null && now - (long) d[1] <= HUNT_MEMORY && d[0] > most) {
                most = d[0];
                best = p;
            }
        }
        if (best == null && getTarget() instanceof Player p && p.isAlive()) best = p;
        if (best == null) {
            List<Player> near = players(PRESENT);
            if (!near.isEmpty()) best = near.get(0);
        }
        return best;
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

    /** Players in the fight within {@code radius} (its spires stand high: the box reaches down to the floor). */
    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, CAP_UP + 8.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** A blow on {@code victim}: its share of the Landfall's damage, thrown {@code back} blocks from {@code from}. */
    boolean strike(LivingEntity victim, Blow blow, float weight, Vec3 from, double back) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        if (back > 0.0) {
            Vec3 away = victim.position().subtract(from).multiply(1.0, 0.0, 1.0).normalize();
            victim.setDeltaMovement(away.scale(back * 0.4).add(0.0, 0.4, 0.0));
            victim.hurtMarked = true;
        }
        return true;
    }

    // ---- its fight ----

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Riding, nothing reaches it; earthed, it takes half again; every hit counts toward who it hunts. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if ((riding() || level().getGameTime() < closingUntil)
                && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (fault.running() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        float taken = !earthed() ? amount : amount * (crown.grand() ? TyrantCrown.GRAND_TAKES : EARTHED_TAKES);
        // the Ground Fault ends on its third earthing and nothing sooner: it keeps its last point of health till then
        if (fault.spared() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            taken = Math.min(taken, getHealth() - 1.0F);
            if (taken <= 0.0F) return false;
        }
        boolean hit = super.hurt(source, taken);
        if (hit && !level().isClientSide && source.getEntity() instanceof Player p) {
            float[] d = dealt.computeIfAbsent(p.getUUID(), k -> new float[2]);
            long now = level().getGameTime();
            if (now - (long) d[1] > HUNT_MEMORY) d[0] = 0.0F;
            d[0] += taken;
            d[1] = now;
        }
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (arena.centre().equals(BlockPos.ZERO)) arena.setCentre(blockPosition()); // hatched from an egg: here is its throne's foot
        attacks.tickHazards(level);
        if (resetIfEmpty()) return;
        if (!wheel.raised() && !players(PRESENT).isEmpty()) wheel.raise(level);
        wheel.tick(level);
        placed.tick(level);
        if (!windingUp() && !earthed() && !riding() && !crown.active() && !fault.active()) phases();
        setDeltaMovement(Vec3.ZERO);
        crown.tick(level);
        fault.tick(level);
        attacks.tick(level);
    }

    private void phases() {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= RING_MAIN_AT) setPhase(2);
        else if (phase() < 3 && share <= CROWN_AT) setPhase(3);
        else if (phase() == 3 && share <= TyrantFault.AT && Resonance.dissonant(getServer())) setPhase(4); // the Ground Fault
    }

    /** Ticks the Ring Main takes to close at 70%, when nothing hurts it. */
    static final int CLOSING = 100;

    /**
     * At 70% the Ring Main closes: it rides to the throne's top, the six spokes light one by one, each on its note,
     * and two stay live; {@link #CLOSING} ticks, when nothing hurts it. At 35%, the first Crown Charge.
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        dropBlows();
        attacks.cancel();
        if (to >= 4) {
            crown.cancel(level);
            fault.begin(level);
            return;
        }
        if (to >= 3) {
            crown.start(level);
            return;
        }
        Vec3 top = crown.throneTop();
        setPos(top.x, top.y, top.z);
        act(Act.RECOIL);
        closingUntil = level.getGameTime() + CLOSING;
        for (int i = 0; i < SPIRES; i++) {
            int spoke = i;
            windup(20 + 12 * i, null, () -> {
                Vec3 foot = foot(spoke);
                TyrantRig.sound(level, foot, TyrantRig.S_SPOKE_RISE, 4.0F, 0.7F + 0.1F * spoke);
                level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), foot.x, foot.y + 1.0, foot.z, 20, 0.4, 1.0, 0.4, 0.1);
            });
        }
        windup(CLOSING, null, attacks::rideHome);
    }

    /** No player near the spires for {@link #RESET} ticks: it perches and heals 1% a second (the built pattern). */
    private boolean resetIfEmpty() {
        if (arena.centre().equals(BlockPos.ZERO)) return false;
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        if (empty == RESET && level() instanceof ServerLevel level) { // the fight is over: the wheel is as it was
            dropBlows();
            attacks.cancel();
            crown.cancel(level);
            fault.cancel();
            lineman = null;
            wheel.clear(level);
            placed.clear();
            attacks.rideHome();
        }
        if (earthed() || riding()) attacks.rideHome();
        if (tickCount % 20 == 0) heal(getMaxHealth() * 0.01F);
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), at.x, at.y, at.z, 30, 0.6, 0.6, 0.6, 0.25);
        if (zone.startsWith("crown_seg")) {
            level.sendParticles(TyrantRig.fx(TyrantRig.P_FLARE), at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (!earthed()) act(Act.STAGGER);
        reel(10);
    }

    /** The reveal: a real bolt hits the throne spire and it comes down it, held still while the bar fills. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (ticks < TyrantRig.SUMMON_TICKS) windup(TyrantRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        spin(TyrantRig.SPIN_NONE);
        if (level() instanceof ServerLevel server) {
            attacks.clear(server);
            crown.cancel(server);
            wheel.clear(server);
            placed.clear();
            TyrantRig.sound(server, position(), TyrantRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG);
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.arc_tyrant.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            attacks.clear(server);
            crown.cancel(server);
            wheel.clear(server);
        }
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return TyrantRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!TyrantRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Its arms swing four out and its tail hangs four below the body. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 4.0, 4.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        tag.putInt("Spire", spire);
        wheel.save(tag);
        placed.save(tag);
        crown.save(tag);
        fault.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        spire = tag.getInt("Spire");
        wheel.load(tag);
        placed.load(tag);
        crown.load(tag);
        fault.load(tag);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        TyrantRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
