package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rare dye plants (#1536): each patch feature sits in the vegetal step of every biome its tag names that the world
 * has; each plant stands on its ground and not on bedrock, drops itself and pots; and its patch, set on a pad of its
 * ground, grows some of it. Works with whatever biomes are loaded (Terralith's stand-ins only in the pack).
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class DyePlantsGameTest {
    private static final int R = 3; // a patch's reach across

    private DyePlantsGameTest() {}

    private static ResourceKey<PlacedFeature> placed(String id) {
        return ResourceKey.create(Registries.PLACED_FEATURE, ExileWilderness.id("dye_plant/" + id));
    }

    @GameTest(template = "empty")
    public static void patchesAreInTheirBiomes(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
        int step = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
        Map<String, Integer> found = new TreeMap<>();
        for (String id : DyePlants.PLANTS.keySet()) {
            ResourceKey<PlacedFeature> key = placed(id);
            helper.assertTrue(access.registryOrThrow(Registries.PLACED_FEATURE).containsKey(key), "no feature " + key.location());
            int n = 0;
            for (Holder<Biome> biome : biomes.getTagOrEmpty(TagKey.create(Registries.BIOME, ExileWilderness.id("dye_plant/" + id)))) {
                List<HolderSet<PlacedFeature>> steps = biome.value().getGenerationSettings().features();
                helper.assertTrue(steps.size() > step && steps.get(step).stream().anyMatch(f -> f.is(key)),
                        id + " is not in " + biome.getRegisteredName());
                n++;
            }
            found.put(id, n);
        }
        ExileWilderness.LOGGER.info("Dye plant patches by biomes loaded: {}", found);
        helper.assertTrue(found.values().stream().anyMatch(n -> n > 0), "no dye plant biome is loaded");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void patchesGrowOnTheirGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Registry<ConfiguredFeature<?, ?>> features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        BlockPos centre = helper.absolutePos(new BlockPos(0, 12, 0));
        Map<String, Integer> grown = new TreeMap<>();
        for (var e : DyePlants.PLANTS.entrySet()) {
            String id = e.getKey();
            DyePlants.PlantBlock plant = e.getValue().get();
            BlockState ground = BuiltInRegistries.BLOCK.getTagOrEmpty(plant.ground()).iterator().next().value().defaultBlockState();
            fill(level, centre.below(), Blocks.BEDROCK.defaultBlockState(), Blocks.AIR.defaultBlockState());
            helper.assertFalse(plant.defaultBlockState().canSurvive(level, centre), id + " stands on bedrock");
            fill(level, centre.below(), ground, Blocks.AIR.defaultBlockState());
            helper.assertTrue(plant.defaultBlockState().canSurvive(level, centre), id + " cannot stand on " + ground);
            helper.assertTrue(Block.getDrops(plant.defaultBlockState(), level, centre, null).stream()
                    .anyMatch(s -> s.is(plant.asItem())), id + " does not drop itself");
            helper.assertTrue(((FlowerPotBlock) Blocks.FLOWER_POT).getFullPotsView().containsKey(ExileWilderness.id(id)),
                    id + " does not pot");
            features.getHolderOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, ExileWilderness.id("dye_plant/" + id)))
                    .value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), centre);
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(centre.offset(-R, 0, -R), centre.offset(R, 0, R))) {
                if (level.getBlockState(p).is(plant)) {
                    n++;
                }
            }
            grown.put(id, n);
            helper.assertTrue(n > 0, id + "'s patch grew nothing on " + ground);
        }
        fill(level, centre.below(), Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState());
        ExileWilderness.LOGGER.info("Dye plant patches grown on a flat pad: {}", grown);
        helper.succeed();
    }

    /** A (2R+1)-square pad of {@code floor} with three layers of {@code above} over it, without neighbour updates. */
    private static void fill(ServerLevel level, BlockPos floor, BlockState pad, BlockState above) {
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-R, 0, -R), floor.offset(R, 3, R))) {
            level.setBlock(p, p.getY() == floor.getY() ? pad : above, Block.UPDATE_CLIENTS);
        }
    }
}
