package net.saksolm.monsterexpansion.event;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class RoarStunEffectClientEvents {
   private static boolean wasStunned = false;
   private static final ResourceLocation ROAR_SHADER = new ResourceLocation("monsterexpansion", "shaders/post/tunnel_blur.json");

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            boolean isStunned = mc.player.hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get());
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
      if (player.hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get())) {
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
         if (player != null && player.hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get())) {
            event.setCanceled(true);
            event.setSwingHand(false);
         }
      }
   }
}
