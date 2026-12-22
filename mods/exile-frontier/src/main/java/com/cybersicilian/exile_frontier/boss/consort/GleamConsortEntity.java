package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.consort.ConsortRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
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
 * The Gleam Consort (docs/bosses/12-gleam-consort.md): Act 9's slime of the outer End, a 4-block cube of violet ender
 * gel under a cracked white-enamel veil, with starlight caught in its prism core. Its verb is the group's: <b>cut your
 * friend out</b>. It swallows one of you whole, and the rest carve the captive out of its glaze.
 *
 * <p>Slice 1 (#3025, not compiled): the body, its parts ({@link ConsortRig#PARTS}), its clips and cues, its summon for
 * the omen, its finisher Digested ({@link ConsortFinisher}), the Courtship's minors and the plunge
 * ({@link ConsortAttacks}: the shard fan of its own {@link GleamShard}s, the blink burst, the plunge onto a ring that
 * follows, then locks), and the Veil at half health as a held, untouchable scene.
 *
 * <p>Slice 2 (#3147, not compiled): the swallow and the cradle ({@link ConsortSwallow}), with its fans while burdened
 * and Hollow's mark; the gleam rim, its void catch and the arena's rules ({@link ConsortArena}); the gleamlets
 * ({@link GleamletEntity}); the Veil's Second Starfall, the starfall and the prism lance ({@link ConsortLate}); the
 * refracted fan and the plunge pair ({@link ConsortAttacks}); the Glazed Crown ({@link GlazedCrownItem}); and
 * Dissonant's Pair ({@link ConsortPair}). Left alone for {@link #RESET} ticks it heals; {@link #LEAVE} more and the
 * rim sinks, the arena is put back and the crown lies on the bed again.
 */
public class GleamConsortEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/gleam_consort";
    /** Health share where the Veil comes (phase 2), and Dissonant's Pair (phase 3). */
    static final float VEIL_AT = 0.5F, PAIR_AT = 0.25F;
    /** The leash: past this from the bed it blinks home. The Hollow seal's radius. */
    static final double LEASH = 14.0, SEAL = 17.0, PRESENT = 24.0;
    /** Ticks with no player within {@link #PRESENT} before it settles into its bed and heals. */
    static final int RESET = 400, LEAVE = 200;
    /** Drifting, blocks a tick (slower than walking), and turning toward its mark between blows, degrees a tick. */
    static final double DRIFT = 0.12;
    private static final float TURN = 4.0F;

    /** What its body is doing, for the client's loop. */
    public enum State { DRIFT, BURDENED, LANCE }

    /** Its blows, each its own damage type ({@code exile_frontier:gleam_consort_<name>}), for the death message. */
    enum Blow {
        SHARD, PLUNGE, TOUCH, STAR, LANCE, DIGEST, SPIT;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("gleam_consort_" + name().toLowerCase(Locale.ROOT)));
    }

    private static final EntityDataAccessor<Byte> STATE =
            SynchedEntityData.defineId(GleamConsortEntity.class, EntityDataSerializers.BYTE);
    /** The core's light, 0 to 255: it dims through a blink and blazes in the Veil (the glow layer reads it). */
    private static final EntityDataAccessor<Byte> CORE =
            SynchedEntityData.defineId(GleamConsortEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final ConsortAttacks attacks = new ConsortAttacks(this);
    private final ConsortSwallow swallow = new ConsortSwallow(this);
    private final ConsortArena rim = new ConsortArena(this);
    private final ConsortPair pair = new ConsortPair(this);
    /** A plunge in the air: its arc, how far through, and what its landing does. */
    private @Nullable Leap flight;
    private int flightAt;
    private @Nullable Runnable landed;
    private int empty;
    private int veil;

    public GleamConsortEntity(EntityType<? extends GleamConsortEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_12, SEAL);
    }

    /**
     * Act 9's side boss, levels 75 to 85: below the Selenarch's 4500, as an optional rung (README § Boss health). Its
     * attack damage is the plunge's blow, the unit its other blows are weighed in.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 27000.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 18.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return ConsortRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte) State.DRIFT.ordinal());
        builder.define(CORE, (byte) 200);
    }

    // ---- what its parts ask ----

    /** Client and server: its state, for the loop its model plays. */
    public State state() {
        return State.values()[Mth.clamp(entityData.get(STATE), 0, State.values().length - 1)];
    }

    void setState(State state) {
        entityData.set(STATE, (byte) state.ordinal());
    }

    /** Client: the core's light, 0 to 1. */
    public float coreLight() {
        return (entityData.get(CORE) & 0xFF) / 255.0F;
    }

    void setCoreLight(float light) {
        entityData.set(CORE, (byte) Mth.clamp(Math.round(light * 255.0F), 0, 255));
    }

    BossArena arena() {
        return arena;
    }

    /** In the Veil, or tearing in two: it can't be hurt and every tell has faded. */
    boolean veiled() {
        return veil > 0 || pair.splitting();
    }

    /** The gleam rim and the arena's rules (#3147). */
    ConsortArena rimArena() {
        return rim;
    }

    /** Dissonant's Pair (#3147). */
    ConsortPair pair() {
        return pair;
    }

    /** The second half of the Pair: it has no bar of its own. */
    void asTwin() {
        bossEvent.setVisible(false);
    }

    /** The swallow and the cradle (#3147). */
    ConsortSwallow swallow() {
        return swallow;
    }

    /** Its blows (its shards ask it who a volley has struck). */
    ConsortAttacks attacks() {
        return attacks;
    }

    /** Busy: winding a blow, in the air on a plunge, or in the Veil. */
    boolean busy() {
        return windingUp() || flight != null || veiled() || swallow.burdened() || swallow.shattered();
    }

    /** The bed it rose from (the arena's centre), or where it hangs when it has none. */
    Vec3 bed() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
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

    /** Players in the fight within {@code radius} (and 24 up: wings are fair play). */
    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 24.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    float damage(float weight) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight;
    }

    /** A blow on {@code victim}: its share of the plunge's damage, thrown {@code up}. True when it landed. */
    boolean strike(LivingEntity victim, Blow blow, float weight, double up) {
        if (blow != Blow.DIGEST && swallow.holds(victim)) return false; // the captive is shielded from all but digestion
        if (pair.paired() && level() instanceof ServerLevel here) {
            GleamConsortEntity half = pair.other(here);
            if (half != null && half.swallow.holds(victim)) return false; // from either half
        }
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, damage(weight))) return false;
        if (up > 0.0) {
            victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, up, 0.0));
            victim.hurtMarked = true;
        }
        return true;
    }

    /** Flies {@code leap} (a plunge: up, across and down onto its ring), then {@code onLand} once down. */
    void fly(Leap leap, Runnable onLand) {
        flight = leap;
        flightAt = 0;
        landed = onLand;
    }

    private void tickFlight() {
        if (flight == null) return;
        flight.carry(this, ++flightAt);
        if (flightAt < flight.ticks()) return;
        Leap.release(this);
        flight = null;
        Runnable then = landed;
        landed = null;
        if (then != null) then.run();
    }

    // ---- its fight ----

    /** A slime of the End: it falls nowhere and floats over its own drips. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (veiled() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (pair.twin() && level() instanceof ServerLevel here) { // one pool: a blow on the twin lands on the first
            GleamConsortEntity first = pair.other(here);
            if (first == null) return false;
            pair.flinch(here, amount);
            return first.hurt(source, amount);
        }
        if (!level().isClientSide && amount > 0.0F) amount = swallow.taken(source, amount);
        return super.hurt(source, amount);
    }

    /** The tick its rim last rose or kept its rules on, so the reveal's last tick doesn't count twice. */
    private int rimTick = -1;

    /**
     * The rim rises as it does, out of the bed, and keeps the arena's rules through its reveal. The reveal holds it
     * ({@link #isImmobile}: no AI step runs), so while it lasts the rim is kept from here; counted only in {@link
     * #customServerAiStep}, the rim stood a reveal's length late and nobody falling in that time was caught.
     */
    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel level && isAlive() && revealing() && !pair.twin()) tickRim(level);
        super.aiStep();
    }

    private void tickRim(ServerLevel level) {
        if (rimTick == tickCount) return;
        rimTick = tickCount;
        if (!rim.up()) rim.raise(level);
        rim.tick(level);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (pair.twin()) {
            tickTwin(level);
            return;
        }
        tickRim(level);
        if (revealing()) return;
        tickFlight();
        swallow.tick(level);
        attacks.tickHazards(level);
        if (veil > 0) {
            tickVeil(level);
            return;
        }
        if (pair.tick(level)) return;
        if (resetIfEmpty(level)) return;
        if (!busy()) phases(level);
        if (flight != null) return;
        boolean paired = pair.other(level) != null;
        if (!paired && bed().distanceTo(position()) > LEASH && !busy()) {
            attacks.blinkHome(level);
            return;
        }
        LivingEntity target = getTarget();
        if (paired) {
            if (!busy()) pair.keepPost(level);
        } else if (target != null && target.isAlive() && !busy()) approach(target);
        attacks.tick(level);
        attacks.touch(level);
    }

    /** The Pair's second half: it keeps its post across the bed, fans and plunges when the first calls, and no more. */
    private void tickTwin(ServerLevel level) {
        GleamConsortEntity first = pair.other(level);
        if (first == null) {
            if (++empty > 40) discard(); // its first is gone
            return;
        }
        empty = 0;
        bossEvent.setVisible(false);
        setHealth(Math.max(1.0F, first.getHealth()));
        tickFlight();
        attacks.tickHazards(level);
        pair.tick(level);
        if (!windingUp() && flight == null) pair.keepPost(level);
        attacks.touch(level);
    }

    /** Between blows it turns to its mark and drifts after it, never past its leash. */
    private void approach(LivingEntity target) {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        if (distanceTo(target) <= 6.0) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, DRIFT / 0.24 * 2.0);
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= VEIL_AT) setPhase(2);
        else if (phase() < 3 && share <= PAIR_AT && Resonance.dissonant(level.getServer())) setPhase(3);
    }

    /** Each phase's beat: the Veil at half health; Dissonant's Pair is slice 2's (#3025), a held reel until then. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        attacks.fadeAll();
        swallow.release(level); // any captive is spat out at once, with grace
        if (to == 2) {
            veil = ConsortRig.VEIL_TICKS;
            act(Act.VEIL);
            ConsortRig.sound(level, position(), ConsortRig.S_VEIL, 4.0F, 1.0F);
            BossImpact.shake(level, position(), 40.0, 0.5F, 30);
            rim.crystallise(level);
        } else {
            pair.begin(level); // Dissonant: it tears in two
        }
    }

    /**
     * The Veil (the memorable moment): 160 ticks untouchable over its bed, its plates out as a star, the core blazing;
     * the starfall it calls lands in slice 2. Then the gel clears and phase two begins.
     */
    private void tickVeil(ServerLevel level) {
        int t = ConsortRig.VEIL_TICKS - veil--;
        setCoreLight(t < 40 ? 0.8F + t / 200.0F : t < 140 ? 1.0F : 0.85F);
        if (t >= 40 && t < 140 && t % 4 == 0) {
            Vec3 core = position().add(0.0, getBbHeight() * 0.6, 0.0);
            level.sendParticles(ConsortRig.fx(ConsortRig.P_MOTE), core.x, core.y, core.z, 6, 2.0, 1.0, 2.0, 0.04);
        }
        attacks.late().veil(level, t); // the Second Starfall: six stars between ticks 60 and 140
        if (veil == 0) ConsortRig.sound(level, position(), ConsortRig.S_CHIME_LOCK, 3.0F, 1.4F);
    }

    /** No player within {@link #PRESENT} of its bed for {@link #RESET} ticks: it settles in and heals to full. */
    private boolean resetIfEmpty(ServerLevel level) {
        if (arena.centre().equals(BlockPos.ZERO)) return false;
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        heal(getMaxHealth() * 0.02F / 20.0F);
        if (empty >= RESET + LEAVE) { // the rim sinks, the arena is put back, and the crown lies on the bed again
            swallow.release(level);
            swallow.forget();
            attacks.clear(level);
            pair.end(level);
            rim.returnCrown(level);
            rim.restore(level);
            discard();
        }
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(ConsortRig.fx(ConsortRig.P_CHIP), at.x, at.y, at.z, 30, 0.8, 0.6, 0.8, 0.12);
        if (zone.equals(ConsortRig.SPIKE_C)) {
            level.sendParticles(ConsortRig.fx(ConsortRig.P_GLINT), at.x, at.y, at.z, 24, 0.6, 0.6, 0.6, 0.1);
        }
        act(Act.STAGGER); // it jolts back and wobbles as a struck jelly does
        reel(12);
    }

    /** The reveal: it rises out of the gel bed over 60 ticks, held still while the bar fills. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (ticks < ConsortRig.SUMMON_TICKS) windup(ConsortRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        if (pair.twin()) { // the twin has no death of its own
            discard();
            return;
        }
        super.die(source);
        if (flight != null) Leap.release(this);
        flight = null;
        if (level() instanceof ServerLevel server) {
            attacks.clear(server);
            swallow.release(server);
            pair.end(server);
            rim.restore(server);
            ConsortRig.sound(server, position(), ConsortRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.gleam_consort.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel server) swallow.release(server);
        if (reason.shouldDestroy() && level() instanceof ServerLevel server && !pair.twin()) {
            attacks.clear(server);
            pair.end(server);
            rim.restore(server);
        }
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return ConsortRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!ConsortRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Its crown stands six blocks up and the Veil's star is nine and a half across. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 3.0, 4.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        tag.putInt("Veil", veil);
        rim.save(tag);
        pair.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        veil = tag.getInt("Veil");
        rim.load(tag);
        pair.load(tag);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        ConsortRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
