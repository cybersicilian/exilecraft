package net.saksolm.monsterexpansion.entity.custom;

import net.neoforged.neoforge.fluids.FluidType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PlayerRideable;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.saksolm.monsterexpansion.data.PetOwnershipSavedData;
import net.saksolm.monsterexpansion.entity.ai.arborix.ArborixCallGoal;
import net.saksolm.monsterexpansion.entity.ai.arborix.ArborixFleeWhenHurtGoal;
import net.saksolm.monsterexpansion.entity.ai.arborix.ArborixFollowOwnerGoal;
import net.saksolm.monsterexpansion.entity.ai.arborix.ArborixLookAtGoal;
import net.saksolm.monsterexpansion.entity.ai.arborix.ArborixStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.arborix.ArborixTacticalWithdrawalGoal;
import net.saksolm.monsterexpansion.entity.ai.arborix.ArborixWanderGoal;
import net.saksolm.monsterexpansion.entity.ai.control.ArborixMoveControl;
import net.saksolm.monsterexpansion.entity.ai.control.ArborixPathNavigation;
import net.saksolm.monsterexpansion.entity.ai.control.PathfindingCore;
import net.saksolm.monsterexpansion.entity.animations.ArborixAnimationState;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;
import net.saksolm.monsterexpansion.entity.variant.ArborixVariant;
import net.saksolm.monsterexpansion.network.ArborixMovementInputPacket;
import net.saksolm.monsterexpansion.network.ArborixOneShotAnimationPacket;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ServerboundClimbPacket;
import net.saksolm.monsterexpansion.network.ServerboundClimbSyncPacket;
import net.saksolm.monsterexpansion.network.ServerboundDolphinLeapPacket;
import net.saksolm.monsterexpansion.network.ServerboundLeapPacket;
import net.saksolm.monsterexpansion.network.ServerboundLedgeCrestPacket;
import net.saksolm.monsterexpansion.network.ServerboundPivotPacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.BigDustParticleOptions;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;
import net.saksolm.monsterexpansion.screen.ArborixMenu;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import org.jetbrains.annotations.Nullable;

public class ArborixEntity extends TamableAnimal implements PlayerRideable, MenuProvider {
   private static final EntityDataAccessor<Boolean> IS_SADDLED = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<ItemStack> HEAD_COSMETIC_STACK = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.ITEM_STACK);
   private static final EntityDataAccessor<ItemStack> CHEST_COSMETIC_STACK = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.ITEM_STACK);
   private static final EntityDataAccessor<ItemStack> TAIL_COSMETIC_STACK = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.ITEM_STACK);
   public final SimpleContainer inventory = new SimpleContainer(4);
   protected static final EntityDataAccessor<Integer> DATA_ID_TYPE_VARIANT = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   public boolean isInventoryRender = false;
   private static final EntityDataAccessor<Integer> BEHAVIOR_STATE = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private boolean wasSitting = false;
   private boolean wasLooking = false;
   private static final EntityDataAccessor<Integer> MOUNT_STATE = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> HAS_MOMENTUM = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> AUTO_PILOT_MODE = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<BlockPos> AUTO_PILOT_TARGET = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BLOCK_POS);
   private static final EntityDataAccessor<Boolean> IS_PIVOTING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> PIVOT_DIRECTION = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Float> PIVOT_START_YAW = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> PIVOT_TARGET_YAW = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Integer> PIVOT_TICKS_REMAINING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> PIVOT_ANIMATION_TICKS_REMAINING = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final EntityDataAccessor<Float> DESIRED_YAW = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Integer> AERIAL_STATE = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> FALL_TIME_TICKS = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> JUMP_TICKS_REMAINING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> GLIDE_TRANSITION_TICKS = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> JUMP_IMPULSE_APPLIED = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> USING_JUMP_TO_GLIDE = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> IS_GLIDE_LANDING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> GLIDE_LAND_TICKS_REMAINING = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final EntityDataAccessor<Boolean> IS_CLIMBING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Float> CLIMB_WALL_YAW = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Integer> CLIMB_DIRECTION = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Float> CLIMB_INPUT_X = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> CLIMB_INPUT_Y = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Boolean> IS_START_CLIMBING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> START_CLIMB_TICKS_REMAINING = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final EntityDataAccessor<Boolean> IS_LEDGE_CRESTING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> LEDGE_CREST_TICKS_REMAINING = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final EntityDataAccessor<Boolean> IS_CLIMB_JUMPING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> CLIMB_JUMP_TICKS_REMAINING = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final EntityDataAccessor<Boolean> IS_SWIMMING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> IS_DOLPHIN_LEAPING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> IS_LEAPING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> LEAP_TICKS_REMAINING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> IS_INSTANT_STOPPING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> INSTANT_STOP_TICKS_REMAINING = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final EntityDataAccessor<Integer> INSTANT_STOP_SOURCE_STATE = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final EntityDataAccessor<Boolean> IS_INSTANT_STARTING = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> INSTANT_START_TICKS_REMAINING = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final EntityDataAccessor<Boolean> IS_LOOKING_AT = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Float> LOOK_AT_X = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> LOOK_AT_Y = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> LOOK_AT_Z = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private Entity currentLookTargetEntity = null;
   private static final EntityDataAccessor<Boolean> IS_STAGGERED = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> RIGHT_STAGGER = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.BOOLEAN);
   private static final int STOP_RUN_ANIM_DURATION = 30;
   private static final int STOP_RUN_SLIDE_DURATION = 12;
   private static final float STOP_RUN_INIT_SPEED = 0.4F;
   private static final int STOP_SPRINT_ANIM_DURATION = 42;
   private static final int STOP_SPRINT_SLIDE_DURATION = 20;
   private static final float STOP_SPRINT_INIT_SPEED = 0.9F;
   private float mountStateGradient = 0.0F;
   public Mob detectedThreat = null;
   private float climbGradientX = 0.0F;
   private float climbGradientY = 0.0F;
   private int swimExitGracePeriod = 0;
   private int diveCooldown = 0;
   private float lastMovementYaw = 0.0F;
   private static final float PIVOT_THRESHOLD_ANGLE = 110.0F;
   private static final float WALK_PIVOT_DURATION = 0.8333F;
   private static final float SPRINT_PIVOT_DURATION = 0.6F;
   private static final float WALK_PIVOT_ANIMATION_MULTIPLIER = 1.0F;
   private static final float SPRINT_PIVOT_ANIMATION_MULTIPLIER = 1.0F;
   public static final int AERIAL_STATE_GROUND = 0;
   public static final int AERIAL_STATE_JUMPING = 1;
   public static final int AERIAL_STATE_FALLING = 2;
   public static final int AERIAL_STATE_GLIDE_TRANSITION = 3;
   public static final int AERIAL_STATE_GLIDING = 4;
   public static final int AERIAL_STATE_SWIMMING = 5;
   private static final int JUMP_ANIMATION_TICKS = 30;
   private static final int JUMP_IMPULSE_TICK = 10;
   private static final int EARLY_LANDING_GRACE_TICKS = 3;
   private static final int JUMP_TO_GLIDE_MIN_TICK = 17;
   private static final int LEAP_TO_GLIDE_MIN_TICK = 9;
   private static final int GLIDE_TRANSITION_ANIMATION_TICKS = 30;
   private static final int GLIDE_PHYSICS_START_TICK = 10;
   private static final int FALL_AUTO_TRANSITION_TICKS = 20;
   private static final float JUMP_IMPULSE_STRENGTH = 2.0F;
   private static final float GLIDE_GRAVITY = 0.006F;
   private static final float GLIDE_SPEED_MULTIPLIER = 2.5F;
   private static final float GLIDE_TURN_SPEED = 3.0F;
   private static final int CLIMB_JUMP_ANIMATION_TICKS = 30;
   private static final int CLIMB_JUMP_IMPULSE_TICK = 10;
   private static final float CLIMB_JUMP_UP_IMPULSE = 1.5F;
   private static final float CLIMB_JUMP_BACKWARD_IMPULSE = 1.0F;
   private static final int CLIMB_JUMP_ROTATION_START_TICK = 10;
   private static final int CLIMB_JUMP_ROTATION_END_TICK = 20;
   private static final int GLIDE_LAND_ANIMATION_TICKS = 15;
   private static final float GLIDE_LAND_SLIDE_SPEED = 1.0F;
   private static final EntityDataAccessor<Integer> CALL_RIDE_TICKS = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Float> DISMOUNT_GAUGE = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   public static final float MAX_DISMOUNT_GAUGE = 50.0F;
   private static final float GAUGE_DECAY_RATE = 0.1F;
   private int dismountCooldownTimer = 0;
   public static final int CLIMB_DIRECTION_IDLE = 0;
   public static final int CLIMB_DIRECTION_UP = 1;
   public static final int CLIMB_DIRECTION_DOWN = 2;
   public static final int CLIMB_DIRECTION_LEFT = 3;
   public static final int CLIMB_DIRECTION_RIGHT = 4;
   private static final float CLIMB_UP_SPEED = 0.45F;
   private static final float CLIMB_DOWN_SPEED = 0.1F;
   private static final float CLIMB_STRAFE_SPEED = 0.1F;
   private static final float CLIMB_START_ANGLE_THRESHOLD = 15.0F;
   private static final float CLIMB_LOOK_AHEAD_DISTANCE = 0.5F;
   private static final int START_CLIMB_ANIMATION_TICKS = 15;
   private static final float START_CLIMB_LIFT_SPEED = 0.1F;
   private static final int LEDGE_CREST_ANIMATION_TICKS = 24;
   private static final float LEDGE_CREST_UP_IMPULSE = 0.39F;
   private static final float LEDGE_CREST_FORWARD_IMPULSE = 0.15F;
   private static final float CLIMB_EXIT_GROUND_DISTANCE = 2.0F;
   private static final int LEDGE_CREST_MIN_HEIGHT = 2;
   private static final int LEDGE_CREST_MAX_HEIGHT = 3;
   private static final float SWIM_SPEED = 3.0F;
   private static final float SWIM_DRAG = 0.95F;
   private static final float SWIM_SINK_SPEED = -0.005F;
   private static final float SWIM_TURN_SPEED = 8.0F;
   private static final float DOLPHIN_LEAP_MIN_SPEED = 0.1F;
   private static final float DOLPHIN_LEAP_IMPULSE = 0.7F;
   private static final float DOLPHIN_LEAP_FORWARD_BOOST = 1.3F;
   private static final float DOLPHIN_LEAP_GRAVITY = 0.05F;
   private static final float DOLPHIN_LEAP_AIR_DRAG = 0.98F;
   private static final int LEAP_ANIMATION_TICKS = 30;
   private static final int LEAP_IMPULSE_TICK = 5;
   private static final float LEAP_FORWARD_IMPULSE = 1.5F;
   private static final float LEAP_UP_IMPULSE = 0.5F;
   private static final float LEAP_MIN_HEIGHT = 3.0F;
   private static final float WATER_WALK_SPEED = 3.0F;
   private static final float WATER_SINK_SPEED = -0.05F;
   private boolean blockTravelRotation = false;
   private float instantStartInitialSpeed = 0.0F;
   private boolean ownerCalling = false;
   private float callRideMount2Gradient = 0.0F;
   private float postPivotWalkGradient = 1.0F;
   private boolean postPivotGradientRising = false;
   private int pivotTotalAnimTicks = 0;
   private static final double AUTO_PILOT_ARRIVAL_DISTANCE = 3.0;
   public static final double MAX_RAYCAST_DISTANCE = 200.0;
   private final ArborixAnimationState animationState;
   public final AnimationState idleAnimation = new AnimationState();
   public final AnimationState walkPivotLeftAnimation = new AnimationState();
   public final AnimationState walkPivotRightAnimation = new AnimationState();
   public final AnimationState runPivotLeftAnimation = new AnimationState();
   public final AnimationState runPivotRightAnimation = new AnimationState();
   public final AnimationState sprintPivotRightAnimation = new AnimationState();
   public final AnimationState sprintPivotLeftAnimation = new AnimationState();
   public final AnimationState jumpAnimation = new AnimationState();
   public final AnimationState fallAnimation = new AnimationState();
   public final AnimationState glideAnimation = new AnimationState();
   public final AnimationState fallToGlideAnimation = new AnimationState();
   public final AnimationState jumpToGlideAnimation = new AnimationState();
   public final AnimationState glideLandAnimation = new AnimationState();
   public final AnimationState climbIdleAnimation = new AnimationState();
   public final AnimationState climbForwardAnimation = new AnimationState();
   public final AnimationState climbBackwardAnimation = new AnimationState();
   public final AnimationState climbLeftAnimation = new AnimationState();
   public final AnimationState climbRightAnimation = new AnimationState();
   public final AnimationState ledgeCrestAnimation = new AnimationState();
   public final AnimationState climbJumpAnimation = new AnimationState();
   public final AnimationState swimIdleAnimation = new AnimationState();
   public final AnimationState dolphinLeapAnimation = new AnimationState();
   public final AnimationState startClimbAnimation = new AnimationState();
   public final AnimationState leapAnimation = new AnimationState();
   public final AnimationState callAnswerAnimation = new AnimationState();
   public final AnimationState callRideMount1Animation = new AnimationState();
   public final AnimationState callRideMount2Animation = new AnimationState();
   public final AnimationState instantStopSprintAnimation = new AnimationState();
   public final AnimationState instantStopRunAnimation = new AnimationState();
   public final AnimationState instantMaxSpeedAnimation = new AnimationState();
   public final AnimationState mountStateChangeAnimation = new AnimationState();
   public final AnimationState mountStateChange2Animation = new AnimationState();
   public final AnimationState instantStartAnimation = new AnimationState();
   public final AnimationState breatheAnimation = new AnimationState();
   public final AnimationState emote1Animation = new AnimationState();
   public final AnimationState emote2Animation = new AnimationState();
   public final AnimationState emote3Animation = new AnimationState();
   public final AnimationState emote4Animation = new AnimationState();
   public final AnimationState emote5Animation = new AnimationState();
   public final AnimationState emote6Animation = new AnimationState();
   public final AnimationState sitAnimation = new AnimationState();
   public final AnimationState standAnimation = new AnimationState();
   public final AnimationState startLookAnimation = new AnimationState();
   public final AnimationState stopLookAnimation = new AnimationState();
   public final AnimationState staggerLeftAnimation = new AnimationState();
   public final AnimationState staggerRightAnimation = new AnimationState();
   public final AnimationState eyeIdleAnimation = new AnimationState();
   private static final EntityDataAccessor<Integer> MOUNT_STATE_COOLDOWN = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> STOP_COOLDOWN = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   public final SmoothRotator[] upperBodyRotators = new SmoothRotator[4];
   public final SmoothRotator[] tailRotators = new SmoothRotator[7];
   public final SmoothRotator bodyRotator = new SmoothRotator(0.0F);
   public final SmoothRotator leftArmRotator = new SmoothRotator(0.0F);
   public final SmoothRotator rightArmRotator = new SmoothRotator(0.0F);
   public final SmoothRotator rightLegRotator = new SmoothRotator(0.0F);
   public final SmoothRotator leftLegRotator = new SmoothRotator(0.0F);
   public final SmoothRotator torsoRotator = new SmoothRotator(0.0F);
   public final SmoothRotator[] lookAtYawRotators = new SmoothRotator[4];
   public final SmoothRotator[] lookAtPitchRotators = new SmoothRotator[4];
   public final SmoothRotator[] lookAtRollRotators = new SmoothRotator[4];
   private int climbCooldown = 0;
   private static final EntityDataAccessor<Float> AUTO_PILOT_FORWARD = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> AUTO_PILOT_STRAFE = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> AUTO_PILOT_VERTICAL = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private float autoPilotTargetYaw = 0.0F;
   private List<BlockPos> customPath = null;
   private int pathIndex = 0;
   private boolean isCalculatingPath = false;
   private BlockPos lastPathTarget = null;
   private long lastPathRequestTime = 0L;
   private long pathCalculationStartTime = 0L;
   private Vec3 areaCheckStartPos = Vec3.ZERO;
   private int areaCheckTicks = 0;
   private static final int AREA_CHECK_INTERVAL = 200;
   private static final double AREA_CHECK_DIST_SQR = 25.0;
   private static final EntityDataAccessor<Integer> AUTO_PILOT_TARGET_ENTITY_ID = SynchedEntityData.defineId(
      ArborixEntity.class, EntityDataSerializers.INT
   );
   private static final double BATTLE_ORBIT_RADIUS = 20.0;
   private static final double ORBIT_TOLERANCE = 2.0;
   private static final float ORBIT_SPEED_MULTIPLIER = 0.8F;
   private boolean orbitClockwise = true;
   private int directionChangeCooldown = 0;
   private Vec3 lastSteeringTarget = Vec3.ZERO;
   private static final EntityDataAccessor<Float> AI_FORWARD = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> AI_STRAFE = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> AI_VERTICAL = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.FLOAT);
   private Vec3 lastPosition = Vec3.ZERO;
   private int stuckCheckTicks = 0;
   private int consecutiveStuckTicks = 0;
   private Vec3 stuckCheckPos = Vec3.ZERO;
   private float stuckCheckYaw = 0.0F;
   private int stuckTimer = 0;
   private int stuckAttemptCounter = 0;
   private static final int STUCK_TIMEOUT = 40;
   private static final double STUCK_THRESHOLD_SQ = 1.0;
   private int stuckRecoveryLevel = 0;
   private int rideCallPivotCooldown = 0;
   private Vec3 lastStuckCheckPosBattle = Vec3.ZERO;
   private float lastStuckCheckYawBattle = 0.0F;
   private int battleStuckStrikes = 0;
   private ArborixEntity.BattleState currentBattleState = ArborixEntity.BattleState.CHASING;
   private int orbitStuckTimer = 0;
   private int repositionCooldown = 0;
   private boolean autoPilotPaused = false;
   private int ticksSinceLastPlayerInput = 0;
   private static final int AUTO_PILOT_RESUME_DELAY = 20;
   private static final EntityDataAccessor<Integer> CURRENT_EMOTE_ID = SynchedEntityData.defineId(ArborixEntity.class, EntityDataSerializers.INT);
   private int emoteActiveTimer = 0;
   private int emoteCooldown = 0;
   private int lastClosestIndex = 0;
   private static final int PATH_LINE_STEPS_MAX = 4;
   private static final ColorParticleOptions GOLD_PATH_NODE_PARTICLE = new ColorParticleOptions(
      (ParticleType<ColorParticleOptions>)ModParticles.TRACKFLY_GOLD.get(), 1.0F, 1.0F, 1.0F, 0.15F, 0
   );
   private static final ColorParticleOptions GOLD_PATH_LINE_PARTICLE = new ColorParticleOptions(
      (ParticleType<ColorParticleOptions>)ModParticles.TRACKFLY_GOLD.get(), 1.0F, 1.0F, 1.0F, 0.15F, 0
   );
   private Vec3 lastTickPos = Vec3.ZERO;

   private void requestAsyncPath(BlockPos target) {
      long currentTime = System.currentTimeMillis();
      if (this.isCalculatingPath) {
         long calculationDuration = currentTime - this.pathCalculationStartTime;
         if (calculationDuration <= 5000L) {
            return;
         }

         this.isCalculatingPath = false;
      }

      if (currentTime - this.lastPathRequestTime >= 500L) {
         this.isCalculatingPath = true;
         this.lastPathRequestTime = currentTime;
         this.pathCalculationStartTime = currentTime;
         PathfindingCore.getInstance().requestPath(this.blockPosition(), target, result -> {
            if (this.level() instanceof ServerLevel sl) {
               sl.getServer().execute(() -> {
                  this.isCalculatingPath = false;
                  if (result.success && result.path != null && !result.path.isEmpty()) {
                     List<BlockPos> cleanPath = new ArrayList<>();
                     cleanPath.add(result.path.get(0));

                     for (int i = 1; i < result.path.size(); i++) {
                        BlockPos p = result.path.get(i);
                        BlockPos prev = cleanPath.get(cleanPath.size() - 1);
                        if (!p.equals(prev)) {
                           cleanPath.add(p);
                        }
                     }

                     this.customPath = cleanPath;
                     this.lastPathTarget = target;
                     this.lastClosestIndex = 0;
                     this.pathIndex = 0;
                  } else {
                     this.sendMessageToRider("§7" + this.getName().getString() + " can't find a way there.");
                  }
               });
            }
         });
      }
   }

   public ArborixEntity(EntityType<? extends TamableAnimal> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
      this.navigation = new ArborixPathNavigation(this, pLevel);
      this.moveControl = new ArborixMoveControl(this);
      this.lookControl = new LookControl(this) {
         public void tick() {
         }
      };
      this.animationState = new ArborixAnimationState();

      for (int i = 0; i < this.upperBodyRotators.length; i++) {
         this.upperBodyRotators[i] = new SmoothRotator(0.0F);
      }

      for (int i = 0; i < this.tailRotators.length; i++) {
         this.tailRotators[i] = new SmoothRotator(0.0F);
      }

      for (int i = 0; i < 4; i++) {
         this.lookAtYawRotators[i] = new SmoothRotator(0.0F);
         this.lookAtPitchRotators[i] = new SmoothRotator(0.0F);
         this.lookAtRollRotators[i] = new SmoothRotator(0.0F);
      }

      this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(2.0F);
      this.inventory.addListener(container -> {
         this.entityData.set(IS_SADDLED, !container.getItem(0).isEmpty());
         this.entityData.set(HEAD_COSMETIC_STACK, container.getItem(1));
         this.entityData.set(CHEST_COSMETIC_STACK, container.getItem(2));
         this.entityData.set(TAIL_COSMETIC_STACK, container.getItem(3));
      });
   }

   public static Builder createAttributes() {
      return Animal.createLivingAttributes()
         .add(Attributes.MAX_HEALTH, 100.0)
         .add(Attributes.MOVEMENT_SPEED, 0.3)
         .add(Attributes.ARMOR, 5.0)
         .add(Attributes.FOLLOW_RANGE, 100.0)
         .add(Attributes.ATTACK_DAMAGE, 5.0)
         .add(Attributes.ATTACK_KNOCKBACK, 5.0)
         .add(Attributes.FLYING_SPEED, 1.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.95);
   }

   public ArborixAnimationState getAnimationState() {
      return this.animationState;
   }

   protected void updateWalkAnimation(float pPartialTick) {
      float f;
      if (this.getPose() != Pose.STANDING
         || this.isPivoting() && this.getPivotAnimationTicksRemaining() > 10
         || this.isGlideLanding()
         || this.isLedgeCresting()
         || this.isClimbJumping()
         || this.isStartClimbing()
         || this.isLeaping()
         || this.isInstantStopping()
         || this.isStaggered()
         || this.getAerialState() != 0 && this.getAerialState() != 5) {
         f = 0.0F;
      } else {
         f = Math.min(pPartialTick * 4.0F, 1.0F);
      }

      this.walkAnimation.update(f, 0.4F);
   }

   protected void registerGoals() {
      super.registerGoals();
      this.goalSelector.addGoal(0, new ArborixStaggerGoal(this));
      this.goalSelector.addGoal(1, new ArborixCallGoal(this, 1.0));
      this.goalSelector.addGoal(4, new ArborixLookAtGoal(this));
      if (!this.isTame()) {
         this.goalSelector.addGoal(2, new ArborixFleeWhenHurtGoal(this));
      }

      if (!this.isTame() || this.getBehaviorState() == ArborixEntity.BehaviorState.WANDER) {
         this.goalSelector.addGoal(4, new ArborixWanderGoal(this, 0.6, 120));
      }

      if (this.getBehaviorState() == ArborixEntity.BehaviorState.FOLLOW) {
         this.goalSelector.addGoal(3, new ArborixFollowOwnerGoal(this, 2.0F, 1.0F, 40.0F));
      }

      if (this.getBehaviorState() != ArborixEntity.BehaviorState.SIT) {
         this.goalSelector.addGoal(2, new ArborixTacticalWithdrawalGoal(this, 1.0));
      }
   }

   public void refreshGoals() {
      if (!this.level().isClientSide) {
         // Goals other mods gave it (Exile Core's nest goal, #1788) are kept: registerGoals only rebuilds this mod's own.
         List<WrappedGoal> foreign = this.goalSelector.getAvailableGoals().stream().filter(ArborixEntity::foreignGoal).collect(Collectors.toList());
         List<Goal> goalsToRemove = this.goalSelector.getAvailableGoals().stream().<Goal>map(WrappedGoal::getGoal).collect(Collectors.toList());
         goalsToRemove.forEach(this.goalSelector::removeGoal);
         List<Goal> targetersToRemove = this.targetSelector.getAvailableGoals().stream().<Goal>map(WrappedGoal::getGoal).collect(Collectors.toList());
         targetersToRemove.forEach(this.targetSelector::removeGoal);
         this.registerGoals();
         foreign.forEach(wrapped -> this.goalSelector.addGoal(wrapped.getPriority(), wrapped.getGoal()));
      }
   }

   private static boolean foreignGoal(WrappedGoal wrapped) {
      String name = wrapped.getGoal().getClass().getName();
      return !name.startsWith("net.minecraft.") && !name.startsWith("net.saksolm.monsterexpansion.");
   }

   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(MOUNT_STATE, 0);
      builder.define(HAS_MOMENTUM, false);
      builder.define(AUTO_PILOT_MODE, 0);
      builder.define(AUTO_PILOT_TARGET, BlockPos.ZERO);
      builder.define(IS_PIVOTING, false);
      builder.define(PIVOT_DIRECTION, false);
      builder.define(PIVOT_START_YAW, 0.0F);
      builder.define(PIVOT_TARGET_YAW, 0.0F);
      builder.define(PIVOT_TICKS_REMAINING, 0);
      builder.define(PIVOT_ANIMATION_TICKS_REMAINING, 0);
      builder.define(DESIRED_YAW, 0.0F);
      builder.define(AERIAL_STATE, 0);
      builder.define(FALL_TIME_TICKS, 0);
      builder.define(JUMP_TICKS_REMAINING, 0);
      builder.define(GLIDE_TRANSITION_TICKS, 0);
      builder.define(JUMP_IMPULSE_APPLIED, false);
      builder.define(USING_JUMP_TO_GLIDE, false);
      builder.define(IS_GLIDE_LANDING, false);
      builder.define(GLIDE_LAND_TICKS_REMAINING, 0);
      builder.define(IS_CLIMBING, false);
      builder.define(CLIMB_WALL_YAW, 0.0F);
      builder.define(CLIMB_DIRECTION, 0);
      builder.define(CLIMB_INPUT_X, 0.0F);
      builder.define(CLIMB_INPUT_Y, 0.0F);
      builder.define(IS_START_CLIMBING, false);
      builder.define(START_CLIMB_TICKS_REMAINING, 0);
      builder.define(IS_LEDGE_CRESTING, false);
      builder.define(LEDGE_CREST_TICKS_REMAINING, 0);
      builder.define(IS_CLIMB_JUMPING, false);
      builder.define(CLIMB_JUMP_TICKS_REMAINING, 0);
      builder.define(IS_SWIMMING, false);
      builder.define(IS_DOLPHIN_LEAPING, false);
      builder.define(IS_LEAPING, false);
      builder.define(LEAP_TICKS_REMAINING, 0);
      builder.define(AUTO_PILOT_FORWARD, 0.0F);
      builder.define(AUTO_PILOT_STRAFE, 0.0F);
      builder.define(AUTO_PILOT_VERTICAL, 0.0F);
      builder.define(AUTO_PILOT_TARGET_ENTITY_ID, -1);
      builder.define(CALL_RIDE_TICKS, 0);
      builder.define(AI_FORWARD, 0.0F);
      builder.define(AI_STRAFE, 0.0F);
      builder.define(AI_VERTICAL, 0.0F);
      builder.define(IS_INSTANT_STOPPING, false);
      builder.define(INSTANT_STOP_TICKS_REMAINING, 0);
      builder.define(INSTANT_STOP_SOURCE_STATE, 0);
      builder.define(IS_INSTANT_STARTING, false);
      builder.define(INSTANT_START_TICKS_REMAINING, 0);
      builder.define(MOUNT_STATE_COOLDOWN, 0);
      builder.define(STOP_COOLDOWN, 0);
      builder.define(IS_LOOKING_AT, false);
      builder.define(LOOK_AT_X, 0.0F);
      builder.define(LOOK_AT_Y, 0.0F);
      builder.define(LOOK_AT_Z, 0.0F);
      builder.define(CURRENT_EMOTE_ID, 0);
      builder.define(BEHAVIOR_STATE, 0);
      builder.define(DISMOUNT_GAUGE, 0.0F);
      builder.define(IS_STAGGERED, false);
      builder.define(RIGHT_STAGGER, false);
      builder.define(IS_SADDLED, false);
      builder.define(HEAD_COSMETIC_STACK, ItemStack.EMPTY);
      builder.define(CHEST_COSMETIC_STACK, ItemStack.EMPTY);
      builder.define(TAIL_COSMETIC_STACK, ItemStack.EMPTY);
      builder.define(DATA_ID_TYPE_VARIANT, 0);
   }

   protected void customServerAiStep() {
      if (!this.isPivoting()) {
         super.customServerAiStep();
      }
   }

   @Override
   public boolean isFood(ItemStack stack) {
      return stack.is(Items.WHEAT);
   }

   @Override
   public boolean canDrownInFluidType(FluidType type) {
      return false;
   }

   public void tick() {
      super.tick();
      if (this.isAlive()) {
         if (!this.level().isClientSide && this.isTame() && this.tickCount % 20 == 0 && this.getOwner() instanceof ServerPlayer playerOwner) {
            CompoundTag playerData = playerOwner.getPersistentData();
            playerData.putString("ArborixLastDim", this.level().dimension().location().toString());
            playerData.putLong("ArborixLastPos", this.blockPosition().asLong());
         }

         if (!this.level().isClientSide && this.getY() < (double)(this.level().getMinBuildHeight() - 64)) {
            this.teleportToOwner();
         }

         if (this.climbCooldown > 0) {
            this.climbCooldown--;
         }

         if (this.rideCallPivotCooldown > 0) {
            this.rideCallPivotCooldown--;
         }

         if (!this.level().isClientSide && this.getMountStateCooldown() > 0) {
            this.setMountStateCooldown(this.getMountStateCooldown() - 1);
         }

         if (this.isDolphinLeaping()) {
            Vec3 velocity = this.getDeltaMovement();
            boolean movingDown = velocity.y < -0.1;
            if (this.isInWater() && movingDown) {
               this.endDolphinLeap(true);
               if (!this.isSwim()) {
                  this.setSwim(true);
                  this.setAerialState(5);
                  this.refreshDimensions();
               }
            } else if (this.onGround() && !this.isInWater()) {
               this.endDolphinLeap(false);
               this.setSwim(false);
               this.setAerialState(0);
               this.refreshDimensions();
            }
         }

         if (this.isDolphinLeaping()) {
            if (!this.isSwim()) {
               this.setSwim(true);
               this.setAerialState(5);
               this.refreshDimensions();
            }
         } else {
            if (!this.isSwim() && this.isInWater()) {
               BlockPos currentPos = this.blockPosition();
               int waterDepth = 0;
               BlockPos surfacePos = currentPos;

               while (!this.level().getFluidState(surfacePos).isEmpty() && surfacePos.getY() < this.level().getMaxBuildHeight()) {
                  surfacePos = surfacePos.above();
               }

               for (BlockPos checkPos = surfacePos.below(); checkPos.getY() >= this.level().getMinBuildHeight(); checkPos = checkPos.below()) {
                  if (this.level().getFluidState(checkPos).isEmpty()) {
                     if (!this.level().getBlockState(checkPos).isAir()) {
                     }
                     break;
                  }

                  waterDepth++;
               }

               if (waterDepth > 1) {
                  this.setSwim(true);
                  this.setAerialState(5);
                  this.refreshDimensions();
               }
            }

            if (this.isSwim()) {
               boolean onGroundNotInWater = this.onGround() && !this.isInWater();
               boolean isShallowWater = false;
               if (this.isInWater()) {
                  BlockPos currentPos = this.blockPosition();
                  int waterDepth = 0;
                  BlockPos surfacePos = currentPos;

                  while (!this.level().getFluidState(surfacePos).isEmpty() && surfacePos.getY() < this.level().getMaxBuildHeight()) {
                     surfacePos = surfacePos.above();
                  }

                  for (BlockPos checkPos = surfacePos.below(); checkPos.getY() >= this.level().getMinBuildHeight(); checkPos = checkPos.below()) {
                     if (this.level().getFluidState(checkPos).isEmpty()) {
                        if (!this.level().getBlockState(checkPos).isAir()) {
                        }
                        break;
                     }

                     waterDepth++;
                  }

                  isShallowWater = waterDepth == 1;
               }

               if (onGroundNotInWater || isShallowWater) {
                  this.setSwim(false);
                  this.setAerialState(0);
                  this.refreshDimensions();
               }
            }
         }

         if (this.isGlideLanding()) {
            this.tickGlideLandBothSides();
         }

         if (this.isInstantStopping() || this.isInstantStarting()) {
            this.tickInstantActionsBothSides();
         }

         if (this.isPivoting() || this.getPivotAnimationTicksRemaining() > 0) {
            this.tickPivotBothSides();
         }

         if (this.isPivoting()) {
            float duration = this.getPivotDuration();
            int totalTicks = (int)(duration * 20.0F);
            int ticksRemaining = this.getPivotTicksRemaining();
            int ticksPassed = totalTicks - ticksRemaining;
            float progress = (float)ticksPassed / (float)totalTicks;
            float startYaw = this.normalizeAngle(this.getPivotStartYaw());
            float targetYaw = this.normalizeAngle(this.getPivotTargetYaw());
            float currentPivotYaw = Mth.rotLerp(progress, startYaw, targetYaw);
            this.setYRot(currentPivotYaw);
            this.yBodyRot = currentPivotYaw;
            this.yHeadRot = currentPivotYaw;
         }

         if (!this.level().isClientSide()) {
            if (this.getDismountGauge() > 0.0F) {
               this.setDismountGauge(this.getDismountGauge() - 0.1F);
            }

            if (this.getStopCooldown() > 0) {
               this.setStopCooldown(this.getStopCooldown() - 1);
            }

            if (this.dismountCooldownTimer > 0) {
               this.dismountCooldownTimer--;
            }

            this.tickAutoPilot();
            this.tickLookAtLogic();
            this.tickEmoteLogic();
            this.tickThreatDetection();
            if (!this.isClimbing() && !this.isStartClimbing() && !this.isLedgeCresting() && !this.isClimbJumping() && !this.isLeaping() && !this.isSwim()) {
               this.tickAerialState();
            }

            if (this.isStartClimbing()) {
               this.tickStartClimb();
            }

            if (this.isLedgeCresting()) {
               this.tickLedgeCrest();
            }

            if (this.isClimbJumping()) {
               this.tickClimbJump();
            }

            if (this.isLeaping()) {
               this.tickLeap();
            }
         } else {
            if (this.getAerialState() == 0 && this.onGround() && this.isJumpImpulseApplied()) {
               this.setJumpImpulseApplied(false);
            }

            if (this.getAerialState() == 1 && !this.isLeaping() && !this.isClimbJumping()) {
               this.tickJumpState();
            }

            if (this.isStartClimbing()) {
               this.tickStartClimb();
            }

            if (this.isLedgeCresting()) {
               this.tickLedgeCrest();
            }

            if (this.isClimbJumping()) {
               this.tickClimbJump();
            }

            if (this.isLeaping()) {
               this.tickLeap();
            }
         }

         if (this.isClimbing() || this.isStartClimbing()) {
            float faceWallYaw = this.getClimbWallYaw();
            this.setYRot(faceWallYaw);
            this.yBodyRot = faceWallYaw;
            this.yHeadRot = faceWallYaw;
         }

         if (this.isLedgeCresting()) {
            float faceWallYaw = this.getClimbWallYaw();
            this.setYRot(faceWallYaw);
            this.yBodyRot = faceWallYaw;
            this.yHeadRot = faceWallYaw;
         }

         if (!this.level().isClientSide() && this.getCallRideTicks() > 0) {
            this.setCallRideTicks(this.getCallRideTicks() - 1);
         }

         if (this.level().isClientSide()) {
            float target = (float)this.getMountState();
            float delta = 0.1F;
            if (this.isInstantStarting()) {
               delta = 0.3F;
            }

            this.mountStateGradient = Mth.lerp(delta, this.mountStateGradient, target);
            float targetCallRide2 = this.getCallRideTicks() > 0 && this.getMountState() == 2 ? 1.0F : 0.0F;
            this.callRideMount2Gradient = Mth.lerp(0.1F, this.callRideMount2Gradient, targetCallRide2);
            float targetClimbX = this.getClimbInputX();
            float targetClimbY = this.getClimbInputY();
            this.climbGradientX = Mth.lerp(0.3F, this.climbGradientX, targetClimbX);
            this.climbGradientY = Mth.lerp(0.3F, this.climbGradientY, targetClimbY);
            if (this.postPivotGradientRising) {
               this.postPivotWalkGradient = Mth.lerp(0.2F, this.postPivotWalkGradient, 1.0F);
            } else if (!this.isPivoting() && this.pivotTotalAnimTicks == 0) {
               this.postPivotWalkGradient = 1.0F;
            }

            this.setupAnimationStates();
         }
      }
   }

   private void tickThreatDetection() {
      if (!this.level().isClientSide && this.getOwner() != null) {
         if (this.tickCount % 100 == 0) {
            if (this.detectedThreat != null && !this.detectedThreat.isAlive()) {
               this.detectedThreat = null;
            }

            AABB area = this.getOwner().getBoundingBox().inflate(30.0);

            for (Mob target : this.level().getEntitiesOfClass(Mob.class, area)) {
               if (target != this && target.getTarget() == this.getOwner()) {
                  if (this.detectedThreat == null) {
                     this.detectedThreat = target;
                     this.sendMessageToRider("§c" + this.getName().getString() + " growls, eyeing " + target.getName().getString() + ".");
                  } else if (!(this.detectedThreat instanceof AbstractLargeMonster) || target instanceof AbstractLargeMonster) {
                     if (!(this.detectedThreat instanceof AbstractLargeMonster) && target instanceof AbstractLargeMonster) {
                        this.detectedThreat = target;
                        this.sendMessageToRider("§c" + this.getName().getString() + " growls, eyeing " + target.getName().getString() + ".");
                     } else {
                        double currentThreatDist = this.distanceToSqr(this.detectedThreat);
                        double newThreatDist = this.distanceToSqr(target);
                        if (newThreatDist < currentThreatDist) {
                           this.detectedThreat = target;
                           this.sendMessageToRider("§c" + this.getName().getString() + " growls, eyeing " + target.getName().getString() + ".");
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public boolean isEmotePlaying() {
      return (Integer)this.entityData.get(CURRENT_EMOTE_ID) != 0;
   }

   public ArborixEntity.EmoteType getCurrentEmote() {
      return ArborixEntity.EmoteType.byId((Integer)this.entityData.get(CURRENT_EMOTE_ID));
   }

   private void tickEmoteLogic() {
      boolean isMoving = this.getDeltaMovement().horizontalDistanceSqr() > 0.02;
      boolean invalidState = this.getMountState() > 0
         || this.getAerialState() != 0
         || this.isClimbing()
         || this.isSwim()
         || this.isInstantStopping()
         || this.isInstantStarting()
         || this.isLedgeCresting()
         || this.isClimbJumping()
         || this.isLeaping()
         || this.isStartClimbing()
         || this.getMountStateCooldown() > 0;
      if (invalidState || isMoving) {
         this.stopEmote();
      } else if (this.isEmotePlaying()) {
         this.emoteActiveTimer--;
         if (this.emoteActiveTimer <= 0) {
            this.stopEmote();
         }
      } else if (this.emoteCooldown > 0) {
         this.emoteCooldown--;
      } else {
         if (this.random.nextInt(50) == 0) {
            int emoteRoll = this.random.nextInt(6);
            if (emoteRoll == 0 && !this.isLookingAt() && this.getBehaviorState() != ArborixEntity.BehaviorState.SIT) {
               this.startEmote(ArborixEntity.EmoteType.LOOK_AROUND);
            } else if (emoteRoll == 1 && !this.isLookingAt() && this.getBehaviorState() != ArborixEntity.BehaviorState.SIT) {
               this.startEmote(ArborixEntity.EmoteType.INSPECT_GROUND);
            } else if (emoteRoll == 2 && !this.isLookingAt() && this.getBehaviorState() != ArborixEntity.BehaviorState.SIT) {
               this.startEmote(ArborixEntity.EmoteType.SCRATCH);
            } else if (emoteRoll == 3 && this.getBehaviorState() != ArborixEntity.BehaviorState.SIT) {
               this.startEmote(ArborixEntity.EmoteType.PONDER);
            } else if (emoteRoll == 4 && this.getBehaviorState() == ArborixEntity.BehaviorState.SIT) {
               this.startEmote(ArborixEntity.EmoteType.SIT_PONDER);
            } else if (emoteRoll == 5) {
               this.startEmote(ArborixEntity.EmoteType.YAWN);
            }
         }
      }
   }

   private void startEmote(ArborixEntity.EmoteType emote) {
      this.entityData.set(CURRENT_EMOTE_ID, emote.id);
      this.emoteActiveTimer = emote.duration;
   }

   private void stopEmote() {
      if (this.isEmotePlaying()) {
         this.entityData.set(CURRENT_EMOTE_ID, 0);
         this.emoteActiveTimer = 0;
         this.emoteCooldown = 40 + this.random.nextInt(60);
      }
   }

   private void tickLookAtLogic() {
      if (!this.level().isClientSide) {
         if (this.currentLookTargetEntity != null) {
            if (!this.currentLookTargetEntity.isAlive()) {
               this.stopLooking();
            } else {
               this.setLookAtCoordinates(this.currentLookTargetEntity.getEyePosition());
            }
         }
      }
   }

   public void setLookAt(Entity target) {
      if (target == null) {
         this.stopLooking();
      } else {
         this.currentLookTargetEntity = target;
         this.entityData.set(IS_LOOKING_AT, true);
         this.setLookAtCoordinates(target.getEyePosition());
      }
   }

   public void setLookAt(Vec3 position) {
      this.currentLookTargetEntity = null;
      this.entityData.set(IS_LOOKING_AT, true);
      this.setLookAtCoordinates(position);
   }

   private void setLookAtCoordinates(Vec3 pos) {
      this.entityData.set(LOOK_AT_X, (float)pos.x);
      this.entityData.set(LOOK_AT_Y, (float)pos.y);
      this.entityData.set(LOOK_AT_Z, (float)pos.z);
   }

   public void stopLooking() {
      this.currentLookTargetEntity = null;
      this.entityData.set(IS_LOOKING_AT, false);
   }

   public boolean isLookingAt() {
      return (Boolean)this.entityData.get(IS_LOOKING_AT);
   }

   public Vec3 getLookAtPos() {
      return new Vec3(
         (double)((Float)this.entityData.get(LOOK_AT_X)).floatValue(),
         (double)((Float)this.entityData.get(LOOK_AT_Y)).floatValue(),
         (double)((Float)this.entityData.get(LOOK_AT_Z)).floatValue()
      );
   }

   private void tickAutoPilot() {
      int mode = this.getAutoPilotMode();
      if (mode == 0) {
         this.applyInputs(0.0F, 0.0F);
      } else {
         if (mode == 1 || mode == 2) {
            this.tickLocationAutoPilot();
         } else if (mode == 3) {
            this.tickBattleAutoPilot();
         }
      }
   }

   private void tickLocationAutoPilot() {
      if (!this.isAutoPilotActive()) {
         this.applyInputs(0.0F, 0.0F);
      } else {
         BlockPos finalTarget = this.getAutoPilotTarget();
         boolean inWater = this.isInWater();
         int autoPilotMode = this.getAutoPilotMode();
         if (autoPilotMode == 1 || autoPilotMode == 2) {
            this.debugPathVisuals();
         }

         if (!this.checkArrival(finalTarget, inWater)) {
            this.stuckCheckTicks++;
            if (this.stuckCheckTicks >= 20) {
               this.stuckCheckTicks = 0;
               double movementSq = this.position().distanceToSqr(this.lastPosition);
               if (movementSq < 0.01 && this.customPath != null) {
                  this.consecutiveStuckTicks++;
                  if (this.consecutiveStuckTicks >= 3) {
                     if (this.consecutiveStuckTicks >= 5) {
                        this.customPath = null;
                        this.lastClosestIndex = 0;
                        this.consecutiveStuckTicks = 0;
                     } else if (this.onGround()) {
                        this.getJumpControl().jump();
                     }
                  }
               } else {
                  this.consecutiveStuckTicks = 0;
               }

               this.lastPosition = this.position();
            }

            this.checkStuckAndRecover(inWater);
            this.updatePathingState(finalTarget);
            boolean use3D = inWater || this.isClimbing();
            Vec3 steeringTarget = this.calculateSteeringTarget(finalTarget, use3D);
            if (steeringTarget != null && !Double.isNaN(steeringTarget.x)) {
               if (this.isClimbing()) {
                  this.tickClimbMovement(steeringTarget);
               } else if (inWater) {
                  this.tickSwimMovement(steeringTarget);
               } else {
                  this.tickGroundMovement(steeringTarget);
               }
            } else {
               if (this.tickCount % 40 == 0 && this.customPath == null && !this.isCalculatingPath) {
                  long timeSinceLastRequest = System.currentTimeMillis() - this.lastPathRequestTime;
                  if (timeSinceLastRequest > 3000L) {
                     this.requestAsyncPath(finalTarget);
                  }
               }

               this.resetAiInputs();
               this.applyInputs(0.0F, 0.0F);
            }
         }
      }
   }

   private void tickBattleAutoPilot() {
      Entity target = this.getBattleTargetEntity();
      if (target == null || !target.isAlive()) {
         this.cancelAutoPilot();
      } else if (this.currentBattleState != ArborixEntity.BattleState.REPOSITIONING) {
         double dist = (double)this.distanceTo(target);
         if (dist > 28.0) {
            this.currentBattleState = ArborixEntity.BattleState.CHASING;
         } else if (dist < 18.0) {
            this.currentBattleState = ArborixEntity.BattleState.ORBITING;
         }

         if (this.currentBattleState == ArborixEntity.BattleState.CHASING) {
            this.tickGroundMovement(target.position());
            this.checkBattleStuck(target);
         } else {
            Vec3 bestPos = this.scanForOrbitPos(target, 20.0, this.orbitClockwise);
            if (bestPos != null) {
               Vec3 adjustedPos = this.applyWallRepulsion(bestPos);
               this.tickGroundMovement(adjustedPos);
               this.orbitStuckTimer = 0;
            } else {
               BlockPos detourTarget = this.getGeometricalOrbitPoint(target, 20.0, this.orbitClockwise, 60.0);
               if (detourTarget != null) {
                  this.setAutoPilotTarget(detourTarget);
                  this.requestAsyncPath(detourTarget);
                  this.currentBattleState = ArborixEntity.BattleState.REPOSITIONING;
                  this.repositionCooldown = 40;
               } else {
                  this.orbitClockwise = !this.orbitClockwise;
                  this.orbitStuckTimer = 0;
               }
            }
         }
      } else {
         this.tickLocationAutoPilot();
         if (this.customPath == null || this.pathIndex >= this.customPath.size() - 1 || this.repositionCooldown-- <= 0) {
            this.currentBattleState = ArborixEntity.BattleState.ORBITING;
            this.repositionCooldown = 0;
            this.orbitStuckTimer = 0;
         }
      }
   }

   private Vec3 scanForOrbitPos(Entity target, double idealRadius, boolean clockwise) {
      double currentAngle = Math.atan2(this.getZ() - target.getZ(), this.getX() - target.getX());
      double angleStep = Math.toRadians(15.0);
      double direction = clockwise ? 1.0 : -1.0;
      Vec3 bestPoint = null;
      double bestScore = Double.NEGATIVE_INFINITY;

      for (int i = 1; i <= 5; i++) {
         double checkAngle = currentAngle + angleStep * (double)i * direction;
         double[] testRadii = new double[]{idealRadius, idealRadius + 2.0, idealRadius - 2.0, idealRadius + 4.0};

         for (double r : testRadii) {
            double destX = target.getX() + Math.cos(checkAngle) * r;
            double destZ = target.getZ() + Math.sin(checkAngle) * r;
            BlockPos validFloor = this.findSolidGround(destX, destZ);
            if (validFloor != null) {
               Vec3 candidatePos = new Vec3(destX, (double)(validFloor.getY() + 1), destZ);
               if (this.isCorridorClear(this.position(), candidatePos)) {
                  double score = 0.0;
                  double radiusDiff = Math.abs(r - idealRadius);
                  score -= radiusDiff * 2.0;
                  score -= (double)i * 1.0;
                  if (Math.abs((double)validFloor.getY() - this.getY()) < 1.0) {
                     score += 5.0;
                  }

                  if (score > bestScore) {
                     bestScore = score;
                     bestPoint = candidatePos;
                  }
               }
            }
         }

         if (bestPoint != null && bestScore > -5.0) {
            break;
         }
      }

      return bestPoint;
   }

   private Vec3 applyWallRepulsion(Vec3 targetPos) {
      Vec3 forward = targetPos.subtract(this.position()).normalize();
      Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
      double avoidanceForce = 0.0;
      if (!this.isCorridorClear(this.position(), this.position().add(right.scale(-1.5)))) {
         avoidanceForce++;
      }

      if (!this.isCorridorClear(this.position(), this.position().add(right.scale(1.5)))) {
         avoidanceForce--;
      }

      return avoidanceForce != 0.0 ? targetPos.add(right.scale(avoidanceForce)) : targetPos;
   }

   private boolean isCorridorClear(Vec3 start, Vec3 end) {
      double dist = start.distanceTo(end);
      int steps = (int)Math.max(2.0, Math.ceil(dist * 2.0));
      Vec3 stepVec = end.subtract(start).scale(1.0 / (double)steps);
      float maxStepUp = this.maxUpStep();
      float height = this.getBbHeight();
      float width = this.getBbWidth() * 0.8F;
      float halfWidth = width / 2.0F;
      Vec3 currentPos = start;

      for (int i = 0; i <= steps; i++) {
         double boxBottom = currentPos.y + Math.min((double)maxStepUp + 0.1, (double)height * 0.5);
         AABB checkBox = new AABB(
            currentPos.x - (double)halfWidth,
            boxBottom,
            currentPos.z - (double)halfWidth,
            currentPos.x + (double)halfWidth,
            currentPos.y + (double)height,
            currentPos.z + (double)halfWidth
         );
         if (!this.level().noCollision(this, checkBox)) {
            return false;
         }

         currentPos = currentPos.add(stepVec);
      }

      return true;
   }

   private void checkBattleStuck(Entity target) {
      if (this.tickCount % 10 == 0) {
         double distSq = this.position().distanceToSqr(this.lastStuckCheckPosBattle);
         float yawChange = Math.abs(Mth.wrapDegrees(this.getYRot() - this.lastStuckCheckYawBattle));
         double minExpectedMoveSq = 0.25;
         boolean isPhysicallyStuck = distSq < minExpectedMoveSq;
         boolean isCirclingCorner = isPhysicallyStuck && yawChange > 45.0F;
         if (isPhysicallyStuck || isCirclingCorner) {
            this.battleStuckStrikes++;
         } else if (distSq > 2.0) {
            this.battleStuckStrikes = 0;
         } else if (this.battleStuckStrikes > 0) {
            this.battleStuckStrikes--;
         }

         this.lastStuckCheckPosBattle = this.position();
         this.lastStuckCheckYawBattle = this.getYRot();
         if (this.battleStuckStrikes >= 3) {
            BlockPos escapePos = this.getGeometricalOrbitPoint(target, 20.0, this.orbitClockwise, 90.0);
            if (escapePos != null) {
               this.setAutoPilotTarget(escapePos);
               this.requestAsyncPath(escapePos);
            } else {
               this.orbitClockwise = !this.orbitClockwise;
               BlockPos reverseEscape = this.getGeometricalOrbitPoint(target, 20.0, this.orbitClockwise, 45.0);
               if (reverseEscape != null) {
                  this.setAutoPilotTarget(reverseEscape);
                  this.requestAsyncPath(reverseEscape);
               }
            }

            this.currentBattleState = ArborixEntity.BattleState.REPOSITIONING;
            this.repositionCooldown = 60;
            this.orbitStuckTimer = 0;
            this.battleStuckStrikes = 0;
         }
      }
   }

   private BlockPos getGeometricalOrbitPoint(Entity target, double radius, boolean clockwise, double angleAheadDegrees) {
      double currentAngle = Math.atan2(this.getZ() - target.getZ(), this.getX() - target.getX());
      double direction = clockwise ? 1.0 : -1.0;
      double targetAngle = currentAngle + Math.toRadians(angleAheadDegrees) * direction;
      double destX = target.getX() + Math.cos(targetAngle) * radius;
      double destZ = target.getZ() + Math.sin(targetAngle) * radius;
      return this.findSolidGround(destX, destZ);
   }

   private BlockPos findSolidGround(double x, double z) {
      BlockPos surfacePos = this.level().getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos((int)x, 0, (int)z));
      int heightBlocks = (int)Math.ceil((double)this.getBbHeight());

      for (int y = surfacePos.getY() + 2; y >= surfacePos.getY() - 2; y--) {
         BlockPos pos = new BlockPos((int)x, y, (int)z);
         if (!this.level().getBlockState(pos.below()).getCollisionShape(this.level(), pos.below()).isEmpty()) {
            boolean isClear = true;

            for (int h = 0; h < heightBlocks; h++) {
               if (!this.level().getBlockState(pos.above(h)).getCollisionShape(this.level(), pos.above(h)).isEmpty()) {
                  isClear = false;
                  break;
               }
            }

            if (isClear) {
               return pos;
            }
         }
      }

      return surfacePos;
   }

   private void checkStuckAndRecover(boolean inWater) {
      if (this.tickCount % 5 == 0) {
         double distSq = this.position().distanceToSqr(this.stuckCheckPos);
         float yawChange = Math.abs(this.normalizeAngle(this.getYRot() - this.stuckCheckYaw));
         boolean posStuck = distSq < 1.0;
         boolean isCircling = posStuck && yawChange > 10.0F;
         if (!posStuck && !isCircling) {
            this.stuckTimer = 0;
            this.stuckAttemptCounter = 0;
            this.stuckRecoveryLevel = 0;
            this.stuckCheckPos = this.position();
            this.stuckCheckYaw = this.getYRot();
         } else {
            this.stuckTimer += 5;
         }

         if (this.stuckTimer > 10 && this.stuckTimer <= 40) {
            if (this.stuckRecoveryLevel != 1) {
               this.stuckRecoveryLevel = 1;
            }
         } else if (this.stuckTimer > 40 && this.stuckTimer <= 80) {
            if (this.stuckRecoveryLevel != 2) {
               this.stuckRecoveryLevel = 2;
            }
         } else if (this.stuckTimer > 80) {
            if (this.stuckRecoveryLevel != 3) {
               this.stuckRecoveryLevel = 3;
            }

            if (this.stuckTimer % 20 == 0) {
               if (inWater) {
                  Vec3 currentMotion = this.getDeltaMovement();
                  this.setDeltaMovement(currentMotion.x, 1.0, currentMotion.z);
               } else {
                  this.handleGlideInput();
               }
            }

            if (this.stuckTimer > 120) {
               this.customPath = null;
               this.lastClosestIndex = 0;
               this.stuckTimer = 0;
               this.stuckRecoveryLevel = 0;
            }
         }

         if (this.stuckTimer == 0) {
            this.stuckCheckPos = this.position();
            this.stuckCheckYaw = this.getYRot();
         }
      }
   }

   private boolean checkArrival(BlockPos target, boolean inWater) {
      if (this.hasArrivedAtTarget()) {
         double distSq3D = this.distanceToSqr((double)target.getX() + 0.5, (double)target.getY() + 0.5, (double)target.getZ() + 0.5);
         double stopDist = inWater ? 4.0 : 9.0;
         if (distSq3D < stopDist) {
            this.stopMovement();
            this.cancelAutoPilot();
            this.customPath = null;
            this.sendMessageToRider("§a" + this.getName().getString() + " arrives and settles down.");
            return true;
         }
      }

      return false;
   }

   private void updatePathingState(BlockPos target) {
      long currentTime = System.currentTimeMillis();
      boolean needsPath = this.customPath == null || this.customPath.isEmpty();
      boolean targetChanged = this.lastPathTarget == null || !this.lastPathTarget.equals(target);
      boolean shouldRepath = false;
      this.areaCheckTicks++;
      boolean stuckInLoop = false;
      if (this.areaCheckTicks >= 200) {
         if (!this.autoPilotPaused) {
            double distSq = this.position().distanceToSqr(this.areaCheckStartPos);
            if (distSq < 25.0) {
               stuckInLoop = true;
            }
         }

         this.areaCheckStartPos = this.position();
         this.areaCheckTicks = 0;
      }

      if (!needsPath && !targetChanged && !stuckInLoop) {
         long rePathInterval = (long)(5000 + this.random.nextInt(3000));
         boolean timerExpired = currentTime - this.lastPathRequestTime > rePathInterval;
         if (timerExpired) {
            if (this.isFollowingPathClosely() && !this.isSwim()) {
               this.lastPathRequestTime = currentTime;
            } else {
               shouldRepath = true;
            }
         }
      } else {
         shouldRepath = true;
      }

      if (shouldRepath && !this.isCalculatingPath) {
         this.requestAsyncPath(target);
      }
   }

   private boolean isFollowingPathClosely() {
      if (this.stuckRecoveryLevel > 0 || this.consecutiveStuckTicks > 0) {
         return false;
      } else if (this.customPath != null && !this.customPath.isEmpty()) {
         int idx = Math.min(this.lastClosestIndex, this.customPath.size() - 2);
         if (idx < 0) {
            return false;
         } else {
            BlockPos p1 = this.customPath.get(idx);
            BlockPos p2 = this.customPath.get(idx + 1);
            Vec3 v1 = new Vec3((double)p1.getX() + 0.5, (double)p1.getY(), (double)p1.getZ() + 0.5);
            Vec3 v2 = new Vec3((double)p2.getX() + 0.5, (double)p2.getY(), (double)p2.getZ() + 0.5);
            Vec3 entityPos = this.position();
            Vec3 closestPointOnLine = this.getClosestPointOnSegment(v1, v2, entityPos);
            double distSq;
            if (!this.isClimbing() && !this.isInWater()) {
               double dx = closestPointOnLine.x - entityPos.x;
               double dz = closestPointOnLine.z - entityPos.z;
               distSq = dx * dx + dz * dz;
               double yDiff = Math.abs(closestPointOnLine.y - entityPos.y);
               if (yDiff > 3.0) {
                  return false;
               }
            } else {
               distSq = closestPointOnLine.distanceToSqr(entityPos);
            }

            return distSq < 4.0;
         }
      } else {
         return false;
      }
   }

   private Vec3 calculateSteeringTarget(BlockPos finalTarget, boolean use3D) {
      if (this.customPath != null && this.customPath.size() > 1) {
         if (this.lastClosestIndex >= this.customPath.size() - 1) {
            this.lastClosestIndex = this.customPath.size() - 2;
         }

         Vec3 entityPos = this.position();
         int startSearch = this.lastClosestIndex;
         int endSearch = Math.min(this.customPath.size() - 1, this.lastClosestIndex + 15);
         int bestSegmentIndex = this.lastClosestIndex;
         double minDstSq = Double.MAX_VALUE;
         Vec3 bestClosestPoint = entityPos;

         for (int i = startSearch; i < endSearch; i++) {
            BlockPos p1 = this.customPath.get(i);
            BlockPos p2 = this.customPath.get(i + 1);
            Vec3 v1 = new Vec3((double)p1.getX() + 0.5, (double)p1.getY(), (double)p1.getZ() + 0.5);
            Vec3 v2 = new Vec3((double)p2.getX() + 0.5, (double)p2.getY(), (double)p2.getZ() + 0.5);
            Vec3 closest = this.getClosestPointOnSegment(v1, v2, entityPos);
            double dSq;
            if (use3D) {
               dSq = closest.distanceToSqr(entityPos);
            } else {
               double hDist = new Vec3(closest.x, 0.0, closest.z).distanceToSqr(new Vec3(entityPos.x, 0.0, entityPos.z));
               double vDist = Math.abs(closest.y - entityPos.y);
               dSq = hDist + vDist * vDist * 4.0;
            }

            if (i > this.lastClosestIndex) {
               dSq -= 0.5;
            }

            if (dSq < minDstSq) {
               minDstSq = dSq;
               bestSegmentIndex = i;
               bestClosestPoint = closest;
            }
         }

         this.lastClosestIndex = bestSegmentIndex;
         double lookAheadAmt = 2.0;
         if (this.stuckRecoveryLevel == 1) {
            lookAheadAmt = 0.5;
         }

         if (this.stuckRecoveryLevel == 2) {
            BlockPos p1x = this.customPath.get(bestSegmentIndex);
            BlockPos p2x = this.customPath.get(bestSegmentIndex + 1);
            Vec3 v1x = new Vec3((double)p1x.getX() + 0.5, (double)p1x.getY(), (double)p1x.getZ() + 0.5);
            Vec3 v2x = new Vec3((double)p2x.getX() + 0.5, (double)p2x.getY(), (double)p2x.getZ() + 0.5);
            Vec3 pathDir = v2x.subtract(v1x).normalize();
            return bestClosestPoint.subtract(pathDir.scale(2.0));
         } else {
            return this.getPointAlongPath(bestSegmentIndex, bestClosestPoint, lookAheadAmt);
         }
      } else {
         return new Vec3((double)finalTarget.getX() + 0.5, (double)finalTarget.getY() + 0.5, (double)finalTarget.getZ() + 0.5);
      }
   }

   private void debugPathVisuals() {
      if (!this.level().isClientSide && this.tickCount % 4 == 0) {
         if (this.getOwner() instanceof ServerPlayer owner) {
            if (this.customPath != null && !this.customPath.isEmpty() && this.level() instanceof ServerLevel sl) {
               for (int i = 0; i < this.customPath.size(); i++) {
                  BlockPos p = this.customPath.get(i);
                  sl.sendParticles(
                     owner,
                     GOLD_PATH_NODE_PARTICLE,
                     false,
                     (double)p.getX() + 0.5,
                     (double)p.getY() + 1.1,
                     (double)p.getZ() + 0.5,
                     2,
                     0.7,
                     0.35,
                     0.7,
                     0.0
                  );
                  if (i + 1 < this.customPath.size()) {
                     this.spawnGoldPathLineParticles(sl, owner, p, this.customPath.get(i + 1));
                  }
               }
            }
         }
      }
   }

   private void spawnGoldPathLineParticles(ServerLevel level, ServerPlayer player, BlockPos a, BlockPos b) {
      double dx = (double)(b.getX() - a.getX());
      double dy = (double)(b.getY() - a.getY());
      double dz = (double)(b.getZ() - a.getZ());
      double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
      int steps = Math.min(4, Math.max(1, (int)dist));

      for (int i = 1; i < steps; i++) {
         double t = (double)i / (double)steps;
         level.sendParticles(
            player,
            GOLD_PATH_LINE_PARTICLE,
            false,
            (double)a.getX() + 0.5 + dx * t,
            (double)a.getY() + 1.1 + dy * t,
            (double)a.getZ() + 0.5 + dz * t,
            1,
            0.3,
            0.2,
            0.3,
            0.0
         );
      }
   }

   public void tickGroundMovement(Vec3 target) {
      Vec3 currentPos = this.position();
      Vec3 realVelocity = currentPos.subtract(this.lastTickPos);
      this.lastTickPos = currentPos;
      double speedSq = new Vec3(realVelocity.x, 0.0, realVelocity.z).lengthSqr();
      double horizontalSpeed = Math.sqrt(speedSq);
      double dx = target.x - this.getX();
      double dz = target.z - this.getZ();
      float idealYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
      float currentYaw = this.getYRot();
      float angleDiff = Math.abs(Mth.wrapDegrees(idealYaw - currentYaw));
      float finalTargetYaw = idealYaw;
      if (horizontalSpeed > 0.15 && (double)angleDiff > 5.0) {
         double lookAheadBase = 10.0 + horizontalSpeed * 20.0;
         double stabilityMultiplier = angleDiff < 20.0F ? 2.0 : 1.0;
         double lookAheadTicks = lookAheadBase * stabilityMultiplier;
         double distToTarget = Math.sqrt(dx * dx + dz * dz);
         lookAheadTicks = Math.min(lookAheadTicks, distToTarget);
         double futureX = this.getX() + realVelocity.x * lookAheadTicks;
         double futureZ = this.getZ() + realVelocity.z * lookAheadTicks;
         double correctionX = target.x - futureX;
         double correctionZ = target.z - futureZ;
         double correctionStrength = angleDiff < 20.0F ? 0.5 : 1.0;
         double predictX = target.x + correctionX * correctionStrength;
         double predictZ = target.z + correctionZ * correctionStrength;
         double dXPred = predictX - this.getX();
         double dZPred = predictZ - this.getZ();
         finalTargetYaw = (float)Math.toDegrees(Math.atan2(-dXPred, dZPred));
      }

      this.autoPilotTargetYaw = finalTargetYaw;
      this.setDesiredYaw(this.autoPilotTargetYaw);
      float forward = this.calculateThrottle(this.autoPilotTargetYaw);
      this.setXRot(0.0F);
      double dy = target.y - this.getY();
      double horizontalDistSq = dx * dx + dz * dz;
      boolean shouldJump = false;
      if (dy > 0.5 && horizontalDistSq < 16.0) {
         shouldJump = true;
      }

      if (!shouldJump && horizontalDistSq > 1.0) {
         Vec3 lookVec = new Vec3(
            Math.sin((double)(-this.getYRot() * (float) (Math.PI / 180.0))), 0.0, Math.cos((double)(-this.getYRot() * (float) (Math.PI / 180.0)))
         );
         BlockPos checkPos = this.blockPosition().offset((int)(lookVec.x * 2.0), 0, (int)(lookVec.z * 2.0));
         if (!this.level().getBlockState(checkPos).isAir() && this.level().getBlockState(checkPos.above()).isAir()) {
            shouldJump = true;
         }
      }

      boolean nearCliff = false;
      if (dy < -2.0 && horizontalDistSq < 9.0) {
         Vec3 lookVec = new Vec3(
            Math.sin((double)(-this.getYRot() * (float) (Math.PI / 180.0))), 0.0, Math.cos((double)(-this.getYRot() * (float) (Math.PI / 180.0)))
         );
         BlockPos checkAhead = this.blockPosition().offset((int)(lookVec.x * 2.0), -1, (int)(lookVec.z * 2.0));
         if (this.level().getBlockState(checkAhead).isAir() && this.level().getBlockState(checkAhead.below()).isAir()) {
            nearCliff = true;
         }
      }

      if (nearCliff) {
         forward *= 0.3F;
      }

      this.applyInputs(forward, 0.0F);
      this.setAiInputs(forward, 0.0F, 0.0F);
   }

   public void tickSwimMovement(Vec3 target) {
      double targetY = target.y;
      BlockPos targetBlockPos = BlockPos.containing(target);
      boolean targetIsWater = this.level().getFluidState(targetBlockPos).is(FluidTags.WATER);
      if (targetIsWater) {
         targetY += 0.25;
      }

      double dx = target.x - this.getX();
      double dy = targetY - this.getY();
      double dz = target.z - this.getZ();
      double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (!(dist < 0.01)) {
         this.autoPilotTargetYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
         this.setDesiredYaw(this.autoPilotTargetYaw);
         float targetPitch = (float)(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0 / Math.PI));
         this.setXRot(-targetPitch);
         this.xRotO = -targetPitch;
         float throttle = this.calculateSwimThrottle(this.autoPilotTargetYaw);
         double normY = dy / dist;
         float verticalInput = (float)(normY * (double)throttle);
         this.applyInputs(throttle, 0.0F, verticalInput);
         this.setAiInputs(throttle, 0.0F, verticalInput);
      }
   }

   public void tickClimbMovement(Vec3 rawTarget) {
      Vec3 target = rawTarget;
      if (this.level().getBlockState(BlockPos.containing(rawTarget.add(new Vec3(0.0, 1.0, 0.0)))).isSolid()) {
         target = rawTarget.add(0.0, -1.0, 0.0);
      }

      float wallYaw = this.detectWallNormal();
      float rightAlongWallYaw = wallYaw - 90.0F;
      float rightYawRad = (float)Math.toRadians((double)rightAlongWallYaw);
      Vec3 wallRightDir = new Vec3(-Math.sin((double)rightYawRad), 0.0, Math.cos((double)rightYawRad));
      Vec3 toTarget = target.subtract(this.position());
      double distRight = toTarget.dot(wallRightDir);
      double distUp = target.y - this.getY();
      float strafeInput = 0.0F;
      float forwardInput = 0.0F;
      double horizontalDeadzone = 0.05;
      double verticalDeadzone = 0.1;
      if (Math.abs(distRight) > horizontalDeadzone) {
         strafeInput = (float)Mth.clamp(distRight * 3.0, -1.0, 1.0);
      }

      if (Math.abs(distRight) < 0.2) {
         if (Math.abs(distUp) > verticalDeadzone) {
            forwardInput = (float)Mth.clamp(distUp * 2.0, -1.0, 1.0);
         }
      } else {
         forwardInput = 0.0F;
      }

      if (distUp < -0.2) {
         forwardInput = -1.0F;
      }

      this.setAiInputs(forwardInput, strafeInput, 0.0F);
      this.applyInputs(forwardInput, strafeInput, 0.0F);
   }

   protected EntityDimensions getDefaultDimensions(Pose pose) {
      return this.isSwim() ? EntityDimensions.scalable(0.75F, 1.1F) : super.getDefaultDimensions(pose);
   }

   private void applyInputs(float forward, float strafe, float vertical) {
      this.entityData.set(AUTO_PILOT_FORWARD, forward);
      this.entityData.set(AUTO_PILOT_STRAFE, strafe);
      this.entityData.set(AUTO_PILOT_VERTICAL, vertical);
   }

   private void applyInputs(float forward, float strafe) {
      this.applyInputs(forward, strafe, 0.0F);
   }

   private float calculateThrottle(float targetYaw) {
      return 1.0F;
   }

   private float calculateSwimThrottle(float targetYaw) {
      float yawDiff = Math.abs(Mth.wrapDegrees(targetYaw - this.getYRot()));
      if (yawDiff < 30.0F) {
         return 1.0F;
      } else if (yawDiff < 60.0F) {
         return 0.8F;
      } else if (yawDiff < 90.0F) {
         return 0.6F;
      } else {
         return yawDiff < 120.0F ? 0.5F : 0.4F;
      }
   }

   private Vec3 getClosestPointOnSegment(Vec3 a, Vec3 b, Vec3 p) {
      Vec3 ab = b.subtract(a);
      double t = p.subtract(a).dot(ab) / ab.dot(ab);
      t = Math.max(0.0, Math.min(1.0, t));
      return a.add(ab.scale(t));
   }

   private Vec3 getPointAlongPath(int startIndex, Vec3 startPos, double distance) {
      double remaining = distance;
      Vec3 currentPos = startPos;

      for (int i = startIndex; i < this.customPath.size() - 1; i++) {
         BlockPos pNext = this.customPath.get(i + 1);
         Vec3 nextPos = new Vec3((double)pNext.getX() + 0.5, (double)pNext.getY(), (double)pNext.getZ() + 0.5);
         double segLen = currentPos.distanceTo(nextPos);
         if (remaining <= segLen) {
            Vec3 dir = nextPos.subtract(currentPos).normalize();
            return currentPos.add(dir.scale(remaining));
         }

         remaining -= segLen;
         currentPos = nextPos;
      }

      BlockPos last = this.customPath.get(this.customPath.size() - 1);
      return new Vec3((double)last.getX() + 0.5, (double)last.getY(), (double)last.getZ() + 0.5);
   }

   public void setFarAutoPilotTarget(BlockPos target) {
      if (!this.level().isClientSide) {
         this.getNavigation().stop();
      }

      this.setAutoPilotTarget(target);
      this.setAutoPilotMode(2);
      this.customPath = null;
      this.pathIndex = 0;
      this.lastClosestIndex = 0;
      this.isCalculatingPath = false;
      this.lastPathRequestTime = 0L;
      this.setHasMomentum(true);
      this.sendMessageToRider("§a" + this.getName().getString() + " perks up and heads for the marked location.");
      this.requestAsyncPath(target);
   }

   public void setBattleTarget(Entity target) {
      this.entityData.set(AUTO_PILOT_TARGET_ENTITY_ID, target.getId());
      this.setAutoPilotMode(3);
      this.setHasMomentum(true);
      this.stopEmote();
      this.orbitClockwise = this.random.nextBoolean();
      this.customPath = null;
      this.isCalculatingPath = false;
      this.sendMessageToRider("§c" + this.getName().getString() + " shifts into a battle stance.");
   }

   public Entity getBattleTargetEntity() {
      int id = (Integer)this.entityData.get(AUTO_PILOT_TARGET_ENTITY_ID);
      return id == -1 ? null : this.level().getEntity(id);
   }

   private void setupAnimationStates() {
      this.idleAnimation();
      this.pivotAnimations();
      this.aerialAnimations();
      this.climbingAnimations();
      this.instantActionAnimations();
      this.emoteAnimations();
      this.behaviorAnimations();
      this.staggerAnimations();
   }

   private void staggerAnimations() {
      if (!this.isStaggered() || !this.isRightStagger() || this.getAerialState() != 0) {
         this.staggerLeftAnimation.stop();
      } else if (!this.staggerLeftAnimation.isStarted()) {
         this.staggerLeftAnimation.start(this.tickCount);
      }

      if (!this.isStaggered() || this.isRightStagger() || this.getAerialState() != 0) {
         this.staggerRightAnimation.stop();
      } else if (!this.staggerRightAnimation.isStarted()) {
         this.staggerRightAnimation.start(this.tickCount);
      }
   }

   private void behaviorAnimations() {
      if (this.getBehaviorState() == ArborixEntity.BehaviorState.SIT && !this.wasSitting) {
         this.sitAnimation.start(this.tickCount);
      }

      if (this.getBehaviorState() != ArborixEntity.BehaviorState.SIT && this.wasSitting) {
         this.standAnimation.start(this.tickCount);
         this.sitAnimation.stop();
      }

      if (this.getBehaviorState() != ArborixEntity.BehaviorState.SIT) {
         this.startLookAnimation.stop();
         this.stopLookAnimation.stop();
      }

      if (this.getBehaviorState() == ArborixEntity.BehaviorState.SIT && !this.wasLooking && this.isLookingAt()) {
         this.startLookAnimation.start(this.tickCount);
         this.stopLookAnimation.stop();
      }

      if (this.getBehaviorState() == ArborixEntity.BehaviorState.SIT && this.wasLooking && !this.isLookingAt()) {
         this.stopLookAnimation.start(this.tickCount);
         this.startLookAnimation.stop();
      }

      this.wasLooking = this.isLookingAt();
      this.wasSitting = this.getBehaviorState() == ArborixEntity.BehaviorState.SIT;
   }

   private void emoteAnimations() {
      if (!this.isClimbing() && !this.isStartClimbing() && !this.isLedgeCresting() && !this.isSwim()) {
         ArborixEntity.EmoteType current = this.getCurrentEmote();
         if (current == ArborixEntity.EmoteType.LOOK_AROUND) {
            if (!this.emote1Animation.isStarted()) {
               this.emote1Animation.start(this.tickCount);
            }
         } else {
            this.emote1Animation.stop();
         }

         if (current == ArborixEntity.EmoteType.INSPECT_GROUND) {
            if (!this.emote2Animation.isStarted()) {
               this.emote2Animation.start(this.tickCount);
            }
         } else {
            this.emote2Animation.stop();
         }

         if (current == ArborixEntity.EmoteType.SCRATCH) {
            if (!this.emote3Animation.isStarted()) {
               this.emote3Animation.start(this.tickCount);
            }
         } else {
            this.emote3Animation.stop();
         }

         if (current == ArborixEntity.EmoteType.PONDER) {
            if (!this.emote4Animation.isStarted()) {
               this.emote4Animation.start(this.tickCount);
            }
         } else {
            this.emote4Animation.stop();
         }

         if (current == ArborixEntity.EmoteType.SIT_PONDER) {
            if (!this.emote5Animation.isStarted()) {
               this.emote5Animation.start(this.tickCount);
            }
         } else {
            this.emote5Animation.stop();
         }

         if (current == ArborixEntity.EmoteType.YAWN) {
            if (!this.emote6Animation.isStarted()) {
               this.emote6Animation.start(this.tickCount);
            }
         } else {
            this.emote6Animation.stop();
         }
      } else {
         this.emote1Animation.stop();
         this.emote2Animation.stop();
      }
   }

   private void instantActionAnimations() {
      if (this.isInstantStopping()) {
         if (this.getInstantStopSourceState() == 2) {
            if (!this.instantStopSprintAnimation.isStarted()) {
               this.instantStopSprintAnimation.start(this.tickCount);
            }

            this.instantStopRunAnimation.stop();
         } else {
            if (!this.instantStopRunAnimation.isStarted()) {
               this.instantStopRunAnimation.start(this.tickCount);
            }

            this.instantStopSprintAnimation.stop();
         }
      } else {
         this.instantStopSprintAnimation.stop();
         this.instantStopRunAnimation.stop();
      }

      if (this.isInstantStarting()) {
         if (!this.instantMaxSpeedAnimation.isStarted()) {
            this.instantMaxSpeedAnimation.start(this.tickCount);
         }
      } else {
         this.instantMaxSpeedAnimation.stop();
      }
   }

   private void idleAnimation() {
      if (this.glideAnimation.isStarted()
         || this.getAerialState() == 3
         || this.getAerialState() == 4
         || this.isGlideLanding()
         || this.isClimbing()
         || this.isStartClimbing()
         || this.isLedgeCresting()
         || this.isClimbJumping()
         || this.isSwim()) {
         this.idleAnimation.stop();
      } else if (!this.idleAnimation.isStarted()) {
         this.idleAnimation.start(this.tickCount);
      }

      if (this.isSwim()) {
         if (!this.swimIdleAnimation.isStarted()) {
            this.swimIdleAnimation.start(this.tickCount);
         }
      } else {
         this.swimIdleAnimation.stop();
      }

      if (this.getBehaviorState() != ArborixEntity.BehaviorState.SIT) {
         if (!this.breatheAnimation.isStarted()) {
            this.breatheAnimation.start(this.tickCount);
         }
      } else {
         this.breatheAnimation.stop();
      }

      if (!this.eyeIdleAnimation.isStarted()) {
         this.eyeIdleAnimation.start(this.tickCount);
      }

      if (this.isClimbing()) {
         this.mountStateChangeAnimation.stop();
         this.mountStateChange2Animation.stop();
      }
   }

   private void pivotAnimations() {
      boolean animationPlaying = this.getPivotAnimationTicksRemaining() > 0;
      boolean pivotRight = this.getPivotDirection();
      AnimationState pivotLeftAnimation;
      AnimationState pivotRightAnimation;
      if (this.getMountState() == 0) {
         pivotLeftAnimation = this.walkPivotLeftAnimation;
         pivotRightAnimation = this.walkPivotRightAnimation;
      } else if (this.getMountState() == 1) {
         pivotLeftAnimation = this.runPivotLeftAnimation;
         pivotRightAnimation = this.runPivotRightAnimation;
      } else {
         pivotLeftAnimation = this.sprintPivotLeftAnimation;
         pivotRightAnimation = this.sprintPivotRightAnimation;
      }

      if (animationPlaying && !this.isClimbing() && !this.isStartClimbing() && !this.isSwim()) {
         if (pivotRight) {
            if (!pivotRightAnimation.isStarted()) {
               pivotLeftAnimation.stop();
               pivotRightAnimation.start(this.tickCount);
            }
         } else if (!pivotLeftAnimation.isStarted()) {
            pivotRightAnimation.stop();
            pivotLeftAnimation.start(this.tickCount);
         }
      } else {
         if (pivotRightAnimation.isStarted()) {
            pivotRightAnimation.stop();
         }

         if (pivotLeftAnimation.isStarted()) {
            pivotLeftAnimation.stop();
         }
      }
   }

   private void aerialAnimations() {
      if (!this.isClimbing() && !this.isStartClimbing() && !this.isLedgeCresting()) {
         int aerialState = this.getAerialState();
         if (aerialState == 1) {
            if (this.isClimbJumping()) {
               if (!this.climbJumpAnimation.isStarted()) {
                  this.jumpAnimation.stop();
                  this.leapAnimation.stop();
                  this.fallAnimation.stop();
                  this.fallToGlideAnimation.stop();
                  this.jumpToGlideAnimation.stop();
                  this.glideAnimation.stop();
                  this.climbJumpAnimation.start(this.tickCount);
               }
            } else if (this.isLeaping()) {
               if (!this.leapAnimation.isStarted()) {
                  this.jumpAnimation.stop();
                  this.climbJumpAnimation.stop();
                  this.fallAnimation.stop();
                  this.fallToGlideAnimation.stop();
                  this.jumpToGlideAnimation.stop();
                  this.glideAnimation.stop();
                  this.leapAnimation.start(this.tickCount);
               }
            } else if (!this.jumpAnimation.isStarted()) {
               this.climbJumpAnimation.stop();
               this.leapAnimation.stop();
               this.fallAnimation.stop();
               this.fallToGlideAnimation.stop();
               this.jumpToGlideAnimation.stop();
               this.glideAnimation.stop();
               this.jumpAnimation.start(this.tickCount);
            }
         } else {
            this.jumpAnimation.stop();
            this.climbJumpAnimation.stop();
            this.leapAnimation.stop();
         }

         if (aerialState == 2) {
            if (!this.fallAnimation.isStarted()) {
               this.jumpAnimation.stop();
               this.climbJumpAnimation.stop();
               this.fallToGlideAnimation.stop();
               this.jumpToGlideAnimation.stop();
               this.glideAnimation.stop();
               this.fallAnimation.start(this.tickCount);
            }
         } else if (aerialState != 1) {
            this.fallAnimation.stop();
         }

         if (aerialState == 3) {
            boolean usingJumpToGlide = this.isUsingJumpToGlide();
            if (usingJumpToGlide) {
               if (!this.jumpToGlideAnimation.isStarted()) {
                  this.jumpAnimation.stop();
                  this.fallAnimation.stop();
                  this.fallToGlideAnimation.stop();
                  this.glideAnimation.stop();
                  this.jumpToGlideAnimation.start(this.tickCount);
               }
            } else if (!this.fallToGlideAnimation.isStarted()) {
               this.jumpAnimation.stop();
               this.fallAnimation.stop();
               this.jumpToGlideAnimation.stop();
               this.glideAnimation.stop();
               this.fallToGlideAnimation.start(this.tickCount);
            }
         } else {
            this.fallToGlideAnimation.stop();
            this.jumpToGlideAnimation.stop();
         }

         if (aerialState == 4) {
            if (!this.glideAnimation.isStarted()) {
               this.jumpAnimation.stop();
               this.fallAnimation.stop();
               this.fallToGlideAnimation.stop();
               this.jumpToGlideAnimation.stop();
               this.glideLandAnimation.stop();
               this.glideAnimation.start(this.tickCount);
            }
         } else {
            this.glideAnimation.stop();
         }

         if (this.isGlideLanding()) {
            if (!this.glideLandAnimation.isStarted()) {
               this.jumpAnimation.stop();
               this.fallAnimation.stop();
               this.fallToGlideAnimation.stop();
               this.jumpToGlideAnimation.stop();
               this.glideAnimation.stop();
               this.glideLandAnimation.start(this.tickCount);
            }
         } else {
            this.glideLandAnimation.stop();
         }
      } else {
         this.jumpAnimation.stop();
         this.fallAnimation.stop();
         this.fallToGlideAnimation.stop();
         this.jumpToGlideAnimation.stop();
         this.glideAnimation.stop();
         this.glideLandAnimation.stop();
      }
   }

   private void climbingAnimations() {
      if (this.isStartClimbing()) {
         if (!this.startClimbAnimation.isStarted()) {
            this.climbIdleAnimation.stop();
            this.climbForwardAnimation.stop();
            this.climbBackwardAnimation.stop();
            this.climbLeftAnimation.stop();
            this.climbRightAnimation.stop();
            this.ledgeCrestAnimation.stop();
            this.startClimbAnimation.start(this.tickCount);
         }
      } else {
         this.startClimbAnimation.stop();
      }

      if (this.isLedgeCresting()) {
         if (!this.ledgeCrestAnimation.isStarted()) {
            this.climbIdleAnimation.stop();
            this.climbForwardAnimation.stop();
            this.climbBackwardAnimation.stop();
            this.climbLeftAnimation.stop();
            this.climbRightAnimation.stop();
            this.startClimbAnimation.stop();
            this.ledgeCrestAnimation.start(this.tickCount);
         }
      } else {
         this.ledgeCrestAnimation.stop();
      }

      if (this.isClimbing() || this.isClimbJumping() && !this.climbJumpAnimation.isStarted() || this.isLedgeCresting() && !this.ledgeCrestAnimation.isStarted()
         )
       {
         if (!this.climbIdleAnimation.isStarted()) {
            this.climbIdleAnimation.start(this.tickCount);
         }
      } else {
         this.climbIdleAnimation.stop();
      }
   }

   public InteractionResult mobInteract(Player pPlayer, InteractionHand pHand) {
      ItemStack itemstack = pPlayer.getItemInHand(pHand);
      if (!this.isTame() && itemstack.is(Items.BEEF)) {
         if (!this.level().isClientSide) {
            MinecraftServer server = this.level().getServer();
            if (server != null) {
               UUID ownedArborix = PetOwnershipSavedData.get(server).getOwnedArborix(pPlayer.getUUID());
               if (ownedArborix != null && !ownedArborix.equals(this.getUUID())) {
                  pPlayer.sendSystemMessage(Component.literal("You can only have one Arborix at a time.").withStyle(ChatFormatting.RED));
                  return InteractionResult.FAIL;
               }
            }

            if (!pPlayer.getAbilities().instabuild) {
               itemstack.shrink(1);
            }

            this.tame(pPlayer);
            this.level().broadcastEntityEvent(this, (byte)7);
            pPlayer.sendSystemMessage(Component.literal(this.getName().getString() + " has been tamed!").withStyle(ChatFormatting.GREEN));
            this.refreshGoals();
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      } else if (this.isTame() && this.isOwnedBy(pPlayer) && itemstack.isEmpty()) {
         if (!this.level().isClientSide) {
            if (pPlayer.isSecondaryUseActive()) {
               ((ServerPlayer)pPlayer).openMenu(this, buf -> buf.writeInt(this.getId()));
            } else if (this.dismountCooldownTimer <= 0 && this.isSaddled()) {
               if (this.getBehaviorState() == ArborixEntity.BehaviorState.SIT) {
                  this.setBehaviorState(ArborixEntity.BehaviorState.WANDER);
               }

               this.stopLooking();
               this.setMountStateCooldown(10);
               pPlayer.startRiding(this);
            }
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      } else {
         return super.mobInteract(pPlayer, pHand);
      }
   }

   @Nullable
   public AgeableMob getBreedOffspring(ServerLevel serverLevel, AgeableMob ageableMob) {
      return null;
   }

   @Nullable
   public LivingEntity getControllingPassenger() {
      return (LivingEntity)this.getFirstPassenger();
   }

   protected void removePassenger(Entity passenger) {
      super.removePassenger(passenger);
      if (!this.level().isClientSide) {
         this.setMountState(0);
         this.stopMovement();
         this.cancelAutoPilot();
      }
   }

   public int getMountState() {
      return (Integer)this.entityData.get(MOUNT_STATE);
   }

   public void setMountState(int state) {
      this.entityData.set(MOUNT_STATE, Math.max(0, Math.min(2, state)));
   }

   public float getMountStateGradient() {
      return this.mountStateGradient;
   }

   public float getPostPivotWalkGradient() {
      return this.postPivotWalkGradient;
   }

   public void increaseMountState() {
      if (!this.isPivoting() && !this.isInstantStarting() && !this.isInstantStopping() && this.getMountStateCooldown() <= 0 && this.getAerialState() == 0) {
         if (this.hasMomentum()) {
            int currentState = this.getMountState();
            if (currentState < 2) {
               this.setMountState(currentState + 1);
               ModNetwork.sendToClientsTracking(new ArborixOneShotAnimationPacket(this.getId(), ArborixEntity.OneShotAnimation.MOUNT_STATE_CHANGE2), this);
               this.setMountStateCooldown(20);
               this.level().playSound(null, this.blockPosition(), (SoundEvent)ModSounds.ARBORIX_VOCAL.get(), this.getSoundSource(), 1.5F, 1.0F);
            }
         }
      }
   }

   public void decreaseMountState() {
      if (!this.isPivoting() && !this.isInstantStarting() && !this.isInstantStopping() && this.getMountStateCooldown() <= 0) {
         int currentState = this.getMountState();
         if (currentState > 0) {
            this.setMountState(currentState - 1);
         }

         this.setMountStateCooldown(20);
      }
   }

   public int getMountStateCooldown() {
      return (Integer)this.entityData.get(MOUNT_STATE_COOLDOWN);
   }

   public void setMountStateCooldown(int cooldown) {
      this.entityData.set(MOUNT_STATE_COOLDOWN, cooldown);
   }

   public boolean hasMomentum() {
      return (Boolean)this.entityData.get(HAS_MOMENTUM);
   }

   public void setHasMomentum(boolean momentum) {
      this.entityData.set(HAS_MOMENTUM, momentum);
   }

   public float getLastMovementYaw() {
      return this.lastMovementYaw;
   }

   public void setLastMovementYaw(float yaw) {
      this.lastMovementYaw = yaw;
   }

   public float getDesiredYaw() {
      return (Float)this.entityData.get(DESIRED_YAW);
   }

   public void setDesiredYaw(float yaw) {
      this.entityData.set(DESIRED_YAW, yaw);
   }

   public void stopMovement() {
      this.setHasMomentum(false);
      this.getNavigation().stop();
      this.resetAiInputs();
      this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
   }

   public boolean isPivoting() {
      return (Boolean)this.entityData.get(IS_PIVOTING);
   }

   public boolean isInstantStopping() {
      return (Boolean)this.entityData.get(IS_INSTANT_STOPPING);
   }

   public void setInstantStopping(boolean stopping) {
      this.entityData.set(IS_INSTANT_STOPPING, stopping);
   }

   public int getInstantStopTicksRemaining() {
      return (Integer)this.entityData.get(INSTANT_STOP_TICKS_REMAINING);
   }

   public void setInstantStopTicksRemaining(int ticks) {
      this.entityData.set(INSTANT_STOP_TICKS_REMAINING, ticks);
   }

   public int getInstantStopSourceState() {
      return (Integer)this.entityData.get(INSTANT_STOP_SOURCE_STATE);
   }

   public boolean isInstantStarting() {
      return (Boolean)this.entityData.get(IS_INSTANT_STARTING);
   }

   public void setInstantStarting(boolean starting) {
      this.entityData.set(IS_INSTANT_STARTING, starting);
   }

   public int getInstantStartTicksRemaining() {
      return (Integer)this.entityData.get(INSTANT_START_TICKS_REMAINING);
   }

   public void setInstantStartTicksRemaining(int ticks) {
      this.entityData.set(INSTANT_START_TICKS_REMAINING, ticks);
   }

   public void setIsPivoting(boolean pivoting) {
      this.entityData.set(IS_PIVOTING, pivoting);
   }

   public boolean getPivotDirection() {
      return (Boolean)this.entityData.get(PIVOT_DIRECTION);
   }

   private void setPivotDirection(boolean right) {
      this.entityData.set(PIVOT_DIRECTION, right);
   }

   public float getPivotStartYaw() {
      return (Float)this.entityData.get(PIVOT_START_YAW);
   }

   private void setPivotStartYaw(float yaw) {
      this.entityData.set(PIVOT_START_YAW, yaw);
   }

   public float getPivotTargetYaw() {
      return (Float)this.entityData.get(PIVOT_TARGET_YAW);
   }

   private void setPivotTargetYaw(float yaw) {
      this.entityData.set(PIVOT_TARGET_YAW, yaw);
   }

   public int getPivotTicksRemaining() {
      return (Integer)this.entityData.get(PIVOT_TICKS_REMAINING);
   }

   private void setPivotTicksRemaining(int ticks) {
      this.entityData.set(PIVOT_TICKS_REMAINING, ticks);
   }

   public int getPivotAnimationTicksRemaining() {
      return (Integer)this.entityData.get(PIVOT_ANIMATION_TICKS_REMAINING);
   }

   private void setPivotAnimationTicksRemaining(int ticks) {
      this.entityData.set(PIVOT_ANIMATION_TICKS_REMAINING, ticks);
   }

   private float getPivotDuration() {
      return switch (this.getMountState()) {
         case 0 -> 0.8333F;
         case 1 -> 0.6F;
         case 2 -> 0.6F;
         default -> 0.8333F;
      };
   }

   public void startPivot(float targetYaw) {
      if (!this.isPivoting()) {
         if (this.level().isClientSide && this.isVehicle()) {
            ModNetwork.sendToServer(new ServerboundPivotPacket(targetYaw));
         }

         if (!this.level().isClientSide && this.getMountState() > 0) {
            this.spawnGroundEffects(this.position(), new Vec3(0.0, 0.0, 1.0), 1.2F, 20, 10, 0, new Vec3(0.0, 0.0, 0.5), 1.0F, 0.2F);
         }

         float startYaw = this.normalizeAngle(this.getYRot());
         float normalizedTargetYaw = this.normalizeAngle(targetYaw);
         this.setPivotStartYaw(startYaw);
         this.setPivotTargetYaw(normalizedTargetYaw);
         float delta = this.normalizeAngle(normalizedTargetYaw - startYaw);
         boolean pivotRight = delta < 0.0F && Math.abs(delta) != 180.0F;
         if (Math.abs(delta) != 180.0F) {
            pivotRight = !pivotRight;
         }

         this.setPivotDirection(pivotRight);
         float duration = this.getPivotDuration();
         int ticks = (int)(duration * 20.0F);
         this.setPivotTicksRemaining(ticks);

         float animationMultiplier = switch (this.getMountState()) {
            case 0 -> 1.0F;
            case 1 -> 1.0F;
            case 2 -> 1.0F;
            default -> 1.0F;
         };
         int animationTicks = (int)((float)ticks * animationMultiplier);
         this.setPivotAnimationTicksRemaining(animationTicks);
         this.setIsPivoting(true);
         this.postPivotWalkGradient = 0.0F;
         this.postPivotGradientRising = false;
         this.pivotTotalAnimTicks = animationTicks;
         if (this.getMountState() == 0) {
            this.setDeltaMovement(Vec3.ZERO);
         }
      }
   }

   private void tickPivotBothSides() {
      int animationTicksRemaining = this.getPivotAnimationTicksRemaining();
      if (animationTicksRemaining > 0) {
         this.setPivotAnimationTicksRemaining(animationTicksRemaining - 1);
      }

      if (!this.postPivotGradientRising && this.pivotTotalAnimTicks > 0 && animationTicksRemaining <= this.pivotTotalAnimTicks - 5) {
         this.postPivotGradientRising = true;
      }

      if (!this.isClimbing()) {
         if (!this.isPivoting()) {
            if (animationTicksRemaining == 0) {
               this.completePivot();
            }
         } else {
            int ticksRemaining = this.getPivotTicksRemaining();
            if (ticksRemaining > 0) {
               this.setPivotTicksRemaining(ticksRemaining - 1);
               float duration = this.getPivotDuration();
               int totalTicks = (int)(duration * 20.0F);
               float progress = 1.0F - (float)(ticksRemaining - 1) / (float)totalTicks;
               float startYaw = this.normalizeAngle(this.getPivotStartYaw());
               float targetYaw = this.normalizeAngle(this.getPivotTargetYaw());
               float newYaw = Mth.rotLerp(progress, startYaw, targetYaw);
               this.setYRot(newYaw);
               this.yBodyRot = newYaw;
               this.yHeadRot = newYaw;
               this.applyPivotPhysics(progress);
            } else {
               float finalYaw = this.normalizeAngle(this.getPivotTargetYaw());
               this.setYRot(finalYaw);
               this.yBodyRot = finalYaw;
               this.yHeadRot = finalYaw;
               this.lastMovementYaw = finalYaw;
               this.setIsPivoting(false);
               this.setPivotTicksRemaining(0);
            }
         }
      }
   }

   private void applyPivotPhysics(float progress) {
   }

   private float getPivotMovementSpeed() {
      if (!this.isPivoting()) {
         return 0.0F;
      } else if (!this.onGround()) {
         return 0.0F;
      } else {
         float duration = this.getPivotDuration();
         int totalTicks = (int)(duration * 20.0F);
         float progress = 1.0F - (float)this.getPivotTicksRemaining() / (float)totalTicks;
         int mountState = this.getMountState();

         return switch (mountState) {
            case 0 -> this.getWalkPivotSpeed(progress);
            case 1 -> this.getSprintPivotSpeed(progress);
            case 2 -> this.getSprintPivotSpeed(progress);
            default -> 0.0F;
         };
      }
   }

   private float getWalkPivotSpeed(float progress) {
      float movementStartProgress = 0.4F;
      if (progress < movementStartProgress) {
         return 0.0F;
      } else {
         float movementProgress = (progress - movementStartProgress) / (1.0F - movementStartProgress);
         float velocityCurve = (float)Math.sin((double)movementProgress * Math.PI * 0.5);
         return 0.5F * velocityCurve;
      }
   }

   private float getRunPivotSpeed(float progress) {
      float velocityCurve = (float)Math.sin((double)progress * Math.PI);
      return 0.2F * velocityCurve;
   }

   private float getSprintPivotSpeed(float progress) {
      float slideEndProgress = 0.25F;
      float moveStartProgress = 0.25F;
      if (progress < slideEndProgress) {
         float slideProgress = progress / slideEndProgress;
         float slideCurve = (float)Math.cos((double)slideProgress * Math.PI * 0.5);
         return -0.6F * slideCurve;
      } else if (progress < moveStartProgress) {
         return 0.0F;
      } else {
         float moveProgress = (progress - moveStartProgress) / (1.0F - moveStartProgress);
         float velocityCurve = (float)Math.sin((double)moveProgress * Math.PI * 0.5);
         return 3.5F * velocityCurve;
      }
   }

   private void completePivot() {
      float finalYaw = this.normalizeAngle(this.getPivotTargetYaw());
      this.setIsPivoting(false);
      this.setPivotTicksRemaining(0);
      this.setPivotAnimationTicksRemaining(0);
      this.pivotTotalAnimTicks = 0;
      this.setYRot(finalYaw);
      this.yBodyRot = finalYaw;
      this.yHeadRot = finalYaw;
      this.lastMovementYaw = finalYaw;
   }

   private void tickInstantActionsBothSides() {
      if (this.isInstantStopping()) {
         int ticksRemaining = this.getInstantStopTicksRemaining();
         if (ticksRemaining > 0) {
            this.setInstantStopTicksRemaining(ticksRemaining - 1);
         } else {
            this.setInstantStopping(false);
            this.setInstantStopTicksRemaining(0);
            this.stopMovement();
         }

         if (ticksRemaining > 15 && this.getInstantStopSourceState() == 2) {
            if (!this.level().isClientSide) {
               this.spawnGroundEffects(this.position(), new Vec3(0.0, 0.0, 0.0), 2.0F, 2, 1, 0, new Vec3(0.0, 0.0, 0.0), 1.0F, 0.2F);
            }
         } else if (ticksRemaining > 20 && this.getInstantStopSourceState() == 1 && !this.level().isClientSide) {
            this.spawnGroundEffects(this.position(), new Vec3(0.0, 0.0, 0.0), 2.0F, 2, 1, 0, new Vec3(0.0, 0.0, 0.0), 1.0F, 0.2F);
         }
      }

      if (this.isInstantStarting()) {
         int ticksRemainingx = this.getInstantStartTicksRemaining();
         if (ticksRemainingx > 0) {
            this.setInstantStartTicksRemaining(ticksRemainingx - 1);
         } else {
            this.setInstantStarting(false);
            this.setInstantStartTicksRemaining(0);
         }
      }
   }

   private void performInstantStopPhysics(Vec3 pTravelVector) {
      super.travel(new Vec3(0.0, pTravelVector.y, 0.0));
      int ticksRemaining = this.getInstantStopTicksRemaining();
      int sourceState = this.getInstantStopSourceState();
      int totalDuration = sourceState == 2 ? 42 : 30;
      float progress = 1.0F - (float)ticksRemaining / (float)totalDuration;
      float currentSpeed = this.getInstantStopSpeed(progress, sourceState) * 0.5F;
      if (Math.abs(currentSpeed) > 0.001F) {
         float yawRad = (float)Math.toRadians((double)this.yBodyRot);
         double moveX = -Math.sin((double)yawRad) * (double)currentSpeed;
         double moveZ = Math.cos((double)yawRad) * (double)currentSpeed;
         this.setDeltaMovement(moveX, this.getDeltaMovement().y, moveZ);
      } else {
         this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
      }
   }

   private float getInstantStopSpeed(float progress, int sourceState) {
      float initialSpeed = 1.2F;
      if (sourceState == 1) {
         if (progress < 0.5F) {
            float t = progress / 0.5F;
            return 1.2F * (1.0F - t) * 0.75F;
         } else if (progress < 0.7F) {
            float t = (progress - 0.5F) / 0.7F;
            return -0.1F * (1.0F - t);
         } else {
            return 0.0F;
         }
      } else if (progress < 0.5F) {
         float t = progress / 0.5F;
         return 1.2F * (1.0F - t) * 0.75F;
      } else {
         return 0.0F;
      }
   }

   private void performInstantStartPhysics(Vec3 pTravelVector) {
      super.travel(new Vec3(0.0, pTravelVector.y, 0.0));
      int ticksRemaining = this.getInstantStartTicksRemaining();
      int totalDuration = 15;
      int accelerationTicks = 6;
      float maxSpeed = (float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.25F;
      int ticksPassed = totalDuration - ticksRemaining;
      float targetSpeed;
      if (ticksPassed < accelerationTicks) {
         float progress = (float)ticksPassed / (float)accelerationTicks;
         float curve = (float)Math.sin((double)progress * Math.PI / 2.0);
         targetSpeed = this.instantStartInitialSpeed + (maxSpeed - this.instantStartInitialSpeed) * curve;
      } else {
         targetSpeed = maxSpeed;
      }

      float yawRad = (float)Math.toRadians((double)this.yBodyRot);
      double moveX = -Math.sin((double)yawRad) * (double)targetSpeed;
      double moveZ = Math.cos((double)yawRad) * (double)targetSpeed;
      this.setDeltaMovement(moveX, this.getDeltaMovement().y, moveZ);
   }

   private void tickGlideLandBothSides() {
      int ticksRemaining = this.getGlideLandTicksRemaining();
      if (ticksRemaining > 0) {
         this.setGlideLandTicksRemaining(ticksRemaining - 1);
      } else {
         this.completeGlideLanding();
      }
   }

   private void startGlideLanding() {
      this.setGlideLanding(true);
      this.setGlideLandTicksRemaining(15);
   }

   private void completeGlideLanding() {
      this.setGlideLanding(false);
      this.setGlideLandTicksRemaining(0);
   }

   public boolean needsPivot(float targetYaw) {
      float normalizedCurrent = this.normalizeAngle(this.getYRot());
      float normalizedTarget = this.normalizeAngle(targetYaw);
      float delta = this.normalizeAngle(normalizedTarget - normalizedCurrent);
      float absDelta = Math.abs(delta);
      return absDelta >= 110.0F;
   }

   public int getAerialState() {
      return (Integer)this.entityData.get(AERIAL_STATE);
   }

   public void setAerialState(int state) {
      this.entityData.set(AERIAL_STATE, state);
   }

   public int getFallTimeTicks() {
      return (Integer)this.entityData.get(FALL_TIME_TICKS);
   }

   public void setFallTimeTicks(int ticks) {
      this.entityData.set(FALL_TIME_TICKS, ticks);
   }

   public int getJumpTicksRemaining() {
      return (Integer)this.entityData.get(JUMP_TICKS_REMAINING);
   }

   public void setJumpTicksRemaining(int ticks) {
      this.entityData.set(JUMP_TICKS_REMAINING, ticks);
   }

   public int getGlideTransitionTicks() {
      return (Integer)this.entityData.get(GLIDE_TRANSITION_TICKS);
   }

   public void setGlideTransitionTicks(int ticks) {
      this.entityData.set(GLIDE_TRANSITION_TICKS, ticks);
   }

   public boolean isJumpImpulseApplied() {
      return (Boolean)this.entityData.get(JUMP_IMPULSE_APPLIED);
   }

   public void setJumpImpulseApplied(boolean applied) {
      this.entityData.set(JUMP_IMPULSE_APPLIED, applied);
   }

   public boolean isSwim() {
      return (Boolean)this.entityData.get(IS_SWIMMING);
   }

   public void setSwim(boolean applied) {
      this.entityData.set(IS_SWIMMING, applied);
   }

   public boolean isDolphinLeaping() {
      return (Boolean)this.entityData.get(IS_DOLPHIN_LEAPING);
   }

   public void setDolphinLeaping(boolean leaping) {
      this.entityData.set(IS_DOLPHIN_LEAPING, leaping);
   }

   public void startDolphinLeap() {
      this.setDolphinLeaping(true);
      Vec3 currentVel = this.getDeltaMovement();
      float yawRad = (float)Math.toRadians((double)this.getYRot());
      double forwardX = -Math.sin((double)yawRad) * 3.0 * 0.15 * 1.3F;
      double forwardZ = Math.cos((double)yawRad) * 3.0 * 0.15 * 1.3F;
      if (!this.isVehicle() || this.level().isClientSide) {
         this.setDeltaMovement(forwardX, 0.7F, forwardZ);
      }

      if (this.level().isClientSide && this.isVehicle()) {
         ModNetwork.sendToServer(new ServerboundDolphinLeapPacket(true));
      }
   }

   public void endDolphinLeap(boolean inWater) {
      this.setDolphinLeaping(false);
      if (inWater) {
         Vec3 currentVel = this.getDeltaMovement();
         if (!this.isVehicle() || this.level().isClientSide) {
            this.setDeltaMovement(currentVel.x * 0.7, -0.3, currentVel.z * 0.7);
         }

         this.diveCooldown = 10;
      }

      if (this.level().isClientSide && this.isVehicle()) {
         ModNetwork.sendToServer(new ServerboundDolphinLeapPacket(false));
      }
   }

   private void handleDolphinLeapTravel(Vec3 pTravelVector) {
      Player passenger = null;
      if (this.getControllingPassenger() instanceof Player p) {
         passenger = p;
      }

      Vec3 currentVel = this.getDeltaMovement();
      double newY = currentVel.y - 0.05F;
      double newX = currentVel.x;
      double newZ = currentVel.z;
      if (passenger != null) {
         float forward = passenger.zza;
         float strafe = passenger.xxa;
         if (forward != 0.0F || strafe != 0.0F) {
            float movementAngle = (float)Math.toDegrees(Math.atan2((double)(-strafe), (double)forward));
            float cameraYaw = passenger.getYRot();
            float targetYaw = cameraYaw + movementAngle;
            this.setYRot(this.rotateTowards(this.getYRot(), targetYaw, 3.0F));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
         }
      }

      if (!this.isVehicle() || this.level().isClientSide) {
         newX *= 0.98F;
         newZ *= 0.98F;
         Vec3 newVelocity = new Vec3(newX, newY, newZ).add(this.getLookAngle().normalize().scale(0.005F));
         this.setDeltaMovement(newVelocity);
         this.move(MoverType.SELF, this.getDeltaMovement());
      }

      double dx = this.getX() - this.xo;
      double dz = this.getZ() - this.zo;
      float distMoved = (float)Math.sqrt(dx * dx + dz * dz) * 4.0F;
      if (distMoved > 1.0F) {
         distMoved = 1.0F;
      }

      this.walkAnimation.update(distMoved, 0.4F);
   }

   private boolean canDolphinLeap() {
      if (!this.isSwim()) {
         return false;
      } else if (this.isDolphinLeaping()) {
         return false;
      } else if (this.diveCooldown > 0) {
         return false;
      } else {
         Vec3 velocity = this.getDeltaMovement();
         double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
         if (horizontalSpeed < 0.1F && !this.isAutoPilotActive()) {
            return false;
         } else {
            BlockPos headPos = BlockPos.containing(this.getX(), this.getEyeY() + 0.5, this.getZ());
            return this.level().getBlockState(headPos).isAir();
         }
      }
   }

   private boolean shouldAutoPilotDolphinLeap() {
      float yawRad = (float)Math.toRadians((double)this.getYRot());
      double checkDistance = 3.0;

      for (int i = 1; i <= 3; i++) {
         double checkX = this.getX() + -Math.sin((double)yawRad) * (double)i;
         double checkZ = this.getZ() + Math.cos((double)yawRad) * (double)i;
         BlockPos surfacePos = BlockPos.containing(checkX, this.getY() + 1.0, checkZ);
         if (!this.level().getBlockState(surfacePos).isAir() && this.level().getBlockState(surfacePos).isSolid()) {
            return true;
         }

         BlockPos waterSurfacePos = BlockPos.containing(checkX, this.getY() + 0.5, checkZ);
         if (!this.level().getBlockState(waterSurfacePos).isAir() && !this.level().getFluidState(waterSurfacePos).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public boolean isUsingJumpToGlide() {
      return (Boolean)this.entityData.get(USING_JUMP_TO_GLIDE);
   }

   public void setUsingJumpToGlide(boolean usingJumpToGlide) {
      this.entityData.set(USING_JUMP_TO_GLIDE, usingJumpToGlide);
   }

   public boolean isGlideLanding() {
      return (Boolean)this.entityData.get(IS_GLIDE_LANDING);
   }

   public void setGlideLanding(boolean landing) {
      this.entityData.set(IS_GLIDE_LANDING, landing);
   }

   public int getGlideLandTicksRemaining() {
      return (Integer)this.entityData.get(GLIDE_LAND_TICKS_REMAINING);
   }

   public void setGlideLandTicksRemaining(int ticks) {
      this.entityData.set(GLIDE_LAND_TICKS_REMAINING, ticks);
   }

   public boolean isClimbing() {
      return (Boolean)this.entityData.get(IS_CLIMBING);
   }

   public void setClimbing(boolean climbing) {
      this.entityData.set(IS_CLIMBING, climbing);
   }

   public float getClimbWallYaw() {
      return (Float)this.entityData.get(CLIMB_WALL_YAW);
   }

   public void setClimbWallYaw(float yaw) {
      this.entityData.set(CLIMB_WALL_YAW, yaw);
   }

   public int getClimbDirection() {
      return (Integer)this.entityData.get(CLIMB_DIRECTION);
   }

   public void setClimbDirection(int direction) {
      this.entityData.set(CLIMB_DIRECTION, direction);
   }

   public float getClimbInputX() {
      return (Float)this.entityData.get(CLIMB_INPUT_X);
   }

   public void setClimbInputX(float inputX) {
      this.entityData.set(CLIMB_INPUT_X, inputX);
   }

   public float getClimbInputY() {
      return (Float)this.entityData.get(CLIMB_INPUT_Y);
   }

   public void setClimbInputY(float inputY) {
      this.entityData.set(CLIMB_INPUT_Y, inputY);
   }

   public boolean isStartClimbing() {
      return (Boolean)this.entityData.get(IS_START_CLIMBING);
   }

   public void setStartClimbing(boolean startClimbing) {
      this.entityData.set(IS_START_CLIMBING, startClimbing);
   }

   public int getStartClimbTicksRemaining() {
      return (Integer)this.entityData.get(START_CLIMB_TICKS_REMAINING);
   }

   public void setStartClimbTicksRemaining(int ticks) {
      this.entityData.set(START_CLIMB_TICKS_REMAINING, ticks);
   }

   public boolean isLedgeCresting() {
      return (Boolean)this.entityData.get(IS_LEDGE_CRESTING);
   }

   public void setLedgeCresting(boolean cresting) {
      this.entityData.set(IS_LEDGE_CRESTING, cresting);
   }

   public int getLedgeCrestTicksRemaining() {
      return (Integer)this.entityData.get(LEDGE_CREST_TICKS_REMAINING);
   }

   public void setLedgeCrestTicksRemaining(int ticks) {
      this.entityData.set(LEDGE_CREST_TICKS_REMAINING, ticks);
   }

   public boolean isClimbJumping() {
      return (Boolean)this.entityData.get(IS_CLIMB_JUMPING);
   }

   public void setClimbJumping(boolean jumping) {
      this.entityData.set(IS_CLIMB_JUMPING, jumping);
   }

   public int getClimbJumpTicksRemaining() {
      return (Integer)this.entityData.get(CLIMB_JUMP_TICKS_REMAINING);
   }

   public void setClimbJumpTicksRemaining(int ticks) {
      this.entityData.set(CLIMB_JUMP_TICKS_REMAINING, ticks);
   }

   public boolean isLeaping() {
      return (Boolean)this.entityData.get(IS_LEAPING);
   }

   public void setLeaping(boolean leaping) {
      this.entityData.set(IS_LEAPING, leaping);
   }

   public int getLeapTicksRemaining() {
      return (Integer)this.entityData.get(LEAP_TICKS_REMAINING);
   }

   public void setLeapTicksRemaining(int ticks) {
      this.entityData.set(LEAP_TICKS_REMAINING, ticks);
   }

   public boolean tryStartClimbing(float movementYaw) {
      if (!this.isClimbing() && !this.isStartClimbing()) {
         boolean cancellingLedgeCrest = this.isLedgeCresting();
         if (cancellingLedgeCrest || !this.onGround() && this.getAerialState() == 0) {
            if (!this.horizontalCollision && !cancellingLedgeCrest) {
               return false;
            } else {
               float wallYaw = this.normalizeAngle(movementYaw + 180.0F);
               float angleDiff = Math.abs(this.normalizeAngle(movementYaw - wallYaw));
               if (angleDiff > 165.0F && angleDiff < 195.0F) {
                  this.startClimbing(wallYaw);
                  return true;
               } else {
                  return false;
               }
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public void startClimbing(float wallYaw) {
      float detectedWallYaw = this.detectWallNormal();
      if (detectedWallYaw != Float.MAX_VALUE) {
         double centerX = this.getX();
         double entityY = this.getY();
         double centerZ = this.getZ();
         float checkDistance = this.getBbWidth() / 2.0F + 0.3F;
         double wallCheckX = centerX - Math.sin(Math.toRadians((double)detectedWallYaw)) * (double)checkDistance;
         double wallCheckZ = centerZ + Math.cos(Math.toRadians((double)detectedWallYaw)) * (double)checkDistance;
         BlockPos wallCheckY0 = BlockPos.containing(wallCheckX, entityY, wallCheckZ);
         BlockPos wallCheckY1 = BlockPos.containing(wallCheckX, entityY + 1.0, wallCheckZ);
         BlockPos wallCheckY2 = BlockPos.containing(wallCheckX, entityY + 2.0, wallCheckZ);
         BlockPos entityCheckPos = BlockPos.containing(centerX, entityY + 2.0, centerZ);
         if (this.isSolidFullBlock(wallCheckY0)
            && this.isSolidFullBlock(wallCheckY1)
            && this.isSolidFullBlock(wallCheckY2)
            && this.level().getBlockState(entityCheckPos).isAir()) {
            this.setStartClimbing(true);
            if (this.isLedgeCresting()) {
               this.setLedgeCresting(false);
               this.setLedgeCrestTicksRemaining(0);
            }

            this.setStartClimbTicksRemaining(15);
            this.setClimbWallYaw(detectedWallYaw);
            this.setClimbDirection(0);
            this.setClimbInputX(0.0F);
            this.setClimbInputY(0.0F);
            this.setDeltaMovement(Vec3.ZERO);
            float faceWallYaw = this.normalizeAngle(detectedWallYaw);
            this.setYRot(faceWallYaw);
            this.yRotO = faceWallYaw;
            this.yBodyRot = faceWallYaw;
            this.yBodyRotO = faceWallYaw;
            this.yHeadRot = faceWallYaw;
            this.yHeadRotO = faceWallYaw;
            this.snapToWall(detectedWallYaw);
            if (this.level().isClientSide && this.isVehicle()) {
               ModNetwork.sendToServer(new ServerboundClimbPacket(detectedWallYaw, true));
            }
         }
      }
   }

   private boolean isSolidFullBlock(BlockPos pos) {
      BlockState state = this.level().getBlockState(pos);
      if (state.isAir()) {
         return false;
      } else {
         VoxelShape collisionShape = state.getCollisionShape(this.level(), pos);
         return collisionShape.equals(Shapes.block());
      }
   }

   private float detectWallNormal(double distance) {
      double centerX = this.getX();
      double centerY = this.getY() + (double)(this.getBbHeight() / 2.0F);
      double centerZ = this.getZ();
      if (this.isClimbableWall(BlockPos.containing(centerX, centerY, centerZ - distance))) {
         return 180.0F;
      } else if (this.isClimbableWall(BlockPos.containing(centerX, centerY, centerZ + distance))) {
         return 0.0F;
      } else if (this.isClimbableWall(BlockPos.containing(centerX - distance, centerY, centerZ))) {
         return 90.0F;
      } else {
         return this.isClimbableWall(BlockPos.containing(centerX + distance, centerY, centerZ)) ? -90.0F : Float.MAX_VALUE;
      }
   }

   private boolean isFacingClimbableWall(double distance) {
      Vec3 look = this.getLookAngle();
      double checkX = this.getX() + look.x * distance;
      double centerY = this.getY() + (double)(this.getBbHeight() / 2.0F);
      double checkZ = this.getZ() + look.z * distance;
      return this.isClimbableWall(BlockPos.containing(checkX, centerY, checkZ));
   }

   private float detectWallNormal() {
      return this.detectWallNormal((double)(this.getBbWidth() / 2.0F + 0.2F));
   }

   private boolean isWallSolidForFullEntityHeight(double x, double z) {
      double height = (double)this.getBbHeight();
      double footY = this.getY();

      for (double yOff = 0.05; yOff < height; yOff++) {
         if (!this.isSolidFullBlock(BlockPos.containing(x, footY + yOff, z))) {
            return false;
         }
      }

      return this.isSolidFullBlock(BlockPos.containing(x, footY + height - 0.05, z));
   }

   private boolean isClimbableWall(BlockPos wallPos) {
      if (!this.isSolidFullBlock(wallPos)) {
         return false;
      } else {
         BlockPos abovePos = wallPos.above();
         return this.isSolidFullBlock(abovePos);
      }
   }

   private void snapToWall(float wallYaw) {
   }

   public void stopClimbing() {
      if (this.level().isClientSide && this.isVehicle()) {
         ModNetwork.sendToServer(new ServerboundClimbPacket(0.0F, false));
      }

      this.setClimbing(false);
      this.setStartClimbing(false);
      this.setStartClimbTicksRemaining(0);
      this.setClimbDirection(0);
      this.setClimbInputX(0.0F);
      this.setClimbInputY(0.0F);
      this.climbCooldown = 20;
   }

   private boolean hasWallAtLookAhead(int direction) {
      float wallYaw = this.getClimbWallYaw();
      float entityYaw = this.normalizeAngle(wallYaw);
      double offsetX = 0.0;
      double offsetY = 0.0;
      double offsetZ = 0.0;
      switch (direction) {
         case 1:
            offsetY = 0.5;
            break;
         case 2:
            offsetY = -0.5;
            break;
         case 3:
            float leftYaw = this.normalizeAngle(entityYaw + 90.0F);
            offsetX = -Math.sin(Math.toRadians((double)leftYaw)) * 0.5;
            offsetZ = Math.cos(Math.toRadians((double)leftYaw)) * 0.5;
            break;
         case 4:
            float rightYaw = this.normalizeAngle(entityYaw - 90.0F);
            offsetX = -Math.sin(Math.toRadians((double)rightYaw)) * 0.5;
            offsetZ = Math.cos(Math.toRadians((double)rightYaw)) * 0.5;
      }

      double wallFwdX = -Math.sin(Math.toRadians((double)entityYaw));
      double wallFwdZ = Math.cos(Math.toRadians((double)entityYaw));
      double wallCheckX = this.getX() + wallFwdX * ((double)(this.getBbWidth() / 2.0F) + 0.3) + offsetX;
      double wallCheckZ = this.getZ() + wallFwdZ * ((double)(this.getBbWidth() / 2.0F) + 0.3) + offsetZ;
      if (direction != 3 && direction != 4) {
         double wallCheckY = this.getY() + (double)(this.getBbHeight() / 2.0F) + offsetY;
         BlockPos wallCheckPos = BlockPos.containing(wallCheckX, wallCheckY, wallCheckZ);
         boolean hasWall = this.isSolidFullBlock(wallCheckPos);
         if (!hasWall) {
            return false;
         } else {
            BlockPos obstacleCheckPos = BlockPos.containing(wallCheckX - wallFwdX, wallCheckY, wallCheckZ - wallFwdZ);
            return !this.isSolidFullBlock(obstacleCheckPos);
         }
      } else {
         double height = (double)this.getBbHeight();
         double footY = this.getY();
         List<Double> yOffsets = new ArrayList<>();

         for (double yOff = 0.05; yOff < height; yOff++) {
            yOffsets.add(yOff);
         }

         yOffsets.add(height - 0.05);

         for (double yOff : yOffsets) {
            BlockPos wallCheckPos = BlockPos.containing(wallCheckX, footY + yOff, wallCheckZ);
            if (this.isSolidFullBlock(wallCheckPos)) {
               BlockPos obstacleCheckPos = BlockPos.containing(wallCheckX - wallFwdX, footY + yOff, wallCheckZ - wallFwdZ);
               if (!this.isSolidFullBlock(obstacleCheckPos)) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   private boolean hasWallAtFootLevel(int direction) {
      if (direction != 3 && direction != 4) {
         return true;
      } else {
         float wallYaw = this.getClimbWallYaw();
         float entityYaw = this.normalizeAngle(wallYaw);
         float strafeYaw = this.normalizeAngle(direction == 3 ? entityYaw + 90.0F : entityYaw - 90.0F);
         double offsetX = -Math.sin(Math.toRadians((double)strafeYaw)) * 0.5;
         double offsetZ = Math.cos(Math.toRadians((double)strafeYaw)) * 0.5;
         double wallFwdX = -Math.sin(Math.toRadians((double)entityYaw));
         double wallFwdZ = Math.cos(Math.toRadians((double)entityYaw));
         double wallCheckX = this.getX() + wallFwdX * ((double)(this.getBbWidth() / 2.0F) + 0.3) + offsetX;
         double wallCheckZ = this.getZ() + wallFwdZ * ((double)(this.getBbWidth() / 2.0F) + 0.3) + offsetZ;
         BlockPos footPos = BlockPos.containing(wallCheckX, this.getY() + 0.05, wallCheckZ);
         return this.isSolidFullBlock(footPos);
      }
   }

   private boolean tryTransitionWallCorner(int direction) {
      if (direction != 3 && direction != 4) {
         return false;
      } else {
         float wallYaw = this.getClimbWallYaw();
         float newWallYaw = this.normalizeAngle(direction == 4 ? wallYaw - 90.0F : wallYaw + 90.0F);
         double halfWidth = (double)this.getBbWidth() / 2.0;
         double checkDist = halfWidth + 0.25;
         double newFwdX = -Math.sin(Math.toRadians((double)newWallYaw));
         double newFwdZ = Math.cos(Math.toRadians((double)newWallYaw));
         double wallFwdX = -Math.sin(Math.toRadians((double)wallYaw));
         double wallFwdZ = Math.cos(Math.toRadians((double)wallYaw));
         double checkY = this.getY() + (double)this.getBbHeight();
         double p1x = this.getX() + newFwdX * checkDist;
         double p1z = this.getZ() + newFwdZ * checkDist;
         BlockPos p1Block = BlockPos.containing(p1x, checkY, p1z);
         boolean p1hit = this.isWallSolidForFullEntityHeight(p1x, p1z);
         if (p1hit) {
            this.applyWallTransition(newWallYaw);
            return true;
         } else {
            double stepBack = halfWidth + 0.5;
            double p2x = p1x - wallFwdX * stepBack;
            double p2z = p1z - wallFwdZ * stepBack;
            BlockPos p2Block = BlockPos.containing(p2x, checkY, p2z);
            boolean p2hit = this.isWallSolidForFullEntityHeight(p2x, p2z);
            double disp2 = ((double)p2Block.getX() + 0.5 - this.getX()) * newFwdX + ((double)p2Block.getZ() + 0.5 - this.getZ()) * newFwdZ;
            if (p2hit && disp2 >= halfWidth + 0.3) {
               this.applyWallTransition(newWallYaw);
               return true;
            } else {
               return false;
            }
         }
      }
   }

   private void applyWallTransition(float newWallYaw) {
      this.setClimbWallYaw(newWallYaw);
      this.setYRot(newWallYaw);
      this.yBodyRot = newWallYaw;
      this.yHeadRot = newWallYaw;
   }

   private boolean tryInwardCornerTransition(int direction) {
      if (direction != 3 && direction != 4) {
         return false;
      } else {
         float wallYaw = this.getClimbWallYaw();
         float newWallYaw = this.normalizeAngle(direction == 4 ? wallYaw + 90.0F : wallYaw - 90.0F);
         double halfWidth = (double)this.getBbWidth() / 2.0;
         double wallFwdX = -Math.sin(Math.toRadians((double)wallYaw));
         double wallFwdZ = Math.cos(Math.toRadians((double)wallYaw));
         double newFwdX = -Math.sin(Math.toRadians((double)newWallYaw));
         double newFwdZ = Math.cos(Math.toRadians((double)newWallYaw));
         double checkY = this.getY() + (double)this.getBbHeight() / 2.0;
         BlockPos wallBlock = BlockPos.containing(this.getX() + wallFwdX * (halfWidth + 0.3), checkY, this.getZ() + wallFwdZ * (halfWidth + 0.3));
         double wallCheckX = this.getX() + wallFwdX * (halfWidth + 0.3);
         double wallCheckZ = this.getZ() + wallFwdZ * (halfWidth + 0.3);
         if (!this.isWallSolidForFullEntityHeight(wallCheckX, wallCheckZ)) {
            return false;
         } else {
            double newEntityX;
            double newEntityZ;
            if (Math.abs(newFwdX) > 0.5) {
               double blockFaceX = newFwdX > 0.0 ? (double)wallBlock.getX() : (double)(wallBlock.getX() + 1);
               newEntityX = blockFaceX - newFwdX * halfWidth;
               newEntityZ = this.getZ();
            } else {
               double blockFaceZ = newFwdZ > 0.0 ? (double)wallBlock.getZ() : (double)(wallBlock.getZ() + 1);
               newEntityX = this.getX();
               newEntityZ = blockFaceZ - newFwdZ * halfWidth;
            }

            double bodyHeight = (double)this.getBbHeight();
            double footY = this.getY();

            for (double yOff = 0.05; yOff < bodyHeight; yOff++) {
               if (this.isSolidFullBlock(BlockPos.containing(newEntityX, footY + yOff, newEntityZ))) {
                  return false;
               }
            }

            if (this.isSolidFullBlock(BlockPos.containing(newEntityX, footY + bodyHeight - 0.05, newEntityZ))) {
               return false;
            } else {
               this.applyWallTransition(newWallYaw);
               if (Math.abs(newFwdX) > 0.5) {
                  double blockFaceX = newFwdX > 0.0 ? (double)wallBlock.getX() : (double)(wallBlock.getX() + 1);
                  this.setPos(blockFaceX - newFwdX * halfWidth, this.getY(), this.getZ());
               } else {
                  double blockFaceZ = newFwdZ > 0.0 ? (double)wallBlock.getZ() : (double)(wallBlock.getZ() + 1);
                  this.setPos(this.getX(), this.getY(), blockFaceZ - newFwdZ * halfWidth);
               }

               return true;
            }
         }
      }
   }

   public void startInstantStop() {
      if (!this.isInstantStopping()
         && !this.isInstantStarting()
         && !this.isPivoting()
         && this.getMountState() != 0
         && this.getMountStateCooldown() <= 0
         && this.getAerialState() == 0
         && !this.isClimbing()
         && !this.isLedgeCresting()) {
         int currentState = this.getMountState();
         this.entityData.set(INSTANT_STOP_SOURCE_STATE, currentState);
         this.setInstantStopping(true);
         this.setMountStateCooldown(20);
         int duration = currentState == 2 ? 42 : 30;
         this.setInstantStopTicksRemaining(duration);
         this.setMountState(0);
         this.setHasMomentum(false);
         this.lastMovementYaw = this.getYRot();
      }
   }

   public void startInstantMaxSpeed() {
      if (!this.isInstantStopping()
         && !this.isInstantStarting()
         && !this.isPivoting()
         && this.getMountStateCooldown() <= 0
         && this.getAerialState() == 0
         && !this.isGlideLanding()
         && !this.isClimbing()
         && !this.isLedgeCresting()) {
         this.setMountStateCooldown(20);
         this.setInstantStarting(true);
         this.setInstantStartTicksRemaining(7);
         ModNetwork.sendToClientsTracking(new ArborixOneShotAnimationPacket(this.getId(), ArborixEntity.OneShotAnimation.INSTANT_START), this);
         Vec3 velocity = this.position().subtract(this.xo, this.yo, this.zo);
         this.instantStartInitialSpeed = (float)Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
         this.setCallRideTicks(30);
         this.setMountState(2);
         this.setHasMomentum(true);
         this.lastMovementYaw = this.getYRot();
      }
   }

   private boolean canLedgeCrest() {
      float wallYaw = this.getClimbWallYaw();
      double forwardX = -Math.sin(Math.toRadians((double)wallYaw));
      double forwardZ = Math.cos(Math.toRadians((double)wallYaw));
      double checkDistance = (double)(this.getBbWidth() / 2.0F) + 0.3;
      double entityX = this.getX();
      double entityFeetY = this.getY();
      double entityZ = this.getZ();
      if (!this.level().getBlockState(BlockPos.containing(entityX, entityFeetY + 3.5, entityZ)).isAir()) {
         return false;
      } else {
         for (int blocksAbove = 3; blocksAbove >= 2; blocksAbove--) {
            double ledgeY = entityFeetY + (double)blocksAbove;
            double wallCheckX = entityX + forwardX * checkDistance;
            double wallCheckZ = entityZ + forwardZ * checkDistance;
            BlockPos wallPosAtLedge = BlockPos.containing(wallCheckX, ledgeY, wallCheckZ);
            boolean wallEndsHere = this.level().getBlockState(wallPosAtLedge).isAir();
            boolean hasSufficientHeadroom = this.level().getBlockState(wallPosAtLedge.above()).isAir();
            if (wallEndsHere && hasSufficientHeadroom) {
               BlockPos groundPos = wallPosAtLedge.below();
               boolean hasGround = !this.level().getBlockState(groundPos).isAir();
               if (hasGround) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public void startLedgeCrest() {
      this.setLedgeCresting(true);
      this.setLedgeCrestTicksRemaining(24);
      this.stopClimbing();
      this.setAerialState(0);
      this.setFallTimeTicks(0);
      this.setDeltaMovement(0.0, 0.39F, 0.0);
      if (this.level().isClientSide && this.isVehicle()) {
         ModNetwork.sendToServer(new ServerboundLedgeCrestPacket());
      }
   }

   private void tickLedgeCrest() {
      int ticksRemaining = this.getLedgeCrestTicksRemaining();
      if (ticksRemaining > 0) {
         this.setLedgeCrestTicksRemaining(ticksRemaining - 1);
         ticksRemaining--;
      }

      if (ticksRemaining <= 0) {
         this.setLedgeCresting(false);
         this.setLedgeCrestTicksRemaining(0);
         if (this.getControllingPassenger() instanceof Player passenger) {
            float forward = passenger.zza;
            if (forward > 0.0F) {
               float wallYaw = this.getClimbWallYaw();
               if (wallYaw != 0.0F && this.isWallNearby(wallYaw)) {
                  this.startClimbing(wallYaw);
                  return;
               }
            }
         }

         if (this.onGround()) {
            this.setAerialState(0);
            this.setFallTimeTicks(0);
         }

         this.setAerialState(0);
         this.setFallTimeTicks(0);
      }

      if (this.onGround() && ticksRemaining < 2) {
         this.setLedgeCresting(false);
         this.setLedgeCrestTicksRemaining(0);
         this.setAerialState(0);
         this.setFallTimeTicks(0);
      } else {
         int ticksPassed = 24 - ticksRemaining;
         if (this.getControllingPassenger() instanceof Player passengerx) {
            float forward = passengerx.zza;
            boolean shouldCancel = false;
            if (ticksPassed > 10) {
               shouldCancel = forward > 0.0F && this.horizontalCollision;
            }

            if (shouldCancel) {
               float wallYaw = this.getClimbWallYaw();
               if (wallYaw != 0.0F) {
                  this.startClimbing(wallYaw);
                  return;
               }
            }
         }

         if (!this.isVehicle() || this.level().isClientSide) {
            if (ticksPassed < 10) {
               Vec3 currentVel = this.getDeltaMovement();
               this.setDeltaMovement(currentVel.x, 0.39F, currentVel.z);
            }

            if (ticksPassed == 10) {
               float entityYaw = this.getYRot();
               double forwardX = -Math.sin(Math.toRadians((double)entityYaw)) * 0.15F;
               double forwardZ = Math.cos(Math.toRadians((double)entityYaw)) * 0.15F;
               Vec3 currentVel = this.getDeltaMovement();
               this.setDeltaMovement(currentVel.x + forwardX, 0.0, currentVel.z + forwardZ);
            }

            if (ticksRemaining <= 2) {
               this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            }
         }
      }
   }

   private boolean isWallNearby(float wallYaw) {
      double centerX = this.getX();
      double centerY = this.getY() + 1.0;
      double centerZ = this.getZ();
      float checkDistance = this.getBbWidth() / 2.0F + 0.5F;
      double wallCheckX = centerX - Math.sin(Math.toRadians((double)wallYaw)) * (double)checkDistance;
      double wallCheckZ = centerZ + Math.cos(Math.toRadians((double)wallYaw)) * (double)checkDistance;
      BlockPos wallCheckPos = BlockPos.containing(wallCheckX, centerY, wallCheckZ);
      return !this.level().getBlockState(wallCheckPos).isAir();
   }

   private boolean isWallNearby(float checkYaw, double distance) {
      double checkX = this.getX() - Math.sin(Math.toRadians((double)checkYaw)) * distance;
      double checkZ = this.getZ() + Math.cos(Math.toRadians((double)checkYaw)) * distance;
      BlockPos posFeet = BlockPos.containing(checkX, this.getY(), checkZ);
      BlockPos posHead = BlockPos.containing(checkX, this.getY() + 1.0, checkZ);
      return this.level().getBlockState(posFeet).isSolid() || this.level().getBlockState(posHead).isSolid();
   }

   private void tickStartClimb() {
      int ticksRemaining = this.getStartClimbTicksRemaining();
      if (ticksRemaining > 0) {
         this.setStartClimbTicksRemaining(ticksRemaining - 1);
         ticksRemaining--;
      }

      int ticksPassed = 15 - ticksRemaining;
      float wallYaw = this.getClimbWallYaw();
      this.snapToWall(wallYaw);
      float faceWallYaw = this.normalizeAngle(wallYaw);
      this.setYRot(faceWallYaw);
      this.yBodyRot = faceWallYaw;
      this.yHeadRot = faceWallYaw;
      this.move(MoverType.SELF, new Vec3(0.0, 0.1F, 0.0));
      if (ticksRemaining <= 0) {
         this.setStartClimbing(false);
         this.setStartClimbTicksRemaining(0);
         this.setClimbing(true);
      }
   }

   private boolean isNearGroundForClimbExit() {
      if (this.onGround()) {
         return true;
      } else {
         BlockPos currentPos = this.blockPosition();
         BlockPos belowPos = currentPos.below();
         return !this.level().getBlockState(belowPos).isAir();
      }
   }

   private void tickAerialState() {
      int currentState = this.getAerialState();
      switch (currentState) {
         case 0:
            this.tickGroundState();
            break;
         case 1:
            this.tickJumpState();
            break;
         case 2:
            this.tickFallState();
            break;
         case 3:
            this.tickGlideTransitionState();
            break;
         case 4:
            this.tickGlideState();
      }
   }

   private void tickGroundState() {
      if (!this.onGround() && !this.isInWater()) {
         int fallTime = this.getFallTimeTicks() + 1;
         this.setFallTimeTicks(fallTime);
         if (fallTime >= 20) {
            this.setAerialState(2);
         }
      } else {
         this.setFallTimeTicks(0);
      }
   }

   private void tickJumpState() {
      int ticksRemaining = this.getJumpTicksRemaining();
      int ticksPassed = 30 - ticksRemaining;
      if (ticksPassed == 10 && !this.isJumpImpulseApplied()) {
         Vec3 currentVel = this.getDeltaMovement();
         this.setDeltaMovement(currentVel.x, 2.0, currentVel.z);
         this.setJumpImpulseApplied(true);
      }

      if (this.isJumpImpulseApplied() && this.onGround() && ticksPassed > 13) {
         this.resetToGroundState();
      } else {
         if (ticksRemaining > 0) {
            this.setJumpTicksRemaining(ticksRemaining - 1);
         } else {
            this.setAerialState(2);
         }
      }
   }

   private void tickFallState() {
      if (this.onGround()) {
         this.resetToGroundState();
      } else {
         BlockPos belowPos = this.blockPosition().below();
         BlockState belowState = this.level().getBlockState(belowPos);
         boolean isSolidGround = !belowState.isAir() && belowState.getFluidState().isEmpty();
         boolean hasCollision = !belowState.getCollisionShape(this.level(), belowPos).isEmpty();
         if (isSolidGround && hasCollision) {
            this.resetToGroundState();
            this.setPos(this.getX(), (double)belowPos.getY() + 1.0, this.getZ());
         }

         if (this.isSwim()) {
            this.resetToGroundState();
         } else {
            this.setFallTimeTicks(this.getFallTimeTicks() + 1);
         }
      }
   }

   private void tickGlideTransitionState() {
      int ticksRemaining = this.getGlideTransitionTicks();
      if (ticksRemaining > 0) {
         this.setGlideTransitionTicks(ticksRemaining - 1);
      } else {
         this.setAerialState(4);
      }

      if (this.onGround()) {
         this.resetToGroundState();
      }
   }

   private void tickGlideState() {
      if (this.onGround()) {
         this.startGlideLanding();
         this.resetToGroundState();
      } else {
         if (this.getDeltaMovement().y <= 0.01) {
            BlockPos belowPos = this.blockPosition().below();
            BlockState belowState = this.level().getBlockState(belowPos);
            boolean isSolidGround = !belowState.isAir() && belowState.getFluidState().isEmpty();
            boolean hasCollision = !belowState.getCollisionShape(this.level(), belowPos).isEmpty();
            if (isSolidGround && hasCollision) {
               this.startGlideLanding();
               this.resetToGroundState();
               this.setPos(this.getX(), (double)belowPos.getY() + 1.0, this.getZ());
            }
         }
      }
   }

   private void resetToGroundState() {
      this.setAerialState(0);
      this.setFallTimeTicks(0);
      this.setJumpTicksRemaining(0);
      this.setGlideTransitionTicks(0);
      this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(2.0F);
      this.setJumpImpulseApplied(false);
      this.setUsingJumpToGlide(false);
   }

   public boolean canGlide() {
      int state = this.getAerialState();
      if (state != 2) {
         return false;
      } else {
         BlockPos currentPos = this.blockPosition();

         for (int i = 1; i <= 3; i++) {
            BlockPos checkPos = currentPos.below(i);
            if (!this.level().getBlockState(checkPos).isAir()) {
               return false;
            }
         }

         return true;
      }
   }

   public boolean canJump() {
      return this.getAerialState() == 0 && this.onGround();
   }

   public void handleGlideInput() {
      if (!this.isPivoting()) {
         if (!this.isGlideLanding()) {
            if (!this.isInstantStopping() && !this.isInstantStarting()) {
               if (this.isClimbing()) {
                  this.startClimbJump();
               } else {
                  int currentState = this.getAerialState();
                  if (currentState == 0 && this.onGround()) {
                     this.startJump();
                  } else if ((currentState == 1 || this.isLeaping()) && this.canGlideFromJump()) {
                     this.startJumpToGlideTransition();
                  } else if (currentState == 2 && this.canGlide()) {
                     this.startGlideTransition();
                  }
               }
            }
         }
      }
   }

   private void startJump() {
      this.setAerialState(1);
      this.setJumpTicksRemaining(30);
      this.setFallTimeTicks(0);
      this.setJumpImpulseApplied(false);
   }

   public void startLeap() {
      this.setLeaping(true);
      this.setLeapTicksRemaining(30);
      this.setJumpImpulseApplied(false);
      this.setAerialState(1);
      this.setFallTimeTicks(0);
   }

   public void startClimbJump() {
      float wallYaw = this.getClimbWallYaw();
      this.stopClimbing();
      this.setClimbJumping(true);
      this.setClimbJumpTicksRemaining(30);
      this.setJumpImpulseApplied(false);
      this.setAerialState(1);
      this.setFallTimeTicks(0);
      this.setClimbWallYaw(wallYaw);
   }

   private void tickLeap() {
      if (this.isLeaping()) {
         int ticksRemaining = this.getLeapTicksRemaining();
         if (this.isJumpImpulseApplied() && this.onGround() && ticksRemaining <= 20) {
            this.setLeaping(false);
            this.setLeapTicksRemaining(0);
            this.resetToGroundState();
         } else {
            if (ticksRemaining > 0) {
               this.setLeapTicksRemaining(ticksRemaining - 1);
            } else {
               this.setLeaping(false);
               this.setLeapTicksRemaining(0);
               if (!this.isSwim() && !this.onGround()) {
                  this.setAerialState(2);
               } else {
                  this.setAerialState(0);
               }
            }
         }
      }
   }

   private void tickClimbJump() {
      int ticksRemaining = this.getClimbJumpTicksRemaining();
      if (ticksRemaining > 0) {
         this.setClimbJumpTicksRemaining(ticksRemaining - 1);
         ticksRemaining--;
      }

      int ticksPassed = 30 - ticksRemaining;
      if (ticksPassed >= 10 && ticksPassed <= 20) {
         float rotationProgress = (float)(ticksPassed - 10) / 10.0F;
         float wallYaw = this.getClimbWallYaw();
         float delta = -180.0F;
         float currentYaw = this.normalizeAngle(wallYaw + delta * rotationProgress);
         this.setYRot(currentYaw);
         this.yBodyRot = currentYaw;
         this.yHeadRot = currentYaw;
      }

      if (ticksRemaining <= 0) {
         this.setClimbJumping(false);
         this.setClimbJumpTicksRemaining(0);
         if (!this.onGround() && !this.isSwim()) {
            this.setAerialState(2);
            this.setFallTimeTicks(0);
         } else {
            this.setAerialState(0);
         }
      }
   }

   public void handleLeapTravel(Vec3 pTravelVector) {
      int ticksRemaining = this.getLeapTicksRemaining();
      int ticksPassed = 30 - ticksRemaining;
      if (ticksPassed >= 5) {
         super.travel(new Vec3(0.0, pTravelVector.y, 0.0));
      } else {
         this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.0, 1.0));
      }

      if (ticksPassed == 5 && !this.isJumpImpulseApplied()) {
         float yaw = this.getYRot();
         double forwardX = -Math.sin(Math.toRadians((double)yaw)) * 1.5;
         double forwardZ = Math.cos(Math.toRadians((double)yaw)) * 1.5;
         this.setDeltaMovement(forwardX, 0.5, forwardZ);
         this.setJumpImpulseApplied(true);
      }
   }

   public void handleClimbJumpTravel(Vec3 pTravelVector) {
      int ticksRemaining = this.getClimbJumpTicksRemaining();
      int ticksPassed = 30 - ticksRemaining;
      if (ticksPassed < 10) {
         float wallYaw = this.getClimbWallYaw();
         double pushToWall = 0.01;
         this.setDeltaMovement(-Math.sin(Math.toRadians((double)wallYaw)) * pushToWall, 0.0, Math.cos(Math.toRadians((double)wallYaw)) * pushToWall);
      } else {
         super.travel(new Vec3(0.0, pTravelVector.y, 0.0));
      }

      if (ticksPassed == 10 && !this.isJumpImpulseApplied()) {
         float wallYaw = this.getClimbWallYaw();
         float backwardYaw = this.normalizeAngle(wallYaw + 180.0F);
         double backwardX = -Math.sin(Math.toRadians((double)backwardYaw)) * 1.0;
         double backwardZ = Math.cos(Math.toRadians((double)backwardYaw)) * 1.0;
         this.setDeltaMovement(backwardX, 1.5, backwardZ);
         this.setJumpImpulseApplied(true);
      }
   }

   private void startGlideTransition() {
      this.setAerialState(3);
      this.setGlideTransitionTicks(30);
      this.setUsingJumpToGlide(false);
   }

   private void startJumpToGlideTransition() {
      int prevState = this.getAerialState();
      boolean wasLeaping = this.isLeaping();
      if (this.isClimbJumping()) {
         this.setClimbJumping(false);
         this.setClimbJumpTicksRemaining(0);
      }

      if (this.isLeaping()) {
         this.setLeaping(false);
         this.setLeapTicksRemaining(0);
      }

      this.setJumpTicksRemaining(0);
      this.setAerialState(3);
      this.setGlideTransitionTicks(30);
      this.setUsingJumpToGlide(true);
   }

   private boolean canGlideFromJump() {
      int ticksRemaining;
      int totalTicks;
      if (this.isClimbJumping()) {
         ticksRemaining = this.getClimbJumpTicksRemaining();
         totalTicks = 30;
      } else if (this.isLeaping()) {
         ticksRemaining = this.getLeapTicksRemaining();
         totalTicks = 30;
      } else {
         ticksRemaining = this.getJumpTicksRemaining();
         totalTicks = 30;
      }

      int ticksPassed = totalTicks - ticksRemaining;
      if (!this.isLeaping()) {
         if (ticksPassed < 17) {
            return false;
         }
      } else if (ticksPassed < 9) {
         return false;
      }

      BlockPos currentPos = this.blockPosition();

      for (int i = 1; i <= 3; i++) {
         BlockPos checkPos = currentPos.below(i);
         if (!this.level().getBlockState(checkPos).isAir()) {
            return false;
         }
      }

      return true;
   }

   public boolean shouldApplyGlidePhysics() {
      int state = this.getAerialState();
      if (state == 4) {
         return true;
      } else if (state == 3) {
         int ticksRemaining = this.getGlideTransitionTicks();
         int ticksPassed = 30 - ticksRemaining;
         return ticksPassed >= 10;
      } else {
         return false;
      }
   }

   public boolean causeFallDamage(float pFallDistance, float pMultiplier, DamageSource pSource) {
      return false;
   }

   public int getAutoPilotMode() {
      return (Integer)this.entityData.get(AUTO_PILOT_MODE);
   }

   public void setAutoPilotMode(int mode) {
      this.entityData.set(AUTO_PILOT_MODE, mode);
   }

   public BlockPos getAutoPilotTarget() {
      return (BlockPos)this.entityData.get(AUTO_PILOT_TARGET);
   }

   public void setAutoPilotTarget(BlockPos pos) {
      this.entityData.set(AUTO_PILOT_TARGET, pos);
   }

   public boolean isAutoPilotActive() {
      return this.getAutoPilotMode() > 0;
   }

   public void setLocationTarget(BlockPos target) {
      if (!this.level().isClientSide) {
         this.getNavigation().moveTo((double)target.getX() + 0.5, (double)target.getY(), (double)target.getZ() + 0.5, 1.0);
      }

      this.setAutoPilotTarget(target);
      this.setAutoPilotMode(1);
      this.setHasMomentum(true);
      this.autoPilotPaused = false;
      this.ticksSinceLastPlayerInput = 0;
      this.areaCheckStartPos = this.position();
      this.areaCheckTicks = 0;
   }

   public void cancelAutoPilot() {
      if (!this.level().isClientSide) {
         this.getNavigation().stop();
      }

      this.stopLooking();
      this.entityData.set(AUTO_PILOT_TARGET_ENTITY_ID, -1);
      this.setAutoPilotMode(0);
      this.autoPilotPaused = false;
      this.ticksSinceLastPlayerInput = 0;
      this.sendMessageToRider("§e" + this.getName().getString() + " comes to a stop, awaiting your command.");
   }

   private void sendMessageToRider(String message) {
      if (!this.level().isClientSide && this.getFirstPassenger() instanceof Player player) {
         player.sendSystemMessage(Component.literal(message));
      }
   }

   private boolean hasArrivedAtTarget() {
      if (this.getAutoPilotMode() != 1) {
         return false;
      } else {
         BlockPos target = this.getAutoPilotTarget();
         double distanceSq = this.distanceToSqr((double)target.getX() + 0.5, this.getY(), (double)target.getZ() + 0.5);
         return distanceSq < 9.0;
      }
   }

   private float getYawToTarget() {
      BlockPos target = this.getAutoPilotTarget();
      double dx = (double)target.getX() + 0.5 - this.getX();
      double dz = (double)target.getZ() + 0.5 - this.getZ();
      return (float)Math.toDegrees(Math.atan2(-dx, dz));
   }

   private void handleAutoPilotMovement(Vec3 pTravelVector) {
      if (this.hasArrivedAtTarget()) {
         this.setMountState(0);
         this.lastMovementYaw = this.getYRot();
         this.cancelAutoPilot();
         this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.getMountSpeedMultiplier());
         super.travel(new Vec3(0.0, pTravelVector.y, 1.0));
      } else {
         BlockPos target = this.getAutoPilotTarget();
         double dx = (double)target.getX() + 0.5 - this.getX();
         double dz = (double)target.getZ() + 0.5 - this.getZ();
         float targetYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
         this.setYRot(this.rotateTowards(this.getYRot(), targetYaw, 8.0F));
         this.yRotO = this.getYRot();
         this.yBodyRot = this.getYRot();
         this.yHeadRot = this.getYRot();
         this.lastMovementYaw = this.getYRot();
         this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.getMountSpeedMultiplier());
         super.travel(new Vec3(0.0, pTravelVector.y, 1.0));
      }
   }

   public boolean handleSprintPress() {
      int state = this.getMountState();
      boolean momentum = this.hasMomentum();
      if (this.isSwim()) {
         return false;
      } else if (state != 0 || !momentum && !this.isAutoPilotActive()) {
         return false;
      } else {
         this.stopMovement();
         this.setMountStateCooldown(10);
         this.setStopCooldown(10);
         return true;
      }
   }

   private float getMountSpeedMultiplier() {
      return switch (this.getMountState()) {
         case 0 -> 0.25F;
         case 1 -> 1.0F;
         case 2 -> 1.25F;
         default -> 0.25F;
      };
   }

   public void travel(Vec3 pTravelVector) {
      boolean wasOnGround = this.onGround();
      if (!this.handlePriorityTravelStates(pTravelVector)) {
         if (!this.isVehicle() && (Float)this.entityData.get(AI_FORWARD) == 0.0F && (Float)this.entityData.get(AI_STRAFE) == 0.0F) {
            this.handleStandardAI(pTravelVector, wasOnGround);
         } else {
            this.handleControlledTravel(pTravelVector, wasOnGround);
         }
      }
   }

   private boolean handlePriorityTravelStates(Vec3 pTravelVector) {
      if (this.isDolphinLeaping()) {
         this.handleDolphinLeapTravel(pTravelVector);
         return true;
      } else if (this.isSwim() && this.isInWater()) {
         this.handleSwimmingTravel(pTravelVector);
         return true;
      } else if (!this.isSwim() && this.isInWater()) {
         this.handleShallowWaterTravel(pTravelVector);
         return true;
      } else if (this.isLedgeCresting()) {
         Vec3 currentVel = this.getDeltaMovement();
         double newY = currentVel.y - 0.04;
         this.setDeltaMovement(currentVel.x, newY, currentVel.z);
         this.move(MoverType.SELF, this.getDeltaMovement());
         return true;
      } else if (this.isStartClimbing()) {
         this.setDeltaMovement(Vec3.ZERO);
         this.move(MoverType.SELF, Vec3.ZERO);
         return true;
      } else if (this.isLeaping()) {
         this.handleLeapTravel(pTravelVector);
         return true;
      } else if (this.isClimbJumping()) {
         this.handleClimbJumpTravel(pTravelVector);
         return true;
      } else if (this.isClimbing()) {
         this.handleClimbingTravel(pTravelVector);
         return true;
      } else {
         int aerialState = this.getAerialState();
         if (aerialState != 0 && aerialState != 5) {
            this.handleAerialTravel(pTravelVector);
            return true;
         } else {
            return false;
         }
      }
   }

   private void handleStandardAI(Vec3 pTravelVector, boolean wasOnGround) {
      super.travel(Vec3.ZERO);
      if (!this.checkAndStartLeap(wasOnGround)) {
         this.checkAutoStepDown(wasOnGround);
      }
   }

   private void handleControlledTravel(Vec3 pTravelVector, boolean wasOnGround) {
      float forward = 0.0F;
      float strafe = 0.0F;
      boolean hasInput = false;
      boolean isAutoPilotConfigured = this.isAutoPilotActive();
      boolean isAutoPilotDriving = false;
      Player passenger = null;
      if (this.getControllingPassenger() instanceof Player p) {
         passenger = p;
      }

      if (passenger != null) {
         forward = passenger.zza;
         strafe = passenger.xxa;
         hasInput = forward != 0.0F || strafe != 0.0F;
         if (hasInput && this.getStopCooldown() <= 0) {
            float movementAngle = (float)Math.toDegrees(Math.atan2((double)(-strafe), (double)forward));
            float cameraYaw = passenger.getYRot();
            this.lastMovementYaw = cameraYaw + movementAngle;
            if (isAutoPilotConfigured && !this.autoPilotPaused) {
               this.autoPilotPaused = true;
               this.ticksSinceLastPlayerInput = 0;
            } else if (isAutoPilotConfigured) {
               this.ticksSinceLastPlayerInput = 0;
            }
         } else if (this.autoPilotPaused) {
            this.ticksSinceLastPlayerInput++;
            if (this.ticksSinceLastPlayerInput >= 20) {
               this.autoPilotPaused = false;
               this.ticksSinceLastPlayerInput = 0;
            }
         }
      }

      if (!hasInput && isAutoPilotConfigured && !this.autoPilotPaused) {
         float apForward = (Float)this.entityData.get(AUTO_PILOT_FORWARD);
         float apStrafe = (Float)this.entityData.get(AUTO_PILOT_STRAFE);
         if (apForward != 0.0F || apStrafe != 0.0F) {
            forward = apForward;
            strafe = apStrafe;
            hasInput = true;
            isAutoPilotDriving = true;
            this.lastMovementYaw = this.getDesiredYaw();
         }
      }

      if (passenger == null) {
         float apForward = (Float)this.entityData.get(AI_FORWARD);
         float apStrafe = (Float)this.entityData.get(AI_STRAFE);
         if (apForward != 0.0F || apStrafe != 0.0F) {
            forward = apForward;
            strafe = apStrafe;
            hasInput = true;
            isAutoPilotDriving = true;
            this.lastMovementYaw = this.getDesiredYaw();
         }
      }

      if (this.isGlideLanding()) {
         this.performGlideLandingPhysics(pTravelVector);
      } else if (!this.isInstantStopping() && !this.isInstantStarting() || !this.isVehicle() && this.level().isClientSide) {
         if (!this.isPivoting() || !this.isVehicle() && this.level().isClientSide) {
            boolean hasControlInput = hasInput || !this.level().isClientSide && this.getDesiredYaw() != 0.0F || isAutoPilotDriving && forward != 0.0F;
            if (hasControlInput) {
               this.processActiveMovement(pTravelVector, wasOnGround, forward, strafe, isAutoPilotDriving, passenger);
            } else if (this.hasMomentum()) {
               this.processMomentumCoasting(pTravelVector, wasOnGround);
            } else {
               super.travel(new Vec3(0.0, pTravelVector.y, 0.0));
            }
         } else {
            this.performPivotPhysics(pTravelVector);
         }
      } else {
         if (this.isInstantStopping()) {
            this.performInstantStopPhysics(pTravelVector);
         } else {
            this.performInstantStartPhysics(pTravelVector);
         }
      }
   }

   private void performGlideLandingPhysics(Vec3 pTravelVector) {
      this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.0F);
      super.travel(new Vec3(0.0, pTravelVector.y, 0.0));
      float currentYaw = this.getYRot();
      double moveX = -Math.sin(Math.toRadians((double)currentYaw)) * 1.0 * 0.1;
      double moveZ = Math.cos(Math.toRadians((double)currentYaw)) * 1.0 * 0.1;
      this.setDeltaMovement(this.getDeltaMovement().add(moveX, 0.0, moveZ));
   }

   private void performPivotPhysics(Vec3 pTravelVector) {
      float pivotSpeed = this.getPivotMovementSpeed();
      this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * Math.abs(pivotSpeed));
      super.travel(new Vec3(0.0, pTravelVector.y, 0.0));
      if (pivotSpeed != 0.0F) {
         float targetYaw = this.getPivotTargetYaw();
         double moveX = -Math.sin(Math.toRadians((double)targetYaw)) * (double)pivotSpeed * 0.1;
         double moveZ = Math.cos(Math.toRadians((double)targetYaw)) * (double)pivotSpeed * 0.1;
         double directionSign = (double)Math.signum(pivotSpeed);
         double lookAheadDist = (double)this.getBbWidth() / 2.0 + 0.5;
         double lookAheadX = -Math.sin(Math.toRadians((double)targetYaw)) * directionSign * lookAheadDist;
         double lookAheadZ = Math.cos(Math.toRadians((double)targetYaw)) * directionSign * lookAheadDist;
         BlockPos checkPos = BlockPos.containing(this.getX() + lookAheadX, this.getY(), this.getZ() + lookAheadZ);
         boolean block1Empty = this.level().getBlockState(checkPos.below()).getCollisionShape(this.level(), checkPos.below()).isEmpty();
         boolean block2Empty = this.level().getBlockState(checkPos.below(2)).getCollisionShape(this.level(), checkPos.below(2)).isEmpty();
         if (block1Empty && block2Empty) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
         } else {
            this.setDeltaMovement(this.getDeltaMovement().add(moveX, 0.0, moveZ));
         }
      }
   }

   private void processActiveMovement(Vec3 pTravelVector, boolean wasOnGround, float forward, float strafe, boolean isAutoPilot, Player passenger) {
      float targetYaw = this.lastMovementYaw;
      float currentYaw = this.getYRot();
      if (forward > 0.0F && !this.isClimbing() && !this.isClimbJumping() && this.getAerialState() == 0 && this.climbCooldown == 0) {
         boolean startClimb = false;
         float confirmedWallYaw = Float.MAX_VALUE;
         if (this.level().isClientSide && passenger != null && !isAutoPilot) {
            float wallNormalYaw = this.detectWallNormal();
            if (wallNormalYaw != Float.MAX_VALUE) {
               float nx = -((float)Math.sin((double)((wallNormalYaw + 180.0F) * (float) (Math.PI / 180.0))));
               float nz = (float)Math.cos((double)((wallNormalYaw + 180.0F) * (float) (Math.PI / 180.0)));
               float playerYaw = passenger.getYRot();
               float px = -((float)Math.sin((double)(playerYaw * (float) (Math.PI / 180.0))));
               float pz = (float)Math.cos((double)(playerYaw * (float) (Math.PI / 180.0)));
               float dotProduct = px * nx + pz * nz;
               if (Mth.abs(dotProduct) > 0.9F) {
                  startClimb = true;
                  confirmedWallYaw = wallNormalYaw;
               }
            }
         } else if ((isAutoPilot || passenger == null) && forward > 0.0F && this.isFacingClimbableWall(1.0)) {
            float detectedWallYaw = this.detectWallNormal();
            if (detectedWallYaw != Float.MAX_VALUE) {
               startClimb = true;
               confirmedWallYaw = detectedWallYaw;
            }
         }

         if (startClimb && confirmedWallYaw != Float.MAX_VALUE && (this.isVehicle() || !this.level().isClientSide)) {
            this.startClimbing(confirmedWallYaw);
         }
      }

      if (!this.level().isClientSide) {
         targetYaw = this.getDesiredYaw();
      }

      if (!this.hasMomentum() && this.getStopCooldown() <= 0) {
         if (this.level().isClientSide && this.isVehicle()) {
            ModNetwork.sendToServer(new ArborixMovementInputPacket(true));
         } else if (!this.level().isClientSide) {
            this.setHasMomentum(true);
         }
      }

      if (this.needsPivot(targetYaw) && !this.isPivoting() && this.getPivotAnimationTicksRemaining() == 0 && this.rideCallPivotCooldown <= 0) {
         this.startPivot(targetYaw);
         this.setHasMomentum(true);
      }

      boolean shouldBlockRotation = this.isPivoting() || this.needsPivot(targetYaw) && this.getPivotAnimationTicksRemaining() == 0;
      if (!shouldBlockRotation) {
         float turnSpeed = 10.0F;
         float newYaw = this.rotateTowards(currentYaw, targetYaw, turnSpeed);
         this.setYRot(newYaw);
         this.yBodyRot = newYaw;
         this.yHeadRot = newYaw;
      }

      this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.getMountSpeedMultiplier());
      if (isAutoPilot) {
         super.travel(new Vec3((double)strafe, pTravelVector.y, (double)forward));
      } else {
         super.travel(new Vec3(0.0, pTravelVector.y, 1.0));
      }

      if (!this.checkAndStartLeap(wasOnGround)) {
         this.checkAutoStepDown(wasOnGround);
      }
   }

   private void processMomentumCoasting(Vec3 pTravelVector, boolean wasOnGround) {
      if (this.level().isClientSide) {
         this.setDesiredYaw(0.0F);
      }

      if (!this.isPivoting()) {
         this.setYRot(this.rotateTowards(this.getYRot(), this.lastMovementYaw, 8.0F));
         this.yBodyRot = this.getYRot();
         this.yHeadRot = this.getYRot();
      }

      this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.getMountSpeedMultiplier());
      super.travel(new Vec3(0.0, pTravelVector.y, 1.0));
      if (!this.checkAndStartLeap(wasOnGround)) {
         this.checkAutoStepDown(wasOnGround);
      }
   }

   private boolean checkAndStartLeap(boolean wasOnGround) {
      if (!wasOnGround) {
         return false;
      } else if (this.onGround()) {
         return false;
      } else if (this.getDeltaMovement().y > 0.0) {
         return false;
      } else if (!this.isLeaping() && !this.isClimbing() && !this.isClimbJumping() && !this.isPivoting()) {
         int aerialState = this.getAerialState();
         if (aerialState != 0) {
            return false;
         } else {
            AABB aabb = this.getBoundingBox();
            Vec3 checkDownVec = new Vec3(0.0, -3.0, 0.0);
            List<VoxelShape> collisions = new ArrayList<>();

            for (VoxelShape shape : this.level().getBlockCollisions(this, aabb.expandTowards(checkDownVec))) {
               collisions.add(shape);
            }

            Vec3 allowedMovement = Entity.collideBoundingBox(this, checkDownVec, aabb, this.level(), collisions);
            if (allowedMovement.y <= checkDownVec.y) {
               this.startLeap();
               if (this.level().isClientSide && this.isVehicle()) {
                  ModNetwork.sendToServer(new ServerboundLeapPacket());
               }

               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private void checkAutoStepDown(boolean wasOnGround) {
      if (wasOnGround && !this.onGround() && this.getDeltaMovement().y <= 0.0) {
         double maxStepDown = 1.2;
         Vec3 stepDownVec = new Vec3(0.0, -maxStepDown, 0.0);
         AABB aabb = this.getBoundingBox();
         List<VoxelShape> collisions = new ArrayList<>();

         for (VoxelShape shape : this.level().getBlockCollisions(this, aabb.expandTowards(stepDownVec))) {
            collisions.add(shape);
         }

         Vec3 allowedMovement = Entity.collideBoundingBox(this, stepDownVec, aabb, this.level(), collisions);
         if (allowedMovement.y > stepDownVec.y) {
            this.move(MoverType.SELF, new Vec3(0.0, allowedMovement.y, 0.0));
            this.setOnGround(true);
            this.resetFallDistance();
            this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.0, 1.0));
         }
      }
   }

   private float normalizeAngle(float angle) {
      while (angle > 180.0F) {
         angle -= 360.0F;
      }

      while (angle < -180.0F) {
         angle += 360.0F;
      }

      return angle;
   }

   private float rotateTowards(float current, float target, float maxDelta) {
      float delta = target - current;

      while (delta > 180.0F) {
         delta -= 360.0F;
      }

      while (delta < -180.0F) {
         delta += 360.0F;
      }

      if (delta > maxDelta) {
         delta = maxDelta;
      }

      if (delta < -maxDelta) {
         delta = -maxDelta;
      }

      return current + delta;
   }

   public void handleAerialTravel(Vec3 pTravelVector) {
      int aerialState = this.getAerialState();
      Player passenger = null;
      if (this.getControllingPassenger() instanceof Player p) {
         passenger = p;
      }

      if (aerialState == 1) {
         super.travel(new Vec3(0.0, pTravelVector.y, 0.0));
      } else if (aerialState == 2) {
         this.handleFallingTravel(pTravelVector, passenger);
      } else if (aerialState == 3 || aerialState == 4) {
         this.handleGlideTravel(pTravelVector, passenger);
      }
   }

   private void handleFallingTravel(Vec3 pTravelVector, Player passenger) {
      if (this.hasMomentum()) {
         this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.getMountSpeedMultiplier() * 0.5F);
         super.travel(new Vec3(0.0, pTravelVector.y, 1.0));
      } else {
         super.travel(pTravelVector);
      }
   }

   private void handleGlideTravel(Vec3 pTravelVector, Player passenger) {
      boolean applyGlidePhysics = this.shouldApplyGlidePhysics();
      if (applyGlidePhysics) {
         Vec3 currentVel = this.getDeltaMovement();
         double standardGlideY = currentVel.y;
         if (standardGlideY < 0.0) {
            standardGlideY = Math.max(currentVel.y, -0.120000005F);
         }

         standardGlideY -= 0.006F;
         double newY = standardGlideY;
         float targetYaw = this.getYRot();
         if (passenger != null) {
            float forward = passenger.zza;
            float strafe = passenger.xxa;
            if (forward != 0.0F || strafe != 0.0F) {
               float movementAngle = (float)Math.toDegrees(Math.atan2((double)(-strafe), (double)forward));
               float cameraYaw = passenger.getYRot();
               targetYaw = cameraYaw + movementAngle;
               this.setYRot(this.rotateTowards(this.getYRot(), targetYaw, 3.0F));
               this.yBodyRot = this.getYRot();
               this.yHeadRot = this.getYRot();
            }
         }

         this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 2.5F);
         float yawRad = (float)Math.toRadians((double)this.getYRot());
         double moveX = -Math.sin((double)yawRad) * 2.5 * 0.3;
         double moveZ = Math.cos((double)yawRad) * 2.5 * 0.3;
         if (this.horizontalCollision) {
            moveX = 0.0;
            moveZ = 0.0;
         }

         if (this.getAerialState() == 3) {
            int ticksRemaining = this.getGlideTransitionTicks();
            int ticksPassed = 30 - ticksRemaining;
            float progress = (float)ticksPassed / 30.0F;
            double initialPopVelocity = 0.4;
            float smoothProgress = progress * progress * (3.0F - 2.0F * progress);
            newY = initialPopVelocity + (standardGlideY - initialPopVelocity) * (double)smoothProgress;
         }

         this.setDeltaMovement(moveX, newY, moveZ);
         super.travel(new Vec3(0.0, 0.0, 0.0));
      } else {
         this.handleFallingTravel(pTravelVector, passenger);
      }
   }

   public void handleClimbingTravel(Vec3 pTravelVector) {
      Player passenger = null;
      if (this.getControllingPassenger() instanceof Player p) {
         passenger = p;
      }

      int climbDir = 0;
      float climbSpeed = 0.0F;
      float inputX = 0.0F;
      float inputY = 0.0F;
      float forward = 0.0F;
      float strafe = 0.0F;
      boolean hasInput = false;
      if (passenger != null) {
         forward = passenger.zza;
         strafe = passenger.xxa;
         hasInput = forward != 0.0F || strafe != 0.0F;
         if (hasInput && this.isAutoPilotActive() && !this.autoPilotPaused) {
            this.autoPilotPaused = true;
            this.ticksSinceLastPlayerInput = 0;
         } else if (hasInput && this.isAutoPilotActive()) {
            this.ticksSinceLastPlayerInput = 0;
         }

         if (!hasInput && this.isAutoPilotActive() && !this.autoPilotPaused) {
            forward = (Float)this.entityData.get(AUTO_PILOT_FORWARD);
            strafe = (Float)this.entityData.get(AUTO_PILOT_STRAFE);
            hasInput = forward != 0.0F || strafe != 0.0F;
         }
      } else if (this.isAutoPilotActive() && !this.autoPilotPaused) {
         forward = (Float)this.entityData.get(AUTO_PILOT_FORWARD);
         strafe = (Float)this.entityData.get(AUTO_PILOT_STRAFE);
         hasInput = forward != 0.0F || strafe != 0.0F;
      } else {
         forward = (Float)this.entityData.get(AI_FORWARD);
         strafe = (Float)this.entityData.get(AI_STRAFE);
         hasInput = forward != 0.0F || strafe != 0.0F;
      }

      if (this.level().isClientSide) {
         boolean hasRider = this.getControllingPassenger() instanceof Player;
         if (forward > 0.0F) {
            if (hasRider && this.canLedgeCrest()) {
               this.startLedgeCrest();
               return;
            }

            climbDir = 1;
            climbSpeed = 0.45F;
         } else if (forward < 0.0F) {
            climbDir = 2;
            climbSpeed = 0.1F;
            if (hasRider && this.isNearGroundForClimbExit()) {
               this.stopClimbing();
               return;
            }
         } else if (strafe > 0.0F) {
            climbDir = 4;
            climbSpeed = 0.1F;
         } else if (strafe < 0.0F) {
            climbDir = 3;
            climbSpeed = 0.1F;
         }

         switch (climbDir) {
            case 1:
               inputX = 0.0F;
               inputY = 1.0F;
               break;
            case 2:
               inputX = 0.0F;
               inputY = -1.0F;
               break;
            case 3:
               inputX = -1.0F;
               inputY = 0.0F;
               break;
            case 4:
               inputX = 1.0F;
               inputY = 0.0F;
               break;
            default:
               inputX = 0.0F;
               inputY = 0.0F;
         }

         this.setClimbDirection(climbDir);
         this.setClimbInputX(inputX);
         this.setClimbInputY(inputY);
      } else {
         boolean isAutonomous = passenger == null || this.isAutoPilotActive() && !this.autoPilotPaused && !hasInput;
         if (hasInput) {
            if (forward > 0.0F) {
               climbDir = 1;
               climbSpeed = 0.45F;
            } else if (forward < 0.0F) {
               climbDir = 2;
               climbSpeed = 0.1F;
            } else if (strafe > 0.0F) {
               climbDir = 4;
               climbSpeed = 0.1F;
            } else if (strafe < 0.0F) {
               climbDir = 3;
               climbSpeed = 0.1F;
            }

            if (climbDir == 1 && this.canLedgeCrest()) {
               this.startLedgeCrest();
               return;
            }

            if (climbDir == 2 && this.isNearGroundForClimbExit()) {
               this.stopClimbing();
               return;
            }

            if (!this.hasWallInFront()) {
               this.stopClimbing();
               this.setAerialState(2);
               return;
            }

            switch (climbDir) {
               case 1:
                  inputX = 0.0F;
                  inputY = 1.0F;
                  break;
               case 2:
                  inputX = 0.0F;
                  inputY = -1.0F;
                  break;
               case 3:
                  inputX = -1.0F;
                  inputY = 0.0F;
                  break;
               case 4:
                  inputX = 1.0F;
                  inputY = 0.0F;
                  break;
               default:
                  inputX = 0.0F;
                  inputY = 0.0F;
            }

            this.setClimbDirection(climbDir);
            this.setClimbInputX(inputX);
            this.setClimbInputY(inputY);
         } else if (isAutonomous) {
            climbDir = this.getClimbDirection();
            inputX = this.getClimbInputX();
            inputY = this.getClimbInputY();
            if (passenger == null && this.getNavigation().isDone() && climbDir != 2) {
               climbDir = 2;
               inputX = 0.0F;
               inputY = -1.0F;
               this.setClimbDirection(climbDir);
               this.setClimbInputX(inputX);
               this.setClimbInputY(inputY);
            }
            climbSpeed = switch (climbDir) {
               case 1 -> 0.45F;
               case 2 -> 0.1F;
               case 3, 4 -> 0.1F;
               default -> 0.0F;
            };
            if (climbDir == 2 && this.isNearGroundForClimbExit()) {
               this.stopClimbing();
               return;
            }

            if (!this.hasWallInFront()) {
               this.stopClimbing();
               this.setAerialState(2);
               return;
            }
         } else {
            climbDir = 0;
            climbSpeed = 0.0F;
            this.setClimbDirection(0);
            this.setClimbInputX(0.0F);
            this.setClimbInputY(0.0F);
            if (!this.hasWallInFront()) {
               this.stopClimbing();
               this.setAerialState(2);
               return;
            }
         }
      }

      boolean lookAheadBlocked = climbDir != 0 && !this.hasWallAtLookAhead(climbDir);
      boolean hangingInAir = !lookAheadBlocked && (climbDir == 3 || climbDir == 4) && !this.hasWallAtFootLevel(climbDir);
      if (lookAheadBlocked || hangingInAir) {
         boolean cornered = !hangingInAir
            && (climbDir == 3 || climbDir == 4)
            && (this.tryTransitionWallCorner(climbDir) || this.tryInwardCornerTransition(climbDir));
         if (!cornered) {
            climbSpeed = 0.0F;
            if (this.level().isClientSide) {
               this.setClimbDirection(0);
            }
         }
      }

      if (climbSpeed > 0.0F) {
         float wallYaw = this.getClimbWallYaw();
         double moveX = 0.0;
         double moveY = 0.0;
         double moveZ = 0.0;
         switch (climbDir) {
            case 1:
               moveY = (double)climbSpeed;
               break;
            case 2:
               moveY = (double)(-climbSpeed);
               break;
            case 3:
               float leftYaw = this.normalizeAngle(wallYaw + 90.0F);
               moveX = -Math.sin(Math.toRadians((double)leftYaw)) * (double)climbSpeed;
               moveZ = Math.cos(Math.toRadians((double)leftYaw)) * (double)climbSpeed;
               break;
            case 4:
               float rightYaw = this.normalizeAngle(wallYaw - 90.0F);
               moveX = -Math.sin(Math.toRadians((double)rightYaw)) * (double)climbSpeed;
               moveZ = Math.cos(Math.toRadians((double)rightYaw)) * (double)climbSpeed;
         }

         double pushToWall = 0.02;
         moveX += -Math.sin(Math.toRadians((double)wallYaw)) * pushToWall;
         moveZ += Math.cos(Math.toRadians((double)wallYaw)) * pushToWall;
         this.setDeltaMovement(moveX, moveY, moveZ);
      } else {
         float entityYaw = this.getClimbWallYaw();
         double pushToWall = 0.01;
         this.setDeltaMovement(-Math.sin(Math.toRadians((double)entityYaw)) * pushToWall, 0.0, Math.cos(Math.toRadians((double)entityYaw)) * pushToWall);
      }

      double preMoveX = this.getX();
      double preMoveZ = this.getZ();
      this.move(MoverType.SELF, this.getDeltaMovement());
      if (climbSpeed > 0.0F && (climbDir == 3 || climbDir == 4)) {
         float yw = this.getClimbWallYaw();
         double wallFwdX = -Math.sin(Math.toRadians((double)yw));
         double wallFwdZ = Math.cos(Math.toRadians((double)yw));
         double strafeDirX = climbDir == 4 ? wallFwdZ : -wallFwdZ;
         double strafeDirZ = climbDir == 4 ? -wallFwdX : wallFwdX;
         double actualStrafe = (this.getX() - preMoveX) * strafeDirX + (this.getZ() - preMoveZ) * strafeDirZ;
         if (actualStrafe < (double)climbSpeed * 0.3) {
            this.tryInwardCornerTransition(climbDir);
         }
      }

      double dx = this.getX() - this.xo;
      double dy = this.getY() - this.yo;
      double dz = this.getZ() - this.zo;
      float distMoved = (float)Math.sqrt(dx * dx + dy * dy + dz * dz) * 4.0F;
      if (distMoved > 1.0F) {
         distMoved = 1.0F;
      }

      this.walkAnimation.update(distMoved, 0.4F);
      if (this.level().isClientSide() && this.getControllingPassenger() instanceof Player) {
         ModNetwork.sendToServer(new ServerboundClimbSyncPacket(this.getClimbWallYaw(), this.getClimbDirection(), this.getClimbInputX(), this.getClimbInputY()));
      }
   }

   private boolean hasWallInFront() {
      float entityYaw = this.normalizeAngle(this.getClimbWallYaw());
      double checkX = this.getX() - Math.sin(Math.toRadians((double)entityYaw)) * ((double)(this.getBbWidth() / 2.0F) + 0.4);
      double checkZ = this.getZ() + Math.cos(Math.toRadians((double)entityYaw)) * ((double)(this.getBbWidth() / 2.0F) + 0.4);
      return this.isWallSolidForFullEntityHeight(checkX, checkZ);
   }

   public double getPassengersRidingOffset() {
      return !this.isSwim() ? (double)this.getBbHeight() * 0.77 : (double)this.getBbHeight();
   }

   /** 1.20.1's Entity#getMyRidingOffset, which 1.21 replaced with attachment points: players sat 0.35 lower. */
   private static double legacyRidingOffset(Entity passenger) {
      return passenger instanceof Player ? -0.35 : 0.0;
   }

   protected void positionRider(Entity passenger, MoveFunction moveFunc) {
      if (this.hasPassenger(passenger)) {
         double xOffset = 0.0;
         double yOffset = this.getPassengersRidingOffset() + legacyRidingOffset(passenger);
         double zOffset = 0.0;
         if (this.isSwim()) {
            yOffset += 0.5;
         }

         Vec3 offset = new Vec3(xOffset, yOffset, zOffset).yRot(-this.getYRot() * (float) (Math.PI / 180.0) - (float) (Math.PI / 2));
         moveFunc.accept(passenger, this.getX() + offset.x, this.getY() + offset.y, this.getZ() + offset.z);
      }
   }

   private void handleSwimmingTravel(Vec3 pTravelVector) {
      Player passenger = null;
      if (this.getControllingPassenger() instanceof Player p) {
         passenger = p;
      }

      boolean hasInput = false;
      float forward = 0.0F;
      float strafe = 0.0F;
      float verticalInput = 0.0F;
      boolean jumpPressed = false;
      boolean isAutoPilotOrAI = false;
      if (passenger != null) {
         float playerForward = passenger.zza;
         float playerStrafe = passenger.xxa;
         boolean hasPlayerInput = playerForward != 0.0F || playerStrafe != 0.0F;
         if (hasPlayerInput) {
            forward = playerForward;
            strafe = playerStrafe;
            hasInput = true;
            if (this.isAutoPilotActive() && !this.autoPilotPaused) {
               this.autoPilotPaused = true;
               this.ticksSinceLastPlayerInput = 0;
            } else if (this.isAutoPilotActive()) {
               this.ticksSinceLastPlayerInput = 0;
            }
         } else if (this.isAutoPilotActive() && !this.autoPilotPaused) {
            forward = (Float)this.entityData.get(AUTO_PILOT_FORWARD);
            strafe = (Float)this.entityData.get(AUTO_PILOT_STRAFE);
            verticalInput = (Float)this.entityData.get(AUTO_PILOT_VERTICAL);
            hasInput = forward != 0.0F || strafe != 0.0F || verticalInput != 0.0F;
            if (hasInput) {
               isAutoPilotOrAI = true;
            }
         } else if (this.autoPilotPaused) {
            this.ticksSinceLastPlayerInput++;
            if (this.ticksSinceLastPlayerInput >= 20) {
               this.autoPilotPaused = false;
               this.ticksSinceLastPlayerInput = 0;
            }
         }
      } else if (this.isAutoPilotActive() && !this.autoPilotPaused) {
         forward = (Float)this.entityData.get(AUTO_PILOT_FORWARD);
         strafe = (Float)this.entityData.get(AUTO_PILOT_STRAFE);
         verticalInput = (Float)this.entityData.get(AUTO_PILOT_VERTICAL);
         hasInput = forward != 0.0F || strafe != 0.0F || verticalInput != 0.0F;
         if (hasInput) {
            isAutoPilotOrAI = true;
         }
      } else {
         forward = (Float)this.entityData.get(AI_FORWARD);
         strafe = (Float)this.entityData.get(AI_STRAFE);
         verticalInput = (Float)this.entityData.get(AI_VERTICAL);
         hasInput = forward != 0.0F || strafe != 0.0F || verticalInput != 0.0F;
         if (hasInput) {
            isAutoPilotOrAI = true;
         }
      }

      if (passenger != null && !isAutoPilotOrAI && this.level().isClientSide) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.options.keyJump.isDown()) {
            jumpPressed = true;
            verticalInput = 1.0F;
         } else if (mc.options.keySprint.isDown()) {
            verticalInput = -1.0F;
         }
      }

      if (jumpPressed && this.canDolphinLeap()) {
         this.startDolphinLeap();
      } else if (isAutoPilotOrAI && this.canDolphinLeap() && this.shouldAutoPilotDolphinLeap()) {
         this.startDolphinLeap();
      } else {
         if (isAutoPilotOrAI && hasInput) {
            float targetYaw = this.getDesiredYaw();
            this.setYRot(this.rotateTowards(this.getYRot(), targetYaw, 8.0F));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
         } else if (hasInput && passenger != null) {
            float movementAngle = (float)Math.toDegrees(Math.atan2((double)(-strafe), (double)forward));
            float cameraYaw = passenger.getYRot();
            float targetYaw = cameraYaw + movementAngle;
            this.setYRot(this.rotateTowards(this.getYRot(), targetYaw, 8.0F));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
         }

         double moveX = 0.0;
         double moveY = 0.0;
         double moveZ = 0.0;
         if (hasInput) {
            this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 3.0F);
            if (isAutoPilotOrAI) {
               float yawRad = (float)Math.toRadians((double)this.getYRot());
               double horizontalScale = 0.44999999999999996;
               moveX = -Math.sin((double)yawRad) * (double)forward * horizontalScale;
               moveZ = Math.cos((double)yawRad) * (double)forward * horizontalScale;
               if (this.diveCooldown > 0) {
                  moveY = this.getDeltaMovement().y;
               } else if (forward != 0.0F) {
                  moveY = (double)(verticalInput * 3.0F) * 0.1 - 0.01F;
               } else if (hasInput) {
                  moveY = this.getDeltaMovement().y * 0.95F;
               }
            } else {
               float yawRad = (float)Math.toRadians((double)this.getYRot());
               moveX = -Math.sin((double)yawRad) * 3.0 * 0.15;
               moveZ = Math.cos((double)yawRad) * 3.0 * 0.15;
               if (this.diveCooldown > 0) {
                  moveY = verticalInput < 0.0F ? (double)(verticalInput * 3.0F) * 0.1 : this.getDeltaMovement().y;
               } else if (verticalInput != 0.0F) {
                  moveY = (double)(verticalInput * 3.0F) * 0.1;
               } else {
                  moveY = this.getDeltaMovement().y * 0.95F;
               }
            }

            if (this.diveCooldown > 0) {
               this.diveCooldown--;
            }
         } else if (this.diveCooldown > 0) {
            this.diveCooldown--;
            Vec3 currentVel = this.getDeltaMovement();
            moveX = currentVel.x * 0.95F;
            moveY = currentVel.y * 0.95F + -0.01F;
            moveZ = currentVel.z * 0.95F;
         } else {
            Vec3 currentVel = this.getDeltaMovement();
            moveX = currentVel.x * 0.95F;
            moveY = currentVel.y * 0.95F + -0.005F;
            moveZ = currentVel.z * 0.95F;
         }

         this.setDeltaMovement(moveX, moveY, moveZ);
         this.move(MoverType.SELF, this.getDeltaMovement());
         double dx = this.getX() - this.xo;
         double dy = this.getY() - this.yo;
         double dz = this.getZ() - this.zo;
         float distMoved = (float)Math.sqrt(dx * dx + dz * dz) * 4.0F;
         if (distMoved > 1.0F) {
            distMoved = 1.0F;
         }

         this.walkAnimation.update(distMoved, 0.4F);
      }
   }

   private void handleShallowWaterTravel(Vec3 pTravelVector) {
      this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(2.0F);
      Player passenger = null;
      if (this.getControllingPassenger() instanceof Player p) {
         passenger = p;
      }

      boolean hasInput = false;
      float forward = 0.0F;
      float strafe = 0.0F;
      boolean isAutoPilot = false;
      if (passenger != null) {
         float playerForward = passenger.zza;
         float playerStrafe = passenger.xxa;
         boolean hasPlayerInput = playerForward != 0.0F || playerStrafe != 0.0F;
         if (hasPlayerInput) {
            forward = playerForward;
            strafe = playerStrafe;
            hasInput = true;
            if (this.isAutoPilotActive() && !this.autoPilotPaused) {
               this.autoPilotPaused = true;
               this.ticksSinceLastPlayerInput = 0;
            } else if (this.isAutoPilotActive()) {
               this.ticksSinceLastPlayerInput = 0;
            }
         } else if (this.autoPilotPaused) {
            this.ticksSinceLastPlayerInput++;
            if (this.ticksSinceLastPlayerInput >= 20) {
               this.autoPilotPaused = false;
               this.ticksSinceLastPlayerInput = 0;
            }
         }
      }

      if (!hasInput && this.isAutoPilotActive() && !this.autoPilotPaused) {
         forward = (Float)this.entityData.get(AUTO_PILOT_FORWARD);
         strafe = (Float)this.entityData.get(AUTO_PILOT_STRAFE);
         hasInput = forward != 0.0F || strafe != 0.0F;
         isAutoPilot = true;
      }

      if (passenger == null && !isAutoPilot) {
         forward = (Float)this.entityData.get(AI_FORWARD);
         strafe = (Float)this.entityData.get(AI_STRAFE);
         hasInput = forward != 0.0F || strafe != 0.0F;
         isAutoPilot = true;
      }

      if (hasInput || passenger == null) {
         float targetYaw;
         if (passenger != null && hasInput && !isAutoPilot) {
            float movementAngle = (float)Math.toDegrees(Math.atan2((double)(-strafe), (double)forward));
            targetYaw = passenger.getYRot() + movementAngle;
         } else {
            targetYaw = this.getDesiredYaw();
         }

         this.setYRot(this.rotateTowards(this.getYRot(), targetYaw, 8.0F));
         this.yBodyRot = this.getYRot();
         this.yHeadRot = this.getYRot();
      }

      if (hasInput) {
         float combinedSpeed = 3.0F * this.getMountSpeedMultiplier();
         this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED) * combinedSpeed);
         float yawRad = (float)Math.toRadians((double)this.getYRot());
         double moveX = -Math.sin((double)yawRad) * (double)combinedSpeed * 0.15;
         double moveZ = Math.cos((double)yawRad) * (double)combinedSpeed * 0.15;
         double moveY = -0.05F;
         this.move(MoverType.SELF, new Vec3(moveX, 0.0, moveZ));
         this.move(MoverType.SELF, new Vec3(0.0, moveY, 0.0));
         this.setDeltaMovement(moveX, moveY, moveZ);
      } else {
         Vec3 currentVel = this.getDeltaMovement();
         double idleSink = -0.05F;
         this.move(MoverType.SELF, new Vec3(currentVel.x * 0.8, idleSink, currentVel.z * 0.8));
         this.setDeltaMovement(currentVel.x * 0.8, idleSink, currentVel.z * 0.8);
      }

      double dx = this.getX() - this.xo;
      double dz = this.getZ() - this.zo;
      float distMoved = (float)Math.sqrt(dx * dx + dz * dz) * 4.0F;
      if (distMoved > 1.0F) {
         distMoved = 1.0F;
      }

      this.walkAnimation.update(distMoved, 0.4F);
   }

   public boolean onClimbable() {
      return false;
   }

   public void setAiInputs(float forward, float strafe, float vertical) {
      this.entityData.set(AI_FORWARD, forward);
      this.entityData.set(AI_STRAFE, strafe);
      this.entityData.set(AI_VERTICAL, vertical);
   }

   public void resetAiInputs() {
      this.entityData.set(AI_FORWARD, 0.0F);
      this.entityData.set(AI_STRAFE, 0.0F);
      this.entityData.set(AI_VERTICAL, 0.0F);
   }

   public boolean startRiding(Entity pVehicle) {
      this.getNavigation().stop();
      this.rideCallPivotCooldown = 10;
      return super.startRiding(pVehicle);
   }

   private void teleportToOwner() {
      LivingEntity owner = this.getOwner();
      if (owner != null && owner.level() == this.level()) {
         for (int i = 0; i < 10; i++) {
            int x = this.random.nextInt(5) - 2;
            int z = this.random.nextInt(5) - 2;
            BlockPos ownerPos = owner.blockPosition();
            BlockPos potentialPos = ownerPos.offset(x, 0, z);
            if (this.level().isLoaded(potentialPos)) {
               BlockPos groundPos = potentialPos.below();
               BlockState groundState = this.level().getBlockState(groundPos);
               if (groundState.entityCanStandOn(this.level(), groundPos, this)
                  && this.level().isEmptyBlock(potentialPos)
                  && this.level().isEmptyBlock(potentialPos.above())) {
                  this.teleportTo((double)potentialPos.getX() + 0.5, (double)potentialPos.getY(), (double)potentialPos.getZ() + 0.5);
                  this.getNavigation().stop();
                  this.setDeltaMovement(Vec3.ZERO);
                  return;
               }
            }
         }
      }
   }

   public boolean hurt(DamageSource pSource, float pAmount) {
      if (pSource.is(DamageTypes.GENERIC_KILL)) {
         return super.hurt(pSource, pAmount);
      } else if (!this.isTame()) {
         return super.hurt(pSource, pAmount);
      } else if (this.level().isClientSide) {
         return false;
      } else {
         this.animateHurt(0.0F);
         boolean hurt = pSource.is(DamageTypes.MOB_ATTACK);
         if (hurt) {
            this.absorbDamage(pAmount, pSource);
         }

         return hurt;
      }
   }

   public boolean absorbDamage(float amount, DamageSource source) {
      float current = this.getDismountGauge();
      float newVal = current + amount;
      this.level().broadcastEntityEvent(this, (byte)29);
      if (newVal >= 50.0F) {
         this.forceDismountAndStun(source.getDirectEntity());
         this.setDismountGauge(0.0F);
         return true;
      } else {
         this.setDismountGauge(newVal);
         return false;
      }
   }

   public void forceDismountAndStun(@Nullable Entity attacker) {
      this.ejectPassengers();
      if (!this.level().isClientSide) {
         if (attacker != null) {
            Vec3 toAttacker = attacker.position().subtract(this.position()).normalize();
            float yRotRad = (float)Math.toRadians((double)this.yBodyRot);
            Vec3 rightVector = new Vec3(Math.cos((double)yRotRad), 0.0, Math.sin((double)yRotRad)).normalize();
            double dot = rightVector.dot(toAttacker);
            this.setRightStagger(dot < 0.0);
         } else {
            this.setRightStagger(this.random.nextBoolean());
         }

         this.setStaggered(true);
      }
   }

   public void die(DamageSource pCause) {
      if (!this.level().isClientSide && this.isTame()) {
         UUID ownerUUID = this.getOwnerUUID();
         if (ownerUUID != null) {
            MinecraftServer server = this.level().getServer();
            if (server != null) {
               PetOwnershipSavedData.get(server).clearOwnedArborix(ownerUUID, this.getUUID());
            }
         }
      }

      super.die(pCause);
   }

   public void tame(Player pPlayer) {
      super.tame(pPlayer);
      if (!this.level().isClientSide) {
         MinecraftServer server = this.level().getServer();
         if (server != null) {
            PetOwnershipSavedData.get(server).setOwnedArborix(pPlayer.getUUID(), this.getUUID());
         }

         CompoundTag playerData = pPlayer.getPersistentData();
         playerData.putString("ArborixLastDim", this.level().dimension().location().toString());
         playerData.putLong("ArborixLastPos", this.blockPosition().asLong());
      }
   }

   public boolean isOwnerCalling() {
      return this.ownerCalling;
   }

   public void setOwnerCalling(boolean calling) {
      this.ownerCalling = calling;
   }

   public float getClimbGradientX() {
      return this.climbGradientX;
   }

   public float getClimbGradientY() {
      return this.climbGradientY;
   }

   public void handleClientOneShotAnimation(ArborixEntity.OneShotAnimation animation) {
      if (animation == ArborixEntity.OneShotAnimation.CALL_ANSWER) {
         this.callAnswerAnimation.start(this.tickCount);
      } else if (animation == ArborixEntity.OneShotAnimation.CALL_RIDE_MOUNT1) {
         this.callRideMount1Animation.start(this.tickCount);
      } else if (animation == ArborixEntity.OneShotAnimation.CALL_RIDE_MOUNT2) {
         this.callRideMount2Animation.start(this.tickCount);
      } else if (animation == ArborixEntity.OneShotAnimation.MOUNT_STATE_CHANGE) {
         this.mountStateChangeAnimation.start(this.tickCount);
      } else if (animation == ArborixEntity.OneShotAnimation.MOUNT_STATE_CHANGE2) {
         this.mountStateChange2Animation.start(this.tickCount);
      } else if (animation == ArborixEntity.OneShotAnimation.INSTANT_START) {
         this.instantStartAnimation.start(this.tickCount);
      }
   }

   protected float nextStep() {
      switch (this.getMountState()) {
         case 0:
            return this.moveDist + 0.9F;
         case 1:
            return this.moveDist + 2.5F;
         case 2:
            return this.moveDist + 4.5F;
         default:
            return super.nextStep();
      }
   }

   protected void playStepSound(BlockPos pPos, BlockState pState) {
      super.playStepSound(pPos, pState);
      if (!this.level().isClientSide() && this.getMountState() > 0) {
         boolean isSprinting = this.getMountState() == 2;
         Vec3 offset = new Vec3(0.0, -0.1, -0.6);
         this.spawnGroundEffects(this.position(), offset, 1.2F, 0, 1, 0, Vec3.ZERO, 1.0F, 1.0F);
      }
   }

   public int getCallRideTicks() {
      return (Integer)this.entityData.get(CALL_RIDE_TICKS);
   }

   public void setCallRideTicks(int ticks) {
      this.entityData.set(CALL_RIDE_TICKS, ticks);
   }

   public float getCallRideMount2Gradient() {
      return this.callRideMount2Gradient;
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

   public ArborixEntity.BehaviorState getBehaviorState() {
      return ArborixEntity.BehaviorState.byId((Integer)this.entityData.get(BEHAVIOR_STATE));
   }

   public void setBehaviorState(ArborixEntity.BehaviorState state) {
      this.entityData.set(BEHAVIOR_STATE, state.id);
      this.refreshGoals();
      if (state == ArborixEntity.BehaviorState.SIT) {
         this.setOrderedToSit(true);
         this.stopLooking();
         this.getNavigation().stop();
      } else {
         this.setOrderedToSit(false);
      }
   }

   public void addAdditionalSaveData(CompoundTag pCompound) {
      super.addAdditionalSaveData(pCompound);
      pCompound.putInt("BehaviorState", this.getBehaviorState().id);
      if (!this.inventory.getItem(0).isEmpty()) {
         pCompound.put("SaddleItem", this.inventory.getItem(0).saveOptional(this.registryAccess()));
      }

      if (!this.inventory.getItem(1).isEmpty()) {
         pCompound.put("ArborixHeadCosmetic", this.inventory.getItem(1).saveOptional(this.registryAccess()));
      }

      if (!this.inventory.getItem(2).isEmpty()) {
         pCompound.put("ArborixChestCosmetic", this.inventory.getItem(2).saveOptional(this.registryAccess()));
      }

      if (!this.inventory.getItem(3).isEmpty()) {
         pCompound.put("ArborixTailCosmetic", this.inventory.getItem(3).saveOptional(this.registryAccess()));
      }

      pCompound.putInt("Variant", this.getTypeVariant());
   }

   public void readAdditionalSaveData(CompoundTag pCompound) {
      super.readAdditionalSaveData(pCompound);
      this.setBehaviorState(ArborixEntity.BehaviorState.byId(pCompound.getInt("BehaviorState")));
      if (pCompound.contains("SaddleItem")) {
         this.inventory.setItem(0, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("SaddleItem")));
      }

      if (pCompound.contains("ArborixHeadCosmetic")) {
         this.inventory.setItem(1, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("ArborixHeadCosmetic")));
      }

      if (pCompound.contains("ArborixChestCosmetic")) {
         this.inventory.setItem(2, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("ArborixChestCosmetic")));
      }

      if (pCompound.contains("ArborixTailCosmetic")) {
         this.inventory.setItem(3, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("ArborixTailCosmetic")));
      }

      this.entityData.set(DATA_ID_TYPE_VARIANT, pCompound.getInt("Variant"));
   }

   public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
      return new ArborixMenu(pContainerId, pPlayerInventory, this);
   }

   public ArborixVariant getVariant() {
      return ArborixVariant.getById(this.getTypeVariant() & 0xFF);
   }

   private int getTypeVariant() {
      return (Integer)this.entityData.get(DATA_ID_TYPE_VARIANT);
   }

   private void setVariant(ArborixVariant variant) {
      this.entityData.set(DATA_ID_TYPE_VARIANT, variant.getId() & 0xFF);
   }

   public SpawnGroupData finalizeSpawn(
      ServerLevelAccessor pLevel, DifficultyInstance pDifficulty, MobSpawnType pReason, @Nullable SpawnGroupData pSpawnData
   ) {
      ArborixVariant variant = (ArborixVariant)Util.getRandom(ArborixVariant.values(), this.random);
      this.setVariant(variant);
      return super.finalizeSpawn(pLevel, pDifficulty, pReason, pSpawnData);
   }

   public boolean isSaddled() {
      return (Boolean)this.entityData.get(IS_SADDLED);
   }

   public ItemStack getHeadCosmeticStack() {
      return (ItemStack)this.entityData.get(HEAD_COSMETIC_STACK);
   }

   public ItemStack getChestCosmeticStack() {
      return (ItemStack)this.entityData.get(CHEST_COSMETIC_STACK);
   }

   public ItemStack getTailCosmeticStack() {
      return (ItemStack)this.entityData.get(TAIL_COSMETIC_STACK);
   }

   protected void dropEquipment() {
      super.dropEquipment();
      if (this.isSaddled()) {
         this.spawnAtLocation(this.inventory.getItem(0));
      }

      if (!this.inventory.getItem(1).isEmpty()) {
         this.spawnAtLocation(this.inventory.getItem(1));
      }

      if (!this.inventory.getItem(2).isEmpty()) {
         this.spawnAtLocation(this.inventory.getItem(2));
      }

      if (!this.inventory.getItem(3).isEmpty()) {
         this.spawnAtLocation(this.inventory.getItem(3));
      }
   }

   public float getDismountGauge() {
      return (Float)this.entityData.get(DISMOUNT_GAUGE);
   }

   public void setDismountGauge(float value) {
      this.entityData.set(DISMOUNT_GAUGE, Mth.clamp(value, 0.0F, 50.0F));
   }

   public int getStopCooldown() {
      return (Integer)this.entityData.get(STOP_COOLDOWN);
   }

   public void setStopCooldown(int value) {
      this.entityData.set(STOP_COOLDOWN, value);
   }

   public boolean isStaggered() {
      return (Boolean)this.entityData.get(IS_STAGGERED);
   }

   public void setStaggered(boolean value) {
      this.entityData.set(IS_STAGGERED, value);
      if (value) {
         this.resetToGroundState();
         this.stopClimbing();
      }
   }

   public boolean isRightStagger() {
      return (Boolean)this.entityData.get(RIGHT_STAGGER);
   }

   public void setRightStagger(boolean value) {
      this.entityData.set(RIGHT_STAGGER, value);
   }

   private static enum BattleState {
      CHASING,
      ORBITING,
      REPOSITIONING;
   }

   public static enum BehaviorState {
      FOLLOW(0),
      SIT(1),
      WANDER(2);

      final int id;

      private BehaviorState(int id) {
         this.id = id;
      }

      public static ArborixEntity.BehaviorState byId(int id) {
         for (ArborixEntity.BehaviorState b : values()) {
            if (b.id == id) {
               return b;
            }
         }

         return FOLLOW;
      }
   }

   public static enum EmoteType {
      NONE(0, 0),
      LOOK_AROUND(1, 80),
      INSPECT_GROUND(2, 130),
      SCRATCH(3, 68),
      PONDER(4, 30),
      SIT_PONDER(5, 40),
      YAWN(6, 65);

      final int id;
      final int duration;

      private EmoteType(int id, int duration) {
         this.id = id;
         this.duration = duration;
      }

      public static ArborixEntity.EmoteType byId(int id) {
         for (ArborixEntity.EmoteType e : values()) {
            if (e.id == id) {
               return e;
            }
         }

         return NONE;
      }
   }

   public static enum OneShotAnimation {
      CALL_ANSWER,
      CALL_RIDE_MOUNT1,
      CALL_RIDE_MOUNT2,
      MOUNT_STATE_CHANGE,
      MOUNT_STATE_CHANGE2,
      INSTANT_START;
   }
}
