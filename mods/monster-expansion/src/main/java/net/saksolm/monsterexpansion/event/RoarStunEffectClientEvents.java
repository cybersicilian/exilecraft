package net.saksolm.monsterexpansion.event;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class RoarStunEffectClientEvents {
   private static boolean wasStunned = false;
   private static final ResourceLocation ROAR_SHADER = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "shaders/post/tunnel_blur.json");

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent.Post event) {
      if (true) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            boolean isStunned = mc.player.hasEffect(ModEffects.DISCOMBOBULATED);
            if (isStunned && !wasStunned) {
               try {
                  mc.gameRenderer.loadEffect(ROAR_SHADER);
               } catch (Exception var4) {
                  MonsterExpansion.LOGGER.warn("Failed to load shader: " + ROAR_SHADER, var4);
               }
            } else if (!isStunned && wasStunned) {
               mc.gameRenderer.shutdownEffect();
            }

            wasStunned = isStunned;
         }
      }
   }

   @SubscribeEvent
   public static void onMovementInput(MovementInputUpdateEvent event) {
      Player player = event.getEntity();
      if (player.hasEffect(ModEffects.DISCOMBOBULATED)) {
         event.getInput().forwardImpulse = 0.0F;
         event.getInput().leftImpulse = 0.0F;
         event.getInput().jumping = false;
         event.getInput().shiftKeyDown = false;
      }
   }

   @SubscribeEvent
   public static void onMouseClick(InteractionKeyMappingTriggered event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (Minecraft.getInstance().screen == null) {
         if (player != null && player.hasEffect(ModEffects.DISCOMBOBULATED)) {
            event.setCanceled(true);
            event.setSwingHand(false);
         }
      }
   }
}
