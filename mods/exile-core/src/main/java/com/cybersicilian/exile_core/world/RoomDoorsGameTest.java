package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.CleanRoom;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A door counts once whatever its height (the room scan counted door blocks, so a two-high door was two doors and a
 * room with one door and a roof hatch failed the clean room's two-door SEALED test). A stone box 3x3x3 inside with an
 * iron door reads one door; a trapdoor hatch in its roof makes two, and the room still passes SEALED.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RoomDoorsGameTest {
    private RoomDoorsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms", timeoutTicks = 60)
    public static void aDoorCountsOnceWhateverItsHeight(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        try {
            for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) {
                boolean shell = p.getX() == o.getX() || p.getX() == o.getX() + 4 || p.getY() == o.getY() || p.getY() == o.getY() + 4
                        || p.getZ() == o.getZ() || p.getZ() == o.getZ() + 4;
                level.setBlock(p, shell ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            BlockPos door = o.offset(2, 1, 0);
            level.setBlock(door, Blocks.IRON_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(door.above(), Blocks.IRON_DOOR.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
            BlockPos inside = o.offset(2, 1, 2);

            RoomSummary room = RoomSummaries.around(level, inside);
            h.assertTrue(room != null && room.climate().enclosed(), "the box is a closed room");
            h.assertTrue(room.doors() == 1, "a two-high door is one door (got " + room.doors() + ")");

            level.setBlock(o.offset(2, 4, 2), Blocks.IRON_TRAPDOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
            RoomSummary hatched = RoomSummaries.around(level, inside);
            h.assertTrue(hatched != null && hatched.doors() == 2, "a roof hatch is a second door (got " + (hatched == null ? "no room" : hatched.doors()) + ")");
            h.assertTrue(CleanRoom.sealed(hatched, CleanRooms.INSTANCE.spec()), "a door and a hatch keep within the clean room's two doors");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) level.removeBlock(p, false);
        }
    }
}
