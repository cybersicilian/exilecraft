package net.saksolm.monsterexpansion.entity.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class BreathParticleSequence {
   private final List<BreathPhase> phases;

   public BreathParticleSequence(BreathPhase... phases) {
      this.phases = Arrays.asList(phases);
   }

   public BreathParticleSequence(List<BreathPhase> phases) {
      this.phases = new ArrayList<>(phases);
   }

   public void tick(Entity tracker, int tick, Vec3 origin, Vec3 direction, RandomSource random) {
      if (!tracker.level().isClientSide()) {
         Vec3 forward = direction.normalize();
         Vec3 worldUp = Math.abs(forward.y) < 0.99 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
         Vec3 right = forward.cross(worldUp).normalize();
         Vec3 up = right.cross(forward).normalize();

         for (BreathPhase phase : this.phases) {
            if (phase.isActiveAt(tick)) {
               float size = phase.lerpedSize(tick);
               double speedRange = phase.speedMax - phase.speedMin;
               double tanH = Math.tan(Math.toRadians((double)Math.min(phase.spreadH, 89.9F)));
               double tanV = Math.tan(Math.toRadians((double)Math.min(phase.spreadV, 89.9F)));
               boolean fullSphere = phase.spreadH >= 180.0F && phase.spreadV >= 180.0F;

               for (int i = 0; i < phase.count; i++) {
                  double speed = phase.speedMin + random.nextDouble() * speedRange;
                  Vec3 shootDir;
                  if (fullSphere) {
                     shootDir = randomOnSphere(random);
                  } else {
                     double offsetH = (random.nextDouble() * 2.0 - 1.0) * tanH;
                     double offsetV = (random.nextDouble() * 2.0 - 1.0) * tanV;
                     shootDir = forward.add(right.scale(offsetH)).add(up.scale(offsetV)).normalize();
                  }

                  Vec3 velocity = shootDir.scale(speed);
                  ColorParticleOptions options = new ColorParticleOptions(phase.particleType, phase.r, phase.g, phase.b, size, phase.ownerId);
                  ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, origin, velocity, true), tracker);
               }
            }
         }
      }
   }

   public boolean isActive(int tick) {
      for (BreathPhase phase : this.phases) {
         if (phase.isActiveAt(tick)) {
            return true;
         }
      }

      return false;
   }

   public int totalDuration() {
      int max = 0;

      for (BreathPhase phase : this.phases) {
         if (phase.endTick > max) {
            max = phase.endTick;
         }
      }

      return max;
   }

   private static Vec3 randomOnSphere(RandomSource random) {
      double x;
      double y;
      double s;
      do {
         x = random.nextDouble() * 2.0 - 1.0;
         y = random.nextDouble() * 2.0 - 1.0;
         s = x * x + y * y;
      } while (s >= 1.0);

      double factor = 2.0 * Math.sqrt(1.0 - s);
      return new Vec3(x * factor, y * factor, 1.0 - 2.0 * s);
   }
}
