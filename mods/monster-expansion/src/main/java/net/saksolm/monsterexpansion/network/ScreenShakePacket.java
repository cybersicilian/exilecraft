package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.client.RoarShakeHandler;
import net.saksolm.monsterexpansion.client.ShakeEasing;

public class ScreenShakePacket {
   public final int duration;
   public final float intensity;
   public final ShakeEasing easing;

   public ScreenShakePacket(int duration, float intensity, ShakeEasing easing) {
      this.duration = duration;
      this.intensity = intensity;
      this.easing = easing;
   }

   public ScreenShakePacket(int duration, float intensity) {
      this(duration, intensity, ShakeEasing.CONSTANT);
   }

   public static void encode(ScreenShakePacket pkt, FriendlyByteBuf buf) {
      buf.writeInt(pkt.duration);
      buf.writeFloat(pkt.intensity);
      buf.writeEnum(pkt.easing);
   }

   public static ScreenShakePacket decode(FriendlyByteBuf buf) {
      int duration = buf.readInt();
      float intensity = buf.readFloat();
      ShakeEasing easing = (ShakeEasing)buf.readEnum(ShakeEasing.class);
      return new ScreenShakePacket(duration, intensity, easing);
   }

   public static void handle(ScreenShakePacket pkt, Supplier<Context> ctx) {
      ctx.get().enqueueWork(() -> {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            RoarShakeHandler.startShake(pkt.duration, pkt.intensity, pkt.easing);
         }
      });
      ctx.get().setPacketHandled(true);
   }
}
