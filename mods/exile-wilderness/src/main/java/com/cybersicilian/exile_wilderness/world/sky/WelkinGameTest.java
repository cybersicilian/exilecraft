package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.island.PaintedBiomeSource;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Welkin (docs/welkin.md): it loads with its floor at 272 and the overworld's own router; the two agree on the
 * terrain where they meet; an item rising past 280 in the overworld comes out in the Welkin at the same place, and one
 * falling below the Welkin's floor comes back, keeping its speed. An island's biome is painted during a chunk's biome
 * step, before the chunk counts as having biomes.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class WelkinGameTest {
    private WelkinGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theWelkinSharesTheOverworldsTerrain(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel welkin = server.getLevel(Welkin.LEVEL);
        if (welkin == null) {
            helper.fail("The Welkin should load");
            return;
        }
        if (welkin.getMinBuildHeight() != Welkin.FLOOR) {
            helper.fail("The Welkin's floor should be " + Welkin.FLOOR + ", is " + welkin.getMinBuildHeight());
            return;
        }
        ServerLevel overworld = server.overworld();
        if (overworld.getMaxBuildHeight() != Welkin.OVERWORLD_TOP) {
            helper.fail("The cloud layer's fog is set for an overworld that stops at " + Welkin.OVERWORLD_TOP
                    + ", this one stops at " + overworld.getMaxBuildHeight());
            return;
        }
        if (welkin.getChunkSource().randomState().router() != overworld.getChunkSource().randomState().router()) {
            helper.fail("The Welkin should run on the overworld's router");
            return;
        }
        DensityFunction density = overworld.getChunkSource().randomState().router().finalDensity();
        for (int y = Welkin.FLOOR; y < Welkin.CROSS_UP + 8; y += 4) {
            DensityFunction.SinglePointContext at = new DensityFunction.SinglePointContext(1234, y, -567);
            if (density.compute(at) != welkin.getChunkSource().randomState().router().finalDensity().compute(at)) {
                helper.fail("The two dimensions should agree on the terrain at y " + y);
                return;
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void thingsCrossTheDeckBothWays(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = server.overworld();
        ServerLevel welkin = server.getLevel(Welkin.LEVEL);
        if (welkin == null) {
            helper.fail("The Welkin should load");
            return;
        }
        ItemEntity rising = new ItemEntity(overworld, 4000.5, Welkin.CROSS_UP + 1, 4000.5, new ItemStack(Items.FEATHER));
        rising.setDeltaMovement(0.1, 0.5, 0);
        overworld.addFreshEntity(rising);
        Entity up = SkyCrossing.cross(rising, overworld, Welkin.LEVEL);
        if (up == null || up.level() != welkin || Math.abs(up.getY() - (Welkin.CROSS_UP + 1)) > 1e-6
                || Math.abs(up.getX() - 4000.5) > 1e-6 || up.getDeltaMovement().y < 0.49) {
            helper.fail("A feather rising past " + Welkin.CROSS_UP + " should come out in the Welkin at the same place, "
                    + "still rising; got " + (up == null ? "nothing" : up.level().dimension().location() + " " + up.position()
                    + " " + up.getDeltaMovement()));
            return;
        }
        Entity down = SkyCrossing.cross(up, welkin, Level.OVERWORLD);
        if (down == null || down.level() != overworld || Math.abs(down.getX() - 4000.5) > 1e-6) {
            helper.fail("Falling back below " + Welkin.CROSS_DOWN + " should come out in the overworld at the same place");
            return;
        }
        if (!EntityType.ITEM.equals(down.getType())) {
            helper.fail("The feather should still be a feather");
            return;
        }
        down.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void buildingInTheSharedBandStandsInBothWorlds(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        ServerLevel welkin = overworld.getServer().getLevel(Welkin.LEVEL);
        if (welkin == null) {
            helper.fail("The Welkin should load");
            return;
        }
        BlockPos at = new BlockPos(4000, Welkin.CROSS_UP - 1, 4000);
        BlockPos chest = at.above();
        for (ServerLevel level : List.of(overworld, welkin)) {
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(chest, Blocks.AIR.defaultBlockState());
        }
        SkyBand.settle(overworld, welkin, at);
        SkyBand.settle(welkin, overworld, at);

        overworld.setBlockAndUpdate(at, Blocks.OAK_PLANKS.defaultBlockState());
        overworld.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        SkyBand.settle(overworld, welkin, at);
        helper.assertTrue(welkin.getBlockState(at).is(Blocks.OAK_PLANKS), "planks placed below should stand above too");
        helper.assertTrue(welkin.getBlockState(chest).isAir(), "a chest has no copy");

        welkin.setBlockAndUpdate(chest, Blocks.STONE.defaultBlockState());
        welkin.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        SkyBand.settle(welkin, overworld, at);
        helper.assertTrue(overworld.getBlockState(at).isAir(), "breaking the planks above should take them below too");
        helper.assertTrue(overworld.getBlockState(chest).is(Blocks.CHEST), "the chest should never be overwritten");

        overworld.setBlockAndUpdate(chest, Blocks.AIR.defaultBlockState());
        welkin.setBlockAndUpdate(chest, Blocks.AIR.defaultBlockState());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anIslandsBiomeIsPaintedInsideTheBiomeStep(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> paint = biomes.getHolderOrThrow(Biomes.DESERT);
        ChunkPos at = new ChunkPos(82, -9);
        ProtoChunk chunk = new ProtoChunk(at, UpgradeData.EMPTY, level, biomes, null);
        Holder<Biome> before = chunk.getSection(0).getNoiseBiome(3, 3, 3);
        int floor = level.getMinBuildHeight();
        int x = at.getMinBlockX();
        int z = at.getMinBlockZ();
        PaintedBiomeSource.fill(chunk, List.of(new BoundingBox(x, floor, z, x + 7, floor + 7, z + 7)),
                List.of(paint), level.getChunkSource().randomState().sampler());
        if (!chunk.getSection(0).getNoiseBiome(0, 0, 0).is(Biomes.DESERT)) {
            helper.fail("The island's box should have its biome");
            return;
        }
        if (!chunk.getSection(0).getNoiseBiome(3, 3, 3).equals(before)) {
            helper.fail("Outside the island's box the biome should stay");
            return;
        }
        helper.succeed();
    }
}
