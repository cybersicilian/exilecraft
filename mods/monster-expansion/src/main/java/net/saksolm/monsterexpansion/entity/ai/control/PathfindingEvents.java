package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.ChunkEvent.Load;
import net.neoforged.neoforge.event.level.ChunkEvent.Unload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;

@EventBusSubscriber(
   bus = Bus.GAME
)
public class PathfindingEvents {
   @SubscribeEvent
   public static void onChunkLoad(Load event) {
      if (!event.getLevel().isClientSide()) {
         PathfindingCore.getInstance().onChunkLoadOrUpdate((Level)event.getLevel(), event.getChunk());
      }
   }

   @SubscribeEvent
   public static void onChunkUnload(Unload event) {
      if (!event.getLevel().isClientSide()) {
         PathfindingCore.getInstance().onChunkUnload(event.getChunk().getPos());
      }
   }
}
