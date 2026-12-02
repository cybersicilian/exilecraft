package net.saksolm.monsterexpansion.entity.animations.hitbox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record AnimationDefinition(float lengthInSeconds, boolean looping, Map<String, List<AnimationChannel>> boneAnimations) {
   public static class Builder {
      private final float length;
      private final Map<String, List<AnimationChannel>> boneAnimations = new HashMap<>();
      private boolean looping;

      private Builder(float lengthInSeconds) {
         this.length = lengthInSeconds;
      }

      public static AnimationDefinition.Builder withLength(float lengthInSeconds) {
         return new AnimationDefinition.Builder(lengthInSeconds);
      }

      public AnimationDefinition.Builder looping() {
         this.looping = true;
         return this;
      }

      public AnimationDefinition.Builder addAnimation(String boneName, AnimationChannel channel) {
         this.boneAnimations.computeIfAbsent(boneName, k -> new ArrayList<>()).add(channel);
         return this;
      }

      public AnimationDefinition build() {
         return new AnimationDefinition(this.length, this.looping, this.boneAnimations);
      }
   }
}
