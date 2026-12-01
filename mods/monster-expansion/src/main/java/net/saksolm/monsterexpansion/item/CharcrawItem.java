package net.saksolm.monsterexpansion.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.core.Holder;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.ImmutableMultimap.Builder;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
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
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.item.client.CharcrawRenderer;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class CharcrawItem extends TieredItem implements ClientExtensionsProvider {
   private static final int CHARGE_DURATION = 31;
   private static final int HIT_FRAME_TICK = 30;
   private static final int COOLDOWN_TICKS = 100;
   private static final float EXPLOSION_DAMAGE = 15.0F;
   private static final double EXPLOSION_RADIUS = 4.0;
   private static final double FORWARD_DISTANCE = 2.75;
   private static final double UPWARD_OFFSET = 0.34;
   private static final int CRUNCH_TICK_1 = 5;
   private static final int CRUNCH_TICK_2 = 15;
   public static final ResourceLocation CHARGE_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/lance_charge.json");
   public static final ResourceLocation HIT_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/lance_hit.json");
   private final float attackDamage;
   private final float attackSpeedModifier;

   public CharcrawItem(Tier pTier, int pAttackDamageModifier, float pAttackSpeedModifier, Properties pProperties) {
      super(pTier, pProperties);
      this.attackDamage = (float)pAttackDamageModifier + pTier.getAttackDamageBonus();
      this.attackSpeedModifier = pAttackSpeedModifier;
   }

   public boolean hurtEnemy(ItemStack pStack, LivingEntity pTarget, LivingEntity pAttacker) {
      pStack.hurtAndBreak(1, pAttacker, player -> player.broadcastBreakEvent(EquipmentSlot.MAINHAND));
      return true;
   }

   public int getUseDuration(ItemStack pStack) {
      return 31;
   }

   public UseAnim getUseAnimation(ItemStack pStack) {
      return UseAnim.NONE;
   }

   public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pHand) {
      ItemStack itemstack = pPlayer.getItemInHand(pHand);
      pPlayer.startUsingItem(pHand);
      if (!pLevel.isClientSide() && pPlayer instanceof ServerPlayer serverPlayer) {
         AnimationAPI.play(pPlayer, CHARGE_ANIM, 56, true, -1.0F);
         ScreenShakePacket chargeShake = new ScreenShakePacket(30, 0.5F, ShakeEasing.EASE_IN_QUAD);
         ModNetwork.sendToPlayer(chargeShake, serverPlayer);
      }

      return InteractionResultHolder.consume(itemstack);
   }

   public void onUseTick(Level pLevel, LivingEntity pEntity, ItemStack pStack, int pRemainingUseDuration) {
      if (!pLevel.isClientSide && pEntity instanceof ServerPlayer serverPlayer) {
         int ticksUsed = this.getUseDuration(pStack) - pRemainingUseDuration;
         float lookAngle = pEntity.getYRot();
         Vec3 chargeCenter = pEntity.getEyePosition().add(Vec3.directionFromRotation(0.0F, lookAngle).scale(2.75)).add(0.0, 0.34, 0.0);
         if (ticksUsed >= 5 && ticksUsed < 30) {
            this.spawnChargingParticles(pLevel, serverPlayer, chargeCenter, ticksUsed);
         }

         if (ticksUsed == 5 || ticksUsed == 15) {
            pLevel.playSound(
               null,
               chargeCenter.x,
               chargeCenter.y,
               chargeCenter.z,
               (SoundEvent)ModSounds.GENERIC_PART_BREAK.get(),
               SoundSource.PLAYERS,
               0.6F,
               1.4F
            );
         }

         if (ticksUsed == 30) {
            this.spawnExplosion(pLevel, serverPlayer, chargeCenter);
            this.dealAoeDamage(pLevel, serverPlayer, chargeCenter);
            pLevel.playSound(
               null,
               chargeCenter.x,
               chargeCenter.y,
               chargeCenter.z,
               (SoundEvent)ModSounds.IGNATHOS_FIREBALL_IMPACT.get(),
               SoundSource.PLAYERS,
               1.0F,
               1.2F
            );
            ScreenShakePacket impactShake = new ScreenShakePacket(15, 5.0F, ShakeEasing.IMPACT);
            ModNetwork.sendToClientsTracking(impactShake, serverPlayer);
            ModNetwork.sendToPlayer(impactShake, serverPlayer);
            AnimationAPI.play(serverPlayer, HIT_ANIM, 15, false, -1.0F);
         }
      }
   }

   private void spawnChargingParticles(Level level, ServerPlayer player, Vec3 center, int ticksUsed) {
      RandomSource random = level.random;
      float progress = (float)ticksUsed / 30.0F;
      int count = 1 + (int)(progress * 3.0F);

      for (int i = 0; i < count; i++) {
         double angle = random.nextDouble() * Math.PI * 2.0;
         double elevation = (random.nextDouble() - 0.5) * Math.PI;
         double speed = 0.02 + random.nextDouble() * 0.04;
         double velX = Math.cos(angle) * Math.cos(elevation) * speed;
         double velY = Math.sin(elevation) * speed + 0.01;
         double velZ = Math.sin(angle) * Math.cos(elevation) * speed;
         GenericParticlePacket packet = new GenericParticlePacket(ParticleTypes.FLAME, center, new Vec3(velX, velY, velZ), true);
         ModNetwork.sendToClientsTracking(packet, player);
         ModNetwork.sendToPlayer(packet, player);
      }
   }

   public void releaseUsing(ItemStack pStack, Level pLevel, LivingEntity pLivingEntity, int pTimeLeft) {
      if (pLivingEntity instanceof Player player) {
         if (!pLevel.isClientSide()) {
            AnimationAPI.stop(player);
            if (player instanceof ServerPlayer sp) {
               ModNetwork.sendToPlayer(new ScreenShakePacket(0, 0.0F), sp);
            }
         }

         player.getCooldowns().addCooldown(this, 100);
      }

      super.releaseUsing(pStack, pLevel, pLivingEntity, pTimeLeft);
   }

   public ItemStack finishUsingItem(ItemStack pStack, Level pLevel, LivingEntity pLivingEntity) {
      if (pLivingEntity instanceof Player player) {
         if (!pLevel.isClientSide()) {
         }

         player.getCooldowns().addCooldown(this, 100);
      }

      return super.finishUsingItem(pStack, pLevel, pLivingEntity);
   }

   private void spawnExplosion(Level level, ServerPlayer player, Vec3 center) {
      RandomSource random = level.random;
      int particleCount = 30;

      for (int i = 0; i < particleCount; i++) {
         double angle = random.nextDouble() * Math.PI * 2.0;
         double elevation = (random.nextDouble() - 0.5) * Math.PI;
         double speed = 0.1 + random.nextDouble() * 0.4;
         double velX = Math.cos(angle) * Math.cos(elevation) * speed;
         double velY = Math.sin(elevation) * speed + 0.05;
         double velZ = Math.sin(angle) * Math.cos(elevation) * speed;
         double offsetX = (random.nextDouble() - 0.5) * 1.0;
         double offsetY = (random.nextDouble() - 0.5) * 1.0;
         double offsetZ = (random.nextDouble() - 0.5) * 1.0;
         GenericParticlePacket packet = new GenericParticlePacket(
            (ParticleOptions)ModParticles.FLAME_GLOB.get(), center.add(offsetX, offsetY, offsetZ), new Vec3(velX, velY, velZ), true
         );
         ModNetwork.sendToClientsTracking(packet, player);
         ModNetwork.sendToPlayer(packet, player);
      }
   }

   private void dealAoeDamage(Level level, Player owner, Vec3 center) {
      AABB area = new AABB(
         center.x - 4.0, center.y - 4.0, center.z - 4.0, center.x + 4.0, center.y + 4.0, center.z + 4.0
      );
      List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area, entity -> entity != owner && entity.isAlive());
      DamageSource source = level.damageSources().playerAttack(owner);

      for (LivingEntity target : targets) {
         double distSq = target.position().add(0.0, (double)target.getBbHeight() / 2.0, 0.0).distanceToSqr(center);
         if (distSq <= 16.0) {
            target.hurt(source, 15.0F);
         }
      }
   }

   public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
      Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
      builder.putAll(super.getAttributeModifiers(slot, stack));
      if (slot == EquipmentSlot.MAINHAND) {
         builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", (double)this.attackDamage, Operation.ADD_VALUE));
         builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", (double)this.attackSpeedModifier, Operation.ADD_VALUE));
      }

      return builder.build();
   }

   public boolean canAttackBlock(BlockState pState, Level pLevel, BlockPos pPos, Player pPlayer) {
      return !pPlayer.isCreative();
   }

   public int getEnchantmentValue() {
      return this.getTier().getEnchantmentValue();
   }

   public boolean isDamageable(ItemStack stack) {
      return false;
   }

   public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
      return enchantment.value().isPrimaryItem(new ItemStack(Items.DIAMOND_SWORD)) ? true : super.isPrimaryItemFor(stack, enchantment);
   }

   public Component getName(ItemStack pStack) {
      Style nameStyle = Style.EMPTY.withColor(TextColor.fromRgb(5716785)).withBold(false);
      return super.getName(pStack).copy().setStyle(nameStyle);
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.charcraw.description").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.charcraw.use")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(12086828)))
            .append(Component.translatable("tooltip.monsterexpansion.charcraw.use.details").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(14737632))))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.charcraw.flavor").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(new IClientItemExtensions() {
         private CharcrawRenderer renderer;

         public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (this.renderer == null) {
               this.renderer = new CharcrawRenderer();
            }

            return this.renderer;
         }
      });
   }
}
