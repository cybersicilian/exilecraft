package net.saksolm.monsterexpansion.capabilities;

import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.client.TransformData;

public interface IActionAnimator {
   boolean isPlaying();

   void playAnimation(ResourceLocation var1, int var2, boolean var3, float var4);

   void stop();

   int getLength();

   ResourceLocation getAnimationID();

   int getTimer();

   void decreaseTimer(int var1);

   float getForcedYaw();

   boolean shouldLockHead();

   void saveNBT(CompoundTag var1);

   void loadNBT(CompoundTag var1);

   void playAnimation(ResourceLocation var1, int var2, boolean var3, float var4, int var5, Map<String, TransformData> var6);

   void playAnimation(ResourceLocation var1, int var2, boolean var3, float var4, int var5);

   void playAnimation(ResourceLocation var1, int var2, boolean var3, float var4, int var5, Map<String, TransformData> var6, Set<String> var7);

   void playAnimation(ResourceLocation var1, int var2, boolean var3, float var4, int var5, Map<String, TransformData> var6, Set<String> var7, boolean var8);

   void captureSnapshot(Map<String, TransformData> var1);

   Map<String, TransformData> getSnapshot();

   Set<String> getBoneMask();

   boolean isLooping();

   float getSpeed();

   void setSpeed(float var1);

   int getTransitionTimer();

   int getTransitionDuration();

   void updateServerAnimationState(ResourceLocation var1, float var2);

   ResourceLocation getLastAnimationID();

   float getLastAnimationTime();
}
