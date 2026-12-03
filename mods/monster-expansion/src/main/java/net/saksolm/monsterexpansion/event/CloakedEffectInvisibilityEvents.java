package net.saksolm.monsterexpansion.event;

import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent.Pre;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.effect.ModEffects;

/**
 * A cloaked creature isn't drawn, and neither is its shadow (drawn after the model, from the renderer's radius). The
 * renderer's own radius is put back before the next creature it draws that isn't cloaked, or at the end of the frame.
 * Before (Exilecraft FPS pass, 2 Dec) every living render set every renderer's shadow to 0.5 by reflection, whatever
 * its own size.
 */
@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class CloakedEffectInvisibilityEvents {
   /** Renderers whose shadow is hidden this frame, with their own radius. */
   private static final Map<EntityRenderer<?>, Float> HIDDEN = new IdentityHashMap<>();
   private static Field shadowRadiusField;
   private static boolean reflectionFailed = false;

   @SubscribeEvent
   public static void onRenderLivingPre(Pre<?, ?> event) {
      EntityRenderer<?> renderer = event.getRenderer();
      if (event.getEntity().hasEffect(ModEffects.CLOAKED)) {
         if (!HIDDEN.containsKey(renderer)) {
            Float own = shadowRadius(renderer);
            if (own != null && setShadowRadius(renderer, 0.0F)) {
               HIDDEN.put(renderer, own);
            }
         }
         event.setCanceled(true);
      } else if (!HIDDEN.isEmpty()) {
         Float own = HIDDEN.remove(renderer);
         if (own != null) {
            setShadowRadius(renderer, own);
         }
      }
   }

   @SubscribeEvent
   public static void onFrameEnd(RenderLevelStageEvent event) {
      if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && !HIDDEN.isEmpty()) {
         HIDDEN.forEach(CloakedEffectInvisibilityEvents::setShadowRadius);
         HIDDEN.clear();
      }
   }

   private static Field field() {
      if (reflectionFailed) {
         return null;
      }
      try {
         if (shadowRadiusField == null) {
            shadowRadiusField = ObfuscationReflectionHelper.findField(EntityRenderer.class, "shadowRadius");
            shadowRadiusField.setAccessible(true);
         }
         return shadowRadiusField;
      } catch (Exception e) {
         fail();
         return null;
      }
   }

   private static Float shadowRadius(EntityRenderer<?> renderer) {
      Field f = field();
      try {
         return f == null ? null : f.getFloat(renderer);
      } catch (Exception e) {
         fail();
         return null;
      }
   }

   private static boolean setShadowRadius(EntityRenderer<?> renderer, float radius) {
      Field f = field();
      try {
         if (f != null) {
            f.setFloat(renderer, radius);
            return true;
         }
      } catch (Exception e) {
         fail();
      }
      return false;
   }

   private static void fail() {
      MonsterExpansion.LOGGER
         .warn("Could not access shadowRadius field. Shadows will not be hidden for cloaked entities. This is expected with mods like Iris/Oculus.");
      reflectionFailed = true;
   }
}
