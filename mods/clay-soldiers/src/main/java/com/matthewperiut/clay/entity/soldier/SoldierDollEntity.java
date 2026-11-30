package com.matthewperiut.clay.entity.soldier;

import com.matthewperiut.clay.entity.ai.goal.DefendOwnerGoal;
import com.matthewperiut.clay.entity.ai.goal.FollowOwnerGoal;
import com.matthewperiut.clay.entity.ai.goal.MeleeAttackTinyGoal;
import com.matthewperiut.clay.entity.ai.goal.SoldierFindTarget;
import com.matthewperiut.clay.entity.ai.goal.SoldierFollowTarget;
import com.matthewperiut.clay.registry.ClayItems;
import com.matthewperiut.clay.upgrade.ISoldierUpgrade;
import com.matthewperiut.clay.upgrade.UpgradeInstance;
import com.matthewperiut.clay.upgrade.Upgrades;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A clay soldier. Soldiers of different colours fight; they pick up upgrades from the ground and ride doll horses.
 * A soldier placed by a player belongs to that player ({@link OwnableEntity}): it never turns on its owner, the
 * owner's other soldiers or the owner's tamed animals, it defends the owner and follows them (the Friendsgiving owner
 * layer, FORK.md). Unowned soldiers behave as upstream's.
 */
public class SoldierDollEntity extends PathfinderMob implements GeoEntity, IEntityWithComplexSpawn, OwnableEntity {
    private static final EntityDataAccessor<Boolean> HAS_STICK =
            SynchedEntityData.defineId(SoldierDollEntity.class, EntityDataSerializers.BOOLEAN);
    private static final String NBT_OWNER = "Owner";
    private static final RawAnimation RIDE = RawAnimation.begin().thenPlay("animation.clay_soldier.ride");
    private static final RawAnimation RUN = RawAnimation.begin().thenPlay("animation.clay_soldier.run");
    private static final RawAnimation IDLE = RawAnimation.begin().thenPlay("animation.clay_soldier.idle");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.clay_soldier.attack");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final SoldierColour colour;
    private final Set<ISoldierUpgrade> upgrades = new LinkedHashSet<>();
    private final Map<ISoldierUpgrade, UpgradeInstance> upgradeInstances = new HashMap<>();
    private final Queue<ISoldierUpgrade> pendingRemovals = new ArrayDeque<>();
    private boolean lightBlockUnaffected;
    @Nullable
    private Entity followingEntity;
    @Nullable
    private UUID ownerUUID;

    public SoldierDollEntity(EntityType<? extends SoldierDollEntity> type, Level level, SoldierColour colour) {
        super(type, level);
        this.colour = colour;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 5.0)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.ATTACK_SPEED, 0.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    public SoldierColour colour() {
        return colour;
    }

    // region goals

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new SoldierFollowTarget.Mount(this, 1.0));
        goalSelector.addGoal(2, new SoldierFollowTarget.Upgrade(this, 1.0));
        goalSelector.addGoal(3, new MeleeAttackTinyGoal(this, 1.0));
        goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.0, 8.0F, 3.0F));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0, 1.0F) {
            @Override
            public boolean canUse() {
                return !isOwnerAway() && super.canUse();
            }
        });
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));

        targetSelector.addGoal(1, new DefendOwnerGoal(this));
        targetSelector.addGoal(3, new SoldierFindTarget.Mount(this));
        targetSelector.addGoal(3, new SoldierFindTarget.Upgrade(this));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, SoldierDollEntity.class, true,
                target -> target instanceof SoldierDollEntity other && other.colour() != colour()));
    }

    @Nullable
    public Entity getFollowingEntity() {
        return followingEntity;
    }

    public void setFollowingEntity(@Nullable Entity followingEntity) {
        this.followingEntity = followingEntity;
    }

    public boolean maxedOutUpgrades() {
        return false;
    }

    // endregion

    // region owner

    @Override
    @Nullable
    public UUID getOwnerUUID() {
        return ownerUUID;
    }

    public void setOwnerUUID(@Nullable UUID ownerUUID) {
        this.ownerUUID = ownerUUID;
    }

    public boolean isOwned() {
        return ownerUUID != null;
    }

    /** Owned, but the owner is offline or in another dimension: hold position. */
    public boolean isOwnerAway() {
        return ownerUUID != null && getOwner() == null;
    }

    /** True for the owner, and for anything ownable (soldiers, tamed animals) with the same owner. */
    public boolean isOwnerAlly(@Nullable Entity other) {
        if (ownerUUID == null || other == null || other == this) {
            return false;
        }
        return ownerUUID.equals(other.getUUID()) || other instanceof OwnableEntity ownable && ownerUUID.equals(ownable.getOwnerUUID());
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return isOwnerAlly(other) || super.isAlliedTo(other);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !isOwnerAlly(target) && super.canAttack(target);
    }

    // endregion

    // region combat and death

    @Override
    public boolean doHurtTarget(Entity target) {
        if (isOwnerAlly(target)) {
            return false;
        }
        swing(InteractionHand.MAIN_HAND);
        return super.doHurtTarget(target);
    }

    @Override
    public void setLastHurtMob(Entity target) {
        super.setLastHurtMob(target);
        if (target instanceof SoldierDollEntity soldier && !level().isClientSide()) {
            upgrades.forEach(upgrade -> upgrade.onAttack(soldier, this));
            flushUpgradeRemovals();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive() && source.getEntity() instanceof SoldierDollEntity attacker && !level().isClientSide()) {
            upgrades.forEach(upgrade -> upgrade.onHit(attacker, this));
            flushUpgradeRemovals();
        }
        return hurt;
    }

    /**
     * A punch from the soldier's owner (anyone's, for an unowned soldier) kills it outright, and it drops its doll:
     * this is how dolls are picked back up. Anyone else's punch is an ordinary hit (Friendsgiving port).
     */
    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof Player player && (!isOwned() || player.getUUID().equals(ownerUUID))) {
            kill();
        }
        return super.skipAttackInteraction(attacker);
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide()) {
            Entity vehicle = getVehicle();
            if (vehicle != null) {
                vehicle.kill();
            }
            if (source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.LAVA)) {
                spawnAtLocation(new ItemStack(ClayItems.BRICK_SOLDIER.get()));
            }
            for (ISoldierUpgrade upgrade : upgrades) {
                upgrade.onDeath(source, this);
                spawnAtLocation(upgrade.getUpgradeItem());
            }
            if (source.getEntity() instanceof SoldierDollEntity killer) {
                killer.upgrades.forEach(upgrade -> upgrade.onKill(this, killer));
                killer.flushUpgradeRemovals();
            }
        }
        super.die(source);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GRAVEL_BREAK;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GRAVEL_STEP;
    }

    // endregion

    // region upgrades

    /** The soldier's upgrades, read-only; change them through {@link Upgrades}. */
    public Set<ISoldierUpgrade> upgrades() {
        return Collections.unmodifiableSet(upgrades);
    }

    @Nullable
    public UpgradeInstance upgradeInstance(ISoldierUpgrade upgrade) {
        return upgradeInstances.get(upgrade);
    }

    /** Records the upgrade (and a data instance when it needs one); does not run its effects. */
    public void addUpgrade(ISoldierUpgrade upgrade, CompoundTag data) {
        upgrades.add(upgrade);
        if (upgrade.needsCustomData()) {
            upgradeInstances.put(upgrade, new UpgradeInstance(data));
        }
    }

    public void removeUpgrade(ISoldierUpgrade upgrade) {
        upgrades.remove(upgrade);
        upgradeInstances.remove(upgrade);
    }

    /** Removes the upgrade after the current round of upgrade hooks. */
    public void queueUpgradeRemoval(ISoldierUpgrade upgrade) {
        pendingRemovals.add(upgrade);
    }

    private void flushUpgradeRemovals() {
        ISoldierUpgrade upgrade;
        while ((upgrade = pendingRemovals.poll()) != null) {
            if (upgrades.contains(upgrade)) {
                Upgrades.remove(this, upgrade);
            }
        }
    }

    public boolean isLightBlockUnaffected() {
        return lightBlockUnaffected;
    }

    public void setLightBlockUnaffected(boolean lightBlockUnaffected) {
        this.lightBlockUnaffected = lightBlockUnaffected;
    }

    /** Whether the soldier holds a stick, synced for the renderer. */
    public boolean hasStick() {
        return entityData.get(HAS_STICK);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HAS_STICK, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount % 20 == 0) {
            entityData.set(HAS_STICK, getMainHandItem().is(Items.STICK));
        }
    }

    // endregion

    // region saving and spawn data

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUUID != null) {
            tag.putUUID(NBT_OWNER, ownerUUID);
        }
        ListTag list = new ListTag();
        upgrades.forEach(upgrade -> list.add(Upgrades.write(this, upgrade)));
        tag.put(Upgrades.NBT_LIST, list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ownerUUID = tag.hasUUID(NBT_OWNER) ? tag.getUUID(NBT_OWNER) : null;
        ListTag list = tag.getList(Upgrades.NBT_LIST, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Upgrades.read(this, list.getCompound(i));
        }
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buf) {
        List<ISoldierUpgrade> synced = new ArrayList<>();
        upgrades.stream().filter(ISoldierUpgrade::shouldSyncToClient).forEach(synced::add);
        buf.writeVarInt(synced.size());
        synced.forEach(upgrade -> buf.writeResourceLocation(upgrade.getUpgradeIdentifier()));
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buf.readResourceLocation();
            ISoldierUpgrade upgrade = Upgrades.byId(id);
            if (upgrade != null) {
                addUpgrade(upgrade, new CompoundTag());
                upgrade.onAdd(this);
            }
        }
    }

    // endregion

    // region animation

    private PlayState movement(AnimationState<SoldierDollEntity> state) {
        if (isPassenger()) {
            return state.setAndContinue(RIDE);
        }
        return state.setAndContinue(state.isMoving() ? RUN : IDLE);
    }

    private PlayState attack(AnimationState<SoldierDollEntity> state) {
        if (swinging) {
            state.getController().forceAnimationReset();
            state.getController().setAnimation(ATTACK);
            swinging = false;
            return PlayState.STOP;
        }
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 0, this::movement),
                new AnimationController<>(this, "attackController", 1, this::attack));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    // endregion
}
