package net.saksolm.monsterexpansion.network;

import java.util.Optional;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.saksolm.monsterexpansion.util.DistExecutor;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.client.AnimationEvents;
import net.saksolm.monsterexpansion.client.TransformData;

public class ClientboundPlayAnimationPacket implements ModPacket {
   private final int entityId;
   private final boolean stop;
   private final ResourceLocation animId;
   private final int duration;
   private final boolean lockHead;
   private final float forcedYaw;
   private final int transitionTicks;
   private final Set<String> boneMask;
   private final boolean looping;

   public ClientboundPlayAnimationPacket(
      int entityId, ResourceLocation animId, int duration, boolean lockHead, float forcedYaw, int transitionTicks, Set<String> boneMask, boolean looping
   ) {
      this.entityId = entityId;
      this.stop = false;
      this.animId = animId;
      this.duration = duration;
      this.lockHead = lockHead;
      this.forcedYaw = forcedYaw;
      this.transitionTicks = transitionTicks;
      this.boneMask = (Set<String>)(boneMask == null ? new HashSet<>() : boneMask);
      this.looping = looping;
   }

   public ClientboundPlayAnimationPacket(
      int entityId, ResourceLocation animId, int duration, boolean lockHead, float forcedYaw, int transitionTicks, Set<String> boneMask
   ) {
      this(entityId, animId, duration, lockHead, forcedYaw, transitionTicks, boneMask, false);
   }

   public ClientboundPlayAnimationPacket(int entityId, ResourceLocation animId, int duration, boolean lockHead, float forcedYaw, int transitionTicks) {
      this(entityId, animId, duration, lockHead, forcedYaw, transitionTicks, new HashSet<>(), false);
   }

   private ClientboundPlayAnimationPacket(int entityId) {
      this.entityId = entityId;
      this.stop = true;
      this.animId = ResourceLocation.fromNamespaceAndPath("dummy", "dummy");
      this.duration = 0;
      this.lockHead = false;
      this.forcedYaw = 0.0F;
      this.transitionTicks = 0;
      this.boneMask = new HashSet<>();
      this.looping = false;
   }

   public static ClientboundPlayAnimationPacket createStopPacket(int entityId) {
      return new ClientboundPlayAnimationPacket(entityId);
   }

   public ClientboundPlayAnimationPacket(FriendlyByteBuf buf) {
      this.entityId = buf.readInt();
      this.stop = buf.readBoolean();
      this.boneMask = new HashSet<>();
      if (!this.stop) {
         this.animId = buf.readResourceLocation();
         this.duration = buf.readInt();
         this.lockHead = buf.readBoolean();
         this.forcedYaw = buf.readFloat();
         this.transitionTicks = buf.readInt();
         this.looping = buf.readBoolean();
         int maskSize = buf.readInt();

         for (int i = 0; i < maskSize; i++) {
            this.boneMask.add(buf.readUtf());
         }
      } else {
         this.animId = null;
         this.duration = 0;
         this.lockHead = false;
         this.forcedYaw = 0.0F;
         this.transitionTicks = 0;
         this.looping = false;
      }
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeInt(this.entityId);
      buf.writeBoolean(this.stop);
      if (!this.stop) {
         buf.writeResourceLocation(this.animId);
         buf.writeInt(this.duration);
         buf.writeBoolean(this.lockHead);
         buf.writeFloat(this.forcedYaw);
         buf.writeInt(this.transitionTicks);
         buf.writeBoolean(this.looping);
         buf.writeInt(this.boneMask.size());

         for (String bone : this.boneMask) {
            buf.writeUtf(bone);
         }
      }
   }

   public boolean handle(Supplier<PacketContext> supplier) {
      PacketContext context = supplier.get();
      context.enqueueWork(
         () -> DistExecutor.unsafeRunWhenOn(
               Dist.CLIENT,
               () -> () -> {
                     if (Minecraft.getInstance().level != null) {
                        Entity target = Minecraft.getInstance().level.getEntity(this.entityId);
                        if (target != null) {
                           Optional.ofNullable(target.getCapability(ModCapabilities.ACTION_ANIMATOR))
                              .ifPresent(
                                 cap -> {
                                    if (this.stop) {
                                       cap.stop();
                                       AnimationEvents.clientVisualCache.remove(this.entityId);
                                    } else {
                                       Map<String, TransformData> startSnapshot = new HashMap<>();
                                       if (this.transitionTicks > 0) {
                                          Map<String, TransformData> cached = AnimationEvents.clientVisualCache.get(this.entityId);
                                          if (cached != null) {
                                             startSnapshot.putAll(cached);
                                          }
                                       }

                                       cap.playAnimation(
                                          this.animId,
                                          this.duration,
                                          this.lockHead,
                                          this.forcedYaw,
                                          this.transitionTicks,
                                          startSnapshot,
                                          this.boneMask,
                                          this.looping
                                       );
                                    }
                                 }
                              );
                        }
                     }
                  }
            )
      );
      return true;
   }
}
