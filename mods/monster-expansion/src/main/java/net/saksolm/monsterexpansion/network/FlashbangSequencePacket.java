package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.client.ClientFlashHandler;

public class FlashbangSequencePacket {
   public static void encode(FlashbangSequencePacket message, FriendlyByteBuf buffer) {
   }

   public static FlashbangSequencePacket decode(FriendlyByteBuf buffer) {
      return new FlashbangSequencePacket();
   }

   public static void handle(FlashbangSequencePacket message, Supplier<Context> contextSupplier) {
      contextSupplier.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientFlashHandler::triggerFlashbangSequence));
      contextSupplier.get().setPacketHandled(true);
   }
}
