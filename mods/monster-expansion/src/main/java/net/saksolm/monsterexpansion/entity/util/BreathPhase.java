package net.saksolm.monsterexpansion.entity.util;

import net.minecraft.core.particles.ParticleType;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class BreathPhase {
   final ParticleType<ColorParticleOptions> particleType;
   final int startTick;
   final int endTick;
   int count = 5;
   double speedMin = 2.0;
   double speedMax = 4.0;
   float spreadH = 20.0F;
   float spreadV = 20.0F;
   float sizeStart = 1.0F;
   float sizeEnd = 1.0F;
   float r = 1.0F;
   float g = 1.0F;
   float b = 1.0F;
   float alpha = 1.0F;
   int ownerId = -1;

   public BreathPhase(ParticleType<ColorParticleOptions> particleType, int startTick, int endTick) {
      this.particleType = particleType;
      this.startTick = startTick;
      this.endTick = endTick;
   }

   public BreathPhase count(int count) {
      this.count = count;
      return this;
   }

   public BreathPhase speed(double min, double max) {
      this.speedMin = min;
      this.speedMax = max;
      return this;
   }

   public BreathPhase speed(double fixed) {
      return this.speed(fixed, fixed);
   }

   public BreathPhase spread(float halfAngleDegrees) {
      this.spreadH = halfAngleDegrees;
      this.spreadV = halfAngleDegrees;
      return this;
   }

   public BreathPhase spread(float horizontalHalfAngle, float verticalHalfAngle) {
      this.spreadH = horizontalHalfAngle;
      this.spreadV = verticalHalfAngle;
      return this;
   }

   public BreathPhase size(float start, float end) {
      this.sizeStart = start;
      this.sizeEnd = end;
      return this;
   }

   public BreathPhase size(float fixed) {
      return this.size(fixed, fixed);
   }

   public BreathPhase color(float r, float g, float b) {
      this.r = r;
      this.g = g;
      this.b = b;
      return this;
   }

   public BreathPhase color(float r, float g, float b, float alpha) {
      this.r = r;
      this.g = g;
      this.b = b;
      this.alpha = alpha;
      return this;
   }

   public BreathPhase ownerId(int id) {
      this.ownerId = id;
      return this;
   }

   boolean isActiveAt(int tick) {
      return tick >= this.startTick && tick <= this.endTick;
   }

   float lerpedSize(int tick) {
      if (this.endTick == this.startTick) {
         return this.sizeStart;
      } else {
         float t = (float)(tick - this.startTick) / (float)(this.endTick - this.startTick);
         return this.sizeStart + t * (this.sizeEnd - this.sizeStart);
      }
   }
}
