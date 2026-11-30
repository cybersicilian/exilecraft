package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A warm spring warms the snow round it (#786): beside its pool the air reads warm, a few steps on it is cold again. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WarmSpringGameTest {
    private WarmSpringGameTest() {}

    private static RoomClimate.Warmth warmth(GameTestHelper h, BlockPos at) {
        return RoomClimate.Warmth.of(RoomClimates.outdoor(h.getLevel(), h.absolutePos(at)).tempC());
    }

    @GameTest(template = "empty", batch = "warm_spring", timeoutTicks = 1200)
    public static void warmSpringWarmsTheSnowBesideIt(GameTestHelper h) {
        // Painted 16 out, so ten blocks off still reads the painted snow, not whatever lies past the box, and every
        // chunk of the paint loaded first: the biome fill and the spring's scan both skip chunks not yet loaded (#1090).
        Arena.whenLoaded(h, new BlockPos(-PAINT, 0, -PAINT), new BlockPos(PAINT, 0, PAINT), () -> paintedSnow(h));
    }

    private static final int PAINT = 16;

    private static void paintedSnow(GameTestHelper h) {
        FieldWaterGameTest.inBiome(h, Biomes.SNOWY_PLAINS, PAINT, () -> {
            WarmSprings.forget();
            BlockPos far = new BlockPos(0, 2, 6);
            RoomClimate.Warmth before = warmth(h, far);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.CALCITE);
                h.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
            }
            WarmSprings.forget();
            RoomClimate.Warmth beside = warmth(h, new BlockPos(4, 2, 0));
            WarmSprings.forget();
            h.assertTrue(before.compareTo(RoomClimate.Warmth.COOL) < 0, "snowy plains read " + before + ", expected cold");
            h.assertTrue(beside == RoomClimate.Warmth.WARM, "beside the spring read " + beside + ", expected warm");
            h.assertTrue(warmth(h, new BlockPos(10, 2, 0)) == before, "ten blocks off the spring is not warmed");
        });
        h.succeed();
    }
}
