package net.saksolm.monsterexpansion.client;

import java.util.Optional;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLivingEvent.Post;
import net.neoforged.neoforge.client.event.RenderLivingEvent.Pre;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.capabilities.IActionAnimator;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import org.joml.Vector3f;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class AnimationEvents {
   public static final Map<Integer, Map<String, TransformData>> clientVisualCache = new ConcurrentHashMap<>();
   private static PlayerBoneAnimator<AbstractClientPlayer> pendingAnimator = null;

   @SubscribeEvent
   public static void onRenderPlayerPre(Pre<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> event) {
      if (event.getRenderer() instanceof PlayerRenderer) {
         AbstractClientPlayer player = (AbstractClientPlayer)event.getEntity();
         Optional.ofNullable(player.getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> {
            if (cap.isPlaying()) {
               if (cap.shouldLockHead()) {
                  float headYaw = player.getYHeadRot();
                  float headYawO = player.yHeadRotO;
                  player.setYBodyRot(headYaw);
                  player.yBodyRotO = headYawO;
               } else {
                  float forcedYaw = cap.getForcedYaw();
                  if (forcedYaw != -1.0F) {
                     player.setYBodyRot(forcedYaw);
                     player.yBodyRotO = forcedYaw;
                  }
               }
            }
         });
      }
   }

   public static void applyBodyAnimation(AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model, float partialTicks) {
      IActionAnimator cap = Optional.ofNullable((IActionAnimator)player.getCapability(ModCapabilities.ACTION_ANIMATOR)).orElse(null);
      if (cap != null && cap.isPlaying()) {
         ResourceLocation animId = cap.getAnimationID();
         AnimationSystem.AnimationClip clip = AnimationSystem.getAnimation(animId);
         if (clip != null) {
            float maxTicks = (float)cap.getLength();
            float currentTick = Math.max(0.0F, maxTicks - (float)cap.getTimer() + partialTicks);
            float timeInSeconds = currentTick / 20.0F;
            if (clip.length > 0.0F && timeInSeconds > clip.length) {
               timeInSeconds = clip.length;
            }

            float blendAlpha = 1.0F;
            if (cap.getTransitionDuration() > 0) {
               float transTick = (float)cap.getTransitionTimer() + partialTicks;
               blendAlpha = Math.min(transTick / (float)cap.getTransitionDuration(), 1.0F);
            }

            Map<String, TransformData> snap = cap.getSnapshot();
            if (snap == null || snap.isEmpty()) {
               Map<String, TransformData> cached = clientVisualCache.get(player.getId());
               if (cached != null && !cached.isEmpty()) {
                  snap = cached;
               } else {
                  snap = new HashMap<>();
               }
            }

            Set<String> mask = cap.getBoneMask();
            PlayerBoneAnimator<AbstractClientPlayer> animator = new PlayerBoneAnimator(model, clip, timeInSeconds, snap, blendAlpha, mask);
            animator.apply();
            pendingAnimator = animator;
         }
      }
   }

   @SubscribeEvent
   public static void onRenderPlayerPost(Post<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> event) {
      if (event.getEntity() instanceof AbstractClientPlayer) {
         AbstractClientPlayer player = (AbstractClientPlayer)event.getEntity();
         PlayerModel<AbstractClientPlayer> model = (PlayerModel<AbstractClientPlayer>)event.getRenderer().getModel();
         if (pendingAnimator != null) {
            Map<String, TransformData> computed = pendingAnimator.getLastComputedData();
            if (computed != null && !computed.isEmpty()) {
               clientVisualCache.put(player.getId(), new HashMap<>(computed));
            }

            pendingAnimator.restore();
            pendingAnimator = null;
         } else {
            Optional.ofNullable(player.getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> {
               if (!cap.isPlaying()) {
                  clientVisualCache.remove(player.getId());
               }
            });
            Map<String, TransformData> snapshot = new HashMap<>();
            scrapeVanillaPart(snapshot, "head", model.head);
            scrapeVanillaPart(snapshot, "body", model.body);
            scrapeVanillaPart(snapshot, "right_arm", model.rightArm);
            scrapeVanillaPart(snapshot, "left_arm", model.leftArm);
            scrapeVanillaPart(snapshot, "right_leg", model.rightLeg);
            scrapeVanillaPart(snapshot, "left_leg", model.leftLeg);
            clientVisualCache.putIfAbsent(player.getId(), snapshot);
         }
      }
   }

   public static void scrapeVanillaPart(Map<String, TransformData> map, String name, ModelPart part) {
      float deg = 180.0F / (float)Math.PI;
      Vector3f rot = new Vector3f(part.xRot * deg, part.yRot * deg, part.zRot * deg);
      Vector3f pos = new Vector3f(0.0F, 0.0F, 0.0F);
      map.put(name, new TransformData(rot, pos));
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Post event) {
      if (event.getEntity().level().isClientSide) {
         Optional.ofNullable(event.getEntity().getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> {
            cap.decreaseTimer(event.getEntity().tickCount);
            if (cap.isPlaying()) {
               if (cap.shouldLockHead()) {
                  event.getEntity().setYBodyRot(event.getEntity().getYHeadRot());
               } else {
                  float forcedYaw = cap.getForcedYaw();
                  if (forcedYaw != -1.0F) {
                     event.getEntity().setYBodyRot(forcedYaw);
                  }
               }
            }
         });
      }
   }
}
