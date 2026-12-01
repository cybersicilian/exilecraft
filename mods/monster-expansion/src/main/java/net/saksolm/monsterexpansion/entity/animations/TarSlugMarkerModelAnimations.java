package net.saksolm.monsterexpansion.entity.animations;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.animation.AnimationChannel.Interpolations;
import net.minecraft.client.animation.AnimationChannel.Targets;
import net.minecraft.client.animation.AnimationDefinition.Builder;

public class TarSlugMarkerModelAnimations {
   public static final AnimationDefinition spawn = Builder.withLength(5.0F)
      .addAnimation(
         "root",
         new AnimationChannel(
            Targets.SCALE,
            new Keyframe[]{
               new Keyframe(0.0F, KeyframeAnimations.scaleVec(0.0, 1.0, 0.0), Interpolations.CATMULLROM),
               new Keyframe(0.125F, KeyframeAnimations.scaleVec(1.2F, 1.0, 1.2F), Interpolations.CATMULLROM),
               new Keyframe(5.0F, KeyframeAnimations.scaleVec(1.2F, 1.0, 1.2F), Interpolations.CATMULLROM)
            }
         )
      )
      .build();
}
