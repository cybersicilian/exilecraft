package net.saksolm.monsterexpansion.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE
)
public class ServerDelayedTasks {
   private static final List<ServerDelayedTasks.Entry> pending = new ArrayList<>();

   public static void schedule(int currentTick, int delayTicks, Runnable task) {
      pending.add(new ServerDelayedTasks.Entry(currentTick + Math.max(1, delayTicks), task));
   }

   @SubscribeEvent
   public static void onServerTick(ServerTickEvent event) {
      if (event.phase == Phase.END && !pending.isEmpty()) {
         int now = event.getServer().getTickCount();
         List<Runnable> due = null;

         for (int i = pending.size() - 1; i >= 0; i--) {
            ServerDelayedTasks.Entry entry = pending.get(i);
            if (entry.runAtTick() <= now) {
               if (due == null) {
                  due = new ArrayList<>();
               }

               due.add(entry.task());
               pending.remove(i);
            }
         }

         if (due != null) {
            for (Runnable task : due) {
               task.run();
            }
         }
      }
   }

   private static record Entry(int runAtTick, Runnable task) {
   }
}
