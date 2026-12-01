package net.saksolm.monsterexpansion.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.quest.reward.RewardEntry;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;
import net.saksolm.monsterexpansion.screen.entry.QuestEntry;

public class QuestDataManager extends SimpleJsonResourceReloadListener {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   public static final QuestDataManager INSTANCE = new QuestDataManager();
   private static final String PREFIX_ASSIGNMENTS = "assignments/";
   private static final String PREFIX_OPTIONALS = "optionals/";
   private static final String PREFIX_EVENTS = "events/";
   private List<QuestEntry> assignments = List.of();
   private List<QuestEntry> optionals = List.of();
   private List<QuestEntry> events = List.of();

   private QuestDataManager() {
      super(GSON, "quest_data");
   }

   protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
      List<QuestEntry> loadedAssignments = new ArrayList<>();
      List<QuestEntry> loadedOptionals = new ArrayList<>();
      List<QuestEntry> loadedEvents = new ArrayList<>();

      for (Entry<ResourceLocation, JsonElement> fileEntry : objects.entrySet()) {
         try {
            String path = fileEntry.getKey().getPath();
            List<QuestEntry> target;
            if (path.startsWith("assignments/")) {
               target = loadedAssignments;
            } else if (path.startsWith("optionals/")) {
               target = loadedOptionals;
            } else {
               if (!path.startsWith("events/")) {
                  MonsterExpansion.LOGGER
                     .warn("Quest file {} is not in a recognized subfolder (assignments/, optionals/, events/), skipping", fileEntry.getKey());
                  continue;
               }

               target = loadedEvents;
            }

            JsonObject obj = fileEntry.getValue().getAsJsonObject();
            QuestEntry quest = this.parseQuest(obj, fileEntry.getKey());
            if (quest != null) {
               target.add(quest);
            }
         } catch (Exception var13) {
            MonsterExpansion.LOGGER.error("Error loading quest_data file {}: {}", fileEntry.getKey(), var13.getMessage());
         }
      }

      Comparator<QuestEntry> sorter = Comparator.<QuestEntry>comparingInt(q -> q.difficulty).thenComparing(q -> q.id);
      loadedAssignments.sort(sorter);
      loadedOptionals.sort(sorter);
      loadedEvents.sort(sorter);
      this.assignments = List.copyOf(loadedAssignments);
      this.optionals = List.copyOf(loadedOptionals);
      this.events = List.copyOf(loadedEvents);
      int total = this.assignments.size() + this.optionals.size() + this.events.size();
      MonsterExpansion.LOGGER
         .info(
            "Loaded {} quest_data entries from datapacks ({} assignments, {} optionals, {} events)",
            total,
            this.assignments.size(),
            this.optionals.size(),
            this.events.size()
         );
   }

   private QuestEntry parseQuest(JsonObject obj, ResourceLocation source) {
      String id = GsonHelper.getAsString(obj, "id", "");
      if (id.isEmpty()) {
         MonsterExpansion.LOGGER.warn("Quest data in {} is missing 'id', skipping", source);
         return null;
      } else if (GsonHelper.getAsBoolean(obj, "removed", false)) {
         MonsterExpansion.LOGGER.info("Quest '{}' marked removed by {}, skipping", id, source);
         return null;
      } else {
         String name = GsonHelper.getAsString(obj, "name", id);
         String objective = GsonHelper.getAsString(obj, "objective", "");
         int difficulty = GsonHelper.getAsInt(obj, "difficulty", 1);
         int timeLimit = GsonHelper.getAsInt(obj, "time_limit", 50);
         int maxPlayers = GsonHelper.getAsInt(obj, "max_players", 4);
         String typeStr = GsonHelper.getAsString(obj, "type", "slay").toUpperCase();
         boolean oneTime = GsonHelper.getAsBoolean(obj, "one_time", false);
         String modeStr = GsonHelper.getAsString(obj, "prerequisite_mode", "and").toUpperCase();

         QuestEntry.PrerequisiteMode prerequisiteMode;
         try {
            prerequisiteMode = QuestEntry.PrerequisiteMode.valueOf(modeStr);
         } catch (IllegalArgumentException var34) {
            MonsterExpansion.LOGGER.warn("Unknown prerequisite_mode '{}' in {}, defaulting to AND", modeStr, source);
            prerequisiteMode = QuestEntry.PrerequisiteMode.AND;
         }

         String description = GsonHelper.getAsString(obj, "description", "");

         QuestEntry.QuestType type;
         try {
            type = QuestEntry.QuestType.valueOf(typeStr);
         } catch (IllegalArgumentException var33) {
            MonsterExpansion.LOGGER.warn("Unknown quest type '{}' in {}, defaulting to SLAY", typeStr, source);
            type = QuestEntry.QuestType.SLAY;
         }

         List<MonsterRef> objectives = new ArrayList<>();
         if (obj.has("objectives")) {
            for (JsonElement el : GsonHelper.getAsJsonArray(obj, "objectives")) {
               String refId = el.getAsString();
               MonsterRef ref = MonsterRefManager.INSTANCE.get(refId);
               if (ref != null) {
                  objectives.add(ref);
               } else {
                  MonsterExpansion.LOGGER.warn("Unknown monster_ref '{}' in quest {}, skipping objective", refId, source);
               }
            }
         }

         List<String> conditions = new ArrayList<>();
         if (obj.has("conditions")) {
            for (JsonElement elx : GsonHelper.getAsJsonArray(obj, "conditions")) {
               conditions.add(elx.getAsString());
            }
         }

         ResourceLocation biomeTag = null;
         if (obj.has("biome_tag") && !obj.get("biome_tag").isJsonNull()) {
            String tagStr = GsonHelper.getAsString(obj, "biome_tag");
            if (!tagStr.isEmpty()) {
               biomeTag = ResourceLocation.parse(tagStr);
            }
         }

         List<String> manualBiomes = new ArrayList<>();
         if (obj.has("biomes")) {
            for (JsonElement elx : GsonHelper.getAsJsonArray(obj, "biomes")) {
               manualBiomes.add(elx.getAsString());
            }
         }

         ResourceLocation structureTag = null;
         if (obj.has("structure_tag") && !obj.get("structure_tag").isJsonNull()) {
            String tagStr = GsonHelper.getAsString(obj, "structure_tag");
            if (!tagStr.isEmpty()) {
               structureTag = ResourceLocation.parse(tagStr);
            }
         }

         List<String> manualStructures = new ArrayList<>();
         if (obj.has("structures")) {
            for (JsonElement elx : GsonHelper.getAsJsonArray(obj, "structures")) {
               manualStructures.add(elx.getAsString());
            }
         }

         List<RewardEntry> rewards = new ArrayList<>();
         if (obj.has("rewards")) {
            for (JsonElement elx : GsonHelper.getAsJsonArray(obj, "rewards")) {
               JsonObject rObj = elx.getAsJsonObject();
               String itemId = GsonHelper.getAsString(rObj, "item", "");
               int minCount = GsonHelper.getAsInt(rObj, "min_count", 1);
               int maxCount = GsonHelper.getAsInt(rObj, "max_count", 1);
               float chance = GsonHelper.getAsFloat(rObj, "chance", 1.0F);
               if (!itemId.isEmpty()) {
                  ResourceLocation itemRL = ResourceLocation.parse(itemId);
                  Item item = (Item)BuiltInRegistries.ITEM.get(itemRL);
                  if (item != null) {
                     rewards.add(new RewardEntry(() -> item, minCount, maxCount, chance));
                  } else {
                     MonsterExpansion.LOGGER.warn("Unknown reward item '{}' in quest {}, skipping", itemId, source);
                  }
               }
            }
         }

         List<QuestEntry.Prerequisite> prerequisites = new ArrayList<>();
         if (obj.has("prerequisites")) {
            for (JsonElement elxx : GsonHelper.getAsJsonArray(obj, "prerequisites")) {
               JsonObject pObj = elxx.getAsJsonObject();
               String pTypeStr = GsonHelper.getAsString(pObj, "type", "quest").toUpperCase();

               QuestEntry.PrerequisiteType pType;
               try {
                  pType = QuestEntry.PrerequisiteType.valueOf(pTypeStr);
               } catch (IllegalArgumentException var32) {
                  MonsterExpansion.LOGGER.warn("Unknown prerequisite type '{}' in {}, defaulting to QUEST", pTypeStr, source);
                  pType = QuestEntry.PrerequisiteType.QUEST;
               }

               String pId = pType == QuestEntry.PrerequisiteType.ADVANCEMENT
                  ? GsonHelper.getAsString(pObj, "advancement_id", "")
                  : GsonHelper.getAsString(pObj, "quest_id", "");
               String pDisplayName = GsonHelper.getAsString(pObj, "display_name", pId);
               Component pName = Component.literal(pDisplayName);
               if (!pId.isEmpty()) {
                  prerequisites.add(new QuestEntry.Prerequisite(pType, pId, pName));
               }
            }
         }

         String ns = source.getNamespace();
         return new QuestEntry(
            id,
            Component.translatableWithFallback("quest." + ns + "." + id + ".name", name),
            Component.translatableWithFallback("quest." + ns + "." + id + ".objective", objective),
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
            Component.translatableWithFallback("quest." + ns + "." + id + ".description", description),
            rewards,
            prerequisites,
            prerequisiteMode,
            oneTime
         );
      }
   }

   public List<QuestEntry> getAssignments() {
      return this.assignments;
   }

   public List<QuestEntry> getOptionals() {
      return this.optionals;
   }

   public List<QuestEntry> getEvents() {
      return this.events;
   }

   public void acceptSynced(List<QuestEntry> syncedAssignments, List<QuestEntry> syncedOptionals, List<QuestEntry> syncedEvents) {
      this.assignments = List.copyOf(syncedAssignments);
      this.optionals = List.copyOf(syncedOptionals);
      this.events = List.copyOf(syncedEvents);
   }
}
