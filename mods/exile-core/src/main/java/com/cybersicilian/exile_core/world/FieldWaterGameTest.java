package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.Irrigation;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless checks for dry fields (#475). Each test paints its plot's biome, runs synchronously through the real
 * crop-growth hooks ({@code CommonHooks.canCropGrow} and {@code fireCropGrowPost}, as vanilla's crops call them),
 * and paints the old biome back before it ends, so no other test sees the desert.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FieldWaterGameTest {
    private static final BlockPos SOIL = new BlockPos(0, 1, 0), CROP = new BlockPos(0, 2, 0), WATER = new BlockPos(3, 1, 0);
    private static final int TRIES = 600;

    private FieldWaterGameTest() {}

    /** Stone floor, farmland at the given moisture, young wheat on it. */
    private static BlockState plot(GameTestHelper h, int moisture) {
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, moisture));
        BlockState wheat = Blocks.WHEAT.defaultBlockState();
        h.setBlock(CROP, wheat);
        return wheat;
    }

    /**
     * Runs {@code body} with the plot painted {@code biome}, then paints the old biome back. A block's biome is read
     * from a jittered pick among the 4-block cells round it ({@code BiomeManager}), so the paint reaches well past the
     * crop on every side, height too; painting only the plot left the crop reading the old biome at some test spots.
     */
    static void inBiome(GameTestHelper h, ResourceKey<Biome> biome, Runnable body) { inBiome(h, biome, 8, body); }

    /** As above, painting {@code reach} blocks out each side (a test that reads farther out than the plot). */
    static void inBiome(GameTestHelper h, ResourceKey<Biome> biome, int reach, Runnable body) {
        ServerLevel level = h.getLevel();
        BlockPos from = h.absolutePos(new BlockPos(-reach, -6, -reach)), to = h.absolutePos(new BlockPos(reach, 10, reach));
        Holder<Biome> before = level.getBiome(h.absolutePos(CROP));
        Holder<Biome> paint = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome);
        FillBiomeCommand.fill(level, from, to, paint);
        try {
            body.run();
        } finally {
            FillBiomeCommand.fill(level, from, to, before);
        }
    }

    private static int grows(GameTestHelper h, BlockState crop) {
        int grew = 0;
        for (int i = 0; i < TRIES; i++) if (CommonHooks.canCropGrow(h.getLevel(), h.absolutePos(CROP), crop, true)) grew++;
        return grew;
    }

    /** Whether {@code grew} of {@link #TRIES} is about {@code expected}, the share the pace and irrigation leave. */
    private static boolean about(int grew, double expected) {
        return Math.abs(grew / (double) TRIES - expected) <= 0.06;
    }

    /** The share the world's pace leaves a crop that irrigation leaves {@code irrigated} (docs/pacing.md). */
    private static double paced(double irrigated) { return PaceTable.current().growth(irrigated); }

    /**
     * The share a crop keeps after its climate band (#3006): wheat is out of band in the desert, and {@link CropBands}
     * keeps only that share of its chances on top of the pace and the water, as a separate roll.
     */
    private static double banded(GameTestHelper h, BlockState crop) {
        return CropBands.growth(h.getLevel(), h.absolutePos(CROP), crop);
    }

    /** A dry desert field keeps about a third of its paced growth. */
    @GameTest(template = "empty", batch = "field_water")
    public static void parchedDesertFieldGrowsAtAThird(GameTestHelper h) {
        BlockState wheat = plot(h, 0);
        inBiome(h, Biomes.DESERT, () -> {
            double expected = paced(FiniteWorldTable.INSTANCE.irrigation().parchedGrowth()) * banded(h, wheat);
            int grew = grows(h, wheat);
            if (!about(grew, expected)) h.fail("Parched wheat grew " + grew + " of " + TRIES + ", not about " + expected);
        });
        h.succeed();
    }

    /** A watered desert field grows at the world's pace, and drinks its water block after a bucket's worth of stages. */
    @GameTest(template = "empty", batch = "field_water")
    public static void wateredDesertFieldDrinksItsWater(GameTestHelper h) {
        BlockState wheat = plot(h, 7);
        h.setBlock(WATER, Blocks.WATER);
        inBiome(h, Biomes.DESERT, () -> {
            int grew = grows(h, wheat);
            double expected = paced(1.0) * banded(h, wheat);
            if (!about(grew, expected)) { h.fail("Watered wheat grew " + grew + " of " + TRIES + ", not about " + expected); return; }
            ServerLevel level = h.getLevel();
            Irrigation.Tuning t = FiniteWorldTable.INSTANCE.irrigation();
            int draw = Irrigation.stageDraw(RoomClimates.outdoor(level, h.absolutePos(CROP)), t);
            int owed = FieldWaterData.get(level).owed(new ChunkPos(h.absolutePos(CROP)));
            int stages = (t.sourceMb() - owed + draw - 1) / draw;
            for (int i = 0; i < stages - 1; i++) CommonHooks.fireCropGrowPost(level, h.absolutePos(CROP), wheat);
            if (!h.getBlockState(WATER).is(Blocks.WATER)) { h.fail("The water went before a bucket's worth of stages"); return; }
            CommonHooks.fireCropGrowPost(level, h.absolutePos(CROP), wheat);
            if (h.getBlockState(WATER).is(Blocks.WATER)) h.fail("The water block survived " + stages + " stages at " + draw + " mB");
        });
        h.succeed();
    }

    /** In the plains the same dry farmland is untouched: the world's pace only, nothing owed. */
    @GameTest(template = "empty", batch = "field_water")
    public static void plainsFieldIsUntouched(GameTestHelper h) {
        BlockState wheat = plot(h, 0);
        inBiome(h, Biomes.PLAINS, () -> {
            int grew = grows(h, wheat);
            if (!about(grew, paced(1.0))) { h.fail("Plains wheat grew " + grew + " of " + TRIES + ", not about " + paced(1.0)); return; }
            ChunkPos chunk = new ChunkPos(h.absolutePos(CROP));
            int before = FieldWaterData.get(h.getLevel()).owed(chunk);
            for (int i = 0; i < 50; i++) CommonHooks.fireCropGrowPost(h.getLevel(), h.absolutePos(CROP), wheat);
            int after = FieldWaterData.get(h.getLevel()).owed(chunk);
            if (after != before) h.fail("A plains field ran up a water debt: " + before + " -> " + after);
        });
        h.succeed();
    }

    /** Frost (#750): in the snowy plains, wheat in the open doesn't grow at all. */
    @GameTest(template = "empty", batch = "field_water")
    public static void frostStopsWheatInTheOpen(GameTestHelper h) {
        BlockState wheat = plot(h, 7);
        inBiome(h, Biomes.SNOWY_PLAINS, () -> {
            int grew = grows(h, wheat);
            if (grew > 0) h.fail("Wheat grew " + grew + " of " + TRIES + " times in the open snow");
        });
        h.succeed();
    }

    /** The same wheat in a glass room warmed by two furnaces grows: the room is a greenhouse (#750). */
    @GameTest(template = "empty", batch = "field_water")
    public static void aWarmGlassRoomIsAGreenhouse(GameTestHelper h) {
        BlockState wheat = plot(h, 7);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 1; y <= 4; y++) {
            boolean shell = Math.abs(x) == 3 || Math.abs(z) == 3 || y == 4;
            if (shell) h.setBlock(new BlockPos(x, y, z), Blocks.GLASS);
        }
        BlockState lit = Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.LIT, true);
        h.setBlock(new BlockPos(2, 1, 2), lit);
        h.setBlock(new BlockPos(-2, 1, -2), lit);
        inBiome(h, Biomes.SNOWY_PLAINS, () -> {
            int grew = grows(h, wheat);
            if (grew == 0) h.fail("Wheat in a heated glass room in the snow never grew ("
                    + RoomClimates.nearby(h.getLevel(), h.absolutePos(CROP), false).tempC() + " °C)");
        });
        h.succeed();
    }

    /** Crop climate band readout (#3309): damp-band crop reads out of band dry on plains, in band watered; desert crop is drought-hardy. */
    @GameTest(template = "empty", batch = "field_water")
    public static void cropBandReadoutShowsOutOfBandWateredAndDroughtHardy(GameTestHelper h) {
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 0));
        var rice = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("farmersdelight", "rice"));
        if (rice.isEmpty()) {
            h.fail("Farmers Delight rice is missing; cannot verify the paddy readout");
            return;
        }
        BlockState dampCrop = rice.get().defaultBlockState();
        inBiome(h, Biomes.PLAINS, () -> {
            CropBands.Readout dry = CropBands.readout(h.getLevel(), h.absolutePos(CROP), dampCrop);
            if (dry == null || !dry.band().id().equals("paddy") || dry.inBand() || dry.growthPct() != 50 || !dry.waterHelps()) {
                h.fail("Expected out-of-band 50% with waterHelps on dry plains, got " + dry);
                return;
            }
            h.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
            CropBands.Readout wet = CropBands.readout(h.getLevel(), h.absolutePos(CROP), dampCrop);
            if (wet == null || !wet.inBand() || wet.growthPct() != 100) {
                h.fail("Expected in-band 100% on moist plains farmland, got " + wet);
            }
        });
        var desertBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dragonfruit_fruit"));
        if (desertBlock.isEmpty()) {
            h.fail("Dragonfruit crop is missing; cannot verify the desert readout");
            return;
        }
        inBiome(h, Biomes.DESERT, () -> {
                CropBands.Readout d = CropBands.readout(h.getLevel(), h.absolutePos(CROP), desertBlock.get().defaultBlockState());
                if (d == null || !d.band().id().equals("desert") || !d.droughtHardy() || !d.inBand()) {
                    h.fail("Expected in-band drought-hardy readout in desert, got " + d);
                }
        });
        h.succeed();
    }
}
