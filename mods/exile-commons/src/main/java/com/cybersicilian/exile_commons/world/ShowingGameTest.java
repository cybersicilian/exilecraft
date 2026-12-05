package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.Houses;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A showing (docs/houses.md, The Realtor): they come to the player's side, assess the room and are done. */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShowingGameTest {
    private ShowingGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theRealtorComesInAndAssessesTheRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 40, 0));   // over the tests' floor: a 7x7 plank room, 3 high
        for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(6, 4, 6))) {
            boolean inside = p.getX() > corner.getX() && p.getX() < corner.getX() + 6 && p.getZ() > corner.getZ()
                    && p.getZ() < corner.getZ() + 6 && p.getY() > corner.getY() && p.getY() < corner.getY() + 4;
            level.setBlockAndUpdate(p, inside ? Blocks.AIR.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
        }
        BlockPos door = corner.offset(3, 1, 6), bed = corner.offset(1, 1, 1);
        var leaf = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(door, leaf);
        level.setBlockAndUpdate(door.above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        var frame = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(bed, frame.setValue(BedBlock.PART, BedPart.HEAD));
        level.setBlockAndUpdate(bed.south(), frame);
        level.setBlockAndUpdate(corner.offset(5, 1, 1), Blocks.LANTERN.defaultBlockState());
        level.setBlockAndUpdate(corner.offset(5, 1, 3), Blocks.POTTED_FERN.defaultBlockState());

        ServerPlayer player = MockPlayers.join(helper, "showing");
        player.teleportTo(level, corner.getX() + 2.5, corner.getY() + 1, corner.getZ() + 4.5, 0, 0);
        Houses.claim(player, level, bed);
        helper.assertTrue(Houses.unseen(player) == 1, "a new home has one room to see, not " + Houses.unseen(player));
        double before = HouseData.get(level.getServer()).of(Characters.id(player)).score;

        TownspersonEntity realtor = CommonsRegistries.TOWNSPERSON.get().spawn(level, corner.offset(4, 1, 2), MobSpawnType.COMMAND);
        realtor.setHome(corner.offset(4, 1, 2));
        realtor.showing().begin(player, 1, 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(Houses.unseen(player) == 0, "the room has not been assessed");
            helper.assertTrue(!realtor.showing().on(), "the showing is not over");
            HouseData.House home = HouseData.get(level.getServer()).of(Characters.id(player));
            helper.assertTrue(home.rooms.get(0).reading().assessed(), "the room has no grade");
            helper.assertTrue(home.score >= before, "an assessment took from the home");
            realtor.discard();
            MockPlayers.leave(player);
        });
    }
}
