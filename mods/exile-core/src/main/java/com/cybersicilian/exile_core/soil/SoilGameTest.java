package com.cybersicilian.exile_core.soil;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionData;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless checks for soil N-P-K (#2501), run through the real crop-growth hooks ({@code CommonHooks.canCropGrow} and
 * {@code fireCropGrowPost}, as vanilla's crops call them): a spent field refuses its crop, a growth stage draws the
 * crop's demand, and an amendment puts nutrients back. Wet farmland, so dry-field irrigation (#475) stays out of it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SoilGameTest {
    private static final BlockPos SOIL = new BlockPos(0, 1, 0), CROP = new BlockPos(0, 2, 0);
    private static final int TRIES = 300;
    private static final ResourceLocation ROOTY = ResourceLocation.fromNamespaceAndPath("dynamictrees", "rooty_soil");
    private static final double EPS = 0.0015;   // stored in thousandths (SoilData)

    private SoilGameTest() {}

    /** Stone floor, wet farmland, young wheat on it; returns the wheat. */
    private static BlockState plot(GameTestHelper h) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        BlockState wheat = Blocks.WHEAT.defaultBlockState();
        h.setBlock(CROP, wheat);
        return wheat;
    }

    private static int grows(GameTestHelper h, BlockState crop) {
        int grew = 0;
        for (int i = 0; i < TRIES; i++) if (CommonHooks.canCropGrow(h.getLevel(), h.absolutePos(CROP), crop, true)) grew++;
        return grew;
    }

    private static SoilTable.Soil soil(GameTestHelper h) {
        return SoilTable.INSTANCE.soil(h.getBlockState(SOIL)).orElseThrow(() -> new IllegalStateException("Farmland is not in the soil table"));
    }

    /** Fresh farmland grows its wheat; the same farmland spent to nothing never does. */
    @GameTest(template = "empty")
    public static void spentSoilRefusesItsCrop(GameTestHelper h) {
        BlockState wheat = plot(h);
        ServerLevel level = h.getLevel();
        BlockPos soilAt = h.absolutePos(SOIL);
        SoilTable.Soil soil = soil(h);
        SoilFertility.set(level, soilAt, soil, soil.base());
        int fresh = grows(h, wheat);
        SoilFertility.set(level, soilAt, soil, SoilNutrients.EMPTY);
        int spent = grows(h, wheat);
        SoilData.get(level).forget(soilAt);
        if (fresh == 0) h.fail("Wheat on fresh farmland never grew in " + TRIES + " tries");
        else if (spent > 0) h.fail("Wheat on spent farmland grew " + spent + " of " + TRIES + " times");
        else h.succeed();
    }

    /** Soil worn to a quarter of its base (half its comfort) grows its crop about half as often: a slope, not a cliff (#2604). */
    @GameTest(template = "empty")
    public static void wornSoilSlowsItsCrop(GameTestHelper h) {
        BlockState wheat = plot(h);
        ServerLevel level = h.getLevel();
        BlockPos soilAt = h.absolutePos(SOIL);
        SoilTable.Soil soil = soil(h);
        SoilFertility.set(level, soilAt, soil, soil.base());
        int fresh = grows(h, wheat);
        SoilFertility.set(level, soilAt, soil, soil.base().scaled(soil.comfort() / 2));
        int worn = grows(h, wheat);
        SoilData.get(level).forget(soilAt);
        if (worn == 0) h.fail("Wheat on worn farmland never grew: a cliff, not a slope");
        else if (worn > fresh * 0.8) h.fail("Wheat on worn farmland grew " + worn + " times, fresh " + fresh + ": no slower");
        else h.succeed();
    }

    /** A growth stage draws the crop's demand from the soil under it. */
    @GameTest(template = "empty")
    public static void growthDrawsTheCropsDemand(GameTestHelper h) {
        BlockState wheat = plot(h);
        ServerLevel level = h.getLevel();
        BlockPos soilAt = h.absolutePos(SOIL);
        SoilTable.Soil soil = soil(h);
        SoilFertility.set(level, soilAt, soil, soil.base());
        CommonHooks.fireCropGrowPost(level, h.absolutePos(CROP), wheat);
        SoilNutrients expected = soil.base().depletedBy(SoilTable.INSTANCE.demand(wheat));
        Optional<SoilNutrients> after = SoilFertility.nutrients(level, soilAt);
        SoilData.get(level).forget(soilAt);
        if (after.isEmpty()) h.fail("Farmland read as no soil");
        else if (!near(after.get(), expected)) h.fail("After one stage the soil held " + after.get() + ", not " + expected);
        else h.succeed();
    }

    /** An amendment spread on spent soil puts its nutrients back, on that soil only at radius 0. */
    @GameTest(template = "empty")
    public static void amendmentRestoresSpentSoil(GameTestHelper h) {
        plot(h);
        BlockPos next = new BlockPos(1, 1, 0);
        h.setBlock(next, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        ServerLevel level = h.getLevel();
        BlockPos soilAt = h.absolutePos(SOIL), nextAt = h.absolutePos(next);
        SoilTable.Soil soil = soil(h);
        SoilFertility.set(level, soilAt, soil, SoilNutrients.EMPTY);
        SoilFertility.set(level, nextAt, soil, SoilNutrients.EMPTY);
        SoilNutrients add = new SoilNutrients(0.3, 0.15, 0.05);
        int amended = SoilFertility.amend(level, h.absolutePos(CROP), 0, add);
        SoilNutrients here = SoilFertility.nutrients(level, soilAt).orElse(SoilNutrients.FULL);
        SoilNutrients beside = SoilFertility.nutrients(level, nextAt).orElse(SoilNutrients.FULL);
        SoilData.get(level).forget(soilAt);
        SoilData.get(level).forget(nextAt);
        if (amended != 1) h.fail("A radius-0 amendment reached " + amended + " soils, not 1");
        else if (!near(here, add)) h.fail("Amended soil held " + here + ", not " + add);
        else if (!near(beside, SoilNutrients.EMPTY)) h.fail("The soil beside was amended too: " + beside);
        else h.succeed();
    }

    /**
     * Dynamic Trees' rooty soil follows the crops' slope (#2633): fresh, its tree's growth roll always goes ahead; worn to
     * half its comfort, about half the time; spent, never. Skipped when Dynamic Trees is not loaded.
     */
    @GameTest(template = "empty")
    public static void wornRootySoilSlowsItsTree(GameTestHelper h) {
        Optional<BlockState> rooty = BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, ROOTY))
                .flatMap(set -> set.stream().findFirst()).map(b -> b.value().defaultBlockState());
        if (rooty.isEmpty()) {
            h.succeed();   // no Dynamic Trees: nothing to check
            return;
        }
        h.setBlock(SOIL, rooty.get());
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(SOIL);
        SoilTable.Soil soil = SoilTable.INSTANCE.soil(h.getBlockState(SOIL)).orElse(null);
        if (soil == null) {
            h.fail("Rooty soil is not in the soil table");
            return;
        }
        SoilNutrients demand = SoilTable.INSTANCE.treeDemand();
        SoilFertility.set(level, at, soil, soil.base());
        double fresh = SoilFertility.odds(level, at, demand);
        SoilFertility.set(level, at, soil, soil.base().scaled(soil.comfort() * 0.75));
        double worn = SoilFertility.odds(level, at, demand);
        SoilFertility.set(level, at, soil, soil.base().scaled(soil.comfort() / 2));
        double more = SoilFertility.odds(level, at, demand);
        SoilFertility.set(level, at, soil, SoilNutrients.EMPTY);
        double spent = SoilFertility.odds(level, at, demand);
        SoilData.get(level).forget(at);
        if (fresh < 1) h.fail("Fresh rooty soil slowed its tree: odds " + fresh);
        else if (!(worn < 1 && more < worn && more > 0)) h.fail("Rooty soil did not ease off gradually: " + worn + ", then " + more);
        else if (spent > 0) h.fail("Spent rooty soil still let its tree grow: odds " + spent);
        else h.succeed();
    }

    /**
     * Acid rain (#2639): rain on farmland under heavy sulphur dioxide leaches its potassium; the same air as soot leaches
     * nothing. Calls the rain itself ({@link SoilAcidRain#leach}), so the server's weather is left alone. The chunk's air
     * and mix are put back.
     */
    @GameTest(template = "empty")
    public static void sulphurousRainLeachesSoil(GameTestHelper h) {
        plot(h);
        ServerLevel level = h.getLevel();
        BlockPos soilAt = h.absolutePos(SOIL);
        SoilTable.Soil soil = soil(h);
        long chunk = ChunkPos.asLong(soilAt.getX() >> 4, soilAt.getZ() >> 4);
        PollutionData air = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(air.air());
        Map<Compound, Map<Long, Double>> savedMix = new HashMap<>();
        air.mix().forEach((c, m) -> savedMix.put(c, new HashMap<>(m)));
        double heavy = SoilTable.INSTANCE.acidRain().curve().heavy();

        air.set(Map.of());
        air.setMix(Map.of());
        air.add(chunk, heavy, Mix.of(Map.of(Compound.SOOT, 1.0)));
        SoilFertility.set(level, soilAt, soil, soil.base());
        SoilNutrients sooty = SoilAcidRain.leach(level, soilAt);

        air.set(Map.of());
        air.setMix(Map.of());
        air.add(chunk, heavy, Mix.of(Map.of(Compound.SULPHUR_DIOXIDE, 1.0)));
        SoilFertility.set(level, soilAt, soil, soil.base());
        SoilAcidRain.leach(level, soilAt);
        SoilNutrients after = SoilFertility.nutrients(level, soilAt).orElse(soil.base());

        air.set(saved);
        air.setMix(savedMix);
        SoilData.get(level).forget(soilAt);
        SoilNutrients leach = SoilTable.INSTANCE.acidRain().leach();
        if (!sooty.equals(SoilNutrients.EMPTY)) h.fail("Sooty rain leached the soil: " + sooty);
        else if (!near(after, soil.base().depletedBy(leach))) h.fail("Sulphurous rain left " + after + ", not the base less " + leach);
        else if (after.potassium() >= soil.base().potassium()) h.fail("Sulphurous rain took no potassium");
        else h.succeed();
    }

    private static boolean near(SoilNutrients a, SoilNutrients b) {
        return Math.abs(a.nitrogen() - b.nitrogen()) < EPS && Math.abs(a.phosphorus() - b.phosphorus()) < EPS
                && Math.abs(a.potassium() - b.potassium()) < EPS;
    }
}
