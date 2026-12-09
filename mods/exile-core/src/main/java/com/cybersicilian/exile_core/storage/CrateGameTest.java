package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A crate per wood (#165, #1025): every {@code <wood>_crate}, vanilla's and the pack woods' generated ones, places as a
 * storage box that holds items, is in the storage tags, drops by its loot table, and has its recipe exactly when its
 * planks exist (the pack woods' recipes sit behind neoforge:item_exists, Exile Wilderness's behind mod_loaded).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CrateGameTest {
    private static final BlockPos AT = new BlockPos(1, 1, 1);
    private static final List<TagKey<Block>> TAGS = List.of(BlockTags.MINEABLE_WITH_AXE, tag(ExileCore.MODID, "items_only"),
            tag(ExileCore.MODID, "workshop/storage"), tag("exile", "carry/light"));

    private static final String WILDERNESS = "exile_wilderness";   // where the non-vanilla StorageRegistry.WOODS grow

    private CrateGameTest() {}

    private static TagKey<Block> tag(String ns, String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    @GameTest(template = "empty")
    public static void everyCrateStoresDropsAndCrafts(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        var server = helper.getLevel().getServer();
        int crafted = 0;
        for (var e : StorageRegistry.CRATES.entrySet()) {
            Block crate = e.getValue().get();
            String id = e.getKey() + "_crate";
            helper.setBlock(AT, crate);
            IItemHandler box = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(AT), null);
            if (box == null || box.insertItem(0, new ItemStack(Items.STICK, 4), false).getCount() != 0) faults.add(id + " holds nothing");
            for (TagKey<Block> t : TAGS) if (!crate.defaultBlockState().is(t)) faults.add(id + " not in #" + t.location());
            if (server.reloadableRegistries().getLootTable(crate.getLootTable()) == LootTable.EMPTY) faults.add(id + " has no loot table");
            var recipe = server.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, id));
            if (recipe.isPresent()) crafted++;
            if (recipe.isPresent() && !recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(crate.asItem())) {
                faults.add(id + "'s recipe makes something else");
            }
        }
        helper.setBlock(AT, Blocks.AIR);
        int pack = PackWoodCrates.IDS.size();
        if (StorageRegistry.CRATES.size() != StorageRegistry.WOODS.size() + pack) faults.add("crates registered: " + StorageRegistry.CRATES.size());
        for (String wood : StorageRegistry.WOODS) {   // vanilla's woods always; Exile Wilderness's only with it (#1764)
            boolean planks = BuiltInRegistries.ITEM.containsKey(ResourceLocation.withDefaultNamespace(wood + "_planks"))
                    || BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath(WILDERNESS, wood + "_planks"));
            boolean recipe = server.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, wood + "_crate")).isPresent();
            if (planks != recipe) faults.add(wood + "_crate " + (planks ? "has no recipe" : "has a recipe without its planks"));
        }
        for (String id : PackWoodCrates.IDS) {
            if (!StorageRegistry.CRATE_ITEMS.get(id).get().equals(StorageRegistry.CRATES.get(id).get().asItem())) faults.add(id + "_crate has no item");
        }
        ExileCore.LOGGER.info("Crates: {} registered, {} with a recipe (pack woods present here)", StorageRegistry.CRATES.size(), crafted);
        if (faults.isEmpty()) {
            helper.succeed();
            return;
        }
        ExileCore.LOGGER.error("Crate faults: {}", faults);   // the failure shows the first eight
        helper.fail(faults.size() + " crate faults: " + String.join("; ", faults.stream().limit(8).toList()));
    }
}
