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
      // The cheap tests first: the shader-pack test is reflective, and most frames want no copy at all.
      Stage stage = event.getStage();
      if (stage == Stage.AFTER_CUTOUT_BLOCKS) {
         if (DistortionFboManager.sceneWanted() && !ShaderPackCompat.isShaderPackActive()) {
            DistortionFboManager.captureScene();
         }
      } else if (stage == Stage.AFTER_ENTITIES) {
         if (DistortionFboManager.sceneWithEntitiesWanted() && !ShaderPackCompat.isShaderPackActive()) {
            DistortionFboManager.captureSceneAfterEntities();
         }
      }
   }
}
