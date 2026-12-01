package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

/**
 * The Welkin's sky (dimension type effects {@code exile_wilderness:welkin}): the overworld's sun, moon and stars, and
 * its weather clouds (vanilla's or Better Clouds') drawn just over the cloud sea, so the sea has tops.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WelkinEffects extends DimensionSpecialEffects {
    private WelkinEffects() {
        super(Welkin.SEA_TOP + 2, true, SkyType.NORMAL, false, false);
    }

    @SubscribeEvent
    static void register(RegisterDimensionSpecialEffectsEvent event) {
        event.register(Welkin.LEVEL.location(), new WelkinEffects());
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fog, float brightness) {
        return fog.multiply(brightness * 0.94F + 0.06F, brightness * 0.94F + 0.06F, brightness * 0.91F + 0.09F);
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }
}
