package net.saksolm.monsterexpansion.item;

import net.minecraft.world.item.Item;
import java.util.Optional;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.ImmutableMultimap.Builder;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.capabilities.IWeaponActionState;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.item.client.DuskrendRenderer;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class DuskrendItem extends ActionWeaponItem implements ClientExtensionsProvider {
   private static final String IDLE = "IDLE";
   private static final String CHARGING = "CHARGING";
   private static final String COUNTERING = "COUNTERING";
   private static final int CHARGE_DURATION_TICKS = 5;
   private static final int COOLDOWN_TICKS = 20;
   private static final float COUNTER_DAMAGE = 10.0F;
   private static final float DASH_STRENGTH = 2.5F;
   private static final int DASH_TICKS = 16;
   private static final int DAMAGE_DELAY = 16;
   private static final int IFRAME_TICKS = 10;
   public static final ResourceLocation DASH_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/dagger_dash.json");
   public static final ResourceLocation GUARD_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/dagger_guard.json");
   private final float attackDamage;
   private final float attackSpeedModifier;

   public DuskrendItem(Tier tier, int attackDamageModifier, float attackSpeedModifier, Properties properties) {
      super(tier, properties);
      this.attackDamage = (float)attackDamageModifier + tier.getAttackDamageBonus();
      this.attackSpeedModifier = attackSpeedModifier;
   }

   @Override
   public boolean useVanillaLeftClick() {
      return true;
   }

   public boolean isDamageable(ItemStack stack) {
      return false;
   }

   public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
      if (slot == EquipmentSlot.MAINHAND) {
         Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
         builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", (double)this.attackDamage, Operation.ADD_VALUE));
         builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", (double)this.attackSpeedModifier, Operation.ADD_VALUE));
         return builder.build();
      } else {
         return super.getAttributeModifiers(slot, stack);
      }
   }

   public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
      stack.hurtAndBreak(1, attacker, e -> e.broadcastBreakEvent(EquipmentSlot.MAINHAND));
      return true;
   }

   @Override
   protected void tick(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick) {
      if (!level.isClientSide) {
         String currentAction = state.getCurrentAction();
         long actionDuration = currentTick - state.getActionStartTick();
         switch (currentAction) {
            case "IDLE":
               boolean rightClickHeld = state.getCustomData().getBoolean("RightClickHeld");
               if (rightClickHeld && !player.getCooldowns().isOnCooldown(this)) {
                  state.setCurrentAction("CHARGING");
                  state.setActionStartTick(currentTick);
                  state.syncToClient();
                  AnimationAPI.playLooping(player, GUARD_ANIM, 40, false, player.getYRot());
               }
               break;
            case "CHARGING":
               if (actionDuration >= 5L) {
                  state.setCurrentAction("IDLE");
                  state.syncToClient();
                  player.getCooldowns().addCooldown(this, 40);
                  AnimationAPI.stop(player);
               }

               boolean rightClickHeld = state.getCustomData().getBoolean("RightClickHeld");
               if (!rightClickHeld && actionDuration < 5L) {
                  state.setCurrentAction("IDLE");
                  state.syncToClient();
                  player.getCooldowns().addCooldown(this, 20);
                  AnimationAPI.stop(player);
               }
               break;
            case "COUNTERING":
               if (actionDuration == 16L && state.getCustomData().getBoolean("CounterPending")) {
                  state.getCustomData().putBoolean("CounterPending", false);
                  int targetId = state.getCustomData().getInt("CounterTargetId");
                  if (level.getEntity(targetId) instanceof LivingEntity target) {
                     DamageSource damageSource = level.damageSources().playerAttack(player);
                     float damage = this.isDualWielding(player) ? 20.0F : 10.0F;
                     target.hurt(damageSource, damage);
                     if (level instanceof ServerLevel serverLevel) {
                        double sparkX = target.getX();
                        double sparkY = target.getEyeY();
                        double sparkZ = target.getZ();
                        serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, sparkX, sparkY, sparkZ, 12, 0.3, 0.3, 0.3, 0.15);
                        serverLevel.sendParticles(ParticleTypes.CRIT, sparkX, sparkY, sparkZ, 8, 0.2, 0.2, 0.2, 0.1);
                     }
                  }
               }

               if (actionDuration >= 10L && state.getCustomData().contains("CounterIframe")) {
                  state.getCustomData().remove("CounterIframe");
               }

               if (actionDuration < 16L) {
                  float progress = 1.0F - (float)actionDuration / 16.0F;
                  float strength = 2.5F * progress * progress;
                  if (!player.onGround()) {
                     strength *= 0.5F;
                  }

                  float lockedYaw = state.getCustomData().getFloat("LockedYaw");
                  double yawRad = Math.toRadians((double)lockedYaw);
                  double motionX = -Math.sin(yawRad) * (double)strength;
                  double motionZ = Math.cos(yawRad) * (double)strength;
                  player.setDeltaMovement(motionX, player.getDeltaMovement().y, motionZ);
                  player.hurtMarked = true;
                  player.fallDistance = 0.0F;
               }

               if (actionDuration >= 16L) {
                  state.setCurrentAction("IDLE");
                  state.syncToClient();
               }
         }
      }
   }

   public void triggerCounter(Player player, LivingEntity attacker) {
      Level level = player.level();
      double yawRad = Math.atan2(player.getLookAngle().z, player.getLookAngle().x);
      float lockedYaw = (float)(Math.toDegrees(yawRad) - 90.0);
      AnimationAPI.play(player, DASH_ANIM, 17, false, lockedYaw);
      LivingEntity damageTarget;
      if (attacker instanceof AbstractLargeMonster<?, ?> largeMonster) {
         LargeMonsterPartEntity<?> closestPart = this.findClosestPart(player, largeMonster);
         damageTarget = (LivingEntity)(closestPart != null ? closestPart : attacker);
      } else {
         damageTarget = attacker;
      }

      level.playSound(null, player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.RHYZA_SLASH.get(), player.getSoundSource(), 2.0F, 1.2F);
      level.playSound(null, player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.RHYZA_CLAW_UNSTUCK.get(), player.getSoundSource(), 2.0F, 1.2F);
      if (level instanceof ServerLevel serverLevel) {
         double sparkX = (player.getX() + attacker.getX()) / 2.0;
         double sparkY = player.getY() + 1.0;
         double sparkZ = (player.getZ() + attacker.getZ()) / 2.0;
         serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, sparkX, sparkY, sparkZ, 12, 0.3, 0.3, 0.3, 0.15);
         serverLevel.sendParticles(ParticleTypes.CRIT, sparkX, sparkY, sparkZ, 8, 0.2, 0.2, 0.2, 0.1);
      }

      if (player instanceof ServerPlayer serverPlayer) {
         ScreenShakePacket impactShake = new ScreenShakePacket(15, 5.0F, ShakeEasing.IMPACT);
         ModNetwork.sendToClientsTracking(impactShake, serverPlayer);
         ModNetwork.sendToPlayer(impactShake, serverPlayer);
      }

      Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).ifPresent(state -> {
         state.getCustomData().putFloat("LockedYaw", lockedYaw);
         state.getCustomData().putInt("CounterTargetId", damageTarget.getId());
         state.getCustomData().putBoolean("CounterPending", true);
         state.getCustomData().putBoolean("CounterIframe", true);
         state.setCurrentAction("COUNTERING");
         state.setActionStartTick(level.getGameTime());
         state.syncToClient();
      });
      player.getCooldowns().addCooldown(this, 10);
   }

   public boolean isCharging(Player player) {
      return Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).map(state -> state.getCurrentAction().equals("CHARGING")).orElse(false);
   }

   private boolean isDualWielding(Player player) {
      return player.getMainHandItem().getItem() instanceof DuskrendItem && player.getOffhandItem().getItem() instanceof DuskrendItem;
   }

   private LargeMonsterPartEntity<?> findClosestPart(Player player, AbstractLargeMonster<?, ?> monster) {
      LargeMonsterPartEntity<?>[] parts = monster.getBodyParts();
      if (parts != null && parts.length != 0) {
         LargeMonsterPartEntity<?> closest = null;
         double closestDist = Double.MAX_VALUE;

         for (LargeMonsterPartEntity<?> part : parts) {
            double dist = part.distanceToSqr(player);
            if (dist < closestDist) {
               closestDist = dist;
               closest = part;
            }
         }

         return closest;
      } else {
         return null;
      }
   }

   @Override
   public boolean shouldBlockMovement(String currentAction) {
      return currentAction.equals("COUNTERING");
   }

   @Override
   protected boolean onActionPress(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick) {
      return false;
   }

   @Override
   protected boolean onActionRelease(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick) {
      return false;
   }

   @Override
   protected void onActionHold(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick, int holdDuration) {
   }

   public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
      return slotChanged || oldStack.getItem() != newStack.getItem();
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.duskrend.description").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.duskrend.counter")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(12086828)))
            .append(Component.translatable("tooltip.monsterexpansion.duskrend.counter.details").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(14737632))))
      );
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.duskrend.dual_wield")
            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(12086828)))
            .append(
               Component.translatable("tooltip.monsterexpansion.duskrend.dual_wield.details").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(14737632)))
            )
      );
      pTooltipComponents.add(Component.literal(""));
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.duskrend.flavor").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(8026746)).withItalic(true))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }

   public Component getName(ItemStack pStack) {
      Style nameStyle = Style.EMPTY.withColor(TextColor.fromRgb(9055202)).withBold(false);
      return super.getName(pStack).copy().setStyle(nameStyle);
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(new IClientItemExtensions() {
         private DuskrendRenderer renderer;

         public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (this.renderer == null) {
               this.renderer = new DuskrendRenderer();
            }

            return this.renderer;
         }
      });
   }
}
