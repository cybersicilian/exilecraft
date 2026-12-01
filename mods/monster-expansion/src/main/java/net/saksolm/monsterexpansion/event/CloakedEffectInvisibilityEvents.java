package net.saksolm.monsterexpansion.event;

import java.lang.reflect.Field;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLivingEvent.Post;
import net.neoforged.neoforge.client.event.RenderLivingEvent.Pre;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class CloakedEffectInvisibilityEvents {
   private static Field shadowRadiusField;
   private static boolean reflectionFailed = false;

   @SubscribeEvent
   public static void onRenderLivingPre(Pre event) {
      LivingEntity entity = event.getEntity();
      if (entity.hasEffect(ModEffects.CLOAKED)) {
         trySetShadowRadius(event.getRenderer(), 0.0F);
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onRenderLivingPost(Post event) {
      trySetShadowRadius(event.getRenderer(), 0.5F);
   }

   private static void trySetShadowRadius(EntityRenderer<?> entityRenderer, float radius) {
      if (!reflectionFailed) {
         try {
            if (shadowRadiusField == null) {
               shadowRadiusField = ObfuscationReflectionHelper.findField(EntityRenderer.class, "shadowRadius");
               shadowRadiusField.setAccessible(true);
            }

            shadowRadiusField.setFloat(entityRenderer, radius);
         } catch (Exception var3) {
            MonsterExpansion.LOGGER
               .warn("Could not access shadowRadius field. Shadows will not be hidden for cloaked entities. This is expected with mods like Iris/Oculus.");
            reflectionFailed = true;
         }
      }
   }
}
