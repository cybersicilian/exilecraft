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
 * comes. Left for slice 2 (#3105): the spires and breaker stands as blocks, Backfeed, Live Water, the Ring Main's live
 * spokes and the Sag, Arc Motes, the Crown Charge and the Grand Fall, the third phase, Dissonant and Hollow.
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

    /** Its blows, each its own damage type ({@code exile_frontier:arc_tyrant_<name>}), for the death message. */
    enum Blow {
        SWAT, LASH, LANDFALL, STROKE, SAG, MOTE, CHARGE;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("arc_tyrant_" + name().toLowerCase(Locale.ROOT)));
    }

    /** 0 perched, 1 riding an arc (hidden), 2 earthed. */
    private static final EntityDataAccessor<Byte> STATE =
            SynchedEntityData.defineId(ArcTyrantEntity.class, EntityDataSerializers.BYTE);
    /** Its crown's spin, degrees a tick; the client turns the crown by it. */
    private static final EntityDataAccessor<Byte> SPIN =
            SynchedEntityData.defineId(ArcTyrantEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final TyrantAttacks attacks = new TyrantAttacks(this);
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
                .add(Attributes.MAX_HEALTH, 4800.0)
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
        if (riding() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        float taken = earthed() ? amount * EARTHED_TAKES : amount;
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
        attacks.tickHazards(level);
        if (resetIfEmpty()) return;
        if (!windingUp() && !earthed() && !riding()) phases();
        setDeltaMovement(Vec3.ZERO);
        attacks.tick(level);
    }

    private void phases() {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= RING_MAIN_AT) setPhase(2);
        else if (phase() < 3 && share <= CROWN_AT) setPhase(3);
    }

    /** The Ring Main's closing and the Crown Charge are slice 2's (#3105): until then it rides to its spire's cap. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel)) return;
        dropBlows();
        attacks.cancel();
        act(Act.RECOIL);
        windup(TyrantRig.RECOIL_TELL + 40, null, () -> {});
    }

    /** No player near the spires for {@link #RESET} ticks: it perches and heals 1% a second (the built pattern). */
    private boolean resetIfEmpty() {
        if (arena.centre().equals(BlockPos.ZERO)) return false;
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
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
            TyrantRig.sound(server, position(), TyrantRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.arc_tyrant.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) attacks.clear(server);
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        spire = tag.getInt("Spire");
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
