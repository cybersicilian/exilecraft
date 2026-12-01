package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class FrostveinEffectEvents {
   @SubscribeEvent
   public static void onLivingTick(LivingTickEvent event) {
      if (event.getEntity() instanceof Player player) {
         if (!player.level().isClientSide()) {
            MobEffectInstance instance = player.getEffect((MobEffect)ModEffects.FROSTVEIN.get());
            if (instance != null) {
               if (instance.isVisible()) {
                  player.removeEffect((MobEffect)ModEffects.FROSTVEIN.get());
                  player.addEffect(
                     new MobEffectInstance(
                        (MobEffect)ModEffects.FROSTVEIN.get(), instance.getDuration(), instance.getAmplifier(), instance.isAmbient(), false, instance.showIcon()
                     )
                  );
               }
            }
         }
      }
   }
}
