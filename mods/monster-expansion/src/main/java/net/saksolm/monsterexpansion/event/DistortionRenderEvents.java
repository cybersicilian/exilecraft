package net.saksolm.monsterexpansion.event;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.client.DistortionFboManager;
import net.saksolm.monsterexpansion.client.ShaderPackCompat;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT},
   bus = Bus.GAME
)
public class DistortionRenderEvents {
   @SubscribeEvent
   public static void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ShaderPackCompat.isShaderPackActive()) {
         if (event.getStage() == Stage.AFTER_CUTOUT_BLOCKS) {
            DistortionFboManager.captureScene();
         } else if (event.getStage() == Stage.AFTER_ENTITIES) {
            DistortionFboManager.captureSceneAfterEntities();
         }
      }
   }
}
