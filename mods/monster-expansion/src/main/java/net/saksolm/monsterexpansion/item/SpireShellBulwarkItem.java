package net.saksolm.monsterexpansion.item;

import net.saksolm.monsterexpansion.util.StackData;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.Item;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.ImmutableMultimap.Builder;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.ItemAbilities;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.item.client.SpireShellBulwarkRenderer;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.particles.options.BigDustParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class SpireShellBulwarkItem extends TieredItem implements ClientExtensionsProvider {
   private static final int SUNDERED_DURATION = 160;
   private static final int SUNDERED_AMPLIFIER = 0;
   private static final float MIN_RAM_DAMAGE = 4.0F;
   private static final float MAX_RAM_DAMAGE = 30.0F;
   private static final float RAM_KNOCKBACK = 1.5F;
   private static final int CRASH_COOLDOWN = 100;
   private static final double MIN_CHARGE_SPEED = 0.15;
   private static final double MAX_CHARGE_SPEED = 0.75;
   private static final float ACCELERATION_TIME = 100.0F;
   private static final double TURN_FACTOR = 0.12;
   private static final float MIN_ANIM_SPEED = 1.0F;
   private static final float MAX_ANIM_SPEED = 2.0F;
   public static final ResourceLocation CHARGE_ANIM_RIGHT = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/shield_charge_right.json");
   public static final ResourceLocation CHARGE_ANIM_LEFT = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/shield_charge_left.json");
   private final float attackDamage;
   private final float attackSpeedModifier;

   public SpireShellBulwarkItem(Tier pTier, int pAttackDamageModifier, float pAttackSpeedModifier, Properties pProperties) {
      super(pTier, pProperties);
      this.attackDamage = (float)pAttackDamageModifier + pTier.getAttackDamageBonus();
      this.attackSpeedModifier = pAttackSpeedModifier;
   }

   public boolean isDamageable(ItemStack stack) {
      return false;
   }

   public UseAnim getUseAnimation(ItemStack pStack) {
      return UseAnim.BLOCK;
   }

   public int getUseDuration(ItemStack pStack) {
      return 72000;
   }

   // 1.21.1 asks for the entity too; upstream's one-argument form overrode nothing, so the item was used for
   // zero ticks and its charge never built (exilecraft #1470).
   @Override
   public int getUseDuration(ItemStack pStack, LivingEntity entity) {
      return this.getUseDuration(pStack);
   }

   public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pHand) {
      ItemStack itemstack = pPlayer.getItemInHand(pHand);
      if (pPlayer.getCooldowns().isOnCooldown(this)) {
         return InteractionResultHolder.fail(itemstack);
      } else {
         pPlayer.startUsingItem(pHand);
         return InteractionResultHolder.consume(itemstack);
      }
   }

   public void onUseTick(Level pLevel, LivingEntity pLivingEntity, ItemStack pStack, int pRemainingUseDuration) {
      if (pLivingEntity instanceof Player player) {
         if (player.getCooldowns().isOnCooldown(this)) {
            player.stopUsingItem();
         } else {
            if (player.isSprinting()) {
               if (!StackData.read(pStack).getBoolean("IsCharging")) {
                  StackData.update(pStack, tag -> tag.putBoolean("IsCharging", true));
                  if (!pLevel.isClientSide) {
                     boolean isMainHand = player.getUsedItemHand() == InteractionHand.MAIN_HAND;
                     ResourceLocation anim = isMainHand ? CHARGE_ANIM_RIGHT : CHARGE_ANIM_LEFT;
                     AnimationAPI.playLooping(player, anim, 20, false, -1.0F);
                     AnimationAPI.setSpeed(player, 1.0F);
                  }
               }

               if (!player.onGround()) {
                  this.stopChargeAnimation(pLevel, player, pStack);
                  player.getCooldowns().addCooldown(this, 50);
                  player.stopUsingItem();
                  Vec3 currentVel = player.getDeltaMovement();
                  player.setDeltaMovement(currentVel.x * 0.1, currentVel.y, currentVel.z * 0.1);
                  player.hurtMarked = true;
                  return;
               }

               int durationUsed = this.getUseDuration(pStack) - pRemainingUseDuration;
               float progress = Mth.clamp((float)durationUsed / 100.0F, 0.0F, 1.0F);
               if (!pLevel.isClientSide) {
                  float animSpeed = Mth.lerp(progress, 1.0F, 2.0F);
                  AnimationAPI.setSpeed(player, animSpeed);
               }

               double currentSpeed = Mth.lerp((double)progress, 0.15, 0.75);
               float currentDamage = Mth.lerp(progress, 4.0F, 30.0F);
               Vec3 currentVel = player.getDeltaMovement();
               Vec3 lookVec = player.getLookAngle();
               Vec3 currentDir = new Vec3(currentVel.x, 0.0, currentVel.z);
               Vec3 targetDir = new Vec3(lookVec.x, 0.0, lookVec.z).normalize();
               Vec3 newVelocity;
               if (currentDir.lengthSqr() < 0.01) {
                  newVelocity = targetDir.scale(currentSpeed);
               } else {
                  currentDir = currentDir.normalize();
                  Vec3 steeredDir = currentDir.lerp(targetDir, 0.12).normalize();
                  newVelocity = steeredDir.scale(currentSpeed);
               }

               if (this.willHitWall(pLevel, player, newVelocity)) {
                  if (!pLevel.isClientSide) {
                     this.triggerCrash(pLevel, player, pStack);
                  }

                  return;
               }

               player.setDeltaMovement(newVelocity.x, currentVel.y, newVelocity.z);
               player.hurtMarked = true;
               this.spawnGroundEffects(pLevel, player, player.position(), Vec3.ZERO, 1.0F, 1, 2, 0, new Vec3(0.0, 0.1, 0.0), 1.0F, 1.0F);
               if (pRemainingUseDuration % 5 == 0) {
                  float pitch = 0.5F + progress * 0.3F;
                  pLevel.playSound(
                     null, player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.RAKOTH_GALLOP.get(), SoundSource.PLAYERS, 0.5F, pitch
                  );
               }

               if (!pLevel.isClientSide) {
                  AABB hitbox = player.getBoundingBox().inflate(1.0, 0.2, 1.0).move(newVelocity);
                  List<LivingEntity> targets = pLevel.getEntitiesOfClass(LivingEntity.class, hitbox, e -> e != player && e.isAlive() && !e.isAlliedTo(player));
                  boolean hitSomething = false;

                  for (LivingEntity target : targets) {
                     if (target.hurt(pLevel.damageSources().playerAttack(player), currentDamage)) {
                        hitSomething = true;
                        target.push(player.getLookAngle().x * 1.5, 0.4, player.getLookAngle().z * 1.5);
                        target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 160, 0));
                     }
                  }

                  if (hitSomething) {
                     this.triggerCrash(pLevel, player, pStack);
                  }
               }
            } else if (StackData.read(pStack).getBoolean("IsCharging")) {
               if (!player.getCooldowns().isOnCooldown(this)) {
                  player.getCooldowns().addCooldown(this, 50);
               }

               this.stopChargeAnimation(pLevel, player, pStack);
               player.stopUsingItem();
            }
         }
      }
   }

   private void stopChargeAnimation(Level level, Player player, ItemStack stack) {
      StackData.update(stack, tag -> tag.remove("IsCharging"));
      if (!level.isClientSide) {
         AnimationAPI.setSpeed(player, 1.0F);
         AnimationAPI.stop(player);
      }
   }

   private boolean willHitWall(Level level, Player player, Vec3 velocity) {
      double stepAddition = 0.0;
      AttributeInstance stepAttr = player.getAttribute(Attributes.STEP_HEIGHT);
      if (stepAttr != null) {
         stepAddition = stepAttr.getValue();
      }

      double rayHeight = 0.5 + stepAddition;
      Vec3 start = player.position().add(0.0, rayHeight, 0.0);
      Vec3 direction = new Vec3(velocity.x, 0.0, velocity.z).normalize();
      Vec3 end = start.add(direction.scale(1.2));
      BlockHitResult hit = level.clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, player));
      return hit.getType() == Type.BLOCK ? hit.getDirection().getAxis().isHorizontal() : false;
   }

   private void triggerCrash(Level level, Player player, ItemStack stack) {
      level.playSound(
         null, player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(), SoundSource.PLAYERS, 1.0F, 0.8F
      );
      this.stopChargeAnimation(level, player, stack);
      this.spawnGroundEffects(level, player, player.position(), Vec3.ZERO, 2.5F, 8, 15, 3, new Vec3(0.0, 0.2, 0.0), 2.0F, 1.5F);
      ModNetwork.sendToClientsTracking(new ScreenShakePacket(60, 1.0F, ShakeEasing.IMPACT), player);
      if (player instanceof ServerPlayer serverPlayer) {
         ModNetwork.sendToPlayer(new ScreenShakePacket(50, 5.0F, ShakeEasing.IMPACT), serverPlayer);
      }

      stack.hurtAndBreak(2, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
      player.getCooldowns().addCooldown(this, 100);
      player.stopUsingItem();
      player.setDeltaMovement(0.0, 0.0, 0.0);
      player.hurtMarked = true;
   }

   public void releaseUsing(ItemStack pStack, Level pLevel, LivingEntity pLivingEntity, int pTimeLeft) {
      if (pLivingEntity instanceof Player player) {
         if (StackData.read(pStack).getBoolean("IsCharging")) {
            this.stopChargeAnimation(pLevel, player, pStack);
         }

         if (player.isSprinting() && !player.getCooldowns().isOnCooldown(this)) {
            player.getCooldowns().addCooldown(this, 50);
         }
      }

      super.releaseUsing(pStack, pLevel, pLivingEntity, pTimeLeft);
   }

   public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
      return slotChanged || oldStack.getItem() != newStack.getItem();
   }

   public void spawnGroundEffects(
      Level level,
      LivingEntity sourceEntity,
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
      if (!level.isClientSide) {
         Vec3 rotatedOffset = offset.yRot(-sourceEntity.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 rotatedVelocityBias = velocityBias.yRot(-sourceEntity.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 centerPos = anchor.add(rotatedOffset);

         for (int i = 0; i < debrisCount; i++) {
            double angle = level.random.nextDouble() * 2.0 * Math.PI;
            double distance = level.random.nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               DebrisParticleOptions options = new DebrisParticleOptions(groundState);
               double randomX = (level.random.nextDouble() - 0.5) * 0.8 * (double)horizontalPower;
               double randomY = level.random.nextDouble() * 0.8 * (double)verticalPower;
               double randomZ = (level.random.nextDouble() - 0.5) * 0.8 * (double)horizontalPower;
               Vec3 finalVelocity = new Vec3(randomX, randomY, randomZ).add(rotatedVelocityBias);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, finalVelocity, true), sourceEntity);
               if (sourceEntity instanceof ServerPlayer player) {
                  ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, finalVelocity, true), player);
               }
            }
         }

         for (int ix = 0; ix < dustCount; ix++) {
            double angle = level.random.nextDouble() * 2.0 * Math.PI;
            double distance = level.random.nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               DustParticleOptions options = new DustParticleOptions(groundState);
               double randomX = (level.random.nextDouble() - 0.5) * 0.15 * (double)horizontalPower;
               double randomY = level.random.nextDouble() * 0.15 * (double)verticalPower;
               double randomZ = (level.random.nextDouble() - 0.5) * 0.15 * (double)horizontalPower;
               Vec3 finalVelocity = new Vec3(randomX, randomY, randomZ).add(rotatedVelocityBias);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, finalVelocity, true), sourceEntity);
               if (sourceEntity instanceof ServerPlayer player) {
                  ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, finalVelocity, true), player);
               }
            }
         }

         for (int ixx = 0; ixx < bigDustCount; ixx++) {
            double angle = level.random.nextDouble() * 2.0 * Math.PI;
            double distance = level.random.nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               BigDustParticleOptions options = new BigDustParticleOptions(groundState);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, rotatedVelocityBias, true), sourceEntity);
               if (sourceEntity instanceof ServerPlayer player) {
                  ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, rotatedVelocityBias, true), player);
               }
            }
         }
      }
   }

   public boolean canPerformAction(ItemStack stack, ItemAbility toolAction) {
      return toolAction == ItemAbilities.SHIELD_BLOCK;
   }

   public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
      return ItemModifiers.weapon(super.getDefaultAttributeModifiers(stack), (double)this.attackDamage, (double)this.attackSpeedModifier)
         .put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(ItemModifiers.id("spire_shell_bulwark.knockback_resistance"), 0.2, Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
         .build();
   }

   public boolean canAttackBlock(BlockState pState, Level pLevel, BlockPos pPos, Player pPlayer) {
      return !pPlayer.isCreative();
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.spireshellbulwark.description")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.spireshellbulwark.charge")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(12086828)))
            .append(
               Component.translatable("tooltip.monsterexpansion.spireshellbulwark.charge_details")
                  .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(14737632)))
            )
      );
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.spireshellbulwark.passive")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(12086828)))
            .append(
               Component.translatable("tooltip.monsterexpansion.spireshellbulwark.passive_details")
                  .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(14737632)))
            )
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.spireshellbulwark.flavor")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }

   public Component getName(ItemStack pStack) {
      Style nameStyle = Style.EMPTY.withColor(TextColor.fromRgb(13935475)).withBold(false);
      return super.getName(pStack).copy().setStyle(nameStyle);
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(new IClientItemExtensions() {
         private SpireShellBulwarkRenderer renderer;

         public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (this.renderer == null) {
               this.renderer = new SpireShellBulwarkRenderer();
            }

            return this.renderer;
         }
      });
   }
}
