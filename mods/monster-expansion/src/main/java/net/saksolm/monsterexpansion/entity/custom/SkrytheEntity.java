package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import com.google.common.collect.ImmutableMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.config.ModConfig;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorStatus;
import net.saksolm.monsterexpansion.entity.ai.behavior.custom.SkrytheAerialBehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.custom.SkrytheGroundBehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobFlyController;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobFlyingPathNavigation;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobMoveControl;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobPathNavigate;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAerialAssaultGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAirBiteGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAirClawGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAirDashGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAirKickGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAirOrbGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAirRoarGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAirTailSlamGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheAirTailSwipeGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheBodyFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheChargeGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheEnrageGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheEscapeWaterGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheFlyGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheFollowOwnerGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheFrontBiteGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheFrontFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheGroundOrbGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheHaltGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheLandGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheLeftFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheLeftStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheLegStompGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheOrbFlyGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheRightFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheRightStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheRoarGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheRushGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheSeismicRoarGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheStompGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheTailCutGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheTailSlamGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheTailSwipeGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheToppleGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheTurnGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheWalkBiteGoal;
import net.saksolm.monsterexpansion.entity.ai.skrythe.SkrytheWingSlapGoal;
import net.saksolm.monsterexpansion.entity.animations.SkrytheAnimationState;
import net.saksolm.monsterexpansion.entity.animations.skrythe.SkrytheServerAnimations;
import net.saksolm.monsterexpansion.entity.custom.projectile.DistortionOrbProjectile;
import net.saksolm.monsterexpansion.entity.custom.projectile.SoundSphereProjectile;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.item.ModItems;
import org.jetbrains.annotations.Nullable;

public class SkrytheEntity extends AbstractLargeMonster<SkrytheEntity.Ability, SkrytheEntity.StaggerState> implements IFlyingMonster {
   private final SkrytheAnimationState animationState;
   public static final double BASE_MAX_HEALTH = 750.0;
   public static final double BASE_ATTACK_DAMAGE = 15.0;
   private float serverLimbSwingAmount;
   private float serverLimbSwing;
   private static final Map<String, String> SKRYTHE_HIERARCHY = ImmutableMap.<String, String>builder()
      .put("torso", "Skrythe")
      .put("right_wing", "torso")
      .put("right_wing1", "right_wing")
      .put("right_wing2", "right_wing1")
      .put("right_wing_part4", "right_wing2")
      .put("right_wing_part1", "right_wing2")
      .put("right_wing_part2", "right_wing2")
      .put("right_wing_part3", "right_wing2")
      .put("right_wing_anchor", "right_wing")
      .put("left_wing", "torso")
      .put("left_wing1", "left_wing")
      .put("left_wing2", "left_wing1")
      .put("left_wing_part4", "left_wing2")
      .put("left_wing_part1", "left_wing2")
      .put("left_wing_part2", "left_wing2")
      .put("left_wing_part3", "left_wing2")
      .put("left_wing_anchor", "left_wing")
      .put("left_leg", "torso")
      .put("left_knee", "left_leg")
      .put("left_foot", "left_knee")
      .put("left_toes", "left_foot")
      .put("right_leg", "torso")
      .put("right_knee", "right_leg")
      .put("right_foot", "right_knee")
      .put("right_toes", "right_foot")
      .put("tail", "torso")
      .put("tail1", "tail")
      .put("tail2", "tail1")
      .put("tail3", "tail2")
      .put("tail4", "tail3")
      .put("tail5", "tail4")
      .put("tail6", "tail5")
      .put("tail7", "tail6")
      .put("neck", "torso")
      .put("neck1", "neck")
      .put("head", "neck1")
      .put("jaw", "head")
      .put("right_headthings", "head")
      .put("right_headthing", "right_headthings")
      .put("right_headthing2", "right_headthings")
      .put("left_headthings", "head")
      .put("left_headthing", "left_headthings")
      .put("left_headthing2", "left_headthings")
      .build();
   private static final Map<String, Vec3> SKRYTHE_DEFAULT_OFFSETS = ImmutableMap.<String, Vec3>builder()
      .put("torso", new Vec3(0.0, 3.625, -0.3125))
      .put("right_wing", new Vec3(0.68695625, 0.194775, -1.26838125))
      .put("right_wing1", new Vec3(1.535675, 1.11143125, 1.77388125))
      .put("right_wing2", new Vec3(4.0625, 0.5625, -3.8125))
      .put("right_wing_part4", new Vec3(0.0, 0.0, 0.0))
      .put("right_wing_part1", new Vec3(0.0, 0.0, 0.0))
      .put("right_wing_part2", new Vec3(0.0, 0.0, 0.0))
      .put("right_wing_part3", new Vec3(0.0, 0.0, 0.0))
      .put("right_wing_anchor", new Vec3(5.00996875, 0.14570625, 0.33083125))
      .put("left_wing", new Vec3(-0.68695625, 0.194775, -1.26838125))
      .put("left_wing1", new Vec3(-1.535675, 1.11143125, 1.77388125))
      .put("left_wing2", new Vec3(-4.0625, 0.5625, -3.8125))
      .put("left_wing_part4", new Vec3(0.0, 0.0, 0.0))
      .put("left_wing_part1", new Vec3(0.0, 0.0, 0.0))
      .put("left_wing_part2", new Vec3(0.0, 0.0, 0.0))
      .put("left_wing_part3", new Vec3(0.0, 0.0, 0.0))
      .put("left_wing_anchor", new Vec3(-5.00996875, 0.14570625, 0.33083125))
      .put("left_leg", new Vec3(-0.6875, -0.315025, 0.81380625))
      .put("left_knee", new Vec3(-0.1875, -1.5625, -0.9375))
      .put("left_foot", new Vec3(0.0, -1.5625, 1.875))
      .put("left_toes", new Vec3(0.0, -0.25, -1.25))
      .put("right_leg", new Vec3(0.6875, -0.315025, 0.81380625))
      .put("right_knee", new Vec3(0.1875, -1.5625, -0.9375))
      .put("right_foot", new Vec3(0.0, -1.5625, 1.875))
      .put("right_toes", new Vec3(0.0, -0.25, -1.25))
      .put("tail", new Vec3(0.0, 0.372475, 1.50130625))
      .put("tail1", new Vec3(0.0, -0.125, 0.9375))
      .put("tail2", new Vec3(0.0, 0.0, 1.6875))
      .put("tail3", new Vec3(0.0, -0.0625, 1.8125))
      .put("tail4", new Vec3(0.0, 0.0, 1.0))
      .put("tail5", new Vec3(0.0, -0.0625, 0.875))
      .put("tail6", new Vec3(0.0, -0.0625, 1.5625))
      .put("tail7", new Vec3(0.0, -0.0625, 1.6875))
      .put("neck", new Vec3(0.0, 0.247475, -1.37369375))
      .put("neck1", new Vec3(0.0, -0.25, -0.6875))
      .put("head", new Vec3(0.0, 0.9375, -1.75))
      .put("jaw", new Vec3(0.0, 0.0, 0.0))
      .put("right_headthings", new Vec3(0.4375, 0.5, 0.1875))
      .put("right_headthing", new Vec3(0.0, 0.0, 0.0))
      .put("right_headthing2", new Vec3(0.0, 0.0, 0.0))
      .put("left_headthings", new Vec3(-0.4375, 0.5, 0.1875))
      .put("left_headthing", new Vec3(0.0, 0.0, 0.0))
      .put("left_headthing2", new Vec3(0.0, 0.0, 0.0))
      .build();
   private static final Map<String, Vec3> SKRYTHE_DEFAULT_ROTATIONS = ImmutableMap.<String, Vec3>builder()
      .put("torso", new Vec3(0.0436F, 0.0, 0.0))
      .put("right_wing", new Vec3(0.0715F, 0.05F, -0.6091F))
      .put("right_wing1", new Vec3(0.4309F, -0.2909F, 0.0658F))
      .put("right_wing2", new Vec3(-0.4088F, -0.3235F, 0.062F))
      .put("right_wing_part4", new Vec3(-0.4835F, 0.9335F, 0.0324F))
      .put("right_wing_part1", new Vec3(-0.4156F, -0.2397F, -0.6876F))
      .put("right_wing_part2", new Vec3(-0.1845F, -0.0608F, -0.2849F))
      .put("right_wing_part3", new Vec3(-0.215F, 0.3669F, 0.0687F))
      .put("right_wing_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("left_wing", new Vec3(0.0715F, -0.05F, 0.6091F))
      .put("left_wing1", new Vec3(0.4309F, 0.2909F, -0.0658F))
      .put("left_wing2", new Vec3(-0.4088F, 0.3235F, -0.062F))
      .put("left_wing_part4", new Vec3(-0.4835F, -0.9335F, -0.0324F))
      .put("left_wing_part1", new Vec3(-0.3462F, 0.17F, 0.5568F))
      .put("left_wing_part2", new Vec3(-0.1845F, 0.0608F, 0.2849F))
      .put("left_wing_part3", new Vec3(-0.215F, -0.3669F, -0.0687F))
      .put("left_wing_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("left_leg", new Vec3(0.0, 0.0, 0.0))
      .put("left_knee", new Vec3(-0.2664F, -0.2595F, 0.035F))
      .put("left_foot", new Vec3(0.2618F, 0.0, 0.0))
      .put("left_toes", new Vec3(-0.4363F, 0.0, 0.0))
      .put("right_leg", new Vec3(0.0, 0.0, 0.0))
      .put("right_knee", new Vec3(-0.2664F, 0.2595F, -0.035F))
      .put("right_foot", new Vec3(0.2618F, 0.0, 0.0))
      .put("right_toes", new Vec3(-0.4363F, 0.0, 0.0))
      .put("tail", new Vec3(-0.3491F, 0.0, 0.0))
      .put("tail1", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail2", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail3", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail4", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail5", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail6", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail7", new Vec3(-0.0436F, 0.0, 0.0))
      .put("neck", new Vec3(0.48F, 0.0, 0.0))
      .put("neck1", new Vec3(0.0, 0.0, 0.0))
      .put("head", new Vec3(-0.2618F, 0.0, 0.0))
      .put("jaw", new Vec3(0.0873F, 0.0, 0.0))
      .put("right_headthings", new Vec3(0.0, 0.0, 0.0))
      .put("right_headthing", new Vec3(0.0, 0.0, 0.0))
      .put("right_headthing2", new Vec3(-0.7586F, 0.3658F, -2.828F))
      .put("left_headthings", new Vec3(0.0, 0.0, 0.0))
      .put("left_headthing", new Vec3(0.0, 0.0, 0.0))
      .put("left_headthing2", new Vec3(-0.7586F, -0.3658F, 2.828F))
      .build();
   private final SkrytheGroundBehaviorTree groundBehaviorTree;
   private final SkrytheAerialBehaviorTree aerialBehaviorTree;
   private final SkrythePartEntity head;
   private final SkrythePartEntity right_wing1;
   private final SkrythePartEntity right_wing2;
   private final SkrythePartEntity left_wing1;
   private final SkrythePartEntity left_wing2;
   private final SkrythePartEntity tail;
   private final SkrythePartEntity tail1;
   private final SkrythePartEntity tail2;
   private final SkrythePartEntity tail3;
   private final SkrythePartEntity tail4;
   private final SkrythePartEntity tail5;
   private final SkrythePartEntity tail6;
   private final SkrythePartEntity tail7;
   private final SkrythePartEntity[] parts;
   public boolean rightWingBroken = false;
   public boolean leftWingBroken = false;
   private static final EntityDataAccessor<Boolean> TAIL_CUT = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.BOOLEAN);
   private int ticksStuckClose = 0;
   private int ticksSpentFlying = 0;
   private int pathUpdateCooldown = 0;
   private static final double PATH_RECOMPUTE_DISTANCE_SQ = 9.0;
   private int flightCooldown = 0;
   private int landingCooldown = 0;
   private int takeoffStartTick = -1;
   private boolean hasLaunched = false;
   private int timeTargetOutOfRange = 0;
   private int timeInRange = 0;
   private int lastOrbFly = -1000;
   private int lastTurn = -1000;
   private int lastGlance = -1000;
   private int lastSeismicRoar = -1000;
   private int lastAerialAssault = -1000;
   private int lastAirOrb = -1000;
   private int lastGroundOrb = -1000;
   private int lastAirKick = -1000;
   private int lastRush = -1000;
   private int lastAirBite = -1000;
   private int lastAirTailSwipe = -1000;
   private int lastLegStomp = -1000;
   private int lastStomp = -1000;
   private int lastCharge = -1000;
   private int lastFrontBite = -1000;
   private int lastTailSlam = -1000;
   private int lastWingSlap = -1000;
   private int lastTailSwipe = -1000;
   private int lastAirRoar = -1000;
   private int lastRoar = -1000;
   private int lastAirDash = -1000;
   private int lastAirClaw = -1000;
   private int lastHalt = -1000;
   private int lastAirTailSlam = -1000;
   private int lastWalkBite = -1000;
   public LivingEntity turnTarget;
   private final int WALK_BITE_COOLDOWN = 200;
   private final int GLANCE_COOLDOWN = 200;
   private final int AIR_CLAW_COOLDOWN = 200;
   private final int ORB_FLY_COOLDOWN = 1000;
   private final int TURN_COOLDOWN = 50;
   private final int ROAR_COOLDOWN = 300;
   private final int AIR_ROAR_COOLDOWN = 750;
   private final int TAILSWIPE_COOLDOWN = 250;
   private final int WING_SLAP_COOLDOWN = 100;
   private final int TAIL_SLAM_COOLDOWN = 200;
   private final int FRONT_BITE_COOLDOWN = 100;
   private final int CHARGE_COOLDOWN = 500;
   private final int STOMP_COOLDOWN = 500;
   private final int LEG_STOMP_COOLDOWN = 200;
   private final int AIR_TAILSWIPE_COOLDOWN = 200;
   private final int AIR_BITE_COOLDOWN = 100;
   private final int RUSH_COOLDOWN = 300;
   private final int AIR_KICK_COOLDOWN = 50;
   private final int AIR_ORB_COOLDOWN = 150;
   private final int GROUND_ORB_COOLDOWN = 70;
   private final int AERIAL_ASSAULT_COOLDOWN = 1500;
   private final int SEISMIC_ROAR_COOLDOWN = 2000;
   private final int AIR_DASH_COOLDOWN = 100;
   private final int HALT_COOLDOWN = 250;
   private final int AIR_TAIL_SLAM_COOLDOWN = 600;
   private boolean wasFlyingLastTick = false;
   private boolean wasHoveringLastTick = false;
   private boolean wasFrontBitingLastTick = false;
   private boolean wasWalkBitingLastTick = false;
   private static final EntityDataAccessor<Boolean> HEADSHAKE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> HOVER_TRANSITION = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> FLY_TRANSITION = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> AERIAL = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> FLY = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> HOVER = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> FLAPPING = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> TURN_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> AIR_DASH_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> CHARGE_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> STOMP_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> LAND_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> FLY_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> ENRAGED_RUSH_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> ENRAGED_FRONT_BITE_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> AERIAL_ASSAULT_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> AIR_TOPPLE_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> AIR_TAIL_CUT_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> ROAR_STATE = SynchedEntityData.defineId(SkrytheEntity.class, EntityDataSerializers.INT);
   public final AnimationState startFlyFailAnimation = new AnimationState();
   public final AnimationState airTailSlamAnimation = new AnimationState();
   public final AnimationState airClawAnimation = new AnimationState();
   public final AnimationState airHaltAnimation = new AnimationState();
   public final AnimationState groundHaltAnimation = new AnimationState();
   public final AnimationState orbFlyAnimation = new AnimationState();
   public final AnimationState airDashTurnRightAnimation = new AnimationState();
   public final AnimationState airDashTurnLeftAnimation = new AnimationState();
   public final AnimationState airDashStopLeftAnimation = new AnimationState();
   public final AnimationState airDashStopRightAnimation = new AnimationState();
   public final AnimationState airDashMoveAnimation = new AnimationState();
   public final AnimationState groundRightWingBreakAnimation = new AnimationState();
   public final AnimationState groundLeftWingBreakAnimation = new AnimationState();
   public final AnimationState airRightWingBreakAnimation = new AnimationState();
   public final AnimationState airLeftWingBreakAnimation = new AnimationState();
   public final AnimationState airTailCutCrashAnimation = new AnimationState();
   public final AnimationState airTailCutFallAnimation = new AnimationState();
   public final AnimationState airTailCutStartAnimation = new AnimationState();
   public final AnimationState groundTailCutAnimation = new AnimationState();
   public final AnimationState deathAnimation = new AnimationState();
   public final AnimationState turnRightAnimation = new AnimationState();
   public final AnimationState turnLeftAnimation = new AnimationState();
   public final AnimationState groundOrbAnimation = new AnimationState();
   public final AnimationState airStaggerAnimation = new AnimationState();
   public final AnimationState groundStaggerAnimation = new AnimationState();
   public final AnimationState groundToppleAnimation = new AnimationState();
   public final AnimationState airToppleStartAnimation = new AnimationState();
   public final AnimationState airToppleFallAnimation = new AnimationState();
   public final AnimationState airToppleCrashAnimation = new AnimationState();
   public final AnimationState seismicRoarAnimation = new AnimationState();
   public final AnimationState aerialAssaultRiseAnimation = new AnimationState();
   public final AnimationState aerialAssaultTransitionAnimation = new AnimationState();
   public final AnimationState aerialAssaultDiveAnimation = new AnimationState();
   public final AnimationState aerialAssaultCrashAnimation = new AnimationState();
   public final AnimationState enragedAirOrbAnimation = new AnimationState();
   public final AnimationState enragedRushBaseAnimation = new AnimationState();
   public final AnimationState enragedRushSlideAnimation = new AnimationState();
   public final AnimationState enragedRushTurnAnimation = new AnimationState();
   public final AnimationState enragedRushReRushAnimation = new AnimationState();
   public final AnimationState enragedRushEndAnimation = new AnimationState();
   public final AnimationState enragedFrontBiteSuccessAnimation = new AnimationState();
   public final AnimationState enragedFrontBiteFailAnimation = new AnimationState();
   public final AnimationState enragedFrontBiteBaseAnimation = new AnimationState();
   public final AnimationState airOrbAnimation = new AnimationState();
   public final AnimationState airKickAnimation = new AnimationState();
   public final AnimationState rushAnimation = new AnimationState();
   public final AnimationState airEnrageAnimation = new AnimationState();
   public final AnimationState groundEnrageAnimation = new AnimationState();
   public final AnimationState airBiteAnimation = new AnimationState();
   public final AnimationState airTailswipeAnimation = new AnimationState();
   public final AnimationState legStompAnimation = new AnimationState();
   public final AnimationState stompAnimation = new AnimationState();
   public final AnimationState stompEndAnimation = new AnimationState();
   public final AnimationState stompStartAnimation = new AnimationState();
   public final AnimationState chargeAnimation = new AnimationState();
   public final AnimationState chargeEndAnimation = new AnimationState();
   public final AnimationState chargeStartAnimation = new AnimationState();
   public final AnimationState wingSlapAnimation = new AnimationState();
   public final AnimationState frontBiteAnimation = new AnimationState();
   public final AnimationState tailSlamAnimation = new AnimationState();
   public final AnimationState airRoarAnimation = new AnimationState();
   public final AnimationState tailswipeAnimation = new AnimationState();
   public final AnimationState roarRightAnimation = new AnimationState();
   public final AnimationState roarLeftAnimation = new AnimationState();
   public final AnimationState roarFrontAnimation = new AnimationState();
   public final AnimationState hoverToFlyingAnimation = new AnimationState();
   public final AnimationState flyingToHoverAnimation = new AnimationState();
   public final AnimationState hoverAnimation = new AnimationState();
   public final AnimationState flyAnimation = new AnimationState();
   public final AnimationState startFlyingAnimation = new AnimationState();
   public final AnimationState stopFlyingAnimation = new AnimationState();
   public final AnimationState idleAnimation = new AnimationState();
   public final AnimationState flappingAnimation = new AnimationState();
   public final AnimationState sitAnimation = new AnimationState();
   public final AnimationState sitStartAnimation = new AnimationState();
   public final AnimationState sitEndAnimation = new AnimationState();
   public final AnimationState walkBiteAnimation = new AnimationState();
   public final AnimationState walkBiteEndAnimation = new AnimationState();
   public final AnimationState frontBiteEndAnimation = new AnimationState();
   public final AnimationState leftFlinchAnimation = new AnimationState();
   public final AnimationState rightFlinchAnimation = new AnimationState();
   public final AnimationState frontFlinchAnimation = new AnimationState();
   public final AnimationState bodyFlinchAnimation = new AnimationState();
   private int pathRecalcTicks = 0;

   public SkrytheEntity(EntityType<? extends AbstractLargeMonster<SkrytheEntity.Ability, SkrytheEntity.StaggerState>> pEntityType, Level pLevel) {
      super(pEntityType, pLevel, SkrytheEntity.Ability.class, SkrytheEntity.StaggerState.class);
      this.getAttribute(Attributes.MAX_HEALTH)
         .setBaseValue(750.0 * (Double)ModConfig.SERVER.SKRYTHE.MAX_HEALTH.get() * (Double)ModConfig.SERVER.GENERAL.MAX_HEALTH.get());
      this.getAttribute(Attributes.ATTACK_DAMAGE)
         .setBaseValue(15.0 * (Double)ModConfig.SERVER.SKRYTHE.ATTACK_DAMAGE.get() * (Double)ModConfig.SERVER.GENERAL.ATTACK_DAMAGE.get());
      this.setHealth(this.getMaxHealth());
      this.animationState = new SkrytheAnimationState();
      this.head = new SkrythePartEntity(this, 1.5F, 1.5F);
      this.right_wing1 = new SkrythePartEntity(this, 5.0F, 2.5F, false);
      this.right_wing2 = new SkrythePartEntity(this, 3.0F, 2.5F, false);
      this.left_wing1 = new SkrythePartEntity(this, 5.0F, 2.5F, false);
      this.left_wing2 = new SkrythePartEntity(this, 3.0F, 2.5F, false);
      this.tail = new SkrythePartEntity(this, 1.0F, 1.0F);
      this.tail1 = new SkrythePartEntity(this, 2.0F, 2.0F);
      this.tail2 = new SkrythePartEntity(this, 2.0F, 2.0F);
      this.tail3 = new SkrythePartEntity(this, 2.0F, 2.0F);
      this.tail4 = new SkrythePartEntity(this, 2.0F, 2.0F);
      this.tail5 = new SkrythePartEntity(this, 2.0F, 2.0F);
      this.tail6 = new SkrythePartEntity(this, 2.0F, 2.0F);
      this.tail7 = new SkrythePartEntity(this, 2.0F, 2.0F);
      this.parts = new SkrythePartEntity[]{
         this.head,
         this.right_wing1,
         this.right_wing2,
         this.left_wing1,
         this.left_wing2,
         this.tail1,
         this.tail2,
         this.tail3,
         this.tail4,
         this.tail5,
         this.tail6,
         this.tail7
      };

      for (SkrythePartEntity part : this.parts) {
         this.additivePartOffsets.put(part, Vec3.ZERO);
      }

      this.groundBehaviorTree = new SkrytheGroundBehaviorTree();
      this.aerialBehaviorTree = new SkrytheAerialBehaviorTree();
      this.registerBreakablePart("head_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("head_break", this.getMaxHealth() * 0.4F);
      this.registerBreakablePart("tail", this.getMaxHealth() * 2.0F / 5.0F);
      this.registerBreakablePart("right_wing", this.getMaxHealth() * 3.0F / 10.0F);
      this.registerBreakablePart("left_wing", this.getMaxHealth() * 3.0F / 10.0F);
      this.registerBreakablePart("left_wing_flinch", this.getMaxHealth() * 1.0F / 15.0F);
      this.registerBreakablePart("right_wing_flinch", this.getMaxHealth() * 1.0F / 15.0F);
      this.registerBreakablePart("right_wing_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("left_wing_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("head_flinch", this.getMaxHealth() * 1.0F / 15.0F);
      this.registerBreakablePart("body", this.getFlinchPartBaseHealth());
      this.registerRawHitzone("body", DamageTypes.WeaponType.SLASHING, 0.25F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.BLUNT, 0.25F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.PIERCING, 0.25F);
      this.registerElementalHitzone("body", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("body", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_stagger", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("head_stagger", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_break", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("head_break", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_flinch", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("head_flinch", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.SLASHING, 0.55F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.BLUNT, 0.25F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.PIERCING, 0.25F);
      this.registerElementalHitzone("tail", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("tail", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("right_wing", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerRawHitzone("right_wing", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_wing", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerElementalHitzone("right_wing", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("right_wing", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("left_wing", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerRawHitzone("left_wing", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_wing", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerElementalHitzone("left_wing", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("left_wing", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("right_wing_flinch", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerRawHitzone("right_wing_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_wing_flinch", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerElementalHitzone("right_wing_flinch", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("right_wing_flinch", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("left_wing_flinch", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerRawHitzone("left_wing_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_wing_flinch", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerElementalHitzone("left_wing_flinch", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("left_wing_flinch", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("right_wing_stagger", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("right_wing_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_wing_stagger", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("right_wing_stagger", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("right_wing_stagger", DamageTypes.ElementType.FIRE, 0.2F);
      this.registerRawHitzone("left_wing_stagger", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("left_wing_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_wing_stagger", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("left_wing_stagger", DamageTypes.ElementType.ICE, 0.3F);
      this.registerElementalHitzone("left_wing_stagger", DamageTypes.ElementType.FIRE, 0.2F);
   }

   public SkrytheAnimationState getAnimationState() {
      return this.animationState;
   }

   @Nullable
   public AgeableMob getBreedOffspring(ServerLevel serverLevel, AgeableMob ageableMob) {
      return null;
   }

   @Override
   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(FLAPPING, false);
      builder.define(HEADSHAKE, false);
      builder.define(HOVER_TRANSITION, false);
      builder.define(FLY_TRANSITION, false);
      builder.define(AERIAL, false);
      builder.define(FLY, false);
      builder.define(HOVER, false);
      builder.define(TAIL_CUT, false);
      builder.define(ROAR_STATE, SkrytheEntity.RoarState.NONE.ordinal());
      builder.define(TURN_STATE, SkrytheEntity.TurnState.NONE.ordinal());
      builder.define(AIR_DASH_STATE, SkrytheEntity.AirDashState.NONE.ordinal());
      builder.define(ENRAGED_RUSH_STATE, SkrytheEntity.EnragedRushState.NONE.ordinal());
      builder.define(ENRAGED_FRONT_BITE_STATE, SkrytheEntity.EnragedFrontBiteState.NONE.ordinal());
      builder.define(LAND_STATE, SkrytheEntity.LandState.NONE.ordinal());
      builder.define(FLY_STATE, SkrytheEntity.FlyState.NONE.ordinal());
      builder.define(STOMP_STATE, SkrytheEntity.StompState.NONE.ordinal());
      builder.define(CHARGE_STATE, SkrytheEntity.ChargeState.NONE.ordinal());
      builder.define(AERIAL_ASSAULT_STATE, SkrytheEntity.AerialAssaultState.NONE.ordinal());
      builder.define(AIR_TOPPLE_STATE, SkrytheEntity.AirToppleState.NONE.ordinal());
      builder.define(AIR_TAIL_CUT_STATE, SkrytheEntity.AirTailCutState.NONE.ordinal());
   }

   @Override
   protected void registerGoals() {
      super.registerGoals();
      this.goalSelector.addGoal(0, new SkrytheEscapeWaterGoal(this));
      this.goalSelector.addGoal(0, new SkrytheStaggerGoal(this));
      this.goalSelector.addGoal(0, new SkrytheToppleGoal(this));
      this.goalSelector.addGoal(0, new SkrytheTailCutGoal(this));
      this.goalSelector.addGoal(0, new SkrytheRightStaggerGoal(this));
      this.goalSelector.addGoal(0, new SkrytheLeftStaggerGoal(this));
      this.goalSelector.addGoal(0, new SkrytheFrontFlinchGoal(this));
      this.goalSelector.addGoal(0, new SkrytheLeftFlinchGoal(this));
      this.goalSelector.addGoal(0, new SkrytheRightFlinchGoal(this));
      this.goalSelector.addGoal(0, new SkrytheBodyFlinchGoal(this));
      if (!this.isTame() || this.isTame() && this.getTamedBehavior() != AbstractLargeMonster.TamedBehavior.PASSIVE) {
         this.goalSelector.addGoal(1, new SkrytheTurnGoal(this));
         this.goalSelector.addGoal(1, new SkrytheOrbFlyGoal(this));
         this.goalSelector.addGoal(1, new SkrytheEnrageGoal(this));
         this.goalSelector.addGoal(1, new SkrytheLandGoal(this));
         this.goalSelector.addGoal(1, new SkrytheFlyGoal(this));
         this.goalSelector.addGoal(1, new SkrytheSeismicRoarGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAerialAssaultGoal(this));
         this.goalSelector.addGoal(1, new SkrytheRushGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAirOrbGoal(this));
         this.goalSelector.addGoal(1, new SkrytheGroundOrbGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAirKickGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAirBiteGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAirTailSwipeGoal(this));
         this.goalSelector.addGoal(1, new SkrytheLegStompGoal(this));
         this.goalSelector.addGoal(1, new SkrytheStompGoal(this));
         this.goalSelector.addGoal(1, new SkrytheChargeGoal(this));
         this.goalSelector.addGoal(1, new SkrytheFrontBiteGoal(this));
         this.goalSelector.addGoal(1, new SkrytheWalkBiteGoal(this));
         this.goalSelector.addGoal(1, new SkrytheTailSlamGoal(this));
         this.goalSelector.addGoal(1, new SkrytheWingSlapGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAirRoarGoal(this));
         this.goalSelector.addGoal(1, new SkrytheTailSwipeGoal(this));
         this.goalSelector.addGoal(1, new SkrytheRoarGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAirDashGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAirClawGoal(this));
         this.goalSelector.addGoal(1, new SkrytheHaltGoal(this));
         this.goalSelector.addGoal(1, new SkrytheAirTailSlamGoal(this));
      }

      if (this.isTame() && this.getTamedStance() == AbstractLargeMonster.TamedStance.FOLLOWING) {
         this.goalSelector.addGoal(2, new SkrytheFollowOwnerGoal(this, 1.0, 20.0F, 12.0F));
      }
   }

   @Override
   public void tick() {
      super.tick();
      this.decideIfEntityFlyingOrHovering();
      if (!this.level().isClientSide) {
         this.updateServerWalk();
         this.updateAITimers();
         if ((
               !this.isTame()
                  || this.isTame()
                     && (
                        this.getTamedBehavior() == AbstractLargeMonster.TamedBehavior.AGGRESSIVE
                           || this.getTamedBehavior() == AbstractLargeMonster.TamedBehavior.NEUTRAL
                     )
            )
            && !this.isVehicle()
            && this.getTamedStance() != AbstractLargeMonster.TamedStance.SITTING
            && this.getTarget() != null) {
            if (!this.isAerial()) {
               this.groundBehaviorTree.tick(this);
            } else {
               this.aerialBehaviorTree.tick(this);
            }
         }

         this.pathUpdateCooldown--;
      }
   }

   private void updateAITimers() {
      if (this.isAerial()) {
         this.ticksSpentFlying++;
      } else {
         this.ticksSpentFlying = 0;
      }

      if (this.getTarget() != null) {
         if (this.distanceToSqr(this.getTarget()) < 36.0) {
            this.ticksStuckClose++;
         } else {
            this.ticksStuckClose = 0;
         }
      } else {
         this.ticksStuckClose = 0;
      }

      this.flightCooldown--;
      this.landingCooldown--;
   }

   private void decideIfEntityFlyingOrHovering() {
      if (this.isAerial() && !this.isAttacking()) {
         double motionSq = this.getDeltaMovement().lengthSqr();
         boolean isMoving = motionSq > 0.17F;
         if (isMoving) {
            this.setHovering(false);
            this.setFlying(true);
         } else {
            this.setHovering(true);
            this.setFlying(false);
         }
      } else {
         this.setHovering(false);
         this.setFlying(false);
      }
   }

   public static Builder createAttributes() {
      return Animal.createLivingAttributes()
         .add(Attributes.MAX_HEALTH, 750.0)
         .add(Attributes.MOVEMENT_SPEED, 0.4)
         .add(Attributes.ARMOR, 5.0)
         .add(Attributes.FOLLOW_RANGE, 100.0)
         .add(Attributes.ATTACK_DAMAGE, 15.0)
         .add(Attributes.ATTACK_KNOCKBACK, 5.0)
         .add(Attributes.FLYING_SPEED, 1.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.95);
   }

   @Override
   public String getStaggerPartName() {
      return "head_stagger";
   }

   @Override
   public float getStaggerPartBaseHealth() {
      return this.getMaxHealth() * 0.25F;
   }

   @Override
   public float getFlinchPartBaseHealth() {
      return this.getMaxHealth() * 0.15F;
   }

   @Override
   protected void onFlashed(DamageSource source) {
      if (this.isAerial()) {
         this.setToppleForFlashIfAerial();
      } else {
         this.setStaggerForFlash();
      }

      this.staggerCount++;
      this.flashProgress = 0;
      this.flashThreshold = (int)Math.pow(2.0, (double)this.staggerCount);
   }

   @Nullable
   @Override
   protected List<String> getLogicalPartNamesFor(LargeMonsterPartEntity<?> physicalPart) {
      if (physicalPart == this.head) {
         return List.of("head_stagger", "head_break", "head_flinch");
      } else if (this.isTailPart((SkrythePartEntity)physicalPart)) {
         return List.of("tail");
      } else if (this.isRightWingPart((SkrythePartEntity)physicalPart)) {
         return List.of("right_wing", "right_wing_flinch", "right_wing_stagger");
      } else {
         return this.isLeftWingPart((SkrythePartEntity)physicalPart) ? List.of("left_wing", "left_wing_flinch", "left_wing_stagger") : null;
      }
   }

   @Override
   protected void onPartBroken(String partName, DamageSource source) {
      switch (partName) {
         case "head_stagger":
            this.handleStagger(source);
            break;
         case "head_break":
            if (!this.hasDroppedToppleLoot) {
               if (this.isAerial()) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
               } else if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.FRONT_STAGGER) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
               } else {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.FRONT_STAGGER);
               }

               this.hasDroppedToppleLoot = true;
               ItemStack item;
               if (this.getRandom().nextInt(3) == 0) {
                  item = new ItemStack((ItemLike)ModItems.SKRYTHE_FANG.get());
               } else {
                  item = new ItemStack((ItemLike)ModItems.SKRYTHE_ARMORPLATE.get());
               }

               ItemEntity itemEntity = new ItemEntity(this.level(), this.head.getX(), this.head.getY(), this.head.getZ(), item);
               this.level().addFreshEntity(itemEntity);
            }
            break;
         case "tail":
            if (!this.isTailCut()) {
               this.setTailCut(true);
               this.setCurrentStaggerState(SkrytheEntity.StaggerState.TAIL_CUT);
               Vec3 directionToPart = this.tail.position().subtract(this.position()).normalize();
               float tailYaw = this.getYRot();
               SkrythePartEntity part = this.tail4;
               double flingSpeed = 0.1;
               double upwardSpeed = 0.8;
               SkrytheTailEntity tailEntity = new SkrytheTailEntity(this.level(), part.getX(), part.getY(), part.getZ(), tailYaw);
               tailEntity.setDeltaMovement(directionToPart.x * flingSpeed, upwardSpeed, directionToPart.z * flingSpeed);
               this.level().addFreshEntity(tailEntity);
            }
            break;
         case "right_wing":
            if (!this.rightWingBroken) {
               if (!this.isAerial()) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.RIGHT_STAGGER);
               } else {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
               }

               this.rightWingBroken = true;
               ItemStack item = new ItemStack((ItemLike)ModItems.SKRYTHE_WING_MEMBRANE.get());
               ItemEntity itemEntity = new ItemEntity(
                  this.level(), this.right_wing2.getX(), this.right_wing2.getY(), this.right_wing2.getZ(), item
               );
               this.level().addFreshEntity(itemEntity);
            }
            break;
         case "left_wing":
            if (!this.leftWingBroken) {
               if (!this.isAerial()) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.LEFT_STAGGER);
               } else {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
               }

               this.leftWingBroken = true;
               ItemStack item = new ItemStack((ItemLike)ModItems.SKRYTHE_WING_MEMBRANE.get());
               ItemEntity itemEntity = new ItemEntity(this.level(), this.left_wing2.getX(), this.left_wing2.getY(), this.left_wing2.getZ(), item);
               this.level().addFreshEntity(itemEntity);
            }
            break;
         case "right_wing_stagger":
            if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.NONE) {
               if (!this.isAerial()) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.RIGHT_STAGGER);
               } else {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
               }
            }

            this.resetPartHealth("right_wing_stagger", this.getStaggerPartBaseHealth());
            break;
         case "left_wing_stagger":
            if (!this.isAerial()) {
               this.setCurrentStaggerState(SkrytheEntity.StaggerState.LEFT_STAGGER);
            } else {
               this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
            }

            this.resetPartHealth("left_wing_stagger", this.getStaggerPartBaseHealth());
            break;
         case "left_wing_flinch":
            if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.NONE) {
               if (!this.isAerial()) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.RIGHT_FLINCH);
               } else {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.FRONT_STAGGER);
               }
            }

            this.resetPartHealth("left_wing_flinch", this.getFlinchPartBaseHealth());
            break;
         case "right_wing_flinch":
            if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.NONE) {
               if (!this.isAerial()) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.LEFT_FLINCH);
               } else {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.FRONT_STAGGER);
               }
            }

            this.resetPartHealth("right_wing_flinch", this.getFlinchPartBaseHealth());
            break;
         case "head_flinch":
            if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.NONE) {
               if (!this.isAerial()) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.FRONT_FLINCH);
               } else {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.FRONT_STAGGER);
               }
            }

            this.resetPartHealth("head_flinch", this.getFlinchPartBaseHealth());
            break;
         case "body":
            if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.NONE) {
               if (!this.isAerial()) {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.BODY_FLINCH);
               } else {
                  this.setCurrentStaggerState(SkrytheEntity.StaggerState.FRONT_STAGGER);
               }
            }

            this.resetPartHealth("body", this.getFlinchPartBaseHealth());
      }
   }

   private void handleStagger(DamageSource source) {
      if (this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TOPPLE) {
         if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.FRONT_STAGGER) {
            this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
            this.toppleCount++;
            this.staggerCount++;
         } else if (this.getCurrentAbility() == SkrytheEntity.Ability.AERIAL_ASSAULT || this.getCurrentAbility() == SkrytheEntity.Ability.SEISMIC_ROAR) {
            this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
            this.toppleCount++;
            this.staggerCount++;
         } else if (this.staggerCount % 2 == 0 && this.staggerCount != 0) {
            this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
            this.toppleCount++;
            this.staggerCount++;
         } else {
            if (!this.isAerial()) {
               this.setCurrentStaggerState(SkrytheEntity.StaggerState.FRONT_STAGGER);
            } else {
               this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
               this.toppleCount++;
            }

            this.staggerCount++;
         }

         float newHealth = this.getStaggerPartBaseHealth() * (1.0F + 0.5F * (float)this.staggerCount);
         this.resetPartHealth(this.getStaggerPartName(), newHealth);
      }
   }

   @Override
   public void setStaggerForFlash() {
      this.handleStagger(this.damageSources().magic());
   }

   @Override
   public void setToppleForFlashIfAerial() {
      this.setCurrentStaggerState(SkrytheEntity.StaggerState.TOPPLE);
      this.toppleCount++;
      float newHealth = this.getStaggerPartBaseHealth() * (1.0F + 0.5F * (float)this.staggerCount);
      this.resetPartHealth(this.getStaggerPartName(), newHealth);
   }

   public void fireDistortionOrb(Vec3 spawnPos, Vec3 moveVec) {
      if (!this.level().isClientSide) {
         DistortionOrbProjectile orb = new DistortionOrbProjectile(this.level(), this);
         orb.setPos(spawnPos);
         orb.setDeltaMovement(moveVec);
         this.level().addFreshEntity(orb);
         this.level().broadcastEntityEvent(orb, (byte)4);
      }
   }

   public void fireSoundSphere(Vec3 spawnPos, Vec3 moveVec) {
      if (!this.level().isClientSide) {
         SoundSphereProjectile sphere = new SoundSphereProjectile(this.level(), this);
         sphere.setPos(spawnPos);
         sphere.setDeltaMovement(moveVec);
         this.level().addFreshEntity(sphere);
         this.level().broadcastEntityEvent(sphere, (byte)4);
      }
   }

   public SkrythePartEntity[] getBodyParts() {
      return this.parts;
   }

   public SkrythePartEntity getHeadPart() {
      return this.head;
   }

   public double tryRoar() {
      if (!this.isAttacking() && this.tickCount - this.lastRoar >= 300 && !this.isAerial() && this.getTarget() != null && this.getTarget().isAlive()) {
         AbstractLargeMonster.RelativePosition pos = this.getTargetRelativePosition(this.getTarget());
         double score;
         if (pos == AbstractLargeMonster.RelativePosition.FRONT) {
            score = 1.0;
         } else {
            if (pos == AbstractLargeMonster.RelativePosition.BACK
               || pos == AbstractLargeMonster.RelativePosition.BACK_LEFT
               || pos == AbstractLargeMonster.RelativePosition.BACK_RIGHT) {
               return 5.0;
            }

            score = 10.0;
         }

         double distanceSqr = this.distanceToSqr(this.getTarget());
         if (distanceSqr < 225.0) {
            score *= 10.0;
         } else {
            score *= 0.0;
         }

         if (this.isTargetHealing()) {
            score *= 5.0;
         }

         return Math.max(0.0, score);
      } else {
         return 0.0;
      }
   }

   public double tryTailSwipe() {
      if (this.isAttacking()
         || this.tickCount - this.lastTailSwipe < 250
         || this.isAerial()
         || this.getTarget() == null
         || !this.getTarget().isAlive()
         || !this.getTarget().onGround()) {
         return 0.0;
      } else if (this.distanceToSqr(this.getTarget()) > 225.0) {
         return 0.0;
      } else {
         double score = 15.0;
         AbstractLargeMonster.RelativePosition pos = this.getTargetRelativePosition(this.getTarget());
         if (pos == AbstractLargeMonster.RelativePosition.LEFT) {
            score *= 3.0;
         } else if (pos == AbstractLargeMonster.RelativePosition.BACK) {
            score *= 1.0;
         } else if (pos == AbstractLargeMonster.RelativePosition.BACK_LEFT) {
            score *= 2.0;
         } else if (pos == AbstractLargeMonster.RelativePosition.FRONT_LEFT) {
            score *= 1.5;
         } else {
            score *= 0.0;
         }

         return score;
      }
   }

   public double tryAirRoar() {
      if (!this.isAttacking() && this.tickCount - this.lastAirRoar >= 750 && this.isAerial() && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 25.0;
         double distance = (double)this.distanceTo(this.getTarget());
         if (distance > 20.0) {
            return 0.0;
         } else {
            if (distance < 10.0) {
               score += 15.0;
            }

            return score;
         }
      } else {
         return 0.0;
      }
   }

   public double tryWingSlap() {
      if (!this.isAttacking() && this.tickCount - this.lastWingSlap >= 100 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(5.0, 0.0, 2.0), 4.0, 6.0, 5.0);
         if (!targetInZone) {
            return 0.0;
         } else {
            double score = 30.0;
            if (this.isTargetHealing()) {
               score *= 3.0;
            }

            return score;
         }
      } else {
         return 0.0;
      }
   }

   public double tryTailSlam() {
      if (!this.isAttacking() && this.tickCount - this.lastTailSlam >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.distanceToSqr(this.getTarget()) < 100.0
            && (
               this.getTargetRelativePosition(this.getTarget()) == AbstractLargeMonster.RelativePosition.LEFT
                  || this.getTargetRelativePosition(this.getTarget()) == AbstractLargeMonster.RelativePosition.BACK_LEFT
                  || this.getTargetRelativePosition(this.getTarget()) == AbstractLargeMonster.RelativePosition.FRONT_LEFT
            );
         if (!targetInZone) {
            return 0.0;
         } else {
            double score = 30.0;
            if (this.isTargetHealing()) {
               score *= 3.0;
            }

            return score;
         }
      } else {
         return 0.0;
      }
   }

   public double tryFrontBite() {
      if (!this.isAttacking() && this.tickCount - this.lastFrontBite >= 100 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 4.0), 6.0, 6.0, 6.0);
         return !targetInZone ? 0.0 : 45.0;
      } else {
         return 0.0;
      }
   }

   public double tryWalkBite() {
      if (!this.isAttacking() && this.tickCount - this.lastWalkBite >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 7.0), 6.0, 6.0, 14.0);
         return !targetInZone ? 0.0 : 45.0;
      } else {
         return 0.0;
      }
   }

   public double tryCharge() {
      if (!this.isAttacking()
         && this.tickCount - this.lastCharge >= 500
         && !this.isAerial()
         && this.getTarget() != null
         && this.getTarget().isAlive()
         && this.getTarget().onGround()) {
         double distance = (double)this.distanceTo(this.getTarget());
         if (distance <= 30.0) {
            return 0.0;
         } else {
            double score = 30.0 + (distance - 30.0);
            if (this.isTargetHealing()) {
               score *= 3.0;
            }

            return score;
         }
      } else {
         return 0.0;
      }
   }

   public double tryRush() {
      if (!this.isAttacking() && this.tickCount - this.lastRush >= 300 && !this.isAerial() && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 15.0), 6.0, 12.0, 15.0);
         if (!targetInZone) {
            return 0.0;
         } else {
            double score = 30.0;
            if (this.isTargetBlocking()) {
               score *= 1.5;
            }

            if (this.isTargetRunningAway()) {
               score *= 4.0;
            }

            return score;
         }
      } else {
         return 0.0;
      }
   }

   public double tryAirTailSwipe() {
      if (!this.isAttacking() && this.tickCount - this.lastAirTailSwipe >= 200 && this.isAerial() && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), Vec3.ZERO, 4.0, 20.0, 20.0);
         return !targetInZone ? 0.0 : 35.0;
      } else {
         return 0.0;
      }
   }

   public double tryAirBite() {
      if (!this.isAttacking() && this.tickCount - this.lastAirBite >= 100 && this.isAerial() && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, -2.0, 15.0), 4.0, 9.0, 10.0);
         return !targetInZone ? 0.0 : 40.0;
      } else {
         return 0.0;
      }
   }

   public double tryAirKick() {
      if (!this.isAttacking() && this.tickCount - this.lastAirKick >= 50 && this.isAerial() && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, -4.0, 0.0), 8.0, 8.0, 8.0);
         return !targetInZone ? 0.0 : 40.0;
      } else {
         return 0.0;
      }
   }

   public double tryAirOrb() {
      if (!this.isAttacking() && this.tickCount - this.lastAirOrb >= 150 && this.isAerial() && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 30.0), 2.0, 30.0, 30.0);
         return !targetInZone ? 0.0 : 30.0;
      } else {
         return 0.0;
      }
   }

   public double tryStomp() {
      if (this.isEnraged()
         && !this.isAttacking()
         && this.tickCount - this.lastStomp >= 500
         && !this.isAerial()
         && this.getTarget() != null
         && this.getTarget().isAlive()
         && this.getTarget().onGround()) {
         double distance = (double)this.distanceTo(this.getTarget());
         if (distance >= 7.0) {
            return 0.0;
         } else {
            double score = 60.0 - distance * 2.0;
            return Math.max(0.0, score);
         }
      } else {
         return 0.0;
      }
   }

   public double tryLegStomp() {
      if (!this.isAttacking()
         && this.tickCount - this.lastLegStomp >= 200
         && !this.isAerial()
         && this.getTarget() != null
         && this.getTarget().isAlive()
         && this.getTarget().onGround()) {
         double distance = (double)this.distanceTo(this.getTarget());
         if (distance >= 5.0) {
            return 0.0;
         } else {
            double score = 35.0 - distance * 2.0;
            return Math.max(0.0, score);
         }
      } else {
         return 0.0;
      }
   }

   public double tryStuckAttack() {
      if (this.getTarget() != null && !this.isAttacking() && this.isStuck() && this.hasLineOfSight(this.getTarget())) {
         boolean onCooldown = this.isAerial() ? this.tickCount - this.lastAirOrb < 70 : this.tickCount - this.lastGroundOrb < 70;
         return onCooldown ? 0.0 : 100.0;
      } else {
         return 0.0;
      }
   }

   public double tryAerialAssault() {
      if (this.isEnraged()
         && !this.isAttacking()
         && this.tickCount - this.lastAerialAssault >= 1500
         && this.isAerial()
         && this.getTarget() != null
         && this.getTarget().isAlive()
         && !(this.distanceToSqr(this.getTarget()) <= 1225.0)) {
         int RISE_HEIGHT = 40;
         MutableBlockPos checkPos = this.blockPosition().mutable();

         for (int i = 1; i <= 40; i++) {
            if (!this.level().getBlockState(checkPos.move(Direction.UP)).isAir()) {
               return 0.0;
            }
         }

         return 80.0 + (double)(this.distanceTo(this.getTarget()) - 35.0F);
      } else {
         return 0.0;
      }
   }

   public double trySeismicRoar() {
      if (this.isEnraged()
         && !this.isAttacking()
         && this.tickCount - this.lastSeismicRoar >= 2000
         && this.getTarget() != null
         && this.getTarget().isAlive()
         && this.getTarget().onGround()) {
         double distanceSq = this.distanceToSqr(this.getTarget());
         return distanceSq >= 400.0 ? 0.0 : 75.0;
      } else {
         return 0.0;
      }
   }

   public double tryAirClaw() {
      if (!this.isAttacking() && this.tickCount - this.lastAirClaw >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 20.0), 10.0, 30.0, 20.0);
         if (targetInZone) {
            score = 50.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryTurn() {
      if (!this.isAttacking() && !this.isAerial() && this.getTarget() != null && this.getTarget().isAlive() && this.tickCount - this.lastTurn >= 50) {
         Vec3 vecToTarget = this.getTarget().position().subtract(this.position()).normalize();
         double dotProduct = vecToTarget.dot(this.getLookAngle());
         if (dotProduct > 0.25) {
            return 0.0;
         } else {
            double score = (1.0 - dotProduct) * 15.0;
            return 1.0;
         }
      } else {
         return 0.0;
      }
   }

   public double tryGlance() {
      if (!this.isAttacking()
         && !this.isAerial()
         && this.findNthHighestThreat(2) != null
         && this.findNthHighestThreat(2).isAlive()
         && this.tickCount - this.lastGlance >= 200
         && this.lastUsedAbility != SkrytheEntity.Ability.TURN) {
         LivingEntity target = this.findNthHighestThreat(2);
         Vec3 vecToTarget = target.position().subtract(this.position()).normalize();
         double dotProduct = vecToTarget.dot(this.getLookAngle());
         return dotProduct > 0.25 ? 0.0 : 1.0;
      } else {
         return 0.0;
      }
   }

   public double tryAirDash() {
      if (this.getTarget() != null
         && this.isAerial()
         && !this.isAttacking()
         && this.tickCount - this.lastAirDash >= 100
         && this.getTarget().isAlive()
         && this.lastUsedAbility != SkrytheEntity.Ability.AIR_DASH) {
         double score = 0.0;
         Vec3 vecToTarget = this.getTarget().position().subtract(this.position()).normalize();
         double dotProduct = vecToTarget.dot(this.getLookAngle());
         if (dotProduct > 0.25) {
            return 0.0;
         } else {
            return this.distanceToSqr(this.getTarget().position()) > 1600.0 ? 0.0 : 5.0;
         }
      } else {
         return 0.0;
      }
   }

   public double tryAirTailSlam() {
      if (this.getTarget() != null && this.isAerial() && !this.isAttacking() && this.tickCount - this.lastAirTailSlam >= 600 && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 5.0), 10.0, 10.0, 8.0);
         if (targetInZone) {
            score = 30.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryHalt() {
      return this.getTarget() != null
            && !this.isAttacking()
            && this.tickCount - this.lastHalt >= 250
            && this.getTarget().isAlive()
            && this.lastUsedAbility != SkrytheEntity.Ability.HALT
            && this.lastAbilityTick - this.tickCount <= 100
            && !this.isEnraged()
         ? 30.0
         : 0.0;
   }

   public double tryFly() {
      if (this.getTarget() != null && this.onGround() && !this.isAerial() && this.flightCooldown <= 0 && !this.isAttacking()) {
         double score = 0.0;
         double horizontalDistanceSq = this.getTarget().distanceToSqr(this.getX(), this.getY(), this.getZ());
         if (horizontalDistanceSq > 1024.0) {
            score = 60.0 + (Math.sqrt(horizontalDistanceSq) - 32.0);
         }

         if (horizontalDistanceSq < 36.0 && this.ticksStuckClose > 80) {
            this.ticksStuckClose = 0;
            score = Math.max(score, 80.0);
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryOrbFly() {
      if (this.getTarget() == null || !this.onGround() || this.isAerial() || this.isAttacking() || this.tickCount - this.lastOrbFly < 1000) {
         return 0.0;
      } else if (this.getHealth() / this.getMaxHealth() >= 0.75F) {
         return 0.0;
      } else {
         double score = 0.0;
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 2.0), 6.0, 12.0, 6.0);
         if (targetInZone) {
            score = 30.0;
         }

         if (this.isTargetAttacking()) {
            score *= 2.0;
         }

         if (this.lastUsedAbility == SkrytheEntity.Ability.AIR_TAIL_SLAM) {
            score *= 3.0;
         }

         return score;
      }
   }

   public double tryLand() {
      if (this.getTarget() == null || !this.isAerial() || this.landingCooldown > 0 || this.isAttacking()) {
         return 0.0;
      } else if (this.ticksSpentFlying < 100 && !this.isEnraged()) {
         return 0.0;
      } else {
         double score = 0.0;
         if (this.ticksSpentFlying > 600) {
            score = 100.0;
         }

         double horizontalDistanceSq = this.getTarget().distanceToSqr(this.getX(), this.getY(), this.getZ());
         boolean isUnderneath = horizontalDistanceSq < 16.0 && this.getTarget().getY() < this.getY() - 4.0;
         if (isUnderneath) {
            score = Math.max(score, 70.0);
         }

         return score + (double)this.ticksSpentFlying / 20.0;
      }
   }

   public BehaviorStatus startAerialAssault() {
      this.setCurrentAbility(SkrytheEntity.Ability.AERIAL_ASSAULT);
      this.lastAerialAssault = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTurn() {
      this.setCurrentAbility(SkrytheEntity.Ability.TURN);
      this.lastTurn = this.tickCount;
      this.turnTarget = this.getTarget();
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startGlance() {
      this.setCurrentAbility(SkrytheEntity.Ability.TURN);
      this.lastGlance = this.tickCount;
      this.turnTarget = this.findNthHighestThreat(2);
      this.applyTemporaryThreat(this.findNthHighestThreat(2).getUUID(), 1000.0F, 100);
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startAirDash() {
      this.setCurrentAbility(SkrytheEntity.Ability.AIR_DASH);
      this.lastAirDash = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startAirTailSlam() {
      this.setCurrentAbility(SkrytheEntity.Ability.AIR_TAIL_SLAM);
      this.lastAirTailSlam = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startHalt() {
      this.setCurrentAbility(SkrytheEntity.Ability.HALT);
      this.lastHalt = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startOrbFly() {
      this.setCurrentAbility(SkrytheEntity.Ability.ORB_FLY);
      this.lastOrbFly = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSeismicRoar() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.SEISMIC_ROAR) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.SEISMIC_ROAR);
         this.lastSeismicRoar = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startLand() {
      if (!this.isAerial()) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.LAND);
         return BehaviorStatus.SUCCESS;
      }
   }

   public BehaviorStatus startFly() {
      if (this.isAerial()) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.FLY);
         this.lastAirTailSlam = this.tickCount;
         return BehaviorStatus.SUCCESS;
      }
   }

   public BehaviorStatus startAirOrb() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_ORB) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.AIR_ORB);
         this.lastAirOrb = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startStuckAttack() {
      if (this.isStuckForLongerThan(10)) {
         if (!this.isEnraged()) {
            this.setWantsToEnrage(true);
         }
      } else if (this.isStuckForLongerThan(2)) {
         if (this.isAerial()) {
            this.setCurrentAbility(SkrytheEntity.Ability.AIR_ORB);
            this.lastAirOrb = this.tickCount;
            return BehaviorStatus.SUCCESS;
         }

         this.setCurrentAbility(SkrytheEntity.Ability.GROUND_ORB);
         this.lastGroundOrb = this.tickCount;
         return BehaviorStatus.SUCCESS;
      }

      return BehaviorStatus.FAILURE;
   }

   public BehaviorStatus startAirKick() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_KICK) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.AIR_KICK);
         this.lastAirKick = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startAirClaw() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_CLAW) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.AIR_CLAW);
         this.lastAirClaw = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startRush() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.RUSH) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.RUSH);
         this.lastRush = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startAirBite() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_BITE) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.AIR_BITE);
         this.lastAirBite = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startAirTailSwipe() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAILSWIPE) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.AIR_TAILSWIPE);
         this.lastAirTailSwipe = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startLegStomp() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.LEG_STOMP) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.LEG_STOMP);
         this.lastLegStomp = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startStomp() {
      this.setCurrentAbility(SkrytheEntity.Ability.STOMP);
      this.lastStomp = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startCharge() {
      if (this.getChargeState() == SkrytheEntity.ChargeState.SLAM.ordinal()) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.CHARGE);
         this.lastCharge = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startFrontBite() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.FRONT_BITE) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.FRONT_BITE);
         this.lastFrontBite = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startWalkBite() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.WALK_BITE) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.WALK_BITE);
         this.lastWalkBite = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startTailSlam() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.TAIL_SLAM) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.TAIL_SLAM);
         this.lastTailSlam = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startWingSlap() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.WING_SLAP) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.WING_SLAP);
         this.lastWingSlap = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startRoar() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.ROAR) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.ROAR);
         this.lastRoar = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startAirRoar() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_ROAR) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.AIR_ROAR);
         this.lastAirRoar = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus startTailSwipe() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.TAILSWIPE) {
         return BehaviorStatus.SUCCESS;
      } else {
         this.setCurrentAbility(SkrytheEntity.Ability.TAILSWIPE);
         this.lastTailSwipe = this.tickCount;
         return BehaviorStatus.RUNNING;
      }
   }

   public BehaviorStatus updateGroundMovement(LivingEntity target) {
      if (this.isTame() && this.getTamedStance() == AbstractLargeMonster.TamedStance.FOLLOWING) {
         return BehaviorStatus.FAILURE;
      } else if (this.isAttacking()) {
         return BehaviorStatus.FAILURE;
      } else if (target != null && target.isAlive()) {
         if (this.distanceToSqr(target) <= 36.0) {
            this.getNavigation().stop();
            return BehaviorStatus.SUCCESS;
         } else {
            if (this.pathUpdateCooldown <= 0) {
               this.pathUpdateCooldown = 25;
               Vec3 predictedPos = target.position();
               BlockPos targetPos = BlockPos.containing(predictedPos);
               Path currentPath = this.getNavigation().getPath();
               boolean pathStillGood = currentPath != null && !currentPath.isDone() && currentPath.getTarget().distSqr(targetPos) <= 9.0;
               if (!pathStillGood) {
                  Path path = this.getNavigation().createPath(targetPos, 0);
                  if (path != null && !path.isDone()) {
                     this.getNavigation().moveTo(path, 1.0);
                  }
               }
            }

            return this.getNavigation().isInProgress() ? BehaviorStatus.RUNNING : BehaviorStatus.SUCCESS;
         }
      } else {
         this.getNavigation().stop();
         return BehaviorStatus.FAILURE;
      }
   }

   public BehaviorStatus updateGroundMovement() {
      return this.updateGroundMovement(this.getTarget());
   }

   public BehaviorStatus updateAerialMovement(LivingEntity target) {
      if (this.isTame() && this.getTamedStance() == AbstractLargeMonster.TamedStance.FOLLOWING) {
         return BehaviorStatus.FAILURE;
      } else {
         double HOVER_ALTITUDE_ABOVE_TARGET = 2.0;
         double VERTICAL_TOLERANCE = 1.0;
         double MAX_ENGAGEMENT_DISTANCE_SQUARED = 64.0;
         int CHASE_DELAY_TICKS = 0;
         int COAST_DURATION_TICKS = 15;
         double CHASE_SPEED = 1.2;
         double APPROACH_SPEED = 0.4;
         double HOVER_SPEED = 0.2;
         if (this.isAttacking()) {
            this.timeTargetOutOfRange = 0;
            this.timeInRange = 0;
            this.getNavigation().stop();
            return BehaviorStatus.FAILURE;
         } else if (target != null && target.isAlive()) {
            Vec3 dragonPos = this.position();
            Vec3 targetPos = target.position();
            double dX = dragonPos.x() - targetPos.x();
            double dZ = dragonPos.z() - targetPos.z();
            double horizontalDistanceSq = dX * dX + dZ * dZ;
            double destinationX;
            double destinationZ;
            double dynamicSpeed;
            if (horizontalDistanceSq > 64.0) {
               this.timeInRange = 0;
               this.timeTargetOutOfRange++;
               if (this.timeTargetOutOfRange > 0) {
                  destinationX = targetPos.x();
                  destinationZ = targetPos.z();
                  dynamicSpeed = 1.2;
               } else {
                  destinationX = dragonPos.x();
                  destinationZ = dragonPos.z();
                  dynamicSpeed = 0.2;
               }
            } else {
               this.timeTargetOutOfRange = 0;
               this.timeInRange++;
               float progress = (float)this.timeInRange / 15.0F;
               progress = Mth.clamp(progress, 0.0F, 1.0F);
               dynamicSpeed = Mth.lerp((double)progress, 0.4, 0.2);
               if (this.timeInRange < 15) {
                  destinationX = targetPos.x();
                  destinationZ = targetPos.z();
               } else {
                  destinationX = dragonPos.x();
                  destinationZ = dragonPos.z();
               }
            }

            double idealAltitude = targetPos.y() + 2.0;
            double destinationY;
            if (Math.abs(dragonPos.y() - idealAltitude) > 1.0) {
               destinationY = idealAltitude;
            } else {
               destinationY = dragonPos.y();
            }

            if (this.pathRecalcTicks > 0) {
               this.pathRecalcTicks--;
            }

            if (!this.getNavigation().isDone() && this.pathRecalcTicks > 0) {
               this.getNavigation().setSpeedModifier(dynamicSpeed);
            } else {
               boolean pathFound = this.getNavigation().moveTo(destinationX, destinationY, destinationZ, dynamicSpeed);
               this.pathRecalcTicks = pathFound ? 10 : 20;
            }

            return BehaviorStatus.RUNNING;
         } else {
            return BehaviorStatus.FAILURE;
         }
      }
   }

   public BehaviorStatus updateAerialMovement() {
      return this.updateAerialMovement(this.getTarget());
   }

   @Override
   protected void registerServerAnimations() {
      this.animationPlayer.registerAnimation("walk", SkrytheServerAnimations.walk);
      this.animationPlayer.registerAnimation("front_bite", SkrytheServerAnimations.front_bite);
      this.animationPlayer.registerAnimation("start_flying", SkrytheServerAnimations.start_flying);
      this.animationPlayer.registerAnimation("stop_flying", SkrytheServerAnimations.stop_flying);
      this.animationPlayer.registerAnimation("hover_to_flying", SkrytheServerAnimations.hover_to_flying);
      this.animationPlayer.registerAnimation("flying_to_hover", SkrytheServerAnimations.flying_to_hover);
      this.animationPlayer.registerAnimation("tailswipe", SkrytheServerAnimations.tailswipe);
      this.animationPlayer.registerAnimation("roar_right", SkrytheServerAnimations.roar_right);
      this.animationPlayer.registerAnimation("roar_left", SkrytheServerAnimations.roar_left);
      this.animationPlayer.registerAnimation("roar_front", SkrytheServerAnimations.roar_front);
      this.animationPlayer.registerAnimation("air_tailswipe", SkrytheServerAnimations.air_tailswipe);
      this.animationPlayer.registerAnimation("air_bite", SkrytheServerAnimations.air_bite);
      this.animationPlayer.registerAnimation("air_roar", SkrytheServerAnimations.air_roar);
      this.animationPlayer.registerAnimation("rush", SkrytheServerAnimations.rush);
      this.animationPlayer.registerAnimation("enraged_rush_base", SkrytheServerAnimations.enraged_rush_base);
      this.animationPlayer.registerAnimation("tail_slam", SkrytheServerAnimations.tail_slam);
      this.animationPlayer.registerAnimation("charge", SkrytheServerAnimations.charge);
      this.animationPlayer.registerAnimation("charge_start", SkrytheServerAnimations.charge_start);
      this.animationPlayer.registerAnimation("charge_end", SkrytheServerAnimations.charge_end);
      this.animationPlayer.registerAnimation("stomp", SkrytheServerAnimations.stomp);
      this.animationPlayer.registerAnimation("stomp_start", SkrytheServerAnimations.stomp_start);
      this.animationPlayer.registerAnimation("stomp_end", SkrytheServerAnimations.stomp_end);
      this.animationPlayer.registerAnimation("air_enrage", SkrytheServerAnimations.air_enrage);
      this.animationPlayer.registerAnimation("ground_enrage", SkrytheServerAnimations.ground_enrage);
      this.animationPlayer.registerAnimation("leg_stomp", SkrytheServerAnimations.leg_stomp);
      this.animationPlayer.registerAnimation("wing_slap", SkrytheServerAnimations.wing_slap);
      this.animationPlayer.registerAnimation("enraged_front_bite_base", SkrytheServerAnimations.enraged_front_bite_base);
      this.animationPlayer.registerAnimation("enraged_front_bite_success", SkrytheServerAnimations.enraged_front_bite_success);
      this.animationPlayer.registerAnimation("enraged_front_bite_fail", SkrytheServerAnimations.enraged_front_bite_fail);
      this.animationPlayer.registerAnimation("enraged_rush_slide", SkrytheServerAnimations.enraged_rush_slide);
      this.animationPlayer.registerAnimation("enraged_rush_turn", SkrytheServerAnimations.enraged_rush_turn);
      this.animationPlayer.registerAnimation("enraged_rush_rerush", SkrytheServerAnimations.enraged_rush_rerush);
      this.animationPlayer.registerAnimation("enraged_rush_end", SkrytheServerAnimations.enraged_rush_end);
      this.animationPlayer.registerAnimation("air_kick", SkrytheServerAnimations.air_kick);
      this.animationPlayer.registerAnimation("air_orb", SkrytheServerAnimations.air_orb);
      this.animationPlayer.registerAnimation("enraged_air_orb", SkrytheServerAnimations.enraged_air_orb);
      this.animationPlayer.registerAnimation("ground_orb", SkrytheServerAnimations.ground_orb);
      this.animationPlayer.registerAnimation("aerial_assault_rise", SkrytheServerAnimations.aerial_assault_rise);
      this.animationPlayer.registerAnimation("aerial_assault_transition", SkrytheServerAnimations.aerial_assault_transition);
      this.animationPlayer.registerAnimation("aerial_assault_dive", SkrytheServerAnimations.aerial_assault_dive);
      this.animationPlayer.registerAnimation("aerial_assault_crash", SkrytheServerAnimations.aerial_assault_crash);
      this.animationPlayer.registerAnimation("seismic_roar", SkrytheServerAnimations.seismic_roar);
      this.animationPlayer.registerAnimation("ground_stagger", SkrytheServerAnimations.ground_stagger);
      this.animationPlayer.registerAnimation("ground_stagger", SkrytheServerAnimations.ground_stagger);
      this.animationPlayer.registerAnimation("air_stagger", SkrytheServerAnimations.air_stagger);
      this.animationPlayer.registerAnimation("ground_topple", SkrytheServerAnimations.ground_topple);
      this.animationPlayer.registerAnimation("air_topple_fall", SkrytheServerAnimations.air_topple_fall);
      this.animationPlayer.registerAnimation("air_topple_crash", SkrytheServerAnimations.air_topple_crash);
      this.animationPlayer.registerAnimation("air_topple_start", SkrytheServerAnimations.air_topple_start);
      this.animationPlayer.registerAnimation("turn_left", SkrytheServerAnimations.turn_left);
      this.animationPlayer.registerAnimation("turn_right", SkrytheServerAnimations.turn_right);
      this.animationPlayer.registerAnimation("sit", SkrytheServerAnimations.sit);
      this.animationPlayer.registerAnimation("start_sit", SkrytheServerAnimations.start_sit);
      this.animationPlayer.registerAnimation("end_sit", SkrytheServerAnimations.end_sit);
      this.animationPlayer.registerAnimation("flapping", SkrytheServerAnimations.flapping);
      this.animationPlayer.registerAnimation("fly", SkrytheServerAnimations.fly);
      this.animationPlayer.registerAnimation("hover", SkrytheServerAnimations.hover);
      this.animationPlayer.registerAnimation("ground_tail_cut", SkrytheServerAnimations.ground_tail_cut);
      this.animationPlayer.registerAnimation("air_tail_cut_start", SkrytheServerAnimations.air_tail_cut_start);
      this.animationPlayer.registerAnimation("air_tail_cut_fall", SkrytheServerAnimations.air_tail_cut_fall);
      this.animationPlayer.registerAnimation("air_tail_cut_crash", SkrytheServerAnimations.air_tail_cut_crash);
      this.animationPlayer.registerAnimation("ground_right_wing_break", SkrytheServerAnimations.ground_right_wing_break);
      this.animationPlayer.registerAnimation("ground_left_wing_break", SkrytheServerAnimations.ground_left_wing_break);
      this.animationPlayer.registerAnimation("air_right_wing_break", SkrytheServerAnimations.air_right_wing_break);
      this.animationPlayer.registerAnimation("air_left_wing_break", SkrytheServerAnimations.air_left_wing_break);
      this.animationPlayer.registerAnimation("orb_fly", SkrytheServerAnimations.orb_fly);
      this.animationPlayer.registerAnimation("air_dash_turn_right", SkrytheServerAnimations.air_dash_turn_right);
      this.animationPlayer.registerAnimation("air_dash_turn_left", SkrytheServerAnimations.air_dash_turn_left);
      this.animationPlayer.registerAnimation("air_dash_move", SkrytheServerAnimations.air_dash_move);
      this.animationPlayer.registerAnimation("air_dash_stop_right", SkrytheServerAnimations.air_dash_stop_right);
      this.animationPlayer.registerAnimation("air_dash_stop_left", SkrytheServerAnimations.air_dash_stop_left);
      this.animationPlayer.registerAnimation("air_claw", SkrytheServerAnimations.air_claw);
      this.animationPlayer.registerAnimation("air_halt", SkrytheServerAnimations.air_halt);
      this.animationPlayer.registerAnimation("ground_halt", SkrytheServerAnimations.ground_halt);
      this.animationPlayer.registerAnimation("air_tail_slam", SkrytheServerAnimations.air_tail_slam);
      this.animationPlayer.registerAnimation("start_fly_fail", SkrytheServerAnimations.start_fly_fail);
      this.animationPlayer.registerAnimation("walk_bite", SkrytheServerAnimations.walk_bite);
      this.animationPlayer.registerAnimation("left_flinch", SkrytheServerAnimations.left_flinch);
      this.animationPlayer.registerAnimation("right_flinch", SkrytheServerAnimations.right_flinch);
      this.animationPlayer.registerAnimation("front_flinch", SkrytheServerAnimations.front_flinch);
      this.animationPlayer.registerAnimation("body_flinch", SkrytheServerAnimations.body_flinch);
   }

   private void updateServerWalk() {
   }

   @Override
   protected String getBoneNameForPart(LargeMonsterPartEntity<?> part) {
      if (part == this.head) {
         return "head";
      } else if (part == this.right_wing1) {
         return "right_wing_anchor";
      } else if (part == this.right_wing2) {
         return "right_wing2";
      } else if (part == this.left_wing1) {
         return "left_wing_anchor";
      } else if (part == this.left_wing2) {
         return "left_wing2";
      } else if (part == this.tail) {
         return "tail";
      } else if (part == this.tail1) {
         return "tail1";
      } else if (part == this.tail2) {
         return "tail2";
      } else if (part == this.tail3) {
         return "tail3";
      } else if (part == this.tail4) {
         return "tail4";
      } else if (part == this.tail5) {
         return "tail5";
      } else if (part == this.tail6) {
         return "tail6";
      } else {
         return part == this.tail7 ? "tail7" : null;
      }
   }

   @Override
   protected Map<String, String> getBoneHierarchy() {
      return SKRYTHE_HIERARCHY;
   }

   @Override
   protected Map<String, Vec3> getDefaultOffsets() {
      return SKRYTHE_DEFAULT_OFFSETS;
   }

   @Override
   protected Map<String, Vec3> getDefaultRotations() {
      return SKRYTHE_DEFAULT_ROTATIONS;
   }

   private boolean isTailPart(SkrythePartEntity part) {
      return part == this.tail
         || part == this.tail1
         || part == this.tail2
         || part == this.tail3
         || part == this.tail4
         || part == this.tail5
         || part == this.tail6
         || part == this.tail7;
   }

   private boolean isRightWingPart(SkrythePartEntity part) {
      return part == this.right_wing1 || part == this.right_wing2;
   }

   private boolean isLeftWingPart(SkrythePartEntity part) {
      return part == this.left_wing1 || part == this.left_wing2;
   }

   @Override
   protected void setupAnimationStates() {
      this.idleAnimation();
      this.sitAnimation();
      this.startFlyingAnimation();
      this.stopFlyingAnimation();
      this.flappingAnimation();
      this.flyingAnimation();
      this.hoveringAnimation();
      this.roarAnimation();
      this.tailswipeAnimation();
      this.airTailSwipeAnimation();
      this.airBiteAnimation();
      this.airRoarAnimation();
      this.airKickAnimation();
      this.biteAnimation();
      this.kickAnimation();
      this.chargeAnimation();
      this.stompAnimation();
      this.enrageAnimation();
      this.rushAnimation();
      this.orbAnimation();
      this.aerialAssaultAnimation();
      this.seismicRoarAnimation();
      this.staggerAnimation();
      this.toppleAnimation();
      this.turnAnimation();
      this.deathAnimation();
      this.tailCutAnimation();
      this.wingBreakAnimation();
      this.airDashAnimation();
      this.airClawAnimation();
      this.haltAnimation();
      this.airTailSlamAnimation();
      this.flinchAnimation();
   }

   private void idleAnimation() {
      if (!this.idleAnimation.isStarted() && !this.isFlying()) {
         this.idleAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("idle", 1.0F);
      } else {
         this.animationPlayer.stopAnimation("idle");
      }
   }

   private void airDashAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.AIR_DASH || this.getAirDashState() != SkrytheEntity.AirDashState.TURN_LEFT.ordinal()) {
         this.airDashTurnLeftAnimation.stop();
         this.animationPlayer.stopAnimation("air_dash_turn_left");
      } else if (!this.airDashTurnLeftAnimation.isStarted()) {
         this.airDashTurnLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_dash_turn_left", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.AIR_DASH || this.getAirDashState() != SkrytheEntity.AirDashState.TURN_RIGHT.ordinal()) {
         this.airDashTurnRightAnimation.stop();
         this.animationPlayer.stopAnimation("air_dash_turn_right");
      } else if (!this.airDashTurnRightAnimation.isStarted()) {
         this.airDashTurnRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_dash_turn_right", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.AIR_DASH || this.getAirDashState() != SkrytheEntity.AirDashState.MOVE.ordinal()) {
         this.airDashMoveAnimation.stop();
         this.animationPlayer.stopAnimation("air_dash_move");
      } else if (!this.airDashMoveAnimation.isStarted()) {
         this.airDashMoveAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_dash_move", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.AIR_DASH || this.getAirDashState() != SkrytheEntity.AirDashState.STOP_LEFT.ordinal()) {
         this.airDashStopLeftAnimation.stop();
         this.animationPlayer.stopAnimation("air_dash_stop_left");
      } else if (!this.airDashStopLeftAnimation.isStarted()) {
         this.airDashStopLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_dash_stop_left", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.AIR_DASH || this.getAirDashState() != SkrytheEntity.AirDashState.STOP_RIGHT.ordinal()) {
         this.airDashStopRightAnimation.stop();
         this.animationPlayer.stopAnimation("air_dash_stop_right");
      } else if (!this.airDashStopRightAnimation.isStarted()) {
         this.airDashStopRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_dash_stop_right", 1.0F);
      }
   }

   private void airClawAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_CLAW) {
         if (!this.airClawAnimation.isStarted()) {
            this.airClawAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("air_claw", 1.0F);
         }
      } else {
         this.airClawAnimation.stop();
         this.animationPlayer.stopAnimation("air_claw");
      }
   }

   private void airTailSlamAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAIL_SLAM) {
         if (!this.airTailSlamAnimation.isStarted()) {
            this.airTailSlamAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("air_tail_slam", 0.8F);
         }
      } else {
         this.airTailSlamAnimation.stop();
         this.animationPlayer.stopAnimation("air_tail_slam");
      }
   }

   private void haltAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.HALT || this.isAerial()) {
         this.groundHaltAnimation.stop();
         this.animationPlayer.stopAnimation("ground_halt");
      } else if (!this.groundHaltAnimation.isStarted()) {
         this.groundHaltAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_halt", 1.2F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.HALT || !this.isAerial()) {
         this.airHaltAnimation.stop();
         this.animationPlayer.stopAnimation("air_halt");
      } else if (!this.airHaltAnimation.isStarted()) {
         this.airHaltAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_halt", 1.0F);
      }
   }

   private void deathAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.DEATH) {
         if (!this.deathAnimation.isStarted()) {
            this.deathAnimation.start(this.tickCount);
         }
      } else {
         this.deathAnimation.stop();
      }
   }

   private void sitAnimation() {
      boolean canSit = this.getTamedStance() == AbstractLargeMonster.TamedStance.SITTING
         && !this.isAerial()
         && !this.isAttacking()
         && !this.isVehicle()
         && this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER;
      if (canSit) {
         if (!this.sitStartAnimation.isStarted()) {
            this.sitStartAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("start_sit", 1.0F);
         } else if (!this.animationPlayer.isPlaying("start_sit")) {
            this.animationPlayer.playAnimation("sit", 1.0F);
         }
      } else if (!this.isAerial() && !this.isAttacking() && !this.isVehicle()) {
         if (this.sitStartAnimation.isStarted()
            && this.getTamedStance() != AbstractLargeMonster.TamedStance.SITTING
            && !this.sitEndAnimation.isStarted()
            && this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER) {
            this.sitStartAnimation.stop();
            this.sitEndAnimation.start(this.tickCount);
            this.animationPlayer.stopAnimation("start_sit");
            this.animationPlayer.playAnimation("end_sit", 1.0F);
            this.animationPlayer.stopAnimation("sit");
         } else if (this.sitEndAnimation.getAccumulatedTime() > 2000L) {
            this.sitStartAnimation.stop();
            this.sitEndAnimation.stop();
            this.animationPlayer.stopAnimation("start_sit");
            this.animationPlayer.stopAnimation("end_sit");
            this.animationPlayer.stopAnimation("sit");
         } else {
            this.sitStartAnimation.stop();
            this.animationPlayer.stopAnimation("start_sit");
            this.animationPlayer.stopAnimation("sit");
         }
      } else {
         this.sitStartAnimation.stop();
         this.sitEndAnimation.stop();
         this.animationPlayer.stopAnimation("start_sit");
         this.animationPlayer.stopAnimation("end_sit");
         this.animationPlayer.stopAnimation("sit");
      }
   }

   private void staggerAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.FRONT_STAGGER
         || this.isAerial()) {
         this.groundStaggerAnimation.stop();
         this.animationPlayer.stopAnimation("ground_stagger");
      } else if (!this.groundStaggerAnimation.isStarted()) {
         this.groundStaggerAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_stagger", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.FRONT_STAGGER
         || !this.isAerial()) {
         this.airStaggerAnimation.stop();
         this.animationPlayer.stopAnimation("air_stagger");
      } else if (!this.airStaggerAnimation.isStarted()) {
         this.airStaggerAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_stagger", 0.8F);
      }
   }

   private void toppleAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TOPPLE || this.isAerial()) {
         this.groundToppleAnimation.stop();
         this.animationPlayer.stopAnimation("ground_topple");
      } else if (!this.groundToppleAnimation.isStarted()) {
         this.groundToppleAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_topple", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TOPPLE
         || !this.isAerial()
         || this.getAirToppleState() != SkrytheEntity.AirToppleState.START.ordinal()) {
         this.airToppleStartAnimation.stop();
         this.animationPlayer.stopAnimation("air_topple_start");
      } else if (!this.airToppleStartAnimation.isStarted()) {
         this.airToppleStartAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_topple_start", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TOPPLE
         || !this.isAerial()
         || this.getAirToppleState() != SkrytheEntity.AirToppleState.FALL.ordinal()) {
         this.airToppleFallAnimation.stop();
         this.animationPlayer.stopAnimation("air_topple_fall");
      } else if (!this.airToppleFallAnimation.isStarted()) {
         this.airToppleFallAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_topple_fall", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TOPPLE
         || !this.isAerial()
         || this.getAirToppleState() != SkrytheEntity.AirToppleState.CRASH.ordinal()) {
         this.airToppleCrashAnimation.stop();
         this.animationPlayer.stopAnimation("air_topple_crash");
      } else if (!this.airToppleCrashAnimation.isStarted()) {
         this.airToppleCrashAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_topple_crash", 0.8F);
      }
   }

   private void tailCutAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TAIL_CUT || this.isAerial()) {
         this.groundTailCutAnimation.stop();
         this.animationPlayer.stopAnimation("ground_tail_cut");
      } else if (!this.groundTailCutAnimation.isStarted()) {
         this.groundTailCutAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_tail_cut", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TAIL_CUT
         || !this.isAerial()
         || this.getAirTailCutState() != SkrytheEntity.AirTailCutState.START.ordinal()) {
         this.airTailCutStartAnimation.stop();
         this.animationPlayer.stopAnimation("air_tail_cut_start");
      } else if (!this.airTailCutStartAnimation.isStarted()) {
         this.airTailCutStartAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_tail_cut_start", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TAIL_CUT
         || !this.isAerial()
         || this.getAirTailCutState() != SkrytheEntity.AirTailCutState.FALL.ordinal()) {
         this.airTailCutFallAnimation.stop();
         this.animationPlayer.stopAnimation("air_tail_cut_fall");
      } else if (!this.airTailCutFallAnimation.isStarted()) {
         this.airTailCutFallAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_tail_cut_fall", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.TAIL_CUT
         || !this.isAerial()
         || this.getAirTailCutState() != SkrytheEntity.AirTailCutState.CRASH.ordinal()) {
         this.airTailCutCrashAnimation.stop();
         this.animationPlayer.stopAnimation("air_tail_cut_crash");
      } else if (!this.airTailCutCrashAnimation.isStarted()) {
         this.airTailCutCrashAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_tail_cut_crash", 1.0F);
      }
   }

   private void wingBreakAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.RIGHT_STAGGER
         || this.isAerial()) {
         this.groundRightWingBreakAnimation.stop();
         this.animationPlayer.stopAnimation("ground_right_wing_break");
      } else if (!this.groundRightWingBreakAnimation.isStarted()) {
         this.groundRightWingBreakAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_right_wing_break", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.RIGHT_STAGGER
         || !this.isAerial()) {
         this.airRightWingBreakAnimation.stop();
         this.animationPlayer.stopAnimation("air_right_wing_break");
      } else if (!this.airRightWingBreakAnimation.isStarted()) {
         this.airRightWingBreakAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_right_wing_break", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.LEFT_STAGGER
         || this.isAerial()) {
         this.groundLeftWingBreakAnimation.stop();
         this.animationPlayer.stopAnimation("ground_left_wing_break");
      } else if (!this.groundLeftWingBreakAnimation.isStarted()) {
         this.groundLeftWingBreakAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_left_wing_break", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.STAGGER
         || this.getCurrentStaggerState() != SkrytheEntity.StaggerState.LEFT_STAGGER
         || !this.isAerial()) {
         this.airLeftWingBreakAnimation.stop();
         this.animationPlayer.stopAnimation("air_left_wing_break");
      } else if (!this.airLeftWingBreakAnimation.isStarted()) {
         this.airLeftWingBreakAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_left_wing_break", 0.8F);
      }
   }

   private void turnAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.TURN || this.getTurnState() != SkrytheEntity.TurnState.RIGHT.ordinal()) {
         this.turnRightAnimation.stop();
         this.animationPlayer.stopAnimation("turn_right");
      } else if (!this.turnRightAnimation.isStarted()) {
         this.turnRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_right", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.TURN || this.getTurnState() != SkrytheEntity.TurnState.LEFT.ordinal()) {
         this.turnLeftAnimation.stop();
         this.animationPlayer.stopAnimation("turn_left");
      } else if (!this.turnLeftAnimation.isStarted()) {
         this.turnLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_left", 1.0F);
      }
   }

   private void biteAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.WING_SLAP) {
         if (!this.wingSlapAnimation.isStarted()) {
            this.wingSlapAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("wing_slap", 1.0F);
         }
      } else {
         this.wingSlapAnimation.stop();
         this.animationPlayer.stopAnimation("wing_slap");
      }

      if (this.getCurrentAbility() == SkrytheEntity.Ability.FRONT_BITE) {
         if (!this.frontBiteAnimation.isStarted()) {
            this.frontBiteAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("front_bite", 1.0F);
         }
      } else {
         this.frontBiteAnimation.stop();
         this.animationPlayer.stopAnimation("front_bite");
      }

      if (this.wasFrontBitingLastTick && this.getCurrentAbility() != SkrytheEntity.Ability.FRONT_BITE) {
         this.frontBiteEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("front_bite_end", 1.0F);
      }

      if (this.getCurrentAbility() == SkrytheEntity.Ability.WALK_BITE) {
         if (!this.walkBiteAnimation.isStarted()) {
            this.walkBiteAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("walk_bite", 1.0F);
         }
      } else {
         this.walkBiteAnimation.stop();
         this.animationPlayer.stopAnimation("walk_bite");
      }

      if (this.wasWalkBitingLastTick && this.getCurrentAbility() != SkrytheEntity.Ability.WALK_BITE) {
         this.walkBiteEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("walk_bite_end", 1.0F);
      }

      this.wasFrontBitingLastTick = this.getCurrentAbility() == SkrytheEntity.Ability.FRONT_BITE;
      this.wasWalkBitingLastTick = this.getCurrentAbility() == SkrytheEntity.Ability.WALK_BITE;
   }

   private void startFlyingAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.FLY || this.getFlyState() != SkrytheEntity.FlyState.SUCCESS.ordinal()) {
         this.startFlyingAnimation.stop();
         this.animationPlayer.stopAnimation("start_flying");
      } else if (!this.startFlyingAnimation.isStarted()) {
         this.startFlyingAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("start_flying", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.FLY || this.getFlyState() != SkrytheEntity.FlyState.FAIL.ordinal()) {
         this.startFlyFailAnimation.stop();
         this.animationPlayer.stopAnimation("start_fly_fail");
      } else if (!this.startFlyFailAnimation.isStarted()) {
         this.startFlyFailAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("start_fly_fail", 0.8F);
      }
   }

   private void stopFlyingAnimation() {
      if (this.getLandState() == SkrytheEntity.LandState.LAND.ordinal()) {
         if (!this.stopFlyingAnimation.isStarted()) {
            this.stopFlyingAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("stop_flying", 1.0F);
         }
      } else {
         this.stopFlyingAnimation.stop();
         this.animationPlayer.stopAnimation("stop_flying");
      }
   }

   private void flyingAnimation() {
      boolean shouldFly = this.isFlying() && !this.isHovering() && !this.isAttacking() && this.isAerial();
      if (shouldFly) {
         if (!this.flyAnimation.isStarted()) {
            this.flyAnimation.start(this.tickCount);
            if (this.wasHoveringLastTick) {
               this.hoverToFlyingAnimation.start(this.tickCount);
               this.animationPlayer.playAnimation("hover_to_flying", 1.0F);
            }
         }
      } else {
         this.flyAnimation.stop();
         this.animationPlayer.stopAnimation("hover_to_flying");
      }

      this.wasHoveringLastTick = this.isHovering();
   }

   private void hoveringAnimation() {
      boolean shouldHover = !this.isFlying() && this.isHovering() && !this.isAttacking() && this.isAerial()
         || this.getCurrentAbility() == SkrytheEntity.Ability.AIR_DASH && this.getAirDashState() == SkrytheEntity.AirDashState.NONE.ordinal();
      if (shouldHover) {
         if (!this.hoverAnimation.isStarted()) {
            this.hoverAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("hover", 1.0F);
            if (this.wasFlyingLastTick) {
               this.flyingToHoverAnimation.start(this.tickCount);
               this.animationPlayer.playAnimation("flying_to_hover", 1.0F);
            }
         }
      } else {
         this.hoverAnimation.stop();
         this.animationPlayer.stopAnimation("hover");
         this.animationPlayer.stopAnimation("flying_to_hover");
      }

      this.wasFlyingLastTick = this.isFlying();
   }

   private void flappingAnimation() {
      if (this.isAerial()
         && (
            !this.isAttacking()
               || this.getCurrentAbility() == SkrytheEntity.Ability.AIR_DASH && this.getAirDashState() == SkrytheEntity.AirDashState.NONE.ordinal()
         )) {
         if (!this.flappingAnimation.isStarted()) {
            this.flappingAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("flapping", 1.5F);
         }
      } else {
         this.flappingAnimation.stop();
         this.animationPlayer.stopAnimation("flapping");
      }
   }

   private void roarAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.ROAR || this.getRoarState() != SkrytheEntity.RoarState.RIGHT.ordinal()) {
         this.roarRightAnimation.stop();
         this.animationPlayer.stopAnimation("roar_right");
      } else if (!this.roarRightAnimation.isStarted()) {
         this.roarRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("roar_right", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.ROAR || this.getRoarState() != SkrytheEntity.RoarState.LEFT.ordinal()) {
         this.roarLeftAnimation.stop();
         this.animationPlayer.stopAnimation("roar_left");
      } else if (!this.roarLeftAnimation.isStarted()) {
         this.roarLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("roar_left", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.ROAR || this.getRoarState() != SkrytheEntity.RoarState.FRONT.ordinal()) {
         this.roarFrontAnimation.stop();
         this.animationPlayer.stopAnimation("roar_front");
      } else if (!this.roarFrontAnimation.isStarted()) {
         this.roarFrontAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("roar_front", 1.0F);
      }
   }

   private void tailswipeAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.TAILSWIPE) {
         if (!this.tailswipeAnimation.isStarted()) {
            this.tailswipeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tailswipe", 1.0F);
         }
      } else {
         this.tailswipeAnimation.stop();
         this.animationPlayer.stopAnimation("tailswipe");
      }
   }

   private void airTailSwipeAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAILSWIPE) {
         if (!this.airTailswipeAnimation.isStarted()) {
            this.airTailswipeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("air_tailswipe", 1.0F);
         }
      } else {
         this.airTailswipeAnimation.stop();
         this.animationPlayer.stopAnimation("air_tailswipe");
      }
   }

   private void airRoarAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_ROAR) {
         if (!this.airRoarAnimation.isStarted()) {
            this.airRoarAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("air_roar", 1.0F);
         }
      } else {
         this.airRoarAnimation.stop();
         this.animationPlayer.stopAnimation("air_roar");
      }
   }

   private void kickAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.TAIL_SLAM) {
         if (!this.tailSlamAnimation.isStarted()) {
            this.tailSlamAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tail_slam", 1.0F);
         }
      } else {
         this.tailSlamAnimation.stop();
         this.animationPlayer.stopAnimation("tail_slam");
      }
   }

   private void chargeAnimation() {
      if (this.getChargeState() == SkrytheEntity.ChargeState.CHARGING.ordinal()) {
         if (!this.chargeAnimation.isStarted()) {
            this.chargeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("charge", 1.2F);
         }
      } else {
         this.chargeAnimation.stop();
         this.animationPlayer.stopAnimation("charge");
      }

      if (this.getChargeState() == SkrytheEntity.ChargeState.STARTUP.ordinal()) {
         if (!this.chargeStartAnimation.isStarted()) {
            this.chargeStartAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("charge_start", 1.0F);
         }
      } else {
         this.chargeStartAnimation.stop();
         this.animationPlayer.stopAnimation("charge_start");
      }

      if (this.getChargeState() == SkrytheEntity.ChargeState.SLAM.ordinal()) {
         if (!this.chargeEndAnimation.isStarted()) {
            this.chargeEndAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("charge_end", 1.0F);
         }
      } else {
         this.chargeEndAnimation.stop();
         this.animationPlayer.stopAnimation("charge_end");
      }
   }

   private void stompAnimation() {
      if (this.getStompState() == SkrytheEntity.StompState.AIRBORNE.ordinal()) {
         if (!this.stompAnimation.isStarted()) {
            this.stompAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("stomp", 1.0F);
         }
      } else {
         this.stompAnimation.stop();
         this.animationPlayer.stopAnimation("stomp");
      }

      if (this.getStompState() == SkrytheEntity.StompState.STARTUP.ordinal()) {
         if (!this.stompStartAnimation.isStarted()) {
            this.stompStartAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("stomp_start", 1.0F);
         }
      } else {
         this.stompStartAnimation.stop();
         this.animationPlayer.stopAnimation("stomp_start");
      }

      if (this.getStompState() == SkrytheEntity.StompState.SLAM.ordinal()) {
         if (!this.stompEndAnimation.isStarted()) {
            this.stompEndAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("stomp_end", 1.0F);
         }
      } else {
         this.stompEndAnimation.stop();
         this.animationPlayer.stopAnimation("stomp_end");
      }

      if (this.getCurrentAbility() == SkrytheEntity.Ability.LEG_STOMP) {
         if (!this.legStompAnimation.isStarted()) {
            this.legStompAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("leg_stomp", 1.3F);
         }
      } else {
         this.legStompAnimation.stop();
         this.animationPlayer.stopAnimation("leg_stomp");
      }
   }

   private void airBiteAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_BITE) {
         if (!this.airBiteAnimation.isStarted()) {
            this.airBiteAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("air_bite", 1.0F);
         }
      } else {
         this.airBiteAnimation.stop();
         this.animationPlayer.stopAnimation("air_bite");
      }
   }

   private void enrageAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.ENRAGE || !this.isAerial()) {
         this.airEnrageAnimation.stop();
         this.animationPlayer.stopAnimation("air_enrage");
      } else if (!this.airEnrageAnimation.isStarted()) {
         this.airEnrageAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_enrage", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.ENRAGE || this.isAerial()) {
         this.groundEnrageAnimation.stop();
         this.animationPlayer.stopAnimation("ground_enrage");
      } else if (!this.groundEnrageAnimation.isStarted()) {
         this.groundEnrageAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_enrage", 0.8F);
      }
   }

   private void rushAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.RUSH || this.isAbilityEnraged()) {
         this.rushAnimation.stop();
         this.animationPlayer.stopAnimation("rush");
      } else if (!this.rushAnimation.isStarted()) {
         this.rushAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("rush", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.RUSH
         || !this.isAbilityEnraged()
         || this.getEnragedRushState() != SkrytheEntity.EnragedRushState.BASE.ordinal()) {
         this.enragedRushBaseAnimation.stop();
         this.animationPlayer.stopAnimation("enraged_rush_base");
      } else if (!this.enragedRushBaseAnimation.isStarted()) {
         this.enragedRushBaseAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("enraged_rush_base", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.RUSH
         || !this.isAbilityEnraged()
         || this.getEnragedRushState() != SkrytheEntity.EnragedRushState.SLIDE.ordinal()) {
         this.enragedRushSlideAnimation.stop();
         this.animationPlayer.stopAnimation("enraged_rush_slide");
      } else if (!this.enragedRushSlideAnimation.isStarted()) {
         this.enragedRushSlideAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("enraged_rush_slide", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.RUSH
         || !this.isAbilityEnraged()
         || this.getEnragedRushState() != SkrytheEntity.EnragedRushState.TURN.ordinal()) {
         this.enragedRushTurnAnimation.stop();
         this.animationPlayer.stopAnimation("enraged_rush_turn");
      } else if (!this.enragedRushTurnAnimation.isStarted()) {
         this.enragedRushTurnAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("enraged_rush_turn", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.RUSH
         || !this.isAbilityEnraged()
         || this.getEnragedRushState() != SkrytheEntity.EnragedRushState.RE_RUSH.ordinal()) {
         this.enragedRushReRushAnimation.stop();
         this.animationPlayer.stopAnimation("enraged_rush_rerush");
      } else if (!this.enragedRushReRushAnimation.isStarted()) {
         this.enragedRushReRushAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("enraged_rush_rerush", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.RUSH
         || !this.isAbilityEnraged()
         || this.getEnragedRushState() != SkrytheEntity.EnragedRushState.END.ordinal()) {
         this.enragedRushEndAnimation.stop();
         this.animationPlayer.stopAnimation("enraged_rush_end");
      } else if (!this.enragedRushEndAnimation.isStarted()) {
         this.enragedRushEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("enraged_rush_end", 1.0F);
      }
   }

   private void airKickAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.AIR_KICK) {
         if (!this.airKickAnimation.isStarted()) {
            this.airKickAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("air_kick", 0.8F);
         }
      } else {
         this.airKickAnimation.stop();
         this.animationPlayer.stopAnimation("air_kick");
      }
   }

   private void orbAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.AIR_ORB || this.isAbilityEnraged()) {
         this.airOrbAnimation.stop();
         this.animationPlayer.stopAnimation("air_orb");
      } else if (!this.airOrbAnimation.isStarted()) {
         this.airOrbAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_orb", 0.8F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.AIR_ORB || !this.isAbilityEnraged()) {
         this.enragedAirOrbAnimation.stop();
         this.animationPlayer.stopAnimation("enraged_air_orb");
      } else if (!this.enragedAirOrbAnimation.isStarted()) {
         this.enragedAirOrbAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("enraged_air_orb", 0.8F);
      }

      if (this.getCurrentAbility() == SkrytheEntity.Ability.GROUND_ORB) {
         if (!this.groundOrbAnimation.isStarted()) {
            this.groundOrbAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("ground_orb", 0.8F);
         }
      } else {
         this.groundOrbAnimation.stop();
         this.animationPlayer.stopAnimation("ground_orb");
      }

      if (this.getCurrentAbility() == SkrytheEntity.Ability.ORB_FLY) {
         if (!this.orbFlyAnimation.isStarted()) {
            this.orbFlyAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("orb_fly");
         }
      } else {
         this.orbFlyAnimation.stop();
         this.animationPlayer.stopAnimation("orb_fly");
      }
   }

   private void aerialAssaultAnimation() {
      if (this.getCurrentAbility() != SkrytheEntity.Ability.AERIAL_ASSAULT || this.getAerialAssaultState() != SkrytheEntity.AerialAssaultState.RISE.ordinal()) {
         this.aerialAssaultRiseAnimation.stop();
         this.animationPlayer.stopAnimation("aerial_assault_rise");
      } else if (!this.aerialAssaultRiseAnimation.isStarted()) {
         this.aerialAssaultRiseAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("aerial_assault_rise", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.AERIAL_ASSAULT
         || this.getAerialAssaultState() != SkrytheEntity.AerialAssaultState.TRANSITION.ordinal()) {
         this.aerialAssaultTransitionAnimation.stop();
         this.animationPlayer.stopAnimation("aerial_assault_transition");
      } else if (!this.aerialAssaultTransitionAnimation.isStarted()) {
         this.aerialAssaultTransitionAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("aerial_assault_transition", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.AERIAL_ASSAULT || this.getAerialAssaultState() != SkrytheEntity.AerialAssaultState.DIVE.ordinal()) {
         this.aerialAssaultDiveAnimation.stop();
         this.animationPlayer.stopAnimation("aerial_assault_dive");
      } else if (!this.aerialAssaultDiveAnimation.isStarted()) {
         this.aerialAssaultDiveAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("aerial_assault_dive", 1.0F);
      }

      if (this.getCurrentAbility() != SkrytheEntity.Ability.AERIAL_ASSAULT || this.getAerialAssaultState() != SkrytheEntity.AerialAssaultState.CRASH.ordinal()) {
         this.aerialAssaultCrashAnimation.stop();
         this.animationPlayer.stopAnimation("aerial_assault_crash");
      } else if (!this.aerialAssaultCrashAnimation.isStarted()) {
         this.aerialAssaultCrashAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("aerial_assault_crash", 1.0F);
      }
   }

   private void seismicRoarAnimation() {
      if (this.getCurrentAbility() == SkrytheEntity.Ability.SEISMIC_ROAR) {
         if (!this.seismicRoarAnimation.isStarted()) {
            this.seismicRoarAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("seismic_roar", 1.0F);
         }
      } else {
         this.seismicRoarAnimation.stop();
         this.animationPlayer.stopAnimation("seismic_roar");
      }
   }

   private void flinchAnimation() {
      if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.FRONT_FLINCH) {
         if (!this.frontFlinchAnimation.isStarted()) {
            this.frontFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("front_flinch", 1.0F);
         }
      } else {
         this.frontFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("front_flinch");
      }

      if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.RIGHT_FLINCH) {
         if (!this.rightFlinchAnimation.isStarted()) {
            this.rightFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("right_flinch", 1.0F);
         }
      } else {
         this.rightFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("right_flinch");
      }

      if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.LEFT_FLINCH) {
         if (!this.leftFlinchAnimation.isStarted()) {
            this.leftFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("left_flinch", 1.0F);
         }
      } else {
         this.leftFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("left_flinch");
      }

      if (this.getCurrentStaggerState() == SkrytheEntity.StaggerState.BODY_FLINCH) {
         if (!this.bodyFlinchAnimation.isStarted()) {
            this.bodyFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("body_flinch", 1.0F);
         }
      } else {
         this.bodyFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("body_flinch");
      }
   }

   @Override
   public void enableFly() {
      this.entityData.set(AERIAL, true);
      this.changeNavigation(this.level(), true);
      this.setNoGravity(true);
      this.changeMoveControl(0);
      this.landingCooldown = 1000;
   }

   @Override
   public void disableFly() {
      this.entityData.set(AERIAL, false);
      this.changeNavigation(this.level(), false);
      this.setNoGravity(false);
      this.changeMoveControl(1);
      this.flightCooldown = 1000;
   }

   protected void changeNavigation(Level pLevel, boolean flying) {
      if (flying) {
         this.navigation = new BigMobFlyingPathNavigation(this, this.level());
      } else {
         this.navigation = new BigMobPathNavigate(this, this.level());
      }
   }

   protected void changeMoveControl(int moveControl) {
      if (moveControl == 0) {
         this.moveControl = new BigMobFlyController(this);
      }

      if (moveControl == 1) {
         this.moveControl = new BigMobMoveControl(this);
      }
   }

   @Override
   public boolean causeFallDamage(float pFallDistance, float pMultiplier, DamageSource pSource) {
      return false;
   }

   protected void updateWalkAnimation(float pPartialTick) {
      float f;
      if (this.getPose() == Pose.STANDING && !this.isAerial() && !this.isAttacking()) {
         f = Math.min(pPartialTick * 6.0F, 1.0F);
      } else {
         f = 0.0F;
      }

      this.walkAnimation.update(f * this.walkAnimSpeedScale(), 0.2F);
   }

   @Override
   public boolean isAttacking() {
      return this.getCurrentAbility() != this.getNoneAbility();
   }

   public SkrytheEntity.Ability getNoneAbility() {
      return SkrytheEntity.Ability.NONE;
   }

   public SkrytheEntity.StaggerState getNoneStagger() {
      return SkrytheEntity.StaggerState.NONE;
   }

   public boolean isTailCut() {
      return (Boolean)this.entityData.get(TAIL_CUT);
   }

   public void setTailCut(boolean tailCut) {
      this.entityData.set(TAIL_CUT, tailCut);
      if (tailCut) {
         this.tail4.discard();
         this.tail5.discard();
         this.tail6.discard();
         this.tail7.discard();
      }
   }

   @Override
   public boolean isAttackAbility() {
      SkrytheEntity.Ability ability = this.getCurrentAbility();
      return ability != SkrytheEntity.Ability.TURN
         && ability != SkrytheEntity.Ability.AIR_DASH
         && ability != SkrytheEntity.Ability.HALT
         && ability != SkrytheEntity.Ability.STAGGER
         && ability != SkrytheEntity.Ability.NONE;
   }

   @Override
   public boolean isAerial() {
      return (Boolean)this.entityData.get(AERIAL);
   }

   @Override
   public boolean isFlying() {
      return (Boolean)this.entityData.get(FLY);
   }

   public void setFlying(boolean flying) {
      this.entityData.set(FLY, flying);
   }

   @Override
   public boolean isHovering() {
      return (Boolean)this.entityData.get(HOVER);
   }

   public void setHovering(boolean hovering) {
      this.entityData.set(HOVER, hovering);
   }

   public int getLandState() {
      return (Integer)this.entityData.get(LAND_STATE);
   }

   public int getFlyState() {
      return (Integer)this.entityData.get(FLY_STATE);
   }

   public int getStompState() {
      return (Integer)this.entityData.get(STOMP_STATE);
   }

   public int getChargeState() {
      return (Integer)this.entityData.get(CHARGE_STATE);
   }

   public int getEnragedFrontBiteState() {
      return (Integer)this.entityData.get(ENRAGED_FRONT_BITE_STATE);
   }

   public int getEnragedRushState() {
      return (Integer)this.entityData.get(ENRAGED_RUSH_STATE);
   }

   public int getAerialAssaultState() {
      return (Integer)this.entityData.get(AERIAL_ASSAULT_STATE);
   }

   public int getAirToppleState() {
      return (Integer)this.entityData.get(AIR_TOPPLE_STATE);
   }

   public int getAirTailCutState() {
      return (Integer)this.entityData.get(AIR_TAIL_CUT_STATE);
   }

   public int getTurnState() {
      return (Integer)this.entityData.get(TURN_STATE);
   }

   public int getRoarState() {
      return (Integer)this.entityData.get(ROAR_STATE);
   }

   public int getAirDashState() {
      return (Integer)this.entityData.get(AIR_DASH_STATE);
   }

   public void setLandState(int state) {
      this.entityData.set(LAND_STATE, state);
   }

   public void setFlyState(int state) {
      this.entityData.set(FLY_STATE, state);
   }

   public void setChargeState(int state) {
      this.entityData.set(CHARGE_STATE, state);
   }

   public void setStompState(int state) {
      this.entityData.set(STOMP_STATE, state);
   }

   public void setEnragedFrontBiteState(int state) {
      this.entityData.set(ENRAGED_FRONT_BITE_STATE, state);
   }

   public void setEnragedRushState(int state) {
      this.entityData.set(ENRAGED_RUSH_STATE, state);
   }

   public void setAerialAssaultState(int state) {
      this.entityData.set(AERIAL_ASSAULT_STATE, state);
   }

   public void setAirToppleState(int state) {
      this.entityData.set(AIR_TOPPLE_STATE, state);
   }

   public void setAirTailCutState(int state) {
      this.entityData.set(AIR_TAIL_CUT_STATE, state);
   }

   public void setTurnState(int state) {
      this.entityData.set(TURN_STATE, state);
   }

   public void setAirDashState(int state) {
      this.entityData.set(AIR_DASH_STATE, state);
   }

   public void setRoarState(int state) {
      this.entityData.set(ROAR_STATE, state);
   }

   @Override
   public void travel(Vec3 pTravelVector) {
      if (this.isVehicle() && this.getControllingPassenger() instanceof Player passenger) {
         float var8 = passenger.zza;
         float strafe = passenger.xxa * 0.5F;
         if (var8 <= 0.0F) {
            var8 *= 0.25F;
         }

         double riderVerticalSpeed;
         if (!this.isVehicle() || !(this.getControllingPassenger() instanceof Player)) {
            riderVerticalSpeed = 0.0;
         } else if (this.isRiderAscending()) {
            riderVerticalSpeed = 0.6;
         } else if (this.isRiderDescending()) {
            riderVerticalSpeed = -0.6;
         } else {
            riderVerticalSpeed = 0.0;
         }

         if (this.isAerial()) {
            this.setSpeed((float)this.getAttributeValue(Attributes.FLYING_SPEED));
         } else {
            this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED));
         }

         Vec3 finalTravelVector = new Vec3((double)strafe, riderVerticalSpeed, (double)var8);
         super.travel(finalTravelVector);
      } else {
         super.travel(pTravelVector);
      }
   }

   /** Upstream raised riders to 1.25x 1.20.1's default riding offset (three quarters of the height). */
   @Override
   protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
      return new Vec3(0.0, (double)dimensions.height() * 0.75 * 1.25, 0.0);
   }

   @Override
   public void addAdditionalSaveData(CompoundTag pCompound) {
      super.addAdditionalSaveData(pCompound);
      pCompound.putInt("FlightCooldown", this.flightCooldown);
      pCompound.putInt("LandingCooldown", this.landingCooldown);
      pCompound.putBoolean("IsAerial", this.isAerial());
      pCompound.putBoolean("TailCut", this.isTailCut());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag pCompound) {
      super.readAdditionalSaveData(pCompound);
      this.flightCooldown = pCompound.getInt("FlightCooldown");
      this.landingCooldown = pCompound.getInt("LandingCooldown");
      this.entityData.set(AERIAL, pCompound.getBoolean("IsAerial"));
      this.entityData.set(TAIL_CUT, pCompound.getBoolean("TailCut"));
      if (this.isTailCut()) {
         this.tail4.discard();
         this.tail5.discard();
         this.tail6.discard();
         this.tail7.discard();
      }

      if (this.isAerial()) {
         this.enableFly();
      }
   }

   protected void tickDeath() {
      this.deathTime++;
      this.setCurrentAbility(SkrytheEntity.Ability.DEATH);
      if (this.deathTime >= 100 && !this.level().isClientSide() && !this.isRemoved()) {
         this.level().broadcastEntityEvent(this, (byte)60);
         this.remove(RemovalReason.KILLED);
      }
   }

   @Override
   public boolean isFlashable() {
      return true;
   }

   public static enum Ability implements IMonsterAbilities<SkrytheEntity.Ability> {
      NONE,
      ROAR,
      TAILSWIPE,
      AIR_ROAR,
      WING_SLAP,
      TAIL_SLAM,
      FRONT_BITE,
      CHARGE,
      STOMP,
      LEG_STOMP,
      AIR_TAILSWIPE,
      AIR_BITE,
      ENRAGE,
      RUSH,
      FLY,
      LAND,
      AIR_KICK,
      AIR_ORB,
      ORB_FLY,
      AIR_DASH,
      AERIAL_ASSAULT,
      SEISMIC_ROAR,
      STAGGER,
      GROUND_ORB,
      TURN,
      DEATH,
      AIR_CLAW,
      HALT,
      AIR_TAIL_SLAM,
      WALK_BITE;

      @Override
      public int getOrdinal() {
         return this.ordinal();
      }

      public SkrytheEntity.Ability getNone() {
         return NONE;
      }
   }

   public static enum AerialAssaultState {
      NONE,
      RISE,
      TRANSITION,
      DIVE,
      CRASH;
   }

   public static enum AirDashState {
      NONE,
      TURN_LEFT,
      TURN_RIGHT,
      MOVE,
      STOP_LEFT,
      STOP_RIGHT;
   }

   public static enum AirTailCutState {
      NONE,
      START,
      FALL,
      CRASH;
   }

   public static enum AirToppleState {
      NONE,
      START,
      FALL,
      CRASH;
   }

   public static enum ChargeState {
      NONE,
      STARTUP,
      CHARGING,
      SLAM;
   }

   public static enum EnragedFrontBiteState {
      NONE,
      BASE,
      SUCCESS,
      FAIL;
   }

   public static enum EnragedRushState {
      NONE,
      BASE,
      SLIDE,
      TURN,
      RE_RUSH,
      END;
   }

   public static enum FlyState {
      NONE,
      SUCCESS,
      FAIL;
   }

   public static enum LandState {
      NONE,
      DESCEND,
      LAND;
   }

   public static enum RoarState {
      NONE,
      LEFT,
      RIGHT,
      FRONT;
   }

   public static enum StaggerState implements IMonsterStaggers<SkrytheEntity.StaggerState> {
      NONE,
      FRONT_STAGGER,
      TOPPLE,
      TAIL_CUT,
      RIGHT_STAGGER,
      LEFT_STAGGER,
      FRONT_FLINCH,
      LEFT_FLINCH,
      RIGHT_FLINCH,
      BODY_FLINCH;
   }

   public static enum StompState {
      NONE,
      STARTUP,
      AIRBORNE,
      SLAM;
   }

   public static enum TurnState {
      NONE,
      RIGHT,
      LEFT;
   }
}
