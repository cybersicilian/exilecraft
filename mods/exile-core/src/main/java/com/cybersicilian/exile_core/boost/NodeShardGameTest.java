package com.cybersicilian.exile_core.boost;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Act 3 drive shards from Resource Nodes (#1116, design-calls-sweep-1130 "Drive shards and echo cores" item 6): the
 * fork rolls {@code jd_resource_nodes:harvest_bonus} once per harvest, and {@code exile_core:node_drive_shards} adds a
 * shard 1 in 50 where the ring permits it. Registered only when Resource Nodes and Exile Wilderness are loaded (the
 * full pack); the roll is built with the same block params as {@code ResourceNodeBlock.rollHarvestBonus}.
 */
@PrefixGameTestTemplate(false)
public final class NodeShardGameTest {
    private static final ResourceKey<LootTable> HARVEST_BONUS = ResourceKey.create(
            Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("jd_resource_nodes", "harvest_bonus"));
    private static final ResourceLocation NODE = ResourceLocation.fromNamespaceAndPath("jd_resource_nodes", "node_iron_normal");
    private static final int ROLLS = 2000;

    private NodeShardGameTest() {}

    /**
     * A harvest far out (past the ring border it counts as the outlands; a level without the ring layout permits it
     * too) turns up shards: about 40 in 2000 rolls, never none (0.98^2000 is about 3e-18) and never most of them.
     */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_node_shards")
    public static void aHarvestFarOutCanTurnUpADriveShard(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos far = new BlockPos(29_000_000, 64, 29_000_000);
        int shards = 0;
        for (int i = 0; i < ROLLS; i++) {
            for (ItemStack s : roll(level, far)) if (s.is(MachineBoosts.DRIVE_SHARD.get())) shards += s.getCount();
        }
        if (shards == 0) { h.fail("no drive shard in " + ROLLS + " harvest bonus rolls far out"); return; }
        if (shards > ROLLS / 10) { h.fail(shards + " shards in " + ROLLS + " rolls; the chance is 1 in 50"); return; }
        h.succeed();
    }

    /** One harvest's bonus roll at {@code pos}: a player-less (machine) harvest of an iron node. */
    static List<ItemStack> roll(ServerLevel level, BlockPos pos) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, BuiltInRegistries.BLOCK.get(NODE).defaultBlockState())
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.IRON_PICKAXE))
                .create(LootContextParamSets.BLOCK);
        return level.getServer().reloadableRegistries().getLootTable(HARVEST_BONUS).getRandomItems(params);
    }
}
