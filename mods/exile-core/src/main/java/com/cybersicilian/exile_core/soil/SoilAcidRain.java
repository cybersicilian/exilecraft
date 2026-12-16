package com.cybersicilian.exile_core.soil;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionConfig;
import com.cybersicilian.exile_core.pollution.PollutionService;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/**
 * Acid rain on soil (#2639, from #977's compounds): rain falling through air that holds sulphur dioxide leaches the
 * soil. Each growth stage a crop takes in the rain under such air draws {@link SoilTable#acidRain}'s leach from its
 * soil on top of its own demand, scaled by the sulphur dioxide alone (soot and carbon dioxide do not acidify), and
 * lowers its pH by the table's {@code sour} (#978), so a field downwind of a roaster wears out faster in wet weather,
 * sours until crops that mind acid slow, and wants amending and liming sooner. Soil with no crop stage to
 * ride on takes the same leach on its own random tick in the rain (#2641): fallow farmland, with nothing standing on it
 * (open sky above, {@code mixin/FallowAcidRainMixin}), and Dynamic Trees' rooty soil, whose rain comes through the
 * canopy ({@code RootySoilNutrientsMixin}). The same rain greens weathering copper sooner (#1172, {@link #weather}).
 * Server thread only.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class SoilAcidRain {
    /** Vanilla's chance of a weathering step on a copper block's random tick ({@code ChangeOverTime}). */
    private static final float COPPER_STEP = 0.05688889F;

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
        if (!PollutionConfig.enabled() || !Sky.rainingNear(level, soil)) return;
        boolean wet = canopy
                ? level.getBiome(soil).value().getPrecipitationAt(soil) == Biome.Precipitation.RAIN
                : level.isRainingAt(soil.above());
        if (wet) leach(level, soil);
    }

    /**
     * Sour rain on copper (#1172, {@code mixin/CopperAcidRainMixin}): on a weathering copper block's random tick in rain
     * under air that holds sulphur dioxide, a chance of one more weathering step, vanilla's own chance times the acid
     * rain curve's pressure (the same {@link SoilTable#acidRain} the soil leaches by). Full acid air about doubles how
     * fast it greens; clean rain adds nothing.
     */
    public static void weather(ServerLevel level, BlockPos pos, BlockState state, WeatheringCopper copper, RandomSource random) {
        if (!PollutionConfig.enabled() || !level.isRainingAt(pos.above())) return;
        double so2 = PollutionService.INSTANCE.compoundAt(level, pos, Compound.SULPHUR_DIOXIDE);
        double pressure = SoilTable.INSTANCE.acidRain().curve().pressure(so2);
        if (pressure <= 0 || random.nextFloat() >= COPPER_STEP * pressure) return;
        copper.getNext(state).ifPresent(next -> level.setBlockAndUpdate(pos, next));
    }

    /**
     * Rain on the soil at {@code soil} now: what its air's sulphur dioxide leaches from it, and the pH it sours by
     * (#978). Returns the nutrients it took.
     */
    public static SoilNutrients leach(ServerLevel level, BlockPos soil) {
        Optional<SoilTable.Soil> s = SoilTable.INSTANCE.soil(level.getBlockState(soil));
        if (s.isEmpty()) return SoilNutrients.EMPTY;
        SoilTable.AcidRain acid = SoilTable.INSTANCE.acidRain();
        double so2 = PollutionService.INSTANCE.compoundAt(level, soil, Compound.SULPHUR_DIOXIDE);
        SoilNutrients take = acid.at(so2);
        double sour = acid.souring(so2);
        if (!take.equals(SoilNutrients.EMPTY)) {
            SoilFertility.set(level, soil, s.get(), SoilFertility.nutrients(level, soil, s.get()).depletedBy(take));
        }
        if (sour > 0) SoilFertility.setPh(level, soil, s.get(), SoilFertility.ph(level, soil, s.get()) - sour);
        return take;
    }
}
