package com.cybersicilian.exile.compat.trains;

import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Vehicle parts in every pack wood and metal (#958), by registry and tag only (so it loads without either mod's classes):
 * each table wood whose mod is loaded has its track, in {@code #create:tracks}, accepted by Create's track block entity
 * (the one assumption Create's API leaves to load order) and with a recipe; each table metal has its three parts, the
 * steps and bars climbable. Registered by {@code ExileCompat} when either patch is active.
 */
@PrefixGameTestTemplate(false)
public final class TrainPartsGameTest {
    private static final TagKey<Block> TRACKS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("create", "tracks"));

    private TrainPartsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID)
    public static void everyPackWoodHasItsTrack(GameTestHelper h) {
        if (!ModList.get().isLoaded("railways") || !ModList.get().isLoaded("create")) {
            h.succeed();
            return;
        }
        BlockEntityType<?> trackEntity = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("create", "track"));
        h.assertTrue(trackEntity != null, "Create's track block entity is registered");
        int checked = 0;
        for (TrainPartsTable.Track t : TrainPartsTable.load().tracks()) {
            if (!ModList.get().isLoaded(t.mod())) continue;
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, t.blockName());
            Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            h.assertTrue(block != null, id + " is registered");
            h.assertTrue(block.defaultBlockState().is(TRACKS), id + " is in #create:tracks");
            h.assertTrue(trackEntity.isValid(block.defaultBlockState()), id + " is valid for Create's track block entity");
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(id), id + " has its item");
            ResourceLocation recipe = ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "train_parts/" + t.blockName());
            h.assertTrue(h.getLevel().getRecipeManager().byKey(recipe).isPresent(), recipe + " loads");
            checked++;
        }
        h.assertTrue(checked > 0, "at least one pack wood's track was checked");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID)
    public static void everyPackMetalHasItsParts(GameTestHelper h) {
        if (!ModList.get().isLoaded("bellsandwhistles")) {
            h.succeed();
            return;
        }
        for (TrainPartsTable.Metal m : TrainPartsTable.load().metals()) {
            for (String part : new String[] {"pilot", "bogie_steps", "grab_rails"}) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, m.metal() + "_" + part);
                Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
                h.assertTrue(block != null && BuiltInRegistries.ITEM.containsKey(id), id + " is registered with its item");
                h.assertTrue(part.equals("pilot") || block.defaultBlockState().is(BlockTags.CLIMBABLE), id + " is climbable");
            }
        }
        h.succeed();
    }
}
