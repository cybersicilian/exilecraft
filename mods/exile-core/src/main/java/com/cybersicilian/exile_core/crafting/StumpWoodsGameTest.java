package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A crafting stump per wood (#165, #1024): every {@code <wood>_crafting_stump}, vanilla's, redwood's and the pack woods'
 * generated ones, is a stump with an item, in the stump and axe tags, and drops by its loot table; a crafting mat turns
 * each of its wood's logs into it, and each log present (a vanilla log, or a pack wood's when its mod is loaded) maps
 * back to its own wood only.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StumpWoodsGameTest {
    private static final BlockPos AT = new BlockPos(1, 1, 1);
    private static final TagKey<Block> STUMPS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crafting_stumps"));
    private static final TagKey<Item> STUMP_ITEMS = TagKey.create(Registries.ITEM, STUMPS.location());
    /** One log of each vanilla wood, which the mat must take. */
    private static final Map<String, Block> VANILLA_LOGS = Map.ofEntries(Map.entry("oak", Blocks.STRIPPED_OAK_LOG),
            Map.entry("spruce", Blocks.SPRUCE_WOOD), Map.entry("birch", Blocks.BIRCH_LOG), Map.entry("jungle", Blocks.JUNGLE_LOG),
            Map.entry("acacia", Blocks.ACACIA_LOG), Map.entry("dark_oak", Blocks.DARK_OAK_LOG), Map.entry("mangrove", Blocks.MANGROVE_LOG),
            Map.entry("cherry", Blocks.CHERRY_LOG), Map.entry("crimson", Blocks.CRIMSON_STEM), Map.entry("warped", Blocks.STRIPPED_WARPED_HYPHAE),
            Map.entry("bamboo", Blocks.BAMBOO_BLOCK));

    private StumpWoodsGameTest() {}

    @GameTest(template = "empty")
    public static void everyWoodHasItsStump(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        var server = helper.getLevel().getServer();
        int packLogs = 0;
        if (CraftingRegistry.STUMPS.size() != CraftingRegistry.WOODS.size() + PackWoodStumps.IDS.size()) {
            faults.add("stumps registered: " + CraftingRegistry.STUMPS.size());
        }
        for (var e : CraftingRegistry.STUMPS.entrySet()) {
            String wood = e.getKey();
            Block stump = e.getValue().get();
            String id = wood + "_crafting_stump";
            if (!CraftingRegistry.STUMP_ITEMS.get(wood).get().equals(stump.asItem())) faults.add(id + " has no item");
            if (!stump.defaultBlockState().is(STUMPS) || !stump.asItem().builtInRegistryHolder().is(STUMP_ITEMS)) faults.add(id + " not in #crafting_stumps");
            if (!stump.defaultBlockState().is(BlockTags.MINEABLE_WITH_AXE)) faults.add(id + " not axe-mineable");
            if (server.reloadableRegistries().getLootTable(stump.getLootTable()) == LootTable.EMPTY) faults.add(id + " has no loot table");
            for (var log : BuiltInRegistries.BLOCK.getTagOrEmpty(CraftingMatItem.logs(wood))) {
                if (PackWoodStumps.IDS.contains(wood)) packLogs++;
                var named = CraftingMatItem.woodOf(log.value().defaultBlockState());
                if (!named.equals(Optional.of(wood))) faults.add(log.getRegisteredName() + " lays " + named.orElse("nothing") + ", not " + wood);
            }
        }
        VANILLA_LOGS.forEach((wood, log) -> {
            helper.setBlock(AT, log);
            CraftingMatItem.woodOf(log.defaultBlockState()).ifPresentOrElse(
                    w -> CraftingMatItem.lay(helper.getLevel(), helper.absolutePos(AT), w, Direction.EAST, null),
                    () -> faults.add(BuiltInRegistries.BLOCK.getKey(log) + " takes no mat"));
            var placed = helper.getBlockState(AT);
            if (!placed.is(CraftingRegistry.STUMPS.get(wood).get()) || placed.getValue(CraftingStumpBlock.FACING) != Direction.EAST) {
                faults.add(BuiltInRegistries.BLOCK.getKey(log) + " became " + placed);
            }
        });
        helper.setBlock(AT, Blocks.AIR);
        if (CraftingMatItem.woodOf(Blocks.OAK_PLANKS.defaultBlockState()).isPresent()) faults.add("planks take a mat");
        ExileCore.LOGGER.info("Stumps: {} registered, {} pack wood logs present here", CraftingRegistry.STUMPS.size(), packLogs);
        if (faults.isEmpty()) helper.succeed();
        else helper.fail(faults.size() + " stump faults: " + String.join("; ", faults.stream().limit(8).toList()));
    }
}
