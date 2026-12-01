package net.saksolm.monsterexpansion.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Adapter giving upstream's packet handlers the shape of Forge's NetworkEvent.Context over NeoForge's IPayloadContext. */
public final class PacketContext {
   private final IPayloadContext context;

   public PacketContext(IPayloadContext context) {
      this.context = context;
   }

   public void enqueueWork(Runnable work) {
      this.context.enqueueWork(work);
   }

   /** The sending player for a serverbound packet; null on the client. */
   public ServerPlayer getSender() {
      return this.context.player() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
   }

   public void setPacketHandled(boolean handled) {
   }

   public IPayloadContext raw() {
      return this.context;
   }
}
