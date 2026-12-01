package net.saksolm.monsterexpansion.event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class FlareveinEffectEvents {
   private static final Map<UUID, Vec3> previousPositions = new HashMap<>();

   @SubscribeEvent
   public static void onLivingTick(EntityTickEvent.Pre event) {
      if (event.getEntity() instanceof Player player) {
         if (!player.level().isClientSide()) {
            if (!player.hasEffect(ModEffects.FLAREVEIN)) {
               previousPositions.remove(player.getUUID());
            } else {
               MobEffectInstance instance = player.getEffect(ModEffects.FLAREVEIN);
               if (instance != null) {
                  int currentDuration = instance.getDuration();
                  if (currentDuration > 1) {
                     Vec3 currentPos = player.position();
                     Vec3 lastPos = previousPositions.getOrDefault(player.getUUID(), currentPos);
                     double distSqr = currentPos.distanceToSqr(lastPos);
                     boolean isMoving = distSqr > 4.0E-4;
                     previousPositions.put(player.getUUID(), currentPos);
                     int newDuration = currentDuration;
                     boolean shouldUpdate = false;
                     if (player.isSprinting()) {
                        newDuration = currentDuration - 2;
                        shouldUpdate = true;
                     } else if (isMoving) {
                        if (player.tickCount % 2 == 0) {
                           newDuration = currentDuration - 1;
                           shouldUpdate = true;
                        }
                     } else {
                        newDuration = currentDuration + 2;
                        shouldUpdate = true;
                     }

                     if (newDuration < 1) {
                        newDuration = 1;
                     }

                     if (shouldUpdate) {
                        MobEffectInstance newInstance = new MobEffectInstance(
                           ModEffects.FLAREVEIN, newDuration, instance.getAmplifier(), instance.isAmbient(), false, instance.showIcon()
                        );
                        player.removeEffect(ModEffects.FLAREVEIN);
                        player.addEffect(newInstance);
                     }
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerLogout(PlayerLoggedOutEvent event) {
      previousPositions.remove(event.getEntity().getUUID());
   }
}
