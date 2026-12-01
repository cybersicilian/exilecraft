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
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;
import net.saksolm.monsterexpansion.screen.entry.MonsterologyEntry;

public class MonsterologyDataManager extends SimpleJsonResourceReloadListener {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   public static final MonsterologyDataManager INSTANCE = new MonsterologyDataManager();
   private List<MonsterologyEntry> entries = List.of();

   private MonsterologyDataManager() {
      super(GSON, "monsterology");
   }

   protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
      List<MonsterologyEntry> loaded = new ArrayList<>();

      for (Entry<ResourceLocation, JsonElement> fileEntry : objects.entrySet()) {
         try {
            JsonObject obj = fileEntry.getValue().getAsJsonObject();
            MonsterologyEntry entry = this.parseEntry(obj, fileEntry.getKey());
            if (entry != null) {
               loaded.add(entry);
            }
         } catch (Exception var9) {
            MonsterExpansion.LOGGER.error("Error loading monsterology file {}: {}", fileEntry.getKey(), var9.getMessage());
         }
      }

      loaded.sort(Comparator.comparingInt(MonsterologyEntry::threatLevel).thenComparingInt(MonsterologyEntry::sortOrder));
      this.entries = List.copyOf(loaded);
      MonsterExpansion.LOGGER.info("Loaded {} monsterology entries from datapacks", this.entries.size());
   }

   private MonsterologyEntry parseEntry(JsonObject obj, ResourceLocation source) {
      String monsterRefId = GsonHelper.getAsString(obj, "monster_ref", "");
      if (monsterRefId.isEmpty()) {
         MonsterExpansion.LOGGER.warn("Monsterology file {} is missing 'monster_ref', skipping", source);
         return null;
      } else {
         MonsterRef ref = MonsterRefManager.INSTANCE.get(monsterRefId);
         if (ref == null) {
            MonsterExpansion.LOGGER.warn("Unknown monster_ref '{}' in monsterology file {}, skipping", monsterRefId, source);
            return null;
         } else {
            String title = GsonHelper.getAsString(obj, "title", "Unknown");
            String type = GsonHelper.getAsString(obj, "type", "Unknown");
            int threatLevel = GsonHelper.getAsInt(obj, "threat_level", 1);
            int sortOrder = GsonHelper.getAsInt(obj, "sort_order", 0);
            String lore = GsonHelper.getAsString(obj, "lore", "");
            String tips = GsonHelper.getAsString(obj, "fighting_tips", "");
            ResourceLocation biomeTag = null;
            if (obj.has("biome_tag") && !obj.get("biome_tag").isJsonNull()) {
               String tagStr = GsonHelper.getAsString(obj, "biome_tag");
               if (!tagStr.isEmpty()) {
                  biomeTag = ResourceLocation.parse(tagStr);
               }
            }

            boolean hasWeaknesses = GsonHelper.getAsBoolean(obj, "has_elemental_effectiveness", false);
            boolean hasHitzones = GsonHelper.getAsBoolean(obj, "has_hitzones", false);
            ResourceLocation silhouette = null;
            ResourceLocation hitzones = null;
            if (obj.has("silhouette_texture")) {
               silhouette = ResourceLocation.parse(GsonHelper.getAsString(obj, "silhouette_texture"));
            }

            if (obj.has("hitzone_texture")) {
               hitzones = ResourceLocation.parse(GsonHelper.getAsString(obj, "hitzone_texture"));
            }

            int iceWeakness = GsonHelper.getAsInt(obj, "ice_effectiveness", 0);
            int fireWeakness = GsonHelper.getAsInt(obj, "fire_effectiveness", 0);
            List<MonsterologyEntry.DropData> drops = new ArrayList<>();
            if (obj.has("drops")) {
               for (JsonElement el : GsonHelper.getAsJsonArray(obj, "drops")) {
                  JsonObject dObj = el.getAsJsonObject();
                  String itemId = GsonHelper.getAsString(dObj, "item", "");
                  int rarity = GsonHelper.getAsInt(dObj, "rarity", 1);
                  String range = GsonHelper.getAsString(dObj, "range", "1");
                  String chance = GsonHelper.getAsString(dObj, "chance", "100%");
                  boolean tail = GsonHelper.getAsBoolean(dObj, "tail_drop", false);
                  if (!itemId.isEmpty()) {
                     Item item = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
                     if (item != null) {
                        drops.add(new MonsterologyEntry.DropData(new ItemStack(item), rarity, range, chance, tail));
                     } else {
                        MonsterExpansion.LOGGER.warn("Unknown drop item '{}' in monsterology file {}, skipping", itemId, source);
                     }
                  }
               }
            }

            ResourceLocation refLoc = ResourceLocation.parse(monsterRefId);
            String ns = refLoc.getNamespace();
            String path = refLoc.getPath();
            return new MonsterologyEntry(
               refLoc,
               ref,
               Component.translatableWithFallback("monsterology." + ns + "." + path + ".title", title),
               Component.translatableWithFallback("monsterology." + ns + "." + path + ".type", type),
               threatLevel,
               sortOrder,
               biomeTag,
               hasWeaknesses,
               hasHitzones,
               silhouette,
               hitzones,
               iceWeakness,
               fireWeakness,
               Component.translatableWithFallback("monsterology." + ns + "." + path + ".lore", lore),
               Component.translatableWithFallback("monsterology." + ns + "." + path + ".fighting_tips", tips),
               List.copyOf(drops)
            );
         }
      }
   }

   public List<MonsterologyEntry> getEntries() {
      return this.entries;
   }

   public void acceptSynced(List<MonsterologyEntry> synced) {
      this.entries = List.copyOf(synced);
   }
}
