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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.SoundMineEntity;
import net.saksolm.monsterexpansion.item.client.HornOfTheShattercryRenderer;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.network.SoundPacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class HornOfTheShattercryItem extends TieredItem implements ClientExtensionsProvider {
   private static final int CHARGE_DURATION = 31;
   private static final int HIT_FRAME_TICK = 30;
   private static final int COOLDOWN_TICKS = 50;
   private static final double FORWARD_DISTANCE = 2.75;
   private static final double UPWARD_OFFSET = 0.34;
   public static final ResourceLocation CALL_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/horn_call.json");
   public static final ResourceLocation SPAWN_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/horn_spawn.json");
   private final float attackDamage;
   private final float attackSpeedModifier;

   public HornOfTheShattercryItem(Tier pTier, int pAttackDamageModifier, float pAttackSpeedModifier, Properties pProperties) {
      super(pTier, pProperties);
      this.attackDamage = (float)pAttackDamageModifier + pTier.getAttackDamageBonus();
      this.attackSpeedModifier = pAttackSpeedModifier;
   }

   public boolean isDamageable(ItemStack stack) {
      return false;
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
         AnimationAPI.play(pPlayer, CALL_ANIM, 31, true, -1.0F);
         ScreenShakePacket chargeShake = new ScreenShakePacket(30, 0.5F, ShakeEasing.EASE_IN_QUAD);
         ModNetwork.sendToPlayer(chargeShake, serverPlayer);
         SoundPacket chargeSound = new SoundPacket(((SoundEvent)ModSounds.HORN_OF_THE_SHATTERCRY_CHARGE.get()).getLocation(), true);
         ModNetwork.sendToClientsTracking(chargeSound, pPlayer);
         ModNetwork.sendToPlayer(chargeSound, serverPlayer);
      }

      return InteractionResultHolder.consume(itemstack);
   }

   public void onUseTick(Level pLevel, LivingEntity pEntity, ItemStack pStack, int pRemainingUseDuration) {
      if (!pLevel.isClientSide && pEntity instanceof ServerPlayer serverPlayer) {
         int ticksUsed = this.getUseDuration(pStack) - pRemainingUseDuration;
         float lookAngle = pEntity.getYRot();
         Vec3 chargeCenter = pEntity.getEyePosition().add(Vec3.directionFromRotation(0.0F, lookAngle).scale(2.75)).add(0.0, 0.34, 0.0);
         if (ticksUsed == 30) {
            this.stopChargeSound(serverPlayer);
            this.spawnSoundMine(pLevel, serverPlayer, chargeCenter.add(0.0, -1.0, 0.0));
            pLevel.playSound(
               null,
               chargeCenter.x,
               chargeCenter.y,
               chargeCenter.z,
               (SoundEvent)ModSounds.HORN_OF_THE_SHATTERCRY_FIRE.get(),
               SoundSource.PLAYERS,
               1.0F,
               1.2F
            );
            pLevel.playSound(null, chargeCenter.x, chargeCenter.y, chargeCenter.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0F, 1.2F);
            ScreenShakePacket impactShake = new ScreenShakePacket(15, 5.0F, ShakeEasing.IMPACT);
            ModNetwork.sendToClientsTracking(impactShake, serverPlayer);
            ModNetwork.sendToPlayer(impactShake, serverPlayer);
            AnimationAPI.play(serverPlayer, SPAWN_ANIM, 15, false, -1.0F);
         }
      }
   }

   public void releaseUsing(ItemStack pStack, Level pLevel, LivingEntity pLivingEntity, int pTimeLeft) {
      if (pLivingEntity instanceof Player player) {
         if (!pLevel.isClientSide()) {
            AnimationAPI.stop(player);
            if (player instanceof ServerPlayer sp) {
               ModNetwork.sendToPlayer(new ScreenShakePacket(0, 0.0F), sp);
               this.stopChargeSound(sp);
            }
         }

         player.getCooldowns().addCooldown(this, 50);
      }

      super.releaseUsing(pStack, pLevel, pLivingEntity, pTimeLeft);
   }

   public ItemStack finishUsingItem(ItemStack pStack, Level pLevel, LivingEntity pLivingEntity) {
      if (pLivingEntity instanceof Player player) {
         if (!pLevel.isClientSide()) {
         }

         player.getCooldowns().addCooldown(this, 50);
      }

      return super.finishUsingItem(pStack, pLevel, pLivingEntity);
   }

   private void stopChargeSound(ServerPlayer player) {
      SoundPacket stop = new SoundPacket(((SoundEvent)ModSounds.HORN_OF_THE_SHATTERCRY_CHARGE.get()).getLocation(), false);
      ModNetwork.sendToClientsTracking(stop, player);
      ModNetwork.sendToPlayer(stop, player);
   }

   private void spawnSoundMine(Level level, ServerPlayer player, Vec3 position) {
      SoundMineEntity mine = new SoundMineEntity(level, position, player);
      mine.setDeltaMovement(0.0, 0.2, 0.0);
      level.addFreshEntity(mine);
      GenericParticlePacket ripple = new GenericParticlePacket((ParticleOptions)ModParticles.SOUND_RIPPLE.get(), position, Vec3.ZERO, true);
      ModNetwork.sendToClientsTracking(ripple, player);
      ModNetwork.sendToPlayer(ripple, player);

      for (int i = 0; i < 10; i++) {
         double angle = level.random.nextDouble() * Math.PI * 2.0;
         double speed = 0.05 + level.random.nextDouble() * 0.1;
         Vec3 vel = new Vec3(Math.cos(angle) * speed, 0.02 + level.random.nextDouble() * 0.05, Math.sin(angle) * speed);
         GenericParticlePacket smoke = new GenericParticlePacket(ParticleTypes.SMOKE, position, vel, true);
         ModNetwork.sendToClientsTracking(smoke, player);
         ModNetwork.sendToPlayer(smoke, player);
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

   public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
      return enchantment.value().isPrimaryItem(new ItemStack(Items.DIAMOND_SWORD)) ? true : super.isPrimaryItemFor(stack, enchantment);
   }

   public Component getName(ItemStack pStack) {
      Style nameStyle = Style.EMPTY.withColor(TextColor.fromRgb(14720054)).withBold(false);
      return super.getName(pStack).copy().setStyle(nameStyle);
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.horn_of_shattercry.description")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.horn_of_shattercry.standing_use")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(12086828)))
            .append(
               Component.translatable("tooltip.monsterexpansion.horn_of_shattercry.projectile").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(14737632)))
            )
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.horn_of_shattercry.flavor")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(new IClientItemExtensions() {
         private HornOfTheShattercryRenderer renderer;

         public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (this.renderer == null) {
               this.renderer = new HornOfTheShattercryRenderer();
            }

            return this.renderer;
         }
      });
   }
}
