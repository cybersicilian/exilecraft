package net.saksolm.monsterexpansion.client;

public enum ShakeEasing {
   CONSTANT {
      @Override
      public float apply(float progress) {
         return 1.0F;
      }
   },
   EASE_OUT_LINEAR {
      @Override
      public float apply(float progress) {
         return 1.0F - progress;
      }
   },
   EASE_IN_LINEAR {
      @Override
      public float apply(float progress) {
         return progress;
      }
   },
   EASE_IN_OUT {
      @Override
      public float apply(float progress) {
         return 1.0F - Math.abs(progress * 2.0F - 1.0F);
      }
   },
   EASE_OUT_QUAD {
      @Override
      public float apply(float progress) {
         float inv = 1.0F - progress;
         return inv * inv;
      }
   },
   EASE_IN_QUAD {
      @Override
      public float apply(float progress) {
         return progress * progress;
      }
   },
   IMPACT {
      @Override
      public float apply(float progress) {
         return (float)Math.pow((double)(1.0F - progress), 3.0);
      }
   };

   public abstract float apply(float var1);
}
