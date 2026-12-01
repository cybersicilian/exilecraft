package net.saksolm.monsterexpansion.entity.util;

import net.minecraft.util.Mth;

public class SmoothRotator {
   private float value;
   private float prevValue;
   private float velocity;

   public SmoothRotator(float initialValue) {
      this.value = initialValue;
      this.prevValue = initialValue;
      this.velocity = 0.0F;
   }

   public float update(float target, float stiffness, float damping) {
      this.prevValue = this.value;
      float delta = Mth.wrapDegrees(target - this.value);
      float force = delta * stiffness;
      this.velocity += force;
      this.velocity *= damping;
      this.value = this.value + this.velocity;
      this.value = Mth.wrapDegrees(this.value);
      return this.value;
   }

   public float getValue() {
      return this.value;
   }

   public float getPrevValue() {
      return this.prevValue;
   }

   public float getInterpolated(float partialTick) {
      return Mth.lerp(partialTick, this.prevValue, this.value);
   }
}
