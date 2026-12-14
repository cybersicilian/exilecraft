package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.BedRights;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileAttachments;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #3489: a new chunk's beds are found among its block entities, with no walk through its sections. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OthersBedsGameTest {
    private OthersBedsGameTest() {}

    @GameTest(template = "empty", batch = "others_beds")
    public static void aChunksBedsAreFoundAmongItsBlockEntities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(1, 2, 1)), head = foot.east();
        BlockPos chest = helper.absolutePos(new BlockPos(1, 2, 2));
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
        // 2 | 16: told to clients, no shape updates, so the foot stands while the head is yet to come.
        level.setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT), 18);
        level.setBlock(head, bed.setValue(BedBlock.PART, BedPart.HEAD), 18);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 18);
        LevelChunk chunk = level.getChunkAt(head);
        Long2LongOpenHashMap beds = chunk.getData(ExileAttachments.OTHERS_BEDS);
        // Other tests may stand in this chunk: what it remembered is put back before the tick ends.
        Long2LongOpenHashMap before = new Long2LongOpenHashMap(beds);
        try {
            beds.clear();
            int found = OthersBeds.remember(chunk);
            helper.assertTrue(found >= 1, "no bed found in the chunk");
            helper.assertTrue(found == beds.size(), found + " beds found but " + beds.size() + " remembered");
            helper.assertTrue(beds.get(head.asLong()) == BedRights.ALWAYS, "the bed's head isn't remembered as one the world was made with");
            helper.assertFalse(beds.containsKey(foot.asLong()), "the bed's foot is remembered as a bed of its own");
            helper.assertFalse(beds.containsKey(chest.asLong()), "a chest is remembered as a bed");
            level.setBlock(head, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(foot, Blocks.AIR.defaultBlockState(), 18);
            beds.clear();
            OthersBeds.remember(chunk);
            helper.assertFalse(beds.containsKey(head.asLong()), "a bed that is gone is still remembered");
        } finally {
            beds.clear();
            beds.putAll(before);
        }
        helper.succeed();
    }
}
