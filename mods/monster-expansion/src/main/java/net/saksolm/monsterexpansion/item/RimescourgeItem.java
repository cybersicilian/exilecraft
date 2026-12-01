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
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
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
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.custom.projectile.IceSpikeMarkerEntity;
import net.saksolm.monsterexpansion.item.client.RimescourgeRenderer;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RimescourgeItem extends TieredItem implements ClientExtensionsProvider {
   private static final int MAX_CHARGE_TICKS = 60;
   private static final int HIT_ANIM_DURATION = 20;
   private static final int COOLDOWN_TICKS = 100;
   private static final int FROSTVEIN_DURATION = 200;
   private static final int FROSTVEIN_MAX_AMP = 2;
   private static final int MIN_RINGS = 1;
   private static final int MAX_RINGS = 3;
   private static final int SPIKES_PER_RING = 8;
   private static final double INITIAL_RADIUS = 1.5;
   private static final double RADIUS_STEP = 1.5;
   private static final float MIN_LAUNCH_FORCE = 0.65F;
   private static final float MAX_LAUNCH_FORCE = 2.0F;
   private float lockedYaw = 0.0F;
   public static final ResourceLocation CHARGE_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/hammer_charge.json");
   public static final ResourceLocation HIT_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/hammer_hit.json");
   private final float attackDamage;
   private final float attackSpeedModifier;

   public RimescourgeItem(Tier pTier, int pAttackDamageModifier, float pAttackSpeedModifier, Properties pProperties) {
      super(pTier, pProperties);
      this.attackDamage = (float)pAttackDamageModifier + pTier.getAttackDamageBonus();
      this.attackSpeedModifier = pAttackSpeedModifier;
   }

   public boolean isDamageable(ItemStack stack) {
      return false;
   }

   public boolean hurtEnemy(ItemStack pStack, LivingEntity pTarget, LivingEntity pAttacker) {
      pStack.hurtAndBreak(1, pAttacker, player -> player.broadcastBreakEvent(EquipmentSlot.MAINHAND));
      if (!pAttacker.level().isClientSide() && pAttacker.getRandom().nextInt(3) == 0) {
         int currentAmplifier = -1;
         MobEffectInstance existingEffect = pTarget.getEffect(ModEffects.FROSTVEIN);
         if (existingEffect != null) {
            currentAmplifier = existingEffect.getAmplifier();
         }

         int newAmplifier = Math.min(currentAmplifier + 1, 2);
         pTarget.addEffect(new MobEffectInstance(ModEffects.FROSTVEIN, 200, newAmplifier, false, false, true));
      }

      return true;
   }

   public int getUseDuration(ItemStack pStack) {
      return 60;
   }

   public UseAnim getUseAnimation(ItemStack pStack) {
      return UseAnim.NONE;
   }

   public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pHand) {
      ItemStack itemstack = pPlayer.getItemInHand(pHand);
      pPlayer.startUsingItem(pHand);
      if (!pLevel.isClientSide()) {
         pPlayer.setDeltaMovement(new Vec3(0.0, pPlayer.getDeltaMovement().y, 0.0));
         pPlayer.hurtMarked = true;
         pPlayer.fallDistance = 0.0F;
         double yawRad = Math.atan2(pPlayer.getLookAngle().z, pPlayer.getLookAngle().x);
         this.lockedYaw = (float)(Math.toDegrees(yawRad) - 90.0);
         AnimationAPI.play(pPlayer, CHARGE_ANIM, 80, true, this.lockedYaw);
      }

      return InteractionResultHolder.consume(itemstack);
   }

   public void onUseTick(Level pLevel, LivingEntity pEntity, ItemStack pStack, int pRemainingUseDuration) {
      if (!pLevel.isClientSide && pEntity instanceof ServerPlayer) {
         pEntity.setDeltaMovement(0.0, pEntity.getDeltaMovement().y, 0.0);
         pEntity.hurtMarked = true;
      }
   }

   public void releaseUsing(ItemStack pStack, Level pLevel, LivingEntity pLivingEntity, int pTimeLeft) {
      if (pLivingEntity instanceof Player player) {
         int ticksUsed = this.getUseDuration(pStack) - pTimeLeft;
         if (!pLevel.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            this.executeSlam(pLevel, serverPlayer, pStack, ticksUsed);
         }

         player.getCooldowns().addCooldown(this, 100);
      }

      super.releaseUsing(pStack, pLevel, pLivingEntity, pTimeLeft);
   }

   public ItemStack finishUsingItem(ItemStack pStack, Level pLevel, LivingEntity pLivingEntity) {
      if (pLivingEntity instanceof Player player) {
         if (!pLevel.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            this.executeSlam(pLevel, serverPlayer, pStack, 60);
         }

         player.getCooldowns().addCooldown(this, 100);
      }

      return super.finishUsingItem(pStack, pLevel, pLivingEntity);
   }

   private void executeSlam(Level level, ServerPlayer player, ItemStack stack, int ticksCharged) {
      float chargeProgress = Mth.clamp((float)ticksCharged / 60.0F, 0.0F, 1.0F);
      AnimationAPI.play(player, HIT_ANIM, 20, true, -1.0F);
      Vec3 lookAngle = player.getLookAngle();
      Vec3 forwardDir = new Vec3(lookAngle.x, 0.0, lookAngle.z).normalize();
      Vec3 impactLocation = player.position().add(forwardDir.scale(2.0));
      this.spawnShockwave(level, player, impactLocation, chargeProgress);
      level.playSound(
         null,
         impactLocation.x,
         impactLocation.y,
         impactLocation.z,
         (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
         SoundSource.PLAYERS,
         0.5F + chargeProgress * 0.5F,
         1.2F
      );
      ScreenShakePacket impactShake = new ScreenShakePacket((int)(10.0F + chargeProgress * 10.0F), chargeProgress * 5.0F, ShakeEasing.IMPACT);
      ModNetwork.sendToClientsTracking(impactShake, player);
      ModNetwork.sendToPlayer(impactShake, player);
      float launchForce = 0.65F + chargeProgress * 1.35F;
      player.setDeltaMovement(player.getDeltaMovement().add(0.0, (double)launchForce, 0.0));
      player.hurtMarked = true;
      player.fallDistance = 0.0F;
      stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(player.getUsedItemHand()));
   }

   private void spawnShockwave(Level level, ServerPlayer player, Vec3 impactLocation, float chargeProgress) {
      int rings = 1 + Math.round(chargeProgress * 2.0F);

      for (int i = 0; i < rings; i++) {
         this.spawnSpikeRing(level, player, impactLocation, i);
         this.spawnShardParticles(level, player, impactLocation, i);
      }

      this.spawnSmallImpactParticles(level, player, impactLocation);
   }

   private void spawnSpikeRing(Level level, ServerPlayer player, Vec3 impactLocation, int ringIndex) {
      double currentRadius = 1.5 + (double)ringIndex * 1.5;
      int spikesInThisRing = 8 + ringIndex * 4;
      double angleOffset = ringIndex % 2 == 0 ? 0.0 : Math.PI / (double)spikesInThisRing;

      for (int i = 0; i < spikesInThisRing; i++) {
         double angle = (Math.PI * 2) / (double)spikesInThisRing * (double)i + angleOffset;
         double xOffset = Math.cos(angle) * currentRadius;
         double zOffset = Math.sin(angle) * currentRadius;
         double spawnX = impactLocation.x() + xOffset;
         double spawnZ = impactLocation.z() + zOffset;
         int blockX = Mth.floor(spawnX);
         int blockZ = Mth.floor(spawnZ);
         int groundY = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
         double impactY = impactLocation.y();
         if (!(Math.abs(impactY - (double)groundY) > 5.0)) {
            Vec3 spawnPos = new Vec3(spawnX, (double)groundY, spawnZ);
            float yaw = (float)(Mth.atan2(xOffset, zOffset) * (180.0 / Math.PI));
            IceSpikeMarkerEntity marker = new IceSpikeMarkerEntity(level, spawnPos, yaw, player);
            level.addFreshEntity(marker);
         }
      }
   }

   private void spawnShardParticles(Level level, ServerPlayer player, Vec3 impactLocation, int ringIndex) {
      int particleCount = 15 + ringIndex * 10;
      RandomSource random = level.random;

      for (int j = 0; j < particleCount; j++) {
         double randomAngle = random.nextDouble() * Math.PI * 2.0;
         Vec3 direction = new Vec3(Math.cos(randomAngle), 0.0, Math.sin(randomAngle));
         double upSpeed = 0.1 + random.nextDouble() * 0.3;
         double speed = 0.3 + random.nextDouble() * 0.5;
         Vec3 velocity = direction.scale(speed).add(0.0, upSpeed, 0.0);
         ColorParticleOptions options = new ColorParticleOptions((ParticleType<ColorParticleOptions>)ModParticles.ICE_SHARD.get(), 1.0F, 1.0F, 1.0F, 0.3F, -1);
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, impactLocation, velocity, true), player);
         ModNetwork.sendToPlayer(new GenericParticlePacket(options, impactLocation, velocity, true), player);
      }
   }

   private void spawnSmallImpactParticles(Level level, ServerPlayer player, Vec3 impactLocation) {
      int particleCount = 15;
      RandomSource random = level.random;

      for (int j = 0; j < particleCount; j++) {
         double randomAngle = random.nextDouble() * Math.PI * 2.0;
         Vec3 direction = new Vec3(Math.cos(randomAngle), 0.0, Math.sin(randomAngle));
         double speed = 0.5 + random.nextDouble() * 1.0;
         Vec3 velocity = direction.scale(speed).add(0.0, 0.1, 0.0);
         ColorParticleOptions options = new ColorParticleOptions((ParticleType<ColorParticleOptions>)ModParticles.CORE_MIST.get(), 1.0F, 1.0F, 1.0F, 0.3F, -1);
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, impactLocation, velocity, true), player);
         ModNetwork.sendToPlayer(new GenericParticlePacket(options, impactLocation, velocity, true), player);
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

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.rimescourge.description")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.rimescourge.effect.hit")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(12086828)))
            .append(
               Component.translatable("tooltip.monsterexpansion.rimescourge.effect.hit.details").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(14737632)))
            )
      );
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.rimescourge.effect.use")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(12086828)))
            .append(
               Component.translatable("tooltip.monsterexpansion.rimescourge.effect.use.details").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(14737632)))
            )
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.rimescourge.flavor").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }

   public Component getName(ItemStack pStack) {
      Style nameStyle = Style.EMPTY.withColor(TextColor.fromRgb(7918055)).withBold(false);
      return super.getName(pStack).copy().setStyle(nameStyle);
   }

   public int getEnchantmentValue() {
      return this.getTier().getEnchantmentValue();
   }

   public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
      return enchantment.value().isPrimaryItem(new ItemStack(Items.DIAMOND_SWORD)) ? true : super.isPrimaryItemFor(stack, enchantment);
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(new IClientItemExtensions() {
         private RimescourgeRenderer renderer;

         public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (this.renderer == null) {
               this.renderer = new RimescourgeRenderer();
            }

            return this.renderer;
         }
      });
   }
}
