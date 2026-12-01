package net.saksolm.monsterexpansion.entity.custom;

import com.google.common.collect.Maps;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PlayerRideable;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.ModList;
import net.saksolm.monsterexpansion.capabilities.IMonsterWeapon;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.compat.EpicFightCompat;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.ai.HealPunishGoal;
import net.saksolm.monsterexpansion.entity.ai.HighestThreatTargetGoal;
import net.saksolm.monsterexpansion.entity.ai.LargeMonsterEscapeWaterGoal;
import net.saksolm.monsterexpansion.entity.ai.LargeMonsterWanderGoal;
import net.saksolm.monsterexpansion.entity.ai.SwitchTargetGoal;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobMoveControl;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobPathNavigate;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationPlayer;
import net.saksolm.monsterexpansion.entity.custom.effect.HeavingGroundEffectEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.ShockwaveEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.SmashedGroundEffectEntity;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.event.MonsterPreDamageEvent;
import net.saksolm.monsterexpansion.network.DamageIndicatorPacket;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.SoundPacket;
import net.saksolm.monsterexpansion.particles.options.BigDustParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;
import net.saksolm.monsterexpansion.screen.MonsterMenu;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;
import net.saksolm.monsterexpansion.util.ICombatData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractLargeMonster<T extends Enum<T> & IMonsterAbilities<T>, S extends Enum<S> & IMonsterStaggers<S>>
   extends TamableAnimal
   implements PlayerRideable,
   MenuProvider,
   IBehavioralEntity<T> {
   protected static final EntityDataAccessor<Boolean> IS_NAV_PIVOTING = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN);
   protected static final EntityDataAccessor<Float> NAV_PIVOT_START_YAW = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.FLOAT
   );
   protected static final EntityDataAccessor<Float> NAV_PIVOT_TARGET_YAW = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.FLOAT
   );
   protected static final EntityDataAccessor<Integer> NAV_PIVOT_TICKS = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Boolean> NAV_PIVOT_DIRECTION = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN
   );
   protected boolean wasNavPivotingLastTick = false;
   protected final int MAX_NAV_PIVOT_TICKS = 12;
   protected final Map<UUID, Float> threatMap = Maps.newHashMap();
   protected final Map<UUID, AbstractLargeMonster.ThreatModifier> temporaryThreats = new HashMap<>();
   private static final float THREAT_DECAY_FACTOR = 0.98F;
   private static final float THREAT_DECAY_FACTOR_NO_LOS = 0.95F;
   private static final double THREAT_DECAY_RANGE_SQUARED = 1600.0;
   protected int ignoreHighestThreatTimer = 0;
   protected boolean isProcessingPartDamage = false;
   private final Set<UUID> threatExclusions = new HashSet<>();
   private final Set<UUID> playersWithMusic = new HashSet<>();
   protected final String BODY_PART_NAME = "body";
   protected static final EntityDataAccessor<Float> TARGET_YAW = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.FLOAT);
   protected static final EntityDataAccessor<Float> TARGET_PITCH = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.FLOAT);
   protected static final EntityDataAccessor<Integer> TURN_DURATION = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Byte> TURN_DIRECTION = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BYTE);
   protected static final EntityDataAccessor<Boolean> MANUAL_ROTAION = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN);
   protected static final EntityDataAccessor<Boolean> SMOOTH_ROTATION = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN);
   protected static final EntityDataAccessor<Float> ROTATION_START_YAW = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.FLOAT
   );
   protected static final EntityDataAccessor<Float> ROTATION_START_YAW_BODY = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.FLOAT
   );
   protected static final EntityDataAccessor<Integer> ROTATION_TICK_COUNT = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.INT
   );
   protected static final EntityDataAccessor<Byte> TRACKING_MODE = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BYTE);
   protected static final EntityDataAccessor<Integer> TRACKING_TARGET_ID = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.INT
   );
   protected static final EntityDataAccessor<Integer> TRACKING_DURATION = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.INT
   );
   private Vec3 trackingPositionTarget;
   private float maxTurnSpeed;
   protected final Queue<DamageInfo> damageQueue = new ConcurrentLinkedQueue<>();
   protected boolean isApplyingQueuedDamage = false;
   protected int lastHurtTick = 0;
   protected int stuckTimer = 0;
   protected Vec3 lastStuckCheckPosition;
   protected static final EntityDataAccessor<Boolean> IS_RIDER_ASCENDING = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN
   );
   protected static final EntityDataAccessor<Boolean> IS_RIDER_DESCENDING = SynchedEntityData.defineId(
      AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN
   );
   protected static final EntityDataAccessor<Byte> TAMED_BEHAVIOR = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BYTE);
   protected static final EntityDataAccessor<Byte> TAMED_STANCE = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BYTE);
   private static final EntityDataAccessor<Boolean> TEMPERED = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN);
   protected final Map<LargeMonsterPartEntity<?>, Vec3> additivePartOffsets = new HashMap<>();
   protected final Set<LargeMonsterPartEntity<?>> activeDamageParts = new HashSet<>();
   protected final List<LivingEntity> hitEntitiesThisAttack = new ArrayList<>();
   protected AttackDefinition activePartAttackDefinition = AttackDefinition.DEFAULT;
   protected boolean wantsToEnrage = false;
   protected float damageUntilEnrage;
   protected int enrageDurationTicks = 0;
   protected int enrageTicks = 0;
   protected static final EntityDataAccessor<Boolean> ENRAGED = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN);
   protected static final EntityDataAccessor<Boolean> ENRAGED_ABILITY = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.BOOLEAN);
   protected final Map<String, Float> partHealths = new HashMap<>();
   protected final Map<String, Float> partMaxHealths = new HashMap<>();
   protected final Set<String> brokenParts = new HashSet<>();
   protected final Set<String> pendingBreakParts = new HashSet<>();
   protected int staggerCount = 0;
   protected int toppleCount = 0;
   protected boolean hasDroppedToppleLoot = false;
   protected final Map<String, Map<DamageTypes.WeaponType, Float>> partRawHitzones = new HashMap<>();
   protected final Map<String, Map<DamageTypes.ElementType, Float>> partElementalHitzones = new HashMap<>();
   protected int flashProgress = 0;
   protected int flashThreshold = 1;
   Vec3 lastTargetPosition = Vec3.ZERO;
   Vec3 targetVelocity = Vec3.ZERO;
   LivingEntity lastTrackedTarget = null;
   protected T lastUsedAbility = (T)null;
   protected int lastAbilityTick = 0;
   protected int lastAbilityFinishTick = 0;
   protected final Class<T> abilityClass;
   protected final Class<S> staggerClass;
   protected static final EntityDataAccessor<Integer> ABILITY_STATE = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Integer> STAGGER_STATE = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Float> ENTITY_SCALE = SynchedEntityData.defineId(AbstractLargeMonster.class, EntityDataSerializers.FLOAT);
   protected final int MAX_HISTORY_SIZE = 5;
   protected final LinkedList<T> moveHistory = new LinkedList<>();
   public final AnimationPlayer animationPlayer;
   private double baseMovementSpeed = -1.0;
   protected List<LivingEntity> cachedNearbyEntities = new ArrayList<>();
   private double cachedTargetRelForward;
   private double cachedTargetRelRight;
   private double cachedTargetRelUp;
   private LivingEntity cachedTargetRef = null;
   private boolean hasValidTargetCache = false;

   public AbstractLargeMonster.WildBehavior getWildBehavior() {
      return AbstractLargeMonster.WildBehavior.AGGRESSIVE;
   }

   protected AbstractLargeMonster(EntityType<? extends AbstractLargeMonster> entityType, Level world, Class<T> abilityClass, Class<S> staggerClass) {
      super(entityType, world);
      this.abilityClass = abilityClass;
      this.staggerClass = staggerClass;
      this.lastStuckCheckPosition = Vec3.ZERO;
      this.damageUntilEnrage = this.getMaxHealth() * this.getInitialEnrageThreshold();
      this.navigation = new BigMobPathNavigate(this, world);
      this.moveControl = new BigMobMoveControl(this);
      this.setMaxUpStep(3.0F);
      this.animationPlayer = new AnimationPlayer(this.getBoneHierarchy(), this.getDefaultOffsets(), this.getDefaultRotations());
      if (!this.level().isClientSide()) {
         this.registerServerAnimations();
      }
   }

   public boolean canBreatheUnderwater() {
      return true;
   }

   protected void registerGoals() {
      if (!this.isTame() || this.isTame() && this.getTamedStance() == AbstractLargeMonster.TamedStance.WANDERING) {
         this.goalSelector.addGoal(10, new LargeMonsterWanderGoal(this, 1.0));
         this.goalSelector.addGoal(2, new LargeMonsterEscapeWaterGoal(this, 1.0));
      }

      if (!this.isTame() || this.isTame() && this.getTamedBehavior() != AbstractLargeMonster.TamedBehavior.PASSIVE) {
         this.targetSelector.addGoal(3, new HealPunishGoal(this));
         this.targetSelector.addGoal(4, new HighestThreatTargetGoal(this));
         this.targetSelector.addGoal(5, new SwitchTargetGoal(this));
      }
   }

   protected abstract Map<String, String> getBoneHierarchy();

   protected abstract Map<String, Vec3> getDefaultOffsets();

   protected abstract Map<String, Vec3> getDefaultRotations();

   protected abstract String getBoneNameForPart(LargeMonsterPartEntity<?> var1);

   public abstract LargeMonsterPartEntity<?>[] getBodyParts();

   protected abstract void onPartBroken(String var1, DamageSource var2);

   protected boolean isPartBreakDeferred(String partName, DamageSource source) {
      return false;
   }

   protected abstract List<String> getLogicalPartNamesFor(LargeMonsterPartEntity<?> var1);

   protected abstract void onFlashed(DamageSource var1);

   public abstract String getStaggerPartName();

   public abstract float getStaggerPartBaseHealth();

   public abstract float getFlinchPartBaseHealth();

   public abstract boolean isAttackAbility();

   protected abstract void setupAnimationStates();

   @Override
   public abstract T getNoneAbility();

   public abstract S getNoneStagger();

   public abstract void setStaggerForFlash();

   public abstract void setToppleForFlashIfAerial();

   public abstract boolean isFlashable();

   protected abstract void registerServerAnimations();

   @Nullable
   public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
      return new MonsterMenu(pContainerId, pPlayerInventory, this);
   }

   public boolean canBeAffected(MobEffectInstance pEffectInstance) {
      return false;
   }

   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(IS_NAV_PIVOTING, false);
      this.entityData.define(NAV_PIVOT_DIRECTION, false);
      this.entityData.define(NAV_PIVOT_START_YAW, 0.0F);
      this.entityData.define(NAV_PIVOT_TARGET_YAW, 0.0F);
      this.entityData.define(NAV_PIVOT_TICKS, 0);
      this.entityData.define(TARGET_YAW, 0.0F);
      this.entityData.define(TARGET_PITCH, 0.0F);
      this.entityData.define(TURN_DURATION, 0);
      this.entityData.define(TURN_DIRECTION, (byte)AbstractLargeMonster.TurnDirection.SHORTEST.ordinal());
      this.entityData.define(MANUAL_ROTAION, false);
      this.entityData.define(SMOOTH_ROTATION, false);
      this.entityData.define(ROTATION_TICK_COUNT, 0);
      this.entityData.define(ROTATION_START_YAW_BODY, 0.0F);
      this.entityData.define(ROTATION_START_YAW, 0.0F);
      this.entityData.define(TRACKING_MODE, (byte)AbstractLargeMonster.TrackingMode.NONE.ordinal());
      this.entityData.define(TRACKING_TARGET_ID, -1);
      this.entityData.define(TRACKING_DURATION, 0);
      this.entityData.define(TAMED_BEHAVIOR, (byte)AbstractLargeMonster.TamedBehavior.PASSIVE.ordinal());
      this.entityData.define(TAMED_STANCE, (byte)AbstractLargeMonster.TamedStance.WANDERING.ordinal());
      this.entityData.define(IS_RIDER_ASCENDING, false);
      this.entityData.define(IS_RIDER_DESCENDING, false);
      this.entityData.define(ENRAGED_ABILITY, false);
      this.entityData.define(ENRAGED, false);
      this.entityData.define(ABILITY_STATE, 0);
      this.entityData.define(STAGGER_STATE, 0);
      this.entityData.define(TEMPERED, false);
      this.entityData.define(ENTITY_SCALE, 1.0F);
   }

   public float getEntityScale() {
      return (Float)this.entityData.get(ENTITY_SCALE);
   }

   public void setEntityScale(float scale) {
      this.entityData.set(ENTITY_SCALE, scale);
   }

   public void onSyncedDataUpdated(EntityDataAccessor<?> pKey) {
      super.onSyncedDataUpdated(pKey);
      if (ENTITY_SCALE.equals(pKey)) {
         this.refreshDimensions();
         this.rescalePartHitboxes();
         this.rescaleMovementSpeed();
      }
   }

   protected void rescaleMovementSpeed() {
      if (this.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
         if (this.baseMovementSpeed < 0.0) {
            this.baseMovementSpeed = this.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
         }

         this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(this.baseMovementSpeed * Math.pow((double)this.getEntityScale(), 0.3));
      }
   }

   protected float walkAnimSpeedScale() {
      return (float)Math.pow((double)this.getEntityScale(), -0.55);
   }

   public EntityDimensions getDimensions(Pose pose) {
      return super.getDimensions(pose).scale(this.getEntityScale());
   }

   protected void rescalePartHitboxes() {
      float s = this.getEntityScale();

      for (LargeMonsterPartEntity<?> part : this.getBodyParts()) {
         part.rescale(s);
      }
   }

   public void setScaledDeltaMovement(Vec3 movement) {
      this.setDeltaMovement(movement.scale((double)this.getEntityScale()));
   }

   public void setScaledHorizontalDeltaMovement(double x, double z) {
      float s = this.getEntityScale();
      this.setDeltaMovement(x * (double)s, this.getDeltaMovement().y, z * (double)s);
   }

   public void setScaledHorizontalDeltaMovement(Vec3 movement) {
      float s = this.getEntityScale();
      this.setDeltaMovement(movement.x * (double)s, this.getDeltaMovement().y, movement.z * (double)s);
   }

   public double scaledDistanceSqr(double distanceSqr) {
      float s = this.getEntityScale();
      return distanceSqr * (double)s * (double)s;
   }

   public void refreshGoals() {
      if (!this.level().isClientSide) {
         List<Goal> goalsToRemove = this.goalSelector.getAvailableGoals().stream().<Goal>map(WrappedGoal::getGoal).collect(Collectors.toList());
         goalsToRemove.forEach(this.goalSelector::removeGoal);
         List<Goal> targetersToRemove = this.targetSelector.getAvailableGoals().stream().<Goal>map(WrappedGoal::getGoal).collect(Collectors.toList());
         targetersToRemove.forEach(this.targetSelector::removeGoal);
         this.registerGoals();
      }
   }

   public void tick() {
      this.animationPlayer.tick();
      this.updatePartPositions();
      super.tick();
      this.setupAnimationStates();
      if (this.isVehicle()) {
         Player passenger = (Player)this.getControllingPassenger();
         this.setYRot(passenger.getYRot());
         this.setXRot(passenger.getXRot() * 0.2F);
         this.yRotO = this.getYRot();
         this.setRot(this.getYRot(), this.getXRot());
         this.yBodyRot = this.getYRot();
         this.yHeadRot = this.getYRot();
      }

      if (this.isRotationManual()) {
         if (this.getTrackingMode() != AbstractLargeMonster.TrackingMode.NONE) {
            this.handleTracking();
         } else {
            this.handleRotation();
         }
      }

      if (!this.level().isClientSide) {
         if (this.isVehicle() && this instanceof IFlyingMonster flyer) {
            if (flyer.isAerial()) {
               if (this.isRiderDescending() && this.onGround()) {
                  flyer.disableFly();
               }
            } else if (this.isRiderAscending() && this.onGround()) {
               flyer.enableFly();
            }
         }

         if (this.tickCount % 20 == 0) {
            this.handleThreatGeneration();
            this.handleThreatDecay();
         }

         if (this.tickCount % 10 == 0) {
            this.cachedNearbyEntities = this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(64.0));
         }

         this.updateTargetPositionCache();
         this.handlePartBasedDamage();
         this.applyQueuedDamage();
         this.updateStuckDetection();
         this.trackTargetVelocity();
         this.handleMusic();
         this.handleEnrage();
         this.updateTemporaryThreats();
      }
   }

   private void updateTargetPositionCache() {
      LivingEntity target = this.getTarget();
      if (target != null && target.isAlive()) {
         this.cachedTargetRef = target;
         double dx = target.getX() - this.getX();
         double dy = target.getY() - this.getY();
         double dz = target.getZ() - this.getZ();
         float yRotRad = -this.getYRot() * (float) (Math.PI / 180.0);
         float fwdX = Mth.sin(yRotRad);
         float fwdZ = Mth.cos(yRotRad);
         float rhtX = -fwdZ;
         this.cachedTargetRelForward = dx * (double)fwdX + dz * (double)fwdZ;
         this.cachedTargetRelRight = dx * (double)rhtX + dz * (double)fwdX;
         this.cachedTargetRelUp = dy;
         this.hasValidTargetCache = true;
      } else {
         this.hasValidTargetCache = false;
         this.cachedTargetRef = null;
      }
   }

   public boolean onPartAttacked(LargeMonsterPartEntity<?> pPart, DamageSource pSource, float pAmount) {
      if (this.isInvulnerableTo(pSource)) {
         return false;
      } else if (!(pSource.getEntity() instanceof LivingEntity attacker)) {
         this.isProcessingPartDamage = true;
         boolean hurtSuccess = this.hurt(pSource, pAmount);
         this.isProcessingPartDamage = false;
         return hurtSuccess;
      } else if (attacker == this || attacker == this.getOwner()) {
         return false;
      } else {
         if (this.isTame() && attacker instanceof OwnableEntity ownable && ownable.getOwner() == this.getOwner()) {
            return false;
         }

         float amount = pAmount;
         if (!(attacker instanceof Player) && !(attacker instanceof KobekoEntity)) {
            amount = pAmount * 0.2F;
         }

         List<String> logicalPartNames = this.getLogicalPartNamesFor(pPart);
         if (logicalPartNames != null && !logicalPartNames.isEmpty()) {
            ICombatData combatData = (ICombatData)pSource;
            DamageTypes.WeaponType weaponType;
            DamageTypes.ElementType elementType;
            float weaponElementDamage;
            if (combatData.hasCombatData()) {
               weaponType = combatData.getWeaponType();
               elementType = combatData.getElementType();
               weaponElementDamage = combatData.getElementalDamage();
            } else {
               ItemStack weaponStack;
               if (attacker instanceof KobekoEntity kobeko) {
                  weaponStack = kobeko.getWeaponStack();
               } else {
                  weaponStack = attacker.getMainHandItem();
               }

               LazyOptional<IMonsterWeapon> weaponCap = weaponStack.getCapability(ModCapabilities.WEAPON_DATA);
               weaponType = weaponCap.map(c -> c.getWeaponType(weaponStack)).orElse(DamageTypes.WeaponType.SLASHING);
               elementType = weaponCap.map(c -> c.getElementType(weaponStack)).orElse(DamageTypes.ElementType.NONE);
               weaponElementDamage = weaponCap.map(c -> c.getElementalDamage(weaponStack)).orElse(0.0F);
               combatData.setCombatData(weaponType, elementType, weaponElementDamage);
            }

            float attackStrengthScale = attacker instanceof Player player ? player.getAttackStrengthScale(0.5F) : 1.0F;
            weaponElementDamage *= 0.2F + attackStrengthScale * attackStrengthScale * 0.8F;
            MonsterPreDamageEvent preDamageEvent = new MonsterPreDamageEvent(
               this, pPart, attacker, pSource, amount, weaponElementDamage, weaponType, elementType
            );
            MinecraftForge.EVENT_BUS.post(preDamageEvent);
            amount = preDamageEvent.getRawAmount();
            weaponElementDamage = preDamageEvent.getElementalDamage();
            Map<String, Float> damageToApplyToParts = new HashMap<>();
            float totalRawDamageForMainHP = 0.0F;
            float totalElementDamageForMainHP = 0.0F;
            float highestCombinedMultiplier = -1.0F;
            float winningRawHz = 0.0F;

            for (String partName : logicalPartNames) {
               float rawMultiplier = this.getRawHitzone(partName, weaponType);
               float elementMultiplier = this.getElementalHitzone(partName, elementType);
               float rawDamageToPart = amount * rawMultiplier;
               float elementDamageToPart = weaponElementDamage * elementMultiplier;
               float totalDamageToPart = rawDamageToPart + elementDamageToPart;
               damageToApplyToParts.put(partName, totalDamageToPart);
               float currentCombinedMultiplier = rawMultiplier + elementMultiplier;
               if (currentCombinedMultiplier > highestCombinedMultiplier) {
                  highestCombinedMultiplier = currentCombinedMultiplier;
                  totalRawDamageForMainHP = rawDamageToPart;
                  totalElementDamageForMainHP = elementDamageToPart;
                  winningRawHz = rawMultiplier;
               }
            }

            float finalTotalDamageToMainHP = totalRawDamageForMainHP + totalElementDamageForMainHP;
            this.isProcessingPartDamage = true;
            boolean hurtSuccess = this.hurt(pSource, finalTotalDamageToMainHP);
            this.isProcessingPartDamage = false;
            if (hurtSuccess) {
               for (Entry<String, Float> entry : damageToApplyToParts.entrySet()) {
                  this.applyDamageToPart(entry.getKey(), entry.getValue(), pSource);
               }

               if (attacker instanceof ServerPlayer serverPlayer) {
                  Vec3 hitPos = pPart.position().add(0.0, (double)pPart.getBbHeight() * 0.5, 0.0);
                  ModNetwork.sendToPlayer(
                     new DamageIndicatorPacket(totalRawDamageForMainHP, totalElementDamageForMainHP, elementType, winningRawHz, hitPos), serverPlayer
                  );
               }
            }

            return hurtSuccess;
         } else {
            this.isProcessingPartDamage = true;
            boolean hurtSuccess = this.hurt(pSource, amount);
            this.isProcessingPartDamage = false;
            return hurtSuccess;
         }
      }
   }

   protected void registerRawHitzone(String partName, DamageTypes.WeaponType type, float multiplier) {
      this.partRawHitzones.computeIfAbsent(partName, k -> new EnumMap<>(DamageTypes.WeaponType.class)).put(type, multiplier);
   }

   protected float getRawHitzone(String partName, DamageTypes.WeaponType type) {
      return this.partRawHitzones.getOrDefault(partName, Collections.emptyMap()).getOrDefault(type, 0.4F);
   }

   protected void registerElementalHitzone(String partName, DamageTypes.ElementType type, float multiplier) {
      this.partElementalHitzones.computeIfAbsent(partName, k -> new EnumMap<>(DamageTypes.ElementType.class)).put(type, multiplier);
   }

   protected float getElementalHitzone(String partName, DamageTypes.ElementType type) {
      return this.partElementalHitzones.getOrDefault(partName, Collections.emptyMap()).getOrDefault(type, 0.15F);
   }

   private void handlePartBasedDamage() {
      if (!this.activeDamageParts.isEmpty()) {
         for (LargeMonsterPartEntity<?> part : this.activeDamageParts) {
            for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, part.getBoundingBox())) {
               if (target != this && target != this.getOwner() && !this.hitEntitiesThisAttack.contains(target)) {
                  if (this.isTame() && target instanceof OwnableEntity) {
                     OwnableEntity ownable = (OwnableEntity)target;
                     if (ownable.getOwner() == this.getOwner()) {
                        continue;
                     }
                  }

                  if (this.hurtByPart(target)) {
                     this.hitEntitiesThisAttack.add(target);
                  }
               }
            }
         }
      }
   }

   public void setActivePartAttack(AttackDefinition definition) {
      this.activePartAttackDefinition = definition;
   }

   protected boolean hurtByPart(LivingEntity target) {
      return this.applyDamageToTarget(target, this.activePartAttackDefinition);
   }

   protected void handleThreatGeneration() {
      AABB proximityBox = this.getBoundingBox().inflate(8.0);
      List<Player> nearbyPlayers = this.level()
         .getEntitiesOfClass(Player.class, proximityBox, playerx -> !playerx.isCreative() && !playerx.isSpectator() && this.hasLineOfSight(playerx));
      boolean isWild = !this.isTame();
      boolean aggressive = !isWild || this.getWildBehavior() == AbstractLargeMonster.WildBehavior.AGGRESSIVE;

      for (Player player : nearbyPlayers) {
         if (!this.threatExclusions.contains(player.getUUID())) {
            if (aggressive) {
               this.addThreat(player.getUUID(), 1.0F);
            } else if (this.threatMap.containsKey(player.getUUID()) && this.threatMap.get(player.getUUID()) > 0.0F) {
               this.addThreat(player.getUUID(), 1.0F);
            }
         }
      }
   }

   protected void handleThreatDecay() {
      if (!this.threatMap.isEmpty()) {
         if (this.ignoreHighestThreatTimer > 0) {
            this.ignoreHighestThreatTimer--;
         }

         this.threatMap.entrySet().removeIf(entry -> {
            UUID uuid = entry.getKey();
            float currentThreat = entry.getValue();
            Entity entity = ((ServerLevel)this.level()).getEntity(uuid);
            if (entity != null && entity.isAlive()) {
               float decayFactor = 1.0F;
               if (this.distanceToSqr(entity) > 1600.0) {
                  decayFactor = 0.98F;
               }

               if (!this.hasLineOfSight(entity)) {
                  decayFactor = Math.min(decayFactor, 0.95F);
               }

               float newThreat = currentThreat * decayFactor;
               if (newThreat < currentThreat) {
                  if (newThreat <= 0.1F) {
                     return true;
                  }

                  entry.setValue(newThreat);
               }

               return false;
            } else {
               return true;
            }
         });
      }
   }

   protected void updatePartPositions() {
      if (!this.level().isClientSide) {
         float s = this.getEntityScale();

         for (LargeMonsterPartEntity<?> part : this.getBodyParts()) {
            String boneName = this.getBoneNameForPart(part);
            if (boneName != null) {
               Vec3 finalOffset = this.animationPlayer.getAbsolutePartPosition(boneName);
               if (s != 1.0F) {
                  finalOffset = finalOffset.scale((double)s);
               }

               this.positionPart(part, finalOffset);
            }
         }
      }
   }

   protected void handleMusic() {
      Set<UUID> playersWhoShouldHaveMusic = new HashSet<>();

      for (UUID playerUUID : this.threatMap.keySet()) {
         ServerPlayer player = (ServerPlayer)this.level().getPlayerByUUID(playerUUID);
         if (player != null && this.distanceToSqr(player) <= 3600.0 && player.isAlive()) {
            playersWhoShouldHaveMusic.add(playerUUID);
         }
      }

      for (UUID playerUUIDx : playersWhoShouldHaveMusic) {
         if (!this.playersWithMusic.contains(playerUUIDx)) {
            ServerPlayer player = (ServerPlayer)this.level().getPlayerByUUID(playerUUIDx);
            if (player != null) {
               ModNetwork.sendToPlayer(new SoundPacket(this.getMusic().getLocation(), true, SoundPacket.SoundType.LOOPING_MUSIC), player);
               this.playersWithMusic.add(playerUUIDx);
            }
         }
      }

      Iterator<UUID> iterator = this.playersWithMusic.iterator();

      while (iterator.hasNext()) {
         UUID playerUUIDxx = iterator.next();
         ServerPlayer player = (ServerPlayer)this.level().getPlayerByUUID(playerUUIDxx);
         if (!playersWhoShouldHaveMusic.contains(playerUUIDxx)) {
            if (player != null) {
               ModNetwork.sendToPlayer(new SoundPacket(this.getMusic().getLocation(), false), player);
            }

            iterator.remove();
         }
      }
   }

   protected SoundEvent getMusic() {
      return (SoundEvent)ModSounds.SKRYTHE_THEME.get();
   }

   public void onRemovedFromWorld() {
      super.onRemovedFromWorld();
      if (!this.level().isClientSide()) {
         MinecraftServer server = this.level().getServer();
         if (server != null) {
            for (UUID playerUUID : this.playersWithMusic) {
               ServerPlayer player = server.getPlayerList().getPlayer(playerUUID);
               if (player != null) {
                  ModNetwork.sendToPlayer(new SoundPacket(this.getMusic().getLocation(), false), player);
               }
            }
         }

         this.threatMap.clear();
         this.playersWithMusic.clear();
      }
   }

   protected void updateStuckDetection() {
      if ((!this.isTame() || this.getTamedStance() != AbstractLargeMonster.TamedStance.FOLLOWING) && this.tickCount % 20 == 0) {
         if (this.onGround() && this.getTarget() != null && !this.isAttacking()) {
            if (this.distanceToSqr(this.getTarget()) <= this.getBoundingBox().maxX + 1.0 * this.getBoundingBox().maxX + 1.0) {
               this.stuckTimer = 0;
            } else if (this.position().distanceToSqr(this.lastStuckCheckPosition) < 1.0) {
               this.stuckTimer++;
            } else {
               this.stuckTimer = 0;
            }

            this.lastStuckCheckPosition = this.position();
         } else if (!this.isAttacking() && this.getTarget() != null) {
            if (this.distanceToSqr(this.getTarget()) >= 64.0) {
               this.stuckTimer = 0;
            }
         } else {
            this.stuckTimer = 0;
         }
      }
   }

   protected void positionPart(LargeMonsterPartEntity<?> part, Vec3 offset) {
      Vec3 correctedOffset = new Vec3(-offset.x, offset.y, -offset.z);
      Vec3 rotatedOffset = correctedOffset.yRot(-this.yBodyRot * (float) (Math.PI / 180.0));
      Vec3 finalPos = this.position().add(rotatedOffset);
      part.setPos(finalPos.x, finalPos.y, finalPos.z);
   }

   protected void handleRotation() {
      int tickCount = (Integer)this.entityData.get(ROTATION_TICK_COUNT);
      int duration = (Integer)this.entityData.get(TURN_DURATION);
      if (tickCount < duration) {
         this.entityData.set(ROTATION_TICK_COUNT, tickCount + 1);
         float targetYaw = this.getTargetYaw();
         float targetPitch = this.getTargetPitch();
         AbstractLargeMonster.TurnDirection turnDirection = AbstractLargeMonster.TurnDirection.values()[this.entityData.get(TURN_DIRECTION)];
         boolean useSmoothing = (Boolean)this.entityData.get(SMOOTH_ROTATION);
         float progress = (float)tickCount / (float)duration;
         float finalProgress = useSmoothing ? (float)Mth.smoothstep((double)progress) : progress;
         float totalYawDifference = Mth.wrapDegrees(targetYaw - (Float)this.entityData.get(ROTATION_START_YAW));
         switch (turnDirection) {
            case RIGHT:
               if (totalYawDifference < 0.0F) {
                  totalYawDifference += 360.0F;
               }
               break;
            case LEFT:
               if (totalYawDifference > 0.0F) {
                  totalYawDifference -= 360.0F;
               }
         }

         float newHeadYaw = (Float)this.entityData.get(ROTATION_START_YAW) + totalYawDifference * finalProgress;
         float newBodyYaw = (Float)this.entityData.get(ROTATION_START_YAW_BODY) + totalYawDifference * finalProgress;
         float newPitch = Mth.lerp(finalProgress, this.getXRot(), targetPitch);
         this.setYHeadRot(newHeadYaw);
         this.setXRot(newPitch);
         this.yBodyRot = newBodyYaw;
         this.setYRot(newHeadYaw);
      }
   }

   private void handleTracking() {
      int duration = (Integer)this.entityData.get(TRACKING_DURATION);
      if (duration <= 0) {
         this.stopTracking();
      } else {
         this.entityData.set(TRACKING_DURATION, duration - 1);
         Vec3 targetPos = null;
         AbstractLargeMonster.TrackingMode mode = this.getTrackingMode();
         if (mode == AbstractLargeMonster.TrackingMode.ENTITY) {
            Entity target = this.level().getEntity((Integer)this.entityData.get(TRACKING_TARGET_ID));
            if (target == null || !target.isAlive()) {
               this.stopTracking();
               return;
            }

            targetPos = target.getEyePosition();
         } else if (mode == AbstractLargeMonster.TrackingMode.POSITION) {
            targetPos = this.trackingPositionTarget;
         }

         if (targetPos != null) {
            Vec3 directionToTarget = targetPos.subtract(this.getEyePosition()).normalize();
            float targetYaw = (float)Mth.wrapDegrees(Math.toDegrees(Mth.atan2(directionToTarget.z, directionToTarget.x)) - 90.0);
            float targetPitch = (float)Mth.wrapDegrees(-Math.toDegrees(Mth.atan2(directionToTarget.y, directionToTarget.horizontalDistance())));
            float currentYaw = Mth.wrapDegrees(this.getYHeadRot());
            float currentPitch = Mth.wrapDegrees(this.getXRot());
            float yawDifference = Mth.wrapDegrees(targetYaw - currentYaw);
            float pitchDifference = Mth.wrapDegrees(targetPitch - currentPitch);
            float yawChange = Mth.clamp(yawDifference, -this.maxTurnSpeed, this.maxTurnSpeed);
            float pitchChange = Mth.clamp(pitchDifference, -this.maxTurnSpeed, this.maxTurnSpeed);
            float newYaw = currentYaw + yawChange;
            float newPitch = currentPitch + pitchChange;
            this.setYHeadRot(newYaw);
            this.setXRot(newPitch);
            this.yBodyRot = newYaw;
            this.setYRot(newYaw);
         }
      }
   }

   protected void handleEnrage() {
      if (this.enrageDurationTicks > 0) {
         this.enrageTicks++;
         this.enrageDurationTicks--;
         if (this.enrageDurationTicks == 0) {
            this.setEnraged(false);
            this.enrageTicks = 0;
         }
      }
   }

   protected void trackTargetVelocity() {
      LivingEntity currentTarget = this.getTarget();
      if (currentTarget != null) {
         if (this.lastTrackedTarget != currentTarget) {
            this.lastTrackedTarget = currentTarget;
            this.lastTargetPosition = currentTarget.position();
            this.targetVelocity = Vec3.ZERO;
         } else {
            Vec3 instantVelocity = currentTarget.position().subtract(this.lastTargetPosition);
            this.targetVelocity = this.targetVelocity.scale(0.8).add(instantVelocity.scale(0.2));
            this.lastTargetPosition = currentTarget.position();
         }
      } else {
         this.lastTrackedTarget = null;
         this.targetVelocity = Vec3.ZERO;
      }
   }

   public void setTargetRotation(float yaw, float pitch, int turnTicks, AbstractLargeMonster.TurnDirection direction, boolean useSmoothing) {
      this.entityData.set(TARGET_YAW, Mth.wrapDegrees(yaw));
      this.entityData.set(TARGET_PITCH, Mth.clamp(pitch, -90.0F, 90.0F));
      this.entityData.set(TURN_DIRECTION, (byte)direction.ordinal());
      this.entityData.set(TURN_DURATION, turnTicks);
      this.entityData.set(ROTATION_TICK_COUNT, 0);
      this.entityData.set(ROTATION_START_YAW, this.getYHeadRot());
      this.entityData.set(ROTATION_START_YAW_BODY, this.yBodyRot);
      this.entityData.set(SMOOTH_ROTATION, useSmoothing);
   }

   public void setTargetRotation(float yaw, float pitch, int turnTicks) {
      this.setTargetRotation(yaw, pitch, turnTicks, AbstractLargeMonster.TurnDirection.SHORTEST, false);
   }

   protected float getWaterSlowDown() {
      return 0.91F;
   }

   public void travel(Vec3 pTravelVector) {
      if (this.isEffectiveAi() && this.isInWater()) {
         float landAcceleration = this.getSpeed() * 0.216F;
         this.moveRelative(landAcceleration, pTravelVector);
      }

      super.travel(pTravelVector);
      if (this.isInWater() && !this.onGround()) {
         this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.04, 0.0));
      }
   }

   public boolean isPushedByFluid() {
      return false;
   }

   public boolean causeFallDamage(float pFallDistance, float pMultiplier, DamageSource pSource) {
      return false;
   }

   public boolean isPushable() {
      return false;
   }

   public float getYawFromDirection(Vec3 pDirection) {
      double dX = pDirection.x();
      double dZ = pDirection.z();
      return (float)(Mth.atan2(dZ, dX) * 180.0F / (float)Math.PI) - 90.0F;
   }

   public boolean hurt(DamageSource pSource, float pAmount) {
      float damageToApply = pAmount;
      float indicatorRaw = 0.0F;
      float indicatorElem = 0.0F;
      float indicatorHz = 0.0F;
      DamageTypes.ElementType indicatorElemType = DamageTypes.ElementType.NONE;
      if (!this.isProcessingPartDamage) {
         if (this.isInvulnerableTo(pSource)) {
            return false;
         }

         if (pSource.getEntity() instanceof LivingEntity attacker) {
            if (attacker == this
               || attacker == this.getOwner()
               || this.isTame() && attacker instanceof OwnableEntity ownable && ownable.getOwner() == this.getOwner()) {
               return false;
            }

            ICombatData combatData = (ICombatData)pSource;
            DamageTypes.WeaponType weaponType;
            DamageTypes.ElementType elementType;
            float weaponElementDamage;
            if (combatData.hasCombatData()) {
               weaponType = combatData.getWeaponType();
               elementType = combatData.getElementType();
               weaponElementDamage = combatData.getElementalDamage();
            } else {
               ItemStack weaponStack = attacker.getMainHandItem();
               LazyOptional<IMonsterWeapon> weaponCap = weaponStack.getCapability(ModCapabilities.WEAPON_DATA);
               weaponType = weaponCap.map(c -> c.getWeaponType(weaponStack)).orElse(DamageTypes.WeaponType.SLASHING);
               elementType = weaponCap.map(c -> c.getElementType(weaponStack)).orElse(DamageTypes.ElementType.NONE);
               weaponElementDamage = weaponCap.map(c -> c.getElementalDamage(weaponStack)).orElse(0.0F);
               combatData.setCombatData(weaponType, elementType, weaponElementDamage);
            }

            float attackStrengthScale = attacker instanceof Player player ? player.getAttackStrengthScale(0.5F) : 1.0F;
            weaponElementDamage *= 0.2F + attackStrengthScale * attackStrengthScale * 0.8F;
            String bodyPartName = "body";
            float rawMultiplier = this.getRawHitzone(bodyPartName, weaponType);
            float elementMultiplier = this.getElementalHitzone(bodyPartName, elementType);
            float totalRawDamageForMainHP = pAmount * rawMultiplier;
            float totalElementDamageForMainHP = weaponElementDamage * elementMultiplier;
            damageToApply = totalRawDamageForMainHP + totalElementDamageForMainHP;
            if (attacker instanceof ServerPlayer) {
               indicatorRaw = totalRawDamageForMainHP;
               indicatorElem = totalElementDamageForMainHP;
               indicatorHz = rawMultiplier;
               indicatorElemType = elementType;
            }

            float totalBodyPartDamage = pAmount * rawMultiplier + weaponElementDamage * elementMultiplier;
            this.applyDamageToPart(bodyPartName, totalBodyPartDamage, pSource);
         } else {
            damageToApply = pAmount;
         }
      }

      boolean result = super.hurt(pSource, damageToApply);
      if (result && !this.isProcessingPartDamage && pSource.getEntity() instanceof ServerPlayer serverPlayer && indicatorRaw > 0.0F) {
         Vec3 hitPos = this.getEyePosition();
         ModNetwork.sendToPlayer(new DamageIndicatorPacket(indicatorRaw, indicatorElem, indicatorElemType, indicatorHz, hitPos), serverPlayer);
      }

      if (this.isTame() && pSource.getEntity() == this.getOwner()) {
         this.setLastHurtByMob(null);
         return result;
      } else {
         if (result
            && pSource.getEntity() instanceof LivingEntity enemy
            && (this.getTamedBehavior() != AbstractLargeMonster.TamedBehavior.PASSIVE || !this.isTame())
            && !this.threatExclusions.contains(enemy.getUUID())) {
            this.threatMap.put(enemy.getUUID(), this.threatMap.getOrDefault(enemy.getUUID(), 0.0F) + damageToApply);
         }

         if (result && !this.isEnraged() && (this.getTamedBehavior() != AbstractLargeMonster.TamedBehavior.PASSIVE || !this.isTame())) {
            float oldEnrage = this.damageUntilEnrage;
            this.damageUntilEnrage -= damageToApply;
            if (this.damageUntilEnrage <= 0.0F) {
               this.setWantsToEnrage(true);
            }
         }

         return result;
      }
   }

   protected void registerBreakablePart(String partName, float initialHealth) {
      this.partHealths.put(partName, initialHealth);
      this.partMaxHealths.put(partName, initialHealth);
   }

   protected boolean applyDamageToPart(String partName, float amount, DamageSource source) {
      if (!this.partHealths.containsKey(partName)) {
         return false;
      } else if (this.brokenParts.contains(partName)) {
         return false;
      } else if (this.pendingBreakParts.contains(partName)) {
         if (this.isPartBreakDeferred(partName, source)) {
            return false;
         } else {
            this.pendingBreakParts.remove(partName);
            this.brokenParts.add(partName);
            this.onPartBroken(partName, source);
            return true;
         }
      } else {
         float currentHealth = this.partHealths.get(partName);
         float newHealth = currentHealth - amount;
         this.partHealths.put(partName, Math.max(newHealth, 0.0F));
         if (newHealth <= 0.0F) {
            if (this.isPartBreakDeferred(partName, source)) {
               this.pendingBreakParts.add(partName);
               return false;
            } else {
               this.brokenParts.add(partName);
               this.onPartBroken(partName, source);
               return true;
            }
         } else {
            return false;
         }
      }
   }

   protected void resetPartHealth(String partName) {
      if (this.partMaxHealths.containsKey(partName)) {
         float maxHealth = this.partMaxHealths.get(partName);
         this.partHealths.put(partName, maxHealth);
         this.brokenParts.remove(partName);
         this.pendingBreakParts.remove(partName);
      }
   }

   protected void resetPartHealth(String partName, float newMaxHealth) {
      this.partHealths.put(partName, newMaxHealth);
      this.partMaxHealths.put(partName, newMaxHealth);
      this.brokenParts.remove(partName);
      this.pendingBreakParts.remove(partName);
   }

   public float getPartHealth(String partName) {
      return this.partHealths.getOrDefault(partName, 0.0F);
   }

   public float getPartMaxHealth(String partName) {
      return this.partMaxHealths.getOrDefault(partName, 0.0F);
   }

   public Set<String> getRegisteredPartNames() {
      return Collections.unmodifiableSet(this.partMaxHealths.keySet());
   }

   public void setScaledPartMaxHealth(String partName, float newMaxHealth) {
      if (!this.brokenParts.contains(partName) && !this.pendingBreakParts.contains(partName)) {
         float oldMaxHealth = this.partMaxHealths.getOrDefault(partName, 0.0F);
         if (!(oldMaxHealth <= 0.0F)) {
            float current = this.partHealths.getOrDefault(partName, oldMaxHealth);
            float ratio = current / oldMaxHealth;
            this.partMaxHealths.put(partName, newMaxHealth);
            this.partHealths.put(partName, Math.max(1.0F, newMaxHealth * ratio));
         }
      }
   }

   public boolean isPartBroken(String partName) {
      return this.brokenParts.contains(partName);
   }

   public boolean isInvulnerableTo(DamageSource pSource) {
      if (pSource.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)) {
         return true;
      } else if (this.isStuckForLongerThan(6) && pSource.is(DamageTypeTags.IS_PROJECTILE)) {
         return true;
      } else {
         return pSource.is(DamageTypeTags.IS_PROJECTILE) && this.getRandom().nextInt(3) == 3 ? true : super.isInvulnerableTo(pSource);
      }
   }

   protected void applyQueuedDamage() {
      this.isApplyingQueuedDamage = true;

      while (!this.damageQueue.isEmpty()) {
         DamageInfo info = this.damageQueue.poll();
         if (info != null && this.tickCount - this.lastHurtTick >= 2) {
            this.actuallyHurt(info.source(), info.amount());
            this.level().broadcastEntityEvent(this, (byte)2);
            this.lastHurtTick = this.tickCount;
            if (this.getHealth() <= 0.0F) {
               this.die(info.source());
               break;
            }
         }
      }

      this.isApplyingQueuedDamage = false;
   }

   public void handleParticleImpact(Vec3 impactPos) {
   }

   public void queueDamage(DamageSource pSource, float pAmount) {
      this.damageQueue.add(new DamageInfo(pSource, pAmount));
   }

   public void flash() {
      if (this.isFlashable()) {
         this.flashProgress++;
         if (this.flashProgress >= this.flashThreshold) {
            this.onFlashed(this.damageSources().magic());
         }
      }
   }

   public Vec3 getPredictedTargetPosition(LivingEntity target, int ticksInFuture) {
      return target == null ? this.position() : target.position().add(this.targetVelocity.scale((double)ticksInFuture));
   }

   public List<LivingEntity> getTargetsInOrientedBox(Vec3 anchor, Vec3 offset, double length, double height, double depth) {
      List<LivingEntity> hitTargets = new ArrayList<>();
      Vec3 forward = this.getLookAngle().normalize();
      Vec3 up = new Vec3(0.0, 1.0, 0.0);
      Vec3 horizontalForward = new Vec3(forward.x, 0.0, forward.z).normalize();
      Vec3 right = horizontalForward.cross(up).normalize();
      double searchRadius = offset.length() + Math.max(Math.max(length, height), depth) / 2.0 + 2.0;
      AABB searchArea = new AABB(
         anchor.x() - searchRadius,
         anchor.y() - searchRadius,
         anchor.z() - searchRadius,
         anchor.x() + searchRadius,
         anchor.y() + searchRadius,
         anchor.z() + searchRadius
      );

      for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, searchArea)) {
         if (target != this) {
            Vec3 vecToTarget = target.position().subtract(anchor);
            double distanceForward = vecToTarget.dot(forward);
            double distanceUp = vecToTarget.dot(up);
            double distanceRight = vecToTarget.dot(right);
            double halfLength = length / 2.0;
            double halfHeight = height / 2.0;
            double halfDepth = depth / 2.0;
            double minX = offset.x - halfLength;
            double maxX = offset.x + halfLength;
            double minY = offset.y - halfHeight;
            double maxY = offset.y + halfHeight;
            double minZ = offset.z - halfDepth;
            double maxZ = offset.z + halfDepth;
            if (distanceRight >= minX
               && distanceRight <= maxX
               && distanceUp >= minY
               && distanceUp <= maxY
               && distanceForward >= minZ
               && distanceForward <= maxZ) {
               hitTargets.add(target);
            }
         }
      }

      return hitTargets;
   }

   public boolean isTargetInOrientedBox(LivingEntity target, Vec3 offset, double length, double height, double depth) {
      if (target == null) {
         return false;
      } else {
         float s = this.getEntityScale();
         offset = offset.scale((double)s);
         length *= (double)s;
         height *= (double)s;
         depth *= (double)s;
         if (this.hasValidTargetCache && target == this.cachedTargetRef) {
            double halfLength = length / 2.0;
            if (!(this.cachedTargetRelRight < offset.x - halfLength) && !(this.cachedTargetRelRight > offset.x + halfLength)) {
               double halfDepth = depth / 2.0;
               if (!(this.cachedTargetRelForward < offset.z - halfDepth) && !(this.cachedTargetRelForward > offset.z + halfDepth)) {
                  double halfHeight = height / 2.0;
                  return !(this.cachedTargetRelUp < offset.y - halfHeight) && !(this.cachedTargetRelUp > offset.y + halfHeight);
               } else {
                  return false;
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   public void inflictRoar(double radius, int durationTicks) {
      if (!this.level().isClientSide()) {
         AABB area = this.getBoundingBox().inflate(radius);

         for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (target != this && !(target.distanceToSqr(this) > radius * radius)) {
               target.addEffect(new MobEffectInstance((MobEffect)ModEffects.DISCOMBOBULATED.get(), durationTicks, 0));
            }
         }
      }
   }

   public boolean applyDamageToTarget(LivingEntity target, AttackDefinition def) {
      if (target == this.getOwner()) {
         return false;
      } else if (this.level().isClientSide) {
         return false;
      } else {
         if (this.isTame() && target instanceof OwnableEntity ownable && ownable.getOwner() == this.getOwner()) {
            return false;
         }

         for (LargeMonsterPartEntity part : this.getBodyParts()) {
            if (part == target) {
               return false;
            }
         }

         DamageSource damageSource;
         if (def.isIndirect()) {
            damageSource = new DamageSource(
               this.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK), null, this
            );
         } else {
            damageSource = this.damageSources().mobAttack(this);
         }

         ((ICombatData)damageSource).setCombatData(def.getWeaponType(), def.getElementType(), 0.0F);
         if (ModList.get().isLoaded("epicfight")) {
            damageSource = EpicFightCompat.createGuardBreakDamageSource(this);
            if (def.isShieldIgnore()) {
               damageSource = EpicFightCompat.addGuardPuncture(damageSource);
            }

            damageSource = EpicFightCompat.addDodgeBypass(damageSource);
         } else if (def.isShieldIgnore()) {
            target.stopUsingItem();
         }

         float damage = (float)(this.getAttributeValue(Attributes.ATTACK_DAMAGE) * (double)def.getDamageMultiplier());
         if (target.hurt(damageSource, damage)) {
            this.applyKnockback(target, def.getKnockbackType(), def.getKnockbackStrength());
            if (target instanceof Player player && def.getStunBuildup() > 0) {
               player.getCapability(ModCapabilities.PLAYER_STUN).ifPresent(stunCap -> {
                  if (!player.hasEffect((MobEffect)ModEffects.STUNNED.get())) {
                     stunCap.addStun(def.getStunBuildup());
                     if (stunCap.getStunValue() >= 100) {
                        player.addEffect(new MobEffectInstance((MobEffect)ModEffects.STUNNED.get(), 100, 0));
                        player.level().playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0F, 1.0F);
                        stunCap.setStunValue(0);
                     }
                  }
               });
            }

            for (AttackDefinition.ChanceEffect entry : def.getEffects()) {
               if (this.getRandom().nextFloat() < entry.chance()) {
                  MobEffectInstance definedInstance = entry.effect();
                  int newAmplifier = definedInstance.getAmplifier();
                  int duration = definedInstance.getDuration();
                  if (target.hasEffect(definedInstance.getEffect())) {
                     MobEffectInstance currentEffect = target.getEffect(definedInstance.getEffect());
                     if (currentEffect != null) {
                        newAmplifier = Math.min(currentEffect.getAmplifier() + 1, 3);
                     }
                  }

                  MobEffectInstance newInstance = new MobEffectInstance(
                     definedInstance.getEffect(), duration, newAmplifier, definedInstance.isAmbient(), definedInstance.isVisible(), definedInstance.showIcon()
                  );
                  target.addEffect(newInstance);
               }
            }

            def.onHit(this, target);
            return true;
         } else {
            if (def.isShieldBreak() && def.getShieldDownDuration() > 0) {
               ItemStack shield = ItemStack.EMPTY;
               if (target instanceof Player player) {
                  shield = player.getUseItem();
               }

               target.stopUsingItem();
               if (target instanceof Player player && !shield.isEmpty()) {
                  player.getCooldowns().addCooldown(shield.getItem(), def.getShieldDownDuration());
                  this.level().broadcastEntityEvent(target, (byte)30);
               }
            }

            return false;
         }
      }
   }

   public void dealDamageInOrientedBox(Vec3 anchor, Vec3 offset, double length, double height, double depth, AttackDefinition definition) {
      float s = this.getEntityScale();

      for (LivingEntity target : this.getTargetsInOrientedBox(anchor, offset.scale((double)s), length * (double)s, height * (double)s, depth * (double)s)) {
         this.applyDamageToTarget(target, definition);
      }
   }

   public void applyKnockback(LivingEntity target, AbstractLargeMonster.KnockbackType knockbackType, double knockbackStrength) {
      if (knockbackType != AbstractLargeMonster.KnockbackType.NONE) {
         Vec3 knockbackDirection = Vec3.ZERO;
         switch (knockbackType) {
            case STANDARD:
               Vec3 awayDir = target.position().subtract(this.position());
               knockbackDirection = new Vec3(awayDir.x(), 0.0, awayDir.z()).normalize();
               break;
            case UPWARD:
               Vec3 awayFromDragon = target.position().subtract(this.position());
               Vec3 horizontalPush = new Vec3(awayFromDragon.x(), 0.0, awayFromDragon.z()).normalize().scale(0.2);
               knockbackDirection = new Vec3(horizontalPush.x, 1.0, horizontalPush.z).normalize();
               break;
            case LATERAL:
               Vec3 forward = this.getLookAngle();
               knockbackDirection = new Vec3(-forward.z, 0.0, forward.x).normalize();
               break;
            case FORWARD:
               Vec3 lookDir = this.getLookAngle();
               knockbackDirection = new Vec3(lookDir.x(), 0.0, lookDir.z()).normalize();
         }

         if (knockbackDirection.lengthSqr() > 0.0) {
            target.setDeltaMovement(target.getDeltaMovement().add(knockbackDirection.scale(knockbackStrength)));
         }
      }
   }

   public AbstractLargeMonster.RelativePosition getTargetRelativePosition(@Nullable LivingEntity target) {
      if (target == null) {
         return AbstractLargeMonster.RelativePosition.FRONT;
      } else {
         Vec3 forward = this.getLookAngle();
         Vec3 forwardHorizontal = new Vec3(forward.x, 0.0, forward.z).normalize();
         Vec3 toTarget = target.position().subtract(this.position());
         if (toTarget.x * toTarget.x + toTarget.z * toTarget.z < 1.0E-5) {
            return AbstractLargeMonster.RelativePosition.FRONT;
         } else {
            Vec3 toTargetHorizontal = new Vec3(toTarget.x, 0.0, toTarget.z).normalize();
            double angleToTarget = Math.atan2(toTargetHorizontal.z, toTargetHorizontal.x);
            double angleForward = Math.atan2(forwardHorizontal.z, forwardHorizontal.x);
            double relativeAngleDegrees = Math.toDegrees(angleForward - angleToTarget);
            double wrappedAngle = Mth.wrapDegrees(relativeAngleDegrees);
            if (wrappedAngle >= -22.5 && wrappedAngle <= 22.5) {
               return AbstractLargeMonster.RelativePosition.FRONT;
            } else if (wrappedAngle > 22.5 && wrappedAngle <= 67.5) {
               return AbstractLargeMonster.RelativePosition.FRONT_LEFT;
            } else if (wrappedAngle > 67.5 && wrappedAngle <= 112.5) {
               return AbstractLargeMonster.RelativePosition.LEFT;
            } else if (wrappedAngle > 112.5 && wrappedAngle <= 157.5) {
               return AbstractLargeMonster.RelativePosition.BACK_LEFT;
            } else if (wrappedAngle < -22.5 && wrappedAngle >= -67.5) {
               return AbstractLargeMonster.RelativePosition.FRONT_RIGHT;
            } else if (wrappedAngle < -67.5 && wrappedAngle >= -112.5) {
               return AbstractLargeMonster.RelativePosition.RIGHT;
            } else {
               return wrappedAngle < -112.5 && wrappedAngle >= -157.5
                  ? AbstractLargeMonster.RelativePosition.BACK_RIGHT
                  : AbstractLargeMonster.RelativePosition.BACK;
            }
         }
      }
   }

   public boolean isTargetAttacking() {
      LivingEntity target = this.getTarget();
      return target != null && target.attackAnim > 0.0F;
   }

   public boolean isTargetHealing() {
      if (this.getTarget() instanceof Player player && player.isUsingItem()) {
         ItemStack itemInUse = player.getUseItem();
         return itemInUse.getUseAnimation() == UseAnim.EAT || itemInUse.getUseAnimation() == UseAnim.DRINK;
      }

      return false;
   }

   public boolean isTargetBlocking() {
      LivingEntity target = this.getTarget();
      return target != null && target.isBlocking();
   }

   public boolean isTargetLowOnHealth() {
      LivingEntity target = this.getTarget();
      return target == null ? false : target.getHealth() / target.getMaxHealth() <= 0.4F;
   }

   public boolean isTargetIncapacitated() {
      LivingEntity target = this.getTarget();
      return target == null ? false : target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && target.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() > 2;
   }

   public boolean isTargetRunningAway() {
      LivingEntity target = this.getTarget();
      if (target != null && !(this.targetVelocity.lengthSqr() < 0.01)) {
         Vec3 directionToTarget = target.position().subtract(this.position()).normalize();
         Vec3 targetMovementDirection = this.targetVelocity.normalize();
         return targetMovementDirection.dot(directionToTarget) > 0.5;
      } else {
         return false;
      }
   }

   public boolean hasClearLineOfSight() {
      LivingEntity target = this.getTarget();
      return target == null
         ? false
         : this.level().clip(new ClipContext(this.getEyePosition(), target.getEyePosition(), Block.COLLIDER, Fluid.NONE, this)).getType() == Type.MISS;
   }

   public Vec3 getPredictedDirection(Vec3 anchor, int ticksInFuture, LivingEntity target) {
      if (target != null) {
         Vec3 predictedPos = this.getPredictedTargetPosition(target, ticksInFuture);
         Vec3 directionVec = predictedPos.subtract(anchor);
         return directionVec.normalize();
      } else {
         return this.getLookAngle();
      }
   }

   public Vec3 getPredictedDirection(Vec3 anchor, int ticksInFuture) {
      return this.getPredictedDirection(anchor, ticksInFuture, this.getTarget());
   }

   public Vec3 getPredictedHorizontalDirection(int tickInFuture, LivingEntity target) {
      if (target != null) {
         Vec3 predictedPos = this.getPredictedTargetPosition(target, tickInFuture);
         Vec3 directionVec = predictedPos.subtract(this.position());
         return new Vec3(directionVec.x(), 0.0, directionVec.z()).normalize();
      } else {
         Vec3 lookAngle = this.getLookAngle();
         return new Vec3(lookAngle.x(), 0.0, lookAngle.z()).normalize();
      }
   }

   public Vec3 getPredictedHorizontalDirection(int tickInFuture) {
      return this.getPredictedHorizontalDirection(tickInFuture, this.getTarget());
   }

   public float getPredictedAngle(int tickInFuture, LivingEntity target) {
      Vec3 directionToTarget = this.getPredictedHorizontalDirection(tickInFuture, target);
      return this.getYawFromDirection(directionToTarget);
   }

   public float getPredictedAngle(int tickInFuture) {
      return this.getPredictedAngle(tickInFuture, this.getTarget());
   }

   public boolean isTargetOnLeft(LivingEntity target) {
      if (target == null) {
         return false;
      } else {
         Vec3 forward = this.getLookAngle();
         Vec3 forwardHorizontal = new Vec3(forward.x, 0.0, forward.z).normalize();
         Vec3 toTarget = target.position().subtract(this.position());
         Vec3 toTargetHorizontal = new Vec3(toTarget.x, 0.0, toTarget.z).normalize();
         double crossProductY = forwardHorizontal.x * toTargetHorizontal.z - forwardHorizontal.z * toTargetHorizontal.x;
         return !(crossProductY > 0.0);
      }
   }

   public boolean isPositionOnLeft(Vec3 position) {
      Vec3 forward = this.getLookAngle();
      Vec3 forwardHorizontal = new Vec3(forward.x, 0.0, forward.z).normalize();
      Vec3 toTarget = position.subtract(this.position());
      Vec3 toTargetHorizontal = new Vec3(toTarget.x, 0.0, toTarget.z).normalize();
      double crossProductY = forwardHorizontal.x * toTargetHorizontal.z - forwardHorizontal.z * toTargetHorizontal.x;
      return !(crossProductY > 0.0);
   }

   public void addPartOffset(LargeMonsterPartEntity<?> part, Vec3 offset) {
      if (this.additivePartOffsets.containsKey(part)) {
         this.additivePartOffsets.put(part, this.additivePartOffsets.get(part).add(offset));
      }
   }

   public Vec3 getPartOffset(LargeMonsterPartEntity<?> part) {
      return this.additivePartOffsets.get(part);
   }

   public void setPartOffset(LargeMonsterPartEntity<?> part, Vec3 offset) {
      this.additivePartOffsets.put(part, offset);
   }

   public void resetPartOffsets() {
      for (LargeMonsterPartEntity<?> part : this.getBodyParts()) {
         this.additivePartOffsets.put(part, Vec3.ZERO);
      }
   }

   public void spawnShockwave(Vec3 spawnPos, float yaw, float pitch, float maxRadius, float damage, int lifetime) {
      if (!this.level().isClientSide) {
         ShockwaveEntity shockwave = new ShockwaveEntity(this.level(), spawnPos, this, maxRadius, damage, lifetime);
         shockwave.setYRot(yaw);
         shockwave.setXRot(pitch);
         this.level().addFreshEntity(shockwave);
      }
   }

   public void spawnHeavingGroundEffect(float radius, int duration) {
      radius *= this.getEntityScale();
      if (!this.level().isClientSide) {
         List<BlockPos> blocks = new ArrayList<>();
         List<BlockState> states = new ArrayList<>();
         BlockPos center = this.blockPosition();

         for (BlockPos pos : BlockPos.betweenClosed(center.offset((int)(-radius), -2, (int)(-radius)), center.offset((int)radius, 2, (int)radius))) {
            if (pos.distSqr(center) <= (double)(radius * radius)) {
               MutableBlockPos groundPos = pos.mutable();

               while (this.level().getBlockState(groundPos).isAir() && groundPos.getY() > this.level().getMinBuildHeight()) {
                  groundPos.move(Direction.DOWN);
               }

               BlockState groundState = this.level().getBlockState(groundPos);
               if (groundState.isSolid()) {
                  blocks.add(groundPos.immutable());
                  states.add(groundState);
               }
            }
         }

         HeavingGroundEffectEntity effect = new HeavingGroundEffectEntity(this.level(), blocks, states, duration, radius);
         effect.setPos(this.position());
         this.level().addFreshEntity(effect);
      }
   }

   public void spawnSmashedGroundEffect(Vec3 offset, float radius, int duration) {
      this.spawnSmashedGroundEffect(this.position(), offset, radius, duration);
   }

   public void spawnSmashedGroundEffect(Vec3 anchor, Vec3 offset, float radius, int duration) {
      float s = this.getEntityScale();
      offset = offset.scale((double)s);
      radius *= s;
      if (!this.level().isClientSide) {
         Vec3 rotatedOffset = offset.yRot(-this.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 centerPos = anchor.add(rotatedOffset);
         List<BlockPos> blocks = new ArrayList<>();
         List<BlockState> states = new ArrayList<>();
         BlockPos center = BlockPos.containing(centerPos);

         for (BlockPos pos : BlockPos.betweenClosed(center.offset((int)(-radius), -3, (int)(-radius)), center.offset((int)radius, 3, (int)radius))) {
            if (pos.distSqr(center) <= (double)(radius * radius)) {
               MutableBlockPos groundPos = pos.mutable();

               while (this.level().getBlockState(groundPos).isAir() && groundPos.getY() > this.level().getMinBuildHeight()) {
                  groundPos.move(Direction.DOWN);
               }

               BlockState groundState = this.level().getBlockState(groundPos);
               if (groundState.isSolid() && !blocks.contains(groundPos)) {
                  blocks.add(groundPos.immutable());
                  states.add(groundState);
               }
            }
         }

         if (!blocks.isEmpty()) {
            SmashedGroundEffectEntity effect = new SmashedGroundEffectEntity(this.level(), blocks, states, duration, radius);
            effect.setPos(centerPos);
            this.level().addFreshEntity(effect);
         }
      }
   }

   public void spawnGroundEffects(Vec3 offset, float spawnRadius, int debrisCount, int dustCount, int bigDustCount) {
      this.spawnGroundEffects(this.position(), offset, spawnRadius, debrisCount, dustCount, bigDustCount, Vec3.ZERO, 1.0F, 1.0F);
   }

   public void spawnGroundEffects(Vec3 offset, float spawnRadius, int debrisCount, int dustCount, int bigDustCount, float horizontalPower, float verticalPower) {
      this.spawnGroundEffects(this.position(), offset, spawnRadius, debrisCount, dustCount, bigDustCount, Vec3.ZERO, horizontalPower, verticalPower);
   }

   public void spawnGroundEffects(Vec3 anchor, Vec3 offset, float spawnRadius, int debrisCount, int dustCount, int bigDustCount) {
      this.spawnGroundEffects(anchor, offset, spawnRadius, debrisCount, dustCount, bigDustCount, Vec3.ZERO, 1.0F, 1.0F);
   }

   public void spawnGroundEffects(
      Vec3 anchor, Vec3 offset, float spawnRadius, int debrisCount, int dustCount, int bigDustCount, float horizontalPower, float verticalPower
   ) {
      this.spawnGroundEffects(anchor, offset, spawnRadius, debrisCount, dustCount, bigDustCount, Vec3.ZERO, horizontalPower, verticalPower);
   }

   public void spawnGroundEffects(
      Vec3 anchor,
      Vec3 offset,
      float spawnRadius,
      int debrisCount,
      int dustCount,
      int bigDustCount,
      Vec3 velocityBias,
      float horizontalPower,
      float verticalPower
   ) {
      if (!this.level().isClientSide) {
         float s = this.getEntityScale();
         offset = offset.scale((double)s);
         spawnRadius *= s;
         debrisCount = (int)((float)debrisCount * s);
         dustCount = (int)((float)dustCount * s);
         bigDustCount = (int)((float)bigDustCount * s);
         Vec3 rotatedOffset = offset.yRot(-this.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 rotatedVelocityBias = velocityBias.yRot(-this.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 centerPos = anchor.add(rotatedOffset);

         for (int i = 0; i < debrisCount; i++) {
            double angle = this.getRandom().nextDouble() * 2.0 * Math.PI;
            double distance = this.getRandom().nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = this.level().getBlockState(groundPos);
            if (!groundState.isAir()) {
               DebrisParticleOptions options = new DebrisParticleOptions(groundState);
               double randomX = (this.getRandom().nextDouble() - 0.5) * 0.8 * (double)horizontalPower;
               double randomY = this.getRandom().nextDouble() * 0.8 * (double)verticalPower;
               double randomZ = (this.getRandom().nextDouble() - 0.5) * 0.8 * (double)horizontalPower;
               Vec3 finalVelocity = new Vec3(randomX, randomY, randomZ).add(rotatedVelocityBias);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, finalVelocity, true), this);
            }
         }

         for (int ix = 0; ix < dustCount; ix++) {
            double angle = this.getRandom().nextDouble() * 2.0 * Math.PI;
            double distance = this.getRandom().nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = this.level().getBlockState(groundPos);
            if (!groundState.isAir()) {
               DustParticleOptions options = new DustParticleOptions(groundState);
               double randomX = (this.getRandom().nextDouble() - 0.5) * 0.15 * (double)horizontalPower;
               double randomY = this.getRandom().nextDouble() * 0.15 * (double)verticalPower;
               double randomZ = (this.getRandom().nextDouble() - 0.5) * 0.15 * (double)horizontalPower;
               Vec3 finalVelocity = new Vec3(randomX, randomY, randomZ).add(rotatedVelocityBias);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, finalVelocity, true), this);
            }
         }

         for (int ixx = 0; ixx < bigDustCount; ixx++) {
            double angle = this.getRandom().nextDouble() * 2.0 * Math.PI;
            double distance = this.getRandom().nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = this.level().getBlockState(groundPos);
            if (!groundState.isAir()) {
               BigDustParticleOptions options = new BigDustParticleOptions(groundState);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, rotatedVelocityBias, true), this);
            }
         }
      }
   }

   public void spawnRingParticles(Vec3 anchor, Vec3 offset, float ringRadius, int debrisCount, int dustCount, int bigDustCount, float velocityMagnitude) {
      if (!this.level().isClientSide) {
         float s = this.getEntityScale();
         offset = offset.scale((double)s);
         ringRadius *= s;
         debrisCount = (int)((float)debrisCount * s);
         dustCount = (int)((float)dustCount * s);
         bigDustCount = (int)((float)bigDustCount * s);
         Vec3 rotatedOffset = offset.yRot(-this.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 centerPos = anchor.add(rotatedOffset);

         for (int i = 0; i < debrisCount; i++) {
            double angle = (Math.PI * 2) * (double)i / (double)debrisCount;
            double offsetX = Math.cos(angle) * (double)ringRadius;
            double offsetZ = Math.sin(angle) * (double)ringRadius;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = this.level().getBlockState(groundPos);
            if (!groundState.isAir()) {
               DebrisParticleOptions options = new DebrisParticleOptions(groundState);
               Vec3 outward = new Vec3(offsetX, 0.0, offsetZ).normalize().scale((double)velocityMagnitude);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, outward, true), this);
            }
         }

         for (int ix = 0; ix < dustCount; ix++) {
            double angle = (Math.PI * 2) * (double)ix / (double)dustCount;
            double offsetX = Math.cos(angle) * (double)ringRadius;
            double offsetZ = Math.sin(angle) * (double)ringRadius;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = this.level().getBlockState(groundPos);
            if (!groundState.isAir()) {
               DustParticleOptions options = new DustParticleOptions(groundState);
               Vec3 outward = new Vec3(offsetX, 0.0, offsetZ).normalize().scale((double)velocityMagnitude);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, outward, true), this);
            }
         }

         for (int ixx = 0; ixx < bigDustCount; ixx++) {
            double angle = (Math.PI * 2) * (double)ixx / (double)bigDustCount;
            double offsetX = Math.cos(angle) * (double)ringRadius;
            double offsetZ = Math.sin(angle) * (double)ringRadius;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = this.level().getBlockState(groundPos);
            if (!groundState.isAir()) {
               BigDustParticleOptions options = new BigDustParticleOptions(groundState);
               Vec3 outward = new Vec3(offsetX, 0.0, offsetZ).normalize().scale((double)velocityMagnitude);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, outward, true), this);
            }
         }
      }
   }

   @Nullable
   public LivingEntity getControllingPassenger() {
      return (LivingEntity)this.getFirstPassenger();
   }

   public Component getDisplayName() {
      return this.getName();
   }

   public void addAdditionalSaveData(CompoundTag pCompound) {
      super.addAdditionalSaveData(pCompound);
      pCompound.putBoolean("IsEnraged", this.isEnraged());
      pCompound.putInt("EnrageTicks", this.enrageDurationTicks);
      pCompound.putInt("StaggerCount", this.staggerCount);
      pCompound.putInt("ToppleCount", this.toppleCount);
      pCompound.putBoolean("HasDroppedToppleLoot", this.hasDroppedToppleLoot);
      pCompound.putInt("FlashProgress", this.flashProgress);
      pCompound.putInt("FlashThreshold", this.flashThreshold);
      CompoundTag partHealthsTag = new CompoundTag();

      for (Entry<String, Float> entry : this.partHealths.entrySet()) {
         partHealthsTag.putFloat(entry.getKey(), entry.getValue());
      }

      pCompound.put("PartHealths", partHealthsTag);
      CompoundTag partMaxHealthsTag = new CompoundTag();

      for (Entry<String, Float> entry : this.partMaxHealths.entrySet()) {
         partMaxHealthsTag.putFloat(entry.getKey(), entry.getValue());
      }

      pCompound.put("PartMaxHealths", partMaxHealthsTag);
      ListTag brokenPartsTag = new ListTag();

      for (String partName : this.brokenParts) {
         brokenPartsTag.add(StringTag.valueOf(partName));
      }

      pCompound.put("BrokenParts", brokenPartsTag);
      ListTag pendingBreakPartsTag = new ListTag();

      for (String partName : this.pendingBreakParts) {
         pendingBreakPartsTag.add(StringTag.valueOf(partName));
      }

      pCompound.put("PendingBreakParts", pendingBreakPartsTag);
      pCompound.putBoolean("Tempered", this.isTempered());
      pCompound.putFloat("EntityScale", this.getEntityScale());
   }

   public void readAdditionalSaveData(CompoundTag pCompound) {
      super.readAdditionalSaveData(pCompound);
      if (pCompound.getBoolean("Tempered")) {
         this.setTempered(true);
      }

      this.setEnraged(pCompound.getBoolean("IsEnraged"));
      this.enrageDurationTicks = pCompound.getInt("EnrageTicks");
      this.staggerCount = pCompound.getInt("StaggerCount");
      this.toppleCount = pCompound.getInt("ToppleCount");
      this.hasDroppedToppleLoot = pCompound.getBoolean("HasDroppedToppleLoot");
      this.flashProgress = pCompound.getInt("FlashProgress");
      this.flashThreshold = pCompound.getInt("FlashThreshold");
      if (pCompound.contains("PartHealths", 10)) {
         CompoundTag partHealthsTag = pCompound.getCompound("PartHealths");
         this.partHealths.clear();

         for (String key : partHealthsTag.getAllKeys()) {
            this.partHealths.put(key, partHealthsTag.getFloat(key));
         }
      }

      if (pCompound.contains("PartMaxHealths", 10)) {
         CompoundTag partMaxHealthsTag = pCompound.getCompound("PartMaxHealths");
         this.partMaxHealths.clear();

         for (String key : partMaxHealthsTag.getAllKeys()) {
            this.partMaxHealths.put(key, partMaxHealthsTag.getFloat(key));
         }
      }

      if (pCompound.contains("BrokenParts", 9)) {
         ListTag brokenPartsTag = pCompound.getList("BrokenParts", 8);
         this.brokenParts.clear();

         for (int i = 0; i < brokenPartsTag.size(); i++) {
            this.brokenParts.add(brokenPartsTag.getString(i));
         }
      }

      if (pCompound.contains("PendingBreakParts", 9)) {
         ListTag pendingBreakPartsTag = pCompound.getList("PendingBreakParts", 8);
         this.pendingBreakParts.clear();

         for (int i = 0; i < pendingBreakPartsTag.size(); i++) {
            this.pendingBreakParts.add(pendingBreakPartsTag.getString(i));
         }
      }

      if (pCompound.contains("EntityScale")) {
         this.setEntityScale(pCompound.getFloat("EntityScale"));
      }
   }

   public float getMaxTurnRate() {
      return 6.0F;
   }

   public void setId(int pId) {
      super.setId(pId);

      for (int i = 0; i < this.getBodyParts().length; i++) {
         this.getBodyParts()[i].setId(pId + i + 1);
      }
   }

   public void onAddedToWorld() {
      super.onAddedToWorld();
      if (!this.level().isClientSide) {
         for (LargeMonsterPartEntity<?> part : this.getBodyParts()) {
            this.level().addFreshEntity(part);
         }
      }
   }

   public void lookAt(Anchor pAnchor, Vec3 pTarget) {
   }

   @NotNull
   public AABB getBoundingBoxForCulling() {
      return super.getBoundingBoxForCulling().inflate(5.0);
   }

   public void setTarget(@Nullable LivingEntity pTarget) {
      if (this.isTame() && pTarget instanceof OwnableEntity ownableEntity && ownableEntity.getOwner() == this.getOwner()) {
         return;
      }

      if (pTarget instanceof Player player && (player.isCreative() || player.isSpectator())) {
         return;
      }

      for (LargeMonsterPartEntity<?> part : this.getBodyParts()) {
         if (pTarget == part) {
            return;
         }
      }

      super.setTarget(pTarget);
   }

   public void addActiveDamagePart(LargeMonsterPartEntity<?> part) {
      this.activeDamageParts.add(part);
   }

   public void removeActiveDamagePart(LargeMonsterPartEntity<?> part) {
      this.activeDamageParts.remove(part);
   }

   public void clearActiveDamageParts() {
      this.activeDamageParts.clear();
   }

   public void clearHitEntities() {
      this.hitEntitiesThisAttack.clear();
   }

   public void applyTemporaryThreat(UUID source, float amount, int durationTicks) {
      if (!this.threatExclusions.contains(source)) {
         this.temporaryThreats.put(source, new AbstractLargeMonster.ThreatModifier(amount, durationTicks));
         if (this.level() instanceof ServerLevel serverLevel && serverLevel.getEntity(source) instanceof LivingEntity livingTaunter) {
            this.setTarget(livingTaunter);
         }
      }
   }

   protected void updateTemporaryThreats() {
      if (!this.temporaryThreats.isEmpty()) {
         this.temporaryThreats.entrySet().removeIf(entry -> {
            AbstractLargeMonster.ThreatModifier mod = entry.getValue();
            mod.durationTicks--;
            return mod.durationTicks <= 0;
         });
      }
   }

   public LivingEntity findNthHighestThreat(int n) {
      if (n > 0 && this.level() instanceof ServerLevel serverLevel) {
         List var7 = this.threatMap.entrySet().stream().sorted(Entry.<UUID, Float>comparingByValue().reversed()).toList();
         if (n > var7.size()) {
            return null;
         } else {
            UUID targetUUID = (UUID)((Entry)var7.get(n - 1)).getKey();
            if (serverLevel.getEntity(targetUUID) instanceof LivingEntity livingTarget && livingTarget.isAlive()) {
               return livingTarget;
            }

            return null;
         }
      } else {
         return null;
      }
   }

   protected void addToHistory(T ability) {
      if (ability != this.getNoneAbility()) {
         this.moveHistory.addFirst(ability);

         while (this.moveHistory.size() > 5) {
            this.moveHistory.removeLast();
         }
      }
   }

   public boolean hasUsedAbilityInLast(T ability, int lookbackCount) {
      int limit = Math.min(lookbackCount, this.moveHistory.size());

      for (int i = 0; i < limit; i++) {
         if (this.moveHistory.get(i) == ability) {
            return true;
         }
      }

      return false;
   }

   public T getLastUsedAbility() {
      return this.moveHistory.isEmpty() ? this.getNoneAbility() : this.moveHistory.get(0);
   }

   public int countUsageInLast(T ability, int lookbackCount) {
      int count = 0;
      int limit = Math.min(lookbackCount, this.moveHistory.size());

      for (int i = 0; i < limit; i++) {
         if (this.moveHistory.get(i) == ability) {
            count++;
         }
      }

      return count;
   }

   @Override
   public final T getCurrentAbility() {
      int ordinal = (Integer)this.entityData.get(ABILITY_STATE);
      return ordinal >= 0 && ordinal < ((Enum[])this.abilityClass.getEnumConstants()).length
         ? this.abilityClass.getEnumConstants()[ordinal]
         : this.abilityClass.getEnumConstants()[0];
   }

   @Override
   public final void setCurrentAbility(T ability) {
      if (!this.level().isClientSide()) {
         T previousAbility = this.getCurrentAbility();
         this.entityData.set(ABILITY_STATE, ability.ordinal());
         if (ability != this.getNoneAbility() && ability != previousAbility) {
            this.addToHistory(ability);
            this.lastUsedAbility = ability;
            this.lastAbilityTick = this.tickCount;
            this.setEnragedAbility(this.isEnraged());
         }

         if (ability == this.getNoneAbility()) {
            this.lastAbilityFinishTick = this.tickCount;
         }
      }
   }

   @Override
   public boolean isAttacking() {
      return this.getCurrentAbility() != this.getNoneAbility();
   }

   public boolean isAbilityEnraged() {
      return (Boolean)this.entityData.get(ENRAGED_ABILITY);
   }

   public void setEnragedAbility(boolean isEnraged) {
      this.entityData.set(ENRAGED_ABILITY, isEnraged);
   }

   public boolean isEnraged() {
      return (Boolean)this.entityData.get(ENRAGED);
   }

   public void setEnraged(boolean enraged) {
      this.entityData.set(ENRAGED, enraged);
      if (enraged) {
         this.enrageDurationTicks = this.getEnrageDurationTicks();
      } else {
         this.damageUntilEnrage = this.getMaxHealth() * this.getEnrageResetThreshold();
      }
   }

   protected float getInitialEnrageThreshold() {
      return 0.3F;
   }

   protected float getEnrageResetThreshold() {
      return 0.4F;
   }

   protected int getEnrageDurationTicks() {
      return 1500;
   }

   public Map<UUID, AbstractLargeMonster.ThreatModifier> getTemporaryThreats() {
      return this.temporaryThreats;
   }

   public float getTotalThreat(UUID uuid) {
      float permanent = this.threatMap.getOrDefault(uuid, 0.0F);
      float temporary = this.temporaryThreats.containsKey(uuid) ? this.temporaryThreats.get(uuid).amount : 0.0F;
      return permanent + temporary;
   }

   public void addThreat(UUID source, float amount) {
      if (!this.isTame() || this.getOwner() == null || !source.equals(this.getOwner().getUUID())) {
         if (!this.threatExclusions.contains(source)) {
            this.threatMap.put(source, Math.max(0.0F, this.threatMap.getOrDefault(source, 0.0F) + amount));
         }
      }
   }

   public void addThreatExclusion(UUID uuid) {
      this.threatExclusions.add(uuid);
   }

   public void removeThreatExclusion(UUID uuid) {
      this.threatExclusions.remove(uuid);
   }

   public boolean isThreatExcluded(UUID uuid) {
      return this.threatExclusions.contains(uuid);
   }

   public boolean isTempered() {
      return (Boolean)this.entityData.get(TEMPERED);
   }

   public void setTempered(boolean tempered) {
      this.entityData.set(TEMPERED, tempered);
      if (tempered) {
         this.onBecomeTempered();
      }
   }

   protected void onBecomeTempered() {
   }

   public boolean isRotationManual() {
      return (Boolean)this.entityData.get(MANUAL_ROTAION);
   }

   public void setRotationManual(boolean manual) {
      if (manual) {
         this.setTargetRotation(this.yBodyRot, 0.0F, 0);
      }

      this.setYHeadRot(this.yBodyRot);
      this.entityData.set(MANUAL_ROTAION, manual);
   }

   public void startTrackingEntity(LivingEntity target, int durationTicks, float maxTurnSpeed) {
      if (!this.level().isClientSide && target != null) {
         this.entityData.set(TRACKING_MODE, (byte)AbstractLargeMonster.TrackingMode.ENTITY.ordinal());
         this.entityData.set(TRACKING_TARGET_ID, target.getId());
         this.entityData.set(TRACKING_DURATION, durationTicks);
         this.maxTurnSpeed = maxTurnSpeed;
         this.setRotationManual(true);
      }
   }

   public void startTrackingPosition(Vec3 position, int durationTicks, float maxTurnSpeed) {
      if (!this.level().isClientSide) {
         this.entityData.set(TRACKING_MODE, (byte)AbstractLargeMonster.TrackingMode.POSITION.ordinal());
         this.trackingPositionTarget = position;
         this.entityData.set(TRACKING_DURATION, durationTicks);
         this.maxTurnSpeed = maxTurnSpeed;
      }
   }

   public void stopTracking() {
      if (!this.level().isClientSide) {
         this.entityData.set(TRACKING_MODE, (byte)AbstractLargeMonster.TrackingMode.NONE.ordinal());
         this.entityData.set(TRACKING_TARGET_ID, -1);
         this.entityData.set(TRACKING_DURATION, 0);
      }
   }

   public AbstractLargeMonster.TrackingMode getTrackingMode() {
      return AbstractLargeMonster.TrackingMode.values()[this.entityData.get(TRACKING_MODE)];
   }

   public AbstractLargeMonster.TamedBehavior getTamedBehavior() {
      return AbstractLargeMonster.TamedBehavior.values()[this.entityData.get(TAMED_BEHAVIOR)];
   }

   public void setTamedBehavior(AbstractLargeMonster.TamedBehavior behavior) {
      this.entityData.set(TAMED_BEHAVIOR, (byte)behavior.ordinal());
      this.refreshGoals();
   }

   public AbstractLargeMonster.TamedStance getTamedStance() {
      return AbstractLargeMonster.TamedStance.values()[this.entityData.get(TAMED_STANCE)];
   }

   public void setTamedStance(AbstractLargeMonster.TamedStance stance) {
      this.entityData.set(TAMED_STANCE, (byte)stance.ordinal());
      this.setOrderedToSit(stance == AbstractLargeMonster.TamedStance.SITTING);
      this.refreshGoals();
      if (stance == AbstractLargeMonster.TamedStance.SITTING) {
         this.staggerCount = 0;
         this.toppleCount = 0;
         this.flashProgress = 0;
         this.flashThreshold = 1;
      }
   }

   public final S getCurrentStaggerState() {
      int ordinal = (Integer)this.entityData.get(STAGGER_STATE);
      S[] constants = this.staggerClass.getEnumConstants();
      return ordinal >= 0 && ordinal < constants.length ? constants[ordinal] : this.getNoneStagger();
   }

   public final void setCurrentStaggerState(S state) {
      if (!this.level().isClientSide()) {
         this.entityData.set(STAGGER_STATE, state.ordinal());
      }
   }

   public float getTargetYaw() {
      return (Float)this.entityData.get(TARGET_YAW);
   }

   public float getTargetPitch() {
      return (Float)this.entityData.get(TARGET_PITCH);
   }

   public boolean isRiderAscending() {
      return (Boolean)this.entityData.get(IS_RIDER_ASCENDING);
   }

   public void setRiderAscending(boolean ascending) {
      this.entityData.set(IS_RIDER_ASCENDING, ascending);
   }

   public boolean isRiderDescending() {
      return (Boolean)this.entityData.get(IS_RIDER_DESCENDING);
   }

   public void setRiderDescending(boolean descending) {
      this.entityData.set(IS_RIDER_DESCENDING, descending);
   }

   public boolean isApplyingQueuedDamage() {
      return this.isApplyingQueuedDamage;
   }

   public boolean isStuck() {
      return this.stuckTimer > 2;
   }

   public boolean isStuckForLongerThan(int seconds) {
      return this.stuckTimer >= seconds;
   }

   public Map<UUID, Float> getThreatMap() {
      return this.threatMap;
   }

   public boolean wantsToEnrage() {
      return this.wantsToEnrage;
   }

   public void setWantsToEnrage(boolean wantsToEnrage) {
      this.wantsToEnrage = wantsToEnrage;
   }

   protected void doPush(Entity pEntity) {
      if (pEntity != this) {
         for (LargeMonsterPartEntity<?> part : this.getBodyParts()) {
            if (pEntity == part) {
               return;
            }
         }

         if (pEntity.isPushable()) {
            double dx = pEntity.getX() - this.getX();
            double dz = pEntity.getZ() - this.getZ();
            double distSqr = dx * dx + dz * dz;
            double collisionRadius = (double)this.getBbWidth() / 2.0 + (double)pEntity.getBbWidth() / 2.0 + 0.4;
            if (distSqr > 0.01 && distSqr < collisionRadius * collisionRadius) {
               double dist = (double)Mth.sqrt((float)distSqr);
               dx /= dist;
               dz /= dist;
               double strength = 0.4;
               Vec3 bossVel = this.getDeltaMovement();
               double var10001 = bossVel.x * 0.2 + dx * strength;
               double var10003 = bossVel.z * 0.2;
               pEntity.setDeltaMovement(var10001, pEntity.getDeltaMovement().y, var10003 + dz * strength);
               pEntity.hasImpulse = true;
            }
         }
      }
   }

   public boolean isIgnoringHighestThreat() {
      return this.ignoreHighestThreatTimer > 0;
   }

   public void setIgnoreHighestThreat(int ticks) {
      this.ignoreHighestThreatTimer = ticks;
   }

   public boolean isAffectedByPotions() {
      return false;
   }

   public void handleDamageEvent(DamageSource pDamageSource) {
      this.invulnerableTime = 20;
      this.hurtDuration = 10;
      this.hurtTime = this.hurtDuration;
      SoundEvent soundevent = this.getHurtSound(pDamageSource);
      if (soundevent != null) {
         this.playSound(soundevent, this.getSoundVolume(), (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F);
      }

      this.hurt(this.damageSources().generic(), 0.0F);
   }

   public boolean checkAndStartNavPivot(float targetYaw) {
      return false;
   }

   public boolean isNavPivoting() {
      return (Boolean)this.entityData.get(IS_NAV_PIVOTING);
   }

   public static enum KnockbackType {
      NONE,
      STANDARD,
      UPWARD,
      LATERAL,
      FORWARD;
   }

   public static enum RelativePosition {
      FRONT,
      FRONT_RIGHT,
      RIGHT,
      BACK_RIGHT,
      BACK,
      BACK_LEFT,
      LEFT,
      FRONT_LEFT;
   }

   public static enum TamedBehavior {
      AGGRESSIVE,
      PASSIVE,
      NEUTRAL;
   }

   public static enum TamedStance {
      FOLLOWING,
      SITTING,
      WANDERING;
   }

   public static class ThreatModifier {
      public float amount;
      public int durationTicks;

      public ThreatModifier(float amount, int durationTicks) {
         this.amount = amount;
         this.durationTicks = durationTicks;
      }
   }

   public static enum TrackingMode {
      NONE,
      ENTITY,
      POSITION;
   }

   public static enum TurnDirection {
      SHORTEST,
      RIGHT,
      LEFT;
   }

   public static enum WildBehavior {
      AGGRESSIVE,
      NEUTRAL;
   }
}
