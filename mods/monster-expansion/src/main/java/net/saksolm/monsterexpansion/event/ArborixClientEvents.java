package net.saksolm.monsterexpansion.event;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent.Key;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.input.KeyInit;
import net.saksolm.monsterexpansion.network.ArborixCallPacket;
import net.saksolm.monsterexpansion.network.ModNetwork;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class ArborixClientEvents {
   private static final long CALL_COOLDOWN_MS = 500L;
   private static long lastCallTime = 0L;

   @SubscribeEvent
   public static void onKeyInput(Key event) {
      if (KeyInit.ARBORIX_CALL_KEY.consumeClick()) {
         long now = System.currentTimeMillis();
         if (now - lastCallTime < 500L) {
            return;
         }

         lastCallTime = now;
         ModNetwork.sendToServer(new ArborixCallPacket());
      }
   }
}
