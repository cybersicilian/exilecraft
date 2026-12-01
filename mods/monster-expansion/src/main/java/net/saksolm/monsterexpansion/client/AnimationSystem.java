package net.saksolm.monsterexpansion.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

public class AnimationSystem {
   private static final Map<ResourceLocation, AnimationSystem.AnimationClip> CACHE = new HashMap<>();
   private static final Set<ResourceLocation> FAILED_LOADS = new HashSet<>();

   public static AnimationSystem.AnimationClip getAnimation(ResourceLocation loc) {
      if (CACHE.containsKey(loc)) {
         return CACHE.get(loc);
      } else if (FAILED_LOADS.contains(loc)) {
         return null;
      } else {
         try {
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(loc);
            if (resource.isPresent()) {
               AnimationSystem.AnimationClip var5;
               try (InputStreamReader reader = new InputStreamReader(resource.get().open())) {
                  JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                  AnimationSystem.AnimationClip clip = AnimationSystem.AnimationClip.parse(json);
                  CACHE.put(loc, clip);
                  var5 = clip;
               }

               return var5;
            }

            FAILED_LOADS.add(loc);
         } catch (Exception var8) {
            var8.printStackTrace();
            FAILED_LOADS.add(loc);
         }

         return null;
      }
   }

   public static class AnimationClip {
      public float length;
      public boolean loop;
      public Map<String, AnimationSystem.BoneAnimation> bones = new HashMap<>();

      public static AnimationSystem.AnimationClip parse(JsonObject root) {
         AnimationSystem.AnimationClip clip = new AnimationSystem.AnimationClip();
         JsonObject animations = root.getAsJsonObject("animations");
         if (animations == null) {
            return clip;
         } else {
            String key = (String)animations.keySet().iterator().next();
            JsonObject animData = animations.getAsJsonObject(key);
            clip.loop = animData.has("loop") && animData.get("loop").getAsBoolean();
            clip.length = animData.has("animation_length") ? animData.get("animation_length").getAsFloat() : 0.0F;
            if (animData.has("bones")) {
               JsonObject bonesObj = animData.getAsJsonObject("bones");

               for (String boneName : bonesObj.keySet()) {
                  String normalizedName = boneName.toLowerCase(Locale.ROOT);
                  if (normalizedName.equals("rightarm")) {
                     normalizedName = "right_arm";
                  }

                  if (normalizedName.equals("leftarm")) {
                     normalizedName = "left_arm";
                  }

                  if (normalizedName.equals("rightleg")) {
                     normalizedName = "right_leg";
                  }

                  if (normalizedName.equals("leftleg")) {
                     normalizedName = "left_leg";
                  }

                  clip.bones.put(normalizedName, AnimationSystem.BoneAnimation.parse(bonesObj.getAsJsonObject(boneName)));
               }
            }

            return clip;
         }
      }
   }

   public static class BoneAnimation {
      public TreeMap<Float, AnimationSystem.BoneAnimation.KeyframeData> rotationKeyframes = new TreeMap<>();
      public TreeMap<Float, AnimationSystem.BoneAnimation.KeyframeData> positionKeyframes = new TreeMap<>();

      public static AnimationSystem.BoneAnimation parse(JsonObject boneJson) {
         AnimationSystem.BoneAnimation bone = new AnimationSystem.BoneAnimation();
         if (boneJson.has("rotation")) {
            parseKeyframes(boneJson.get("rotation"), bone.rotationKeyframes);
         }

         if (boneJson.has("position")) {
            parseKeyframes(boneJson.get("position"), bone.positionKeyframes);
         }

         return bone;
      }

      private static void parseKeyframes(JsonElement el, TreeMap<Float, AnimationSystem.BoneAnimation.KeyframeData> target) {
         if (el.isJsonObject()) {
            for (Entry<String, JsonElement> entry : el.getAsJsonObject().entrySet()) {
               float time = Float.parseFloat(entry.getKey());
               target.put(time, parseKeyframeValue(entry.getValue()));
            }
         } else if (el.isJsonArray()) {
            target.put(0.0F, new AnimationSystem.BoneAnimation.KeyframeData(parseVec3(el), "linear"));
         }
      }

      private static AnimationSystem.BoneAnimation.KeyframeData parseKeyframeValue(JsonElement el) {
         if (el.isJsonArray()) {
            return new AnimationSystem.BoneAnimation.KeyframeData(parseVec3(el), "linear");
         } else if (el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            Vector3f vec = new Vector3f(0.0F, 0.0F, 0.0F);
            String mode = "linear";
            if (obj.has("post")) {
               vec = parseVec3(obj.get("post"));
            }

            if (obj.has("lerp_mode")) {
               mode = obj.get("lerp_mode").getAsString();
            }

            return new AnimationSystem.BoneAnimation.KeyframeData(vec, mode);
         } else {
            return new AnimationSystem.BoneAnimation.KeyframeData(new Vector3f(0.0F, 0.0F, 0.0F), "linear");
         }
      }

      private static Vector3f parseVec3(JsonElement el) {
         if (el.isJsonArray()) {
            JsonArray arr = el.getAsJsonArray();
            if (arr.size() >= 3) {
               return new Vector3f(arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat());
            }
         }

         return new Vector3f(0.0F, 0.0F, 0.0F);
      }

      public Vector3f getRotationAt(float time) {
         return this.interpolate(this.rotationKeyframes, time);
      }

      public Vector3f getPositionAt(float time) {
         return this.interpolate(this.positionKeyframes, time);
      }

      private Vector3f interpolate(TreeMap<Float, AnimationSystem.BoneAnimation.KeyframeData> keyframes, float time) {
         if (keyframes.isEmpty()) {
            return new Vector3f(0.0F, 0.0F, 0.0F);
         } else {
            Entry<Float, AnimationSystem.BoneAnimation.KeyframeData> current = keyframes.floorEntry(time);
            Entry<Float, AnimationSystem.BoneAnimation.KeyframeData> next = keyframes.ceilingEntry(time);
            if (current == null) {
               return next.getValue().data;
            } else if (next == null) {
               return current.getValue().data;
            } else if (current.getKey().equals(next.getKey())) {
               return current.getValue().data;
            } else {
               float t = (time - current.getKey()) / (next.getKey() - current.getKey());
               String mode = current.getValue().lerpMode;
               if ("step".equals(mode)) {
                  return current.getValue().data;
               } else if ("catmullrom".equals(mode)) {
                  Vector3f p1 = current.getValue().data;
                  Vector3f p2 = next.getValue().data;
                  Entry<Float, AnimationSystem.BoneAnimation.KeyframeData> prevEntry = keyframes.lowerEntry(current.getKey());
                  Vector3f p0 = prevEntry != null ? prevEntry.getValue().data : p1;
                  Entry<Float, AnimationSystem.BoneAnimation.KeyframeData> nextNextEntry = keyframes.higherEntry(next.getKey());
                  Vector3f p3 = nextNextEntry != null ? nextNextEntry.getValue().data : p2;
                  return this.catmullRom(p0, p1, p2, p3, t);
               } else {
                  float x = Mth.lerp(t, current.getValue().data.x(), next.getValue().data.x());
                  float y = Mth.lerp(t, current.getValue().data.y(), next.getValue().data.y());
                  float z = Mth.lerp(t, current.getValue().data.z(), next.getValue().data.z());
                  return new Vector3f(x, y, z);
               }
            }
         }
      }

      private Vector3f catmullRom(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t) {
         float t2 = t * t;
         float t3 = t2 * t;
         float f0 = -0.5F * t3 + t2 - 0.5F * t;
         float f1 = 1.5F * t3 - 2.5F * t2 + 1.0F;
         float f2 = -1.5F * t3 + 2.0F * t2 + 0.5F * t;
         float f3 = 0.5F * t3 - 0.5F * t2;
         float x = p0.x() * f0 + p1.x() * f1 + p2.x() * f2 + p3.x() * f3;
         float y = p0.y() * f0 + p1.y() * f1 + p2.y() * f2 + p3.y() * f3;
         float z = p0.z() * f0 + p1.z() * f1 + p2.z() * f2 + p3.z() * f3;
         return new Vector3f(x, y, z);
      }

      public static class KeyframeData {
         public Vector3f data;
         public String lerpMode;

         public KeyframeData(Vector3f data, String lerpMode) {
            this.data = data;
            this.lerpMode = lerpMode;
         }
      }
   }
}
