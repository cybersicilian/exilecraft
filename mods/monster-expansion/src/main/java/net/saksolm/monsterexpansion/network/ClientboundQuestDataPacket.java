package net.saksolm.monsterexpansion.network;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.client.ClientQuestData;

public class ClientboundQuestDataPacket {
   private final Set<String> completedIds;
   private final Set<String> completedAdvancements;

   public ClientboundQuestDataPacket(Set<String> completedIds, Set<String> completedAdvancements) {
      this.completedIds = completedIds;
      this.completedAdvancements = completedAdvancements;
   }

   public static void encode(ClientboundQuestDataPacket msg, FriendlyByteBuf buf) {
      buf.writeInt(msg.completedIds.size());

      for (String id : msg.completedIds) {
         buf.writeUtf(id);
      }

      buf.writeInt(msg.completedAdvancements.size());

      for (String id : msg.completedAdvancements) {
         buf.writeUtf(id);
      }
   }

   public static ClientboundQuestDataPacket decode(FriendlyByteBuf buf) {
      int count = buf.readInt();
      Set<String> ids = new HashSet<>(count);

      for (int i = 0; i < count; i++) {
         ids.add(buf.readUtf());
      }

      int advCount = buf.readInt();
      Set<String> advIds = new HashSet<>(advCount);

      for (int i = 0; i < advCount; i++) {
         advIds.add(buf.readUtf());
      }

      return new ClientboundQuestDataPacket(ids, advIds);
   }

   public static void handle(ClientboundQuestDataPacket msg, Supplier<Context> ctx) {
      ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
               ClientQuestData.updateCompleted(msg.completedIds);
               ClientQuestData.updateAdvancements(msg.completedAdvancements);
            }));
      ctx.get().setPacketHandled(true);
   }
}
