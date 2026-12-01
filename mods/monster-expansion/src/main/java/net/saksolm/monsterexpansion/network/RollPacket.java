package net.saksolm.monsterexpansion.network;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.api.PlayerRollEvent;
import net.saksolm.monsterexpansion.event.RollEventsServer;
import net.neoforged.neoforge.common.NeoForge;
import net.saksolm.monsterexpansion.capabilities.IWeaponActionState;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.config.RollConfig;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.item.GreatSwordActionItem;

public class RollPacket implements ModPacket {
   public static final ResourceLocation ROLL_ANIM = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/roll.json");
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

   public boolean handle(Supplier<PacketContext> supplier) {
      PacketContext context = supplier.get();
      context.enqueueWork(
         () -> {
            ServerPlayer player = context.getSender();
            if (player != null && RollConfig.enableRoll) {
               Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA))
                  .ifPresent(
                     rollCap -> {
                        if (rollCap.getCooldown() <= 0 && !rollCap.isRolling() && player.onGround()) {
                           boolean rollAllowed = true;
                           ItemStack mainHandItem = player.getMainHandItem();
                           if (mainHandItem.getItem() instanceof GreatSwordActionItem greatsword) {
                              Optional<IWeaponActionState> weaponStateOpt = Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE));
                              if (weaponStateOpt.isPresent()) {
                                 IWeaponActionState weaponState = (IWeaponActionState)weaponStateOpt.get();
                                 if (!greatsword.canRoll(weaponState)) {
                                    rollAllowed = false;
                                 } else {
                                    greatsword.forceIdle(weaponState, player.level());
                                 }
                              }
                           }

                           if (player.hasEffect(ModEffects.DISCOMBOBULATED) || player.hasEffect(ModEffects.STUNNED)) {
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
                           PlayerRollEvent.Start start = NeoForge.EVENT_BUS.post(
                              new PlayerRollEvent.Start(player, RollConfig.rollSpeed, RollEventsServer.ROLL_IFRAME_TICKS, 0.5F)
                           );
                           if (start.isCanceled()) {
                              return;
                           }

                           double speed = start.speed();
                           RollEventsServer.startIframes(player, start.iframeTicks());
                           rollCap.setRolling(true);
                           rollCap.setTimer(27);
                           rollCap.setCooldown(RollConfig.rollCooldown);
                           rollCap.setRollYaw(lockedYaw);
                           MobEffectInstance flarevein = player.getEffect(ModEffects.FLAREVEIN);
                           if (flarevein != null) {
                              int newDuration = Math.max(1, flarevein.getDuration() - 200);
                              player.removeEffect(ModEffects.FLAREVEIN);
                              player.addEffect(
                                 new MobEffectInstance(
                                    ModEffects.FLAREVEIN, newDuration, flarevein.getAmplifier(), flarevein.isAmbient(), false, flarevein.showIcon()
                                 )
                              );
                           }

                           player.setDeltaMovement(rollDir.scale(speed));
                           player.hurtMarked = true;
                           player.connection.send(new ClientboundSetEntityMotionPacket(player));
                           player.causeFoodExhaustion(start.exhaustion());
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
