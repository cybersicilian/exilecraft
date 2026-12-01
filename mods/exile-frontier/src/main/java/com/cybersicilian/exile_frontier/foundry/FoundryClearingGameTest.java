package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Sunken Foundry's clearing (#42): no structure starts within 32 chunks (512 blocks) of the centre in the
 * overworld, none within 3 chunks of the Descent's landing in the layer below ({@link Below}), and the rule stays out
 * of other dimensions. The look on real seeds is Exile Lens's centre shots.
 * Run with {@code ./gradlew :exile-frontier:runGameTestServer}.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FoundryClearingGameTest {
    private FoundryClearingGameTest() {
    }

    @GameTest(template = "empty")
    public static void noStructureStartsInTheClearing(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        ChunkGenerator generator = overworld.getChunkSource().getGenerator();
        Holder<Structure> village = overworld.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getHolderOrThrow(BuiltinStructures.VILLAGE_PLAINS);
        int r = FoundryClearing.RADIUS;
        for (ChunkPos inside : new ChunkPos[]{new ChunkPos(0, 0), new ChunkPos(r, -r), new ChunkPos(-r, 7)}) {
            helper.assertTrue(FoundryClearing.refuses(generator, village, inside), "a village may start at " + inside);
        }
        for (ChunkPos outside : new ChunkPos[]{new ChunkPos(r + 1, 0), new ChunkPos(0, -r - 1)}) {
            helper.assertFalse(FoundryClearing.refuses(generator, village, outside), "no village may start at " + outside);
        }
        ServerLevel below = Below.level(helper.getLevel().getServer());
        if (below != null) {
            ChunkGenerator belowGenerator = below.getChunkSource().getGenerator();
            helper.assertTrue(FoundryClearing.refuses(belowGenerator, village, new ChunkPos(3, -3)),
                    "a structure may start near the landing in " + below.dimension().location());
            helper.assertFalse(FoundryClearing.refuses(belowGenerator, village, new ChunkPos(4, 0)),
                    "the landing's clearing reaches beyond its radius");
        }
        for (ResourceKey<Level> other : List.of(Level.NETHER, Level.END)) {
            ServerLevel level = helper.getLevel().getServer().getLevel(other);
            if (level != null && level != below) {
                helper.assertFalse(FoundryClearing.refuses(level.getChunkSource().getGenerator(), village,
                        new ChunkPos(0, 0)), "the clearing reaches into " + other.location());
            }
        }
        helper.succeed();
    }
}
