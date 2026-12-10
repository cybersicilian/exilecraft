package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * The Dread Queen (docs/bosses/29-dread-queen.md): an Act 6 side boss on a dread-stone throne in the Hall of
 * Standards, served by four dead knights who ride a track round her dais, each carrying one of her standards. While
 * any standard flies she is <b>Commanding</b>: she takes ×{@link #COMMANDING}. The group's verb is to <b>unseat a
 * rider</b> ({@link DreadRiderEntity}): strike the standard off, break a foreleg, or set a block in the lane it rides;
 * each unseating staggers her {@link #STAGGER} ticks at ×{@link #STAGGER_HIT}.
 *
 * <p>Phases: the Court (to {@link #LEVY}), the Levy (her crown cracks off; Throne's Reach; to {@link #LAST_STAND}), the
 * Last Stand (she descends, the throne breaks up and her sword arm with it, and she walks); Dissonant's fourth at
 * {@link #DISSONANT}. Her attacks are {@link DreadQueenAttacks}; her rig {@link DreadQueenRig}; her finisher, Knighted
 * ({@link DreadQueenFinisher}), lets go when any rider is unseated.
 *
 * <p>Slice 1 (#2537): the boss call or a spawn egg seats her where it is used, and her four riders come out at a walk.
 * Command's thralls, paired riders and the Call the Banners pickup, the Review, Dissonant's four colours, the Hall of
 * Standards and the Seal of the Seneschal are the next slice (#3113).
 */
public class DreadQueenEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/dread_queen";
    static final float LEVY = 0.65F, LAST_STAND = 0.30F, DISSONANT = 0.10F;
    static final float COMMANDING = 0.2F, STAGGER_HIT = 1.5F;
    static final int STAGGER = 40, RIDERS = 4;
    /** The track the riders walk round her dais: its radius about the hall's centre. */
    static final double TRACK = 14.0;
    static final double LEASH = 24.0, SEAL = 28.0, PRESENT = 34.0;
    static final int RESET = 300;
    private static final float TURN = 4.0F;
    private static final double APPROACH = 5.0;
    private static final EntityDataAccessor<Boolean> STANDING = SynchedEntityData.defineId(DreadQueenEntity.class,
            EntityDataSerializers.BOOLEAN);

    enum Blow {
        SWEEP, CROWN_BOLT, THRONE_REACH, CHARGE;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("dread_queen_" + name().toLowerCase(Locale.ROOT)));
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final DreadQueenAttacks attacks = new DreadQueenAttacks(this);
    private final DreadThralls thralls = new DreadThralls(this);
    /** Her riders, this load's (they are not saved: she calls them out again when she loads). */
    private final List<DreadRiderEntity> riders = new ArrayList<>();
    private int empty;
    private int staggered;

    public DreadQueenEntity(EntityType<? extends DreadQueenEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /** Level 50, an Act 6 side boss. Her attack damage is Throne's Reach (20%), the unit her other blows are weighed in. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2800.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.ATTACK_DAMAGE, 18.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 44.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return DreadQueenRig.PARTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANDING, false);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Off the throne: phase three on. Her controllers and her blows' clips follow it. */
    public boolean standing() {
        return entityData.get(STANDING);
    }

    // ---- what her attacks and riders ask ----

    boolean busy() {
        return windingUp();
    }

    Vec3 centre() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    /** True while any of her standards flies: a rider is in the saddle. */
    boolean commanding() {
        for (DreadRiderEntity r : riders) {
            if (r.isAlive() && r.mounted()) return true;
        }
        return false;
    }

    List<DreadRiderEntity> mounted() {
        List<DreadRiderEntity> out = new ArrayList<>();
        for (DreadRiderEntity r : riders) {
            if (r.isAlive() && r.mounted() && !r.charging()) out.add(r);
        }
        return out;
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** The skull on her staff, where the Crown Bolt leaves her: up and off her left side. */
    Vec3 skullAt() {
        Vec3 left = Vec3.directionFromRotation(0.0F, getYRot() - 90.0F);
        return position().add(left.scale(0.9)).add(Vec3.directionFromRotation(0.0F, getYRot()).scale(0.5))
                .add(0.0, standing() ? 4.4 : 3.6, 0.0);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    void act(Act act) {
        Act now = act.on(standing());
        level().broadcastEntityEvent(this, now.event);
        parts().play(now.clip);
    }

    DreadThralls thralls() {
        return thralls;
    }

    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 8.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    boolean strike(LivingEntity victim, Blow blow, float weight, Vec3 away, double strength) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (strength > 0.0 && flat.lengthSqr() > 1.0E-4) {
            victim.knockback(strength, -flat.x, -flat.z);
            victim.hurtMarked = true;
        }
        return true;
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    /**
     * A rider is down ({@link DreadRiderEntity#unseat}): she staggers, takes ×{@link #STAGGER_HIT} for it, and whoever
     * she holds on her sword is dropped.
     */
    void unseated(DreadRiderEntity rider) {
        finisher().free();
        if (!(level() instanceof ServerLevel level)) return;
        stagger();
        level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_ASH), getX(), getY() + 4.0, getZ(), 16, 0.5, 0.4, 0.5, 0.03);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITCH_HURT, SoundSource.HOSTILE, 2.5F, 0.5F);
    }

    /** She reels back {@link #STAGGER} ticks (the stagger clip) and takes ×{@link #STAGGER_HIT} through it. */
    private void stagger() {
        dropBlows();
        staggered = STAGGER;
        act(Act.STAGGER);
        reel(STAGGER);
    }

    // ---- blows on her ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (DreadThralls.ours(source.getEntity())) return false; // her thralls' blows count for nothing
        if (commanding() && staggered <= 0) amount *= COMMANDING;
        if (staggered > 0) amount *= STAGGER_HIT;
        return super.hurt(source, amount);
    }

    // ---- her fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (riders.isEmpty()) callRiders(level);
        riders.removeIf(r -> r.isRemoved());
        if (staggered > 0) staggered--;
        attacks.tickHazards(level);
        if (resetIfEmpty(level)) return;
        if (!standing()) {
            getNavigation().stop();
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        }
        if (busy()) return;
        phases(level);
        if (busy()) return;
        if (standing() && arena.pullHome(this)) return;
        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) approach(target);
        attacks.tick(level);
    }

    /** The four stable doors open: her riders come out at a walk, a quarter of the track apart. */
    private void callRiders(ServerLevel level) {
        Vec3 c = centre();
        for (int i = 0; i < RIDERS; i++) {
            double a = Math.PI * 2.0 * i / RIDERS;
            DreadRiderEntity rider = new DreadRiderEntity(FrontierRegistries.DREAD_RIDER.get(), level);
            rider.serve(this, c, a);
            rider.moveTo(c.x + Math.cos(a) * TRACK, c.y, c.z + Math.sin(a) * TRACK, 0.0F, 0.0F);
            level.addFreshEntity(rider);
            riders.add(rider);
        }
    }

    private void approach(LivingEntity target) {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        if (!standing()) return;
        if (distanceTo(target) <= APPROACH) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, 0.8);
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= LEVY) setPhase(2);
        else if (phase() < 3 && share <= LAST_STAND) setPhase(3);
        else if (phase() < 4 && share <= DISSONANT && Resonance.dissonant(level.getServer())) setPhase(4);
    }

    /**
     * Each phase's beat: the Levy cracks her crown off; the Last Stand is her descent, the throne breaking up under her
     * as she stands (its clip's mark) and her sword arm with it, if it holds yet.
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        BossImpact.shake(level, position(), 24.0, 0.4F, 16);
        switch (to) {
            case 2 -> {
                parts().shatter(DreadQueenRig.CROWN, false);
                level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_ASH), getX(), getY() + 4.0, getZ(), 30, 0.4, 0.3, 0.4, 0.05);
            }
            case 3 -> descend(level);
            default -> reel(30);
        }
    }

    private void descend(ServerLevel level) {
        dropBlows();
        act(Act.DESCEND);
        windup(DreadQueenRig.THRONE_BREAKS, null, () -> {
            parts().shatter(DreadQueenRig.THRONE, false);
            if (!parts().broken(DreadQueenRig.ARM_R)) parts().shatter(DreadQueenRig.ARM_R, false);
            entityData.set(STANDING, true);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3.0F, 0.4F);
        });
        windup(DreadQueenRig.DESCEND_TICKS, () -> {});
    }

    private boolean resetIfEmpty(ServerLevel level) {
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        riders.forEach(DreadRiderEntity::discard);
        riders.clear();
        attacks.reset();
        thralls.clear(level);
        discard();
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_DUST), at.x, at.y, at.z, 24, 0.5, 0.4, 0.5, 0.06);
        if (source != null && isAlive()) stagger(); // struck off her, not broken by her descent
        switch (zone) {
            case DreadQueenRig.CROWN -> level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2.5F, 0.7F);
            case DreadQueenRig.THRONE -> level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3.0F, 0.5F);
            case DreadQueenRig.ARM_R -> level.playSound(null, at.x, at.y, at.z, SoundEvents.WITCH_HURT, SoundSource.HOSTILE, 2.5F, 0.4F);
            default -> level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOL_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
        }
    }

    /** The reveal: the throne's dust lifts and she opens her eyes over the rise clip's 90 ticks. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.RISE);
        if (level() instanceof ServerLevel level) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3.0F, 0.4F);
        }
        if (ticks < DreadQueenRig.RISE_TICKS) windup(DreadQueenRig.RISE_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.RISE.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        riders.forEach(DreadRiderEntity::fall);
        if (level() instanceof ServerLevel server) {
            thralls.clear(server);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.dread_queen.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return DreadQueenRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!DreadQueenRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.0, 2.0, 2.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        tag.putBoolean("QueenStanding", standing());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        entityData.set(STANDING, tag.getBoolean("QueenStanding"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        DreadQueenRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
