package net.saksolm.monsterexpansion.network;

import net.minecraft.network.chat.ComponentSerialization;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.saksolm.monsterexpansion.util.DistExecutor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.saksolm.monsterexpansion.data.MonsterRefManager;
import net.saksolm.monsterexpansion.data.QuestDataManager;
import net.saksolm.monsterexpansion.quest.reward.RewardEntry;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;
import net.saksolm.monsterexpansion.screen.entry.QuestEntry;

public class ClientboundQuestRegistryPacket implements ModPacket {
   private final Map<ResourceLocation, MonsterRef> monsterRefs;
   private final List<QuestEntry> assignments;
   private final List<QuestEntry> optionals;
   private final List<QuestEntry> events;

   public ClientboundQuestRegistryPacket(
      Map<ResourceLocation, MonsterRef> monsterRefs, List<QuestEntry> assignments, List<QuestEntry> optionals, List<QuestEntry> events
   ) {
      this.monsterRefs = monsterRefs;
      this.assignments = assignments;
      this.optionals = optionals;
      this.events = events;
   }

   public static void encode(ClientboundQuestRegistryPacket msg, RegistryFriendlyByteBuf buf) {
      buf.writeInt(msg.monsterRefs.size());

      for (Entry<ResourceLocation, MonsterRef> entry : msg.monsterRefs.entrySet()) {
         buf.writeResourceLocation(entry.getKey());
         MonsterRef ref = entry.getValue();
         ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, ref.name);
         buf.writeResourceLocation(ref.smallIcon);
         buf.writeResourceLocation(ref.bigIcon);
         buf.writeResourceLocation(ref.entityId);
         buf.writeBoolean(ref.tempered);
         buf.writeFloat(ref.scale);
      }

      writeQuestList(buf, msg.assignments);
      writeQuestList(buf, msg.optionals);
      writeQuestList(buf, msg.events);
   }

   public static ClientboundQuestRegistryPacket decode(RegistryFriendlyByteBuf buf) {
      int refCount = buf.readInt();
      Map<ResourceLocation, MonsterRef> refs = new HashMap<>(refCount);

      for (int i = 0; i < refCount; i++) {
         ResourceLocation key = buf.readResourceLocation();
         Component name = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
         ResourceLocation smallIcon = buf.readResourceLocation();
         ResourceLocation bigIcon = buf.readResourceLocation();
         ResourceLocation entityId = buf.readResourceLocation();
         boolean tempered = buf.readBoolean();
         float scale = buf.readFloat();
         refs.put(key, new MonsterRef(name, smallIcon, bigIcon, entityId, tempered, scale));
      }

      List<QuestEntry> assignments = readQuestList(buf, refs);
      List<QuestEntry> optionals = readQuestList(buf, refs);
      List<QuestEntry> events = readQuestList(buf, refs);
      return new ClientboundQuestRegistryPacket(refs, assignments, optionals, events);
   }

   public static void handle(ClientboundQuestRegistryPacket msg, Supplier<PacketContext> ctx) {
      ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
               MonsterRefManager.INSTANCE.acceptSynced(msg.monsterRefs);
               QuestDataManager.INSTANCE.acceptSynced(msg.assignments, msg.optionals, msg.events);
            }));
      ctx.get().setPacketHandled(true);
   }

   private static void writeQuestList(RegistryFriendlyByteBuf buf, List<QuestEntry> quests) {
      buf.writeInt(quests.size());

      for (QuestEntry q : quests) {
         buf.writeUtf(q.id);
         ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, q.name);
         ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, q.objective);
         buf.writeInt(q.difficulty);
         buf.writeInt(q.timeLimit);
         buf.writeInt(q.maxPlayers);
         buf.writeUtf(q.type.name());
         buf.writeBoolean(q.oneTime);
         ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, q.description);
         buf.writeUtf(q.prerequisiteMode.name());
         buf.writeInt(q.objectives.size());

         for (MonsterRef ref : q.objectives) {
            buf.writeResourceLocation(ref.entityId);
            buf.writeBoolean(ref.tempered);
            buf.writeFloat(ref.scale);
         }

         buf.writeInt(q.conditions.size());

         for (String c : q.conditions) {
            buf.writeUtf(c);
         }

         buf.writeBoolean(q.biomeTag != null);
         if (q.biomeTag != null) {
            buf.writeResourceLocation(q.biomeTag);
         }

         buf.writeInt(q.manualBiomes.size());

         for (String b : q.manualBiomes) {
            buf.writeUtf(b);
         }

         buf.writeBoolean(q.structureTag != null);
         if (q.structureTag != null) {
            buf.writeResourceLocation(q.structureTag);
         }

         buf.writeInt(q.manualStructures.size());

         for (String s : q.manualStructures) {
            buf.writeUtf(s);
         }

         buf.writeInt(q.rewards.size());

         for (RewardEntry r : q.rewards) {
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(r.item().get());
            buf.writeResourceLocation(itemId != null ? itemId : ResourceLocation.fromNamespaceAndPath("minecraft", "air"));
            buf.writeInt(r.minCount());
            buf.writeInt(r.maxCount());
            buf.writeFloat(r.chance());
         }

         buf.writeInt(q.prerequisites.size());

         for (QuestEntry.Prerequisite p : q.prerequisites) {
            buf.writeUtf(p.type().name());
            buf.writeUtf(p.id());
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, p.displayName());
         }
      }
   }

   private static List<QuestEntry> readQuestList(RegistryFriendlyByteBuf buf, Map<ResourceLocation, MonsterRef> refs) {
      int count = buf.readInt();
      List<QuestEntry> list = new ArrayList<>(count);

      for (int i = 0; i < count; i++) {
         String id = buf.readUtf();
         Component name = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
         Component objective = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
         int difficulty = buf.readInt();
         int timeLimit = buf.readInt();
         int maxPlayers = buf.readInt();
         QuestEntry.QuestType type = QuestEntry.QuestType.valueOf(buf.readUtf());
         boolean oneTime = buf.readBoolean();
         Component description = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
         QuestEntry.PrerequisiteMode prereqMode = QuestEntry.PrerequisiteMode.valueOf(buf.readUtf());
         int objCount = buf.readInt();
         List<MonsterRef> objectives = new ArrayList<>(objCount);

         for (int j = 0; j < objCount; j++) {
            ResourceLocation entityId = buf.readResourceLocation();
            boolean tempered = buf.readBoolean();
            float scale = buf.readFloat();
            MonsterRef matched = null;

            for (MonsterRef ref : refs.values()) {
               if (ref.entityId.equals(entityId) && ref.tempered == tempered && ref.scale == scale) {
                  matched = ref;
                  break;
               }
            }

            if (matched == null) {
               matched = new MonsterRef(Component.literal("Unknown"), entityId, entityId, entityId, tempered, scale);
            }

            objectives.add(matched);
         }

         int condCount = buf.readInt();
         List<String> conditions = new ArrayList<>(condCount);

         for (int j = 0; j < condCount; j++) {
            conditions.add(buf.readUtf());
         }

         ResourceLocation biomeTag = buf.readBoolean() ? buf.readResourceLocation() : null;
         int biomeCount = buf.readInt();
         List<String> manualBiomes = new ArrayList<>(biomeCount);

         for (int j = 0; j < biomeCount; j++) {
            manualBiomes.add(buf.readUtf());
         }

         ResourceLocation structureTag = buf.readBoolean() ? buf.readResourceLocation() : null;
         int structCount = buf.readInt();
         List<String> manualStructures = new ArrayList<>(structCount);

         for (int j = 0; j < structCount; j++) {
            manualStructures.add(buf.readUtf());
         }

         int rewardCount = buf.readInt();
         List<RewardEntry> rewards = new ArrayList<>(rewardCount);

         for (int j = 0; j < rewardCount; j++) {
            ResourceLocation itemRL = buf.readResourceLocation();
            int minCount = buf.readInt();
            int maxCount = buf.readInt();
            float chance = buf.readFloat();
            Item item = (Item)BuiltInRegistries.ITEM.get(itemRL);
            if (item != null) {
               rewards.add(new RewardEntry(() -> item, minCount, maxCount, chance));
            }
         }

         int prereqCount = buf.readInt();
         List<QuestEntry.Prerequisite> prerequisites = new ArrayList<>(prereqCount);

         for (int jx = 0; jx < prereqCount; jx++) {
            QuestEntry.PrerequisiteType pType = QuestEntry.PrerequisiteType.valueOf(buf.readUtf());
            prerequisites.add(new QuestEntry.Prerequisite(pType, buf.readUtf(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf)));
         }

         list.add(
            new QuestEntry(
               id,
               name,
               objective,
               difficulty,
               timeLimit,
               maxPlayers,
               type,
               objectives,
               conditions,
               biomeTag,
               manualBiomes,
               structureTag,
               manualStructures,
               description,
               rewards,
               prerequisites,
               prereqMode,
               oneTime
            )
         );
      }

      return list;
   }
}
