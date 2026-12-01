package net.saksolm.monsterexpansion.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;

public class ClientKillTracker {
   private static final Map<ResourceLocation, Integer> killCounts = new HashMap<>();

   public static void setKillCount(ResourceLocation entityTypeId, int count) {
      killCounts.put(entityTypeId, count);
   }

   public static int getKillCount(EntityType<?> entityType) {
      ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
      return key == null ? 0 : killCounts.getOrDefault(key, 0);
   }
}
