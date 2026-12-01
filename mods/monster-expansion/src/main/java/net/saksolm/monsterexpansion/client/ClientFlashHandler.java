package net.saksolm.monsterexpansion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE,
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
   public static void onClientTick(ClientTickEvent event) {
      if (event.phase == Phase.END && flashTicks > 0) {
         flashTicks--;
      }
   }

   @SubscribeEvent
   public static void onRenderGuiOverlay(Pre event) {
      if (invertTicks <= 0 && flashTicks > 0) {
         float alpha = (float)flashTicks / 60.0F;
         alpha = Math.min(alpha * 1.2F, 0.85F);
         int screenWidth = event.getWindow().getGuiScaledWidth();
         int screenHeight = event.getWindow().getGuiScaledHeight();
         GuiGraphics guiGraphics = event.getGuiGraphics();
         int alphaInt = (int)(alpha * 255.0F);
         int color = alphaInt << 24 | 16777215;
         guiGraphics.fill(0, 0, screenWidth, screenHeight, color);
      }
   }
}
