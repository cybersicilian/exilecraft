package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Cold Room under the Wake Hall the server built at startup (#3221, docs/bosses/22-archon.md § Summon and arena):
 * it stands sealed with its twelve pods, its stone can't be broken, and the hatch frosts and drops away once the
 * Hollow Star has fallen and someone is in the hall to see it. The hatch test shuts the hatch again behind it.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ColdRoomGameTest {
    private ColdRoomGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void coldRoomStandsSealedUnderTheHall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        BlockPos centre = ColdRoom.centre(server);
        helper.assertTrue(centre != null, "the Foundry was built without its Cold Room");
        int hall = ColdRoom.hallFloor(server);
        helper.assertTrue(centre.getY() == hall - ColdRoom.DROP, "the room's floor is not " + ColdRoom.DROP + " under the hall's");
        helper.assertTrue(ColdRoom.pods(centre).size() == 11, "the wall does not hold eleven prototype pods");
        for (BlockPos pod : ColdRoom.pods(centre)) {
            helper.assertTrue(level.getBlockEntity(pod) instanceof CryopodBlockEntity, "no prototype pod at " + pod);
        }
        helper.assertTrue(level.getBlockEntity(ColdRoom.twelfth(centre)) instanceof CryopodBlockEntity,
                "the casing does not hold the twelfth pod");
        // The door is open into the room, and the room is open above its floor.
        helper.assertTrue(level.getBlockState(new BlockPos(0, centre.getY() + 1, ColdRoom.DOOR_Z)).isAir(), "the door is walled up");
        helper.assertTrue(level.getBlockState(centre.offset(6, 3, 6)).isAir(), "the room is not open inside");
        // The hatch is still the hall's floor, and the stair under it is already cut.
        BlockPos hatch = new BlockPos(0, hall, ColdRoom.HATCH_Z - 1);
        helper.assertTrue(!level.getBlockState(hatch).isAir(), "the hatch stands open before the Hollow Star has fallen");
        helper.assertTrue(level.getBlockState(new BlockPos(0, hall - 8, ColdRoom.HATCH_Z - 10)).isAir(), "the stair is not cut");
        // Lanes run from the pods; the wedges between them are not lanes.
        helper.assertTrue(ColdRoom.lane(0, -10) == 0, "twelve o'clock's lane is not under its pod");
        helper.assertTrue(ColdRoom.lane(0, 10) == -1, "the door's place has a lane");
        double[] wedge = ColdRoom.toward(1);
        double wx = 14 * (wedge[0] + ColdRoom.toward(0)[0]) / 2, wz = 14 * (wedge[1] + ColdRoom.toward(0)[1]) / 2;
        helper.assertTrue(ColdRoom.lane(wx, wz) == -1, "the wedge between two lanes counts as a lane");
        // Neither the room's stone nor the stair's can be broken yet.
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(centre.above(2).south(6)), "cold_room_test");
        for (BlockPos stone : new BlockPos[] {centre.offset(5, 0, 5), centre.offset(0, 3, -ColdRoom.R - 2), hatch}) {
            BlockState state = level.getBlockState(stone);
            helper.assertTrue(NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, stone, state, player)).isCanceled(),
                    "the block at " + stone + " could be broken before the Archon fell");
        }
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void hatchOpensOnceTheHollowStarHasFallen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        FoundryData town = FoundryData.get(server);
        int hall = ColdRoom.hallFloor(server);
        helper.assertTrue(town.hasFlag(ColdRoom.BUILT), "the Foundry was built without its Cold Room");
        boolean fallen = town.hasFlag(HollowStarEntity.FLAG);
        BlockPos hatch = new BlockPos(0, hall, ColdRoom.HATCH_Z - 1);
        helper.assertTrue(fallen || !town.hasFlag(ColdRoom.HATCH), "the hatch opened before the Hollow Star fell");
        TestPlayer player = TestPlayers.spawn(helper, new Vec3(0.5, hall + 1.0, 4.5), "hatch_test");
        town.setFlag(HollowStarEntity.FLAG);
        helper.runAfterDelay(ColdRoom.FROST_TICKS + 60, () -> {
            helper.assertTrue(town.hasFlag(ColdRoom.HATCH), "the hatch did not open with a player in the hall");
            helper.assertTrue(level.getBlockState(hatch).isAir(), "the hatch's middle cell is still there");
            helper.assertTrue(!level.getBlockState(new BlockPos(0, hall, ColdRoom.HATCH_Z)).isAir(), "the stair's top step is missing");
            // Leave the world as it was found, for the tests that share it.
            ColdRoom.shut(level, hall);
            if (!fallen) town.clearFlag(HollowStarEntity.FLAG);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
