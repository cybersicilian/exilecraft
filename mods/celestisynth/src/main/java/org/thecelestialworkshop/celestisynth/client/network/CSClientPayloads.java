package org.thecelestialworkshop.celestisynth.client.network;

import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.thecelestialworkshop.celestisynth.Celestisynth;
import org.thecelestialworkshop.celestisynth.api.animation.player.AnimationManager;
import org.thecelestialworkshop.celestisynth.api.animation.player.CSAnimator;
import org.thecelestialworkshop.celestisynth.api.animation.player.LayerManager;
import org.thecelestialworkshop.celestisynth.api.animation.player.PlayerAnimationContainer;
import org.thecelestialworkshop.celestisynth.api.mixin.PlayerMixinSupport;
import org.thecelestialworkshop.celestisynth.common.capabilities.CSEntityCapabilityProvider;
import org.thecelestialworkshop.celestisynth.common.network.c2s.UpdateAnimationToAllPacket;
import org.thecelestialworkshop.celestisynth.common.network.s2c.*;
import org.thecelestialworkshop.celestisynth.common.registry.CSPlayerAnimations;

/** Client-side payload handlers, kept apart so the dedicated server never loads client classes. */
public final class CSClientPayloads {
    private CSClientPayloads() {
    }

    public static void changeCamera(ChangeCameraTypePacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == p.playerTarget()) mc.options.setCameraType(CameraType.values()[p.enumID()]);
    }

    public static void shakeScreen(ShakeScreenToAllPacket p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getPlayerByUUID(p.playerId()) instanceof PlayerMixinSupport pms) {
            pms.setScreenShakeDuration(p.duration());
            pms.setScreenShakeFadeoutBegin(p.fadeOutStart());
            pms.setScreenShakeIntensity(p.intensity());
        }
    }

    public static void groupedParticle(UpdateGroupedParticlePacket p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !(p.particle() instanceof ParticleOptions options)) return;
        int count = Math.max(p.count(), 1);
        for (int i = 0; i < count; ++i) {
            double ox = p.count() == 0 ? 0 : level.random.nextGaussian() * p.xDist();
            double oy = p.count() == 0 ? 0 : level.random.nextGaussian() * p.yDist();
            double oz = p.count() == 0 ? 0 : level.random.nextGaussian() * p.zDist();
            try {
                level.addAlwaysVisibleParticle(options, true, p.x() + ox, p.y() + oy, p.z() + oz, p.xSpeed(), p.ySpeed(), p.zSpeed());
            } catch (Throwable t) {
                Celestisynth.LOGGER.warn("Could not spawn particle effect {}", p.particle());
            }
        }
    }

    public static void animation(UpdateAnimationToAllPacket p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(p.playerId()) instanceof AbstractClientPlayer player) {
            animatePlayer(p.layerIndex(), p.animId(), player);
        }
    }

    public static void animatePlayer(int layerIndex, ResourceLocation animId, AbstractClientPlayer player) {
        ModifierLayer<IAnimation> layer = switch (layerIndex) {
            case LayerManager.MAIN_LAYER -> CSAnimator.animationData.get(player);
            case LayerManager.LOW_PRIORITY_LAYER -> CSAnimator.otherAnimationData.get(player);
            case LayerManager.MIRRORED_LAYER -> CSAnimator.mirroredAnimationData.get(player);
            default -> throw new IllegalStateException("Invalid layer index!");
        };
        if (layer == null) return;
        @Nullable PlayerAnimationContainer animation = CSPlayerAnimations.byId(animId);
        if (animation == null) Celestisynth.LOGGER.warn("Failed to capture animation for server sync: {}", animId);
        if (layerIndex == LayerManager.MAIN_LAYER) AnimationManager.playAnimation(null, CSAnimator.mirroredAnimationData.get(player));
        if (layerIndex == LayerManager.MIRRORED_LAYER) AnimationManager.playAnimation(null, CSAnimator.animationData.get(player));
        AnimationManager.playAnimation(animation == null || animation == CSPlayerAnimations.CLEAR ? null : animation.asAnimation(), layer);
    }

    public static void entityState(EntityStatePacket p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Entity entity = level.getEntity(p.entityId());
        if (entity instanceof LivingEntity living) {
            CSEntityCapabilityProvider.get(living).ifPresent(data -> data.readSync(p.data()));
        }
    }
}
