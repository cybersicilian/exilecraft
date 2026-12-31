package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.house.BedBuilders;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;

/**
 * Giving a townsperson a room (docs/houses.md § Whose room). Stand in a free bedroom of their town and talk to them: a
 * "This room could be yours" button offers it. They weigh it against the room they have, as the town's survey values
 * rooms ({@link TownRooms#ownValue}: the room itself and what the house shares), and take it unless it is plainly
 * worse; a grown child still in their parents' room takes any. Taking it, the bed is theirs: their old room comes free,
 * the law's map of who owns what is redrawn ({@link Law#roomsChanged}), and whatever is kept there is theirs from now.
 * A bed a player calls home or rents, and a room the town's survey gave someone else, are never on offer.
 */
final class RoomOffers {
    static final String OFFER = "offer_room";
    /** A room worth less than this share of the one they have is turned down. */
    static final double WORSE = HomeScore.WORSE_ROOM;

    /** A free bed in the room the player stands in, and what that room would be worth to them. */
    record Offer(BlockPos bed, double value) {}

    private RoomOffers() {}

    static Optional<Talk.Option> option(ServerPlayer player, TownspersonEntity e) {
        return offer(player, e).map(o -> new Talk.Option(OFFER, Component.translatable("exile_commons.talk.offer_room")));
    }

    static Component press(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Optional<Offer> offer = offer(player, e);
        Townsperson person = e.talkPerson(level).orElse(null);
        SettlementData.Town town = e.talkTown(level).orElse(null);
        if (offer.isEmpty() || person == null || town == null) return Component.translatable("exile_commons.talk.offer_room_gone");
        boolean atHome = person.livesAtHome(town.settlement.day);
        if (turnsDown(atHome, person.housed, e.bed() != null, offer.get().value(), person.homeValue)) {
            Cue.no(player, e, Why.TURNED);
            return Component.translatable("exile_commons.talk.offer_room_worse");
        }
        if (!reserve(level, offer.get().bed())) return Component.translatable("exile_commons.talk.offer_room_gone");
        move(level, town, e, person, offer.get());
        return Component.translatable(atHome ? "exile_commons.talk.offer_room_moved_out" : "exile_commons.talk.offer_room_done");
    }

    /**
     * Whether a townsperson turns an offered room down: a grown child still at home takes any, and so does one with no
     * room of their own; anyone else refuses a room worth less than {@link #WORSE} of the one they have.
     */
    static boolean turnsDown(boolean atHome, boolean housed, boolean hasBed, double offered, double current) {
        return HomeScore.turnsDown(atHome, housed, hasBed, offered, current);
    }

    static boolean reserve(ServerLevel level, BlockPos bed) {
        return level.getPoiManager().take(h -> h.is(PoiTypes.HOME), (h, p) -> p.equals(bed), bed, 1).isPresent();
    }

    /** Only after reserving the new ticket. Release the previous bed through the normal resident path. */
    static void move(ServerLevel level, SettlementData.Town town, TownspersonEntity e, Townsperson person, Offer offer) {
        e.setBed(offer.bed());
        BedBuilders.movedIn(level, offer.bed(), e);
        person.ownsBedroom = true;
        person.housed = true;
        person.homeValue = offer.value();
        Law.roomsChanged(town.settlement.id);
        SettlementData.get(level.getServer()).setDirty();
    }

    private static Optional<Offer> offer(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Townsperson person = e.talkPerson(level).orElse(null);
        SettlementData.Town town = e.talkTown(level).orElse(null);
        if (person == null || town == null || person.isChild(town.settlement.day) || person.post != null) return Optional.empty();
        BlockPos at = player.blockPosition();
        if (!town.contains(level, at)) return Optional.empty();
        Pos here = pos(at);
        HouseScan.House house = HouseScan.scan(new LevelBlockGrid(level), here, RoomScan.DEFAULT_MAX_VOLUME);
        if (!house.valid()) return Optional.empty();
        List<RoomScan.Room> rooms = house.rooms();
        int j = -1;
        for (int i = 0; i < rooms.size(); i++) if (rooms.get(i).interior().contains(here)) j = i;
        return assess(level, town, rooms, j, person, e.bed());
    }

    /** Identical room score and eligibility for a conversation, tour or actual letting. */
    static Optional<Offer> assess(ServerLevel level, SettlementData.Town town, List<RoomScan.Room> rooms, int j,
                                  Townsperson person, BlockPos mine) {
        if (j < 0 || !HomeScore.bedroomProblems(rooms.get(j)).isEmpty()) return Optional.empty();
        RoomScan.Room room = rooms.get(j);
        if (town.settlement.people.stream().anyMatch(p -> p.bed != null && !p.id.equals(person.id)
                && room.interior().contains(pos(BlockPos.of(p.bed))))) return Optional.empty();
        if (mine != null && room.interior().contains(pos(mine))) return Optional.empty();   // theirs already
        BlockPos free = null;
        for (RoomScan.Placed f : room.furniture()) {
            if (f.spec() == null || !"bed".equals(f.spec().category())) continue;
            BlockPos b = new BlockPos(f.pos().x(), f.pos().y(), f.pos().z());
            if (Houses.isHomeBed(level, b) || TownRooms.othersRoom(town, b, person.id)) return Optional.empty();
            if (free == null) free = level.getPoiManager().getInRange(h -> h.is(PoiTypes.HOME), b, 1, PoiManager.Occupancy.HAS_SPACE)
                    .map(PoiRecord::getPos).filter(p -> room.interior().contains(pos(p))).findFirst().orElse(null);
        }
        if (free == null) return Optional.empty();
        List<HomeScore.HouseRoom> scores = new ArrayList<>();
        int mineAt = -1;
        for (int i = 0; i < rooms.size(); i++) {
            RoomScan.Room r = rooms.get(i);
            if (!HomeScore.problems(r).isEmpty()) continue;
            if (i == j) mineAt = scores.size();
            scores.add(new HomeScore.HouseRoom(RoomTypeRules.classify(RoomSummaries.of(level, r)).best().id(),
                    HomeScore.houseRoomScore(r, 0), HomeScore.bedroomProblems(r).isEmpty()));
        }
        return Optional.of(new Offer(free, TownRooms.ownValue(scores, mineAt)));
    }

    private static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }
}
