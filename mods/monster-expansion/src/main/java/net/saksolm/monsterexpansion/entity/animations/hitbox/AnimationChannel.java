package net.saksolm.monsterexpansion.entity.animations.hitbox;

public record AnimationChannel(AnimationChannel.Targets target, Keyframe... keyframes) {
   public static enum Interpolations {
      LINEAR,
      CATMULLROM;
   }

   public static enum Targets {
      POSITION,
      ROTATION,
      SCALE;
   }
}
