package net.saksolm.monsterexpansion.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.data.MonsterRefManager;
import net.saksolm.monsterexpansion.data.MonsterologyDataManager;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;
import net.saksolm.monsterexpansion.screen.entry.MonsterologyEntry;

public class ClientboundMonsterologyPacket {
   private final List<MonsterologyEntry> entries;

   public ClientboundMonsterologyPacket(List<MonsterologyEntry> entries) {
      this.entries = entries;
   }

   public static void encode(ClientboundMonsterologyPacket msg, FriendlyByteBuf buf) {
      buf.writeInt(msg.entries.size());

      for (MonsterologyEntry e : msg.entries) {
         buf.writeResourceLocation(e.refId());
         buf.writeComponent(e.title());
         buf.writeComponent(e.type());
         buf.writeInt(e.threatLevel());
         buf.writeInt(e.sortOrder());
         buf.writeBoolean(e.biomeTag() != null);
         if (e.biomeTag() != null) {
            buf.writeResourceLocation(e.biomeTag());
         }

         buf.writeBoolean(e.hasElementalEffectiveness());
         buf.writeBoolean(e.hasHitzones());
         buf.writeBoolean(e.silhouetteTexture() != null);
         if (e.silhouetteTexture() != null) {
            buf.writeResourceLocation(e.silhouetteTexture());
         }

         buf.writeBoolean(e.hitzoneTexture() != null);
         if (e.hitzoneTexture() != null) {
            buf.writeResourceLocation(e.hitzoneTexture());
         }

         buf.writeInt(e.iceEffectiveness());
         buf.writeInt(e.fireEffectiveness());
         buf.writeComponent(e.lore());
         buf.writeComponent(e.fightingTips());
         buf.writeInt(e.drops().size());

         for (MonsterologyEntry.DropData d : e.drops()) {
            buf.writeItem(d.item());
            buf.writeInt(d.rarity());
            buf.writeUtf(d.range());
            buf.writeUtf(d.chance());
            buf.writeBoolean(d.tailDrop());
         }
      }
   }

   public static ClientboundMonsterologyPacket decode(FriendlyByteBuf buf) {
      int count = buf.readInt();
      List<MonsterologyEntry> entries = new ArrayList<>(count);

      for (int i = 0; i < count; i++) {
         ResourceLocation refId = buf.readResourceLocation();
         Component title = buf.readComponent();
         Component type = buf.readComponent();
         int threat = buf.readInt();
         int sort = buf.readInt();
         ResourceLocation biomeTag = buf.readBoolean() ? buf.readResourceLocation() : null;
         boolean hasEffectiveness = buf.readBoolean();
         boolean hasHitzones = buf.readBoolean();
         ResourceLocation silhouette = buf.readBoolean() ? buf.readResourceLocation() : null;
         ResourceLocation hitzones = buf.readBoolean() ? buf.readResourceLocation() : null;
         int iceEffectiveness = buf.readInt();
         int fireEffectiveness = buf.readInt();
         Component lore = buf.readComponent();
         Component tips = buf.readComponent();
         int dropCount = buf.readInt();
         List<MonsterologyEntry.DropData> drops = new ArrayList<>(dropCount);

         for (int j = 0; j < dropCount; j++) {
            ItemStack item = buf.readItem();
            int rarity = buf.readInt();
            String range = buf.readUtf();
            String chance = buf.readUtf();
            boolean tail = buf.readBoolean();
            drops.add(new MonsterologyEntry.DropData(item, rarity, range, chance, tail));
         }

         MonsterRef ref = MonsterRefManager.INSTANCE.get(refId);
         if (ref == null) {
            ref = new MonsterRef(Component.literal("Unknown"), refId, refId, refId, false, 1.0F);
         }

         entries.add(
            new MonsterologyEntry(
               refId,
               ref,
               title,
               type,
               threat,
               sort,
               biomeTag,
               hasEffectiveness,
               hasHitzones,
               silhouette,
               hitzones,
               iceEffectiveness,
               fireEffectiveness,
               lore,
               tips,
               List.copyOf(drops)
            )
         );
      }

      return new ClientboundMonsterologyPacket(entries);
   }

   public static void handle(ClientboundMonsterologyPacket msg, Supplier<Context> ctx) {
      ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MonsterologyDataManager.INSTANCE.acceptSynced(msg.entries)));
      ctx.get().setPacketHandled(true);
   }
}
