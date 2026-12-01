package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class FrostveinEffectEvents {
   @SubscribeEvent
   public static void onLivingTick(EntityTickEvent.Pre event) {
      if (event.getEntity() instanceof Player player) {
         if (!player.level().isClientSide()) {
            MobEffectInstance instance = player.getEffect(ModEffects.FROSTVEIN);
            if (instance != null) {
               if (instance.isVisible()) {
                  player.removeEffect(ModEffects.FROSTVEIN);
                  player.addEffect(
                     new MobEffectInstance(
                        ModEffects.FROSTVEIN, instance.getDuration(), instance.getAmplifier(), instance.isAmbient(), false, instance.showIcon()
                     )
                  );
               }
            }
         }
      }
   }
}
