package net.saksolm.monsterexpansion.client;

import net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;

public class RoarShakeHandler {
   private static int shakeTicks = 0;
   private static int shakeDuration = 0;
   private static float shakeIntensity = 0.0F;
   private static ShakeEasing shakeEasing = ShakeEasing.CONSTANT;

   public static void startShake(int duration, float intensity, ShakeEasing easing) {
      shakeDuration = duration;
      shakeTicks = duration;
      shakeIntensity = intensity;
      shakeEasing = easing;
   }

   public static void startShake(int duration, float intensity) {
      startShake(duration, intensity, ShakeEasing.CONSTANT);
   }

   public static void onClientTick(ClientTickEvent event) {
      if (event.phase == Phase.END && shakeTicks > 0) {
         shakeTicks--;
      }
   }

   public static void onRenderCamera(ComputeCameraAngles event) {
      if (shakeTicks > 0 && shakeDuration > 0) {
         float progress = 1.0F - (float)shakeTicks / (float)shakeDuration;
         float effectiveIntensity = shakeIntensity * shakeEasing.apply(progress);
         float shakeX = (float)(Math.random() - 0.5) * effectiveIntensity;
         float shakeY = (float)(Math.random() - 0.5) * effectiveIntensity;
         float shakeZ = (float)(Math.random() - 0.5) * effectiveIntensity;
         event.setPitch(event.getPitch() + shakeX);
         event.setYaw(event.getYaw() + shakeY);
         event.setRoll(event.getRoll() + shakeZ);
      }
   }
}
