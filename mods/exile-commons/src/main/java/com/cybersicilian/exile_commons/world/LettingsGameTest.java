package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.house.OthersBeds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A cavern town's bunk offer (#2794; {@link Lettings}): anyone of the town lets the cut room you stand in, but only a
 * room that is the town's (its bed one the town laid, {@link OthersBeds#townMade}); standing in another player's room
 * gets no rent option at all.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LettingsGameTest {
    private LettingsGameTest() {}

    /** A 5x5 room, 3 high, walled in stone with a door on its south side, over the tests' floor; its bed's head. */
    private static BlockPos room(ServerLevel level, BlockPos corner) {
        for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(6, 4, 6))) {
            boolean inside = p.getX() > corner.getX() && p.getX() < corner.getX() + 6 && p.getZ() > corner.getZ()
                    && p.getZ() < corner.getZ() + 6 && p.getY() > corner.getY() && p.getY() < corner.getY() + 4;
            level.setBlockAndUpdate(p, inside ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState());
        }
        BlockPos door = corner.offset(3, 1, 6), bed = corner.offset(1, 1, 1);
        BlockState leaf = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(door, leaf);
        level.setBlockAndUpdate(door.above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState frame = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(bed, frame.setValue(BedBlock.PART, BedPart.HEAD));
        level.setBlockAndUpdate(bed.south(), frame);
        level.setBlockAndUpdate(corner.offset(5, 1, 1), Blocks.LANTERN.defaultBlockState());
        return bed;
    }

    private static void standIn(ServerPlayer player, ServerLevel level, BlockPos corner) {
        player.teleportTo(level, corner.getX() + 3.5, corner.getY() + 1, corner.getZ() + 3.5, 0, 0);
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aCavernTownLetsItsOwnRoomButNeverAPlayersRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos theirs = helper.absolutePos(new BlockPos(0, 40, 0)), towns = helper.absolutePos(new BlockPos(10, 40, 0));
        BlockPos ownersBed = room(level, theirs), townsBed = room(level, towns);
        OthersBeds.townMade(level, townsBed);   // as a cavern town's growth marks a bay it digs (CavernRooms.townsBeds)

        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, helper.absolutePos(new BlockPos(8, 41, 10)), "Bunk Test");
        town.settlement.features.add(Settlement.CAVERN);
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        town.settlement.people.add(person);
        TownspersonEntity keeper = CommonsRegistries.TOWNSPERSON.get().create(level);
        BlockPos stand = helper.absolutePos(new BlockPos(8, 41, 10));
        keeper.setUUID(person.id);
        keeper.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0F, 0F);
        keeper.setHome(stand);
        level.addFreshEntity(keeper);

        ServerPlayer owner = MockPlayers.join(helper, "owner"), delver = MockPlayers.join(helper, "delver");
        try {
            standIn(owner, level, theirs);
            Houses.claim(owner, level, ownersBed);
            standIn(delver, level, theirs);
            helper.assertTrue(Lettings.option(delver, keeper).isEmpty(), "a cavern town offered to let another player's room");
            standIn(delver, level, towns);
            helper.assertTrue(Lettings.option(delver, keeper).isPresent(), "a cavern town offered no bunk in its own room");
            helper.succeed();
        } finally {
            keeper.discard();
            MockPlayers.leave(delver);
            MockPlayers.leave(owner);
        }
    }
}
