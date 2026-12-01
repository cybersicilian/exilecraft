package net.saksolm.monsterexpansion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME,
   value = {Dist.CLIENT}
)
public class ClientFlashHandler {
   private static int flashTicks = 0;
   private static int invertTicks = 0;
   private static final int MAX_FLASH_TICKS = 60;
   private static final int INVERT_DURATION = 0;

   public static void triggerFlashbangSequence() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameRenderer.currentEffect() == null) {
         invertTicks = 0;
         flashTicks = 60;
      }
   }

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent.Post event) {
      if (flashTicks > 0) {
         flashTicks--;
      }
   }

   @SubscribeEvent
   public static void onRenderGuiOverlay(Pre event) {
      if (invertTicks <= 0 && flashTicks > 0) {
         float alpha = (float)flashTicks / 60.0F;
         alpha = Math.min(alpha * 1.2F, 0.85F);
         int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
         int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
         GuiGraphics guiGraphics = event.getGuiGraphics();
         int alphaInt = (int)(alpha * 255.0F);
         int color = alphaInt << 24 | 16777215;
         guiGraphics.fill(0, 0, screenWidth, screenHeight, color);
      }
   }
}
