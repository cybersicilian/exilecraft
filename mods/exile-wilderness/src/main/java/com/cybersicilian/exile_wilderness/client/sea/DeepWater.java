package com.cybersicilian.exile_wilderness.client.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sea.DepthRules;
import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The sea darkens as you go down (docs/oceans.md, "Wave 3: the deep"): with the camera in the overworld's or the Fathom's water, the water's
 * fog loses its colour and closes in by {@link DepthRules}, from the twilight to the midnight water. Client only. Only
 * ever darker and nearer than the fog already there, so blindness and the rest keep theirs.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class DeepWater {
    private DeepWater() {
    }

    /** How dark the water round the camera is, or 0 out of the sea. */
    private static float dark(Camera camera) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || (level.dimension() != Level.OVERWORLD && !Fathom.is(level))
                || camera.getFluidInCamera() != FogType.WATER) {
            return 0f;
        }
        boolean aided = camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.NIGHT_VISION) || living.hasEffect(MobEffects.CONDUIT_POWER));
        return DepthRules.dark(level.getSeaLevel() - camera.getPosition().y, aided);
    }

    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true)
    static void fog(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) {
            return;
        }
        float dark = dark(event.getCamera());
        if (dark <= 0f) {
            return;
        }
        float far = event.getFarPlaneDistance();
        ClientLevel level = Minecraft.getInstance().level;
        float end = DepthRules.fog(level != null && Fathom.is(level), event.getCamera().getPosition().y, far, dark);
        if (end >= far) {
            return;
        }
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), end * 0.25f));
        event.setFarPlaneDistance(end);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void colour(ViewportEvent.ComputeFogColor event) {
        float dark = dark(event.getCamera());
        if (dark <= 0f) {
            return;
        }
        float left = DepthRules.colour(dark);
        event.setRed(event.getRed() * left);
        event.setGreen(event.getGreen() * left);
        event.setBlue(event.getBlue() * left);
    }
}
