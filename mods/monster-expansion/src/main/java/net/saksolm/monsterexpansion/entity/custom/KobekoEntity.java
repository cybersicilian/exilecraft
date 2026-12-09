package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.item.enchantment.Enchantment;
import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import org.apache.commons.lang3.mutable.MutableFloat;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.core.Holder;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import com.google.common.collect.Multimap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.RandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.ModTags;
import net.saksolm.monsterexpansion.data.PetOwnershipSavedData;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorStatus;
import net.saksolm.monsterexpansion.entity.ai.behavior.custom.KobekoBehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoAttackGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoFlashGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoFollowOwnerGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoGuardGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoHealGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoHeavyAttackGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoHornGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoSelfHealGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoStaggerGoal;
import net.saksolm.monsterexpansion.entity.ai.kobeko.KobekoTauntGoal;
import net.saksolm.monsterexpansion.entity.custom.effect.ShockwaveEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.SmashedGroundEffectEntity;
import net.saksolm.monsterexpansion.entity.variant.KobekoVariant;
import net.saksolm.monsterexpansion.item.IKobekoArmor;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.item.armor.ModAttributes;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.options.BigDustParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;
import net.saksolm.monsterexpansion.screen.KobekoMenu;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import org.jetbrains.annotations.Nullable;

public class KobekoEntity extends TamableAnimal implements MenuProvider, IBehavioralEntity<KobekoEntity.Ability> {
   private static final EntityDataAccessor<ItemStack> WEAPON_STACK = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.ITEM_STACK);
   private static final EntityDataAccessor<ItemStack> HELMET_STACK = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.ITEM_STACK);
   private static final EntityDataAccessor<ItemStack> CHESTPLATE_STACK = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.ITEM_STACK);
   private static final EntityDataAccessor<ItemStack> GADGET_STACK_1 = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.ITEM_STACK);
   private static final EntityDataAccessor<ItemStack> GADGET_STACK_2 = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.ITEM_STACK);
   private static final EntityDataAccessor<ItemStack> GADGET_STACK_3 = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.ITEM_STACK);
   private static final EntityDataAccessor<ItemStack> HELD_ITEM_STACK = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.ITEM_STACK);
   protected static final EntityDataAccessor<Integer> DATA_ID_TYPE_VARIANT = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Float> TARGET_YAW = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.FLOAT);
   protected static final EntityDataAccessor<Float> TARGET_PITCH = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.FLOAT);
   protected static final EntityDataAccessor<Integer> TURN_DURATION = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Byte> TURN_DIRECTION = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.BYTE);
   protected static final EntityDataAccessor<Boolean> MANUAL_ROTAION = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.BOOLEAN);
   protected static final EntityDataAccessor<Boolean> SMOOTH_ROTATION = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.BOOLEAN);
   protected static final EntityDataAccessor<Float> ROTATION_START_YAW = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.FLOAT);
   protected static final EntityDataAccessor<Float> ROTATION_START_YAW_BODY = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.FLOAT);
   protected static final EntityDataAccessor<Integer> ROTATION_TICK_COUNT = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   private int ticksWithStagger = 0;
   private static final ResourceLocation WEAPON_SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "kobeko.weapon_speed");
   private static final ResourceLocation HELMET_DEFENSE_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "kobeko.helmet_defense");
   private static final ResourceLocation CHESTPLATE_DEFENSE_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "kobeko.chestplate_defense");
   protected static final EntityDataAccessor<Boolean> HOLDING_WEAPON = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.BOOLEAN);
   protected static final EntityDataAccessor<Boolean> HEAVY_WEAPON = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.BOOLEAN);
   protected static final EntityDataAccessor<Byte> TAMED_BEHAVIOR = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.BYTE);
   protected static final EntityDataAccessor<Byte> TAMED_STANCE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.BYTE);
   protected static final EntityDataAccessor<Integer> ABILITY_STATE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Integer> ATTACK_STATE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Integer> GUARD_STATE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Integer> HEAVY_ATTACK_STATE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Integer> HEAL_STATE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Integer> FAINT_STATE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   protected static final EntityDataAccessor<Integer> TAUNT_STATE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> IS_FAINTED = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.BOOLEAN);
   private int faintTicks;
   private KobekoBehaviorTree behaviorTree;
   private UUID lastTargetUUID;
   private KobekoEntity.TamedBehavior lastBehavior;
   public final SimpleContainer inventory = new SimpleContainer(6);
   public final AnimationState idleAnimation = new AnimationState();
   public final AnimationState gesture1Animation = new AnimationState();
   public final AnimationState gesture2Animation = new AnimationState();
   public final AnimationState gesture3Animation = new AnimationState();
   public final AnimationState gesture4Animation = new AnimationState();
   public final AnimationState gesture5Animation = new AnimationState();
   public final AnimationState attackFastAnimation = new AnimationState();
   public final AnimationState attackSlowAnimation = new AnimationState();
   public final AnimationState heavyIdleAnimation = new AnimationState();
   public final AnimationState heavyIdleStartAnimation = new AnimationState();
   public final AnimationState heavyIdleEndAnimation = new AnimationState();
   public final AnimationState guardAnimation = new AnimationState();
   public final AnimationState guardHitAnimation = new AnimationState();
   public final AnimationState heavyAttackChargeAnimation = new AnimationState();
   public final AnimationState heavyAttackStartAnimation = new AnimationState();
   public final AnimationState heavyAttackHitAnimation = new AnimationState();
   public final AnimationState healChargeAnimation = new AnimationState();
   public final AnimationState healStartAnimation = new AnimationState();
   public final AnimationState healThrowAnimation = new AnimationState();
   public final AnimationState selfHealAnimation = new AnimationState();
   public final AnimationState faintFallAnimation = new AnimationState();
   public final AnimationState faintRecoverAnimation = new AnimationState();
   public final AnimationState flashAnimation = new AnimationState();
   public final AnimationState tauntHoldAnimation = new AnimationState();
   public final AnimationState tauntHitAnimation = new AnimationState();
   public final AnimationState staggerAnimation = new AnimationState();
   public final AnimationState hornAnimation = new AnimationState();
   public final AnimationState sitStartAnimation = new AnimationState();
   public final AnimationState sitEndAnimation = new AnimationState();
   private double staggerHealth;
   private final int STAGGER_HEALTH = 50;
   private boolean isLoading = false;
   public boolean tookDamageThisTick = false;
   private boolean wasSittingLastTick = false;
   private final int ATTACK_COOLDOWN = 100;
   private final int HEAVY_ATTACK_COOLDOWN = 200;
   private final int GUARD_COOLDOWN = 50;
   private final int HEAL_COOLDOWN = 400;
   private final int SELF_HEAL_COOLDOWN = 400;
   private final int FLASH_COOLDOWN = 600;
   private final int TAUNT_COOLDOWN = 400;
   private final int HORN_COOLDOWN = 400;
   private int lastHeavyAttack = -1000;
   private int lastAttack = -1000;
   private int lastGuard = -1000;
   private int lastHeal = -1000;
   private int lastSelfHeal = -1000;
   private int lastFlash = -1000;
   private int lastTaunt = -1000;
   private int lastHorn = -1000;
   public KobekoEntity.HeavyIdleState heavyIdleState = KobekoEntity.HeavyIdleState.NONE;
   protected static final EntityDataAccessor<Integer> IDLE_STATE = SynchedEntityData.defineId(KobekoEntity.class, EntityDataSerializers.INT);
   private int timeUntilNextIdle;
   private int idleAnimationTicks;

   public KobekoEntity(EntityType<? extends TamableAnimal> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
      this.behaviorTree = new KobekoBehaviorTree();
      this.staggerHealth = 50.0;
      this.inventory.addListener(container -> {
         if (!this.level().isClientSide) {
            this.setHelmetStack(container.getItem(0));
            this.setChestplateStack(container.getItem(1));
            this.setWeaponStack(container.getItem(2));
            this.setGadgetStack1(container.getItem(3));
            this.setGadgetStack2(container.getItem(4));
            this.setGadgetStack3(container.getItem(5));
            this.setHeldItemStack(this.getWeaponStack());
            this.updateWeaponAttributes();
            this.updateArmorAttributes();
         }
      });
   }

   protected void registerGoals() {
      if (!this.isFainted()) {
         if (this.getTamedStance() == KobekoEntity.TamedStance.FOLLOWING) {
            this.goalSelector.addGoal(1, new KobekoFollowOwnerGoal(this, 1.0, 30.0F, 3.0F) {
               @Override
               public boolean canUse() {
                  return super.canUse() && !KobekoEntity.this.isAttacking();
               }

               @Override
               public boolean canContinueToUse() {
                  return super.canContinueToUse() && !KobekoEntity.this.isAttacking();
               }
            });
         }

         if (!this.isTame()) {
         }

         this.goalSelector.addGoal(0, new KobekoStaggerGoal(this));
         this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 1.0F) {
            public boolean canUse() {
               return super.canUse() && !KobekoEntity.this.isAttacking() && KobekoEntity.this.getTarget() == null;
            }

            public boolean canContinueToUse() {
               return super.canContinueToUse() && !KobekoEntity.this.isAttacking();
            }
         });
         if (this.getTamedBehavior() != KobekoEntity.TamedBehavior.PASSIVE) {
            this.targetSelector.addGoal(3, new HurtByTargetGoal(this, new Class[0]));
            this.targetSelector.addGoal(2, new OwnerHurtByTargetGoal(this));
            this.targetSelector.addGoal(1, new OwnerHurtTargetGoal(this));
            this.goalSelector.addGoal(1, new KobekoAttackGoal(this));
            this.goalSelector.addGoal(1, new KobekoHeavyAttackGoal(this));
            this.goalSelector.addGoal(1, new KobekoGuardGoal(this));
            this.goalSelector.addGoal(1, new KobekoTauntGoal(this));
            this.goalSelector.addGoal(1, new KobekoHealGoal(this));
            this.goalSelector.addGoal(1, new KobekoSelfHealGoal(this));
            this.goalSelector.addGoal(1, new KobekoFlashGoal(this));
            this.goalSelector.addGoal(1, new KobekoHornGoal(this));
         }
      }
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

   @Nullable
   public AgeableMob getBreedOffspring(ServerLevel serverLevel, AgeableMob ageableMob) {
      return null;
   }

   public static Builder createAttributes() {
      return Animal.createLivingAttributes()
         .add(Attributes.MAX_HEALTH, 50.0)
         .add(Attributes.MOVEMENT_SPEED, 0.4)
         .add(ModAttributes.DEFENSE, 0.0)
         .add(Attributes.FOLLOW_RANGE, 100.0)
         .add(Attributes.ATTACK_DAMAGE, 5.0)
         .add(Attributes.ATTACK_KNOCKBACK, 5.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.95)
         .add(Attributes.JUMP_STRENGTH, 0.5);
   }

   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(HELMET_STACK, ItemStack.EMPTY);
      builder.define(CHESTPLATE_STACK, ItemStack.EMPTY);
      builder.define(WEAPON_STACK, ItemStack.EMPTY);
      builder.define(HELD_ITEM_STACK, ItemStack.EMPTY);
      builder.define(GADGET_STACK_1, ItemStack.EMPTY);
      builder.define(GADGET_STACK_2, ItemStack.EMPTY);
      builder.define(GADGET_STACK_3, ItemStack.EMPTY);
      builder.define(TAMED_BEHAVIOR, (byte)KobekoEntity.TamedBehavior.PASSIVE.ordinal());
      builder.define(TAMED_STANCE, (byte)KobekoEntity.TamedStance.WANDERING.ordinal());
      builder.define(DATA_ID_TYPE_VARIANT, 0);
      builder.define(ABILITY_STATE, KobekoEntity.Ability.NONE.ordinal());
      builder.define(ATTACK_STATE, KobekoEntity.AttackState.NONE.ordinal());
      builder.define(GUARD_STATE, KobekoEntity.GuardState.NONE.ordinal());
      builder.define(HEAVY_ATTACK_STATE, KobekoEntity.HeavyAttackState.NONE.ordinal());
      builder.define(HEAL_STATE, KobekoEntity.HealState.NONE.ordinal());
      builder.define(FAINT_STATE, KobekoEntity.FaintState.NONE.ordinal());
      builder.define(IDLE_STATE, KobekoEntity.IdleState.NONE.ordinal());
      builder.define(TAUNT_STATE, KobekoEntity.TauntState.NONE.ordinal());
      builder.define(IS_FAINTED, false);
      builder.define(TARGET_YAW, 0.0F);
      builder.define(TARGET_PITCH, 0.0F);
      builder.define(TURN_DURATION, 0);
      builder.define(TURN_DIRECTION, (byte)AbstractLargeMonster.TurnDirection.SHORTEST.ordinal());
      builder.define(MANUAL_ROTAION, false);
      builder.define(SMOOTH_ROTATION, false);
      builder.define(ROTATION_TICK_COUNT, 0);
      builder.define(ROTATION_START_YAW_BODY, 0.0F);
      builder.define(ROTATION_START_YAW, 0.0F);
      builder.define(HOLDING_WEAPON, false);
      builder.define(HEAVY_WEAPON, false);
   }

   public void addAdditionalSaveData(CompoundTag pCompound) {
      super.addAdditionalSaveData(pCompound);
      if (!this.inventory.getItem(0).isEmpty()) {
         pCompound.put("KobekoHelmet", this.inventory.getItem(0).saveOptional(this.registryAccess()));
      }

      if (!this.inventory.getItem(1).isEmpty()) {
         pCompound.put("KobekoChest", this.inventory.getItem(1).saveOptional(this.registryAccess()));
      }

      if (!this.inventory.getItem(2).isEmpty()) {
         pCompound.put("KobekoWeapon", this.inventory.getItem(2).saveOptional(this.registryAccess()));
      }

      if (!this.inventory.getItem(3).isEmpty()) {
         pCompound.put("KobekoGadget1", this.inventory.getItem(3).saveOptional(this.registryAccess()));
      }

      if (!this.inventory.getItem(4).isEmpty()) {
         pCompound.put("KobekoGadget2", this.inventory.getItem(4).saveOptional(this.registryAccess()));
      }

      if (!this.inventory.getItem(5).isEmpty()) {
         pCompound.put("KobekoGadget3", this.inventory.getItem(5).saveOptional(this.registryAccess()));
      }

      if (this.lastTargetUUID != null) {
         pCompound.putUUID("LastTargetUUID", this.lastTargetUUID);
      }

      pCompound.putInt("TamedBehavior", this.getTamedBehavior().ordinal());
      pCompound.putInt("TamedStance", this.getTamedStance().ordinal());
      pCompound.putInt("Variant", this.getTypeVariant());
   }

   public void readAdditionalSaveData(CompoundTag pCompound) {
      super.readAdditionalSaveData(pCompound);
      if (pCompound.contains("KobekoHelmet", 10)) {
         this.inventory.setItem(0, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("KobekoHelmet")));
      }

      if (pCompound.contains("KobekoChest", 10)) {
         this.inventory.setItem(1, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("KobekoChest")));
      }

      if (pCompound.contains("KobekoWeapon", 10)) {
         this.inventory.setItem(2, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("KobekoWeapon")));
      }

      if (pCompound.contains("KobekoGadget1", 10)) {
         this.inventory.setItem(3, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("KobekoGadget1")));
      }

      if (pCompound.contains("KobekoGadget2", 10)) {
         this.inventory.setItem(4, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("KobekoGadget2")));
      }

      if (pCompound.contains("KobekoGadget3", 10)) {
         this.inventory.setItem(5, ItemStack.parseOptional(this.registryAccess(), pCompound.getCompound("KobekoGadget3")));
      }

      this.setHelmetStack(this.inventory.getItem(0));
      this.setChestplateStack(this.inventory.getItem(1));
      this.setWeaponStack(this.inventory.getItem(2));
      this.setGadgetStack1(this.inventory.getItem(3));
      this.setGadgetStack2(this.inventory.getItem(4));
      this.setGadgetStack3(this.inventory.getItem(5));
      this.setHeldItemStack(this.getWeaponStack());
      this.updateArmorAttributes();
      this.updateWeaponAttributes();
      if (pCompound.hasUUID("LastTargetUUID")) {
         this.lastTargetUUID = pCompound.getUUID("LastTargetUUID");
      }

      this.setTamedBehavior(KobekoEntity.TamedBehavior.values()[pCompound.getInt("TamedBehavior")]);
      this.setTamedStance(KobekoEntity.TamedStance.values()[pCompound.getInt("TamedStance")]);
      this.entityData.set(DATA_ID_TYPE_VARIANT, pCompound.getInt("Variant"));
   }

   public ItemStack getWeaponStack() {
      return (ItemStack)this.entityData.get(WEAPON_STACK);
   }

   public void setWeaponStack(ItemStack stack) {
      this.entityData.set(WEAPON_STACK, stack);
   }

   public ItemStack getHelmetStack() {
      return (ItemStack)this.entityData.get(HELMET_STACK);
   }

   public void setHelmetStack(ItemStack stack) {
      this.entityData.set(HELMET_STACK, stack);
   }

   public ItemStack getChestplateStack() {
      return (ItemStack)this.entityData.get(CHESTPLATE_STACK);
   }

   public void setChestplateStack(ItemStack stack) {
      this.entityData.set(CHESTPLATE_STACK, stack);
   }

   public InteractionResult mobInteract(Player pPlayer, InteractionHand pHand) {
      ItemStack itemstack = pPlayer.getItemInHand(pHand);
      Item item = itemstack.getItem();
      if (this.isFainted()) {
         if (this.isOwnedBy(pPlayer)) {
            if (itemstack.is(Items.GOLDEN_APPLE)) {
               if (!pPlayer.getAbilities().instabuild) {
                  itemstack.shrink(1);
               }

               this.revive(0.25F);
               return InteractionResult.sidedSuccess(this.level().isClientSide);
            }

            if (itemstack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
               if (!pPlayer.getAbilities().instabuild) {
                  itemstack.shrink(1);
               }

               this.revive(1.0F);
               return InteractionResult.sidedSuccess(this.level().isClientSide);
            }

            if (this.getHelmetStack().getItem() == ModItems.IGNATHOS_KOBEKO_HELMET.get()
               && this.getChestplateStack().getItem() == ModItems.IGNATHOS_KOBEKO_CHESTPLATE.get()
               && item instanceof BlockItem blockItem
               && blockItem.getBlock().builtInRegistryHolder().is(ModTags.Blocks.IGNATHOS_FUELS)) {
               if (!pPlayer.getAbilities().instabuild) {
                  itemstack.shrink(1);
               }

               this.revive(0.1F);
               return InteractionResult.sidedSuccess(this.level().isClientSide);
            }

            return InteractionResult.PASS;
         }

         if (!this.isTame()) {
            if (!itemstack.is(Items.GOLDEN_APPLE) && !itemstack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
               return InteractionResult.PASS;
            }

            if (!this.level().isClientSide) {
               MinecraftServer server = this.level().getServer();
               if (server != null) {
                  UUID ownedKobeko = PetOwnershipSavedData.get(server).getOwnedKobeko(pPlayer.getUUID());
                  if (ownedKobeko != null && !ownedKobeko.equals(this.getUUID())) {
                     pPlayer.sendSystemMessage(Component.literal("You can only have one Kobeko at a time.").withStyle(ChatFormatting.RED));
                     return InteractionResult.FAIL;
                  }
               }

               if (!pPlayer.getAbilities().instabuild) {
                  itemstack.shrink(1);
               }

               this.tame(pPlayer);
               this.level().broadcastEntityEvent(this, (byte)7);
               this.revive(0.5F);
               pPlayer.sendSystemMessage(Component.literal(this.getName().getString() + " has pledged its loyalty to you!").withStyle(ChatFormatting.GREEN));
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide);
         }
      }

      if (this.isTame() && this.isOwnedBy(pPlayer) && itemstack.isEmpty()) {
         if (!this.level().isClientSide) {
            ((ServerPlayer)pPlayer).openMenu(this, buf -> buf.writeInt(this.getId()));
         }

         return InteractionResult.SUCCESS;
      } else {
         return super.mobInteract(pPlayer, pHand);
      }
   }

   public void die(DamageSource pCause) {
      boolean killedByPlayerWhileWild = !this.isTame() && pCause.getEntity() instanceof Player;
      if (!pCause.is(DamageTypes.GENERIC_KILL) && !killedByPlayerWhileWild) {
         this.setHealth(1.0F);
         this.entityData.set(IS_FAINTED, true);
         this.faintTicks = 1200;
         this.navigation.stop();
         if (this.getTarget() != null) {
            this.lastTargetUUID = this.getTarget().getUUID();
         }

         this.lastBehavior = this.getTamedBehavior();
         this.setCurrentAbility(KobekoEntity.Ability.NONE);
         this.setTarget(null);
         this.setFaintState(KobekoEntity.FaintState.FALL.ordinal());
         this.refreshGoals();
         this.playHurtSound(pCause);
         this.level().broadcastEntityEvent(this, (byte)2);
         if (this.getOwner() instanceof Player player) {
            Component message = Component.literal(this.getName().getString() + " has fainted!").withStyle(ChatFormatting.RED);
            player.sendSystemMessage(message);
         }
      } else {
         if (!this.level().isClientSide && this.isTame()) {
            UUID ownerUUID = this.getOwnerUUID();
            if (ownerUUID != null) {
               MinecraftServer server = this.level().getServer();
               if (server != null) {
                  PetOwnershipSavedData.get(server).clearOwnedKobeko(ownerUUID, this.getUUID());
               }
            }
         }

         super.die(pCause);
      }
   }

   public Component getDisplayName() {
      return this.getName();
   }

   @Nullable
   public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
      return new KobekoMenu(pContainerId, pPlayerInventory, this);
   }

   public void tick() {
      super.tick();
      if (this.isAlive()) {
         if (!this.level().isClientSide && this.isTame() && this.tickCount % 20 == 0 && this.getOwner() instanceof ServerPlayer playerOwner) {
            CompoundTag playerData = playerOwner.getPersistentData();
            playerData.putString("KobekoLastDim", this.level().dimension().location().toString());
            playerData.putLong("KobekoLastPos", this.blockPosition().asLong());
         }

         if (this.level().isClientSide) {
            this.setupAnimationStates();
         } else {
            if (this.getCurrentAbility() == KobekoEntity.Ability.STAGGER) {
               this.ticksWithStagger++;
               if (this.ticksWithStagger >= 150) {
                  this.setCurrentAbility(KobekoEntity.Ability.NONE);
               }
            } else {
               this.ticksWithStagger = 0;
            }

            if (this.tickCount % 20 == 0 && this.isTame() && this.isAlive() && !this.isFainted() && this.getHealth() < this.getMaxHealth()) {
               this.heal(1.0F);
            }

            if (this.getY() < (double)(this.level().getMinBuildHeight() - 64)) {
               this.teleportToOwner();
            }

            this.handleIdleBehavior();
            this.handleFaint();
            if (this.isRotationManual()) {
               this.handleRotation();
            }

            if (this.getTamedBehavior() != KobekoEntity.TamedBehavior.PASSIVE && !this.isFainted()) {
               this.behaviorTree.tick(this);
            }
         }
      }
   }

   private void handleIdleBehavior() {
      boolean canBeIdle = !this.isAttacking() && !this.isFainted() && this.getTarget() == null && this.getTamedStance() != KobekoEntity.TamedStance.SITTING;
      if (canBeIdle) {
         if (this.idleAnimationTicks > 0) {
            this.idleAnimationTicks--;
            if (this.idleAnimationTicks == 0) {
               this.setIdleState(KobekoEntity.IdleState.NONE.ordinal());
            }
         } else if (this.timeUntilNextIdle > 0) {
            this.timeUntilNextIdle--;
         } else {
            List<KobekoEntity.IdleState> possibleIdles = new ArrayList<>(List.of(KobekoEntity.IdleState.GESTURE_4, KobekoEntity.IdleState.GESTURE_5));
            if (this.isHoldingWeapon() && !this.isHeavyWeapon()) {
               possibleIdles.add(KobekoEntity.IdleState.GESTURE_1);
               possibleIdles.add(KobekoEntity.IdleState.GESTURE_2);
               possibleIdles.add(KobekoEntity.IdleState.GESTURE_3);
            }

            KobekoEntity.IdleState chosenState = possibleIdles.get(this.random.nextInt(possibleIdles.size()));
            this.setIdleState(chosenState.ordinal());
            this.idleAnimationTicks = 100;
            this.timeUntilNextIdle = this.random.nextInt(600) + 200;
         }
      } else {
         this.timeUntilNextIdle = 0;
         this.idleAnimationTicks = 0;
         if (this.getIdleState() != KobekoEntity.IdleState.NONE.ordinal()) {
            this.setIdleState(KobekoEntity.IdleState.NONE.ordinal());
         }
      }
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

   public void updateArmorAttributes() {
      AttributeInstance defenseAttribute = this.getAttribute(ModAttributes.DEFENSE);
      if (defenseAttribute != null) {
         defenseAttribute.removeModifier(HELMET_DEFENSE_MODIFIER_ID);
         defenseAttribute.removeModifier(CHESTPLATE_DEFENSE_MODIFIER_ID);
         ItemStack helmet = this.getHelmetStack();
         if (helmet.getItem() instanceof IKobekoArmor armorItem) {
            defenseAttribute.addTransientModifier(
               new AttributeModifier(HELMET_DEFENSE_MODIFIER_ID, (double)armorItem.getDefense(), Operation.ADD_VALUE)
            );
         }

         ItemStack chestplate = this.getChestplateStack();
         if (chestplate.getItem() instanceof IKobekoArmor armorItem) {
            defenseAttribute.addTransientModifier(
               new AttributeModifier(CHESTPLATE_DEFENSE_MODIFIER_ID, (double)armorItem.getDefense(), Operation.ADD_VALUE)
            );
         }
      }
   }

   private void handleFaint() {
      if (this.isFainted()) {
         if (this.faintTicks > 0) {
            this.faintTicks--;
         } else {
            this.revive(0.25F);
         }
      }
   }

   public float getYawFromDirection(Vec3 pDirection) {
      double dX = pDirection.x();
      double dZ = pDirection.z();
      return (float)(Mth.atan2(dZ, dX) * 180.0F / (float)Math.PI) - 90.0F;
   }

   public void updateWeaponAttributes() {
      AttributeInstance speedAttribute = this.getAttribute(Attributes.MOVEMENT_SPEED);
      if (speedAttribute != null) {
         speedAttribute.removeModifier(WEAPON_SPEED_MODIFIER_ID);
         if (this.isHoldingWeapon()) {
            ItemStack weapon = this.getWeaponStack();
            if (!weapon.isEmpty()) {
               double attackSpeedModifier = mainHandModifiers(weapon, Attributes.ATTACK_SPEED).mapToDouble(AttributeModifier::amount).findFirst().orElse(0.0);
               if (attackSpeedModifier < -2.6) {
                  AttributeModifier speedModifier = new AttributeModifier(WEAPON_SPEED_MODIFIER_ID, -0.15, Operation.ADD_MULTIPLIED_BASE);
                  this.setHeavyWeapon(true);
                  speedAttribute.addPermanentModifier(speedModifier);
               } else {
                  this.setHeavyWeapon(false);
               }
            }
         }
      }
   }

   protected void handleRotation() {
      int tickCount = (Integer)this.entityData.get(ROTATION_TICK_COUNT);
      int duration = (Integer)this.entityData.get(TURN_DURATION);
      if (tickCount < duration) {
         this.entityData.set(ROTATION_TICK_COUNT, tickCount + 1);
         float targetYaw = this.getTargetYaw();
         float targetPitch = this.getTargetPitch();
         KobekoEntity.TurnDirection turnDirection = KobekoEntity.TurnDirection.values()[this.entityData.get(TURN_DIRECTION)];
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

   public boolean doHurtTarget(Entity pTarget) {
      ItemStack weapon = this.getWeaponStack();
      float totalDamage = 1.0F;
      if (!weapon.isEmpty()) {
         totalDamage = (float)((double)totalDamage + mainHandModifiers(weapon, Attributes.ATTACK_DAMAGE).mapToDouble(AttributeModifier::amount).sum());
      }

      DamageSource attackSource = this.damageSources().mobAttack(this);
      if (pTarget instanceof LivingEntity livingTarget && this.level() instanceof ServerLevel serverLevel) {
         totalDamage = EnchantmentHelper.modifyDamage(serverLevel, weapon, livingTarget, attackSource, totalDamage);
      }

      if (this.getCurrentAbility() == KobekoEntity.Ability.HEAVY_ATTACK) {
         totalDamage *= 2.0F;
      }

      if (this.getHelmetStack().getItem() == ModItems.RAKOTH_KOBEKO_HELMET.get()
         && this.getChestplateStack().getItem() == ModItems.RAKOTH_KOBEKO_CHESTPLATE.get()) {
         this.spawnShockwave(this.position(), 0.0F, 180.0F, 5.0F, totalDamage, 10);
         this.spawnSmashedGroundEffect(Vec3.ZERO, 1.0F, 50);
         this.spawnGroundEffects(Vec3.ZERO, 2.0F, 5, 2, 0);
         this.level()
            .playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(), this.getSoundSource(), 2.0F, 1.0F);
      }

      if (this.distanceToSqr(pTarget) < 25.0) {
         boolean hasBeenHurt = pTarget.hurt(attackSource, totalDamage);
         if (hasBeenHurt && this.level() instanceof ServerLevel serverLevel) {
            EnchantmentHelper.doPostAttackEffects(serverLevel, pTarget, attackSource);
         }

         return hasBeenHurt;
      } else {
         return false;
      }
   }

   public BehaviorStatus updateRepositioningMovement(LivingEntity target, float minDistance, float maxDistance, double speedModifier) {
      if (this.isAttacking()) {
         return BehaviorStatus.FAILURE;
      } else if (this.getTamedStance() == KobekoEntity.TamedStance.FOLLOWING) {
         return BehaviorStatus.FAILURE;
      } else if (target != null && target.isAlive()) {
         if (this.getNavigation().isDone()) {
            double distanceSq = this.distanceToSqr(target);
            if (distanceSq < (double)(minDistance * minDistance)) {
               Vec3 retreatPos = DefaultRandomPos.getPosAway(this, 16, 7, target.position());
               if (retreatPos != null) {
                  this.getNavigation().moveTo(retreatPos.x, retreatPos.y, retreatPos.z, speedModifier);
               }
            } else if (distanceSq > (double)(maxDistance * maxDistance)) {
               this.getNavigation().moveTo(target, speedModifier);
            } else {
               Vec3 vecToTarget = target.position().subtract(this.position());
               Vec3 strafeDir = new Vec3(-vecToTarget.z(), 0.0, vecToTarget.x()).normalize();
               if (this.random.nextBoolean()) {
                  strafeDir = strafeDir.reverse();
               }

               Vec3 finalStrafeDir = strafeDir;
               Vec3 strafePos = RandomPos.generateRandomPos(
                  this, () -> this.blockPosition().offset(Mth.floor(finalStrafeDir.x * 8.0), 0, Mth.floor(finalStrafeDir.z * 8.0))
               );
               if (strafePos != null) {
                  this.getNavigation().moveTo(strafePos.x, strafePos.y, strafePos.z, speedModifier * 0.8);
               }
            }
         }

         return this.getNavigation().isInProgress() ? BehaviorStatus.RUNNING : BehaviorStatus.SUCCESS;
      } else {
         this.getNavigation().stop();
         return BehaviorStatus.FAILURE;
      }
   }

   public BehaviorStatus updateRepositioningMovement() {
      float minDistance = 8.0F;
      float maxDistance = 15.0F;
      double speedModifier = 1.0;
      return this.updateRepositioningMovement(this.getTarget(), minDistance, maxDistance, speedModifier);
   }

   public boolean hurt(DamageSource pSource, float pAmount) {
      float amount = Mth.clamp(pAmount, 0.0F, 30.0F);
      if (pSource.is(DamageTypes.GENERIC_KILL)) {
         return super.hurt(pSource, pAmount);
      } else if (this.isFainted()) {
         return false;
      } else if (this.getCurrentAbility() == KobekoEntity.Ability.GUARD && pSource.getEntity() != null && this.hasLineOfSight(pSource.getEntity())) {
         this.tookDamageThisTick = true;
         return false;
      } else if (this.getCurrentAbility() == KobekoEntity.Ability.TAUNT && pSource.getEntity() != null && this.hasLineOfSight(pSource.getEntity())) {
         this.tookDamageThisTick = true;
         return false;
      } else if (this.getCurrentAbility() == KobekoEntity.Ability.STAGGER) {
         return false;
      } else {
         if (!this.isTame()) {
            Entity attacker = pSource.getEntity();
            if (attacker instanceof Player) {
               return super.hurt(pSource, pAmount);
            }

            if (attacker instanceof Mob) {
               amount *= 2.0F;
            }
         }

         if (!this.level().isClientSide) {
            List<ItemStack> armorList = List.of(this.getHelmetStack(), this.getChestplateStack());
            float protectionValue = this.armorProtection(armorList, pSource);
            if (protectionValue > 0) {
               amount = CombatRules.getDamageAfterMagicAbsorb(amount, (float)protectionValue);
            }
         }

         this.staggerHealth -= (double)amount;
         if (this.staggerHealth <= 0.0) {
            this.staggerHealth = 50.0;
            this.setCurrentAbility(KobekoEntity.Ability.STAGGER);
         }

         return super.hurt(pSource, amount);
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

   public void spawnSmashedGroundEffect(Vec3 offset, float radius, int duration) {
      this.spawnSmashedGroundEffect(this.position(), offset, radius, duration);
   }

   public void spawnSmashedGroundEffect(Vec3 anchor, Vec3 offset, float radius, int duration) {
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

   public double tryAttack() {
      if (this.getTarget() != null
         && this.isHoldingWeapon()
         && this.getTarget().isAlive()
         && !this.isAttacking()
         && this.tickCount - this.lastAttack >= 100
         && !this.getWeaponStack().isEmpty()) {
         double score = 0.0;
         if (this.getHealth() / this.getMaxHealth() > 0.5F) {
            score = 10.0;
         }

         if (this.getTarget() instanceof AbstractLargeMonster<?, ?> largeMonster && largeMonster.getCurrentStaggerState() != largeMonster.getNoneStagger()) {
            score *= 10.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryHeavyAttack() {
      if (this.getTarget() != null
         && this.isHoldingWeapon()
         && this.getTarget().isAlive()
         && !this.isAttacking()
         && this.tickCount - this.lastHeavyAttack >= 200
         && !this.getWeaponStack().isEmpty()) {
         double score = 0.0;
         if (this.distanceToSqr(this.getTarget()) > 36.0 && this.getHealth() / this.getMaxHealth() > 0.5F) {
            score = 10.0;
         }

         if (this.getTarget() instanceof AbstractLargeMonster<?, ?> largeMonster && largeMonster.getCurrentStaggerState() != largeMonster.getNoneStagger()) {
            score *= 10.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryGuard() {
      if (this.getTarget() != null
         && this.isHoldingWeapon()
         && this.getTarget().isAlive()
         && this.tickCount - this.lastGuard >= 50
         && !this.getWeaponStack().isEmpty()) {
         double score = 0.0;
         if (!this.isAttacking()) {
            label77: {
               if (this.getTarget() instanceof AbstractLargeMonster<?, ?> largeMonster
                  && largeMonster.isAttackAbility()
                  && largeMonster.getTarget() == this
                  && largeMonster.getCurrentStaggerState() == largeMonster.getNoneStagger()) {
                  score = 10.0;
                  break label77;
               }

               if (this.getTarget() instanceof LargeMonsterPartEntity<?> part
                  && part.parent.isAttackAbility()
                  && part.parent.getTarget() == this
                  && part.parent.getCurrentStaggerState() == part.parent.getNoneStagger()) {
                  score = 10.0;
                  break label77;
               }

               if (this.distanceToSqr(this.getTarget()) < 9.0 && this.getTarget() instanceof Mob mob && mob.getTarget() == this) {
                  score = 15.0;
               }
            }

            if (this.getTarget() instanceof SkrytheEntity skrythe && skrythe.getCurrentAbility() == SkrytheEntity.Ability.SEISMIC_ROAR) {
               score = 100.0;
            }
         } else if (this.getAttackState() == KobekoEntity.AttackState.CHARGE.ordinal()
            && this.getTarget() instanceof AbstractLargeMonster<?, ?> largeMonster
            && largeMonster.getTarget() == this
            && largeMonster.isAttackAbility()) {
            score = 10.0;
         }

         if (this.getTarget().hasEffect(ModEffects.BLINDED) && !(this.getTarget() instanceof Warden) || this.distanceToSqr(this.getTarget()) > 400.0) {
            score = 0.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryHeal() {
      if (this.getOwner() != null
         && this.getOwner().isAlive()
         && !this.isAttacking()
         && this.tickCount - this.lastHeal >= 400
         && this.hasGadget((Item)ModItems.VIGOR_BELT.get())) {
         double score = 0.0;
         double healthPercentage = (double)(this.getOwner().getHealth() / this.getOwner().getMaxHealth());
         if (healthPercentage <= 0.5) {
            score = 5.0;
         }

         return score * (1.0 / (healthPercentage * healthPercentage));
      } else {
         return 0.0;
      }
   }

   public double tryTaunt() {
      if (this.getOwner() != null
         && this.getOwner().isAlive()
         && !this.isAttacking()
         && this.tickCount - this.lastTaunt >= 400
         && this.hasGadget((Item)ModItems.TAUNT_SHIELD.get())) {
         double score = 0.0;
         double healthPercentage = (double)(this.getOwner().getHealth() / this.getOwner().getMaxHealth());
         if (healthPercentage <= 0.6F) {
            score = 5.0;
         }

         return score * (1.0 / (healthPercentage * healthPercentage));
      } else {
         return 0.0;
      }
   }

   public double trySelfHeal() {
      if (this.getOwner() != null
         && this.getOwner().isAlive()
         && !this.isAttacking()
         && this.tickCount - this.lastSelfHeal >= 400
         && this.hasGadget((Item)ModItems.VIGOR_BELT.get())) {
         double score = 0.0;
         double healthPercentage = (double)(this.getHealth() / this.getMaxHealth());
         if (healthPercentage <= 0.5) {
            score = 5.0;
         }

         return score * (1.0 / (healthPercentage * healthPercentage));
      } else {
         return 0.0;
      }
   }

   public double tryFlash() {
      if (this.getTarget() != null
         && this.getTarget().isAlive()
         && !this.isAttacking()
         && this.tickCount - this.lastFlash >= 600
         && this.hasGadget((Item)ModItems.FLASH_BUNDLE.get())) {
         double score = 0.0;
         if (this.distanceToSqr(this.getTarget()) > 100.0) {
            score = 1.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public double tryHorn() {
      if (this.getTarget() != null
         && this.getTarget().isAlive()
         && !this.isAttacking()
         && this.tickCount - this.lastHorn >= 400
         && this.hasGadget((Item)ModItems.WHISTLEWIND_HORN.get())) {
         double score = 1.0;
         if (this.distanceToSqr(this.getTarget()) < 100.0) {
            score = 0.0;
         }

         return score;
      } else {
         return 0.0;
      }
   }

   public BehaviorStatus startAttack() {
      this.setCurrentAbility(KobekoEntity.Ability.ATTACK);
      this.lastAttack = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startTaunt() {
      this.setCurrentAbility(KobekoEntity.Ability.TAUNT);
      this.lastTaunt = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startHorn() {
      this.setCurrentAbility(KobekoEntity.Ability.HORN);
      this.lastHorn = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startFlash() {
      this.setCurrentAbility(KobekoEntity.Ability.FLASH);
      this.lastFlash = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startHeavyAttack() {
      this.setCurrentAbility(KobekoEntity.Ability.HEAVY_ATTACK);
      this.lastHeavyAttack = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startGuard() {
      this.setCurrentAbility(KobekoEntity.Ability.GUARD);
      this.lastGuard = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startHeal() {
      this.setCurrentAbility(KobekoEntity.Ability.HEAL);
      this.lastHeal = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   public BehaviorStatus startSelfHeal() {
      this.setCurrentAbility(KobekoEntity.Ability.SELF_HEAL);
      this.lastSelfHeal = this.tickCount;
      return BehaviorStatus.SUCCESS;
   }

   private void setupAnimationStates() {
      this.idleAnimation();
      this.attackAnimation();
      this.guardAnimation();
      this.staggerAnimation();
      this.healAnimation();
      this.faintAnimation();
      this.flashAnimation();
      this.tauntAnimation();
      this.hornAnimation();
      this.sitAnimation();
   }

   private void sitAnimation() {
      if (this.getTamedStance() == KobekoEntity.TamedStance.SITTING) {
         if (!this.sitStartAnimation.isStarted()) {
            this.sitStartAnimation.start(this.tickCount);
            this.sitEndAnimation.stop();
         }
      } else if (this.wasSittingLastTick && !this.sitEndAnimation.isStarted()) {
         this.sitEndAnimation.start(this.tickCount);
         this.sitStartAnimation.stop();
      }

      this.wasSittingLastTick = this.getTamedStance() == KobekoEntity.TamedStance.SITTING;
   }

   private void idleAnimation() {
      if (!this.isFainted()) {
         if (!this.idleAnimation.isStarted()) {
            this.idleAnimation.start(this.tickCount);
         }
      } else {
         this.idleAnimation.stop();
      }

      if (this.getIdleState() == KobekoEntity.IdleState.GESTURE_1.ordinal()) {
         if (!this.gesture1Animation.isStarted()) {
            this.gesture1Animation.start(this.tickCount);
         }
      } else {
         this.gesture1Animation.stop();
      }

      if (this.getIdleState() == KobekoEntity.IdleState.GESTURE_2.ordinal()) {
         if (!this.gesture2Animation.isStarted()) {
            this.gesture2Animation.start(this.tickCount);
         }
      } else {
         this.gesture2Animation.stop();
      }

      if (this.getIdleState() == KobekoEntity.IdleState.GESTURE_3.ordinal()) {
         if (!this.gesture3Animation.isStarted()) {
            this.gesture3Animation.start(this.tickCount);
         }
      } else {
         this.gesture3Animation.stop();
      }

      if (this.getIdleState() == KobekoEntity.IdleState.GESTURE_4.ordinal()) {
         if (!this.gesture4Animation.isStarted()) {
            this.gesture4Animation.start(this.tickCount);
         }
      } else {
         this.gesture4Animation.stop();
      }

      if (this.getIdleState() == KobekoEntity.IdleState.GESTURE_5.ordinal()) {
         if (!this.gesture5Animation.isStarted()) {
            this.gesture5Animation.start(this.tickCount);
         }
      } else {
         this.gesture5Animation.stop();
      }

      boolean shouldBeInHeavyIdle = this.isHoldingWeapon()
         && this.isHeavyWeapon()
         && (!this.isAttacking() || this.getAttackState() == KobekoEntity.AttackState.CHARGE.ordinal())
         && !this.getWeaponStack().isEmpty()
         && !this.isFainted()
         && this.getTamedStance() != KobekoEntity.TamedStance.SITTING;
      if (shouldBeInHeavyIdle) {
         if (this.heavyIdleState == KobekoEntity.HeavyIdleState.NONE || this.heavyIdleState == KobekoEntity.HeavyIdleState.ENDING) {
            this.heavyIdleState = KobekoEntity.HeavyIdleState.STARTING;
            this.heavyIdleStartAnimation.start(this.tickCount);
            this.heavyIdleEndAnimation.stop();
         }
      } else if (this.heavyIdleState == KobekoEntity.HeavyIdleState.STARTING || this.heavyIdleState == KobekoEntity.HeavyIdleState.IDLING) {
         this.heavyIdleState = KobekoEntity.HeavyIdleState.ENDING;
         this.heavyIdleStartAnimation.stop();
         this.heavyIdleAnimation.stop();
         this.heavyIdleEndAnimation.start(this.tickCount);
      }

      if (this.heavyIdleState == KobekoEntity.HeavyIdleState.STARTING) {
         if (this.heavyIdleStartAnimation.getAccumulatedTime() >= 250L) {
            this.heavyIdleState = KobekoEntity.HeavyIdleState.IDLING;
            this.heavyIdleAnimation.start(this.tickCount);
            this.heavyIdleStartAnimation.stop();
         }
      } else if (this.heavyIdleState == KobekoEntity.HeavyIdleState.ENDING && this.heavyIdleEndAnimation.getAccumulatedTime() >= 250L) {
         this.heavyIdleState = KobekoEntity.HeavyIdleState.NONE;
      }
   }

   private void attackAnimation() {
      if (this.getCurrentAbility() != KobekoEntity.Ability.ATTACK || this.getAttackState() != KobekoEntity.AttackState.FAST.ordinal()) {
         this.attackFastAnimation.stop();
      } else if (!this.attackFastAnimation.isStarted()) {
         this.attackFastAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != KobekoEntity.Ability.ATTACK || this.getAttackState() != KobekoEntity.AttackState.SLOW.ordinal()) {
         this.attackSlowAnimation.stop();
      } else if (!this.attackSlowAnimation.isStarted()) {
         this.attackSlowAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != KobekoEntity.Ability.HEAVY_ATTACK || this.getHeavyAttackState() != KobekoEntity.HeavyAttackState.START.ordinal()) {
         this.heavyAttackStartAnimation.stop();
      } else if (!this.heavyAttackStartAnimation.isStarted()) {
         this.heavyAttackStartAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != KobekoEntity.Ability.HEAVY_ATTACK || this.getHeavyAttackState() != KobekoEntity.HeavyAttackState.CHARGE.ordinal()) {
         this.heavyAttackChargeAnimation.stop();
      } else if (!this.heavyAttackChargeAnimation.isStarted()) {
         this.heavyAttackChargeAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != KobekoEntity.Ability.HEAVY_ATTACK || this.getHeavyAttackState() != KobekoEntity.HeavyAttackState.HIT.ordinal()) {
         this.heavyAttackHitAnimation.stop();
      } else if (!this.heavyAttackHitAnimation.isStarted()) {
         this.heavyAttackHitAnimation.start(this.tickCount);
      }
   }

   private void staggerAnimation() {
      if (this.getCurrentAbility() == KobekoEntity.Ability.STAGGER) {
         if (!this.staggerAnimation.isStarted()) {
            this.staggerAnimation.start(this.tickCount);
         }
      } else {
         this.staggerAnimation.stop();
      }
   }

   private void guardAnimation() {
      if (this.getCurrentAbility() != KobekoEntity.Ability.GUARD || this.getGuardState() != KobekoEntity.GuardState.HOLD.ordinal()) {
         this.guardAnimation.stop();
      } else if (!this.guardAnimation.isStarted()) {
         this.guardAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != KobekoEntity.Ability.GUARD || this.getGuardState() != KobekoEntity.GuardState.HIT.ordinal()) {
         this.guardHitAnimation.stop();
      } else if (!this.guardHitAnimation.isStarted()) {
         this.guardHitAnimation.start(this.tickCount);
      }
   }

   private void healAnimation() {
      if (this.getCurrentAbility() != KobekoEntity.Ability.HEAL || this.getHealState() != KobekoEntity.HealState.START.ordinal()) {
         this.healStartAnimation.stop();
      } else if (!this.healStartAnimation.isStarted()) {
         this.healStartAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != KobekoEntity.Ability.HEAL || this.getHealState() != KobekoEntity.HealState.CHARGE.ordinal()) {
         this.healChargeAnimation.stop();
      } else if (!this.healChargeAnimation.isStarted()) {
         this.healChargeAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != KobekoEntity.Ability.HEAL || this.getHealState() != KobekoEntity.HealState.THROW.ordinal()) {
         this.healThrowAnimation.stop();
      } else if (!this.healThrowAnimation.isStarted()) {
         this.healThrowAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() == KobekoEntity.Ability.SELF_HEAL) {
         if (!this.selfHealAnimation.isStarted()) {
            this.selfHealAnimation.start(this.tickCount);
         }
      } else {
         this.selfHealAnimation.stop();
      }
   }

   private void flashAnimation() {
      if (this.getCurrentAbility() == KobekoEntity.Ability.FLASH) {
         if (!this.flashAnimation.isStarted()) {
            this.flashAnimation.start(this.tickCount);
         }
      } else {
         this.flashAnimation.stop();
      }
   }

   private void faintAnimation() {
      if (this.getFaintState() == KobekoEntity.FaintState.FALL.ordinal()) {
         if (!this.faintFallAnimation.isStarted()) {
            this.faintFallAnimation.start(this.tickCount);
         }
      } else {
         this.faintFallAnimation.stop();
      }

      if (this.getFaintState() == KobekoEntity.FaintState.RECOVER.ordinal()) {
         if (!this.faintRecoverAnimation.isStarted()) {
            this.faintRecoverAnimation.start(this.tickCount);
         }

         if (this.faintRecoverAnimation.getAccumulatedTime() >= 1000L) {
            this.setFaintState(KobekoEntity.FaintState.NONE.ordinal());
         }
      } else {
         this.faintRecoverAnimation.stop();
      }
   }

   private void tauntAnimation() {
      if (this.getCurrentAbility() != KobekoEntity.Ability.TAUNT || this.getTauntState() != KobekoEntity.TauntState.HOLD.ordinal()) {
         this.tauntHoldAnimation.stop();
      } else if (!this.tauntHoldAnimation.isStarted()) {
         this.tauntHoldAnimation.start(this.tickCount);
      }

      if (this.getCurrentAbility() != KobekoEntity.Ability.TAUNT || this.getTauntState() != KobekoEntity.TauntState.HIT.ordinal()) {
         this.tauntHitAnimation.stop();
      } else if (!this.tauntHitAnimation.isStarted()) {
         this.tauntHitAnimation.start(this.tickCount);
      }
   }

   private void hornAnimation() {
      if (this.getCurrentAbility() == KobekoEntity.Ability.HORN) {
         if (!this.hornAnimation.isStarted()) {
            this.hornAnimation.start(this.tickCount);
         }
      } else {
         this.hornAnimation.stop();
      }
   }

   protected void updateWalkAnimation(float pPartialTick) {
      float f;
      if (this.getPose() == Pose.STANDING
         && this.getCurrentAbility() != KobekoEntity.Ability.HEAVY_ATTACK
         && this.getHealState() != KobekoEntity.HealState.CHARGE.ordinal()
         && this.getTauntState() != KobekoEntity.TauntState.HIT.ordinal()) {
         f = Math.min(pPartialTick * 6.0F, 1.0F);
      } else {
         f = 0.0F;
      }

      this.walkAnimation.update(f, 0.2F);
   }

   public KobekoEntity.TamedBehavior getTamedBehavior() {
      return KobekoEntity.TamedBehavior.values()[this.entityData.get(TAMED_BEHAVIOR)];
   }

   public void setTamedBehavior(KobekoEntity.TamedBehavior behavior) {
      this.entityData.set(TAMED_BEHAVIOR, (byte)behavior.ordinal());
      this.refreshGoals();
      this.setHoldingWeapon(behavior != KobekoEntity.TamedBehavior.PASSIVE);
   }

   public KobekoEntity.TamedStance getTamedStance() {
      return KobekoEntity.TamedStance.values()[this.entityData.get(TAMED_STANCE)];
   }

   public void setTamedStance(KobekoEntity.TamedStance stance) {
      this.entityData.set(TAMED_STANCE, (byte)stance.ordinal());
      this.setOrderedToSit(stance == KobekoEntity.TamedStance.SITTING);
      this.refreshGoals();
   }

   public final KobekoEntity.Ability getCurrentAbility() {
      int ordinal = (Integer)this.entityData.get(ABILITY_STATE);
      return KobekoEntity.Ability.values()[ordinal];
   }

   public void setCurrentAbility(KobekoEntity.Ability ability) {
      if (!this.level().isClientSide()) {
         this.entityData.set(ABILITY_STATE, ability.ordinal());
      }
   }

   public int getGuardState() {
      return (Integer)this.entityData.get(GUARD_STATE);
   }

   public void setGuardState(int state) {
      this.entityData.set(GUARD_STATE, state);
   }

   public int getAttackState() {
      return (Integer)this.entityData.get(ATTACK_STATE);
   }

   public void setAttackState(int state) {
      this.entityData.set(ATTACK_STATE, state);
   }

   public int getHeavyAttackState() {
      return (Integer)this.entityData.get(HEAVY_ATTACK_STATE);
   }

   public void setHeavyAttackState(int state) {
      this.entityData.set(HEAVY_ATTACK_STATE, state);
   }

   public int getHealState() {
      return (Integer)this.entityData.get(HEAL_STATE);
   }

   public void setHealState(int state) {
      this.entityData.set(HEAL_STATE, state);
   }

   public int getFaintState() {
      return (Integer)this.entityData.get(FAINT_STATE);
   }

   public void setFaintState(int state) {
      this.entityData.set(FAINT_STATE, state);
   }

   public boolean isHeavyWeapon() {
      return (Boolean)this.entityData.get(HEAVY_WEAPON);
   }

   public void setHeavyWeapon(boolean heavy) {
      this.entityData.set(HEAVY_WEAPON, heavy);
   }

   public boolean isHoldingWeapon() {
      return (Boolean)this.entityData.get(HOLDING_WEAPON);
   }

   public void setHoldingWeapon(boolean holding) {
      this.entityData.set(HOLDING_WEAPON, holding);
      if (holding) {
         this.setHeldItemStack(this.getWeaponStack());
      } else {
         this.setHeldItemStack(ItemStack.EMPTY);
      }

      this.updateWeaponAttributes();
   }

   public KobekoEntity.Ability getNoneAbility() {
      return KobekoEntity.Ability.NONE;
   }

   @Override
   public boolean isAttacking() {
      return this.getCurrentAbility() != KobekoEntity.Ability.NONE;
   }

   public boolean isRotationManual() {
      return (Boolean)this.entityData.get(MANUAL_ROTAION);
   }

   public void setRotationManual(boolean manual) {
      if (!manual) {
         this.setTargetRotation(this.yBodyRot, 0.0F, 0);
      }

      this.entityData.set(MANUAL_ROTAION, manual);
   }

   public void setTargetRotation(float yaw, float pitch, int turnTicks, KobekoEntity.TurnDirection direction, boolean useSmoothing) {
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
      this.setTargetRotation(yaw, pitch, turnTicks, KobekoEntity.TurnDirection.SHORTEST, false);
   }

   public float getTargetYaw() {
      return (Float)this.entityData.get(TARGET_YAW);
   }

   public float getTargetPitch() {
      return (Float)this.entityData.get(TARGET_PITCH);
   }

   public boolean isFainted() {
      return (Boolean)this.entityData.get(IS_FAINTED);
   }

   public void revive(float healthPercentage) {
      if (!this.level().isClientSide && this.isFainted()) {
         this.entityData.set(IS_FAINTED, false);
         this.faintTicks = 0;
         this.setHealth(this.getMaxHealth() * healthPercentage);
         this.setFaintState(KobekoEntity.FaintState.RECOVER.ordinal());
         this.setTamedBehavior(this.lastBehavior);
         if (this.lastTargetUUID != null && this.level() instanceof ServerLevel serverLevel) {
            if (serverLevel.getEntity(this.lastTargetUUID) instanceof LivingEntity livingTarget && livingTarget.isAlive()) {
               this.setTarget(livingTarget);
            }

            this.lastTargetUUID = null;
         }
      }
   }

   public ItemStack getGadgetStack1() {
      return (ItemStack)this.entityData.get(GADGET_STACK_1);
   }

   public void setGadgetStack1(ItemStack stack) {
      this.entityData.set(GADGET_STACK_1, stack);
   }

   public ItemStack getGadgetStack2() {
      return (ItemStack)this.entityData.get(GADGET_STACK_2);
   }

   public void setGadgetStack2(ItemStack stack) {
      this.entityData.set(GADGET_STACK_2, stack);
   }

   public ItemStack getGadgetStack3() {
      return (ItemStack)this.entityData.get(GADGET_STACK_3);
   }

   public void setGadgetStack3(ItemStack stack) {
      this.entityData.set(GADGET_STACK_3, stack);
   }

   public ItemStack getHeldItemStack() {
      return (ItemStack)this.entityData.get(HELD_ITEM_STACK);
   }

   public void setHeldItemStack(ItemStack stack) {
      this.entityData.set(HELD_ITEM_STACK, stack);
   }

   public int getIdleState() {
      return (Integer)this.entityData.get(IDLE_STATE);
   }

   public void setIdleState(int state) {
      this.entityData.set(IDLE_STATE, state);
   }

   public int getTauntState() {
      return (Integer)this.entityData.get(TAUNT_STATE);
   }

   public void setTauntState(int state) {
      this.entityData.set(TAUNT_STATE, state);
   }

   public void setTarget(@Nullable LivingEntity pTarget) {
      if (pTarget == null) {
         super.setTarget(null);
      } else {
         LivingEntity finalTarget = pTarget;
         if (pTarget instanceof AbstractLargeMonster<?, ?> parentMonster) {
            finalTarget = this.findBestReachablePart(parentMonster);
         } else if (pTarget instanceof LargeMonsterPartEntity<?> part) {
            AbstractLargeMonster<?, ?> parentMonster = part.parent;
            if (part.getY() >= parentMonster.getY() + 4.0) {
               finalTarget = this.findBestReachablePart(parentMonster);
            }
         }

         super.setTarget(finalTarget);
      }
   }

   private LivingEntity findBestReachablePart(AbstractLargeMonster<?, ?> parentMonster) {
      List<LargeMonsterPartEntity> reachableParts = new ArrayList<>();

      for (LargeMonsterPartEntity part : parentMonster.getBodyParts()) {
         if (part.getY() < parentMonster.getY() + 1.0 && part.isAlive()) {
            reachableParts.add(part);
         }
      }

      Optional<LargeMonsterPartEntity> closestPartOptional = reachableParts.stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(this)));
      return (LivingEntity)(closestPartOptional.isPresent() ? closestPartOptional.get() : parentMonster);
   }

   public KobekoVariant getVariant() {
      return KobekoVariant.getById(this.getTypeVariant() & 0xFF);
   }

   private int getTypeVariant() {
      return (Integer)this.entityData.get(DATA_ID_TYPE_VARIANT);
   }

   private void setVariant(KobekoVariant variant) {
      this.entityData.set(DATA_ID_TYPE_VARIANT, variant.getId() & 0xFF);
   }

   public SpawnGroupData finalizeSpawn(
      ServerLevelAccessor pLevel, DifficultyInstance pDifficulty, MobSpawnType pReason, @Nullable SpawnGroupData pSpawnData
   ) {
      KobekoVariant variant = (KobekoVariant)Util.getRandom(KobekoVariant.values(), this.random);
      this.setVariant(variant);
      return super.finalizeSpawn(pLevel, pDifficulty, pReason, pSpawnData);
   }

   /** The main-hand modifiers of a stack for one attribute (1.20.1's getAttributeModifiers(MAINHAND).get(attribute)). */
   private static Stream<AttributeModifier> mainHandModifiers(ItemStack stack, Holder<Attribute> attribute) {
      return stack.getAttributeModifiers()
         .modifiers()
         .stream()
         .filter(entry -> entry.slot().test(EquipmentSlot.MAINHAND) && entry.attribute().is(attribute))
         .map(ItemAttributeModifiers.Entry::modifier);
   }

   /** Enchantment protection from the given stacks only (upstream's EnchantmentHelper.getDamageProtection(list, source)). */
   private float armorProtection(List<ItemStack> stacks, DamageSource source) {
      MutableFloat protection = new MutableFloat(0.0F);
      if (this.level() instanceof ServerLevel serverLevel) {
         for (ItemStack stack : stacks) {
            for (Entry<Holder<Enchantment>> enchantment : stack.getTagEnchantments().entrySet()) {
               enchantment.getKey().value().modifyDamageProtection(serverLevel, enchantment.getIntValue(), stack, this, source, protection);
            }
         }
      }
      return protection.floatValue();
   }

   @Override
   public boolean isFood(ItemStack stack) {
      return stack.is(Items.WHEAT);
   }

   public boolean hasGadget(Item item) {
      return this.getGadgetStack1().getItem() == item || this.getGadgetStack2().getItem() == item || this.getGadgetStack3().getItem() == item;
   }

   public void tame(Player pPlayer) {
      super.tame(pPlayer);
      if (!this.level().isClientSide) {
         MinecraftServer server = this.level().getServer();
         if (server != null) {
            PetOwnershipSavedData.get(server).setOwnedKobeko(pPlayer.getUUID(), this.getUUID());
         }

         CompoundTag playerData = pPlayer.getPersistentData();
         playerData.putString("KobekoLastDim", this.level().dimension().location().toString());
         playerData.putLong("KobekoLastPos", this.blockPosition().asLong());
      }
   }

   public static enum Ability {
      NONE,
      ATTACK,
      GUARD,
      STAGGER,
      HEAVY_ATTACK,
      HEAL,
      SELF_HEAL,
      FLASH,
      TAUNT,
      HORN;
   }

   public static enum AttackState {
      NONE,
      CHARGE,
      FAST,
      SLOW;
   }

   public static enum FaintState {
      NONE,
      FALL,
      RECOVER;
   }

   public static enum GuardState {
      NONE,
      HOLD,
      HIT;
   }

   public static enum HealState {
      NONE,
      START,
      CHARGE,
      THROW;
   }

   public static enum HeavyAttackState {
      NONE,
      START,
      CHARGE,
      HIT;
   }

   public static enum HeavyIdleState {
      NONE,
      STARTING,
      IDLING,
      ENDING;
   }

   public static enum IdleState {
      NONE,
      GESTURE_1,
      GESTURE_2,
      GESTURE_3,
      GESTURE_4,
      GESTURE_5;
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

   public static enum TauntState {
      NONE,
      HOLD,
      HIT;
   }

   public static enum TurnDirection {
      SHORTEST,
      RIGHT,
      LEFT;
   }
}
