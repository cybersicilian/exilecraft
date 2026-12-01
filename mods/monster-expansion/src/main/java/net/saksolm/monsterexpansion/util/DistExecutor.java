package net.saksolm.monsterexpansion.util;

import java.util.function.Supplier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/** Stand-in for Forge's removed DistExecutor: runs the supplied work only on the given physical side. */
public final class DistExecutor {
   private DistExecutor() {
   }

   public static void unsafeRunWhenOn(Dist dist, Supplier<Runnable> toRun) {
      if (FMLEnvironment.dist == dist) {
         toRun.get().run();
      }
   }
}
