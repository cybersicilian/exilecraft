package net.saksolm.monsterexpansion.entity.custom;

import com.google.common.collect.ImmutableMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.config.ModConfig;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorStatus;
import net.saksolm.monsterexpansion.entity.ai.behavior.custom.LeivekilthAerialBehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.custom.LeivekilthGroundBehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.custom.LeivekilthWaterBehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobFlyController;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobFlyingPathNavigation;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobMoveControl;
import net.saksolm.monsterexpansion.entity.ai.control.BigMobPathNavigate;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthAirBombardGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthAirBreathGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthAirTailswipeGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthBellyFlopGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthBellySlamGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthBiteGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthBreathForwardGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthBreathSpinGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthEnrageGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthFindLandGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthHeadStabGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthLeftBreathGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthPressureBreathGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthRightBreathGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthRightSlamGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthRoarGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthStaggerLeftGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthStaggerRightGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthSupercoolDetonationGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthSwipeGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthTailCutGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthTailswipeGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthToppleGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthTurnGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthTurnSlamGoal;
import net.saksolm.monsterexpansion.entity.ai.leivekilth.LeivekilthWanderSwimGoal;
import net.saksolm.monsterexpansion.entity.animations.LeivekilthAnimationState;
import net.saksolm.monsterexpansion.entity.animations.LeivekilthServerAnimations;
import net.saksolm.monsterexpansion.entity.custom.projectile.SupercooledOrbEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.VolatileGlobEntity;
import net.saksolm.monsterexpansion.entity.util.BreathParticleSequence;
import net.saksolm.monsterexpansion.entity.util.BreathPhase;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class LeivekilthEntity extends AbstractLargeMonster<LeivekilthEntity.Ability, LeivekilthEntity.StaggerState> implements IFlyingMonster {
   public static final double BASE_MAX_HEALTH = 1000.0;
   public static final double BASE_ATTACK_DAMAGE = 20.0;
   private static final Map<String, String> LEIVEKILTH_HIERARCHY = ImmutableMap.builder()
      .put("body", "Leivekilth")
      .put("torso", "body")
      .put("upper", "torso")
      .put("upper_neck", "upper")
      .put("neck", "upper_neck")
      .put("head", "neck")
      .put("jaw", "head")
      .put("head_ice", "head")
      .put("head_anchor", "head")
      .put("right_arm", "upper")
      .put("right_arm_membrane1", "right_arm")
      .put("right_arm_membrane2", "right_arm_membrane1")
      .put("right_forearm", "right_arm")
      .put("right_arm_tip", "right_forearm")
      .put("right_lower_ice", "right_arm_tip")
      .put("right_upper_ice2", "right_arm_tip")
      .put("right_armtip_membrane1", "right_arm_tip")
      .put("right_armtip_membrane2", "right_armtip_membrane1")
      .put("right_upper_ice1", "right_forearm")
      .put("right_forearm_membrane1", "right_forearm")
      .put("right_forearm_membrane2", "right_forearm_membrane1")
      .put("left_arm", "upper")
      .put("left_arm_membrane1", "left_arm")
      .put("left_arm_membrane2", "left_arm_membrane1")
      .put("left_forearm", "left_arm")
      .put("left_arm_tip", "left_forearm")
      .put("left_lower_ice", "left_arm_tip")
      .put("left_upper_ice2", "left_arm_tip")
      .put("left_armtip_membrane1", "left_arm_tip")
      .put("left_armtip_membrane2", "left_armtip_membrane1")
      .put("left_upper_ice1", "left_forearm")
      .put("left_forearm_membrane1", "left_forearm")
      .put("left_forearm_membrane2", "left_forearm_membrane1")
      .put("tip7", "upper")
      .put("lower", "torso")
      .put("tail", "lower")
      .put("tail1", "tail")
      .put("tail2", "tail1")
      .put("tail3", "tail2")
      .put("tail4", "tail3")
      .put("tail5", "tail4")
      .put("tail6", "tail5")
      .put("tail6_anchor", "tail6")
      .put("tail5_anchor", "tail5")
      .put("tail4_anchor", "tail4")
      .put("tail3_anchor", "tail3")
      .put("tail2_anchor", "tail2")
      .put("tail1_anchor", "tail1")
      .put("tail_anchor", "tail")
      .build();
   private static final Map<String, Vec3> LEIVEKILTH_DEFAULT_OFFSETS = ImmutableMap.builder()
      .put("body", new Vec3(0.0, 0.0, 0.0))
      .put("torso", new Vec3(0.0, 1.625, 0.0))
      .put("upper", new Vec3(0.0, 1.6875, 1.6875))
      .put("upper_neck", new Vec3(0.0, -1.4215063F, -3.2438812F))
      .put("neck", new Vec3(0.0, 1.2808813F, -0.6154938F))
      .put("head", new Vec3(0.0, 0.09375, -1.328125))
      .put("jaw", new Vec3(0.0, -1.0625, 0.0))
      .put("head_ice", new Vec3(-1.9335938F, 0.3970125F, -2.1698062F))
      .put("head_anchor", new Vec3(0.0, -0.6875, -1.1875))
      .put("right_arm", new Vec3(1.6875, -0.421875, -2.875))
      .put("right_arm_membrane1", new Vec3(3.3125, -0.140625, -0.125))
      .put("right_arm_membrane2", new Vec3(-1.875, 0.0, 7.1875))
      .put("right_forearm", new Vec3(3.3293939F, -0.09248125F, 0.13191874F))
      .put("right_arm_tip", new Vec3(3.0451562F, 0.21790625F, -0.09959375F))
      .put("right_lower_ice", new Vec3(5.34375, -1.46875, -0.465625F))
      .put("right_upper_ice2", new Vec3(-1.28125, -1.46875, -0.440625F))
      .put("right_armtip_membrane1", new Vec3(7.234375, -0.265625, -0.375))
      .put("right_armtip_membrane2", new Vec3(-5.75, 0.0, 3.875))
      .put("right_upper_ice1", new Vec3(0.13890626F, -1.2508438F, -0.58396876F))
      .put("right_forearm_membrane1", new Vec3(1.5920312F, -0.04771875F, 0.08790625F))
      .put("right_forearm_membrane2", new Vec3(0.0625, 0.0, 7.1875))
      .put("left_arm", new Vec3(-1.6875, -0.421875, -2.875))
      .put("left_arm_membrane1", new Vec3(-3.3125, -0.140625, -0.125))
      .put("left_arm_membrane2", new Vec3(1.875, 0.0, 7.1875))
      .put("left_forearm", new Vec3(-3.3293939F, -0.09248125F, 0.13191874F))
      .put("left_arm_tip", new Vec3(-3.0451562F, 0.21790625F, -0.09959375F))
      .put("left_lower_ice", new Vec3(-5.34375, -1.46875, -0.465625F))
      .put("left_upper_ice2", new Vec3(1.28125, -1.46875, -0.440625F))
      .put("left_armtip_membrane1", new Vec3(-7.234375, -0.265625, -0.375))
      .put("left_armtip_membrane2", new Vec3(5.75, 0.0, 3.875))
      .put("left_upper_ice1", new Vec3(-0.13890626F, -1.2508438F, -0.58396876F))
      .put("left_forearm_membrane1", new Vec3(-1.5920312F, -0.04771875F, 0.08790625F))
      .put("left_forearm_membrane2", new Vec3(-0.0625, 0.0, 7.1875))
      .put("tip7", new Vec3(0.125, 5.557875F, -0.4900875F))
      .put("lower", new Vec3(0.0, 1.6875, 1.6875))
      .put("tail", new Vec3(0.0, 0.078125, 1.96875))
      .put("tail1", new Vec3(0.0, -0.125, 1.96875))
      .put("tail2", new Vec3(0.0, 0.0, 1.796875))
      .put("tail3", new Vec3(0.0, 0.0, 1.921875))
      .put("tail4", new Vec3(0.0, 0.0, 1.859375))
      .put("tail5", new Vec3(0.0, 0.0625, 1.859375))
      .put("tail6", new Vec3(0.0, -0.25, 2.515625))
      .put("tail6_anchor", new Vec3(-0.00114375F, 0.10015625F, 2.0062687F))
      .put("tail5_anchor", new Vec3(-0.0012125F, -0.20065F, 1.1348437F))
      .put("tail4_anchor", new Vec3(-0.00143125F, -0.38148126F, 0.9327875F))
      .put("tail3_anchor", new Vec3(-0.00188125F, -0.6590313F, 0.94126874F))
      .put("tail2_anchor", new Vec3(-0.00208125F, -0.73938125F, 0.996175F))
      .put("tail1_anchor", new Vec3(-0.0025375F, -0.966575F, 1.0912F))
      .put("tail_anchor", new Vec3(0.0, -1.5749375F, 0.97229373F))
      .build();
   private static final Map<String, Vec3> LEIVEKILTH_DEFAULT_ROTATIONS = ImmutableMap.builder()
      .put("body", new Vec3(0.0, 0.0, 0.0))
      .put("torso", new Vec3(-0.4363F, 0.0, 0.0))
      .put("upper", new Vec3(0.0, 0.0, 0.0))
      .put("upper_neck", new Vec3(0.0, 0.0, 0.0))
      .put("neck", new Vec3(0.0436F, 0.0, 0.0))
      .put("head", new Vec3(0.3927F, 0.0, 0.0))
      .put("jaw", new Vec3(0.0873F, 0.0, 0.0))
      .put("head_ice", new Vec3(0.0, 0.0, 0.0))
      .put("head_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("right_arm", new Vec3(0.0, 0.3927F, -1.0472F))
      .put("right_arm_membrane1", new Vec3(0.0, 0.0, 0.0))
      .put("right_arm_membrane2", new Vec3(0.0, 0.0, 0.0))
      .put("right_forearm", new Vec3(1.2915F, -1.0011F, -0.4171F))
      .put("right_arm_tip", new Vec3(2.8095F, 0.8449F, -2.9141F))
      .put("right_lower_ice", new Vec3(0.0, 0.0, 0.0))
      .put("right_upper_ice2", new Vec3(0.0, 0.0, 0.0))
      .put("right_armtip_membrane1", new Vec3(0.0, 0.0, 0.0))
      .put("right_armtip_membrane2", new Vec3(0.0, 0.0, 0.0))
      .put("right_upper_ice1", new Vec3(0.0, 0.0, 0.0))
      .put("right_forearm_membrane1", new Vec3(0.0, 0.0, 0.0))
      .put("right_forearm_membrane2", new Vec3(0.0, 0.0, 0.0))
      .put("left_arm", new Vec3(0.0, -0.3927F, 1.0472F))
      .put("left_arm_membrane1", new Vec3(0.0, 0.0, 0.0))
      .put("left_arm_membrane2", new Vec3(0.0, 0.0, 0.0))
      .put("left_forearm", new Vec3(1.2915F, 1.0011F, 0.4171F))
      .put("left_arm_tip", new Vec3(2.8095F, -0.8449F, 2.9141F))
      .put("left_lower_ice", new Vec3(0.0, 0.0, 0.0))
      .put("left_upper_ice2", new Vec3(0.0, 0.0, 0.0))
      .put("left_armtip_membrane1", new Vec3(0.0, 0.0, 0.0))
      .put("left_armtip_membrane2", new Vec3(0.0, 0.0, 0.0))
      .put("left_upper_ice1", new Vec3(0.0, 0.0, 0.0))
      .put("left_forearm_membrane1", new Vec3(0.0, 0.0, 0.0))
      .put("left_forearm_membrane2", new Vec3(0.0, 0.0, 0.0))
      .put("tip7", new Vec3(-0.0436F, 0.0, 0.0))
      .put("lower", new Vec3(0.0, 0.0, 0.0))
      .put("tail", new Vec3(0.0873F, 0.0, 0.0))
      .put("tail1", new Vec3(0.0436F, 0.0012F, -0.0013F))
      .put("tail2", new Vec3(0.0873F, 0.0, 0.0))
      .put("tail3", new Vec3(0.0436F, 0.0, 0.0))
      .put("tail4", new Vec3(0.0436F, 0.0, 0.0))
      .put("tail5", new Vec3(0.0873F, 0.0, 0.0))
      .put("tail6", new Vec3(0.0873F, 0.0, 0.0))
      .put("tail6_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail5_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail4_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail3_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail2_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail1_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail_anchor", new Vec3(0.0, 0.0, 0.0))
      .build();
   public final AnimationState landMembraneScale = new AnimationState();
   public final AnimationState rightSlamAnimation = new AnimationState();
   public final AnimationState headStabAnimation = new AnimationState();
   public final AnimationState turnRightAnimation = new AnimationState();
   public final AnimationState turnLeftAnimation = new AnimationState();
   public final AnimationState bellySlamAnimation = new AnimationState();
   public final AnimationState tailswipeAnimation = new AnimationState();
   public final AnimationState turnSlamLeftAnimation = new AnimationState();
   public final AnimationState turnSlamRightAnimation = new AnimationState();
   public final AnimationState breathSpinAnimation = new AnimationState();
   public final AnimationState breathForwardAnimation = new AnimationState();
   public final AnimationState enrageAnimation = new AnimationState();
   public final AnimationState aerialAnimation = new AnimationState();
   public final AnimationState airTailswipeAnimation = new AnimationState();
   public final AnimationState airBombardTurnLeftAnimation = new AnimationState();
   public final AnimationState airBombardTurnRightAnimation = new AnimationState();
   public final AnimationState airBombardTurnLeftEndAnimation = new AnimationState();
   public final AnimationState airBombardTurnRightEndAnimation = new AnimationState();
   public final AnimationState airBombardStartAnimation = new AnimationState();
   public final AnimationState airBombardGlideAnimation = new AnimationState();
   public final AnimationState airBombardStopAnimation = new AnimationState();
   public final AnimationState airBreathAnimation = new AnimationState();
   public final AnimationState supercoolDetonationAnimation = new AnimationState();
   public final AnimationState groundStaggerAnimation = new AnimationState();
   public final AnimationState groundToppleAnimation = new AnimationState();
   public final AnimationState groundWingBreakRightAnimation = new AnimationState();
   public final AnimationState groundWingBreakLeftAnimation = new AnimationState();
   public final AnimationState groundTailCutAnimation = new AnimationState();
   public final AnimationState airStaggerAnimation = new AnimationState();
   public final AnimationState airWingBreakLeftAnimation = new AnimationState();
   public final AnimationState airWingBreakRightAnimation = new AnimationState();
   public final AnimationState airTailCutStartAnimation = new AnimationState();
   public final AnimationState airTailCutFallAnimation = new AnimationState();
   public final AnimationState airTailCutCrashAnimation = new AnimationState();
   public final AnimationState airToppleStartAnimation = new AnimationState();
   public final AnimationState airToppleFallAnimation = new AnimationState();
   public final AnimationState airToppleCrashAnimation = new AnimationState();
   public final AnimationState swimIdle = new AnimationState();
   public final AnimationState deathAnimation = new AnimationState();
   public final AnimationState rightBreathAnimation = new AnimationState();
   public final AnimationState leftBreathAnimation = new AnimationState();
   public final AnimationState roarAnimation = new AnimationState();
   public final AnimationState biteAnimation = new AnimationState();
   public final AnimationState turnLeftEndAnimation = new AnimationState();
   public final AnimationState turnRightEndAnimation = new AnimationState();
   public final AnimationState swipeLeftAnimation = new AnimationState();
   public final AnimationState swipeRightAnimation = new AnimationState();
   public final AnimationState biteLeftAnimation = new AnimationState();
   public final AnimationState biteRightAnimation = new AnimationState();
   public final AnimationState pressureBreathRightAnimation = new AnimationState();
   public final AnimationState pressureBreathFrontAnimation = new AnimationState();
   public final AnimationState pressureBreathLeftAnimation = new AnimationState();
   public final AnimationState bellyFlopStartAnimation = new AnimationState();
   public final AnimationState bellyFlopTurnAnimation = new AnimationState();
   public final AnimationState bellyFlopSecondAnimation = new AnimationState();
   public final AnimationState bellyFlopEndAnimation = new AnimationState();
   public final AnimationState bellyFlopMegaTurnAnimation = new AnimationState();
   public final AnimationState bellyFlopMegaLeapAnimation = new AnimationState();
   public final AnimationState bellyFlopMegaCrashAnimation = new AnimationState();
   @Nullable
   private Vec3 waterWanderTarget = null;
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
   private float tailHealth;
   private static final EntityDataAccessor<Boolean> TAIL_CUT = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> RIGHT_UPPER_ICE_BROKEN = SynchedEntityData.defineId(
      LeivekilthEntity.class, EntityDataSerializers.BOOLEAN
   );
   private static final EntityDataAccessor<Boolean> RIGHT_LOWER_ICE_BROKEN = SynchedEntityData.defineId(
      LeivekilthEntity.class, EntityDataSerializers.BOOLEAN
   );
   private static final EntityDataAccessor<Boolean> LEFT_UPPER_ICE_BROKEN = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> LEFT_LOWER_ICE_BROKEN = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> HEAD_ICE_BROKEN = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.BOOLEAN);
   private final LeivekilthPartEntity head;
   private final LeivekilthPartEntity tail;
   private final LeivekilthPartEntity tail1;
   private final LeivekilthPartEntity tail2;
   private final LeivekilthPartEntity tail3;
   private final LeivekilthPartEntity tail4;
   private final LeivekilthPartEntity tail5;
   private final LeivekilthPartEntity tail6;
   private final LeivekilthPartEntity tail7;
   public final SmoothRotator[] tailRotators = new SmoothRotator[]{
      new SmoothRotator(0.0F),
      new SmoothRotator(0.0F),
      new SmoothRotator(0.0F),
      new SmoothRotator(0.0F),
      new SmoothRotator(0.0F),
      new SmoothRotator(0.0F),
      new SmoothRotator(0.0F)
   };
   public final SmoothRotator[] upperBodyRotators = new SmoothRotator[]{new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F)};
   public final LeivekilthPartEntity left_forearm;
   public final LeivekilthPartEntity right_forearm;
   private final LeivekilthPartEntity left_arm_tip;
   private final LeivekilthPartEntity right_arm_tip;
   private final LeivekilthAnimationState animationState;
   private final LeivekilthPartEntity[] parts;
   private LeivekilthGroundBehaviorTree groundBehaviorTree;
   private LeivekilthAerialBehaviorTree aerialBehaviorTree;
   private LeivekilthWaterBehaviorTree waterBehaviorTree;
   private final MoveControl groundMoveControl;
   private final LookControl groundLookControl;
   private final MoveControl swimMoveControl;
   private final LookControl swimLookControl;
   private final MoveControl flyMoveControl;
   private boolean iceBreath = false;
   private boolean pressureBreath = false;
   private int pressureBreathTick = 0;
   private boolean blowHoleActive = false;
   private boolean superBlowHole = false;
   private boolean wasTurningLeftLastTick = false;
   private boolean wasTurningRightLastTick = false;
   private boolean wasAirBombardLeftLastTick = false;
   private boolean wasAirBombardRightLastTick = false;
   private int lastRightSlam = -1000;
   private int lastHeadStab = -1000;
   private int lastTurn = -1000;
   private int lastBellySlam = -1000;
   private int lastTailswipe = -1000;
   private int lastTurnSlam = -1000;
   private int lastBreathSpin = -1000;
   private int lastBreathForward = -1000;
   private int lastAirTailswipe = -1000;
   private int lastAirBombard = -1000;
   private int lastAirBreath = -1000;
   private int lastSupercoolDetonation = -1000;
   private int lastGlance = -1000;
   private int lastRightBreath = -1000;
   private int lastLeftBreath = -1000;
   private int lastRoar = -1000;
   private int lastBite = -1000;
   private int lastPressureBreath = -1000;
   private int lastBellyFlop = -1000;
   private final int ROAR_COOLDOWN = 2000;
   private final int RIGHT_SLAM_COOLDOWN = 100;
   private final int HEAD_STAB_COOLDOWN = 100;
   private final int TURN_COOLDOWN = 200;
   private final int BELLY_SLAM_COOLDOWN = 200;
   private final int TAILSWIPE_COOLDOWN = 200;
   private final int TURN_SLAM_COOLDOWN = 300;
   private final int BREATH_SPIN_COOLDOWN = 600;
   private final int BREATH_FORWARD_COOLDOWN = 600;
   private final int AIR_TAILSWIPE_COOLDOWN = 200;
   private final int AIR_BOMBARD_COOLDOWN = 200;
   private final int AIR_BREATH_COOLDOWN = 200;
   private final int SUPERCOOL_DETONATION_COOLDOWN = 200;
   private final int GLANCE_COOLDOWN = 300;
   private final int RIGHT_BREATH_COOLDOWN = 300;
   private final int LEFT_BREATH_COOLDOWN = 300;
   private final int BITE_COOLDOWN = 100;
   private final int PRESSURE_BREATH_COOLDOWN = 400;
   private final int BELLY_FLOP_COOLDOWN = 500;
   private static final EntityDataAccessor<Boolean> AERIAL = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> TURN_SLAM_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> TURN_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> AIR_BOMBARD_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> AIR_TAIL_CUT_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> AIR_TOPPLE_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> SWIPE_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> BITE_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> PRESSURE_BREATH_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> BELLY_FLOP_STATE = SynchedEntityData.defineId(LeivekilthEntity.class, EntityDataSerializers.INT);
   public LivingEntity turnTarget;
   private static final BreathParticleSequence PRESSURE_BREATH_SEQUENCE = new BreathParticleSequence(
      new BreathPhase((ParticleType<ColorParticleOptions>)ModParticles.DRIVING_WIND.get(), 0, 8).count(10).speed(4.0, 1.0).spread(12.0F).size(2.0F, 1.0F),
      new BreathPhase((ParticleType<ColorParticleOptions>)ModParticles.ICE_SHARD.get(), 0, 8).count(5).speed(3.0).spread(12.0F).size(0.3F),
      new BreathPhase((ParticleType<ColorParticleOptions>)ModParticles.FROST_MOTE.get(), 0, 15).count(7).speed(3.0).spread(12.0F).size(0.3F),
      new BreathPhase((ParticleType<ColorParticleOptions>)ModParticles.FROST_MOTE.get(), 7, 20).count(1).speed(3.0, 0.2).spread(15.0F).size(0.3F),
      new BreathPhase((ParticleType<ColorParticleOptions>)ModParticles.DRIVING_WIND.get(), 7, 20).count(1).speed(3.0, 0.2).spread(15.0F).size(1.0F, 0.5F),
      new BreathPhase((ParticleType<ColorParticleOptions>)ModParticles.FROST_MOTE.get(), 21, 40).count(1).speed(0.2, 0.02).spread(50.0F).size(0.3F),
      new BreathPhase((ParticleType<ColorParticleOptions>)ModParticles.DRIVING_WIND.get(), 21, 40).count(1).speed(0.2, 0.02).spread(50.0F).size(1.0F, 0.5F)
   );

   public boolean isBlowHoleActive() {
      return this.blowHoleActive;
   }

   public void setBlowHoleActive(boolean blowHoleActive) {
      this.blowHoleActive = blowHoleActive;
   }

   public void toggleSuperBlowhole(boolean superBlowHole) {
      this.superBlowHole = superBlowHole;
   }

   public LeivekilthEntity(EntityType<? extends AbstractLargeMonster<LeivekilthEntity.Ability, LeivekilthEntity.StaggerState>> pEntityType, Level pLevel) {
      super(pEntityType, pLevel, LeivekilthEntity.Ability.class, LeivekilthEntity.StaggerState.class);
      this.getAttribute(Attributes.MAX_HEALTH)
         .setBaseValue(1000.0 * (Double)ModConfig.SERVER.LEIVEKILTH.MAX_HEALTH.get() * (Double)ModConfig.SERVER.GENERAL.MAX_HEALTH.get());
      this.getAttribute(Attributes.ATTACK_DAMAGE)
         .setBaseValue(20.0 * (Double)ModConfig.SERVER.LEIVEKILTH.ATTACK_DAMAGE.get() * (Double)ModConfig.SERVER.GENERAL.ATTACK_DAMAGE.get());
      this.setHealth(this.getMaxHealth());
      this.animationState = new LeivekilthAnimationState();
      this.head = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.tail = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.tail1 = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.tail2 = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.tail3 = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.tail4 = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.tail5 = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.tail6 = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.tail7 = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.right_forearm = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.left_forearm = new LeivekilthPartEntity(this, 3.0F, 3.0F);
      this.left_arm_tip = new LeivekilthPartEntity(this, 2.0F, 2.0F, false);
      this.right_arm_tip = new LeivekilthPartEntity(this, 2.0F, 2.0F, false);
      this.parts = new LeivekilthPartEntity[]{
         this.head,
         this.tail,
         this.tail1,
         this.tail2,
         this.tail3,
         this.tail4,
         this.tail5,
         this.tail6,
         this.right_forearm,
         this.left_forearm,
         this.right_arm_tip,
         this.left_arm_tip,
         this.tail7
      };
      this.groundBehaviorTree = new LeivekilthGroundBehaviorTree();
      this.aerialBehaviorTree = new LeivekilthAerialBehaviorTree();
      this.waterBehaviorTree = new LeivekilthWaterBehaviorTree();
      this.groundMoveControl = this.moveControl;
      this.groundLookControl = this.lookControl;
      this.flyMoveControl = new BigMobFlyController(this);
      this.swimMoveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.4F, 0.8F, true);
      this.swimLookControl = new SmoothSwimmingLookControl(this, 10);
      this.registerBreakablePart("head_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("head_break", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("right_upper_ice", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("right_lower_ice", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("left_upper_ice", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("left_lower_ice", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("tail", this.getMaxHealth() * 0.4F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_stagger", DamageTypes.ElementType.ICE, 0.05F);
      this.registerElementalHitzone("head_stagger", DamageTypes.ElementType.FIRE, 0.3F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_break", DamageTypes.ElementType.ICE, 0.05F);
      this.registerElementalHitzone("head_break", DamageTypes.ElementType.FIRE, 0.3F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.SLASHING, 0.55F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.BLUNT, 0.25F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.PIERCING, 0.25F);
      this.registerElementalHitzone("tail", DamageTypes.ElementType.ICE, 0.05F);
      this.registerElementalHitzone("tail", DamageTypes.ElementType.FIRE, 0.3F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.SLASHING, 0.25F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.BLUNT, 0.25F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.PIERCING, 0.25F);
      this.registerElementalHitzone("body", DamageTypes.ElementType.ICE, 0.05F);
      this.registerElementalHitzone("body", DamageTypes.ElementType.FIRE, 0.3F);
      this.registerRawHitzone("right_lower_ice", DamageTypes.WeaponType.BLUNT, 0.75F);
      this.registerRawHitzone("right_lower_ice", DamageTypes.WeaponType.SLASHING, 0.45F);
      this.registerRawHitzone("right_lower_ice", DamageTypes.WeaponType.PIERCING, 0.45F);
      this.registerElementalHitzone("right_lower_ice", DamageTypes.ElementType.ICE, 0.05F);
      this.registerElementalHitzone("right_lower_ice", DamageTypes.ElementType.FIRE, 0.3F);
      this.registerRawHitzone("right_upper_ice", DamageTypes.WeaponType.BLUNT, 0.75F);
      this.registerRawHitzone("right_upper_ice", DamageTypes.WeaponType.SLASHING, 0.45F);
      this.registerRawHitzone("right_upper_ice", DamageTypes.WeaponType.PIERCING, 0.45F);
      this.registerElementalHitzone("right_upper_ice", DamageTypes.ElementType.ICE, 0.05F);
      this.registerElementalHitzone("right_upper_ice", DamageTypes.ElementType.FIRE, 0.3F);
      this.registerRawHitzone("left_lower_ice", DamageTypes.WeaponType.BLUNT, 0.75F);
      this.registerRawHitzone("left_lower_ice", DamageTypes.WeaponType.SLASHING, 0.45F);
      this.registerRawHitzone("left_lower_ice", DamageTypes.WeaponType.PIERCING, 0.45F);
      this.registerElementalHitzone("left_lower_ice", DamageTypes.ElementType.ICE, 0.05F);
      this.registerElementalHitzone("left_lower_ice", DamageTypes.ElementType.FIRE, 0.3F);
      this.registerRawHitzone("left_upper_ice", DamageTypes.WeaponType.BLUNT, 0.75F);
      this.registerRawHitzone("left_upper_ice", DamageTypes.WeaponType.SLASHING, 0.45F);
      this.registerRawHitzone("left_upper_ice", DamageTypes.WeaponType.PIERCING, 0.45F);
      this.registerElementalHitzone("left_upper_ice", DamageTypes.ElementType.ICE, 0.05F);
      this.registerElementalHitzone("left_upper_ice", DamageTypes.ElementType.FIRE, 0.3F);
      this.navigation.setCanFloat(true);
      this.setPathfindingMalus(BlockPathTypes.WATER, 0.0F);
      this.damageUntilEnrage = this.getMaxHealth() * 0.4F;
   }

   public LeivekilthAnimationState getAnimationState() {
      return this.animationState;
   }

   public static Builder createAttributes() {
      return Animal.createLivingAttributes()
         .add(Attributes.MAX_HEALTH, 1000.0)
         .add(Attributes.MOVEMENT_SPEED, 0.4)
         .add(Attributes.ARMOR, 5.0)
         .add(Attributes.FOLLOW_RANGE, 100.0)
         .add(Attributes.ATTACK_DAMAGE, 20.0)
         .add(Attributes.ATTACK_KNOCKBACK, 5.0)
         .add(Attributes.FLYING_SPEED, 1.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.95);
   }

   @Override
   protected void registerGoals() {
      super.registerGoals();
      this.goalSelector.addGoal(0, new LeivekilthStaggerGoal(this));
      this.goalSelector.addGoal(0, new LeivekilthToppleGoal(this));
      this.goalSelector.addGoal(0, new LeivekilthStaggerRightGoal(this));
      this.goalSelector.addGoal(0, new LeivekilthStaggerLeftGoal(this));
      this.goalSelector.addGoal(0, new LeivekilthTailCutGoal(this));
      if (!this.isTame() || this.isTame() && this.getTamedBehavior() != AbstractLargeMonster.TamedBehavior.PASSIVE) {
         this.goalSelector.addGoal(1, new LeivekilthRightSlamGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthHeadStabGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthTurnGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthBellySlamGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthTailswipeGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthTurnSlamGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthBreathSpinGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthBreathForwardGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthEnrageGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthAirTailswipeGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthAirBombardGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthAirBreathGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthSupercoolDetonationGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthRightBreathGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthLeftBreathGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthRoarGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthBiteGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthSwipeGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthPressureBreathGoal(this));
         this.goalSelector.addGoal(1, new LeivekilthBellyFlopGoal(this));
      }

      this.goalSelector.addGoal(0, new LeivekilthFindLandGoal(this, 1.2));
      this.goalSelector.addGoal(1, new LeivekilthWanderSwimGoal(this, 1.0));
   }

   @Override
   public void tick() {
      super.tick();
      this.updateProceduralTailRotation();
      this.updateProceduralUpperBodyRotation();
      if (!this.level().isClientSide) {
         String[] tailBoneNames = new String[]{"tail", "tail1", "tail2", "tail3", "tail4", "tail5", "tail6"};

         for (int i = 0; i < this.tailRotators.length; i++) {
            float yRot = this.tailRotators[i].getValue() * (float) (Math.PI / 180.0);
            this.animationPlayer.setProceduralRawRotation(tailBoneNames[i], 0.0F, yRot, 0.0F);
         }

         String[] upperBodyBoneNames = new String[]{"upper_neck", "neck", "head"};

         for (int i = 0; i < this.upperBodyRotators.length; i++) {
            float yRot = this.upperBodyRotators[i].getValue() * (float) (Math.PI / 180.0);
            this.animationPlayer.setProceduralRawRotation(upperBodyBoneNames[i], 0.0F, yRot, 0.0F);
         }

         if (this.isTailCut()) {
            this.tail7.discard();
            this.tail6.discard();
            this.tail5.discard();
         }

         if (this.tickCount % 40 == 0 && this.isAerial()) {
            this.spawnBombardmentGlobs();
         }

         if (this.getTarget() != null) {
            if (!this.isAerial()) {
               this.groundBehaviorTree.tick(this);
            } else {
               this.aerialBehaviorTree.tick(this);
            }
         }

         this.handleBreathingParticlesServerSide();
         this.handleBlowHoleParticlesServerSide();
         this.handlePressureBreathParticlesServerSide();
         this.handleWaterFloating();
         this.pathUpdateCooldown--;
      }
   }

   private void updateProceduralTailRotation() {
      float BASE_STIFFNESS = 0.8F;
      float TIP_STIFFNESS = 0.9F;
      float BASE_DAMPING = 0.45F;
      float TIP_DAMPING = 0.55F;
      float BEND_FACTOR = -1.25F;
      float MAX_TURN_VELOCITY = 12.5F;
      float CHAIN_AMPLIFICATION = 1.0F;
      if (this.isAttacking()) {
         BEND_FACTOR *= 0.5F;
      }

      float turnVelocity = Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO);
      float clampedTurnVelocity = Mth.clamp(turnVelocity, -12.5F, 12.5F);

      for (int i = 0; i < this.tailRotators.length; i++) {
         float targetBendAngle;
         if (i == 0) {
            targetBendAngle = clampedTurnVelocity * BEND_FACTOR;
         } else {
            targetBendAngle = this.tailRotators[i - 1].getPrevValue() * 1.0F;
         }

         float progress = (float)i / (float)(this.tailRotators.length - 1);
         float stiffness = Mth.lerp(progress, 0.8F, 0.9F);
         float damping = Mth.lerp(progress, 0.45F, 0.55F);
         this.tailRotators[i].update(targetBendAngle, stiffness, damping);
      }
   }

   private void updateProceduralUpperBodyRotation() {
      float STIFFNESS = 0.5F;
      float DAMPING = 0.75F;
      float BEND_FACTOR = 1.25F;
      float MAX_TURN_VELOCITY = 20.0F;
      float[] bendDistribution = new float[]{0.15F, 0.4F, 0.75F};
      float turnVelocity = Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO);
      float clampedTurnVelocity = Mth.clamp(turnVelocity, -20.0F, 20.0F);

      for (int i = 0; i < this.upperBodyRotators.length; i++) {
         float target = clampedTurnVelocity * 1.25F * bendDistribution[i];
         this.upperBodyRotators[i].update(target, 0.5F, 0.75F);
      }
   }

   public InteractionResult mobInteract(Player pPlayer, InteractionHand pHand) {
      return InteractionResult.PASS;
   }

   private void handleWaterFloating() {
      if (this.isInWater() && !this.isAerial()) {
         this.setNoGravity(true);
         if (this.getNavigation() instanceof FlyingPathNavigation) {
            this.disableFly();
         }

         this.moveControl = this.swimMoveControl;
         this.lookControl = this.swimLookControl;
      } else if (this.isAerial()) {
         this.setNoGravity(true);
         if (!(this.getNavigation() instanceof FlyingPathNavigation)) {
            this.enableFly();
         }

         this.moveControl = this.flyMoveControl;
         this.lookControl = this.swimLookControl;
      } else {
         this.setNoGravity(false);
         if (this.getNavigation() instanceof FlyingPathNavigation) {
            this.disableFly();
         }

         this.moveControl = this.groundMoveControl;
         this.lookControl = this.groundLookControl;
      }
   }

   public void fireSupercooledOrb(Vec3 moveVec) {
      if (!this.level().isClientSide) {
         SupercooledOrbEntity orb = new SupercooledOrbEntity(this.level(), this);
         orb.setPos(this.head.position());
         orb.setDeltaMovement(moveVec);
         this.level().addFreshEntity(orb);
         this.level().broadcastEntityEvent(orb, (byte)4);
      }
   }

   private void spawnPartBreakEffects(Vec3 pos) {
      if (!this.level().isClientSide) {
         int particleCount = 30;

         for (int i = 0; i < 30; i++) {
            double motionX = (this.random.nextDouble() - 0.5) * 0.3;
            double motionY = this.random.nextDouble() * 0.5;
            double motionZ = (this.random.nextDouble() - 0.5) * 0.3;
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.ICE_SHARD.get(), 1.0F, 1.0F, 1.0F, 0.3F, -1
            );
            Vec3 velocity = new Vec3(motionX, motionY, motionZ);
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, pos.add(new Vec3(0.0, 0.5, 0.0)), velocity, true), this);
         }

         this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GLASS_BREAK, this.getSoundSource(), 1.0F, 1.0F);
      }
   }

   public void spawnBombardmentGlobs() {
      if (!this.level().isClientSide) {
         for (Entity part : List.of(this, this.tail1, this.tail2, this.tail3, this.tail4)) {
            Vec3 origin = part.position().add(this.getLookAngle().normalize().scale(4.0).add(new Vec3(0.0, 1.0, 0.0)));
            VolatileGlobEntity glob = new VolatileGlobEntity(this.level(), this);
            glob.setPos(origin);
            double dirX = (this.random.nextDouble() - 0.5) * 3.0;
            double dirY = -1.0;
            double dirZ = (this.random.nextDouble() - 0.5) * 0.9;
            float velocity = 0.4F;
            float inaccuracy = 12.0F;
            glob.shoot(dirX, dirY, dirZ, velocity, inaccuracy);
            glob.setDeltaMovement(glob.getDeltaMovement().multiply(1.0, 0.7, 1.0));
            this.level().addFreshEntity(glob);
         }
      }
   }

   public void spawnVolatileGlobs() {
      String mouthBoneName = "head_anchor";
      Vec3 origin = this.head.position().add(new Vec3(0.0, 1.2, 0.0));
      Quaternionf entityOrientation = new Quaternionf();
      entityOrientation.rotateY(-this.yHeadRot * (float) (Math.PI / 180.0));
      entityOrientation.rotateX(-this.getXRot() * (float) (Math.PI / 180.0));
      Quaternionf animatedBoneRotation = this.animationPlayer.getAbsolutePartRotation(mouthBoneName);
      animatedBoneRotation.conjugate();
      Quaternionf finalRotation = new Quaternionf(entityOrientation).mul(animatedBoneRotation);
      Vector3f forwardVector = new Vector3f(0.0F, 0.0F, 1.0F);
      forwardVector.rotate(finalRotation);
      Vec3 direction = new Vec3((double)forwardVector.x(), (double)forwardVector.y(), (double)forwardVector.z());

      for (int i = 0; i < 1; i++) {
         VolatileGlobEntity glob = new VolatileGlobEntity(this.level(), this);
         glob.setPos(origin);
         float velocity = 0.2F;
         float inaccuracy = 6.0F;
         glob.shoot(direction.x, direction.y, direction.z, velocity, inaccuracy);
         this.level().addFreshEntity(glob);
      }
   }

   @Override
   protected SoundEvent getMusic() {
      return (SoundEvent)ModSounds.LEIVEKILTH_THEME.get();
   }

   private void handleBlowHoleParticlesServerSide() {
      if (this.superBlowHole) {
         Vec3 origin = this.position().add(new Vec3(0.0, 1.0, 0.0));
         Vec3 direction = new Vec3(0.0, -1.0, 0.0);
         RandomSource random = this.getRandom();
         if (this.tickCount % 15 == 0) {
            this.level()
               .playSound(
                  null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.LEIVEKILTH_ICE_BREATH_LOOP.get(), this.getSoundSource(), 0.5F, 1.0F
               );
         }

         if (this.tickCount % 10 == 0) {
            this.level()
               .playSound(
                  null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.LEIVEKILTH_ICE_BREATH_LOOP2.get(), this.getSoundSource(), 0.5F, 1.0F
               );
         }

         for (int i = 0; i < 3; i++) {
            Vec3 velocity = direction.scale(2.0)
               .add((random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.5);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.DRIVING_WIND.get(), 1.0F, 1.0F, 1.0F, 1.5F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, origin, velocity, true), this);
         }

         for (int i = 0; i < 10; i++) {
            Vec3 velocity = direction.scale(4.0)
               .add((random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 0.7);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.ICE_SHARD.get(), 1.0F, 1.0F, 1.0F, 0.3F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, origin, velocity, true), this);
         }

         Vec3 cross = this.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).normalize();

         for (int i = 0; i < 5; i++) {
            Vec3 velocity = direction.scale(2.0)
               .add((random.nextDouble() - 0.5) * 1.5, (random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 1.5);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.FROST_MOTE.get(), 1.0F, 1.0F, 1.0F, 0.25F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, origin, velocity, true), this);
         }
      }

      if (this.blowHoleActive) {
         Vec3 originx = this.position().add(new Vec3(0.0, 1.0, 0.0));
         Vec3 directionx = new Vec3(0.0, -1.0, 0.0);
         RandomSource randomx = this.getRandom();
         if (this.tickCount % 15 == 0) {
            this.level()
               .playSound(
                  null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.LEIVEKILTH_ICE_BREATH_LOOP.get(), this.getSoundSource(), 0.5F, 1.0F
               );
         }

         if (this.tickCount % 10 == 0) {
            this.level()
               .playSound(
                  null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.LEIVEKILTH_ICE_BREATH_LOOP2.get(), this.getSoundSource(), 0.5F, 1.0F
               );
         }

         for (int i = 0; i < 2; i++) {
            Vec3 velocity = directionx.scale(0.5)
               .add((randomx.nextDouble() - 0.5) * 0.2, (randomx.nextDouble() - 0.5) * 0.2, (randomx.nextDouble() - 0.5) * 0.2);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.DRIVING_WIND.get(), 1.0F, 1.0F, 1.0F, 0.8F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, originx, velocity, true), this);
         }
      }
   }

   private void handleBreathingParticlesServerSide() {
      if (this.iceBreath) {
         if (this.tickCount % 15 == 0) {
            this.level()
               .playSound(
                  null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.LEIVEKILTH_ICE_BREATH_LOOP.get(), this.getSoundSource(), 2.0F, 1.0F
               );
         }

         if (this.tickCount % 10 == 0) {
            this.level()
               .playSound(
                  null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.LEIVEKILTH_ICE_BREATH_LOOP2.get(), this.getSoundSource(), 2.0F, 1.0F
               );
         }

         String mouthBoneName = "head_anchor";
         Vec3 origin = this.head.position().add(new Vec3(0.0, 1.2, 0.0));
         if (this.getCurrentAbility() == LeivekilthEntity.Ability.SUPERCOOL_DETONATION) {
            origin = origin.add(new Vec3(0.0, 1.0, 0.0)).add(this.getLookAngle().normalize().scale(1.5));
         }

         Quaternionf entityOrientation = new Quaternionf();
         entityOrientation.rotateY(-this.yHeadRot * (float) (Math.PI / 180.0));
         entityOrientation.rotateX(-this.getXRot() * (float) (Math.PI / 180.0));
         Quaternionf animatedBoneRotation = this.animationPlayer.getAbsolutePartRotation(mouthBoneName);
         Quaternionf finalRotation = new Quaternionf(entityOrientation).mul(animatedBoneRotation);
         Vector3f forwardVector = new Vector3f(0.0F, 0.0F, 1.0F);
         forwardVector.rotate(finalRotation);
         Vec3 direction = new Vec3((double)forwardVector.x(), (double)forwardVector.y(), (double)forwardVector.z());
         RandomSource random = this.getRandom();

         for (int i = 0; i < 3; i++) {
            Vec3 velocity = direction.scale(1.5)
               .add((random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.5);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.DRIVING_WIND.get(), 1.0F, 1.0F, 1.0F, 1.5F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, origin, velocity, true), this);
         }

         for (int i = 0; i < 4; i++) {
            Vec3 velocity = direction.scale(2.0)
               .add((random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 0.7);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.ICE_SHARD.get(), 1.0F, 1.0F, 1.0F, 0.3F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, origin, velocity, true), this);
         }

         Vec3 cross = this.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).normalize();
         if (this.tickCount % 2 == 0) {
            Vec3 velocity = direction.scale(0.4)
               .add((random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 0.7);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.FROST_MOTE.get(), 1.0F, 1.0F, 1.0F, 0.25F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, origin, velocity, true), this);
         }
      }
   }

   public void handlePressureBreathParticlesServerSide() {
      if (!this.level().isClientSide() && this.pressureBreath) {
         Vec3 origin = this.head.position().add(new Vec3(0.0, 0.5, 0.0));
         PRESSURE_BREATH_SEQUENCE.tick(this, this.pressureBreathTick++, origin, this.getLookAngle(), this.getRandom());
      }
   }

   @Override
   public void handleParticleImpact(Vec3 impactPos) {
      if (!this.level().isClientSide()) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(1.0F)
            .knockback(AbstractLargeMonster.KnockbackType.NONE, 1.0)
            .addEffect(new MobEffectInstance((MobEffect)ModEffects.FROSTVEIN.get(), 400, 0, false, false, true), 0.5F)
            .withElement(DamageTypes.ElementType.ICE)
            .build();
         this.dealDamageInOrientedBox(impactPos, new Vec3(0.0, 0.0, 0.0), 6.0, 6.0, 6.0, attackDefinition);
      }
   }

   public void spawnIceEffects(Vec3 offset, float spawnRadius, int coreMistCount, int frostMoteCount) {
      if (!this.level().isClientSide) {
         Vec3 rotatedOffset = offset.yRot(-this.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 centerPos = this.position().add(rotatedOffset);

         for (int i = 0; i < coreMistCount; i++) {
            double angle = this.getRandom().nextDouble() * 2.0 * Math.PI;
            double distance = this.getRandom().nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.CORE_MIST.get(), 1.0F, 1.0F, 1.0F, 0.8F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, Vec3.ZERO, true), this);
         }

         for (int i = 0; i < frostMoteCount; i++) {
            double distance = this.getRandom().nextDouble() * (double)spawnRadius * 1.5;
            double phi = this.getRandom().nextDouble() * 2.0 * Math.PI;
            double cosTheta = 2.0 * this.getRandom().nextDouble() - 1.0;
            double sinTheta = Math.sqrt(1.0 - cosTheta * cosTheta);
            double offsetX = distance * sinTheta * Math.cos(phi);
            double offsetY = distance * cosTheta;
            double offsetZ = distance * sinTheta * Math.sin(phi);
            Vec3 particleSpawnPos = centerPos.add(offsetX, offsetY, offsetZ);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.FROST_MOTE.get(), 1.0F, 1.0F, 1.0F, 0.25F, this.getId()
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, Vec3.ZERO, true), this);
         }
      }
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(TURN_STATE, LeivekilthEntity.TurnState.NONE.ordinal());
      this.entityData.define(TURN_SLAM_STATE, LeivekilthEntity.TurnSlamState.NONE.ordinal());
      this.entityData.define(AIR_BOMBARD_STATE, LeivekilthEntity.AirBombardState.NONE.ordinal());
      this.entityData.define(AIR_TAIL_CUT_STATE, LeivekilthEntity.AirTailCutState.NONE.ordinal());
      this.entityData.define(AIR_TOPPLE_STATE, LeivekilthEntity.AirToppleState.NONE.ordinal());
      this.entityData.define(AERIAL, false);
      this.entityData.define(TAIL_CUT, false);
      this.entityData.define(RIGHT_UPPER_ICE_BROKEN, false);
      this.entityData.define(RIGHT_LOWER_ICE_BROKEN, false);
      this.entityData.define(LEFT_LOWER_ICE_BROKEN, false);
      this.entityData.define(LEFT_UPPER_ICE_BROKEN, false);
      this.entityData.define(HEAD_ICE_BROKEN, false);
      this.entityData.define(SWIPE_STATE, LeivekilthEntity.SwipeState.NONE.ordinal());
      this.entityData.define(BITE_STATE, LeivekilthEntity.BiteState.NONE.ordinal());
      this.entityData.define(PRESSURE_BREATH_STATE, LeivekilthEntity.PressureBreathState.NONE.ordinal());
      this.entityData.define(BELLY_FLOP_STATE, LeivekilthEntity.BellyFlopState.NONE.ordinal());
   }

   @Override
   public void addAdditionalSaveData(CompoundTag pCompound) {
      super.addAdditionalSaveData(pCompound);
      pCompound.putBoolean("TailCut", this.isTailCut());
      pCompound.putBoolean("RightUpperIceBroken", this.isRightUpperIceBroken());
      pCompound.putBoolean("RightLowerIceBroken", this.isRightLowerIceBroken());
      pCompound.putBoolean("LeftUpperIceBroken", this.isLeftUpperIceBroken());
      pCompound.putBoolean("LeftLowerIceBroken", this.isLeftLowerIceBroken());
      pCompound.putBoolean("HeadIceBroken", this.isHeadIceBroken());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag pCompound) {
      super.readAdditionalSaveData(pCompound);
      this.entityData.set(TAIL_CUT, pCompound.getBoolean("TailCut"));
      this.entityData.set(RIGHT_UPPER_ICE_BROKEN, pCompound.getBoolean("RightUpperIceBroken"));
      this.entityData.set(RIGHT_LOWER_ICE_BROKEN, pCompound.getBoolean("RightLowerIceBroken"));
      this.entityData.set(LEFT_UPPER_ICE_BROKEN, pCompound.getBoolean("LeftUpperIceBroken"));
      this.entityData.set(LEFT_LOWER_ICE_BROKEN, pCompound.getBoolean("LeftLowerIceBroken"));
      this.entityData.set(HEAD_ICE_BROKEN, pCompound.getBoolean("HeadIceBroken"));
   }

   @Override
   protected Map<String, String> getBoneHierarchy() {
      return LEIVEKILTH_HIERARCHY;
   }

   @Override
   protected Map<String, Vec3> getDefaultOffsets() {
      return LEIVEKILTH_DEFAULT_OFFSETS;
   }

   @Override
   protected Map<String, Vec3> getDefaultRotations() {
      return LEIVEKILTH_DEFAULT_ROTATIONS;
   }

   @Override
   protected String getBoneNameForPart(LargeMonsterPartEntity<?> part) {
      if (part == this.head) {
         return "head_anchor";
      } else if (part == this.tail) {
         return "tail_anchor";
      } else if (part == this.tail1) {
         return "tail1_anchor";
      } else if (part == this.tail2) {
         return "tail2_anchor";
      } else if (part == this.tail3) {
         return "tail3_anchor";
      } else if (part == this.tail4) {
         return "tail4_anchor";
      } else if (part == this.tail5) {
         return "tail5_anchor";
      } else if (part == this.tail6) {
         return "tail6_anchor";
      } else if (part == this.tail7) {
         return "tail7_anchor";
      } else if (part == this.left_arm_tip) {
         return "left_armtip_membrane1";
      } else if (part == this.right_arm_tip) {
         return "right_armtip_membrane1";
      } else if (part == this.left_forearm) {
         return "left_arm_tip";
      } else {
         return part == this.right_forearm ? "right_arm_tip" : "";
      }
   }

   @Override
   public boolean hurt(DamageSource pSource, float pAmount) {
      float amount = pAmount;
      if (!this.isRightUpperIceBroken()) {
         amount = pAmount * 0.9F;
      }

      if (!this.isRightLowerIceBroken()) {
         amount *= 0.9F;
      }

      if (!this.isLeftUpperIceBroken()) {
         amount *= 0.9F;
      }

      if (!this.isLeftLowerIceBroken()) {
         amount *= 0.9F;
      }

      if (!this.isHeadIceBroken()) {
         amount *= 0.9F;
      }

      return super.hurt(pSource, amount);
   }

   @Override
   public LargeMonsterPartEntity<?>[] getBodyParts() {
      return this.parts;
   }

   @Override
   protected boolean isPartBreakDeferred(String partName, DamageSource source) {
      return this.getCurrentAbility() == LeivekilthEntity.Ability.ENRAGE || this.getCurrentAbility() == LeivekilthEntity.Ability.SUPERCOOL_DETONATION;
   }

   @Override
   protected void onPartBroken(String partName, DamageSource source) {
      switch (partName) {
         case "head_stagger":
            this.handleStagger(source);
            break;
         case "head_break":
            if (!this.isHeadIceBroken()) {
               if (this.isAerial()) {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.TOPPLE);
               } else if (this.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER) {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.TOPPLE);
               } else {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER);
               }

               this.setHeadIceBroken(true);
               ItemStack item = new ItemStack((ItemLike)ModItems.HOARFROST_SHARD.get());
               ItemEntity itemEntity = new ItemEntity(this.level(), this.head.getX(), this.head.getY(), this.head.getZ(), item);
               this.level().addFreshEntity(itemEntity);
               this.spawnPartBreakEffects(this.head.position());
            }
            break;
         case "right_upper_ice":
            if (!this.isRightUpperIceBroken()) {
               if (this.isAerial()) {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER);
               } else {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER_RIGHT);
               }

               this.setRightUpperIceBroken(true);
               ItemStack item = new ItemStack((ItemLike)ModItems.HOARFROST_SHARD.get());
               ItemEntity itemEntity = new ItemEntity(
                  this.level(), this.right_forearm.getX(), this.right_forearm.getY(), this.right_forearm.getZ(), item
               );
               this.level().addFreshEntity(itemEntity);
               this.spawnPartBreakEffects(this.right_forearm.position());
            }
            break;
         case "right_lower_ice":
            if (!this.isRightLowerIceBroken()) {
               if (this.isAerial()) {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER);
               } else {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER_RIGHT);
               }

               this.setRightLowerIceBroken(true);
               ItemStack item = new ItemStack((ItemLike)ModItems.HOARFROST_SHARD.get());
               ItemEntity itemEntity = new ItemEntity(
                  this.level(), this.right_arm_tip.getX(), this.right_arm_tip.getY(), this.right_arm_tip.getZ(), item
               );
               this.level().addFreshEntity(itemEntity);
               this.spawnPartBreakEffects(this.right_arm_tip.position());
            }
            break;
         case "left_upper_ice":
            if (!this.isLeftUpperIceBroken()) {
               if (this.isAerial()) {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER);
               } else {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER_LEFT);
               }

               this.setLeftUpperIceBroken(true);
               ItemStack item = new ItemStack((ItemLike)ModItems.HOARFROST_SHARD.get());
               ItemEntity itemEntity = new ItemEntity(
                  this.level(), this.left_forearm.getX(), this.left_forearm.getY(), this.left_forearm.getZ(), item
               );
               this.level().addFreshEntity(itemEntity);
               this.spawnPartBreakEffects(this.left_forearm.position());
            }
            break;
         case "left_lower_ice":
            if (!this.isLeftLowerIceBroken()) {
               if (this.isAerial()) {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER);
               } else {
                  this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER_LEFT);
               }

               this.setLeftLowerIceBroken(true);
               ItemStack item = new ItemStack((ItemLike)ModItems.HOARFROST_SHARD.get());
               ItemEntity itemEntity = new ItemEntity(
                  this.level(), this.left_arm_tip.getX(), this.left_arm_tip.getY(), this.left_arm_tip.getZ(), item
               );
               this.level().addFreshEntity(itemEntity);
               this.spawnPartBreakEffects(this.left_arm_tip.position());
            }
            break;
         case "tail":
            if (!this.isTailCut()) {
               this.setTailCut(true);
               this.setCurrentStaggerState(LeivekilthEntity.StaggerState.TAIL_CUT);
               Vec3 directionToPart = this.tail4.position().subtract(this.position()).normalize();
               float tailYaw = this.getYRot();
               LeivekilthPartEntity part = this.tail5;
               double flingSpeed = 0.1;
               double upwardSpeed = 0.8;
               LeivekilthTailEntity tailEntity = new LeivekilthTailEntity(this.level(), part.getX(), part.getY(), part.getZ(), tailYaw);
               tailEntity.setDeltaMovement(directionToPart.x * flingSpeed, upwardSpeed, directionToPart.z * flingSpeed);
               this.level().addFreshEntity(tailEntity);
            }
      }
   }

   @Nullable
   @Override
   protected List<String> getLogicalPartNamesFor(LargeMonsterPartEntity<?> physicalPart) {
      if (physicalPart == this.head) {
         return List.of("head_stagger", "head_break");
      } else if (this.isTailPart((LeivekilthPartEntity)physicalPart)) {
         return List.of("tail");
      } else if (physicalPart == this.right_forearm) {
         return List.of("right_upper_ice");
      } else if (physicalPart == this.right_arm_tip) {
         return List.of("right_lower_ice");
      } else if (physicalPart == this.left_forearm) {
         return List.of("left_upper_ice");
      } else {
         return physicalPart == this.left_arm_tip ? List.of("left_lower_ice") : null;
      }
   }

   private void handleStagger(DamageSource source) {
      if (this.getCurrentStaggerState() == LeivekilthEntity.StaggerState.TOPPLE) {
         this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER);
      } else if (this.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER) {
         this.setCurrentStaggerState(LeivekilthEntity.StaggerState.TOPPLE);
         this.toppleCount++;
      } else if (this.getCurrentAbility() == LeivekilthEntity.Ability.SUPERCOOL_DETONATION) {
         this.setCurrentStaggerState(LeivekilthEntity.StaggerState.TOPPLE);
         this.toppleCount++;
      } else if (this.staggerCount % 2 == 0 && this.staggerCount != 0) {
         this.setCurrentStaggerState(LeivekilthEntity.StaggerState.TOPPLE);
         this.toppleCount++;
      } else {
         this.setCurrentStaggerState(LeivekilthEntity.StaggerState.STAGGER);
      }

      float newHealth = this.getStaggerPartBaseHealth() * (1.0F + 0.5F * (float)this.staggerCount);
      this.resetPartHealth(this.getStaggerPartName(), newHealth);
   }

   @Override
   protected void onFlashed(DamageSource source) {
   }

   @Override
   public String getStaggerPartName() {
      return "head_stagger";
   }

   @Override
   public float getStaggerPartBaseHealth() {
      return this.getMaxHealth() * 0.1F;
   }

   @Override
   public float getFlinchPartBaseHealth() {
      return this.getMaxHealth() * 0.15F;
   }

   public double tryRightSlam() {
      if (!this.isAttacking() && this.tickCount - this.lastRightSlam >= 100 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 6.0), 6.0, 6.0, 6.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryHeadStab() {
      if (!this.isAttacking() && this.tickCount - this.lastHeadStab >= 100 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 8.0), 6.0, 6.0, 12.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryBellySlam() {
      if (!this.isAttacking() && this.tickCount - this.lastBellySlam >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 5.0), 20.0, 20.0, 5.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryBite() {
      if (!this.isAttacking() && this.tickCount - this.lastBite >= 100 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 0.0), 20.0, 20.0, 20.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryTailswipe() {
      if (!this.isAttacking() && this.tickCount - this.lastTailswipe >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, -10.0), 20.0, 20.0, 10.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryTurnSlam() {
      if (!this.isAttacking() && this.tickCount - this.lastTurnSlam >= 300 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean zone1 = this.isTargetInOrientedBox(this.getTarget(), new Vec3(7.0, 0.0, 0.0), 10.0, 10.0, 10.0);
         boolean zone2 = this.isTargetInOrientedBox(this.getTarget(), new Vec3(-7.0, 0.0, 0.0), 10.0, 10.0, 10.0);
         if (zone1 || zone2) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double trySwipe() {
      if (!this.isAttacking() && this.tickCount - this.lastTurnSlam >= 300 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean zone1 = this.isTargetInOrientedBox(this.getTarget(), new Vec3(7.0, 0.0, 0.0), 10.0, 10.0, 10.0);
         boolean zone2 = this.isTargetInOrientedBox(this.getTarget(), new Vec3(-7.0, 0.0, 0.0), 10.0, 10.0, 10.0);
         if (zone1 || zone2) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryTurn() {
      if (!this.isAttacking() && !this.isAerial() && this.getTarget() != null && this.getTarget().isAlive() && this.tickCount - this.lastTurn >= 200) {
         Vec3 vecToTarget = this.getTarget().position().subtract(this.position()).normalize();
         double dotProduct = vecToTarget.dot(this.getLookAngle());
         return dotProduct > 0.25 ? 0.0 : 1.0;
      } else {
         return 0.0;
      }
   }

   public double tryGlance() {
      if (!this.isAttacking()
         && !this.isAerial()
         && this.findNthHighestThreat(2) != null
         && this.findNthHighestThreat(2).isAlive()
         && this.tickCount - this.lastGlance >= 300
         && this.lastUsedAbility != LeivekilthEntity.Ability.TURN) {
         LivingEntity target = this.findNthHighestThreat(2);
         Vec3 vecToTarget = target.position().subtract(this.position()).normalize();
         double dotProduct = vecToTarget.dot(this.getLookAngle());
         return dotProduct > 0.25 ? 0.0 : 1.0;
      } else {
         return 0.0;
      }
   }

   public double tryBreathSpin() {
      if (!this.isAttacking() && !this.isAerial() && this.getTarget() != null && this.getTarget().isAlive() && this.tickCount - this.lastBreathSpin >= 600) {
         double score = 0.0;
         if (this.distanceToSqr(this.getTarget()) < 25.0) {
            score = 30.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryBreathForward() {
      if (!this.isAttacking() && !this.isAerial() && this.getTarget() != null && this.getTarget().isAlive() && this.tickCount - this.lastBreathForward >= 600) {
         double score = 0.0;
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 15.0), 5.0, 6.0, 30.0);
         if (targetInZone) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryAirTailswipe() {
      if (!this.isAttacking() && this.isAerial() && this.getTarget() != null && this.getTarget().isAlive() && this.tickCount - this.lastAirTailswipe >= 200) {
         double score = 0.0;
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, -10.0, 6.0), 4.0, 20.0, 15.0);
         if (targetInZone) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryAirBreath() {
      if (!this.isAttacking() && this.isAerial() && this.getTarget() != null && this.getTarget().isAlive() && this.tickCount - this.lastAirBreath >= 200) {
         double score = 0.0;
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, -10.0, 17.0), 4.0, 20.0, 20.0);
         if (targetInZone) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryAirBombard() {
      return !this.isAttacking()
            && this.isAerial()
            && this.getTarget() != null
            && this.getTarget().isAlive()
            && this.tickCount - this.lastAirBombard >= 200
            && this.lastUsedAbility != LeivekilthEntity.Ability.AIR_BOMBARD
         ? 1.0
         : 0.0;
   }

   public double trySupercoolDetonation() {
      if (!this.isAttacking() && this.isAerial() && this.getTarget() != null && this.getTarget().isAlive() && this.tickCount - this.lastSupercoolDetonation >= 200) {
         double score = 100.0;
         return this.enrageTicks <= 1000 ? 0.0 : score;
      } else {
         return 0.0;
      }
   }

   public double tryRightBreath() {
      if (!this.isAttacking() && this.tickCount - this.lastRightBreath >= 300 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean zone1 = this.isTargetInOrientedBox(this.getTarget(), new Vec3(7.0, 0.0, 0.0), 10.0, 10.0, 10.0);
         if (zone1) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryLeftBreath() {
      if (!this.isAttacking() && this.tickCount - this.lastLeftBreath >= 300 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean zone2 = this.isTargetInOrientedBox(this.getTarget(), new Vec3(-7.0, 0.0, 0.0), 10.0, 10.0, 10.0);
         if (zone2) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryRoar() {
      return !this.isAttacking() && this.tickCount - this.lastRoar >= 2000 && this.getTarget() != null && this.getTarget().isAlive() ? 100.0 : 0.0;
   }

   public double tryPressureBreath() {
      if (!this.isAttacking() && this.tickCount - this.lastPressureBreath >= 400 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 0.0), 40.0, 40.0, 40.0);
         return !targetInZone ? 0.0 : 45.0;
      } else {
         return 0.0;
      }
   }

   public BehaviorStatus startTurn() {
      this.setCurrentAbility(LeivekilthEntity.Ability.TURN);
      this.lastTurn = this.tickCount;
      this.turnTarget = this.getTarget();
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startGlance() {
      this.setCurrentAbility(LeivekilthEntity.Ability.TURN);
      this.lastGlance = this.tickCount;
      this.turnTarget = this.findNthHighestThreat(2);
      this.applyTemporaryThreat(this.findNthHighestThreat(2).getUUID(), 1000.0F, 100);
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startAirBombard() {
      this.setCurrentAbility(LeivekilthEntity.Ability.AIR_BOMBARD);
      this.lastAirBombard = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSwipe() {
      this.setCurrentAbility(LeivekilthEntity.Ability.SWIPE);
      this.lastTurnSlam = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startBite() {
      this.setCurrentAbility(LeivekilthEntity.Ability.BITE);
      this.lastBite = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startPressureBreath() {
      this.setCurrentAbility(LeivekilthEntity.Ability.PRESSURE_BREATH);
      this.lastPressureBreath = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public double tryBellyFlop() {
      if (!this.isAttacking() && !this.isAerial() && this.tickCount - this.lastBellyFlop >= 500 && this.getTarget() != null && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 30.0), 20.0, 10.0, 40.0);
         return !targetInZone ? 0.0 : 30.0;
      } else {
         return 0.0;
      }
   }

   public BehaviorStatus startBellyFlop() {
      this.setCurrentAbility(LeivekilthEntity.Ability.BELLY_FLOP);
      this.lastBellyFlop = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startRoar() {
      this.setCurrentAbility(LeivekilthEntity.Ability.ROAR);
      this.lastRoar = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSupercoolDetonation() {
      this.setCurrentAbility(LeivekilthEntity.Ability.SUPERCOOL_DETONATION);
      this.lastSupercoolDetonation = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startAirBreath() {
      this.setCurrentAbility(LeivekilthEntity.Ability.AIR_BREATH);
      this.lastAirBreath = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startAirTailswipe() {
      this.setCurrentAbility(LeivekilthEntity.Ability.AIR_TAILSWIPE);
      this.lastAirTailswipe = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startBreathSpin() {
      this.setCurrentAbility(LeivekilthEntity.Ability.BREATH_SPIN);
      this.lastBreathSpin = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startRightBreath() {
      this.setCurrentAbility(LeivekilthEntity.Ability.RIGHT_BREATH);
      this.lastRightBreath = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startLeftBreath() {
      this.setCurrentAbility(LeivekilthEntity.Ability.LEFT_BREATH);
      this.lastLeftBreath = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startBreathForward() {
      this.setCurrentAbility(LeivekilthEntity.Ability.BREATH_FORWARD);
      this.lastBreathForward = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTurnSlam() {
      this.setCurrentAbility(LeivekilthEntity.Ability.TURN_SLAM);
      this.lastTurnSlam = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startHeadStab() {
      this.setCurrentAbility(LeivekilthEntity.Ability.HEAD_STAB);
      this.lastHeadStab = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startBellySlam() {
      this.setCurrentAbility(LeivekilthEntity.Ability.BELLY_SLAM);
      this.lastBellySlam = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startRightSlam() {
      this.setCurrentAbility(LeivekilthEntity.Ability.RIGHT_SLAM);
      this.lastRightSlam = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTailswipe() {
      this.setCurrentAbility(LeivekilthEntity.Ability.TAILSWIPE);
      this.lastTailswipe = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus updateGroundMovement(LivingEntity target) {
      if (this.isTame() && this.getTamedStance() == AbstractLargeMonster.TamedStance.FOLLOWING) {
         return BehaviorStatus.FAILURE;
      } else if (this.isAttacking()) {
         return BehaviorStatus.FAILURE;
      } else if (this.isInWater()) {
         return BehaviorStatus.FAILURE;
      } else if (target != null && target.isAlive()) {
         if (this.distanceToSqr(target) <= 36.0) {
            this.getNavigation().stop();
            return BehaviorStatus.SUCCESS;
         } else {
            if (this.pathUpdateCooldown <= 0) {
               this.pathUpdateCooldown = 5;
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
         double HOVER_ALTITUDE_ABOVE_TARGET = 14.0;
         double VERTICAL_TOLERANCE = 2.0;
         double MAX_ENGAGEMENT_DISTANCE_SQUARED = 36.0;
         int CHASE_DELAY_TICKS = 2;
         int COAST_DURATION_TICKS = 15;
         double CHASE_SPEED = 0.5;
         double APPROACH_SPEED = 0.4;
         double HOVER_SPEED = 0.2;
         if (this.isAttacking() && this.getCurrentAbility() != LeivekilthEntity.Ability.AIR_TAILSWIPE) {
            this.timeTargetOutOfRange = 0;
            this.timeInRange = 0;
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
            if (horizontalDistanceSq > 36.0) {
               this.timeInRange = 0;
               this.timeTargetOutOfRange++;
               if (this.timeTargetOutOfRange > 2) {
                  destinationX = targetPos.x();
                  destinationZ = targetPos.z();
                  dynamicSpeed = 0.5;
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

            double idealAltitude = targetPos.y() + 14.0;
            double destinationY;
            if (Math.abs(dragonPos.y() - idealAltitude) > 2.0) {
               destinationY = idealAltitude;
            } else {
               destinationY = dragonPos.y();
            }

            if (!this.getNavigation().isDone() && this.pathUpdateCooldown > 0) {
               this.getNavigation().setSpeedModifier(dynamicSpeed);
            } else {
               boolean pathFound = this.getNavigation().moveTo(destinationX, destinationY, destinationZ, dynamicSpeed);
               this.pathUpdateCooldown = pathFound ? 10 : 20;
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

   public BlockPos findNearestLand() {
      return (BlockPos)BlockPos.findClosestMatch(this.blockPosition(), 16, 8, pos -> this.isSafeLandBlock(pos)).orElse(null);
   }

   private boolean isSafeLandBlock(BlockPos pos) {
      BlockState stateBelow = this.level().getBlockState(pos.below());
      BlockState stateAt = this.level().getBlockState(pos);
      BlockState stateAbove = this.level().getBlockState(pos.above());
      boolean isSolidGround = stateBelow.isCollisionShapeFullBlock(this.level(), pos.below());
      if (!isSolidGround) {
         return false;
      } else {
         return stateAt.getFluidState().is(FluidTags.WATER) ? false : !stateAt.blocksMotion() && !stateAbove.blocksMotion();
      }
   }

   @Override
   public void travel(Vec3 pTravelVector) {
      if (this.isEffectiveAi() && this.isInWater() && !this.isAerial()) {
         this.moveRelative(this.getSpeed(), pTravelVector);
         this.move(MoverType.SELF, this.getDeltaMovement());
         this.setDeltaMovement(this.getDeltaMovement().scale(0.95));
         if (this.getTarget() == null) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.005, 0.0));
         }
      } else {
         super.travel(pTravelVector);
      }
   }

   @Override
   public boolean isAttackAbility() {
      return this.getCurrentAbility() != LeivekilthEntity.Ability.NONE
         || this.getCurrentAbility() != LeivekilthEntity.Ability.TURN
         || this.getCurrentAbility() != LeivekilthEntity.Ability.ROAR;
   }

   @Override
   protected void setupAnimationStates() {
      this.idleAnimation();
      this.membraneScaleAnimation();
      this.rightSlamAnimation();
      this.headStabAnimation();
      this.turnAnimation();
      this.bellySlamAnimation();
      this.tailswipeAnimation();
      this.turnSlamAnimation();
      this.breathSpinAnimation();
      this.breathForwardAnimation();
      this.breathAnimation();
      this.enrageAnimation();
      this.aerialAnimation();
      this.airTailswipeAnimation();
      this.airBombardAnimation();
      this.airBreathAnimation();
      this.supercoolDetonationAnimation();
      this.staggerAnimation();
      this.deathAnimation();
      this.roarAnimation();
      this.biteAnimation();
      this.swipeAnimation();
      this.pressureBreathAnimation();
      this.bellyFlopAnimation();
   }

   private void idleAnimation() {
      if (this.isInWater()) {
         if (!this.swimIdle.isStarted()) {
            this.swimIdle.start(this.tickCount);
            this.animationPlayer.playAnimation("swim_idle", 1.0F);
         }
      } else {
         this.swimIdle.stop();
         this.animationPlayer.stopAnimation("swim_idle");
      }
   }

   private void membraneScaleAnimation() {
      if (this.getCurrentAbility() != LeivekilthEntity.Ability.ENRAGE
         && !this.isAerial()
         && this.getCurrentAbility() != LeivekilthEntity.Ability.SUPERCOOL_DETONATION
         && (this.getCurrentAbility() != LeivekilthEntity.Ability.BELLY_FLOP || this.getBellyFlopState() == LeivekilthEntity.BellyFlopState.NONE.ordinal())) {
         if (!this.landMembraneScale.isStarted()) {
            this.landMembraneScale.start(this.tickCount);
         }
      } else {
         this.landMembraneScale.stop();
      }
   }

   private void rightSlamAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.RIGHT_SLAM) {
         if (!this.rightSlamAnimation.isStarted()) {
            this.rightSlamAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("right_slam", 1.0F);
         }
      } else {
         this.rightSlamAnimation.stop();
         this.animationPlayer.stopAnimation("right_slam");
      }
   }

   private void headStabAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.HEAD_STAB) {
         if (!this.headStabAnimation.isStarted()) {
            this.headStabAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("head_stab", 1.0F);
         }
      } else {
         this.headStabAnimation.stop();
         this.animationPlayer.stopAnimation("head_stab");
      }
   }

   private void breathAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.RIGHT_BREATH) {
         if (!this.rightBreathAnimation.isStarted()) {
            this.rightBreathAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("right_breath", 1.0F);
         }
      } else {
         this.rightBreathAnimation.stop();
         this.animationPlayer.stopAnimation("right_breath");
      }

      if (this.getCurrentAbility() == LeivekilthEntity.Ability.LEFT_BREATH) {
         if (!this.leftBreathAnimation.isStarted()) {
            this.leftBreathAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("left_breath", 1.0F);
         }
      } else {
         this.leftBreathAnimation.stop();
         this.animationPlayer.stopAnimation("left_breath");
      }
   }

   private void turnAnimation() {
      if (this.getCurrentAbility() != LeivekilthEntity.Ability.TURN || this.getTurnState() != LeivekilthEntity.TurnState.LEFT.ordinal()) {
         this.turnLeftAnimation.stop();
         this.animationPlayer.stopAnimation("turn_left");
      } else if (!this.turnLeftAnimation.isStarted()) {
         this.turnLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_left", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.TURN || this.getTurnState() != LeivekilthEntity.TurnState.RIGHT.ordinal()) {
         this.turnRightAnimation.stop();
         this.animationPlayer.stopAnimation("turn_right");
      } else if (!this.turnRightAnimation.isStarted()) {
         this.turnRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_right", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.TURN && this.wasTurningLeftLastTick) {
         this.turnLeftEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_left_end");
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.TURN && this.wasTurningRightLastTick) {
         this.turnRightEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_right_end");
      }

      this.wasTurningLeftLastTick = this.getTurnState() == LeivekilthEntity.TurnState.LEFT.ordinal();
      this.wasTurningRightLastTick = this.getTurnState() == LeivekilthEntity.TurnState.RIGHT.ordinal();
   }

   private void bellySlamAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.BELLY_SLAM) {
         if (!this.bellySlamAnimation.isStarted()) {
            this.bellySlamAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("belly_slam", 1.0F);
         }
      } else {
         this.bellySlamAnimation.stop();
         this.animationPlayer.stopAnimation("belly_slam");
      }
   }

   private void tailswipeAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.TAILSWIPE) {
         if (!this.tailswipeAnimation.isStarted()) {
            this.tailswipeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tailswipe", 1.0F);
         }
      } else {
         this.tailswipeAnimation.stop();
         this.animationPlayer.stopAnimation("tailswipe");
      }
   }

   private void turnSlamAnimation() {
      if (this.getCurrentAbility() != LeivekilthEntity.Ability.TURN_SLAM || this.getTurnSlamState() != LeivekilthEntity.TurnState.LEFT.ordinal()) {
         this.turnSlamLeftAnimation.stop();
         this.animationPlayer.stopAnimation("turn_slam_left");
      } else if (!this.turnSlamLeftAnimation.isStarted()) {
         this.turnSlamLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_slam_left", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.TURN_SLAM || this.getTurnSlamState() != LeivekilthEntity.TurnState.RIGHT.ordinal()) {
         this.turnSlamRightAnimation.stop();
         this.animationPlayer.stopAnimation("turn_slam_right");
      } else if (!this.turnSlamRightAnimation.isStarted()) {
         this.turnSlamRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_slam_right", 1.0F);
      }
   }

   private void breathSpinAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.BREATH_SPIN) {
         if (!this.breathSpinAnimation.isStarted()) {
            this.breathSpinAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("breath_spin", 1.0F);
         }
      } else {
         this.breathSpinAnimation.stop();
         this.animationPlayer.stopAnimation("breath_spin");
      }
   }

   private void breathForwardAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.BREATH_FORWARD) {
         if (!this.breathForwardAnimation.isStarted()) {
            this.breathForwardAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("breath_forward", 1.0F);
         }
      } else {
         this.breathForwardAnimation.stop();
         this.animationPlayer.stopAnimation("breath_forward");
      }
   }

   private void enrageAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.ENRAGE) {
         if (!this.enrageAnimation.isStarted()) {
            this.enrageAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("enrage", 1.0F);
         }
      } else {
         this.enrageAnimation.stop();
         this.animationPlayer.stopAnimation("enrage");
      }
   }

   private void aerialAnimation() {
      if (!this.isAerial()
         || this.getCurrentAbility() == LeivekilthEntity.Ability.ENRAGE
         || this.getCurrentAbility() == LeivekilthEntity.Ability.SUPERCOOL_DETONATION
         || this.getCurrentAbility() == LeivekilthEntity.Ability.STAGGER) {
         this.aerialAnimation.stop();
         this.animationPlayer.stopAnimation("aerial");
      } else if (!this.aerialAnimation.isStarted()) {
         this.aerialAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("aerial", 1.0F);
      }
   }

   private void airTailswipeAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.AIR_TAILSWIPE) {
         if (!this.airTailswipeAnimation.isStarted()) {
            this.airTailswipeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("air_tailswipe", 1.0F);
         }
      } else {
         this.airTailswipeAnimation.stop();
         this.animationPlayer.stopAnimation("air_tailswipe");
      }
   }

   private void airBombardAnimation() {
      if (this.getCurrentAbility() != LeivekilthEntity.Ability.AIR_BOMBARD || this.getAirBombardState() != LeivekilthEntity.AirBombardState.TURN_LEFT.ordinal()
         )
       {
         this.airBombardTurnLeftAnimation.stop();
         this.animationPlayer.stopAnimation("air_bombard_turn_left");
      } else if (!this.airBombardTurnLeftAnimation.isStarted()) {
         this.airBombardTurnLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_bombard_turn_left", 0.5F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.AIR_BOMBARD
         || this.getAirBombardState() != LeivekilthEntity.AirBombardState.TURN_RIGHT.ordinal()) {
         this.airBombardTurnRightAnimation.stop();
         this.animationPlayer.stopAnimation("air_bombard_turn_right");
      } else if (!this.airBombardTurnRightAnimation.isStarted()) {
         this.airBombardTurnRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_bombard_turn_right", 0.5F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.AIR_BOMBARD || this.getAirBombardState() != LeivekilthEntity.AirBombardState.START.ordinal()) {
         this.airBombardStartAnimation.stop();
         this.animationPlayer.stopAnimation("air_bombard_start_glide");
      } else if (!this.airBombardStartAnimation.isStarted()) {
         this.airBombardStartAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_bombard_start_glide", 0.5F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.AIR_BOMBARD || this.getAirBombardState() != LeivekilthEntity.AirBombardState.GLIDE.ordinal()) {
         this.airBombardGlideAnimation.stop();
         this.animationPlayer.stopAnimation("air_bombard_glide");
      } else if (!this.airBombardGlideAnimation.isStarted()) {
         this.airBombardGlideAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_bombard_glide", 0.5F);
      }

      if (this.getAirBombardState() != LeivekilthEntity.AirBombardState.TURN_RIGHT.ordinal() && this.wasAirBombardRightLastTick) {
         this.airBombardTurnRightEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_bombard_turn_right_end");
      }

      if (this.getAirBombardState() != LeivekilthEntity.AirBombardState.TURN_LEFT.ordinal() && this.wasAirBombardLeftLastTick) {
         this.airBombardTurnLeftEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_bombard_turn_left_end");
      }

      this.wasAirBombardRightLastTick = this.getAirBombardState() == LeivekilthEntity.AirBombardState.TURN_RIGHT.ordinal();
      this.wasAirBombardLeftLastTick = this.getAirBombardState() == LeivekilthEntity.AirBombardState.TURN_LEFT.ordinal();
   }

   private void airBreathAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.AIR_BREATH) {
         if (!this.airBreathAnimation.isStarted()) {
            this.airBreathAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("air_breath", 1.0F);
         }
      } else {
         this.airBreathAnimation.stop();
         this.animationPlayer.stopAnimation("air_breath");
      }
   }

   private void supercoolDetonationAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.SUPERCOOL_DETONATION) {
         if (!this.supercoolDetonationAnimation.isStarted()) {
            this.supercoolDetonationAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("supercool_detonation", 1.0F);
         }
      } else {
         this.supercoolDetonationAnimation.stop();
         this.animationPlayer.stopAnimation("supercool_detonation");
      }
   }

   private void staggerAnimation() {
      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.STAGGER || this.isAerial()) {
         this.groundStaggerAnimation.stop();
         this.animationPlayer.stopAnimation("ground_stagger");
      } else if (!this.groundStaggerAnimation.isStarted()) {
         this.groundStaggerAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_stagger", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.STAGGER || !this.isAerial()) {
         this.airStaggerAnimation.stop();
         this.animationPlayer.stopAnimation("air_stagger");
      } else if (!this.airStaggerAnimation.isStarted()) {
         this.airStaggerAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_stagger", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.TOPPLE || this.isAerial()) {
         this.groundToppleAnimation.stop();
         this.animationPlayer.stopAnimation("ground_topple");
      } else if (!this.groundToppleAnimation.isStarted()) {
         this.groundToppleAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_topple", 0.8F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.TOPPLE
         || !this.isAerial()
         || this.getAirToppleState() != LeivekilthEntity.AirToppleState.START.ordinal()) {
         this.airToppleStartAnimation.stop();
         this.animationPlayer.stopAnimation("air_topple_start");
      } else if (!this.airToppleStartAnimation.isStarted()) {
         this.airToppleStartAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_topple_start", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.TOPPLE
         || !this.isAerial()
         || this.getAirToppleState() != LeivekilthEntity.AirToppleState.FALL.ordinal()) {
         this.airToppleFallAnimation.stop();
         this.animationPlayer.stopAnimation("air_topple_fall");
      } else if (!this.airToppleFallAnimation.isStarted()) {
         this.airToppleFallAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_topple_fall", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.TOPPLE
         || !this.isAerial()
         || this.getAirToppleState() != LeivekilthEntity.AirToppleState.CRASH.ordinal()) {
         this.airToppleCrashAnimation.stop();
         this.animationPlayer.stopAnimation("air_topple_crash");
      } else if (!this.airToppleCrashAnimation.isStarted()) {
         this.airToppleCrashAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_topple_crash", 0.8F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.STAGGER_RIGHT || this.isAerial()) {
         this.groundWingBreakRightAnimation.stop();
         this.animationPlayer.stopAnimation("ground_wing_break_right");
      } else if (!this.groundWingBreakRightAnimation.isStarted()) {
         this.groundWingBreakRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_wing_break_right", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.STAGGER_RIGHT || !this.isAerial()) {
         this.airWingBreakRightAnimation.stop();
         this.animationPlayer.stopAnimation("air_wing_break_right");
      } else if (!this.airWingBreakRightAnimation.isStarted()) {
         this.airWingBreakRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_wing_break_right", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.STAGGER_LEFT || this.isAerial()) {
         this.groundWingBreakLeftAnimation.stop();
         this.animationPlayer.stopAnimation("ground_wing_break_left");
      } else if (!this.groundWingBreakLeftAnimation.isStarted()) {
         this.groundWingBreakLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_wing_break_left", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.STAGGER_LEFT || !this.isAerial()) {
         this.airWingBreakLeftAnimation.stop();
         this.animationPlayer.stopAnimation("air_wing_break_left");
      } else if (!this.airWingBreakLeftAnimation.isStarted()) {
         this.airWingBreakLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_wing_break_left", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.TAIL_CUT || this.isAerial()) {
         this.groundTailCutAnimation.stop();
         this.animationPlayer.stopAnimation("ground_tail_cut");
      } else if (!this.groundTailCutAnimation.isStarted()) {
         this.groundTailCutAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("ground_tail_cut", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.TAIL_CUT
         || !this.isAerial()
         || this.getAirTailCutState() != LeivekilthEntity.AirTailCutState.START.ordinal()) {
         this.airTailCutStartAnimation.stop();
         this.animationPlayer.stopAnimation("air_tail_cut_start");
      } else if (!this.airTailCutStartAnimation.isStarted()) {
         this.airTailCutStartAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_tail_cut_start", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.TAIL_CUT
         || !this.isAerial()
         || this.getAirTailCutState() != LeivekilthEntity.AirTailCutState.FALL.ordinal()) {
         this.airTailCutFallAnimation.stop();
         this.animationPlayer.stopAnimation("air_tail_cut_fall");
      } else if (!this.airTailCutFallAnimation.isStarted()) {
         this.airTailCutFallAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_tail_cut_fall", 1.0F);
      }

      if (this.getCurrentStaggerState() != LeivekilthEntity.StaggerState.TAIL_CUT
         || !this.isAerial()
         || this.getAirTailCutState() != LeivekilthEntity.AirTailCutState.CRASH.ordinal()) {
         this.airTailCutCrashAnimation.stop();
         this.animationPlayer.stopAnimation("air_tail_cut_crash");
      } else if (!this.airTailCutCrashAnimation.isStarted()) {
         this.airTailCutCrashAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("air_tail_cut_crash", 1.0F);
      }
   }

   private void deathAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.DEATH) {
         if (!this.deathAnimation.isStarted()) {
            this.deathAnimation.start(this.tickCount);
         }
      } else {
         this.deathAnimation.stop();
      }
   }

   private void roarAnimation() {
      if (this.getCurrentAbility() == LeivekilthEntity.Ability.ROAR) {
         if (!this.roarAnimation.isStarted()) {
            this.roarAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("roar", 1.0F);
         }
      } else {
         this.roarAnimation.stop();
         this.animationPlayer.stopAnimation("roar");
      }
   }

   private void biteAnimation() {
      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BITE || this.getBiteState() != LeivekilthEntity.BiteState.FRONT.ordinal()) {
         this.biteAnimation.stop();
         this.animationPlayer.stopAnimation("bite");
      } else if (!this.biteAnimation.isStarted()) {
         this.biteAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("bite", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BITE || this.getBiteState() != LeivekilthEntity.BiteState.RIGHT.ordinal()) {
         this.biteRightAnimation.stop();
         this.animationPlayer.stopAnimation("bite_right");
      } else if (!this.biteRightAnimation.isStarted()) {
         this.biteRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("bite_right", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BITE || this.getBiteState() != LeivekilthEntity.BiteState.LEFT.ordinal()) {
         this.biteLeftAnimation.stop();
         this.animationPlayer.stopAnimation("bite_left");
      } else if (!this.biteLeftAnimation.isStarted()) {
         this.biteLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("bite_left", 1.0F);
      }
   }

   private void swipeAnimation() {
      if (this.getCurrentAbility() != LeivekilthEntity.Ability.SWIPE || this.getSwipeState() != LeivekilthEntity.SwipeState.LEFT.ordinal()) {
         this.swipeLeftAnimation.stop();
         this.animationPlayer.stopAnimation("swipe_left");
      } else if (!this.swipeLeftAnimation.isStarted()) {
         this.swipeLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("swipe_left", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.SWIPE || this.getSwipeState() != LeivekilthEntity.SwipeState.RIGHT.ordinal()) {
         this.swipeRightAnimation.stop();
         this.animationPlayer.stopAnimation("swipe_right");
      } else if (!this.swipeRightAnimation.isStarted()) {
         this.swipeRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("swipe_right", 1.0F);
      }
   }

   private void pressureBreathAnimation() {
      if (this.getCurrentAbility() != LeivekilthEntity.Ability.PRESSURE_BREATH
         || this.getPressureBreathState() != LeivekilthEntity.PressureBreathState.FRONT.ordinal()) {
         this.pressureBreathFrontAnimation.stop();
         this.animationPlayer.stopAnimation("pressure_breath_front");
      } else if (!this.pressureBreathFrontAnimation.isStarted()) {
         this.pressureBreathFrontAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("pressure_breath_front", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.PRESSURE_BREATH
         || this.getPressureBreathState() != LeivekilthEntity.PressureBreathState.RIGHT.ordinal()) {
         this.pressureBreathRightAnimation.stop();
         this.animationPlayer.stopAnimation("pressure_breath_right");
      } else if (!this.pressureBreathRightAnimation.isStarted()) {
         this.pressureBreathRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("pressure_breath_right", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.PRESSURE_BREATH
         || this.getPressureBreathState() != LeivekilthEntity.PressureBreathState.LEFT.ordinal()) {
         this.pressureBreathLeftAnimation.stop();
         this.animationPlayer.stopAnimation("pressure_breath_left");
      } else if (!this.pressureBreathLeftAnimation.isStarted()) {
         this.pressureBreathLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("pressure_breath_left", 1.0F);
      }
   }

   private void bellyFlopAnimation() {
      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BELLY_FLOP || this.getBellyFlopState() != LeivekilthEntity.BellyFlopState.START.ordinal()) {
         this.bellyFlopStartAnimation.stop();
         this.animationPlayer.stopAnimation("belly_flop_start");
      } else if (!this.bellyFlopStartAnimation.isStarted()) {
         this.bellyFlopStartAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("belly_flop_start", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BELLY_FLOP || this.getBellyFlopState() != LeivekilthEntity.BellyFlopState.TURN.ordinal()) {
         this.bellyFlopTurnAnimation.stop();
         this.animationPlayer.stopAnimation("belly_flop_turn");
      } else if (!this.bellyFlopTurnAnimation.isStarted()) {
         this.bellyFlopTurnAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("belly_flop_turn", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BELLY_FLOP || this.getBellyFlopState() != LeivekilthEntity.BellyFlopState.SECOND.ordinal()) {
         this.bellyFlopSecondAnimation.stop();
         this.animationPlayer.stopAnimation("belly_flop_second");
      } else if (!this.bellyFlopSecondAnimation.isStarted()) {
         this.bellyFlopSecondAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("belly_flop_second", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BELLY_FLOP || this.getBellyFlopState() != LeivekilthEntity.BellyFlopState.END.ordinal()) {
         this.bellyFlopEndAnimation.stop();
         this.animationPlayer.stopAnimation("belly_flop_end");
      } else if (!this.bellyFlopEndAnimation.isStarted()) {
         this.bellyFlopEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("belly_flop_end", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BELLY_FLOP || this.getBellyFlopState() != LeivekilthEntity.BellyFlopState.MEGA_TURN.ordinal()) {
         this.bellyFlopMegaTurnAnimation.stop();
         this.animationPlayer.stopAnimation("belly_flop_mega_turn");
      } else if (!this.bellyFlopMegaTurnAnimation.isStarted()) {
         this.bellyFlopMegaTurnAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("belly_flop_mega_turn", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BELLY_FLOP || this.getBellyFlopState() != LeivekilthEntity.BellyFlopState.MEGA_LEAP.ordinal()) {
         this.bellyFlopMegaLeapAnimation.stop();
         this.animationPlayer.stopAnimation("belly_flop_mega_leap");
      } else if (!this.bellyFlopMegaLeapAnimation.isStarted()) {
         this.bellyFlopMegaLeapAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("belly_flop_mega_leap", 1.0F);
      }

      if (this.getCurrentAbility() != LeivekilthEntity.Ability.BELLY_FLOP || this.getBellyFlopState() != LeivekilthEntity.BellyFlopState.MEGA_CRASH.ordinal()) {
         this.bellyFlopMegaCrashAnimation.stop();
         this.animationPlayer.stopAnimation("belly_flop_mega_crash");
      } else if (!this.bellyFlopMegaCrashAnimation.isStarted()) {
         this.bellyFlopMegaCrashAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("belly_flop_mega_crash", 1.0F);
      }
   }

   public LeivekilthEntity.Ability getNoneAbility() {
      return LeivekilthEntity.Ability.NONE;
   }

   public LeivekilthEntity.StaggerState getNoneStagger() {
      return LeivekilthEntity.StaggerState.NONE;
   }

   @Override
   public void setStaggerForFlash() {
   }

   @Override
   public void setToppleForFlashIfAerial() {
   }

   @Override
   public boolean isFlashable() {
      return false;
   }

   @Override
   protected void registerServerAnimations() {
      this.animationPlayer.registerAnimation("right_slam", LeivekilthServerAnimations.right_slam);
      this.animationPlayer.registerAnimation("head_stab", LeivekilthServerAnimations.head_stab);
      this.animationPlayer.registerAnimation("turn_left", LeivekilthServerAnimations.turn_left);
      this.animationPlayer.registerAnimation("turn_right", LeivekilthServerAnimations.turn_right);
      this.animationPlayer.registerAnimation("belly_slam", LeivekilthServerAnimations.belly_slam);
      this.animationPlayer.registerAnimation("tailswipe", LeivekilthServerAnimations.tailswipe);
      this.animationPlayer.registerAnimation("turn_slam_left", LeivekilthServerAnimations.turn_slam_left);
      this.animationPlayer.registerAnimation("turn_slam_right", LeivekilthServerAnimations.turn_slam_right);
      this.animationPlayer.registerAnimation("breath_spin", LeivekilthServerAnimations.breath_spin);
      this.animationPlayer.registerAnimation("breath_forward", LeivekilthServerAnimations.breath_forward);
      this.animationPlayer.registerAnimation("enrage", LeivekilthServerAnimations.enrage);
      this.animationPlayer.registerAnimation("aerial", LeivekilthServerAnimations.aerial);
      this.animationPlayer.registerAnimation("air_tailswipe", LeivekilthServerAnimations.air_tailswipe);
      this.animationPlayer.registerAnimation("air_bombard_turn_right", LeivekilthServerAnimations.air_bombard_turn_right);
      this.animationPlayer.registerAnimation("air_bombard_turn_left", LeivekilthServerAnimations.air_bombard_turn_left);
      this.animationPlayer.registerAnimation("air_bombard_turn_right_end", LeivekilthServerAnimations.air_bombard_turn_right_end);
      this.animationPlayer.registerAnimation("air_bombard_turn_left_end", LeivekilthServerAnimations.air_bombard_turn_left_end);
      this.animationPlayer.registerAnimation("air_bombard_start_glide", LeivekilthServerAnimations.air_bombard_start_glide);
      this.animationPlayer.registerAnimation("air_bombard_glide", LeivekilthServerAnimations.air_bombard_glide);
      this.animationPlayer.registerAnimation("air_bombard_stop", LeivekilthServerAnimations.air_bombard_stop);
      this.animationPlayer.registerAnimation("air_breath", LeivekilthServerAnimations.air_breath);
      this.animationPlayer.registerAnimation("supercool_detonation", LeivekilthServerAnimations.supercool_detonation);
      this.animationPlayer.registerAnimation("ground_stagger", LeivekilthServerAnimations.ground_stagger);
      this.animationPlayer.registerAnimation("ground_topple", LeivekilthServerAnimations.ground_topple);
      this.animationPlayer.registerAnimation("ground_tail_cut", LeivekilthServerAnimations.ground_tail_cut);
      this.animationPlayer.registerAnimation("ground_wing_break_right", LeivekilthServerAnimations.ground_wing_break_right);
      this.animationPlayer.registerAnimation("ground_wing_break_left", LeivekilthServerAnimations.ground_wing_break_left);
      this.animationPlayer.registerAnimation("air_stagger", LeivekilthServerAnimations.air_stagger);
      this.animationPlayer.registerAnimation("air_wing_break_right", LeivekilthServerAnimations.air_wing_break_right);
      this.animationPlayer.registerAnimation("air_wing_break_left", LeivekilthServerAnimations.air_wing_break_left);
      this.animationPlayer.registerAnimation("air_tail_cut_start", LeivekilthServerAnimations.air_tail_cut_start);
      this.animationPlayer.registerAnimation("air_tail_cut_fall", LeivekilthServerAnimations.air_tail_cut_fall);
      this.animationPlayer.registerAnimation("air_tail_cut_crash", LeivekilthServerAnimations.air_tail_cut_crash);
      this.animationPlayer.registerAnimation("air_topple_start", LeivekilthServerAnimations.air_topple_start);
      this.animationPlayer.registerAnimation("air_topple_fall", LeivekilthServerAnimations.air_topple_fall);
      this.animationPlayer.registerAnimation("air_topple_crash", LeivekilthServerAnimations.air_topple_crash);
      this.animationPlayer.registerAnimation("swim_idle", LeivekilthServerAnimations.swim_idle);
      this.animationPlayer.registerAnimation("right_breath", LeivekilthServerAnimations.right_breath);
      this.animationPlayer.registerAnimation("left_breath", LeivekilthServerAnimations.left_breath);
      this.animationPlayer.registerAnimation("roar", LeivekilthServerAnimations.roar);
      this.animationPlayer.registerAnimation("bite", LeivekilthServerAnimations.bite);
      this.animationPlayer.registerAnimation("turn_left_end", LeivekilthServerAnimations.turn_left_end);
      this.animationPlayer.registerAnimation("turn_right_end", LeivekilthServerAnimations.turn_right_end);
      this.animationPlayer.registerAnimation("swipe_left", LeivekilthServerAnimations.left_swipe);
      this.animationPlayer.registerAnimation("swipe_right", LeivekilthServerAnimations.right_swipe);
      this.animationPlayer.registerAnimation("bite_right", LeivekilthServerAnimations.bite_left);
      this.animationPlayer.registerAnimation("bite_left", LeivekilthServerAnimations.bite_right);
      this.animationPlayer.registerAnimation("pressure_breath_front", LeivekilthServerAnimations.pressure_breath_front);
      this.animationPlayer.registerAnimation("pressure_breath_right", LeivekilthServerAnimations.pressure_breath_right);
      this.animationPlayer.registerAnimation("pressure_breath_left", LeivekilthServerAnimations.pressure_breath_left);
      this.animationPlayer.registerAnimation("belly_flop_start", LeivekilthServerAnimations.belly_flop_start);
      this.animationPlayer.registerAnimation("belly_flop_turn", LeivekilthServerAnimations.belly_flop_turn);
      this.animationPlayer.registerAnimation("belly_flop_second", LeivekilthServerAnimations.belly_flop_second);
      this.animationPlayer.registerAnimation("belly_flop_end", LeivekilthServerAnimations.belly_flop_end);
      this.animationPlayer.registerAnimation("belly_flop_mega_turn", LeivekilthServerAnimations.belly_flop_mega_turn);
      this.animationPlayer.registerAnimation("belly_flop_mega_leap", LeivekilthServerAnimations.belly_flop_mega_leap);
      this.animationPlayer.registerAnimation("belly_flop_mega_crash", LeivekilthServerAnimations.belly_flop_mega_crash);
   }

   @Override
   public boolean isAerial() {
      return (Boolean)this.entityData.get(AERIAL);
   }

   @Override
   public boolean isFlying() {
      return false;
   }

   @Override
   public boolean isHovering() {
      return false;
   }

   @Nullable
   public AgeableMob getBreedOffspring(ServerLevel serverLevel, AgeableMob ageableMob) {
      return null;
   }

   protected void updateWalkAnimation(float pPartialTick) {
      float f;
      if (this.getPose() != Pose.STANDING || this.isAerial() || this.isAttacking() && this.getCurrentAbility() != LeivekilthEntity.Ability.HEAD_STAB) {
         f = 0.0F;
      } else {
         f = Math.min(pPartialTick * 6.0F, 1.0F);
      }

      this.walkAnimation.update(f * this.walkAnimSpeedScale(), 0.2F);
   }

   public int getTurnState() {
      return (Integer)this.entityData.get(TURN_STATE);
   }

   public void setTurnState(int state) {
      this.entityData.set(TURN_STATE, state);
   }

   public int getTurnSlamState() {
      return (Integer)this.entityData.get(TURN_SLAM_STATE);
   }

   public void setTurnSlamState(int state) {
      this.entityData.set(TURN_SLAM_STATE, state);
   }

   public int getAirBombardState() {
      return (Integer)this.entityData.get(AIR_BOMBARD_STATE);
   }

   public void setAirBombardState(int state) {
      this.entityData.set(AIR_BOMBARD_STATE, state);
   }

   public int getAirTailCutState() {
      return (Integer)this.entityData.get(AIR_TAIL_CUT_STATE);
   }

   public void setAirTailCutState(int state) {
      this.entityData.set(AIR_TAIL_CUT_STATE, state);
   }

   public int getAirToppleState() {
      return (Integer)this.entityData.get(AIR_TOPPLE_STATE);
   }

   public void setAirToppleState(int state) {
      this.entityData.set(AIR_TOPPLE_STATE, state);
   }

   public int getSwipeState() {
      return (Integer)this.entityData.get(SWIPE_STATE);
   }

   public void setSwipeState(int state) {
      this.entityData.set(SWIPE_STATE, state);
   }

   public int getBiteState() {
      return (Integer)this.entityData.get(BITE_STATE);
   }

   public void setBiteState(int state) {
      this.entityData.set(BITE_STATE, state);
   }

   public int getPressureBreathState() {
      return (Integer)this.entityData.get(PRESSURE_BREATH_STATE);
   }

   public void setPressureBreathState(int state) {
      this.entityData.set(PRESSURE_BREATH_STATE, state);
   }

   public int getBellyFlopState() {
      return (Integer)this.entityData.get(BELLY_FLOP_STATE);
   }

   public void setBellyFlopState(int state) {
      this.entityData.set(BELLY_FLOP_STATE, state);
   }

   public boolean isTailPart(LeivekilthPartEntity part) {
      return part == this.tail1
         || part == this.tail2
         || part == this.tail3
         || part == this.tail4
         || part == this.tail5
         || part == this.tail6
         || part == this.tail7;
   }

   public void activateTailParts() {
      for (LeivekilthPartEntity part : this.parts) {
         if (this.isTailPart(part)) {
            this.addActiveDamagePart(part);
         }
      }
   }

   public boolean isIceBreath() {
      return this.iceBreath;
   }

   public void toggleIceBreath(boolean iceBreath) {
      this.iceBreath = iceBreath;
   }

   public boolean isPressureBreath() {
      return this.pressureBreath;
   }

   public void togglePressureBreath(boolean pressureBreath) {
      if (pressureBreath && !this.pressureBreath) {
         this.pressureBreathTick = 0;
      }

      this.pressureBreath = pressureBreath;
   }

   @Override
   public void enableFly() {
      this.entityData.set(AERIAL, true);
      this.navigation = new BigMobFlyingPathNavigation(this, this.level());
      this.setNoGravity(true);
   }

   @Override
   public void disableFly() {
      this.entityData.set(AERIAL, false);
      this.navigation = new BigMobPathNavigate(this, this.level());
      ((BigMobPathNavigate)this.navigation).setCanFloat(true);
      this.setNoGravity(false);
   }

   protected void changeNavigation(Level pLevel, boolean flying) {
      if (flying) {
         this.navigation = new FlyingPathNavigation(this, this.level());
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

   public boolean isTailCut() {
      return (Boolean)this.entityData.get(TAIL_CUT);
   }

   public void setTailCut(boolean cut) {
      this.entityData.set(TAIL_CUT, cut);
      this.tail7.discard();
      this.tail6.discard();
      this.tail5.discard();
   }

   public boolean isRightUpperIceBroken() {
      return (Boolean)this.entityData.get(RIGHT_UPPER_ICE_BROKEN);
   }

   public void setRightUpperIceBroken(boolean broken) {
      if (!broken) {
         this.resetPartHealth("right_upper_ice");
      }

      this.entityData.set(RIGHT_UPPER_ICE_BROKEN, broken);
   }

   public boolean isRightLowerIceBroken() {
      return (Boolean)this.entityData.get(RIGHT_LOWER_ICE_BROKEN);
   }

   public void setRightLowerIceBroken(boolean broken) {
      if (!broken) {
         this.resetPartHealth("right_lower_ice");
      }

      this.entityData.set(RIGHT_LOWER_ICE_BROKEN, broken);
   }

   public boolean isLeftUpperIceBroken() {
      return (Boolean)this.entityData.get(LEFT_UPPER_ICE_BROKEN);
   }

   public void setLeftUpperIceBroken(boolean broken) {
      if (!broken) {
         this.resetPartHealth("left_upper_ice");
      }

      this.entityData.set(LEFT_UPPER_ICE_BROKEN, broken);
   }

   public boolean isLeftLowerIceBroken() {
      return (Boolean)this.entityData.get(LEFT_LOWER_ICE_BROKEN);
   }

   public void setLeftLowerIceBroken(boolean broken) {
      if (!broken) {
         this.resetPartHealth("left_lower_ice");
      }

      this.entityData.set(LEFT_LOWER_ICE_BROKEN, broken);
   }

   public boolean isHeadIceBroken() {
      return (Boolean)this.entityData.get(HEAD_ICE_BROKEN);
   }

   public void setHeadIceBroken(boolean broken) {
      if (!broken) {
         this.resetPartHealth("head_break");
      }

      this.entityData.set(HEAD_ICE_BROKEN, broken);
   }

   public boolean isRightWingPart(LeivekilthPartEntity part) {
      return part == this.right_arm_tip || part == this.right_forearm;
   }

   public boolean isLeftWingPart(LeivekilthPartEntity part) {
      return part == this.left_arm_tip || part == this.left_forearm;
   }

   protected void tickDeath() {
      this.deathTime++;
      this.setCurrentAbility(LeivekilthEntity.Ability.DEATH);
      if (this.deathTime >= 100 && !this.level().isClientSide() && !this.isRemoved()) {
         this.level().broadcastEntityEvent(this, (byte)60);
         this.remove(RemovalReason.KILLED);
      }
   }

   @Override
   public boolean canBreatheUnderwater() {
      return true;
   }

   public LeivekilthPartEntity getHeadPart() {
      return this.head;
   }

   public static enum Ability implements IMonsterAbilities<LeivekilthEntity.Ability> {
      NONE,
      RIGHT_SLAM,
      HEAD_STAB,
      TURN,
      BELLY_SLAM,
      TAILSWIPE,
      TURN_SLAM,
      BREATH_SPIN,
      BREATH_FORWARD,
      ENRAGE,
      AIR_TAILSWIPE,
      AIR_BOMBARD,
      AIR_BREATH,
      SUPERCOOL_DETONATION,
      STAGGER,
      DEATH,
      RIGHT_BREATH,
      LEFT_BREATH,
      ROAR,
      BITE,
      SWIPE,
      PRESSURE_BREATH,
      BELLY_FLOP;

      @Override
      public int getOrdinal() {
         return this.ordinal();
      }

      public LeivekilthEntity.Ability getNone() {
         return NONE;
      }
   }

   public static enum AirBombardState {
      NONE,
      TURN_LEFT,
      TURN_RIGHT,
      START,
      GLIDE,
      STOP;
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

   public static enum BellyFlopState {
      NONE,
      START,
      TURN,
      SECOND,
      END,
      MEGA_TURN,
      MEGA_LEAP,
      MEGA_CRASH;
   }

   public static enum BiteState {
      NONE,
      FRONT,
      LEFT,
      RIGHT;
   }

   public static enum PressureBreathState {
      NONE,
      FRONT,
      LEFT,
      RIGHT;
   }

   public static enum StaggerState implements IMonsterStaggers<LeivekilthEntity.StaggerState> {
      NONE,
      STAGGER,
      TOPPLE,
      STAGGER_LEFT,
      STAGGER_RIGHT,
      TAIL_CUT;
   }

   public static enum SwipeState {
      NONE,
      LEFT,
      RIGHT;
   }

   public static enum TurnSlamState {
      NONE,
      LEFT,
      RIGHT;
   }

   public static enum TurnState {
      NONE,
      LEFT,
      RIGHT;
   }
}
