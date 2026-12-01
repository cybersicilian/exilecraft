package net.saksolm.monsterexpansion.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.saksolm.monsterexpansion.data.MonsterRefManager;
import net.saksolm.monsterexpansion.network.KillSyncPacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;

public class KillEventHandler {
   private static boolean isTracked(ResourceLocation entityTypeId) {
      for (MonsterRef ref : MonsterRefManager.INSTANCE.getAll()) {
         if (entityTypeId.equals(ref.entityId)) {
            return true;
         }
      }

      return false;
   }

   @SubscribeEvent
   public void onPlayerLogin(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         for (MonsterRef ref : MonsterRefManager.INSTANCE.getAll()) {
            EntityType<?> type = (EntityType<?>)ForgeRegistries.ENTITY_TYPES.getValue(ref.entityId);
            if (type != null) {
               int count = player.getStats().getValue(Stats.ENTITY_KILLED.get(type));
               ModNetwork.sendToPlayer(new KillSyncPacket(ref.entityId, count), player);
            }
         }
      }
   }

   @SubscribeEvent
   public void onLivingDeath(LivingDeathEvent event) {
      LivingEntity victim = event.getEntity();
      EntityType<?> type = victim.getType();
      ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
      if (key != null && isTracked(key)) {
         if (event.getSource().getEntity() instanceof ServerPlayer player) {
            int var7 = player.getStats().getValue(Stats.ENTITY_KILLED.get(type)) + 1;
            ModNetwork.sendToPlayer(new KillSyncPacket(key, var7), player);
         }
      }
   }
}
