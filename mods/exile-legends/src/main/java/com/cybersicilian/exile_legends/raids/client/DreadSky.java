package com.cybersicilian.exile_legends.raids.client;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

/**
 * The biter dimension's sky. Its dimension type names {@code minetorio:biter_dimension} as its effects and MineTorio
 * registers none (so it drew the Overworld's); these are the hive's: no clouds, no sunrise glow, and a fog that is
 * thick everywhere and the colour of old blood. The pack's data pack pins its time at midnight
 * ({@code datapacks/exile-progression/data/minetorio/dimension_type/biter_dimension.json}).
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DreadSky extends DimensionSpecialEffects {
    static final ResourceLocation EFFECTS = ResourceLocation.fromNamespaceAndPath("minetorio", "biter_dimension");

    private DreadSky() {
        super(Float.NaN, true, SkyType.NORMAL, false, false);
    }

    @SubscribeEvent
    public static void register(RegisterDimensionSpecialEffectsEvent event) {
        event.register(EFFECTS, new DreadSky());
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fog, float brightness) {
        float[] c = DreadClient.DREAD_COLOUR;
        return new Vec3(c[0], c[1], c[2]);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return true;
    }

    @Override
    public float[] getSunriseColor(float timeOfDay, float partialTicks) {
        return null;
    }
}
