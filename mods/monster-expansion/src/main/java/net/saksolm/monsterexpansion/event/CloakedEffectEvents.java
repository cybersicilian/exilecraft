package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class CloakedEffectEvents {
   @SubscribeEvent
   public static void onTargetSet(LivingChangeTargetEvent event) {
      if (event.getNewAboutToBeSetTarget() instanceof Player player && player.hasEffect(ModEffects.CLOAKED)) {
         event.setNewAboutToBeSetTarget(null);
      }
   }
}
