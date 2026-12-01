package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class CloakedEffectEvents {
   @SubscribeEvent
   public static void onTargetSet(LivingChangeTargetEvent event) {
      if (event.getNewTarget() instanceof Player player && player.hasEffect((MobEffect)ModEffects.CLOAKED.get())) {
         event.setNewTarget(null);
      }
   }
}
