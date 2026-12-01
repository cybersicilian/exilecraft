package net.saksolm.monsterexpansion.entity.custom;

import com.google.common.collect.ImmutableMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.config.ModConfig;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorStatus;
import net.saksolm.monsterexpansion.entity.ai.behavior.custom.IgnathosGroundBehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosBiteGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosBodyFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosChargeGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosDashGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosEnrageGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosFrontFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosFuelGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosIgniteGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosLeftFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosLeftStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosLeftSwipeGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosLegSwipesGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosLookAtGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosMegaSpitGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosMultiSpitGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosPeckGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosRepositionGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosRightFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosRightStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosRightSwipeGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosRoarGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosSpitGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosStompGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosTailCutGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosTailSwipeGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosToppleGoal;
import net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosTurnGoal;
import net.saksolm.monsterexpansion.entity.animations.IgnathosAnimationState;
import net.saksolm.monsterexpansion.entity.animations.IgnathosServerAnimations;
import net.saksolm.monsterexpansion.entity.custom.projectile.BigFlameGlobEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.FlameGlobEntity;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class IgnathosEntity extends AbstractLargeMonster<IgnathosEntity.Ability, IgnathosEntity.StaggerState> {
   private static final Map<String, String> IGNATHOS_HIERARCHY = ImmutableMap.builder()
      .put("torso", "root")
      .put("stomach", "torso")
      .put("chest", "stomach")
      .put("lower_neck", "chest")
      .put("upper_neck", "lower_neck")
      .put("head", "upper_neck")
      .put("feather4", "head")
      .put("feather5", "head")
      .put("feather12", "head")
      .put("feather6", "head")
      .put("jaw", "head")
      .put("feather2", "head")
      .put("feather3", "head")
      .put("feather7", "head")
      .put("feather8", "head")
      .put("feather13", "upper_neck")
      .put("feather9", "upper_neck")
      .put("feather14", "lower_neck")
      .put("feather10", "lower_neck")
      .put("right_arm", "chest")
      .put("right_forearm", "right_arm")
      .put("right_finger_1", "right_forearm")
      .put("right_finger_3", "right_forearm")
      .put("right_finger_2", "right_forearm")
      .put("left_arm", "chest")
      .put("left_forearm", "left_arm")
      .put("left_finger_1", "left_forearm")
      .put("left_finger_3", "left_forearm")
      .put("left_finger_2", "left_forearm")
      .put("block", "left_forearm")
      .put("hip", "torso")
      .put("tail1", "hip")
      .put("tail2", "tail1")
      .put("tail3", "tail2")
      .put("tail4", "tail3")
      .put("tail5", "tail4")
      .put("tail6", "tail5")
      .put("right_leg", "hip")
      .put("right_knee", "right_leg")
      .put("right_ankle", "right_knee")
      .put("right_foot", "right_ankle")
      .put("right_toe_2", "right_foot")
      .put("right_toe_3", "right_foot")
      .put("right_toe_1", "right_foot")
      .put("feather15", "hip")
      .put("feather11", "hip")
      .put("left_leg", "hip")
      .put("left_knee", "left_leg")
      .put("left_ankle", "left_knee")
      .put("left_foot", "left_ankle")
      .put("left_toe_2", "left_foot")
      .put("left_toe_3", "left_foot")
      .put("left_toe_1", "left_foot")
      .put("feather16", "torso")
      .put("feather17", "torso")
      .build();
   private static final Map<String, Vec3> IGNATHOS_DEFAULT_OFFSETS = ImmutableMap.builder()
      .put("root", new Vec3(0.0, 1.05, -0.9))
      .put("torso", new Vec3(0.0, 0.9375, 0.0))
      .put("stomach", new Vec3(0.0, 0.2625, 0.6375))
      .put("chest", new Vec3(0.0, -0.075, -1.125))
      .put("lower_neck", new Vec3(0.0, 0.326715, -0.446895))
      .put("upper_neck", new Vec3(0.0, 0.6169125, -0.4154175))
      .put("head", new Vec3(0.0, 0.646305, -0.590385))
      .put("feather4", new Vec3(0.15, 0.3, -0.45))
      .put("feather5", new Vec3(0.15, 0.3, -0.225))
      .put("feather12", new Vec3(0.3228075, 0.1383975, -0.0999525))
      .put("feather6", new Vec3(0.15, 0.3, 0.075))
      .put("jaw", new Vec3(-0.225, -0.3375, -0.225))
      .put("feather2", new Vec3(-0.15, 0.3, -0.45))
      .put("feather3", new Vec3(-0.15, 0.3, -0.225))
      .put("feather7", new Vec3(-0.3228075, 0.1383975, -0.0999525))
      .put("feather8", new Vec3(-0.15, 0.3, 0.075))
      .put("feather13", new Vec3(0.2478075, 0.32349, -0.2032125))
      .put("feather9", new Vec3(-0.2478075, 0.32349, -0.2032125))
      .put("feather14", new Vec3(0.2478075, 0.610635, -0.03018))
      .put("feather10", new Vec3(-0.2478075, 0.610635, -0.03018))
      .put("right_arm", new Vec3(-0.4875, -0.1875, -0.3375))
      .put("right_forearm", new Vec3(-0.0375, -0.9, -0.15))
      .put("right_finger_1", new Vec3(-0.09375, -0.88125, 0.3))
      .put("right_finger_3", new Vec3(-0.09375, -0.88125, 0.15))
      .put("right_finger_2", new Vec3(-0.09375, -0.88125, -0.15))
      .put("left_arm", new Vec3(0.4875, -0.1875, -0.3375))
      .put("left_forearm", new Vec3(0.0375, -0.9, -0.15))
      .put("left_finger_1", new Vec3(0.09375, -0.88125, 0.3))
      .put("left_finger_3", new Vec3(0.09375, -0.88125, 0.15))
      .put("left_finger_2", new Vec3(0.09375, -0.88125, -0.15))
      .put("block", new Vec3(0.0, -0.75, 0.0))
      .put("hip", new Vec3(0.0, 0.2625, 0.6375))
      .put("tail1", new Vec3(0.0, 0.4021425, 0.7947675))
      .put("tail2", new Vec3(0.0, 0.075, 0.675))
      .put("tail3", new Vec3(0.0, 0.0, 1.125))
      .put("tail4", new Vec3(0.0, 0.0, 1.275))
      .put("tail5", new Vec3(0.0, 0.0, 1.35))
      .put("tail6", new Vec3(0.0, 0.075, 1.35))
      .put("right_leg", new Vec3(-0.54375, -0.5728575, 0.6072675))
      .put("right_knee", new Vec3(-0.01875, -0.975, -0.0924))
      .put("right_ankle", new Vec3(0.0, -1.170105, -0.0408375))
      .put("right_foot", new Vec3(0.0375, -0.643365, -0.0153075))
      .put("right_toe_2", new Vec3(0.15, -0.375, 0.075))
      .put("right_toe_3", new Vec3(-0.075, -0.375, 0.075))
      .put("right_toe_1", new Vec3(-0.15, -0.375, 0.075))
      .put("feather15", new Vec3(0.4728075, 0.26673, -0.0918375))
      .put("feather11", new Vec3(-0.4728075, 0.26673, -0.0918375))
      .put("left_leg", new Vec3(0.54375, -0.5728575, 0.6072675))
      .put("left_knee", new Vec3(0.01875, -0.975, -0.0924))
      .put("left_ankle", new Vec3(0.0, -1.170105, -0.0408375))
      .put("left_foot", new Vec3(-0.0375, -0.643365, -0.0153075))
      .put("left_toe_2", new Vec3(-0.15, -0.375, 0.075))
      .put("left_toe_3", new Vec3(0.075, -0.375, 0.075))
      .put("left_toe_1", new Vec3(0.15, -0.375, 0.075))
      .put("feather16", new Vec3(0.3978075, 0.42363, -0.376005))
      .put("feather17", new Vec3(-0.3978075, 0.42363, -0.376005))
      .build();
   private static final Map<String, Vec3> IGNATHOS_DEFAULT_ROTATIONS = ImmutableMap.builder()
      .put("torso", new Vec3(0.2618F, 0.0, 0.0))
      .put("stomach", new Vec3(0.0, 0.0, 0.0))
      .put("chest", new Vec3(0.1745F, 0.0, 0.0))
      .put("lower_neck", new Vec3(0.0873F, 0.0, 0.0))
      .put("upper_neck", new Vec3(-1.0908F, 0.0, 0.0))
      .put("head", new Vec3(0.5672F, 0.0, 0.0))
      .put("feather4", new Vec3(-0.546F, 0.1623F, 0.2599F))
      .put("feather5", new Vec3(-0.7078F, 0.2195F, 0.3271F))
      .put("feather12", new Vec3(-0.8454F, -0.1671F, 1.2101F))
      .put("feather6", new Vec3(-0.9646F, 0.4561F, 0.4587F))
      .put("jaw", new Vec3(0.0, 0.0, 0.0))
      .put("feather2", new Vec3(-0.546F, -0.1623F, -0.2599F))
      .put("feather3", new Vec3(-0.7078F, -0.2195F, -0.3271F))
      .put("feather7", new Vec3(-0.8454F, 0.1671F, -1.2101F))
      .put("feather8", new Vec3(-0.9646F, -0.4561F, -0.4587F))
      .put("feather13", new Vec3(-1.1715F, -0.3633F, 1.4532F))
      .put("feather9", new Vec3(-1.1715F, 0.3633F, -1.4532F))
      .put("feather14", new Vec3(-1.0272F, 0.8689F, 1.7101F))
      .put("feather10", new Vec3(-1.0272F, -0.8689F, -1.7101F))
      .put("right_arm", new Vec3(-0.3611F, 0.4F, -0.2727F))
      .put("right_forearm", new Vec3(-1.0257F, 0.2909F, -0.4418F))
      .put("right_finger_1", new Vec3(0.6199F, 0.1824F, 0.5521F))
      .put("right_finger_3", new Vec3(0.2182F, 0.0, 0.7418F))
      .put("right_finger_2", new Vec3(-0.1549F, 0.5328F, 0.9229F))
      .put("left_arm", new Vec3(-0.3611F, -0.4F, 0.2727F))
      .put("left_forearm", new Vec3(-1.0257F, -0.2909F, 0.4418F))
      .put("left_finger_1", new Vec3(0.6199F, -0.1824F, -0.5521F))
      .put("left_finger_3", new Vec3(0.2182F, 0.0, -0.7418F))
      .put("left_finger_2", new Vec3(-0.1549F, -0.5328F, -0.9229F))
      .put("block", new Vec3(0.0, 0.0, 0.0))
      .put("hip", new Vec3(-0.3927F, 0.0, 0.0))
      .put("tail1", new Vec3(0.1309F, 0.0, 0.0))
      .put("tail2", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail3", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail4", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail5", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail6", new Vec3(-0.0873F, 0.0, 0.0))
      .put("right_leg", new Vec3(-0.3922F, -0.0865F, -0.0114F))
      .put("right_knee", new Vec3(1.4835F, 0.0, 0.0))
      .put("right_ankle", new Vec3(-1.2222F, -0.0368F, 0.0235F))
      .put("right_foot", new Vec3(0.0, 0.0, 0.0))
      .put("right_toe_2", new Vec3(-1.2969F, 0.2947F, 0.0814F))
      .put("right_toe_3", new Vec3(-1.309F, 0.0, 0.0))
      .put("right_toe_1", new Vec3(-1.2969F, -0.2947F, -0.0814F))
      .put("feather15", new Vec3(-1.2303F, -0.0146F, 1.2725F))
      .put("feather11", new Vec3(-1.2303F, 0.0146F, -1.2725F))
      .put("left_leg", new Vec3(-0.3922F, 0.0865F, 0.0114F))
      .put("left_knee", new Vec3(1.4835F, 0.0, 0.0))
      .put("left_ankle", new Vec3(-1.2222F, 0.0368F, -0.0235F))
      .put("left_foot", new Vec3(0.0, 0.0, 0.0))
      .put("left_toe_2", new Vec3(-1.2969F, -0.2947F, -0.0814F))
      .put("left_toe_3", new Vec3(-1.309F, 0.0, 0.0))
      .put("left_toe_1", new Vec3(-1.2969F, 0.2947F, 0.0814F))
      .put("feather16", new Vec3(-1.2303F, -0.0146F, 1.2725F))
      .put("feather17", new Vec3(-1.2303F, 0.0146F, -1.2725F))
      .build();
   public static final double BASE_MAX_HEALTH = 500.0;
   public static final double BASE_ATTACK_DAMAGE = 6.0;
   public static final double TEMPERED_MAX_HEALTH = 550.0;
   public static final double TEMPERED_ATTACK_DAMAGE = 13.0;
   public final IgnathosPartEntity head;
   public IgnathosPartEntity right_claw;
   public IgnathosPartEntity right_forearm;
   public IgnathosPartEntity left_claw;
   public IgnathosPartEntity left_forearm;
   public final IgnathosPartEntity tail1;
   public final IgnathosPartEntity tail2;
   public final IgnathosPartEntity tail3;
   public final IgnathosPartEntity tail4;
   public final IgnathosPartEntity tail5;
   public final IgnathosPartEntity tail6;
   private final IgnathosPartEntity[] parts;
   private int pathUpdateCooldown = 0;
   private static final double PATH_RECOMPUTE_DISTANCE_SQ = 9.0;
   private float runGradient = 0.0F;
   private static final EntityDataAccessor<Optional<BlockState>> HELD_BLOCK = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_STATE);
   private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Integer> TURN_STATE = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> DASH_STATE = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> FUEL_STATE = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> CHARGE_STATE = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> REPOSITION_STATE = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> MULTI_SPIT_STATE = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> PECK_STATE = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.INT);
   private boolean wantsToIgnite = false;
   private int navPivotTurnDelay = 0;
   private IgnathosGroundBehaviorTree groundBehaviorTree;
   private static final EntityDataAccessor<Boolean> HAS_FUEL = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> TAIL_CUT = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> RIGHT_CLAW_BREAK = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> LEFT_CLAW_BREAK = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.BOOLEAN);
   public final AnimationState pivotRightAnimation = new AnimationState();
   public final AnimationState pivotLeftAnimation = new AnimationState();
   public final AnimationState rightSwipeAnimation = new AnimationState();
   public final AnimationState turnRightAnimation = new AnimationState();
   public final AnimationState turnLeftAnimation = new AnimationState();
   public final AnimationState turnLeftEndAnimation = new AnimationState();
   public final AnimationState turnRightEndAnimation = new AnimationState();
   public final AnimationState dashLeftAnimation = new AnimationState();
   public final AnimationState dashRightAnimation = new AnimationState();
   public final AnimationState dashRightEndAnimation = new AnimationState();
   public final AnimationState dashLeftEndAnimation = new AnimationState();
   public final AnimationState stompAnimation = new AnimationState();
   public final AnimationState leftSwipeAnimation = new AnimationState();
   public final AnimationState legSwipesAnimation = new AnimationState();
   public final AnimationState biteAnimation = new AnimationState();
   public final AnimationState tailSwipeAnimation = new AnimationState();
   public final AnimationState fuelLookAnimation = new AnimationState();
   public final AnimationState fuelEatAnimation = new AnimationState();
   public final AnimationState fuelHeight1Animation = new AnimationState();
   public final AnimationState fuelHeight2Animation = new AnimationState();
   public final AnimationState fuelHeight0Animation = new AnimationState();
   public final AnimationState roarAnimation = new AnimationState();
   public final AnimationState igniteAnimation = new AnimationState();
   public final AnimationState spitAnimation = new AnimationState();
   public final AnimationState chargeAnimation = new AnimationState();
   public final AnimationState chargeStartAnimation = new AnimationState();
   public final AnimationState chargeSlideAnimation = new AnimationState();
   public final AnimationState idleAnimation = new AnimationState();
   public final AnimationState repositionRightAnimation = new AnimationState();
   public final AnimationState repositionLeftAnimation = new AnimationState();
   public final AnimationState repositionFrontAnimation = new AnimationState();
   public final AnimationState repositionRightEndAnimation = new AnimationState();
   public final AnimationState repositionLeftEndAnimation = new AnimationState();
   public final AnimationState multiSpitStartAnimation = new AnimationState();
   public final AnimationState multiSpitEndAnimation = new AnimationState();
   public final AnimationState multiSpitRightAnimation = new AnimationState();
   public final AnimationState multiSpitRight2Animation = new AnimationState();
   public final AnimationState multiSpitLeft2Animation = new AnimationState();
   public final AnimationState multiSpitLeftAnimation = new AnimationState();
   public final AnimationState multiSpitFrontAnimation = new AnimationState();
   public final AnimationState multiSpitFront2Animation = new AnimationState();
   public final AnimationState multiSpitMegaFrontAnimation = new AnimationState();
   public final AnimationState multiSpitMegaLeftAnimation = new AnimationState();
   public final AnimationState multiSpitMegaRightAnimation = new AnimationState();
   public final AnimationState megaSpitAnimation = new AnimationState();
   public final AnimationState enrageAnimation = new AnimationState();
   public final AnimationState peckStillAnimation = new AnimationState();
   public final AnimationState peckLeapAnimation = new AnimationState();
   public final AnimationState peckBigAnimation = new AnimationState();
   public final AnimationState peckEndAnimation = new AnimationState();
   public final AnimationState staggerAnimation = new AnimationState();
   public final AnimationState toppleAnimation = new AnimationState();
   public final AnimationState tailCutAnimation = new AnimationState();
   public final AnimationState rightClawBreakAnimation = new AnimationState();
   public final AnimationState leftClawBreakAnimation = new AnimationState();
   public final AnimationState leftFlinchAnimation = new AnimationState();
   public final AnimationState rightFlinchAnimation = new AnimationState();
   public final AnimationState bodyFlinchAnimation = new AnimationState();
   public final AnimationState frontFlinchAnimation = new AnimationState();
   public final AnimationState chargeTurnAnimation = new AnimationState();
   public final AnimationState chargeTurnEndAnimation = new AnimationState();
   public final AnimationState eyeIdleAnimation = new AnimationState();
   private boolean wasTurningLeftLastTick = false;
   private boolean wasTurningRightLastTick = false;
   private boolean wasDashingLeftLastTick = false;
   private boolean wasDashingRightLastTick = false;
   private boolean wasRepositioningRightLastTick = false;
   private boolean wasRepositioningLeftLastTick = false;
   private boolean wasChargeTurningLastTick = false;
   private int fuelDuration = 0;
   public final SmoothRotator[] lookAtYawRotators = new SmoothRotator[]{
      new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F)
   };
   public final SmoothRotator[] lookAtPitchRotators = new SmoothRotator[]{
      new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F)
   };
   public final SmoothRotator[] lookAtRollRotators = new SmoothRotator[]{
      new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F)
   };
   public final SmoothRotator[] tailRotators = new SmoothRotator[]{
      new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F)
   };
   public final SmoothRotator[] upperBodyRotators = new SmoothRotator[]{new SmoothRotator(0.0F), new SmoothRotator(0.0F), new SmoothRotator(0.0F)};
   private final IgnathosAnimationState animationState = new IgnathosAnimationState();
   private static final EntityDataAccessor<Boolean> IS_LOOKING_AT = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Float> LOOK_AT_X = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> LOOK_AT_Y = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> LOOK_AT_Z = SynchedEntityData.defineId(IgnathosEntity.class, EntityDataSerializers.FLOAT);
   private Entity currentLookTargetEntity = null;
   public float lookStiffness = 0.12F;
   public float lookDamping = 0.65F;
   public float lookBendFactor = 1.0F;
   public float[] lookYawWeights = new float[]{0.1F, 0.3F, 0.4F, 0.6F};
   public float[] lookPitchWeights = new float[]{0.1F, 0.3F, 0.4F, 0.6F};
   private int lastRightSwipe = -1000;
   private int lastFuel = -1000;
   private int lastDash = -1000;
   private int lastStomp = -1000;
   private int lastCharge = -1000;
   private int lastSpit = -1000;
   private int lastLegSwipes = -1000;
   private int lastLeftSwipe = -1000;
   private int lastBite = -1000;
   private int lastTailSwipe = -1000;
   private int lastRoar = -1000;
   private int lastReposition = -1000;
   private int lastMultiSpit = -1000;
   private int lastMegaSpit = -1000;
   private int lastPeck = -1000;
   private final int MEGA_SPIT_COOLDOWN = 450;
   private final int TAIL_SWIPE_COOLDOWN = 200;
   private final int SWIPE_COOLDOWN = 50;
   private final int DASH_COOLDOWN = 200;
   private final int STOMP_COOLDOWN = 500;
   private final int LEG_SWIPES_COOLDOWN = 200;
   private final int BITE_COOLDOWN = 100;
   private final int FUEL_COOLDOWN = 100;
   private final int ROAR_COOLDOWN = 2000;
   private final int SPIT_COOLDOWN = 150;
   private final int CHARGE_COOLDOWN = 500;
   private final int REPOSITION_COOLDOWN = 100;
   private final int MULTI_SPIT_COOLDOWN = 300;
   private final int PECK_COOLDOWN = 200;

   public IgnathosAnimationState getAnimationState() {
      return this.animationState;
   }

   public IgnathosEntity(EntityType<? extends AbstractLargeMonster<IgnathosEntity.Ability, IgnathosEntity.StaggerState>> pEntityType, Level pLevel) {
      super(pEntityType, pLevel, IgnathosEntity.Ability.class, IgnathosEntity.StaggerState.class);
      this.getAttribute(Attributes.MAX_HEALTH)
         .setBaseValue(500.0 * (Double)ModConfig.SERVER.IGNATHOS.MAX_HEALTH.get() * (Double)ModConfig.SERVER.GENERAL.MAX_HEALTH.get());
      this.getAttribute(Attributes.ATTACK_DAMAGE)
         .setBaseValue(6.0 * (Double)ModConfig.SERVER.IGNATHOS.ATTACK_DAMAGE.get() * (Double)ModConfig.SERVER.GENERAL.ATTACK_DAMAGE.get());
      this.setHealth(this.getMaxHealth());
      this.groundBehaviorTree = new IgnathosGroundBehaviorTree();
      this.head = new IgnathosPartEntity(this, 1.25F, 1.25F);
      this.right_claw = new IgnathosPartEntity(this, 1.4F, 1.4F);
      this.right_forearm = new IgnathosPartEntity(this, 1.2F, 2.0F);
      this.left_forearm = new IgnathosPartEntity(this, 1.2F, 2.0F);
      this.left_claw = new IgnathosPartEntity(this, 1.4F, 1.4F);
      this.tail1 = new IgnathosPartEntity(this, 1.5F, 1.5F);
      this.tail2 = new IgnathosPartEntity(this, 1.5F, 1.5F);
      this.tail3 = new IgnathosPartEntity(this, 1.5F, 1.5F);
      this.tail4 = new IgnathosPartEntity(this, 1.5F, 1.5F);
      this.tail5 = new IgnathosPartEntity(this, 1.5F, 1.5F);
      this.tail6 = new IgnathosPartEntity(this, 1.5F, 1.5F);
      this.parts = new IgnathosPartEntity[]{
         this.head,
         this.right_claw,
         this.left_claw,
         this.tail1,
         this.tail2,
         this.tail3,
         this.tail4,
         this.tail5,
         this.tail6,
         this.left_forearm,
         this.right_forearm
      };
      this.registerBreakablePart("head_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("head_break", this.getMaxHealth() * 0.4F);
      this.registerBreakablePart("tail", this.getMaxHealth() * 2.0F / 5.0F);
      this.registerBreakablePart("right_claw", this.getStaggerPartBaseHealth() * 2.15F);
      this.registerBreakablePart("left_claw", this.getStaggerPartBaseHealth() * 2.15F);
      this.registerBreakablePart("right_claw_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("left_claw_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("body", this.getFlinchPartBaseHealth());
      this.registerBreakablePart("head_flinch", this.getFlinchPartBaseHealth());
      this.registerBreakablePart("right_claw_flinch", this.getFlinchPartBaseHealth());
      this.registerBreakablePart("left_claw_flinch", this.getFlinchPartBaseHealth());
      this.registerRawHitzone("body", DamageTypes.WeaponType.SLASHING, 0.25F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.BLUNT, 0.25F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.PIERCING, 0.25F);
      this.registerElementalHitzone("body", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("body", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_stagger", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("head_stagger", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_break", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("head_break", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_flinch", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("head_flinch", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.SLASHING, 0.55F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.BLUNT, 0.25F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.PIERCING, 0.25F);
      this.registerElementalHitzone("tail", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("tail", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("right_claw", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("right_claw", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_claw", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("right_claw", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("right_claw", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("right_claw_flinch", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("right_claw_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_claw_flinch", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("right_claw_flinch", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("right_claw_flinch", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("left_claw", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("left_claw", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_claw", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("left_claw", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("left_claw", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("left_claw_flinch", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("left_claw_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_claw_flinch", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("left_claw_flinch", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("left_claw_flinch", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("right_claw_stagger", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("right_claw_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_claw_stagger", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("right_claw_stagger", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("right_claw_stagger", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("left_claw_stagger", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("left_claw_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_claw_stagger", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("left_claw_stagger", DamageTypes.ElementType.ICE, 0.15F);
      this.registerElementalHitzone("left_claw_stagger", DamageTypes.ElementType.FIRE, 0.05F);
   }

   @Override
   protected void registerGoals() {
      super.registerGoals();
      this.goalSelector.addGoal(0, new IgnathosStaggerGoal(this));
      this.goalSelector.addGoal(0, new IgnathosToppleGoal(this));
      this.goalSelector.addGoal(0, new IgnathosTailCutGoal(this));
      this.goalSelector.addGoal(0, new IgnathosRightStaggerGoal(this));
      this.goalSelector.addGoal(0, new IgnathosLeftStaggerGoal(this));
      this.goalSelector.addGoal(0, new IgnathosRightFlinchGoal(this));
      this.goalSelector.addGoal(0, new IgnathosLeftFlinchGoal(this));
      this.goalSelector.addGoal(0, new IgnathosFrontFlinchGoal(this));
      this.goalSelector.addGoal(0, new IgnathosBodyFlinchGoal(this));
      this.goalSelector.addGoal(1, new IgnathosEnrageGoal(this));
      this.goalSelector.addGoal(1, new IgnathosRightSwipeGoal(this));
      this.goalSelector.addGoal(1, new IgnathosTurnGoal(this));
      this.goalSelector.addGoal(1, new IgnathosDashGoal(this));
      this.goalSelector.addGoal(1, new IgnathosStompGoal(this));
      this.goalSelector.addGoal(1, new IgnathosLeftSwipeGoal(this));
      this.goalSelector.addGoal(1, new IgnathosLegSwipesGoal(this));
      this.goalSelector.addGoal(1, new IgnathosBiteGoal(this));
      this.goalSelector.addGoal(1, new IgnathosTailSwipeGoal(this));
      this.goalSelector.addGoal(1, new IgnathosFuelGoal(this));
      this.goalSelector.addGoal(1, new IgnathosRoarGoal(this));
      this.goalSelector.addGoal(1, new IgnathosIgniteGoal(this));
      this.goalSelector.addGoal(1, new IgnathosSpitGoal(this));
      this.goalSelector.addGoal(1, new IgnathosMegaSpitGoal(this));
      this.goalSelector.addGoal(1, new IgnathosChargeGoal(this));
      this.goalSelector.addGoal(1, new IgnathosRepositionGoal(this));
      this.goalSelector.addGoal(1, new IgnathosMultiSpitGoal(this));
      this.goalSelector.addGoal(1, new IgnathosPeckGoal(this));
      this.goalSelector.addGoal(4, new IgnathosLookAtGoal(this));
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(RUNNING, false);
      this.entityData.define(HAS_FUEL, false);
      this.entityData.define(TAIL_CUT, false);
      this.entityData.define(RIGHT_CLAW_BREAK, false);
      this.entityData.define(LEFT_CLAW_BREAK, false);
      this.entityData.define(TURN_STATE, IgnathosEntity.TurnState.NONE.ordinal());
      this.entityData.define(DASH_STATE, IgnathosEntity.DashState.NONE.ordinal());
      this.entityData.define(FUEL_STATE, IgnathosEntity.FuelState.NONE.ordinal());
      this.entityData.define(CHARGE_STATE, IgnathosEntity.ChargeState.NONE.ordinal());
      this.entityData.define(REPOSITION_STATE, IgnathosEntity.RepositionState.NONE.ordinal());
      this.entityData.define(MULTI_SPIT_STATE, IgnathosEntity.MultiSpitState.NONE.ordinal());
      this.entityData.define(PECK_STATE, IgnathosEntity.PeckState.NONE.ordinal());
      this.entityData.define(HELD_BLOCK, Optional.empty());
      this.entityData.define(IS_LOOKING_AT, false);
      this.entityData.define(LOOK_AT_X, 0.0F);
      this.entityData.define(LOOK_AT_Y, 0.0F);
      this.entityData.define(LOOK_AT_Z, 0.0F);
   }

   @Override
   public void tick() {
      super.tick();
      this.updateProceduralLookAt();
      this.updateProceduralTailRotation();
      this.updateProceduralUpperBodyRotation();
      this.tickNavPivotBothSides();
      if (this.currentLookTargetEntity != null && this.currentLookTargetEntity.isAlive()) {
         this.setLookAtCoordinates(this.currentLookTargetEntity.getEyePosition());
      }

      if (!this.level().isClientSide) {
         String[] boneNames = new String[]{"chest", "lower_neck", "upper_neck", "head"};

         for (int i = 0; i < 4; i++) {
            float xRot = this.lookAtPitchRotators[i].getValue() * (float) (Math.PI / 180.0);
            float yRot = this.lookAtYawRotators[i].getValue() * (float) (Math.PI / 180.0);
            float zRot = this.lookAtRollRotators[i].getValue() * (float) (Math.PI / 180.0);
            this.animationPlayer.setProceduralAimRotation(boneNames[i], xRot, yRot, zRot);
         }

         String[] tailBoneNames = new String[]{"tail1", "tail2", "tail3", "tail4", "tail5", "tail6"};

         for (int i = 0; i < this.tailRotators.length; i++) {
            float yRot = this.tailRotators[i].getValue() * (float) (Math.PI / 180.0);
            this.animationPlayer.setProceduralRawRotation(tailBoneNames[i], 0.0F, yRot, 0.0F);
         }

         String[] upperBodyBoneNames = new String[]{"torso", "stomach", "chest"};

         for (int i = 0; i < this.upperBodyRotators.length; i++) {
            float yRot = this.upperBodyRotators[i].getValue() * (float) (Math.PI / 180.0);
            this.animationPlayer.setProceduralRawRotation(upperBodyBoneNames[i], 0.0F, yRot, 0.0F);
         }
      }

      if (!this.level().isClientSide) {
         if (this.isTailCut()) {
            this.tail6.discard();
            this.tail5.discard();
            this.tail4.discard();
         }

         if (this.getTarget() != null && !this.isNavPivoting()) {
            this.groundBehaviorTree.tick(this);
         }

         this.pathUpdateCooldown--;
      } else {
         float target = this.isRunning() ? 1.0F : 0.0F;
         this.runGradient = Mth.lerp(0.1F, this.runGradient, target);
      }
   }

   @Override
   public AbstractLargeMonster.WildBehavior getWildBehavior() {
      return AbstractLargeMonster.WildBehavior.NEUTRAL;
   }

   private void updateProceduralLookAt() {
      float targetYaw = 0.0F;
      float targetPitch = 0.0F;
      if (this.isLookingAt()) {
         Vec3 targetPos = this.getLookAtPos();
         double dx = targetPos.x - this.getX();
         double dy = targetPos.y - this.getEyeY() + -1.0;
         double dz = targetPos.z - this.getZ();
         double dist = Math.sqrt(dx * dx + dz * dz);
         float globalPitch = (float)(-(Math.atan2(dy, dist) * (180.0 / Math.PI)));
         float globalYaw = (float)(Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
         float localYaw = Mth.wrapDegrees(globalYaw - this.yBodyRot);
         float localPitch = Mth.wrapDegrees(globalPitch - this.getXRot());
         float maxYaw = 60.0F;
         float maxPitch = 60.0F;
         targetYaw = Mth.clamp(localYaw, -maxYaw, maxYaw) * this.lookBendFactor;
         targetPitch = Mth.clamp(localPitch, -maxPitch, maxPitch) * this.lookBendFactor;
      }

      for (int i = 0; i < 4; i++) {
         this.lookAtYawRotators[i].update(targetYaw * this.lookYawWeights[i], this.lookStiffness, this.lookDamping);
         this.lookAtPitchRotators[i].update(targetPitch * this.lookPitchWeights[i], this.lookStiffness, this.lookDamping);
         this.lookAtRollRotators[i].update(0.0F, this.lookStiffness, this.lookDamping);
      }
   }

   private void updateProceduralTailRotation() {
      float BASE_STIFFNESS = 0.7F;
      float TIP_STIFFNESS = 0.5F;
      float BASE_DAMPING = 0.45F;
      float TIP_DAMPING = 0.55F;
      float BEND_FACTOR = -1.25F;
      float MAX_TURN_VELOCITY = 25.0F;
      float CHAIN_AMPLIFICATION = 1.2F;
      float turnVelocity = Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO);
      float clampedTurnVelocity = Mth.clamp(turnVelocity, -25.0F, 25.0F);

      for (int i = 0; i < this.tailRotators.length; i++) {
         float targetBendAngle;
         if (i == 0) {
            targetBendAngle = clampedTurnVelocity * -1.25F;
         } else {
            targetBendAngle = this.tailRotators[i - 1].getPrevValue() * 1.2F;
         }

         float progress = (float)i / (float)(this.tailRotators.length - 1);
         float stiffness = Mth.lerp(progress, 0.7F, 0.5F);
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

   public void shootFlameGlob() {
      this.shootFlameGlob(Vec3.ZERO);
   }

   public void shootFlameGlobAt(Entity target) {
      float PROJECTILE_SPEED = 0.75F;
      float GRAVITY = 0.05F;
      this.level()
         .playSound(
            null,
            this.getX(),
            this.getY(),
            this.getZ(),
            (SoundEvent)ModSounds.IGNATHOS_FIREBALL_SPIT.get(),
            this.getSoundSource(),
            2.0F,
            this.getRandom().nextFloat() * 0.4F + 0.9F
         );
      Vec3 spawnPos = this.head.position().add(0.0, 1.0, 0.0);
      Vec3 targetPos = target.position().add(0.0, (double)target.getBbHeight() * 0.5, 0.0);
      Vec3 toTarget = targetPos.subtract(spawnPos);
      double horizontalDist = Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z);
      double deltaY = toTarget.y;
      Quaternionf headEntityOrientation = new Quaternionf();
      headEntityOrientation.rotateY(-this.yBodyRot * (float) (Math.PI / 180.0));
      Quaternionf headBoneRotation = this.animationPlayer.getAbsolutePartRotation("head");
      Quaternionf headFinalRotation = new Quaternionf(headEntityOrientation).mul(headBoneRotation);
      Vector3f headForward = new Vector3f(0.0F, 0.0F, 1.0F);
      headForward.rotate(headFinalRotation);
      Vec3 headHDir = new Vec3((double)headForward.x(), 0.0, (double)headForward.z());
      if (headHDir.lengthSqr() > 1.0E-8) {
         headHDir = headHDir.normalize();
      }

      float MAX_HORIZONTAL_DEVIATION_DEG = 15.0F;
      Vec3 rawHDir = horizontalDist > 1.0E-4 ? new Vec3(toTarget.x / horizontalDist, 0.0, toTarget.z / horizontalDist) : headHDir;
      double headYaw = Math.atan2(-headHDir.x, headHDir.z);
      double targetYaw = Math.atan2(-rawHDir.x, rawHDir.z);
      double deltaYaw = (double)Mth.wrapDegrees((float)Math.toDegrees(targetYaw - headYaw));
      double clampedDeltaYaw = Mth.clamp(deltaYaw, -15.0, 15.0);
      double finalYaw = headYaw + Math.toRadians(clampedDeltaYaw);
      Vec3 hDir = new Vec3(-Math.sin(finalYaw), 0.0, Math.cos(finalYaw)).normalize();
      double t = horizontalDist / 0.75;
      double vy = (deltaY + 0.05F * t * (t - 1.0) / 2.0) / (t > 0.0 ? t : 1.0);
      Vec3 shootVec = new Vec3(hDir.x * horizontalDist, vy * t, hDir.z * horizontalDist).normalize();
      double actualHSpeed = Math.sqrt(shootVec.x * shootVec.x + shootVec.z * shootVec.z) * 0.75;
      if (actualHSpeed > 1.0E-4) {
         t = horizontalDist / actualHSpeed;
         vy = (deltaY + 0.05F * t * (t - 1.0) / 2.0) / t;
         shootVec = new Vec3(hDir.x * horizontalDist, vy * t, hDir.z * horizontalDist).normalize();
      }

      FlameGlobEntity glob = new FlameGlobEntity(this.level(), this);
      glob.setPos(spawnPos);
      glob.shoot(shootVec.x, shootVec.y, shootVec.z, 0.75F, 0.5F);
      this.level().addFreshEntity(glob);

      for (int i = 0; i < 50; i++) {
         double spread = 0.5;
         Vec3 velocity = shootVec.scale(0.5 + this.getRandom().nextDouble() * 0.8)
            .add(
               (this.getRandom().nextDouble() - 0.5) * spread, (this.getRandom().nextDouble() - 0.5) * spread, (this.getRandom().nextDouble() - 0.5) * spread
            );
         ModNetwork.sendToClientsTracking(new GenericParticlePacket((ParticleOptions)ModParticles.FLAME_GLOB.get(), spawnPos, velocity, true), this);
      }
   }

   public void shootBigFlameGlobAt(Entity target) {
      float PROJECTILE_SPEED = 0.75F;
      float GRAVITY = 0.05F;
      float ARC_BOOST = 0.3F;
      this.level()
         .playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.IGNATHOS_FIREBALL_SPIT.get(), this.getSoundSource(), 2.0F, 0.85F);
      Vec3 spawnPos = this.head.position().add(0.0, 1.0, 0.0);
      Vec3 targetPos = target.position().add(0.0, (double)target.getBbHeight() * 0.5, 0.0);
      Vec3 toTarget = targetPos.subtract(spawnPos);
      double horizontalDist = Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z);
      double deltaY = toTarget.y;
      Quaternionf headEntityOrientation = new Quaternionf();
      headEntityOrientation.rotateY(-this.yBodyRot * (float) (Math.PI / 180.0));
      Quaternionf headBoneRotation = this.animationPlayer.getAbsolutePartRotation("head");
      Quaternionf headFinalRotation = new Quaternionf(headEntityOrientation).mul(headBoneRotation);
      Vector3f headForward = new Vector3f(0.0F, 0.0F, 1.0F);
      headForward.rotate(headFinalRotation);
      Vec3 headHDir = new Vec3((double)headForward.x(), 0.0, (double)headForward.z());
      if (headHDir.lengthSqr() > 1.0E-8) {
         headHDir = headHDir.normalize();
      }

      float MAX_HORIZONTAL_DEVIATION_DEG = 15.0F;
      Vec3 rawHDir = horizontalDist > 1.0E-4 ? new Vec3(toTarget.x / horizontalDist, 0.0, toTarget.z / horizontalDist) : headHDir;
      double headYaw = Math.atan2(-headHDir.x, headHDir.z);
      double targetYaw = Math.atan2(-rawHDir.x, rawHDir.z);
      double deltaYaw = (double)Mth.wrapDegrees((float)Math.toDegrees(targetYaw - headYaw));
      double clampedDeltaYaw = Mth.clamp(deltaYaw, -15.0, 15.0);
      double finalYaw = headYaw + Math.toRadians(clampedDeltaYaw);
      Vec3 hDir = new Vec3(-Math.sin(finalYaw), 0.0, Math.cos(finalYaw)).normalize();
      double t = horizontalDist / 0.75;
      double vy = (deltaY + 0.05F * t * (t - 1.0) / 2.0) / (t > 0.0 ? t : 1.0);
      vy += 0.3F;
      Vec3 shootVec = new Vec3(hDir.x * horizontalDist, vy * t, hDir.z * horizontalDist).normalize();
      double actualHSpeed = Math.sqrt(shootVec.x * shootVec.x + shootVec.z * shootVec.z) * 0.75;
      if (actualHSpeed > 1.0E-4) {
         t = horizontalDist / actualHSpeed;
         vy = (deltaY + 0.05F * t * (t - 1.0) / 2.0) / t;
         vy += 0.3F;
         shootVec = new Vec3(hDir.x * horizontalDist, vy * t, hDir.z * horizontalDist).normalize();
      }

      BigFlameGlobEntity glob = new BigFlameGlobEntity(this.level(), this);
      glob.setPos(spawnPos);
      glob.shoot(shootVec.x, shootVec.y, shootVec.z, 0.75F, 0.5F);
      this.level().addFreshEntity(glob);

      for (int i = 0; i < 50; i++) {
         double spread = 0.5;
         Vec3 velocity = shootVec.scale(0.5 + this.getRandom().nextDouble() * 0.8)
            .add(
               (this.getRandom().nextDouble() - 0.5) * spread, (this.getRandom().nextDouble() - 0.5) * spread, (this.getRandom().nextDouble() - 0.5) * spread
            );
         ModNetwork.sendToClientsTracking(new GenericParticlePacket((ParticleOptions)ModParticles.FLAME_GLOB.get(), spawnPos, velocity, true), this);
      }
   }

   @Override
   protected SoundEvent getMusic() {
      return (SoundEvent)ModSounds.IGNATHOS_THEME.get();
   }

   public void shootFlameGlob(Vec3 bias) {
      Vec3 spawnPos = this.head.position().add(0.0, 1.0, 0.0);
      Quaternionf entityOrientation = new Quaternionf();
      entityOrientation.rotateY(-this.yBodyRot * (float) (Math.PI / 180.0));
      Quaternionf animatedBoneRotation = this.animationPlayer.getAbsolutePartRotation("head");
      Quaternionf finalRotation = new Quaternionf(entityOrientation).mul(animatedBoneRotation);
      Vector3f forwardVector = new Vector3f(0.0F, 0.0F, 1.0F);
      forwardVector.rotate(finalRotation);
      Vec3 dir = new Vec3((double)forwardVector.x(), (double)forwardVector.y(), (double)forwardVector.z()).normalize();
      this.level()
         .playSound(
            null,
            this.getX(),
            this.getY(),
            this.getZ(),
            (SoundEvent)ModSounds.IGNATHOS_FIREBALL_SPIT.get(),
            this.getSoundSource(),
            2.0F,
            this.getRandom().nextFloat() * 0.4F + 0.9F
         );
      Vec3 shootDir = dir;
      if (!bias.equals(Vec3.ZERO)) {
         Vector3f biasVec = new Vector3f((float)bias.x, (float)bias.y, (float)bias.z);
         biasVec.rotate(entityOrientation);
         shootDir = dir.add((double)biasVec.x(), (double)biasVec.y(), (double)biasVec.z()).normalize();
      }

      FlameGlobEntity glob = new FlameGlobEntity(this.level(), this);
      glob.setPos(spawnPos);
      glob.shoot(shootDir.x, shootDir.y, shootDir.z, 0.75F, 1.0F);
      this.level().addFreshEntity(glob);

      for (int i = 0; i < 50; i++) {
         double spread = 0.5;
         Vec3 velocity = shootDir.scale(0.5 + this.getRandom().nextDouble() * 0.8)
            .add(
               (this.getRandom().nextDouble() - 0.5) * spread, (this.getRandom().nextDouble() - 0.5) * spread, (this.getRandom().nextDouble() - 0.5) * spread
            );
         ModNetwork.sendToClientsTracking(new GenericParticlePacket((ParticleOptions)ModParticles.FLAME_GLOB.get(), spawnPos, velocity, true), this);
      }
   }

   public static Builder createAttributes() {
      return Animal.createLivingAttributes()
         .add(Attributes.MAX_HEALTH, 500.0)
         .add(Attributes.MOVEMENT_SPEED, 0.3)
         .add(Attributes.ARMOR, 5.0)
         .add(Attributes.FOLLOW_RANGE, 100.0)
         .add(Attributes.ATTACK_DAMAGE, 6.0)
         .add(Attributes.ATTACK_KNOCKBACK, 5.0)
         .add(Attributes.FLYING_SPEED, 1.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.95);
   }

   @Override
   protected float getInitialEnrageThreshold() {
      return this.isTempered() ? 0.2F : 0.3F;
   }

   @Override
   protected float getEnrageResetThreshold() {
      return this.isTempered() ? 0.2F : 0.4F;
   }

   @Override
   protected int getEnrageDurationTicks() {
      return this.isTempered() ? 2500 : 1500;
   }

   @Override
   protected void onBecomeTempered() {
      if (!this.level().isClientSide) {
         this.getAttribute(Attributes.MAX_HEALTH)
            .setBaseValue(550.0 * (Double)ModConfig.SERVER.IGNATHOS.MAX_HEALTH.get() * (Double)ModConfig.SERVER.GENERAL.MAX_HEALTH.get());
         this.getAttribute(Attributes.ATTACK_DAMAGE)
            .setBaseValue(13.0 * (Double)ModConfig.SERVER.IGNATHOS.ATTACK_DAMAGE.get() * (Double)ModConfig.SERVER.GENERAL.ATTACK_DAMAGE.get());
         this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.4);
         this.setHealth(this.getMaxHealth());
         this.damageUntilEnrage = this.getMaxHealth() * this.getInitialEnrageThreshold();
         this.registerBreakablePart("head_stagger", this.getStaggerPartBaseHealth());
         this.registerBreakablePart("head_break", this.getMaxHealth() * 0.4F);
         this.registerBreakablePart("tail", this.getMaxHealth() * 2.0F / 5.0F);
         this.registerBreakablePart("right_claw", this.getStaggerPartBaseHealth() * 2.15F);
         this.registerBreakablePart("left_claw", this.getStaggerPartBaseHealth() * 2.15F);
         this.registerBreakablePart("right_claw_stagger", this.getStaggerPartBaseHealth());
         this.registerBreakablePart("left_claw_stagger", this.getStaggerPartBaseHealth());
         this.registerBreakablePart("body", this.getFlinchPartBaseHealth());
         this.registerBreakablePart("head_flinch", this.getFlinchPartBaseHealth());
         this.registerBreakablePart("right_claw_flinch", this.getFlinchPartBaseHealth());
         this.registerBreakablePart("left_claw_flinch", this.getFlinchPartBaseHealth());
         this.setHasFuel(true);
      }
   }

   @Override
   protected Map<String, String> getBoneHierarchy() {
      return IGNATHOS_HIERARCHY;
   }

   @Override
   protected Map<String, Vec3> getDefaultOffsets() {
      return IGNATHOS_DEFAULT_OFFSETS;
   }

   @Override
   protected Map<String, Vec3> getDefaultRotations() {
      return IGNATHOS_DEFAULT_ROTATIONS;
   }

   @Override
   protected String getBoneNameForPart(LargeMonsterPartEntity<?> part) {
      if (part == this.head) {
         return "head";
      } else if (part == this.right_claw) {
         return "left_finger_3";
      } else if (part == this.left_claw) {
         return "right_finger_3";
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
      } else if (part == this.right_forearm) {
         return "left_forearm";
      } else {
         return part == this.left_forearm ? "right_forearm" : "";
      }
   }

   @Override
   public LargeMonsterPartEntity<?>[] getBodyParts() {
      return this.parts;
   }

   @Override
   protected boolean isPartBreakDeferred(String partName, DamageSource source) {
      return this.getCurrentAbility() == IgnathosEntity.Ability.FUEL;
   }

   @Override
   protected void onPartBroken(String partName, DamageSource source) {
      switch (partName) {
         case "head_stagger":
            this.handleStagger(source);
            break;
         case "head_break":
            if (!this.hasDroppedToppleLoot) {
               if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.STAGGER) {
                  this.setCurrentStaggerState(IgnathosEntity.StaggerState.TOPPLE);
               } else {
                  this.setCurrentStaggerState(IgnathosEntity.StaggerState.STAGGER);
               }

               this.hasDroppedToppleLoot = true;
               ItemStack item;
               if (this.getRandom().nextInt(3) == 0) {
                  item = new ItemStack((ItemLike)ModItems.IGNATHOS_BEAK.get());
               } else {
                  item = new ItemStack((ItemLike)ModItems.IGNATHOS_FEATHER.get());
               }

               ItemEntity itemEntity = new ItemEntity(this.level(), this.head.getX(), this.head.getY(), this.head.getZ(), item);
               this.level().addFreshEntity(itemEntity);
            }
            break;
         case "tail":
            if (!this.isTailCut()) {
               this.setTailCut(true);
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.TAIL_CUT);
               Vec3 directionToPart = this.tail6.position().subtract(this.position()).normalize();
               float tailYaw = this.getYRot();
               IgnathosPartEntity part = this.tail4;
               double flingSpeed = 0.1;
               double upwardSpeed = 0.8;
               IgnathosTailEntity tailEntity = new IgnathosTailEntity(this.level(), part.getX(), part.getY(), part.getZ(), tailYaw);
               tailEntity.setDeltaMovement(directionToPart.x * flingSpeed, upwardSpeed, directionToPart.z * flingSpeed);
               this.level().addFreshEntity(tailEntity);
            }
            break;
         case "right_claw":
            if (!this.isRightClawBroken()) {
               this.setRightClawBroken(true);
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.RIGHT_STAGGER);
               ItemStack item = new ItemStack((ItemLike)ModItems.IGNATHOS_TALON.get());
               ItemEntity itemEntity = new ItemEntity(this.level(), this.left_claw.getX(), this.left_claw.getY(), this.left_claw.getZ(), item);
               this.level().addFreshEntity(itemEntity);
            }
            break;
         case "left_claw":
            if (!this.isLeftClawBroken()) {
               this.setLeftClawBroken(true);
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.LEFT_STAGGER);
               ItemStack item = new ItemStack((ItemLike)ModItems.IGNATHOS_TALON.get());
               ItemEntity itemEntity = new ItemEntity(this.level(), this.left_claw.getX(), this.left_claw.getY(), this.left_claw.getZ(), item);
               this.level().addFreshEntity(itemEntity);
            }
            break;
         case "right_claw_stagger":
            if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.RIGHT_STAGGER);
            }

            this.resetPartHealth("right_claw_stagger", this.getStaggerPartBaseHealth());
            break;
         case "left_claw_stagger":
            if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.LEFT_STAGGER);
            }

            this.resetPartHealth("left_claw_stagger", this.getStaggerPartBaseHealth());
            break;
         case "body":
            if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.BODY_FLINCH);
            }

            this.resetPartHealth("body", this.getFlinchPartBaseHealth());
            break;
         case "right_claw_flinch":
            if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.RIGHT_FLINCH);
            }

            this.resetPartHealth("right_claw_flinch", this.getFlinchPartBaseHealth());
            break;
         case "left_claw_flinch":
            if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.LEFT_FLINCH);
            }

            this.resetPartHealth("left_claw_flinch", this.getFlinchPartBaseHealth());
            break;
         case "head_flinch":
            if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(IgnathosEntity.StaggerState.FRONT_FLINCH);
            }

            this.resetPartHealth("head_flinch", this.getFlinchPartBaseHealth());
      }
   }

   private void handleStagger(DamageSource source) {
      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.TOPPLE) {
         this.setCurrentStaggerState(IgnathosEntity.StaggerState.STAGGER);
      } else if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.STAGGER) {
         this.setCurrentStaggerState(IgnathosEntity.StaggerState.TOPPLE);
         this.toppleCount++;
      } else if (this.staggerCount % 2 == 0 && this.staggerCount != 0) {
         this.setCurrentStaggerState(IgnathosEntity.StaggerState.TOPPLE);
         this.toppleCount++;
      } else {
         this.setCurrentStaggerState(IgnathosEntity.StaggerState.STAGGER);
      }

      this.staggerCount++;
      float newHealth = this.getStaggerPartBaseHealth() * (1.0F + 0.5F * (float)this.staggerCount);
      this.resetPartHealth(this.getStaggerPartName(), newHealth);
   }

   @Override
   protected List<String> getLogicalPartNamesFor(LargeMonsterPartEntity<?> physicalPart) {
      if (physicalPart == this.head) {
         return List.of("head_stagger", "head_break", "head_flinch");
      } else if (physicalPart == this.right_claw || physicalPart == this.right_forearm) {
         return List.of("right_claw", "right_claw_flinch", "right_claw_stagger");
      } else if (physicalPart == this.left_claw || physicalPart == this.left_forearm) {
         return List.of("left_claw", "left_claw_flinch", "left_claw_stagger");
      } else {
         return this.isTailPart((IgnathosPartEntity)physicalPart) ? List.of("tail") : List.of();
      }
   }

   @Override
   protected void onFlashed(DamageSource source) {
      this.setStaggerForFlash();
      this.staggerCount++;
      this.flashProgress = 0;
      this.flashThreshold = (int)Math.pow(2.0, (double)this.staggerCount);
   }

   @Override
   public String getStaggerPartName() {
      return "head_stagger";
   }

   @Override
   public float getStaggerPartBaseHealth() {
      return this.getMaxHealth() * 0.2F;
   }

   @Override
   public float getFlinchPartBaseHealth() {
      return this.getMaxHealth() * 0.15F;
   }

   public double tryRightSwipe() {
      if (!this.isAttacking() && this.tickCount - this.lastRightSwipe >= 50 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 3.0), 4.0, 9.0, 6.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         if (this.isEnraged()) {
            score *= 0.25;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryLeftSwipe() {
      if (!this.isAttacking() && this.tickCount - this.lastLeftSwipe >= 50 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 3.0), 4.0, 9.0, 6.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         if (this.isEnraged()) {
            score *= 0.25;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryBite() {
      if (!this.isAttacking() && this.tickCount - this.lastBite >= 100 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 3.0), 4.0, 9.0, 6.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryStomp() {
      if (!this.isAttacking() && this.tickCount - this.lastStomp >= 500 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 10.0), 10.0, 9.0, 4.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         if (this.isEnraged()) {
            score *= 0.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryCharge() {
      if (!this.isAttacking() && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 20.0), 5.0, 9.0, 40.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         if (this.getLastUsedAbility() == IgnathosEntity.Ability.REPOSITION) {
            score *= 2.0;
         }

         if (this.tickCount - this.lastCharge < this.getChargeCooldown()) {
            if (!this.isEnraged()) {
               return 0.0;
            }

            if (!this.getLastUsedAbility().equals(IgnathosEntity.Ability.CHARGE)) {
               return 0.0;
            }
         }

         return score;
      } else {
         return 0.0;
      }
   }

   @Override
   public float getMaxTurnRate() {
      return 15.0F;
   }

   private int getChargeCooldown() {
      return !this.isEnraged() ? 500 : 166;
   }

   public double tryReposition() {
      if (!this.isAttacking() && this.tickCount - this.lastReposition >= 100 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 5.0;
         boolean isTargetNearby = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 0.0), 9.0, 15.0, 9.0);
         if (!isTargetNearby) {
            return 0.0;
         } else {
            if (this.isEnraged()) {
               score *= 2.75;
            }

            return score;
         }
      } else {
         return 0.0;
      }
   }

   public BehaviorStatus startReposition() {
      this.setCurrentAbility(IgnathosEntity.Ability.REPOSITION);
      this.lastReposition = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public double trySpit() {
      if (!this.isAttacking() && this.tickCount - this.lastSpit >= 150 && this.getTarget() != null && this.getTarget().isAlive() && this.hasFuel()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 15.0), 10.0, 9.0, 10.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         if (this.isEnraged()) {
            score *= 0.3F;
         }

         if (this.getLastUsedAbility() == IgnathosEntity.Ability.REPOSITION && !this.isEnraged()) {
            score *= 2.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryTailSwipe() {
      if (!this.isAttacking() && this.tickCount - this.lastTailSwipe >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, -5.0), 10.0, 9.0, 10.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         if (this.isEnraged()) {
            score *= 0.25;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryLegSwipes() {
      if (!this.isAttacking() && this.tickCount - this.lastLegSwipes >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 0.0), 7.0, 10.0, 7.0);
         if (isTargetInZone && this.getTargetRelativePosition(this.getTarget()) != AbstractLargeMonster.RelativePosition.FRONT) {
            score = 15.0;
         }

         return this.isEnraged() ? 0.0 : score;
      } else {
         return 0.0;
      }
   }

   public double tryDash() {
      if (!this.isAttacking() && this.tickCount - this.lastDash >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 0.0), 30.0, 5.0, 30.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryTurn() {
      if (!this.isAttacking() && this.tickCount - this.lastAbilityFinishTick >= 2 && this.getTarget() != null && this.getTarget().isAlive()) {
         Vec3 vecToTarget = this.getTarget().position().subtract(this.position()).normalize();
         double dotProduct = vecToTarget.dot(this.getLookAngle());
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 0.0), 7.0, 10.0, 7.0);
         return !(dotProduct > 0.25) && targetInZone ? 15.0 : 0.0;
      } else {
         return 0.0;
      }
   }

   public double tryFuel() {
      if (!this.isAttacking() && this.tickCount - this.lastFuel >= 100 && this.getTarget() != null && this.getTarget().isAlive() && !this.hasFuel()) {
         boolean hasFuelBlock = BlockPos.findClosestMatch(this.blockPosition(), 64, 16, pos -> {
            BlockState state = this.level().getBlockState(pos);
            return state.is(BlockTags.LOGS) || state.is(Blocks.COAL_BLOCK) || state.is(Blocks.COAL_ORE);
         }).isPresent();
         if (!hasFuelBlock) {
            return 0.0;
         } else {
            return this.getHealth() / this.getMaxHealth() > 0.75F ? 0.0 : 100.0;
         }
      } else {
         return 0.0;
      }
   }

   public double tryRoar() {
      return !this.isAttacking() && this.tickCount - this.lastRoar >= 2000 && this.getTarget() != null && this.getTarget().isAlive() && !this.isEnraged()
         ? 1.0
         : 0.0;
   }

   public BehaviorStatus startRightSwipe() {
      this.setCurrentAbility(IgnathosEntity.Ability.RIGHT_SWIPE);
      this.lastRightSwipe = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startRoar() {
      this.setCurrentAbility(IgnathosEntity.Ability.ROAR);
      this.lastRoar = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startCharge() {
      this.setCurrentAbility(IgnathosEntity.Ability.CHARGE);
      this.lastCharge = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSpit() {
      this.setCurrentAbility(IgnathosEntity.Ability.SPIT);
      this.lastSpit = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public double tryMegaSpit() {
      if (!this.isAttacking()
         && this.tickCount - this.lastMegaSpit >= 450
         && this.getTarget() != null
         && this.getTarget().isAlive()
         && this.hasFuel()
         && this.isEnraged()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 15.0), 10.0, 9.0, 10.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         if (this.getLastUsedAbility() == IgnathosEntity.Ability.REPOSITION) {
            score *= 2.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public BehaviorStatus startMegaSpit() {
      this.setCurrentAbility(IgnathosEntity.Ability.MEGA_SPIT);
      this.lastMegaSpit = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public double tryMultiSpit() {
      if (!this.isAttacking() && this.tickCount - this.lastMultiSpit >= 300 && this.getTarget() != null && this.getTarget().isAlive() && this.hasFuel()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 15.0), 10.0, 9.0, 10.0);
         if (isTargetInZone) {
            score = 12.0;
         }

         if (this.getLastUsedAbility() == IgnathosEntity.Ability.REPOSITION) {
            score *= 2.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public BehaviorStatus startMultiSpit() {
      this.setCurrentAbility(IgnathosEntity.Ability.MULTI_SPIT);
      this.lastMultiSpit = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public double tryPeck() {
      if (!this.isAttacking() && this.tickCount - this.lastPeck >= 200 && this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean isTargetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 8.0), 8.0, 9.0, 12.0);
         if (isTargetInZone) {
            score = 15.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public BehaviorStatus startPeck() {
      this.setCurrentAbility(IgnathosEntity.Ability.PECK);
      this.lastPeck = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startLeftSwipe() {
      this.setCurrentAbility(IgnathosEntity.Ability.LEFT_SWIPE);
      this.lastLeftSwipe = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startFuel() {
      this.setCurrentAbility(IgnathosEntity.Ability.FUEL);
      this.lastFuel = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startDash() {
      this.setCurrentAbility(IgnathosEntity.Ability.DASH);
      this.lastDash = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startStomp() {
      this.setCurrentAbility(IgnathosEntity.Ability.STOMP);
      this.lastStomp = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTailSwipe() {
      this.setCurrentAbility(IgnathosEntity.Ability.TAIL_SWIPE);
      this.lastTailSwipe = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startBite() {
      this.setCurrentAbility(IgnathosEntity.Ability.BITE);
      this.lastBite = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startLegSwipes() {
      this.setCurrentAbility(IgnathosEntity.Ability.LEG_SWIPES);
      this.lastLegSwipes = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTurn() {
      this.setCurrentAbility(IgnathosEntity.Ability.TURN);
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus updateGroundMovement(LivingEntity target) {
      if (this.isTame() && this.getTamedStance() == AbstractLargeMonster.TamedStance.FOLLOWING) {
         return BehaviorStatus.FAILURE;
      } else if (this.isAttacking()) {
         return BehaviorStatus.FAILURE;
      } else if (target != null && target.isAlive()) {
         if (this.distanceToSqr(target) <= 16.0) {
            this.setRunning(false);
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
                     Vec3 finalDestination = path.getTarget().getCenter();
                     double distanceSq = this.position().distanceToSqr(finalDestination);
                     double RUN_DISTANCE_THRESHOLD_SQ = 144.0;
                     boolean shouldRun = distanceSq > 144.0;
                     this.setRunning(shouldRun);
                     float speed = shouldRun ? 1.7F : 1.0F;
                     this.getNavigation().moveTo(path, (double)speed);
                  }
               }
            }

            return this.getNavigation().isInProgress() ? BehaviorStatus.RUNNING : BehaviorStatus.SUCCESS;
         }
      } else {
         this.setRunning(false);
         this.getNavigation().stop();
         return BehaviorStatus.FAILURE;
      }
   }

   public BehaviorStatus updateGroundMovement() {
      return this.updateGroundMovement(this.getTarget());
   }

   @Override
   public boolean isAttackAbility() {
      IgnathosEntity.Ability ability = this.getCurrentAbility();
      return ability != IgnathosEntity.Ability.STAGGER && ability != IgnathosEntity.Ability.ENRAGE && ability != IgnathosEntity.Ability.NONE;
   }

   protected void updateWalkAnimation(float pPartialTick) {
      float f;
      if (this.getPose() != Pose.STANDING
         || this.isAttacking() && (this.getFuelState() != IgnathosEntity.FuelState.NONE.ordinal() || this.getCurrentAbility() != IgnathosEntity.Ability.FUEL)) {
         f = 0.0F;
      } else {
         f = Math.min(pPartialTick * 6.0F, 1.0F);
      }

      this.walkAnimation.update(f * this.walkAnimSpeedScale(), 0.2F);
   }

   @Override
   protected void setupAnimationStates() {
      this.swipeAnimation();
      this.turnAnimation();
      this.dashAnimation();
      this.stompAnimation();
      this.legSwipesAnimation();
      this.biteAnimation();
      this.tailSwipeAnimation();
      this.fuelAnimation();
      this.roarAnimation();
      this.igniteAnimation();
      this.spitAnimation();
      this.chargeAnimation();
      this.repositionAnimation();
      this.multiSpitAnimation();
      this.megaSpitAnimation();
      this.enrageAnimation();
      this.peckAnimation();
      this.staggerAnimation();
      this.toppleAnimation();
      this.tailCutAnimation();
      this.rightClawBreakAnimation();
      this.leftClawBreakAnimation();
      this.flinchAnimation();
      this.eyeIdleAnimation();
      this.idleAnimation();
   }

   private void idleAnimation() {
      if (!this.idleAnimation.isStarted()) {
         this.idleAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("idle", 1.0F);
      }
   }

   private void eyeIdleAnimation() {
      if (!this.eyeIdleAnimation.isStarted()) {
         this.eyeIdleAnimation.start(this.tickCount);
      }
   }

   private void staggerAnimation() {
      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.STAGGER) {
         if (!this.staggerAnimation.isStarted()) {
            this.staggerAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("stagger", 1.0F);
         }
      } else {
         this.staggerAnimation.stop();
         this.animationPlayer.stopAnimation("stagger");
      }
   }

   private void toppleAnimation() {
      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.TOPPLE) {
         if (!this.toppleAnimation.isStarted()) {
            this.toppleAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("topple", 1.0F);
         }
      } else {
         this.toppleAnimation.stop();
         this.animationPlayer.stopAnimation("topple");
      }
   }

   private void tailCutAnimation() {
      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.TAIL_CUT) {
         if (!this.tailCutAnimation.isStarted()) {
            this.tailCutAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tail_cut", 1.0F);
         }
      } else {
         this.tailCutAnimation.stop();
         this.animationPlayer.stopAnimation("tail_cut");
      }
   }

   private void rightClawBreakAnimation() {
      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.RIGHT_STAGGER) {
         if (!this.rightClawBreakAnimation.isStarted()) {
            this.rightClawBreakAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("right_claw_break", 1.0F);
         }
      } else {
         this.rightClawBreakAnimation.stop();
         this.animationPlayer.stopAnimation("right_claw_break");
      }
   }

   private void leftClawBreakAnimation() {
      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.LEFT_STAGGER) {
         if (!this.leftClawBreakAnimation.isStarted()) {
            this.leftClawBreakAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("left_claw_break", 1.0F);
         }
      } else {
         this.leftClawBreakAnimation.stop();
         this.animationPlayer.stopAnimation("left_claw_break");
      }
   }

   private void flinchAnimation() {
      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.FRONT_FLINCH) {
         if (!this.frontFlinchAnimation.isStarted()) {
            this.frontFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("front_flinch", 1.0F);
         }
      } else {
         this.frontFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("front_flinch");
      }

      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.RIGHT_FLINCH) {
         if (!this.rightFlinchAnimation.isStarted()) {
            this.rightFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("right_flinch", 1.0F);
         }
      } else {
         this.rightFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("right_flinch");
      }

      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.LEFT_FLINCH) {
         if (!this.leftFlinchAnimation.isStarted()) {
            this.leftFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("left_flinch", 1.0F);
         }
      } else {
         this.leftFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("left_flinch");
      }

      if (this.getCurrentStaggerState() == IgnathosEntity.StaggerState.BODY_FLINCH) {
         if (!this.bodyFlinchAnimation.isStarted()) {
            this.bodyFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("body_flinch", 1.0F);
         }
      } else {
         this.bodyFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("body_flinch");
      }
   }

   private void enrageAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.ENRAGE) {
         if (!this.enrageAnimation.isStarted()) {
            this.enrageAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("enrage", 1.0F);
         }
      } else {
         this.enrageAnimation.stop();
         this.animationPlayer.stopAnimation("enrage");
      }
   }

   private void peckAnimation() {
      if (this.getCurrentAbility() != IgnathosEntity.Ability.PECK || this.getPeckState() != IgnathosEntity.PeckState.STILL.ordinal()) {
         this.peckStillAnimation.stop();
         this.animationPlayer.stopAnimation("peck_still");
      } else if (!this.peckStillAnimation.isStarted()) {
         this.peckStillAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("peck_still", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.PECK || this.getPeckState() != IgnathosEntity.PeckState.LEAP.ordinal()) {
         this.peckLeapAnimation.stop();
         this.animationPlayer.stopAnimation("peck_leap");
      } else if (!this.peckLeapAnimation.isStarted()) {
         this.peckLeapAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("peck_leap", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.PECK || this.getPeckState() != IgnathosEntity.PeckState.BIG.ordinal()) {
         this.peckBigAnimation.stop();
         this.animationPlayer.stopAnimation("peck_big");
      } else if (!this.peckBigAnimation.isStarted()) {
         this.peckBigAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("peck_big", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.PECK || this.getPeckState() != IgnathosEntity.PeckState.END.ordinal()) {
         this.peckEndAnimation.stop();
         this.animationPlayer.stopAnimation("peck_end");
      } else if (!this.peckEndAnimation.isStarted()) {
         this.peckEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("peck_end", 1.0F);
      }
   }

   private void chargeAnimation() {
      if (this.getChargeState() == IgnathosEntity.ChargeState.CHARGE.ordinal()) {
         if (!this.chargeAnimation.isStarted()) {
            this.chargeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("charge");
         }
      } else {
         this.chargeAnimation.stop();
         this.animationPlayer.stopAnimation("charge");
      }

      if (this.getChargeState() == IgnathosEntity.ChargeState.SLIDE.ordinal()) {
         if (!this.chargeSlideAnimation.isStarted()) {
            this.chargeSlideAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("charge_slide");
         }
      } else {
         this.chargeSlideAnimation.stop();
         this.animationPlayer.stopAnimation("charge_slide");
      }

      if (this.getChargeState() == IgnathosEntity.ChargeState.TURN.ordinal()) {
         if (!this.chargeTurnAnimation.isStarted()) {
            this.chargeTurnAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("charge_turn");
         }
      } else {
         this.chargeTurnAnimation.stop();
         this.animationPlayer.stopAnimation("charge_turn");
      }

      if (this.getChargeState() == IgnathosEntity.ChargeState.START.ordinal()) {
         if (!this.chargeStartAnimation.isStarted()) {
            this.chargeStartAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("charge_start");
         }
      } else {
         this.chargeStartAnimation.stop();
         this.animationPlayer.stopAnimation("charge_start");
      }

      if (this.wasChargeTurningLastTick && this.getChargeState() != IgnathosEntity.ChargeState.TURN.ordinal()) {
         this.chargeTurnEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("charge_turn_end");
      }

      this.wasChargeTurningLastTick = this.getChargeState() == IgnathosEntity.ChargeState.TURN.ordinal();
   }

   private void repositionAnimation() {
      if (this.getCurrentAbility() != IgnathosEntity.Ability.REPOSITION || this.getRepositionState() != IgnathosEntity.RepositionState.LEFT.ordinal()) {
         this.repositionLeftAnimation.stop();
         this.animationPlayer.stopAnimation("reposition_left");
      } else if (!this.repositionLeftAnimation.isStarted()) {
         this.repositionLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("reposition_left");
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.REPOSITION || this.getRepositionState() != IgnathosEntity.RepositionState.RIGHT.ordinal()) {
         this.repositionRightAnimation.stop();
         this.animationPlayer.stopAnimation("reposition_right");
      } else if (!this.repositionRightAnimation.isStarted()) {
         this.repositionRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("reposition_right");
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.REPOSITION || this.getRepositionState() != IgnathosEntity.RepositionState.FRONT.ordinal()) {
         this.repositionFrontAnimation.stop();
         this.animationPlayer.stopAnimation("reposition_front");
      } else if (!this.repositionFrontAnimation.isStarted()) {
         this.repositionFrontAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("reposition_front");
      }

      if (this.wasRepositioningLeftLastTick && this.getCurrentAbility() != IgnathosEntity.Ability.REPOSITION) {
         this.repositionLeftEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("reposition_left_end");
      }

      if (this.wasRepositioningRightLastTick && this.getCurrentAbility() != IgnathosEntity.Ability.REPOSITION) {
         this.repositionRightEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("reposition_right_end");
      }

      this.wasRepositioningLeftLastTick = this.getRepositionState() == IgnathosEntity.RepositionState.LEFT.ordinal();
      this.wasRepositioningRightLastTick = this.getRepositionState() == IgnathosEntity.RepositionState.RIGHT.ordinal()
         || this.getRepositionState() == IgnathosEntity.RepositionState.FRONT.ordinal();
   }

   private void spitAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.SPIT) {
         if (!this.spitAnimation.isStarted()) {
            this.spitAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("spit");
         }
      } else {
         this.spitAnimation.stop();
         this.animationPlayer.stopAnimation("spit");
      }
   }

   private void megaSpitAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.MEGA_SPIT) {
         if (!this.megaSpitAnimation.isStarted()) {
            this.megaSpitAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("mega_spit");
         }
      } else {
         this.megaSpitAnimation.stop();
         this.animationPlayer.stopAnimation("mega_spit");
      }
   }

   private void multiSpitAnimation() {
      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.START.ordinal()) {
         this.multiSpitStartAnimation.stop();
         this.animationPlayer.stopAnimation("multi_spit_start");
      } else if (!this.multiSpitStartAnimation.isStarted()) {
         this.multiSpitStartAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_start", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.FRONT.ordinal()) {
         this.multiSpitFrontAnimation.stop();
         this.animationPlayer.stopAnimation("multi_spit_front");
      } else if (!this.multiSpitFrontAnimation.isStarted()) {
         this.multiSpitFrontAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_front", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.FRONT2.ordinal()) {
         this.multiSpitFront2Animation.stop();
         this.animationPlayer.stopAnimation("multi_spit_front2");
      } else if (!this.multiSpitFront2Animation.isStarted()) {
         this.multiSpitFront2Animation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_front2", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.RIGHT.ordinal()) {
         this.multiSpitRightAnimation.stop();
         this.animationPlayer.stopAnimation("multi_spit_right");
      } else if (!this.multiSpitRightAnimation.isStarted()) {
         this.multiSpitRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_right", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.RIGHT2.ordinal()) {
         this.multiSpitRight2Animation.stop();
         this.animationPlayer.stopAnimation("multi_spit_right2");
      } else if (!this.multiSpitRight2Animation.isStarted()) {
         this.multiSpitRight2Animation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_right2", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.LEFT2.ordinal()) {
         this.multiSpitLeft2Animation.stop();
         this.animationPlayer.stopAnimation("multi_spit_left2");
      } else if (!this.multiSpitLeft2Animation.isStarted()) {
         this.multiSpitLeft2Animation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_left2", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.LEFT.ordinal()) {
         this.multiSpitLeftAnimation.stop();
         this.animationPlayer.stopAnimation("multi_spit_left");
      } else if (!this.multiSpitLeftAnimation.isStarted()) {
         this.multiSpitLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_left", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.END.ordinal()) {
         this.multiSpitEndAnimation.stop();
         this.animationPlayer.stopAnimation("multi_spit_end");
      } else if (!this.multiSpitEndAnimation.isStarted()) {
         this.multiSpitEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_end", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.MEGA_FRONT.ordinal()) {
         this.multiSpitMegaFrontAnimation.stop();
         this.animationPlayer.stopAnimation("multi_spit_mega_front");
      } else if (!this.multiSpitMegaFrontAnimation.isStarted()) {
         this.multiSpitMegaFrontAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_mega_front", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.MEGA_LEFT.ordinal()) {
         this.multiSpitMegaLeftAnimation.stop();
         this.animationPlayer.stopAnimation("multi_spit_mega_left");
      } else if (!this.multiSpitMegaLeftAnimation.isStarted()) {
         this.multiSpitMegaLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_mega_left", 1.0F);
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.MULTI_SPIT || this.getMultiSpitState() != IgnathosEntity.MultiSpitState.MEGA_RIGHT.ordinal()) {
         this.multiSpitMegaRightAnimation.stop();
         this.animationPlayer.stopAnimation("multi_spit_mega_right");
      } else if (!this.multiSpitMegaRightAnimation.isStarted()) {
         this.multiSpitMegaRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("multi_spit_mega_right", 1.0F);
      }
   }

   private void igniteAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.IGNITE) {
         if (!this.igniteAnimation.isStarted()) {
            this.igniteAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("ignite");
         }
      } else {
         this.igniteAnimation.stop();
         this.animationPlayer.stopAnimation("ignite");
      }
   }

   private void roarAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.ROAR) {
         if (!this.roarAnimation.isStarted()) {
            this.roarAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("roar");
         }
      } else {
         this.roarAnimation.stop();
         this.animationPlayer.stopAnimation("roar");
      }
   }

   private void swipeAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.RIGHT_SWIPE) {
         if (!this.rightSwipeAnimation.isStarted()) {
            this.rightSwipeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("right_swipe");
         }
      } else {
         this.rightSwipeAnimation.stop();
         this.animationPlayer.stopAnimation("right_swipe");
      }

      if (this.getCurrentAbility() == IgnathosEntity.Ability.LEFT_SWIPE) {
         if (!this.leftSwipeAnimation.isStarted()) {
            this.leftSwipeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("left_swipe");
         }
      } else {
         this.leftSwipeAnimation.stop();
         this.animationPlayer.stopAnimation("left_swipe");
      }
   }

   private void turnAnimation() {
      if (this.getTurnState() == IgnathosEntity.TurnState.LEFT.ordinal()) {
         if (!this.turnLeftAnimation.isStarted()) {
            this.turnLeftAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("turn_left");
         }
      } else {
         this.turnLeftAnimation.stop();
         this.animationPlayer.stopAnimation("turn_left");
      }

      if (this.getTurnState() == IgnathosEntity.TurnState.RIGHT.ordinal()) {
         if (!this.turnRightAnimation.isStarted()) {
            this.turnRightAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("turn_right");
         }
      } else {
         this.turnRightAnimation.stop();
         this.animationPlayer.stopAnimation("turn_right");
      }

      if (this.wasTurningLeftLastTick && this.getCurrentAbility() != IgnathosEntity.Ability.TURN) {
         this.turnLeftEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_left_end");
      }

      if (this.wasTurningRightLastTick && this.getCurrentAbility() != IgnathosEntity.Ability.TURN) {
         this.turnRightEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_right_end");
      }

      this.wasTurningLeftLastTick = this.getTurnState() == IgnathosEntity.TurnState.LEFT.ordinal();
      this.wasTurningRightLastTick = this.getTurnState() == IgnathosEntity.TurnState.RIGHT.ordinal();
   }

   private void dashAnimation() {
      if (this.getCurrentAbility() != IgnathosEntity.Ability.DASH || this.getDashState() != IgnathosEntity.DashState.LEFT.ordinal()) {
         this.dashLeftAnimation.stop();
         this.animationPlayer.stopAnimation("dash_left");
      } else if (!this.dashLeftAnimation.isStarted()) {
         this.dashLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("dash_left");
      }

      if (this.getCurrentAbility() != IgnathosEntity.Ability.DASH || this.getDashState() != IgnathosEntity.DashState.RIGHT.ordinal()) {
         this.dashRightAnimation.stop();
         this.animationPlayer.stopAnimation("dash_right");
      } else if (!this.dashRightAnimation.isStarted()) {
         this.dashRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("dash_right");
      }

      if (this.wasDashingRightLastTick && this.getCurrentAbility() != IgnathosEntity.Ability.DASH) {
         this.dashRightEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("dash_right_end");
      }

      if (this.wasDashingLeftLastTick && this.getCurrentAbility() != IgnathosEntity.Ability.DASH) {
         this.dashLeftEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("dash_left_end");
      }

      this.wasDashingLeftLastTick = this.getDashState() == IgnathosEntity.DashState.LEFT.ordinal();
      this.wasDashingRightLastTick = this.getDashState() == IgnathosEntity.DashState.RIGHT.ordinal();
   }

   private void legSwipesAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.LEG_SWIPES) {
         if (!this.legSwipesAnimation.isStarted()) {
            this.legSwipesAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("leg_swipes");
         }
      } else {
         this.legSwipesAnimation.stop();
         this.animationPlayer.stopAnimation("leg_swipes");
      }
   }

   private void stompAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.STOMP) {
         if (!this.stompAnimation.isStarted()) {
            this.stompAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("stomp");
         }
      } else {
         this.stompAnimation.stop();
         this.animationPlayer.stopAnimation("stomp");
      }
   }

   private void biteAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.BITE) {
         if (!this.biteAnimation.isStarted()) {
            this.biteAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("bite");
         }
      } else {
         this.biteAnimation.stop();
         this.animationPlayer.stopAnimation("bite");
      }
   }

   private void tailSwipeAnimation() {
      if (this.getCurrentAbility() == IgnathosEntity.Ability.TAIL_SWIPE) {
         if (!this.tailSwipeAnimation.isStarted()) {
            this.tailSwipeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tail_swipe");
         }
      } else {
         this.tailSwipeAnimation.stop();
         this.animationPlayer.stopAnimation("tail_swipe");
      }
   }

   private void fuelAnimation() {
      if (this.getFuelState() == IgnathosEntity.FuelState.LOOK.ordinal()) {
         if (!this.fuelLookAnimation.isStarted()) {
            this.fuelLookAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("fuel_look");
         }
      } else {
         this.fuelLookAnimation.stop();
         this.animationPlayer.stopAnimation("fuel_look");
      }

      if (this.getFuelState() == IgnathosEntity.FuelState.EAT.ordinal()) {
         if (!this.fuelEatAnimation.isStarted()) {
            this.fuelEatAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("fuel_eat");
         }
      } else {
         this.fuelEatAnimation.stop();
         this.animationPlayer.stopAnimation("fuel_eat");
      }

      if (this.getFuelState() == IgnathosEntity.FuelState.HEIGHT1.ordinal()) {
         if (!this.fuelHeight1Animation.isStarted()) {
            this.fuelHeight1Animation.start(this.tickCount);
            this.animationPlayer.playAnimation("fuel_height1");
         }
      } else {
         this.fuelHeight1Animation.stop();
         this.animationPlayer.stopAnimation("fuel_height1");
      }

      if (this.getFuelState() == IgnathosEntity.FuelState.HEIGHT2.ordinal()) {
         if (!this.fuelHeight2Animation.isStarted()) {
            this.fuelHeight2Animation.start(this.tickCount);
            this.animationPlayer.playAnimation("fuel_height2");
         }
      } else {
         this.fuelHeight2Animation.stop();
         this.animationPlayer.stopAnimation("fuel_height2");
      }

      if (this.getFuelState() == IgnathosEntity.FuelState.HEIGHT0.ordinal()) {
         if (!this.fuelHeight0Animation.isStarted()) {
            this.fuelHeight0Animation.start(this.tickCount);
            this.animationPlayer.playAnimation("fuel_height0");
         }
      } else {
         this.fuelHeight0Animation.stop();
         this.animationPlayer.stopAnimation("fuel_height0");
      }
   }

   public IgnathosEntity.Ability getNoneAbility() {
      return IgnathosEntity.Ability.NONE;
   }

   public IgnathosEntity.StaggerState getNoneStagger() {
      return IgnathosEntity.StaggerState.NONE;
   }

   @Override
   public void setStaggerForFlash() {
      this.handleStagger(this.damageSources().magic());
   }

   @Override
   public void setToppleForFlashIfAerial() {
   }

   @Override
   public boolean isFlashable() {
      return true;
   }

   @Override
   protected void registerServerAnimations() {
      this.animationPlayer.registerAnimation("left_swipe", IgnathosServerAnimations.left_swipe);
      this.animationPlayer.registerAnimation("right_swipe", IgnathosServerAnimations.swipe);
      this.animationPlayer.registerAnimation("stomp", IgnathosServerAnimations.stomp);
      this.animationPlayer.registerAnimation("turn_left", IgnathosServerAnimations.turn_left);
      this.animationPlayer.registerAnimation("turn_right", IgnathosServerAnimations.turn_right);
      this.animationPlayer.registerAnimation("pivot_left", IgnathosServerAnimations.turn_left);
      this.animationPlayer.registerAnimation("pivot_right", IgnathosServerAnimations.turn_right);
      this.animationPlayer.registerAnimation("turn_left_end", IgnathosServerAnimations.turn_left_end);
      this.animationPlayer.registerAnimation("turn_right_end", IgnathosServerAnimations.turn_right_end);
      this.animationPlayer.registerAnimation("dash_left", IgnathosServerAnimations.dash_left);
      this.animationPlayer.registerAnimation("dash_right", IgnathosServerAnimations.dash_right);
      this.animationPlayer.registerAnimation("dash_right_end", IgnathosServerAnimations.dash_right_end);
      this.animationPlayer.registerAnimation("dash_left_end", IgnathosServerAnimations.dash_left_end);
      this.animationPlayer.registerAnimation("leg_swipes", IgnathosServerAnimations.leg_swipes);
      this.animationPlayer.registerAnimation("bite", IgnathosServerAnimations.bite);
      this.animationPlayer.registerAnimation("tail_swipe", IgnathosServerAnimations.tailswipe);
      this.animationPlayer.registerAnimation("fuel_height1", IgnathosServerAnimations.fuel_height1);
      this.animationPlayer.registerAnimation("fuel_eat", IgnathosServerAnimations.fuel_eat);
      this.animationPlayer.registerAnimation("fuel_look", IgnathosServerAnimations.fuel_look);
      this.animationPlayer.registerAnimation("fuel_height2", IgnathosServerAnimations.fuel_height2);
      this.animationPlayer.registerAnimation("fuel_height0", IgnathosServerAnimations.fuel_height0);
      this.animationPlayer.registerAnimation("roar", IgnathosServerAnimations.roar);
      this.animationPlayer.registerAnimation("ignite", IgnathosServerAnimations.ignite);
      this.animationPlayer.registerAnimation("spit", IgnathosServerAnimations.spit);
      this.animationPlayer.registerAnimation("mega_spit", IgnathosServerAnimations.mega_spit);
      this.animationPlayer.registerAnimation("charge", IgnathosServerAnimations.charge);
      this.animationPlayer.registerAnimation("charge_slide", IgnathosServerAnimations.charge_slide);
      this.animationPlayer.registerAnimation("reposition_left", IgnathosServerAnimations.reposition_left);
      this.animationPlayer.registerAnimation("reposition_right", IgnathosServerAnimations.reposition_right);
      this.animationPlayer.registerAnimation("reposition_front", IgnathosServerAnimations.reposition_front);
      this.animationPlayer.registerAnimation("reposition_right_end", IgnathosServerAnimations.reposition_rightend);
      this.animationPlayer.registerAnimation("reposition_left_end", IgnathosServerAnimations.reposition_leftend);
      this.animationPlayer.registerAnimation("multi_spit_start", IgnathosServerAnimations.multi_spit_start);
      this.animationPlayer.registerAnimation("multi_spit_end", IgnathosServerAnimations.multi_spit_end);
      this.animationPlayer.registerAnimation("multi_spit_right", IgnathosServerAnimations.multi_spit_right);
      this.animationPlayer.registerAnimation("multi_spit_mega_front", IgnathosServerAnimations.multi_spit_mega_front);
      this.animationPlayer.registerAnimation("multi_spit_mega_left", IgnathosServerAnimations.multi_spit_mega_left);
      this.animationPlayer.registerAnimation("multi_spit_mega_right", IgnathosServerAnimations.multi_spit_mega_right);
      this.animationPlayer.registerAnimation("multi_spit_left", IgnathosServerAnimations.multi_spit_left);
      this.animationPlayer.registerAnimation("multi_spit_front", IgnathosServerAnimations.multi_spit_front);
      this.animationPlayer.registerAnimation("multi_spit_front2", IgnathosServerAnimations.multi_spit_front);
      this.animationPlayer.registerAnimation("multi_spit_left2", IgnathosServerAnimations.multi_spit_left);
      this.animationPlayer.registerAnimation("multi_spit_right2", IgnathosServerAnimations.multi_spit_right);
      this.animationPlayer.registerAnimation("enrage", IgnathosServerAnimations.enrage);
      this.animationPlayer.registerAnimation("peck_still", IgnathosServerAnimations.peck_still);
      this.animationPlayer.registerAnimation("peck_leap", IgnathosServerAnimations.peck_leap);
      this.animationPlayer.registerAnimation("peck_big", IgnathosServerAnimations.peck_big);
      this.animationPlayer.registerAnimation("peck_end", IgnathosServerAnimations.peck_end);
      this.animationPlayer.registerAnimation("stagger", IgnathosServerAnimations.stagger);
      this.animationPlayer.registerAnimation("topple", IgnathosServerAnimations.topple);
      this.animationPlayer.registerAnimation("tail_cut", IgnathosServerAnimations.tail_cut);
      this.animationPlayer.registerAnimation("right_claw_break", IgnathosServerAnimations.right_claw_break);
      this.animationPlayer.registerAnimation("left_claw_break", IgnathosServerAnimations.left_claw_break);
      this.animationPlayer.registerAnimation("charge_turn", IgnathosServerAnimations.charge_turn);
      this.animationPlayer.registerAnimation("charge_turn_end", IgnathosServerAnimations.charge_turn_end);
      this.animationPlayer.registerAnimation("charge_start", IgnathosServerAnimations.charge_start);
      this.animationPlayer.registerAnimation("idle", IgnathosServerAnimations.idle);
   }

   @Nullable
   public AgeableMob getBreedOffspring(ServerLevel serverLevel, AgeableMob ageableMob) {
      return null;
   }

   public boolean isRunning() {
      return (Boolean)this.entityData.get(RUNNING);
   }

   public void setRunning(boolean running) {
      this.entityData.set(RUNNING, running);
   }

   public boolean hasFuel() {
      return (Boolean)this.entityData.get(HAS_FUEL);
   }

   public void setHasFuel(boolean hasFuel) {
      this.entityData.set(HAS_FUEL, hasFuel);
      this.fuelDuration = hasFuel ? 1000 : 0;
   }

   public int getTurnState() {
      return (Integer)this.entityData.get(TURN_STATE);
   }

   public void setTurnState(int state) {
      this.entityData.set(TURN_STATE, state);
   }

   public int getDashState() {
      return (Integer)this.entityData.get(DASH_STATE);
   }

   public int getChargeState() {
      return (Integer)this.entityData.get(CHARGE_STATE);
   }

   public void setChargeState(int state) {
      this.entityData.set(CHARGE_STATE, state);
   }

   public void setDashState(int state) {
      this.entityData.set(DASH_STATE, state);
   }

   public int getFuelState() {
      return (Integer)this.entityData.get(FUEL_STATE);
   }

   public void setFuelState(int state) {
      this.entityData.set(FUEL_STATE, state);
   }

   public float getRunGradient() {
      return this.runGradient;
   }

   public void setHeldBlock(BlockState state) {
      this.entityData.set(HELD_BLOCK, Optional.of(state));
   }

   public BlockState getHeldBlockState() {
      return (BlockState)((Optional)this.entityData.get(HELD_BLOCK)).orElse(null);
   }

   public int getRepositionState() {
      return (Integer)this.entityData.get(REPOSITION_STATE);
   }

   public void setRepositionState(int state) {
      this.entityData.set(REPOSITION_STATE, state);
   }

   public int getMultiSpitState() {
      return (Integer)this.entityData.get(MULTI_SPIT_STATE);
   }

   public void setMultiSpitState(int state) {
      this.entityData.set(MULTI_SPIT_STATE, state);
   }

   public int getPeckState() {
      return (Integer)this.entityData.get(PECK_STATE);
   }

   public void setPeckState(int state) {
      this.entityData.set(PECK_STATE, state);
   }

   public boolean wantsToIgnite() {
      return this.wantsToIgnite;
   }

   public void setWantsToIgnite(boolean wantsToIgnite) {
      this.wantsToIgnite = wantsToIgnite;
   }

   public boolean isTailCut() {
      return (Boolean)this.entityData.get(TAIL_CUT);
   }

   public void setTailCut(boolean tailCut) {
      this.entityData.set(TAIL_CUT, tailCut);
   }

   public boolean isRightClawBroken() {
      return (Boolean)this.entityData.get(RIGHT_CLAW_BREAK);
   }

   public void setRightClawBroken(boolean broken) {
      this.entityData.set(RIGHT_CLAW_BREAK, broken);
   }

   public boolean isLeftClawBroken() {
      return (Boolean)this.entityData.get(LEFT_CLAW_BREAK);
   }

   public void setLeftClawBroken(boolean broken) {
      this.entityData.set(LEFT_CLAW_BREAK, broken);
   }

   public boolean isTailPart(IgnathosPartEntity part) {
      return part == this.tail1 || part == this.tail2 || part == this.tail3 || part == this.tail4 || part == this.tail5 || part == this.tail6;
   }

   public void activateTailParts() {
      for (IgnathosPartEntity part : this.parts) {
         if (this.isTailPart(part)) {
            this.addActiveDamagePart(part);
         }
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag pCompound) {
      pCompound.putBoolean("IsTailCut", this.isTailCut());
      pCompound.putBoolean("IsRightClawBroken", this.isRightClawBroken());
      pCompound.putBoolean("IsLeftClawBroken", this.isLeftClawBroken());
      super.addAdditionalSaveData(pCompound);
   }

   @Override
   public void readAdditionalSaveData(CompoundTag pCompound) {
      this.setTailCut(pCompound.getBoolean("IsTailCut"));
      this.setRightClawBroken(pCompound.getBoolean("IsRightClawBroken"));
      this.setLeftClawBroken(pCompound.getBoolean("IsLeftClawBroken"));
      super.readAdditionalSaveData(pCompound);
   }

   @Override
   public boolean checkAndStartNavPivot(float targetYaw) {
      if (this.isAttacking() && this.getCurrentAbility() != IgnathosEntity.Ability.FUEL) {
         return false;
      } else if ((Boolean)this.entityData.get(IS_NAV_PIVOTING)) {
         return true;
      } else {
         float currentYaw = this.getYRot();
         float yawDiff = Mth.wrapDegrees(targetYaw - currentYaw);
         if (Math.abs(yawDiff) > 80.0F) {
            this.entityData.set(IS_NAV_PIVOTING, true);
            this.entityData.set(NAV_PIVOT_TICKS, 12);
            this.entityData.set(NAV_PIVOT_START_YAW, currentYaw);
            this.entityData.set(NAV_PIVOT_TARGET_YAW, currentYaw + yawDiff);
            this.entityData.set(NAV_PIVOT_DIRECTION, yawDiff > 0.0F);
            this.navPivotTurnDelay = 2;
            return true;
         } else {
            return false;
         }
      }
   }

   private void tickNavPivotBothSides() {
      if (!this.wasNavPivotingLastTick && (Boolean)this.entityData.get(IS_NAV_PIVOTING)) {
         boolean right = (Boolean)this.entityData.get(NAV_PIVOT_DIRECTION);
         if (!right) {
            this.pivotLeftAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("pivot_left");
         } else {
            this.pivotRightAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("pivot_right");
         }
      }

      this.wasNavPivotingLastTick = (Boolean)this.entityData.get(IS_NAV_PIVOTING);
      if ((Boolean)this.entityData.get(IS_NAV_PIVOTING)) {
         if (this.navPivotTurnDelay > 0) {
            this.navPivotTurnDelay--;
         } else {
            int ticksRemaining = (Integer)this.entityData.get(NAV_PIVOT_TICKS);
            if (ticksRemaining > 0) {
               this.entityData.set(NAV_PIVOT_TICKS, ticksRemaining - 1);
               float progress = 1.0F - (float)(ticksRemaining - 1) / 12.0F;
               float smoothProgress = progress * progress * (3.0F - 2.0F * progress);
               float startYaw = (Float)this.entityData.get(NAV_PIVOT_START_YAW);
               float targetYaw = (Float)this.entityData.get(NAV_PIVOT_TARGET_YAW);
               float newYaw = Mth.lerp(smoothProgress, startYaw, targetYaw);
               this.yRotO = this.getYRot();
               this.yBodyRotO = this.yBodyRot;
               this.yHeadRotO = this.yHeadRot;
               this.setYRot(newYaw);
               this.yBodyRot = newYaw;
               this.yHeadRot = newYaw;
               this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            } else if (!this.level().isClientSide) {
               this.entityData.set(IS_NAV_PIVOTING, false);
            }
         }
      }
   }

   public static enum Ability implements IMonsterAbilities<IgnathosEntity.Ability> {
      NONE,
      RIGHT_SWIPE,
      LEFT_SWIPE,
      TURN,
      DASH,
      STOMP,
      LEG_SWIPES,
      BITE,
      TAIL_SWIPE,
      FUEL,
      ROAR,
      IGNITE,
      SPIT,
      CHARGE,
      REPOSITION,
      MULTI_SPIT,
      MEGA_SPIT,
      ENRAGE,
      PECK,
      STAGGER;

      @Override
      public int getOrdinal() {
         return this.ordinal();
      }

      public IgnathosEntity.Ability getNone() {
         return NONE;
      }
   }

   public static enum ChargeState {
      NONE,
      CHARGE,
      SLIDE,
      TURN,
      START;
   }

   public static enum DashState {
      NONE,
      LEFT,
      RIGHT;
   }

   public static enum FuelState {
      NONE,
      LOOK,
      HEIGHT0,
      HEIGHT1,
      HEIGHT2,
      EAT;
   }

   public static enum MultiSpitState {
      NONE,
      START,
      FRONT,
      FRONT2,
      LEFT,
      LEFT2,
      RIGHT,
      RIGHT2,
      END,
      MEGA_FRONT,
      MEGA_LEFT,
      MEGA_RIGHT;
   }

   public static enum PeckState {
      NONE,
      STILL,
      LEAP,
      BIG,
      END;
   }

   public static enum RepositionState {
      NONE,
      LEFT,
      RIGHT,
      FRONT;
   }

   public static enum StaggerState implements IMonsterStaggers<IgnathosEntity.StaggerState> {
      NONE,
      STAGGER,
      TOPPLE,
      TAIL_CUT,
      RIGHT_STAGGER,
      LEFT_STAGGER,
      LEFT_FLINCH,
      RIGHT_FLINCH,
      FRONT_FLINCH,
      BODY_FLINCH;
   }

   public static enum TurnState {
      NONE,
      LEFT,
      RIGHT;
   }
}
