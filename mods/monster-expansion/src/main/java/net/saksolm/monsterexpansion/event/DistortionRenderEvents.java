package net.saksolm.monsterexpansion.event;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent.Stage;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.client.DistortionFboManager;
import net.saksolm.monsterexpansion.client.ShaderPackCompat;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT},
   bus = Bus.FORGE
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
