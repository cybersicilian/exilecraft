package net.saksolm.monsterexpansion.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;

public class MonsterRefManager extends SimpleJsonResourceReloadListener {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   public static final MonsterRefManager INSTANCE = new MonsterRefManager();
   private Map<ResourceLocation, MonsterRef> registry = Map.of();

   private MonsterRefManager() {
      super(GSON, "monster_ref");
   }

   protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
      Map<ResourceLocation, MonsterRef> newRegistry = new HashMap<>();

      for (Entry<ResourceLocation, JsonElement> fileEntry : objects.entrySet()) {
         try {
            JsonObject obj = fileEntry.getValue().getAsJsonObject();
            MonsterRef ref = this.parseRef(obj, fileEntry.getKey());
            if (ref != null) {
               newRegistry.put(fileEntry.getKey(), ref);
            }
         } catch (Exception var9) {
            MonsterExpansion.LOGGER.error("Error loading monster_ref file {}: {}", fileEntry.getKey(), var9.getMessage());
         }
      }

      this.registry = Map.copyOf(newRegistry);
      MonsterExpansion.LOGGER.info("Loaded {} monster_ref entries from datapacks", this.registry.size());
   }

   private MonsterRef parseRef(JsonObject obj, ResourceLocation source) {
      String entityIdStr = GsonHelper.getAsString(obj, "entity_id", "");
      if (entityIdStr.isEmpty()) {
         MonsterExpansion.LOGGER.warn("monster_ref in {} is missing 'entity_id', skipping", source);
         return null;
      } else {
         String smallIcon = GsonHelper.getAsString(obj, "small_icon", "");
         String bigIcon = GsonHelper.getAsString(obj, "big_icon", "");
         boolean tempered = GsonHelper.getAsBoolean(obj, "tempered", false);
         float scale = GsonHelper.getAsFloat(obj, "scale", 1.0F);
         ResourceLocation entityId = ResourceLocation.parse(entityIdStr);
         return new MonsterRef(
            Component.translatable("entity." + entityId.getNamespace() + "." + entityId.getPath()),
            ResourceLocation.parse(smallIcon),
            ResourceLocation.parse(bigIcon),
            entityId,
            tempered,
            scale
         );
      }
   }

   @Nullable
   public MonsterRef get(ResourceLocation entityId) {
      return this.registry.get(entityId);
   }

   @Nullable
   public MonsterRef get(String entityId) {
      return this.registry.get(ResourceLocation.parse(entityId));
   }

   public Collection<MonsterRef> getAll() {
      return this.registry.values();
   }

   public Map<ResourceLocation, MonsterRef> getRegistry() {
      return this.registry;
   }

   public void acceptSynced(Map<ResourceLocation, MonsterRef> synced) {
      this.registry = Map.copyOf(synced);
   }
}
