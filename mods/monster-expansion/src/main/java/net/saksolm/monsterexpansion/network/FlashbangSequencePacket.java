package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.neoforged.api.distmarker.Dist;
import net.saksolm.monsterexpansion.util.DistExecutor;
import net.saksolm.monsterexpansion.client.ClientFlashHandler;

public class FlashbangSequencePacket implements ModPacket {
   public static void encode(FlashbangSequencePacket message, FriendlyByteBuf buffer) {
   }

   public static FlashbangSequencePacket decode(FriendlyByteBuf buffer) {
      return new FlashbangSequencePacket();
   }

   public static void handle(FlashbangSequencePacket message, Supplier<PacketContext> contextSupplier) {
      contextSupplier.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientFlashHandler::triggerFlashbangSequence));
      contextSupplier.get().setPacketHandled(true);
   }
}
