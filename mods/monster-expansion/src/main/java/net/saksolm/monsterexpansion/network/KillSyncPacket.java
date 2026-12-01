package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.client.ClientKillTracker;

public class KillSyncPacket {
   private final ResourceLocation entityTypeId;
   private final int killCount;

   public KillSyncPacket(ResourceLocation entityTypeId, int killCount) {
      this.entityTypeId = entityTypeId;
      this.killCount = killCount;
   }

   public static void encode(KillSyncPacket pkt, FriendlyByteBuf buf) {
      buf.writeResourceLocation(pkt.entityTypeId);
      buf.writeInt(pkt.killCount);
   }

   public static KillSyncPacket decode(FriendlyByteBuf buf) {
      return new KillSyncPacket(buf.readResourceLocation(), buf.readInt());
   }

   public static void handle(KillSyncPacket pkt, Supplier<Context> ctx) {
      ctx.get().enqueueWork(() -> ClientKillTracker.setKillCount(pkt.entityTypeId, pkt.killCount));
      ctx.get().setPacketHandled(true);
   }
}
