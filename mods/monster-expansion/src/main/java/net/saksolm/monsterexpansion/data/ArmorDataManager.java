package net.saksolm.monsterexpansion.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public class ArmorDataManager extends SimpleJsonResourceReloadListener {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   public static final ArmorDataManager INSTANCE = new ArmorDataManager();
   private Map<ResourceLocation, ArmorDataManager.ArmorEntry> armorData = new HashMap<>();

   private ArmorDataManager() {
      super(GSON, "armor_data");
   }

   protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
      Map<ResourceLocation, ArmorDataManager.ArmorEntry> newData = new HashMap<>();
      int loaded = 0;

      for (Entry<ResourceLocation, JsonElement> fileEntry : objects.entrySet()) {
         JsonElement root = fileEntry.getValue();

         try {
            if (root.isJsonArray()) {
               for (JsonElement element : root.getAsJsonArray()) {
                  loaded += this.parseEntry(element.getAsJsonObject(), newData, fileEntry.getKey());
               }
            } else if (root.isJsonObject()) {
               loaded += this.parseEntry(root.getAsJsonObject(), newData, fileEntry.getKey());
            }
         } catch (Exception var11) {
            MonsterExpansion.LOGGER.error("Error loading armor data file {}: {}", fileEntry.getKey(), var11.getMessage());
         }
      }

      this.armorData = newData;
      MonsterExpansion.LOGGER.info("Loaded {} armor data entries from datapacks", loaded);
   }

   private int parseEntry(JsonObject obj, Map<ResourceLocation, ArmorDataManager.ArmorEntry> map, ResourceLocation source) {
      if (!obj.has("item")) {
         MonsterExpansion.LOGGER.warn("Armor data entry in {} is missing 'item' field, skipping", source);
         return 0;
      } else {
         String itemStr = GsonHelper.getAsString(obj, "item");
         ResourceLocation itemId = ResourceLocation.tryParse(itemStr);
         if (itemId == null) {
            MonsterExpansion.LOGGER.warn("Invalid item id '{}' in armor data {}, skipping", itemStr, source);
            return 0;
         } else {
            Map<DamageTypes.ElementType, Integer> resistances = new EnumMap<>(DamageTypes.ElementType.class);
            if (obj.has("resistances")) {
               JsonObject resObj = obj.getAsJsonObject("resistances");

               for (Entry<String, JsonElement> resEntry : resObj.entrySet()) {
                  try {
                     DamageTypes.ElementType type = DamageTypes.ElementType.valueOf(resEntry.getKey().toUpperCase());
                     int value = resEntry.getValue().getAsInt();
                     resistances.put(type, value);
                  } catch (IllegalArgumentException var12) {
                     MonsterExpansion.LOGGER.warn("Unknown element type '{}' in armor data {}, skipping resistance", resEntry.getKey(), source);
                  }
               }
            }

            map.put(itemId, new ArmorDataManager.ArmorEntry(resistances));
            return 1;
         }
      }
   }

   public Optional<ArmorDataManager.ArmorEntry> getArmorData(Item item) {
      ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
      return key == null ? Optional.empty() : Optional.ofNullable(this.armorData.get(key));
   }

   public boolean hasArmorData(Item item) {
      ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
      return key == null ? false : this.armorData.containsKey(key);
   }

   public static record ArmorEntry(Map<DamageTypes.ElementType, Integer> resistances) {
   }
}
