package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.foundry.BoundCaptives;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Foundry Keeper, the Sunken Foundry's warden: a hulking cast-iron caretaker the Archivist is bound to.
 *
 * <p>Phase one: it walks you down and swings, and every few seconds it tips its crucible and pours a line of
 * molten metal across the floor toward you. The line glows for a second first, so you step off it. Phase two
 * (half health): it starts casting copies of whatever you hold and throwing them. It won't leave its hall; drag
 * it more than 30 blocks and it walks back and cools, healing a little. Its death sets
 * {@code boss/foundry_keeper}, which frees the Archivist and the Mechanist and unseals the Descent.
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: every pour is a cross,
 * the line toward you and a second line across it where you stand. In a Hollow world it also learns: stand
 * still and it pours a pool under you, keep away and it leaps at you.
 */
public class FoundryKeeperEntity extends Monster {
    public static final String FLAG = "boss/foundry_keeper";
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(FoundryKeeperEntity.class, EntityDataSerializers.INT);
    private static final double LEASH = 30.0;
    private static final int POUR_PERIOD = 110;
    private static final int POUR_TELEGRAPH = 24;
    private static final int POUR_LENGTH = 14;
    /** Entity events that start the client animations: vanilla's melee number, then our own. */
    private static final byte SLAM_EVENT = 4;
    private static final byte POUR_EVENT = 71;
    private static final byte THROW_EVENT = 72;

    // Client-side animation states, read by the model.
    public final AnimationState idleAnimation = new AnimationState();
    public final AnimationState slamAnimation = new AnimationState();
    public final AnimationState pourAnimation = new AnimationState();
    public final AnimationState throwAnimation = new AnimationState();
    public final AnimationState deathAnimation = new AnimationState();

    /** Hollow seals the fight in (#183). */
    private final ArenaSeal seal = new ArenaSeal(32.0);
    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(getDisplayName(),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10).setDarkenScreen(true);
    private BlockPos arena = BlockPos.ZERO;
    private int pourTimer;
    private final List<Vec3> pourLine = new ArrayList<>();
    private int castTimer;
    /** Hollow: where the target stood a few seconds ago, and how long it has been far away. */
    private Vec3 lastSeenAt = Vec3.ZERO;
    private int farTicks;

    public FoundryKeeperEntity(EntityType<? extends FoundryKeeperEntity> type, Level level) {
        super(type, level);
        xpReward = 0; // No vanilla XP in this pack.
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    public void setArena(BlockPos center) {
        arena = center;
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            idleAnimation.startIfStopped(tickCount);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, SLAM_EVENT);
        return super.doHurtTarget(target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case SLAM_EVENT -> slamAnimation.start(tickCount);
            case POUR_EVENT -> pourAnimation.start(tickCount);
            case THROW_EVENT -> throwAnimation.start(tickCount);
            default -> {
                if (id == EntityEvent.DEATH) {
                    deathAnimation.start(tickCount);
                }
                super.handleEntityEvent(id);
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        seal.tick(this, Resonance.hollow(level().getServer()));
        ServerLevel level = (ServerLevel) level();

        if (!arena.equals(BlockPos.ZERO) && distanceToSqr(Vec3.atBottomCenterOf(arena)) > LEASH * LEASH) {
            // Out of its hall: it goes home and cools.
            setTarget(null);
            getNavigation().moveTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5, 1.2);
            if (tickCount % 20 == 0) {
                heal(getMaxHealth() * 0.01F);
            }
            pourLine.clear();
            pourTimer = 0;
            return;
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            pourLine.clear();
            return;
        }

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            entityData.set(PHASE, 2);
            playSound(SoundEvents.ANVIL_USE, 3.0F, 0.4F);
            level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2, getZ(), 30, 1, 1, 1, 0.1);
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            // The third phase: the crucible cracks and it pours in crosses.
            entityData.set(PHASE, 3);
            playSound(SoundEvents.ANVIL_DESTROY, 3.0F, 0.5F);
            level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2, getZ(), 50, 1.5, 1, 1.5, 0.15);
        }
        if (Resonance.hollow(level.getServer())) {
            learn(level, target);
        }

        pourTimer++;
        if (pourTimer == POUR_PERIOD - POUR_TELEGRAPH) {
            if (pourLine.isEmpty()) {
                planPour(target);
            }
            if (!pourLine.isEmpty()) {
                level.broadcastEntityEvent(this, POUR_EVENT); // it tips its crucible as the line glows
            }
        }
        if (!pourLine.isEmpty() && pourTimer < POUR_PERIOD && pourTimer % 4 == 0) {
            for (Vec3 p : pourLine) {
                level.sendParticles(ParticleTypes.FLAME, p.x, p.y + 0.1, p.z, 1, 0.2, 0.0, 0.2, 0.0);
            }
        }
        if (pourTimer >= POUR_PERIOD) {
            pour(level);
            pourTimer = 0;
        }

        if (phase() >= 2 && ++castTimer >= 45) {
            castTimer = 0;
            throwCast(level, target);
        }
    }

    /** Marks out a straight line along the floor from the Keeper toward the target. */
    private void planPour(LivingEntity target) {
        pourLine.clear();
        Vec3 from = position();
        Vec3 dir = new Vec3(target.getX() - from.x, 0, target.getZ() - from.z);
        if (dir.lengthSqr() < 1.0E-4) {
            return;
        }
        dir = dir.normalize();
        for (int i = 1; i <= POUR_LENGTH; i++) {
            pourLine.add(from.add(dir.scale(i)));
        }
        if (phase() >= 3) {
            // A second line across the first, through where the target stands.
            Vec3 across = new Vec3(-dir.z, 0, dir.x);
            Vec3 at = new Vec3(target.getX(), from.y, target.getZ());
            for (int i = -POUR_LENGTH / 2; i <= POUR_LENGTH / 2; i++) {
                pourLine.add(at.add(across.scale(i)));
            }
        }
        playSound(SoundEvents.LAVA_AMBIENT, 2.0F, 0.6F);
    }

    private void pour(ServerLevel level) {
        if (pourLine.isEmpty()) {
            return;
        }
        playSound(SoundEvents.LAVA_POP, 3.0F, 0.5F);
        float damage = phase() == 1 ? 9.0F : 12.0F; // the third phase adds lines, not damage
        for (Vec3 p : pourLine) {
            level.sendParticles(ParticleTypes.LAVA, p.x, p.y + 0.2, p.z, 2, 0.2, 0.0, 0.2, 0.0);
            for (Player player : level.getEntitiesOfClass(Player.class, new AABB(p, p).inflate(0.9, 1.0, 0.9),
                    pl -> !pl.isCreative() && !pl.isSpectator())) {
                if (player.invulnerableTime == 0) {
                    player.hurt(damageSources().mobAttack(this), damage);
                    player.igniteForSeconds(4.0F);
                }
            }
        }
        pourLine.clear();
    }

    /**
     * Hollow: the Keeper reads how you fight it. Every three seconds it checks the target. If they've barely
     * moved, it plans a pool under their feet for the next pour; if they've kept more than 14 blocks off for
     * three seconds, it leaps at them.
     */
    private void learn(ServerLevel level, LivingEntity target) {
        if (distanceToSqr(target) > 14.0 * 14.0) {
            if (++farTicks >= 60 && onGround()) {
                farTicks = 0;
                Vec3 toward = target.position().subtract(position());
                setDeltaMovement(toward.multiply(0.12, 0, 0.12).add(0, 0.9, 0));
                playSound(SoundEvents.IRON_GOLEM_ATTACK, 3.0F, 0.5F);
            }
        } else {
            farTicks = 0;
        }
        if (tickCount % 60 == 0) {
            if (lastSeenAt.distanceToSqr(target.position()) < 2.0 * 2.0 && pourLine.isEmpty()
                    && pourTimer < POUR_PERIOD - POUR_TELEGRAPH) {
                // Standing still: skip ahead to a pour around them.
                pourTimer = POUR_PERIOD - POUR_TELEGRAPH - 1;
                pourLine.clear();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        pourLine.add(new Vec3(target.getX() + dx, target.getY(), target.getZ() + dz));
                    }
                }
                playSound(SoundEvents.LAVA_AMBIENT, 2.0F, 0.6F);
            }
            lastSeenAt = target.position();
        }
    }

    private void throwCast(ServerLevel level, LivingEntity target) {
        level.broadcastEntityEvent(this, THROW_EVENT);
        CastCopyProjectile cast = new CastCopyProjectile(level, this);
        ItemStack held = target.getMainHandItem();
        if (!held.isEmpty()) {
            cast.setItem(held.copyWithCount(1));
        }
        cast.setPos(getX(), getEyeY() - 0.2, getZ());
        double dx = target.getX() - getX();
        double dy = target.getY(0.5) - cast.getY();
        double dz = target.getZ() - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        cast.shoot(dx, dy + flat * 0.15, dz, 1.3F, 4.0F);
        level.addFreshEntity(cast);
        playSound(SoundEvents.BLAZE_SHOOT, 1.5F, 0.6F);
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            FoundryData town = FoundryData.get(server.getServer());
            town.setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            // Every Keeper's Seal in the Foundry breaks with it: the Deep level and the lower stair open.
            for (net.minecraft.core.BlockPos seal : town.takeSeals()) {
                if (server.getBlockState(seal).is(com.cybersicilian.exile_frontier.registry.FrontierRegistries.KEEPER_SEAL.get())) {
                    com.cybersicilian.exile_frontier.foundry.FoundryBarrierBlock.open(server, seal,
                            com.cybersicilian.exile_frontier.registry.FrontierRegistries.KEEPER_SEAL.get());
                }
            }
            // The Archivist's chains break with the Keeper; he'll move into town once there's a room.
            server.getEntitiesOfClass(TownspersonEntity.class, getBoundingBox().inflate(64.0),
                    r -> r.isBound() && r.residentId().map(id -> id.toString().equals(BoundCaptives.ARCHIVIST)).orElse(false))
                    .forEach(r -> {
                        server.sendParticles(ParticleTypes.CLOUD, r.getX(), r.getY() + 1, r.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
                        r.discard();
                    });
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.foundry_keeper.defeated"), false);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.setName(Resonance.barName(this));
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase());
        tag.putLong("Arena", arena.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("Phase")));
        arena = BlockPos.of(tag.getLong("Arena"));
        if (hasCustomName()) {
            bossEvent.setName(Resonance.barName(this));
        }
    }
}
