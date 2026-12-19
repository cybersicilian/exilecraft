package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Aviari's island buildings ({@link AviariBuildings}, {@link AviariTowers}) as their builders lay them: each stands within its kind's
 * footprint and height, holds the island's chest (one block with contents, whatever the pack's finds make of the barrel), and leaves no way in at the ground but the open air.
 * Each is also written out block by block to {@code aviari-dump/<kind>.txt} in the run folder, which
 * {@code tools/worldgen/aviari_preview.py} draws.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class AviariGameTest {
    private AviariGameTest() {
    }

    private static final IslandBuilding[] KINDS = {IslandBuilding.AVIARI_LOFT, IslandBuilding.WIND_SHRINE,
            IslandBuilding.FLEDGING_LEDGE, IslandBuilding.SKY_BIER, IslandBuilding.WATCH_SPIRE, IslandBuilding.TWIN_TOWERS,
            IslandBuilding.TIERED_ROOST, IslandBuilding.STILT_GRANARY, IslandBuilding.WIND_WHEEL};

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theAviariBuildingsStandWithinTheirPads(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ResourceKey<LootTable> loot = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/sky_aerie"));
        for (int k = 0; k < KINDS.length; k++) {
            IslandBuilding kind = KINDS[k];
            // well over the test's own floor, each on its own patch of sky
            BlockPos origin = helper.absolutePos(new BlockPos(0, 0, 0)).offset(24 * k, 40, 0);
            int reach = kind.half + 4, top = kind.height + 4;
            BoundingBox box = new BoundingBox(origin.getX() - reach, origin.getY() - 2, origin.getZ() - reach,
                    origin.getX() + reach, origin.getY() + top, origin.getZ() + reach);
            Placer pl = new Placer(level, level.getChunkSource().getGenerator(), box, origin, Direction.SOUTH);
            kind.builder.build(pl, RandomSource.create(7L + k), new IslandBuilding.Site(null, null, loot, pl, 0));
            int barrels = 0, blocks = 0;
            StringBuilder dump = new StringBuilder();
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                BlockState s = level.getBlockState(p);
                if (s.isAir()) continue;
                int x = p.getX() - origin.getX(), y = p.getY() - origin.getY(), z = p.getZ() - origin.getZ();
                if (Math.abs(x) > kind.half || Math.abs(z) > kind.half + 1 || y < 0 || y > kind.height) {
                    helper.fail(kind.id + " lays " + s + " outside its footprint, at " + x + ", " + y + ", " + z);
                    return;
                }
                blocks++;
                if (level.getBlockEntity(p) != null && !s.is(Blocks.BELL) && !s.is(Blocks.SKELETON_SKULL) && !s.is(Blocks.CAMPFIRE)) barrels++;   // the chest, as the pack keeps finds (LootHolds)
                dump.append(x).append(' ').append(y).append(' ').append(z).append(' ').append(BuiltInRegistries.BLOCK.getKey(s.getBlock())).append('\n');
            }
            try {
                Path dir = Path.of("aviari-dump");
                Files.createDirectories(dir);
                Files.writeString(dir.resolve(kind.id + ".txt"), dump.toString());
            } catch (IOException e) {
                helper.fail("could not write the dump of " + kind.id + ": " + e);
                return;
            }
            if (barrels != 1 || blocks < 40) {
                helper.fail(kind.id + " should be a building with one chest; it has " + blocks + " blocks and " + barrels + " holds");
                return;
            }
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);   // leave the sky as it was
            }
        }
        helper.succeed();
    }
}
