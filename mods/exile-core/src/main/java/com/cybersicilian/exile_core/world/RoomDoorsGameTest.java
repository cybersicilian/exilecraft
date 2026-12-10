package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.CleanRoom;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestRooms;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
            TestRooms.stoneBox(level, o);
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
            TestRooms.clear(level, o);
        }
    }
}
