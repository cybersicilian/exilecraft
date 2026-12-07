package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrumRig.Act;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.Comparator;
import java.util.List;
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
 * cells on her back crack, the swarm boils into the dome, and she comes out of it faster.
 *
 * <p>Slice 1: the spawn egg wakes her anywhere and the arena's centre is where she woke; the spoke she dances along is
 * drawn on the floor as she turns, standing in for the Royal Chamber's dial. The chamber, its smoke pots and honey,
 * the Uncapping Knife and the phase-two curtain are later slices (#2580, #2581).
 */
public class ThrummotherEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/thrummother";
    static final float SWARM_AT = 0.5F;
    /** The chamber's wall (she never passes it), how far players count, the leash and the Hollow seal. */
    static final double WALL = 16.0, PRESENT = 24.0, LEASH = 16.0, SEAL = 18.0, FLOOR = 4.0;
    static final int SWARMING = 100, RESET = 200;

    private static final EntityDataAccessor<Boolean> FLYING =
            SynchedEntityData.defineId(ThrummotherEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> GLOW =
            SynchedEntityData.defineId(ThrummotherEntity.class, EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final ThrumDance dance = new ThrumDance(this);
    private final ThrumCharge charge = new ThrumCharge(this);
    private final ThrumAttacks attacks = new ThrumAttacks(this);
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
    }

    // ---- what her parts ask ----

    ThrumDance dance() {
        return dance;
    }

    ThrumCharge charge() {
        return charge;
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

    /** A blow on {@code victim}: its share of a charge, and a throw along {@code away}. True when it landed. */
    boolean strike(LivingEntity victim, float weight, Vec3 away, double strength) {
        if (!victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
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

    // ---- her fight ----

    /** Under her coat of bees in the Swarming, nothing reaches her. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return swarming >= 0 || super.isInvulnerableTo(source);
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
        }
        if (revealing()) return;
        if (resetIfEmpty(level)) return;
        if (glowFor > 0 && --glowFor == 0) entityData.set(GLOW, 0.35F);
        tickHop();
        if (swarming >= 0) {
            tickSwarming(level);
            return;
        }
        dance.tick(level);
        charge.tick(level);
        if (!attacks.busy() && phase() < 2 && getHealth() / getMaxHealth() <= SWARM_AT) {
            setPhase(2);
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
        if (!(level() instanceof ServerLevel level) || to != 2) return;
        dance.stop();
        charge.stop();
        director().clear();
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
            level.sendParticles(ThrumRig.fx(ThrumRig.P_SWARM), getX(), getY() + 2.5, getZ(), 30, 1.0, 3.0, 1.0, 0.15);
        } else if (swarming >= 80) {
            Vec3 north = c.add(ThrumDance.along(0).scale(10.0));
            level.sendParticles(ThrumRig.fx(ThrumRig.P_SWARM), north.x, north.y + 4.0, north.z, 30, 1.5, 4.0, 1.5, 0.05);
        }
        if (swarming % 10 == 0) BossImpact.shake(level, position(), 30.0, 0.25F, 10);
        if (++swarming >= SWARMING) {
            swarming = -1;
            attacks.restart();
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(0.3);
        }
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
        director().clear();
        attacks.restart();
        level.getEntitiesOfClass(GuardDroneEntity.class, getBoundingBox().inflate(PRESENT * 2), d -> d.serves(this))
                .forEach(GuardDroneEntity::discard);
        setHealth(getMaxHealth());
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
            server.getEntitiesOfClass(GuardDroneEntity.class, getBoundingBox().inflate(PRESENT * 2), d -> d.serves(this))
                    .forEach(d -> d.kill());
            ThrumRig.sound(server, position(), "death", 3.0F, 0.5F);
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
        tag.putBoolean("Woke", woke);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        attacks.load(tag);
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
}
