package com.cybersicilian.exile_core.soil;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionConfig;
import com.cybersicilian.exile_core.pollution.PollutionService;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/**
 * Acid rain on soil (#2639, from #977's compounds): rain falling through air that holds sulphur dioxide leaches the
 * soil. Each growth stage a crop takes in the rain under such air draws {@link SoilTable#acidRain}'s leach from its
 * soil on top of its own demand, scaled by the sulphur dioxide alone (soot and carbon dioxide do not acidify), so a
 * field downwind of a roaster wears out faster in wet weather and wants amending sooner. Soil with no crop stage to
 * ride on takes the same leach on its own random tick in the rain (#2641): fallow farmland, with nothing standing on it
 * (open sky above, {@code mixin/FallowAcidRainMixin}), and Dynamic Trees' rooty soil, whose rain comes through the
 * canopy ({@code RootySoilNutrientsMixin}). Server thread only.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class SoilAcidRain {
    private SoilAcidRain() {}

    @SubscribeEvent
    public static void onPost(CropGrowEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !PollutionConfig.enabled() || !level.isRainingAt(e.getPos())) return;
        BlockPos soil = SoilFertility.soilUnder(level, e.getPos());
        if (soil != null) leach(level, soil);
    }

    /**
     * A soil's own random tick (#2641): if rain falls on it now, what its air's sulphur dioxide leaches. Open soil needs
     * rain on the block above it; soil under a canopy ({@code canopy}, rooty soil under its tree) needs only rain in
     * the weather and the biome.
     */
    public static void rained(ServerLevel level, BlockPos soil, boolean canopy) {
        if (!PollutionConfig.enabled() || !level.isRaining()) return;
        boolean wet = canopy
                ? level.getBiome(soil).value().getPrecipitationAt(soil) == Biome.Precipitation.RAIN
                : level.isRainingAt(soil.above());
        if (wet) leach(level, soil);
    }

    /** Rain on the soil at {@code soil} now: what its air's sulphur dioxide leaches from it. Returns what it took. */
    public static SoilNutrients leach(ServerLevel level, BlockPos soil) {
        Optional<SoilTable.Soil> s = SoilTable.INSTANCE.soil(level.getBlockState(soil));
        if (s.isEmpty()) return SoilNutrients.EMPTY;
        SoilNutrients take = SoilTable.INSTANCE.acidRain().at(PollutionService.INSTANCE.compoundAt(level, soil, Compound.SULPHUR_DIOXIDE));
        if (take.equals(SoilNutrients.EMPTY)) return take;
        SoilFertility.set(level, soil, s.get(), SoilFertility.nutrients(level, soil, s.get()).depletedBy(take));
        return take;
    }
}
