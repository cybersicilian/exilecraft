package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.capabilities.IWeaponActionState;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.config.RollConfig;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.item.GreatSwordActionItem;

public class RollPacket {
   public static final ResourceLocation ROLL_ANIM = new ResourceLocation("monsterexpansion", "animations/roll.json");
   public static final int ROLL_DURATION_TICKS = 27;
   private final float strafeInput;
   private final float forwardInput;

   public RollPacket(float strafeInput, float forwardInput) {
      this.strafeInput = strafeInput;
      this.forwardInput = forwardInput;
   }

   public RollPacket(FriendlyByteBuf buf) {
      this.strafeInput = buf.readFloat();
      this.forwardInput = buf.readFloat();
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeFloat(this.strafeInput);
      buf.writeFloat(this.forwardInput);
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(
         () -> {
            ServerPlayer player = context.getSender();
            if (player != null && RollConfig.enableRoll) {
               player.getCapability(ModCapabilities.ROLL_DATA)
                  .ifPresent(
                     rollCap -> {
                        if (rollCap.getCooldown() <= 0 && !rollCap.isRolling() && player.onGround()) {
                           boolean rollAllowed = true;
                           ItemStack mainHandItem = player.getMainHandItem();
                           if (mainHandItem.getItem() instanceof GreatSwordActionItem greatsword) {
                              LazyOptional<IWeaponActionState> weaponStateOpt = player.getCapability(ModCapabilities.WEAPON_ACTION_STATE);
                              if (weaponStateOpt.isPresent()) {
                                 IWeaponActionState weaponState = (IWeaponActionState)weaponStateOpt.resolve().get();
                                 if (!greatsword.canRoll(weaponState)) {
                                    rollAllowed = false;
                                 } else {
                                    greatsword.forceIdle(weaponState, player.level());
                                 }
                              }
                           }

                           if (player.hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get()) || player.hasEffect((MobEffect)ModEffects.STUNNED.get())) {
                              rollAllowed = false;
                           }

                           if (!rollAllowed) {
                              return;
                           }

                           float f = this.forwardInput;
                           float s = this.strafeInput;
                           if (f == 0.0F && s == 0.0F) {
                              f = 1.0F;
                           }

                           Vec3 inputVec = new Vec3((double)s, 0.0, (double)f);
                           Vec3 rollDir = inputVec.yRot((float)Math.toRadians((double)(-player.getYRot()))).normalize();
                           double yawRad = Math.atan2(rollDir.z, rollDir.x);
                           float lockedYaw = (float)(Math.toDegrees(yawRad) - 90.0);
                           rollCap.setRolling(true);
                           rollCap.setTimer(27);
                           rollCap.setCooldown(RollConfig.rollCooldown);
                           rollCap.setRollYaw(lockedYaw);
                           MobEffectInstance flarevein = player.getEffect((MobEffect)ModEffects.FLAREVEIN.get());
                           if (flarevein != null) {
                              int newDuration = Math.max(1, flarevein.getDuration() - 200);
                              player.removeEffect((MobEffect)ModEffects.FLAREVEIN.get());
                              player.addEffect(
                                 new MobEffectInstance(
                                    (MobEffect)ModEffects.FLAREVEIN.get(), newDuration, flarevein.getAmplifier(), flarevein.isAmbient(), false, flarevein.showIcon()
                                 )
                              );
                           }

                           double speed = RollConfig.rollSpeed;
                           player.setDeltaMovement(rollDir.scale(speed));
                           player.hurtMarked = true;
                           player.connection.send(new ClientboundSetEntityMotionPacket(player));
                           player.causeFoodExhaustion(0.5F);
                           AnimationAPI.transitionTo(player, ROLL_ANIM, 27, false, lockedYaw, 2);
                        }
                     }
                  );
            }
         }
      );
      return true;
   }
}
