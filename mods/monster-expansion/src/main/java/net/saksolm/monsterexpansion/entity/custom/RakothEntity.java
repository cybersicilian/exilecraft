package net.saksolm.monsterexpansion.entity.custom;

import com.google.common.collect.ImmutableMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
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
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.config.ModConfig;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorStatus;
import net.saksolm.monsterexpansion.entity.ai.behavior.custom.RakothGroundBehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothBodyFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothChargeGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothEnrageGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothFrontFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothHeadSwipeGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothLeftFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothLeftStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothRightFlinchGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothRightStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothRoarGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothRollGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothSlamGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothSlideGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothSmashGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothSpinGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothTailCutGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothTailSlamGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothTailSweepGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothTailswipeGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothTemperGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothToppleGoal;
import net.saksolm.monsterexpansion.entity.ai.rakoth.RakothTurnGoal;
import net.saksolm.monsterexpansion.entity.animations.RakothAnimationState;
import net.saksolm.monsterexpansion.entity.animations.RakothServerAnimations;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class RakothEntity extends AbstractLargeMonster<RakothEntity.Ability, RakothEntity.StaggerState> {
   public static final double BASE_MAX_HEALTH = 750.0;
   public static final double BASE_ATTACK_DAMAGE = 15.0;
   private final RakothAnimationState rakothAnimationState;
   private static final Map<String, String> RAKOTH_HIERARCHY = ImmutableMap.<String, String>builder()
      .put("torso", "Rakoth")
      .put("upper", "torso")
      .put("neck1", "upper")
      .put("neck2", "neck1")
      .put("neck3", "neck2")
      .put("head", "neck3")
      .put("jaw", "head")
      .put("left_arm", "upper")
      .put("left_forearm", "left_arm")
      .put("left_hand", "left_forearm")
      .put("left_finger1", "left_hand")
      .put("left_finger2", "left_hand")
      .put("left_finger3", "left_hand")
      .put("right_arm", "upper")
      .put("right_forearm", "right_arm")
      .put("right_hand", "right_forearm")
      .put("right_finger1", "right_hand")
      .put("right_finger2", "right_hand")
      .put("right_finger3", "right_hand")
      .put("lower", "torso")
      .put("hip", "lower")
      .put("tail1", "hip")
      .put("tail1_anchor", "tail1")
      .put("tail2", "tail1")
      .put("tail2_anchor", "tail2")
      .put("tail3", "tail2")
      .put("tail3_anchor", "tail3")
      .put("tail4", "tail3")
      .put("tail4_anchor", "tail4")
      .put("tail5", "tail4")
      .put("tail5_anchor", "tail5")
      .put("tail6", "tail5")
      .put("tail6_anchor", "tail6")
      .put("tail7", "tail6")
      .put("tail7_anchor", "tail7")
      .put("tail8", "tail7")
      .put("tail8_anchor", "tail8")
      .put("left_leg", "hip")
      .put("left_knee", "left_leg")
      .put("left_foot", "left_knee")
      .put("left_toe1", "left_foot")
      .put("left_toe2", "left_foot")
      .put("left_toe3", "left_foot")
      .put("right_leg", "hip")
      .put("right_knee", "right_leg")
      .put("right_foot", "right_knee")
      .put("right_toe1", "right_foot")
      .put("right_toe2", "right_foot")
      .put("right_toe3", "right_foot")
      .build();
   private static final Map<String, Vec3> RAKOTH_DEFAULT_OFFSETS = ImmutableMap.<String, Vec3>builder()
      .put("torso", new Vec3(0.0, 3.0, -1.875))
      .put("upper", new Vec3(0.0, 0.45, 0.975))
      .put("neck1", new Vec3(0.0, 0.0, -1.65))
      .put("neck2", new Vec3(0.0, 0.0, -1.65))
      .put("neck3", new Vec3(0.0, -0.075, -1.425))
      .put("head", new Vec3(0.0, -0.15, -0.975))
      .put("jaw", new Vec3(0.0, -0.74975, -0.0318625))
      .put("left_arm", new Vec3(-0.975, -1.9038, -1.8235))
      .put("left_forearm", new Vec3(-0.075, -0.751425, 0.4923125))
      .put("left_hand", new Vec3(0.1125, -1.2262875, -0.0629125))
      .put("left_finger1", new Vec3(0.0, -0.24375, -0.45375))
      .put("left_finger2", new Vec3(-0.196425, -0.24375, 0.2400375))
      .put("left_finger3", new Vec3(0.196425, -0.24375, 0.2400375))
      .put("right_arm", new Vec3(0.975, -1.9038, -1.8235))
      .put("right_forearm", new Vec3(0.075, -0.751425, -0.1076875))
      .put("right_hand", new Vec3(-0.1125, -1.2262875, -0.0629125))
      .put("right_finger1", new Vec3(0.0, -0.24375, -0.45375))
      .put("right_finger2", new Vec3(0.196425, -0.24375, 0.2400375))
      .put("right_finger3", new Vec3(-0.196425, -0.24375, 0.2400375))
      .put("lower", new Vec3(0.0, 0.45, 0.975))
      .put("hip", new Vec3(0.0, -0.075, 1.65))
      .put("tail1", new Vec3(0.0, -0.075, 1.65))
      .put("tail1_anchor", new Vec3(0.0, -1.05, 0.825))
      .put("tail2", new Vec3(0.0, -0.15, 1.65))
      .put("tail2_anchor", new Vec3(0.0, -0.75, 0.825))
      .put("tail3", new Vec3(0.0, 0.0, 1.65))
      .put("tail3_anchor", new Vec3(0.0, -0.525, 0.825))
      .put("tail4", new Vec3(0.0, 0.0, 1.65))
      .put("tail4_anchor", new Vec3(0.0, -0.45, 0.825))
      .put("tail5", new Vec3(0.0, -0.15, 1.65))
      .put("tail5_anchor", new Vec3(0.0, -0.3, 0.825))
      .put("tail6", new Vec3(0.0, 0.0, 1.65))
      .put("tail6_anchor", new Vec3(0.0, -0.225, 0.75))
      .put("tail7", new Vec3(0.0, 0.0, 1.65))
      .put("tail7_anchor", new Vec3(0.0, -0.15, 0.825))
      .put("tail8", new Vec3(0.0, 0.286525, 1.6249375))
      .put("tail8_anchor", new Vec3(0.0, -0.15, 0.825))
      .put("left_leg", new Vec3(-0.975, -2.01619375, 1.8431625))
      .put("left_knee", new Vec3(-0.075, -1.18158125, -0.1140875))
      .put("left_foot", new Vec3(0.1125, -1.02395, 0.042425))
      .put("left_toe1", new Vec3(0.0, -0.24375, 0.60375))
      .put("left_toe2", new Vec3(-0.196425, -0.24375, -0.0900375))
      .put("left_toe3", new Vec3(0.196425, -0.24375, -0.0900375))
      .put("right_leg", new Vec3(0.975, -2.01619375, 1.8431625))
      .put("right_knee", new Vec3(0.075, -1.18158125, -0.1140875))
      .put("right_foot", new Vec3(-0.1125, -1.02395, 0.042425))
      .put("right_toe1", new Vec3(0.0, -0.24375, 0.60375))
      .put("right_toe2", new Vec3(0.196425, -0.24375, -0.0900375))
      .put("right_toe3", new Vec3(-0.196425, -0.24375, -0.0900375))
      .build();
   private static final Map<String, Vec3> RAKOTH_DEFAULT_ROTATIONS = ImmutableMap.<String, Vec3>builder()
      .put("upper", new Vec3(0.2618F, 0.0, 0.0))
      .put("neck1", new Vec3(0.1745F, 0.0, 0.0))
      .put("neck2", new Vec3(0.1745F, 0.0, 0.0))
      .put("neck3", new Vec3(0.0873F, 0.0, 0.0))
      .put("head", new Vec3(0.0436F, 0.0, 0.0))
      .put("jaw", new Vec3(0.0873F, 0.0, 0.0))
      .put("left_arm", new Vec3(0.5236F, 0.0, 0.0))
      .put("left_forearm", new Vec3(-1.4835F, 0.0, 0.0))
      .put("left_hand", new Vec3(0.6981F, 0.0, 0.0))
      .put("left_finger1", new Vec3(0.0, 0.0, 0.0))
      .put("left_finger2", new Vec3(0.0, -0.3054F, 0.0))
      .put("left_finger3", new Vec3(0.0, 0.3054F, 0.0))
      .put("right_arm", new Vec3(0.5236F, 0.0, 0.0))
      .put("right_forearm", new Vec3(-1.4835F, 0.0, 0.0))
      .put("right_hand", new Vec3(0.6981F, 0.0, 0.0))
      .put("right_finger1", new Vec3(0.0, 0.0, 0.0))
      .put("right_finger2", new Vec3(0.0, 0.3054F, 0.0))
      .put("right_finger3", new Vec3(0.0, -0.3054F, 0.0))
      .put("hip", new Vec3(-0.0436F, 0.0, 0.0))
      .put("tail1", new Vec3(-0.1309F, 0.0, 0.0))
      .put("tail1_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail2", new Vec3(-0.1309F, 0.0, 0.0))
      .put("tail2_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail3", new Vec3(0.0, 0.0, 0.0))
      .put("tail3_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail4", new Vec3(0.0436F, 0.0, 0.0))
      .put("tail4_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail5", new Vec3(0.0873F, 0.0, 0.0))
      .put("tail5_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail6", new Vec3(0.1745F, 0.0, 0.0))
      .put("tail6_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail7", new Vec3(0.1745F, 0.0, 0.0))
      .put("tail7_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("tail8", new Vec3(0.3927F, 0.0, 0.0))
      .put("tail8_anchor", new Vec3(0.0, 0.0, 0.0))
      .put("left_leg", new Vec3(-0.829F, 0.0, 0.0))
      .put("left_knee", new Vec3(1.6581F, 0.0, 0.0))
      .put("left_foot", new Vec3(-0.7854F, 0.0, 0.0))
      .put("left_toe1", new Vec3(0.0, 0.0, 0.0))
      .put("left_toe2", new Vec3(0.0, -0.3054F, 0.0))
      .put("left_toe3", new Vec3(0.0, 0.3054F, 0.0))
      .put("right_leg", new Vec3(-0.829F, 0.0, 0.0))
      .put("right_knee", new Vec3(1.6581F, 0.0, 0.0))
      .put("right_foot", new Vec3(-0.7854F, 0.0, 0.0))
      .put("right_toe1", new Vec3(0.0, 0.0, 0.0))
      .put("right_toe2", new Vec3(0.0, 0.3054F, 0.0))
      .put("right_toe3", new Vec3(0.0, -0.3054F, 0.0))
      .build();
   private final RakothPartEntity[] parts;
   public final RakothPartEntity head;
   public final RakothPartEntity right_claw;
   public final RakothPartEntity left_claw;
   public final RakothPartEntity tail1;
   public final RakothPartEntity tail2;
   public final RakothPartEntity tail3;
   public final RakothPartEntity tail4;
   public final RakothPartEntity tail5;
   public final RakothPartEntity tail6;
   public final RakothPartEntity tail7;
   public final RakothPartEntity tail8;
   private int pathUpdateCooldown = 0;
   private static final double PATH_RECOMPUTE_DISTANCE_SQ = 9.0;
   public LivingEntity turnTarget;
   private boolean wasTurningLeftLastTick = false;
   private boolean wasTurningRightLastTick = false;
   private boolean wasSmashingLastTick = false;
   public final AnimationState smashAnimation = new AnimationState();
   public final AnimationState slideAnimation = new AnimationState();
   public final AnimationState rightSlamAnimation = new AnimationState();
   public final AnimationState frontSlamAnimation = new AnimationState();
   public final AnimationState leftSlamAnimation = new AnimationState();
   public final AnimationState tailswipeAnimation = new AnimationState();
   public final AnimationState tailSlamAnimation = new AnimationState();
   public final AnimationState tailSweepAnimation = new AnimationState();
   public final AnimationState rollStartAnimation = new AnimationState();
   public final AnimationState rollAnimation = new AnimationState();
   public final AnimationState rollEndAnimation = new AnimationState();
   public final AnimationState enrageAnimation = new AnimationState();
   public final AnimationState turnRightAnimation = new AnimationState();
   public final AnimationState turnLeftAnimation = new AnimationState();
   public final AnimationState turnRightEndAnimation = new AnimationState();
   public final AnimationState turnLeftEndAnimation = new AnimationState();
   public final AnimationState chargeAnimation = new AnimationState();
   public final AnimationState temperAnimation = new AnimationState();
   public final AnimationState spinAnimation = new AnimationState();
   public final AnimationState staggerAnimation = new AnimationState();
   public final AnimationState toppleAnimation = new AnimationState();
   public final AnimationState tailCutAnimation = new AnimationState();
   public final AnimationState rightClawBreakAnimation = new AnimationState();
   public final AnimationState leftClawBreakAnimation = new AnimationState();
   public final AnimationState headSwipeAnimation = new AnimationState();
   public final AnimationState enragedHeadSwipeAnimation = new AnimationState();
   public final AnimationState smashEndAnimation = new AnimationState();
   public final AnimationState roarAnimation = new AnimationState();
   public final AnimationState idleAnimation = new AnimationState();
   public final AnimationState frontFlinchAnimation = new AnimationState();
   public final AnimationState leftFlinchAnimation = new AnimationState();
   public final AnimationState rightFlinchAnimation = new AnimationState();
   public final AnimationState bodyFlinchAnimation = new AnimationState();
   public final AnimationState chargeEndAnimation = new AnimationState();
   private int lastRoar = -1000;
   private int lastTemper = -1000;
   private int lastCharge = -1000;
   private int lastTurn = -1000;
   private int lastRoll = -1000;
   private int lastTailSweep = -1000;
   private int lastTailswipe = -1000;
   private int lastTailSlam = -1000;
   private int lastSmash = -1000;
   private int lastSlide = -1000;
   private int lastSlam = -1000;
   private int lastSpin = -1000;
   private int lastHeadSwipe = -1000;
   private final int SMASH_COOLDOWN = 100;
   private final int SLIDE_COOLDOWN = 100;
   private final int SLAM_COOLDOWN = 100;
   private final int TAILSWIPE_COOLDOWN = 500;
   private final int TAIL_SLAM_COOLDOWN = 500;
   private final int TAIL_SWEEP_COOLDOWN = 100;
   private final int ROLL_COOLDOWN = 1500;
   private final int TURN_COOLDOWN = 100;
   private final int CHARGE_COOLDOWN = 700;
   private final int TEMPER_COOLDOWN = 700;
   private final int SPIN_COOLDOWN = 700;
   private final int HEAD_SWIPE_COOLDOWN = 100;
   private final int ROAR_COOLDOWN = 2000;
   private RakothGroundBehaviorTree groundBehaviorTree;
   private static final EntityDataAccessor<Integer> SLAM_STATE = SynchedEntityData.defineId(RakothEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> ROLL_STATE = SynchedEntityData.defineId(RakothEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> TURN_STATE = SynchedEntityData.defineId(RakothEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> CHARGE_STATE = SynchedEntityData.defineId(RakothEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> TAIL_CUT = SynchedEntityData.defineId(RakothEntity.class, EntityDataSerializers.BOOLEAN);

   public RakothEntity(EntityType<? extends AbstractLargeMonster<RakothEntity.Ability, RakothEntity.StaggerState>> pEntityType, Level pLevel) {
      super(pEntityType, pLevel, RakothEntity.Ability.class, RakothEntity.StaggerState.class);
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(750.0 * (Double)ModConfig.SERVER.RAKOTH.MAX_HEALTH.get() * (Double)ModConfig.SERVER.GENERAL.MAX_HEALTH.get());
      this.getAttribute(Attributes.ATTACK_DAMAGE)
         .setBaseValue(15.0 * (Double)ModConfig.SERVER.RAKOTH.ATTACK_DAMAGE.get() * (Double)ModConfig.SERVER.GENERAL.ATTACK_DAMAGE.get());
      this.setHealth(this.getMaxHealth());
      this.head = new RakothPartEntity(this, 2.0F, 2.0F);
      this.right_claw = new RakothPartEntity(this, 2.0F, 2.0F);
      this.left_claw = new RakothPartEntity(this, 2.0F, 2.0F);
      this.tail1 = new RakothPartEntity(this, 2.0F, 2.0F);
      this.tail2 = new RakothPartEntity(this, 2.0F, 2.0F);
      this.tail3 = new RakothPartEntity(this, 2.0F, 2.0F);
      this.tail4 = new RakothPartEntity(this, 2.0F, 2.0F);
      this.tail5 = new RakothPartEntity(this, 2.0F, 2.0F);
      this.tail6 = new RakothPartEntity(this, 2.0F, 2.0F);
      this.tail7 = new RakothPartEntity(this, 2.0F, 2.0F);
      this.tail8 = new RakothPartEntity(this, 2.0F, 2.0F);
      this.parts = new RakothPartEntity[]{
         this.head, this.tail1, this.tail2, this.tail3, this.tail4, this.tail5, this.tail6, this.tail7, this.tail8, this.right_claw, this.left_claw
      };
      this.groundBehaviorTree = new RakothGroundBehaviorTree();
      this.registerBreakablePart("head_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("head_break", this.getMaxHealth() * 0.4F);
      this.registerBreakablePart("tail", this.getMaxHealth() * 2.0F / 5.0F);
      this.registerBreakablePart("right_claw", this.getMaxHealth() * 0.4F);
      this.registerBreakablePart("left_claw", this.getMaxHealth() * 0.4F);
      this.registerBreakablePart("right_claw_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("left_claw_stagger", this.getStaggerPartBaseHealth());
      this.registerBreakablePart("body", this.getFlinchPartBaseHealth());
      this.registerBreakablePart("head_flinch", this.getFlinchPartBaseHealth());
      this.registerBreakablePart("right_claw_flinch", this.getFlinchPartBaseHealth());
      this.registerBreakablePart("left_claw_flinch", this.getFlinchPartBaseHealth());
      this.registerRawHitzone("body", DamageTypes.WeaponType.SLASHING, 0.25F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.BLUNT, 0.25F);
      this.registerRawHitzone("body", DamageTypes.WeaponType.PIERCING, 0.25F);
      this.registerElementalHitzone("body", DamageTypes.ElementType.ICE, 0.25F);
      this.registerElementalHitzone("body", DamageTypes.ElementType.FIRE, 0.05F);
      this.registerRawHitzone("right_claw", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_claw", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("right_claw", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("right_claw", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("right_claw", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("right_claw_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_claw_flinch", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("right_claw_flinch", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("right_claw_flinch", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("right_claw_flinch", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("left_claw", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_claw", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("left_claw", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("left_claw", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("left_claw", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("left_claw_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_claw_flinch", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("left_claw_flinch", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("left_claw_flinch", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("left_claw_flinch", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("right_claw_stagger", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("right_claw_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("right_claw_stagger", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("right_claw_stagger", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("right_claw_stagger", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("left_claw_stagger", DamageTypes.WeaponType.BLUNT, 0.35F);
      this.registerRawHitzone("left_claw_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("left_claw_stagger", DamageTypes.WeaponType.PIERCING, 0.55F);
      this.registerElementalHitzone("left_claw_stagger", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("left_claw_stagger", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_stagger", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_stagger", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("head_stagger", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_break", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_break", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("head_break", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.BLUNT, 0.55F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.SLASHING, 0.35F);
      this.registerRawHitzone("head_flinch", DamageTypes.WeaponType.PIERCING, 0.35F);
      this.registerElementalHitzone("head_flinch", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("head_flinch", DamageTypes.ElementType.FIRE, 0.1F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.SLASHING, 0.55F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.BLUNT, 0.25F);
      this.registerRawHitzone("tail", DamageTypes.WeaponType.PIERCING, 0.25F);
      this.registerElementalHitzone("tail", DamageTypes.ElementType.ICE, 0.2F);
      this.registerElementalHitzone("tail", DamageTypes.ElementType.FIRE, 0.1F);
      this.rakothAnimationState = new RakothAnimationState();
   }

   public static Builder createAttributes() {
      return Animal.createLivingAttributes()
         .add(Attributes.MAX_HEALTH, 750.0)
         .add(Attributes.MOVEMENT_SPEED, 0.3)
         .add(Attributes.ARMOR, 5.0)
         .add(Attributes.FOLLOW_RANGE, 100.0)
         .add(Attributes.ATTACK_DAMAGE, 15.0)
         .add(Attributes.ATTACK_KNOCKBACK, 5.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.95);
   }

   @Override
   protected void registerGoals() {
      super.registerGoals();
      this.goalSelector.addGoal(0, new RakothStaggerGoal(this));
      this.goalSelector.addGoal(0, new RakothToppleGoal(this));
      this.goalSelector.addGoal(0, new RakothTailCutGoal(this));
      this.goalSelector.addGoal(0, new RakothRightStaggerGoal(this));
      this.goalSelector.addGoal(0, new RakothLeftStaggerGoal(this));
      this.goalSelector.addGoal(0, new RakothRightFlinchGoal(this));
      this.goalSelector.addGoal(0, new RakothLeftFlinchGoal(this));
      this.goalSelector.addGoal(0, new RakothFrontFlinchGoal(this));
      this.goalSelector.addGoal(0, new RakothBodyFlinchGoal(this));
      this.goalSelector.addGoal(1, new RakothSmashGoal(this));
      this.goalSelector.addGoal(1, new RakothSlideGoal(this));
      this.goalSelector.addGoal(1, new RakothSlamGoal(this));
      this.goalSelector.addGoal(1, new RakothTailswipeGoal(this));
      this.goalSelector.addGoal(1, new RakothTailSlamGoal(this));
      this.goalSelector.addGoal(1, new RakothTailSweepGoal(this));
      this.goalSelector.addGoal(1, new RakothRollGoal(this));
      this.goalSelector.addGoal(1, new RakothEnrageGoal(this));
      this.goalSelector.addGoal(1, new RakothTurnGoal(this));
      this.goalSelector.addGoal(1, new RakothChargeGoal(this));
      this.goalSelector.addGoal(1, new RakothTemperGoal(this));
      this.goalSelector.addGoal(1, new RakothSpinGoal(this));
      this.goalSelector.addGoal(1, new RakothRoarGoal(this));
      this.goalSelector.addGoal(1, new RakothHeadSwipeGoal(this));
   }

   @Override
   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      builder.define(SLAM_STATE, RakothEntity.SlamState.NONE.ordinal());
      builder.define(ROLL_STATE, RakothEntity.RollState.NONE.ordinal());
      builder.define(TURN_STATE, RakothEntity.TurnState.NONE.ordinal());
      builder.define(CHARGE_STATE, RakothEntity.ChargeState.NONE.ordinal());
      builder.define(TAIL_CUT, false);
      super.defineSynchedData(builder);
   }

   @Override
   public void tick() {
      super.tick();
      if (!this.level().isClientSide) {
         if (this.tickCount % 40 == 0 && this.isEnraged() && this.getRollState() != RakothEntity.RollState.ROLL.ordinal()) {
            this.enrageBreath();
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.HORSE_BREATHE, this.getSoundSource(), 1.0F, 0.75F);
         }

         if (this.getTarget() != null) {
            this.groundBehaviorTree.tick(this);
         }

         this.pathUpdateCooldown--;
      }
   }

   private void enrageBreath() {
      Vec3 headCenter = this.head.position().add(new Vec3(0.0, 0.5, 0.0));
      Quaternionf entityOrientation = new Quaternionf();
      entityOrientation.rotateY(-this.yHeadRot * (float) (Math.PI / 180.0));
      entityOrientation.rotateX(-this.getXRot() * (float) (Math.PI / 180.0));
      Quaternionf animatedBoneRotation = this.animationPlayer.getAbsolutePartRotation("head");
      Quaternionf finalRotation = new Quaternionf(entityOrientation).mul(animatedBoneRotation);
      float visualModelOffsetDegrees = 20.0F;
      float divergenceDegrees = 25.0F;
      float nostrilSpacing = 0.2F;
      float forwardOffset = 0.3F;

      for (int side : new int[]{-1, 1}) {
         Vector3f localDir = new Vector3f(0.0F, 0.0F, 1.0F);
         localDir.rotateX((float)Math.toRadians((double)visualModelOffsetDegrees));
         localDir.rotateY((float)Math.toRadians((double)(divergenceDegrees * (float)side)));
         localDir.rotate(finalRotation);
         Vec3 velocityDir = new Vec3((double)localDir.x(), (double)localDir.y(), (double)localDir.z()).normalize();
         Vector3f localOffset = new Vector3f((float)side * nostrilSpacing, 0.0F, forwardOffset);
         localOffset.rotateX((float)Math.toRadians((double)visualModelOffsetDegrees));
         localOffset.rotate(finalRotation);
         Vec3 spawnOrigin = headCenter.add((double)localOffset.x(), (double)localOffset.y(), (double)localOffset.z());
         double spread = 0.15;
         int particleCount = 20;

         for (int i = 0; i < particleCount; i++) {
            Vec3 velocity = velocityDir.scale(0.5)
               .add((this.random.nextDouble() - 0.5) * spread, (this.random.nextDouble() - 0.5) * spread, (this.random.nextDouble() - 0.5) * spread);
            this.sendParticlePacket(spawnOrigin, velocity);
         }
      }
   }

   private void sendParticlePacket(Vec3 pos, Vec3 velocity) {
      ParticleOptions particleOptions = new ColorParticleOptions(
         (ParticleType<ColorParticleOptions>)ModParticles.BREATH.get(), 1.0F, 1.0F, 1.0F, 0.05F, this.getId()
      );
      ModNetwork.sendToClientsTracking(new GenericParticlePacket(particleOptions, pos, velocity, true), this);
   }

   @Override
   protected Map<String, String> getBoneHierarchy() {
      return RAKOTH_HIERARCHY;
   }

   @Override
   protected Map<String, Vec3> getDefaultOffsets() {
      return RAKOTH_DEFAULT_OFFSETS;
   }

   @Override
   protected Map<String, Vec3> getDefaultRotations() {
      return RAKOTH_DEFAULT_ROTATIONS;
   }

   @Override
   protected String getBoneNameForPart(LargeMonsterPartEntity<?> part) {
      if (part == this.head) {
         return "head";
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
      } else if (part == this.tail8) {
         return "tail8_anchor";
      } else if (part == this.left_claw) {
         return "left_hand";
      } else {
         return part == this.right_claw ? "right_hand" : "";
      }
   }

   @Override
   public LargeMonsterPartEntity<?>[] getBodyParts() {
      return this.parts;
   }

   @Override
   protected void onPartBroken(String partName, DamageSource source) {
      switch (partName) {
         case "head_break":
            if (!this.hasDroppedToppleLoot) {
               if (this.getCurrentStaggerState() == RakothEntity.StaggerState.STAGGER) {
                  this.setCurrentStaggerState(RakothEntity.StaggerState.TOPPLE);
               } else {
                  this.setCurrentStaggerState(RakothEntity.StaggerState.STAGGER);
               }

               this.hasDroppedToppleLoot = true;
               ItemStack itemx;
               if (this.getRandom().nextInt(3) == 0) {
                  itemx = new ItemStack((ItemLike)ModItems.RAKOTH_HORN.get());
               } else {
                  itemx = new ItemStack((ItemLike)ModItems.RAKOTH_CARAPACE.get());
               }

               ItemEntity itemEntityx = new ItemEntity(this.level(), this.head.getX(), this.head.getY(), this.head.getZ(), itemx);
               this.level().addFreshEntity(itemEntityx);
            }
            break;
         case "right_claw": {
            this.setCurrentStaggerState(RakothEntity.StaggerState.RIGHT_STAGGER);
            ItemStack item = new ItemStack((ItemLike)ModItems.SEDIMENTARY_SCARP_SHELL.get());
            ItemEntity itemEntity = new ItemEntity(this.level(), this.right_claw.getX(), this.right_claw.getY(), this.right_claw.getZ(), item);
            this.level().addFreshEntity(itemEntity);
            break;
         }
         case "left_claw": {
            this.setCurrentStaggerState(RakothEntity.StaggerState.LEFT_STAGGER);
            ItemStack item = new ItemStack((ItemLike)ModItems.SEDIMENTARY_SCARP_SHELL.get());
            ItemEntity itemEntity = new ItemEntity(this.level(), this.left_claw.getX(), this.left_claw.getY(), this.left_claw.getZ(), item);
            this.level().addFreshEntity(itemEntity);
            break;
         }
         case "right_claw_stagger":
            if (this.getCurrentStaggerState() == RakothEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(RakothEntity.StaggerState.RIGHT_STAGGER);
            }

            this.resetPartHealth("right_claw_stagger", this.getStaggerPartBaseHealth());
            break;
         case "left_claw_stagger":
            if (this.getCurrentStaggerState() == RakothEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(RakothEntity.StaggerState.LEFT_STAGGER);
            }

            this.resetPartHealth("left_claw_stagger", this.getStaggerPartBaseHealth());
            break;
         case "head_stagger":
            this.handleStagger(source);
            break;
         case "tail":
            if (!this.isTailCut()) {
               this.setTailCut(true);
               this.setCurrentStaggerState(RakothEntity.StaggerState.TAIL_CUT);
               Vec3 directionToPart = this.tail1.position().subtract(this.position()).normalize();
               float tailYaw = this.getYRot();
               RakothPartEntity part = this.tail5;
               double flingSpeed = 0.1;
               double upwardSpeed = 0.8;
               RakothTailEntity tailEntity = new RakothTailEntity(this.level(), part.getX(), part.getY(), part.getZ(), tailYaw);
               tailEntity.setDeltaMovement(directionToPart.x * flingSpeed, upwardSpeed, directionToPart.z * flingSpeed);
               this.level().addFreshEntity(tailEntity);
            }
            break;
         case "body":
            if (this.getCurrentStaggerState() == RakothEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(RakothEntity.StaggerState.BODY_FLINCH);
            }

            this.resetPartHealth("body", this.getFlinchPartBaseHealth());
            break;
         case "right_claw_flinch":
            if (this.getCurrentStaggerState() == RakothEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(RakothEntity.StaggerState.RIGHT_FLINCH);
            }

            this.resetPartHealth("right_claw_flinch", this.getFlinchPartBaseHealth());
            break;
         case "left_claw_flinch":
            if (this.getCurrentStaggerState() == RakothEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(RakothEntity.StaggerState.LEFT_FLINCH);
            }

            this.resetPartHealth("left_claw_flinch", this.getFlinchPartBaseHealth());
            break;
         case "head_flinch":
            if (this.getCurrentStaggerState() == RakothEntity.StaggerState.NONE) {
               this.setCurrentStaggerState(RakothEntity.StaggerState.FRONT_FLINCH);
            }

            this.resetPartHealth("head_flinch", this.getFlinchPartBaseHealth());
      }
   }

   private void handleStagger(DamageSource source) {
      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.TOPPLE) {
         this.setCurrentStaggerState(RakothEntity.StaggerState.STAGGER);
      } else if (this.getCurrentStaggerState() == RakothEntity.StaggerState.STAGGER) {
         this.setCurrentStaggerState(RakothEntity.StaggerState.TOPPLE);
         this.toppleCount++;
      } else if (this.staggerCount % 2 == 0 && this.staggerCount != 0) {
         this.setCurrentStaggerState(RakothEntity.StaggerState.TOPPLE);
         this.toppleCount++;
      } else {
         this.setCurrentStaggerState(RakothEntity.StaggerState.STAGGER);
      }

      float newHealth = this.getStaggerPartBaseHealth() * (1.0F + 0.5F * (float)this.staggerCount);
      this.resetPartHealth(this.getStaggerPartName(), newHealth);
   }

   @Override
   protected List<String> getLogicalPartNamesFor(LargeMonsterPartEntity<?> physicalPart) {
      if (physicalPart == this.head) {
         return List.of("head_break", "head_stagger", "head_flinch");
      } else if (this.isTailPart((RakothPartEntity)physicalPart)) {
         return List.of("tail");
      } else if (physicalPart == this.right_claw) {
         return List.of("right_claw", "right_claw_flinch", "right_claw_stagger");
      } else {
         return physicalPart == this.left_claw ? List.of("left_claw", "left_claw_flinch", "left_claw_stagger") : null;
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
      return this.getMaxHealth() * 0.25F;
   }

   @Override
   public float getFlinchPartBaseHealth() {
      return this.getMaxHealth() * 0.15F;
   }

   @Override
   public boolean isAttackAbility() {
      return this.getCurrentAbility() != RakothEntity.Ability.TURN && this.getCurrentAbility() != RakothEntity.Ability.ROAR;
   }

   public double trySmash() {
      if (!this.isAttacking()
         && this.tickCount - this.lastAbilityFinishTick >= 2
         && this.tickCount - this.lastSmash >= 100
         && this.getTarget() != null
         && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 4.0), 6.0, 6.0, 8.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryTemper() {
      if (this.isAttacking()
         || this.tickCount - this.lastAbilityFinishTick < 2
         || this.tickCount - this.lastTemper < 700
         || this.getTarget() == null
         || !this.getTarget().isAlive()) {
         return 0.0;
      } else if (!this.isEnraged()) {
         return 0.0;
      } else {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 4.0), 30.0, 30.0, 30.0);
         return !targetInZone ? 0.0 : 15.0;
      }
   }

   public double trySlide() {
      if (!this.isAttacking()
         && this.tickCount - this.lastAbilityFinishTick >= 2
         && this.tickCount - this.lastSlide >= 100
         && this.getTarget() != null
         && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 7.0), 8.0, 6.0, 10.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryHeadSwipe() {
      if (!this.isAttacking()
         && this.tickCount - this.lastAbilityFinishTick >= 2
         && this.tickCount - this.lastHeadSwipe >= 100
         && this.getTarget() != null
         && this.getTarget().isAlive()) {
         double score = 0.0;
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 7.0), 8.0, 6.0, 10.0);
         if (!targetInZone) {
            return 0.0;
         } else {
            score = 15.0;
            if (this.lastUsedAbility == RakothEntity.Ability.SLAM) {
               score += 25.0;
            }

            if (this.isEnraged() && this.lastUsedAbility == RakothEntity.Ability.HEAD_SWIPE) {
               score += 45.0;
            }

            return score;
         }
      } else {
         return 0.0;
      }
   }

   public double tryCharge() {
      if (!this.isAttacking() && this.tickCount - this.lastAbilityFinishTick >= 2 && this.getTarget() != null && this.getTarget().isAlive()) {
         if (this.tickCount - this.lastCharge < 700) {
            if (!this.isEnraged()) {
               if (this.lastUsedAbility != RakothEntity.Ability.TURN || this.countUsageInLast(RakothEntity.Ability.CHARGE, 4) != 1) {
                  return 0.0;
               }
            } else if (this.lastUsedAbility != RakothEntity.Ability.TURN && this.countUsageInLast(RakothEntity.Ability.CHARGE, 4) > 2) {
               return 0.0;
            }
         }

         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 60.0), 8.0, 30.0, 100.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryTailswipe() {
      if (this.isAttacking()
         || this.tickCount - this.lastAbilityFinishTick < 2
         || this.tickCount - this.lastTailswipe < 500
         || this.getTarget() == null
         || !this.getTarget().isAlive()) {
         return 0.0;
      } else if (this.getHealth() / this.getMaxHealth() >= 0.5F) {
         return 0.0;
      } else {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 7.0), 15.0, 10.0, 15.0);
         return !targetInZone ? 0.0 : 15.0;
      }
   }

   public double tryTailSweep() {
      if (!this.isAttacking()
         && this.tickCount - this.lastAbilityFinishTick >= 2
         && this.tickCount - this.lastTailSweep >= 100
         && this.getTarget() != null
         && this.getTarget().isAlive()) {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, -10.0), 15.0, 10.0, 20.0);
         return !targetInZone ? 0.0 : 15.0;
      } else {
         return 0.0;
      }
   }

   public double tryTurn() {
      if (!this.isAttacking()
         && this.tickCount - this.lastAbilityFinishTick >= 2
         && this.tickCount - this.lastTurn >= 100
         && this.getTarget() != null
         && this.getTarget().isAlive()) {
         Vec3 vecToTarget = this.getTarget().position().subtract(this.position()).normalize();
         double dotProduct = vecToTarget.dot(this.getLookAngle());
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 0.0), 100.0, 10.0, 100.0);
         return !(dotProduct > 0.25) && targetInZone ? 15.0 : 0.0;
      } else {
         return 0.0;
      }
   }

   public double tryTailSlam() {
      if (this.isAttacking()
         || this.tickCount - this.lastAbilityFinishTick < 2
         || this.tickCount - this.lastTailSlam < 500
         || this.getTarget() == null
         || !this.getTarget().isAlive()) {
         return 0.0;
      } else if (!this.isEnraged()) {
         return 0.0;
      } else {
         boolean targetInZone = this.isTargetInOrientedBox(this.getTarget(), new Vec3(0.0, 0.0, 12.0), 15.0, 20.0, 15.0);
         return !targetInZone ? 0.0 : 15.0;
      }
   }

   public double tryRoll() {
      if (this.isAttacking()
         || this.tickCount - this.lastAbilityFinishTick < 2
         || this.tickCount - this.lastRoll < 1500
         || this.getTarget() == null
         || !this.getTarget().isAlive()) {
         return 0.0;
      } else if (this.getHealth() / this.getMaxHealth() >= 0.75F && !this.isInWater()) {
         return 0.0;
      } else if (this.distanceToSqr(this.getTarget()) > this.scaledDistanceSqr(10000.0)) {
         return 0.0;
      } else {
         return this.isEnraged() ? 5.0 : 10.0;
      }
   }

   public double trySpin() {
      if (this.isAttacking()
         || this.tickCount - this.lastAbilityFinishTick < 2
         || this.tickCount - this.lastSpin < 700
         || this.getTarget() == null
         || !this.getTarget().isAlive()) {
         return 0.0;
      } else {
         return this.distanceToSqr(this.getTarget()) > this.scaledDistanceSqr(400.0) ? 0.0 : 7.0;
      }
   }

   public double trySlam() {
      if (!this.isAttacking()
         && this.tickCount - this.lastAbilityFinishTick >= 2
         && this.tickCount - this.lastSlam >= 100
         && this.getTarget() != null
         && this.getTarget().isAlive()) {
         double distanceSqr = this.distanceToSqr(this.getTarget());
         if (distanceSqr > this.scaledDistanceSqr(49.0)) {
            return 0.0;
         } else {
            return this.isTargetHealing() ? 45.0 : 15.0;
         }
      } else {
         return 0.0;
      }
   }

   public double tryMove() {
      if (this.isAttacking()) {
         return 0.0;
      } else if (this.getTarget() != null && this.getTarget().isAlive()) {
         double score = 1.0;
         double distSqr = this.distanceToSqr(this.getTarget());
         if (distSqr > this.scaledDistanceSqr(400.0)) {
            score += 7.0;
         } else if (distSqr > this.scaledDistanceSqr(144.0)) {
            score += 4.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryRoar() {
      return !this.isAttacking() && this.tickCount - this.lastRoar >= 2000 && this.getTarget() != null && this.getTarget().isAlive() ? 100.0 : 0.0;
   }

   public BehaviorStatus startMove() {
      this.setCurrentAbility(RakothEntity.Ability.MOVE);
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startRoar() {
      this.setCurrentAbility(RakothEntity.Ability.ROAR);
      this.lastRoar = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSmash() {
      this.setCurrentAbility(RakothEntity.Ability.SMASH);
      this.lastSmash = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSpin() {
      this.setCurrentAbility(RakothEntity.Ability.SPIN);
      this.lastSpin = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSlide() {
      this.setCurrentAbility(RakothEntity.Ability.SLIDE);
      this.lastSlide = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startHeadSwipe() {
      this.setCurrentAbility(RakothEntity.Ability.HEAD_SWIPE);
      this.lastHeadSwipe = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startRoll() {
      this.setCurrentAbility(RakothEntity.Ability.ROLL);
      this.lastRoll = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTailswipe() {
      this.setCurrentAbility(RakothEntity.Ability.TAILSWIPE);
      this.lastTailswipe = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTailSweep() {
      this.setCurrentAbility(RakothEntity.Ability.TAIL_SWEEP);
      this.lastTailSweep = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTailSlam() {
      this.setCurrentAbility(RakothEntity.Ability.TAIL_SLAM);
      this.lastTailSlam = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSlam() {
      this.setCurrentAbility(RakothEntity.Ability.SLAM);
      this.lastSlam = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startCharge() {
      this.setCurrentAbility(RakothEntity.Ability.CHARGE);
      this.lastCharge = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTemper() {
      this.setCurrentAbility(RakothEntity.Ability.TEMPER);
      this.lastTemper = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTurn() {
      this.setCurrentAbility(RakothEntity.Ability.TURN);
      this.lastTurn = this.tickCount;
      this.turnTarget = this.getTarget();
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus updateGroundMovement(LivingEntity target) {
      if (this.isTame() && this.getTamedStance() == AbstractLargeMonster.TamedStance.FOLLOWING) {
         return BehaviorStatus.FAILURE;
      } else if (this.isAttacking()) {
         return BehaviorStatus.FAILURE;
      } else if (target != null && target.isAlive()) {
         if (this.distanceToSqr(target) <= this.scaledDistanceSqr(16.0)) {
            this.getNavigation().stop();
            return BehaviorStatus.SUCCESS;
         } else {
            if (this.pathUpdateCooldown <= 0) {
               this.pathUpdateCooldown = 20;
               Vec3 predictedPos = target.position();
               BlockPos targetPos = BlockPos.containing(predictedPos);
               Path currentPath = this.getNavigation().getPath();
               boolean pathStillGood = currentPath != null && !currentPath.isDone() && currentPath.getTarget().distSqr(targetPos) <= 9.0;
               if (!pathStillGood) {
                  Path path = this.getNavigation().createPath(targetPos, 0);
                  if (path != null && !path.isDone()) {
                     Vec3 finalDestination = path.getTarget().getCenter();
                     double distanceSq = this.position().distanceToSqr(finalDestination);
                     double RUN_DISTANCE_THRESHOLD_SQ = 100.0;
                     boolean shouldRun = distanceSq > 100.0;
                     float speed = 1.0F;
                     this.getNavigation().moveTo(path, (double)speed);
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

   @Override
   protected void setupAnimationStates() {
      this.idleAnimation();
      this.smashAnimation();
      this.slideAnimation();
      this.slamAnimation();
      this.tailswipeAnimation();
      this.tailSlamAnimation();
      this.tailSweepAnimation();
      this.rollAnimation();
      this.enrageAnimation();
      this.turnAnimation();
      this.chargeAnimation();
      this.temperAnimation();
      this.spinAnimation();
      this.staggerAnimation();
      this.toppleAnimation();
      this.tailCutAnimation();
      this.clawBreakAnimation();
      this.headSwipeAnimation();
      this.roarAnimation();
      this.flinchAnimation();
   }

   private void idleAnimation() {
      if (this.getRollState() != RakothEntity.RollState.ROLL.ordinal()) {
         if (!this.idleAnimation.isStarted()) {
            this.idleAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("idle", 1.0F);
         }
      } else {
         this.idleAnimation.stop();
         this.animationPlayer.stopAnimation("idle");
      }
   }

   private void smashAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.SMASH) {
         if (!this.smashAnimation.isStarted()) {
            this.smashAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("smash", 1.0F);
         }
      } else {
         this.smashAnimation.stop();
         this.animationPlayer.stopAnimation("smash");
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.SMASH && this.wasSmashingLastTick && this.isEnraged()) {
         this.smashEndAnimation.start(this.tickCount);
      }

      this.wasSmashingLastTick = this.getCurrentAbility() == RakothEntity.Ability.SMASH;
   }

   private void slideAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.SLIDE) {
         if (!this.slideAnimation.isStarted()) {
            this.slideAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("slide", 1.0F);
         }
      } else {
         this.slideAnimation.stop();
         this.animationPlayer.stopAnimation("slide");
      }
   }

   private void slamAnimation() {
      if (this.getCurrentAbility() != RakothEntity.Ability.SLAM || this.getSlamState() != RakothEntity.SlamState.FRONT.ordinal()) {
         this.frontSlamAnimation.stop();
         this.animationPlayer.stopAnimation("front_slam");
      } else if (!this.frontSlamAnimation.isStarted()) {
         this.frontSlamAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("front_slam", 1.0F);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.SLAM || this.getSlamState() != RakothEntity.SlamState.RIGHT.ordinal()) {
         this.rightSlamAnimation.stop();
         this.animationPlayer.stopAnimation("right_slam");
      } else if (!this.rightSlamAnimation.isStarted()) {
         this.rightSlamAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("right_slam", 1.0F);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.SLAM || this.getSlamState() != RakothEntity.SlamState.LEFT.ordinal()) {
         this.leftSlamAnimation.stop();
         this.animationPlayer.stopAnimation("left_slam");
      } else if (!this.leftSlamAnimation.isStarted()) {
         this.leftSlamAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("left_slam", 1.0F);
      }
   }

   private void tailswipeAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.TAILSWIPE) {
         if (!this.tailswipeAnimation.isStarted()) {
            this.tailswipeAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tailswipe", 1.0F);
         }
      } else {
         this.tailswipeAnimation.stop();
         this.animationPlayer.stopAnimation("tailswipe");
      }
   }

   private void tailSlamAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.TAIL_SLAM) {
         if (!this.tailSlamAnimation.isStarted()) {
            this.tailSlamAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tail_slam", 1.0F);
         }
      } else {
         this.tailSlamAnimation.stop();
         this.animationPlayer.stopAnimation("tail_slam");
      }
   }

   private void tailSweepAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.TAIL_SWEEP) {
         if (!this.tailSweepAnimation.isStarted()) {
            this.tailSweepAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tail_sweep", 1.0F);
         }
      } else {
         this.tailSweepAnimation.stop();
         this.animationPlayer.stopAnimation("tail_sweep");
      }
   }

   private void rollAnimation() {
      if (this.getCurrentAbility() != RakothEntity.Ability.ROLL || this.getRollState() != RakothEntity.RollState.START.ordinal()) {
         this.rollStartAnimation.stop();
         this.animationPlayer.stopAnimation("roll_start");
      } else if (!this.rollStartAnimation.isStarted()) {
         this.rollStartAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("roll_start", 1.0F);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.ROLL || this.getRollState() != RakothEntity.RollState.ROLL.ordinal()) {
         this.rollAnimation.stop();
         this.animationPlayer.stopAnimation("roll");
      } else if (!this.rollAnimation.isStarted()) {
         this.rollAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("roll", 1.0F);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.ROLL || this.getRollState() != RakothEntity.RollState.END.ordinal()) {
         this.rollEndAnimation.stop();
         this.animationPlayer.stopAnimation("roll_end");
      } else if (!this.rollEndAnimation.isStarted()) {
         this.rollEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("roll_end", 1.0F);
      }
   }

   private void enrageAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.ENRAGE) {
         if (!this.enrageAnimation.isStarted()) {
            this.enrageAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("enrage", 1.0F);
         }
      } else {
         this.enrageAnimation.stop();
         this.animationPlayer.stopAnimation("enrage");
      }
   }

   private void turnAnimation() {
      if (this.getCurrentAbility() != RakothEntity.Ability.TURN || this.getTurnState() != RakothEntity.TurnState.RIGHT.ordinal()) {
         this.turnRightAnimation.stop();
         this.animationPlayer.stopAnimation("turn_right");
      } else if (!this.turnRightAnimation.isStarted()) {
         this.turnRightAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_right", 1.0F);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.TURN || this.getTurnState() != RakothEntity.TurnState.LEFT.ordinal()) {
         this.turnLeftAnimation.stop();
         this.animationPlayer.stopAnimation("turn_left");
      } else if (!this.turnLeftAnimation.isStarted()) {
         this.turnLeftAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("turn_left", 1.0F);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.TURN && this.getTurnState() != RakothEntity.TurnState.LEFT.ordinal() && this.wasTurningLeftLastTick) {
         this.turnLeftEndAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.TURN
         && this.getTurnState() != RakothEntity.TurnState.RIGHT.ordinal()
         && this.wasTurningRightLastTick) {
         this.turnRightEndAnimation.start(this.tickCount);
      }

      this.wasTurningLeftLastTick = this.getTurnState() == RakothEntity.TurnState.LEFT.ordinal();
      this.wasTurningRightLastTick = this.getTurnState() == RakothEntity.TurnState.RIGHT.ordinal();
   }

   private void chargeAnimation() {
      if (this.getCurrentAbility() != RakothEntity.Ability.CHARGE || this.getChargeState() != RakothEntity.ChargeState.CHARGE.ordinal()) {
         this.chargeAnimation.stop();
         this.animationPlayer.stopAnimation("charge");
      } else if (!this.chargeAnimation.isStarted()) {
         this.chargeAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("charge", 1.0F);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.CHARGE || this.getChargeState() != RakothEntity.ChargeState.END.ordinal()) {
         this.chargeEndAnimation.stop();
         this.animationPlayer.stopAnimation("charge_end");
      } else if (!this.chargeEndAnimation.isStarted()) {
         this.chargeEndAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("charge_end", 1.0F);
      }
   }

   private void temperAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.TEMPER) {
         if (!this.temperAnimation.isStarted()) {
            this.temperAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("temper", 1.0F);
         }
      } else {
         this.temperAnimation.stop();
         this.animationPlayer.stopAnimation("temper");
      }
   }

   private void spinAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.SPIN) {
         if (!this.spinAnimation.isStarted()) {
            this.spinAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("spin", 1.5F);
         }
      } else {
         this.spinAnimation.stop();
         this.animationPlayer.stopAnimation("spin");
      }
   }

   private void staggerAnimation() {
      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.STAGGER) {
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
      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.TOPPLE) {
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
      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.TAIL_CUT) {
         if (!this.tailCutAnimation.isStarted()) {
            this.tailCutAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("tail_cut", 1.0F);
         }
      } else {
         this.tailCutAnimation.stop();
         this.animationPlayer.stopAnimation("tail_cut");
      }
   }

   private void clawBreakAnimation() {
      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.RIGHT_STAGGER) {
         if (!this.rightClawBreakAnimation.isStarted()) {
            this.rightClawBreakAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("right_claw_break", 1.0F);
         }
      } else {
         this.rightClawBreakAnimation.stop();
         this.animationPlayer.stopAnimation("right_claw_break");
      }

      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.LEFT_STAGGER) {
         if (!this.leftClawBreakAnimation.isStarted()) {
            this.leftClawBreakAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("left_claw_break", 1.0F);
         }
      } else {
         this.leftClawBreakAnimation.stop();
         this.animationPlayer.stopAnimation("left_claw_break");
      }
   }

   private void headSwipeAnimation() {
      if (this.getCurrentAbility() != RakothEntity.Ability.HEAD_SWIPE || this.isAbilityEnraged()) {
         this.headSwipeAnimation.stop();
         this.animationPlayer.stopAnimation("head_swipe");
      } else if (!this.headSwipeAnimation.isStarted()) {
         this.headSwipeAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("head_swipe", 1.0F);
      }

      if (this.getCurrentAbility() != RakothEntity.Ability.HEAD_SWIPE || !this.isAbilityEnraged()) {
         this.enragedHeadSwipeAnimation.stop();
         this.animationPlayer.stopAnimation("enraged_head_swipe");
      } else if (!this.enragedHeadSwipeAnimation.isStarted()) {
         this.enragedHeadSwipeAnimation.start(this.tickCount);
         this.animationPlayer.playAnimation("enraged_head_swipe", 1.0F);
      }
   }

   private void roarAnimation() {
      if (this.getCurrentAbility() == RakothEntity.Ability.ROAR) {
         if (!this.roarAnimation.isStarted()) {
            this.roarAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("roar", 1.0F);
         }
      } else {
         this.roarAnimation.stop();
         this.animationPlayer.stopAnimation("roar");
      }
   }

   private void flinchAnimation() {
      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.FRONT_FLINCH) {
         if (!this.frontFlinchAnimation.isStarted()) {
            this.frontFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("front_flinch", 1.0F);
         }
      } else {
         this.frontFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("front_flinch");
      }

      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.RIGHT_FLINCH) {
         if (!this.rightFlinchAnimation.isStarted()) {
            this.rightFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("right_flinch", 1.0F);
         }
      } else {
         this.rightFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("right_flinch");
      }

      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.LEFT_FLINCH) {
         if (!this.leftFlinchAnimation.isStarted()) {
            this.leftFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("left_flinch", 1.0F);
         }
      } else {
         this.leftFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("left_flinch");
      }

      if (this.getCurrentStaggerState() == RakothEntity.StaggerState.BODY_FLINCH) {
         if (!this.bodyFlinchAnimation.isStarted()) {
            this.bodyFlinchAnimation.start(this.tickCount);
            this.animationPlayer.playAnimation("body_flinch", 1.0F);
         }
      } else {
         this.bodyFlinchAnimation.stop();
         this.animationPlayer.stopAnimation("body_flinch");
      }
   }

   protected void updateWalkAnimation(float pPartialTick) {
      float f;
      if (this.getPose() == Pose.STANDING && (!this.isAttacking() || this.getCurrentAbility() == RakothEntity.Ability.MOVE) && this.onGround()) {
         f = Math.min(pPartialTick * 6.0F, 1.0F);
      } else {
         f = 0.0F;
      }

      this.walkAnimation.update(f * this.walkAnimSpeedScale(), 0.2F);
   }

   public RakothEntity.Ability getNoneAbility() {
      return RakothEntity.Ability.NONE;
   }

   public RakothEntity.StaggerState getNoneStagger() {
      return RakothEntity.StaggerState.NONE;
   }

   @Override
   public void setStaggerForFlash() {
      this.handleStagger(this.damageSources().magic());
   }

   @Override
   public void setToppleForFlashIfAerial() {
   }

   @Override
   protected SoundEvent getMusic() {
      return (SoundEvent)ModSounds.RAKOTH_THEME.get();
   }

   @Override
   public boolean isFlashable() {
      return true;
   }

   @Override
   protected void registerServerAnimations() {
      this.animationPlayer.registerAnimation("idle", RakothServerAnimations.idle);
      this.animationPlayer.registerAnimation("smash", RakothServerAnimations.smash);
      this.animationPlayer.registerAnimation("slide", RakothServerAnimations.slide);
      this.animationPlayer.registerAnimation("right_slam", RakothServerAnimations.right_slam);
      this.animationPlayer.registerAnimation("left_slam", RakothServerAnimations.left_slam);
      this.animationPlayer.registerAnimation("front_slam", RakothServerAnimations.front_slam);
      this.animationPlayer.registerAnimation("tailswipe", RakothServerAnimations.tailswipe);
      this.animationPlayer.registerAnimation("tail_slam", RakothServerAnimations.tail_slam);
      this.animationPlayer.registerAnimation("tail_sweep", RakothServerAnimations.tail_sweep);
      this.animationPlayer.registerAnimation("roll_start", RakothServerAnimations.roll_start);
      this.animationPlayer.registerAnimation("roll", RakothServerAnimations.roll);
      this.animationPlayer.registerAnimation("roll_end", RakothServerAnimations.roll_end);
      this.animationPlayer.registerAnimation("enrage", RakothServerAnimations.enrage);
      this.animationPlayer.registerAnimation("turn_left", RakothServerAnimations.turn_left);
      this.animationPlayer.registerAnimation("turn_right", RakothServerAnimations.turn_right);
      this.animationPlayer.registerAnimation("charge", RakothServerAnimations.charge);
      this.animationPlayer.registerAnimation("charge_end", RakothServerAnimations.charge_end);
      this.animationPlayer.registerAnimation("temper", RakothServerAnimations.temper);
      this.animationPlayer.registerAnimation("spin", RakothServerAnimations.spin);
      this.animationPlayer.registerAnimation("stagger", RakothServerAnimations.stagger);
      this.animationPlayer.registerAnimation("topple", RakothServerAnimations.topple);
      this.animationPlayer.registerAnimation("tail_cut", RakothServerAnimations.tail_cut);
      this.animationPlayer.registerAnimation("left_claw_break", RakothServerAnimations.left_claw_break);
      this.animationPlayer.registerAnimation("right_claw_break", RakothServerAnimations.right_claw_break);
      this.animationPlayer.registerAnimation("head_swipe", RakothServerAnimations.head_swipe);
      this.animationPlayer.registerAnimation("enraged_head_swipe", RakothServerAnimations.enraged_head_swipe);
      this.animationPlayer.registerAnimation("roar", RakothServerAnimations.roar);
      this.animationPlayer.registerAnimation("front_flinch", RakothServerAnimations.front_flinch);
      this.animationPlayer.registerAnimation("right_flinch", RakothServerAnimations.right_flinch);
      this.animationPlayer.registerAnimation("left_flinch", RakothServerAnimations.left_flinch);
      this.animationPlayer.registerAnimation("body_flinch", RakothServerAnimations.body_flinch);
   }

   @Nullable
   public AgeableMob getBreedOffspring(ServerLevel serverLevel, AgeableMob ageableMob) {
      return null;
   }

   public boolean isTailPart(RakothPartEntity part) {
      return !this.isTailCut()
         ? part == this.tail1
            || part == this.tail2
            || part == this.tail3
            || part == this.tail4
            || part == this.tail5
            || part == this.tail6
            || part == this.tail7
            || part == this.tail8
         : part == this.tail1 || part == this.tail2 || part == this.tail3 || part == this.tail4 || part == this.tail5;
   }

   public void activateTailParts() {
      for (RakothPartEntity part : this.parts) {
         if (this.isTailPart(part)) {
            this.addActiveDamagePart(part);
         }
      }
   }

   public Vec3 getHeadPos() {
      return this.head.position();
   }

   public int getSlamState() {
      return (Integer)this.entityData.get(SLAM_STATE);
   }

   public void setSlamState(int state) {
      this.entityData.set(SLAM_STATE, state);
   }

   public int getRollState() {
      return (Integer)this.entityData.get(ROLL_STATE);
   }

   public void setRollState(int state) {
      this.entityData.set(ROLL_STATE, state);
   }

   public int getTurnState() {
      return (Integer)this.entityData.get(TURN_STATE);
   }

   public void setTurnState(int state) {
      this.entityData.set(TURN_STATE, state);
   }

   public int getChargeState() {
      return (Integer)this.entityData.get(CHARGE_STATE);
   }

   public void setChargeState(int state) {
      this.entityData.set(CHARGE_STATE, state);
   }

   public boolean isTailCut() {
      return (Boolean)this.entityData.get(TAIL_CUT);
   }

   public void setTailCut(boolean tailCut) {
      this.entityData.set(TAIL_CUT, tailCut);
      if (tailCut) {
         this.tail6.discard();
         this.tail7.discard();
         this.tail8.discard();
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag pCompound) {
      super.addAdditionalSaveData(pCompound);
      pCompound.putBoolean("TailCut", this.isTailCut());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag pCompound) {
      super.readAdditionalSaveData(pCompound);
      this.entityData.set(TAIL_CUT, pCompound.getBoolean("TailCut"));
      if (this.isTailCut()) {
         this.tail6.discard();
         this.tail7.discard();
         this.tail8.discard();
      }
   }

   public RakothAnimationState getAnimationState() {
      return this.rakothAnimationState;
   }

   public static enum Ability implements IMonsterAbilities<RakothEntity.Ability> {
      NONE,
      SMASH,
      SLIDE,
      SLAM,
      TAILSWIPE,
      TAIL_SLAM,
      TAIL_SWEEP,
      ROLL,
      ENRAGE,
      TURN,
      CHARGE,
      TEMPER,
      SPIN,
      STAGGER,
      MOVE,
      HEAD_SWIPE,
      ROAR;

      @Override
      public int getOrdinal() {
         return this.ordinal();
      }

      public RakothEntity.Ability getNone() {
         return NONE;
      }
   }

   public static enum ChargeState {
      NONE,
      CHARGE,
      END;
   }

   public static enum RollState {
      NONE,
      START,
      ROLL,
      END;
   }

   public static enum SlamState {
      NONE,
      FRONT,
      RIGHT,
      LEFT;
   }

   public static enum StaggerState implements IMonsterStaggers<RakothEntity.StaggerState> {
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
      RIGHT,
      LEFT;
   }
}
