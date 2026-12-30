package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Whose room, in the world (#3249; docs/houses.md § Whose room): a townsperson with no room takes the free bedroom a
 * player offers them ({@link RoomOffers}); one with a far better room turns a plain one down and keeps their bed; and
 * the town's survey gives a bedroom to whoever sleeps in it ({@link TownRooms#refresh}). The rule's numbers are
 * unit-tested in {@code RoomOffersTest}.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RoomOffersGameTest {
    private RoomOffersGameTest() {}

    /** A 5x5 room, 3 high, walled in stone with a door on its south side and a lantern; returns its bed's head. */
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

    /** A town founded at {@code at} with one grown townsperson of it standing there. */
    private record Folk(SettlementData.Town town, Townsperson person, TownspersonEntity body) {}

    private static Folk folk(GameTestHelper helper, BlockPos at, String name) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, at, name);
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        town.settlement.people.add(person);
        TownspersonEntity body = CommonsRegistries.TOWNSPERSON.get().create(level);
        body.setUUID(person.id);
        body.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        body.setNoAi(true);
        level.addFreshEntity(body);
        return new Folk(town, person, body);
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aLostBedCanBeClearedAfterItsTicketDisappears(GameTestHelper helper) {
        var level = helper.getLevel();
        var poi = level.getPoiManager();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 50, 0));
        BlockPos bed = room(level, corner);
        var f = folk(helper, corner.offset(3, 1, 3), "Lost Bed Test");
        helper.runAfterDelay(2, () -> {
            var claim = poi.take(t -> t.is(PoiTypes.HOME), (t, p) -> p.equals(bed), bed, 1);
            helper.assertTrue(claim.isPresent(), "missing test bed");
            f.body().setBed(bed);
            level.removeBlock(bed, false);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(poi.getType(bed).isEmpty(), "old ticket still exists");
                f.body().discard();
                helper.assertTrue(f.person().bed == null && f.body().bed() == null, "lost bed still claimed");
                SettlementData.get(level.getServer()).forget(f.town().settlement.id);
                helper.succeed();
            });
        });
    }

    private static boolean says(Component line, String key) {
        return line.getContents() instanceof TranslatableContents t && t.getKey().equals(key);
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aTownspersonWithNoRoomTakesTheFreeBedroomOffered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 50, 0));
        BlockPos bed = room(level, corner);
        Folk f = folk(helper, helper.absolutePos(new BlockPos(3, 51, 9)), "Room Offer Test");
        f.person().housed = false;
        f.person().ownsBedroom = false;
        f.person().homeValue = 0;
        ServerPlayer giver = MockPlayers.join(helper, "room_giver");
        try {
            standIn(giver, level, corner);
            helper.assertTrue(RoomOffers.option(giver, f.body()).isPresent(), "no offer in a free bedroom of their town");
            Component said = RoomOffers.press(giver, f.body());
            helper.assertTrue(says(said, "exile_commons.talk.offer_room_done") || says(said, "exile_commons.talk.offer_room_moved_out"),
                    "the offer was not taken: " + said.getString());
            helper.assertTrue(bed.equals(f.body().bed()), "their bed is not the offered room's: " + f.body().bed());
            helper.assertTrue(f.person().housed && f.person().ownsBedroom, "they should be housed in a room of their own");
            helper.assertTrue(f.person().bed != null && f.person().bed == bed.asLong(), "the town's record should keep the bed");
            helper.assertTrue(RoomOffers.option(giver, f.body()).isEmpty(), "the room is theirs already: nothing left to offer");
            helper.succeed();
        } finally {
            f.body().discard();
            MockPlayers.leave(giver);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aTownspersonWithAFarBetterRoomTurnsAPlainOneDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos theirs = helper.absolutePos(new BlockPos(0, 60, 0)), offered = helper.absolutePos(new BlockPos(10, 60, 0));
        BlockPos ownBed = room(level, theirs);
        room(level, offered);
        Folk f = folk(helper, helper.absolutePos(new BlockPos(8, 61, 9)), "Room Refusal Test");
        f.body().setBed(ownBed);
        f.person().housed = true;
        f.person().ownsBedroom = true;
        f.person().homeValue = 1_000_000;   // no stone cell is worth nine tenths of this
        ServerPlayer giver = MockPlayers.join(helper, "room_refused");
        try {
            standIn(giver, level, offered);
            helper.assertTrue(RoomOffers.option(giver, f.body()).isPresent(), "a free bedroom should still be offered");
            Component said = RoomOffers.press(giver, f.body());
            helper.assertTrue(says(said, "exile_commons.talk.offer_room_worse"), "a plainly worse room was not turned down: " + said.getString());
            helper.assertTrue(ownBed.equals(f.body().bed()), "they should keep the bed they had");
            helper.assertTrue(f.person().homeValue == 1_000_000, "their home's worth should be untouched");
            helper.succeed();
        } finally {
            f.body().discard();
            MockPlayers.leave(giver);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theSurveyGivesABedroomToItsSleeper(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, 70, 0));
        BlockPos bed = room(level, corner);
        BlockPos hall = helper.absolutePos(new BlockPos(3, 71, 9));
        Folk f = folk(helper, hall, "Room Survey Test");
        try {
            f.body().setBed(bed);
            helper.assertTrue(f.person().bed != null && f.person().bed == bed.asLong(), "setBed should put the bed on the town's record");
            // The survey reads the town's ground only whole.
            int r = SettlementData.TOWN_RADIUS;
            for (int cx = (hall.getX() - r) >> 4; cx <= (hall.getX() + r) >> 4; cx++) {
                for (int cz = (hall.getZ() - r) >> 4; cz <= (hall.getZ() + r) >> 4; cz++) level.getChunk(cx, cz);
            }
            TownRooms.clearCache();
            TownRooms.refresh(level, f.town());
            SettlementData.Town.PlacedRoom own = f.town().placedRooms.stream().filter(p -> p.holds(bed)).findFirst().orElse(null);
            helper.assertTrue(own != null, "the survey found no room round the bed");
            helper.assertTrue(f.person().id.equals(own.owner()), "the bedroom's owner should be its sleeper, not " + own.owner());
            helper.assertTrue(!own.freeBed(), "a slept-in single bedroom is not free");
            helper.assertTrue(TownRooms.othersRoom(f.town(), bed, UUID.randomUUID()), "the room should read as someone else's to anyone but its sleeper");
            helper.assertTrue(!TownRooms.othersRoom(f.town(), bed, f.person().id), "the room should not read as another's to its own sleeper");
            helper.succeed();
        } finally {
            f.body().discard();
        }
    }
}
