package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.ChunkEvent.Load;
import net.minecraftforge.event.level.ChunkEvent.Unload;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
   bus = Bus.FORGE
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
