package net.saksolm.monsterexpansion.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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

public class WeaponDataManager extends SimpleJsonResourceReloadListener {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   public static final WeaponDataManager INSTANCE = new WeaponDataManager();
   private Map<ResourceLocation, WeaponDataManager.WeaponEntry> weaponData = new HashMap<>();

   private WeaponDataManager() {
      super(GSON, "weapon_data");
   }

   protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
      Map<ResourceLocation, WeaponDataManager.WeaponEntry> newData = new HashMap<>();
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
            MonsterExpansion.LOGGER.error("Error loading weapon data file {}: {}", fileEntry.getKey(), var11.getMessage());
         }
      }

      this.weaponData = newData;
      MonsterExpansion.LOGGER.info("Loaded {} weapon data entries from datapacks", loaded);
   }

   private int parseEntry(JsonObject obj, Map<ResourceLocation, WeaponDataManager.WeaponEntry> map, ResourceLocation source) {
      if (!obj.has("item")) {
         MonsterExpansion.LOGGER.warn("Weapon data entry in {} is missing 'item' field, skipping", source);
         return 0;
      } else {
         String itemStr = GsonHelper.getAsString(obj, "item");
         ResourceLocation itemId = ResourceLocation.tryParse(itemStr);
         if (itemId == null) {
            MonsterExpansion.LOGGER.warn("Invalid item id '{}' in weapon data {}, skipping", itemStr, source);
            return 0;
         } else {
            DamageTypes.WeaponType weaponType = DamageTypes.WeaponType.SLASHING;
            if (obj.has("weapon_type")) {
               try {
                  weaponType = DamageTypes.WeaponType.valueOf(GsonHelper.getAsString(obj, "weapon_type").toUpperCase());
               } catch (IllegalArgumentException var10) {
                  MonsterExpansion.LOGGER.warn("Unknown weapon_type '{}' in {}, defaulting to SLASHING", GsonHelper.getAsString(obj, "weapon_type"), source);
               }
            }

            DamageTypes.ElementType elementType = DamageTypes.ElementType.NONE;
            if (obj.has("element_type")) {
               try {
                  elementType = DamageTypes.ElementType.valueOf(GsonHelper.getAsString(obj, "element_type").toUpperCase());
               } catch (IllegalArgumentException var9) {
                  MonsterExpansion.LOGGER.warn("Unknown element_type '{}' in {}, defaulting to NONE", GsonHelper.getAsString(obj, "element_type"), source);
               }
            }

            float elementalDamage = GsonHelper.getAsFloat(obj, "elemental_damage", 0.0F);
            map.put(itemId, new WeaponDataManager.WeaponEntry(weaponType, elementType, elementalDamage));
            return 1;
         }
      }
   }

   public Optional<WeaponDataManager.WeaponEntry> getWeaponData(Item item) {
      ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
      return key == null ? Optional.empty() : Optional.ofNullable(this.weaponData.get(key));
   }

   public boolean hasWeaponData(Item item) {
      ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
      return key == null ? false : this.weaponData.containsKey(key);
   }

   public static record WeaponEntry(DamageTypes.WeaponType weaponType, DamageTypes.ElementType elementType, float elementalDamage) {
   }
}
