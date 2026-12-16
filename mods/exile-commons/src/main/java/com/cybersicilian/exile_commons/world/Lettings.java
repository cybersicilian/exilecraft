package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.RingPrices;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.house.Leases;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Rooms to let at an inn (Ian, 2 Dec 2026; docs/houses.md, "Renting a room"). An inn is a building of the world's with a
 * tavern and beds besides the tavern's; anyone of the town you talk to inside it lets you the free room nearest you for
 * a week, or one more week of the room you have there. The coins go to the town's treasury.
 *
 * <p>A cavern town's bunkhouse (docs/cavern-towns.md § Delve, #2663): there, any building of the town's with a free bed
 * lets it without a tavern, as a bunk for {@link #BUNK_DAYS} days at {@link #BUNK_FEE}, so a delver can rent a bed below
 * and sleep in it to set their spawn there (the lease makes it their home, as an inn room does). A cavern town's cut
 * rooms (Exile Command's kit, #2784) stand apart off the cave: there the room you stand in is let by whoever you ask.
 */
final class Lettings {
    static final String RENT = "rent";
    static final int DAYS = 7;
    /** Copper a week for each point the inn's best tavern scores, and the least a week costs, before the usual price factors. */
    static final double PER_POINT = 3;
    static final int LEAST = 30;
    /** A cavern town's bunk: days it is held for, and copper for them before the usual price factors (#2663). */
    static final int BUNK_DAYS = 3;
    static final int BUNK_FEE = 12;

    private record Offer(BlockPos bed, long fee, boolean renewal, boolean bunk) {
        int days() {
            return bunk ? BUNK_DAYS : DAYS;
        }
    }

    private Lettings() {}

    static Optional<Talk.Option> option(ServerPlayer player, TownspersonEntity e) {
        return offer(player, e).map(o -> new Talk.Option(RENT, Component.translatable(
                "exile_commons.talk." + (o.bunk ? "bunk" : "rent") + (o.renewal ? "_more" : ""), o.days()), Purse.asCoins(o.fee)));
    }

    static Component rent(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Optional<Offer> offer = offer(player, e);
        Optional<SettlementData.Town> town = e.talkTown(level);
        if (offer.isEmpty() || town.isEmpty()) return Component.translatable("exile_commons.talk.rent_full");
        if (!Purse.pay(player, offer.get().fee)) {
            Cue.no(player, e, Why.EMPTY);
            return Component.translatable("exile_commons.talk.rent_short");
        }
        town.get().settlement.market.addTreasury(offer.get().fee);
        SettlementData.get(level.getServer()).setDirty();
        long left = Leases.rent(player, level, offer.get().bed, offer.get().days());
        return Component.translatable("exile_commons.talk.rent_done", left);
    }

    private static Optional<Offer> offer(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Townsperson person = e.talkPerson(level).orElse(null);
        if (person == null) return Optional.empty();
        boolean cavern = e.talkTown(level).filter(t -> t.settlement.features.contains(
                com.cybersicilian.exile_commons.town.Settlement.CAVERN)).isPresent();
        BlockPos at = e.blockPosition();
        HouseScan.House house = scan(level, at);
        // A cavern town's cut rooms are cells off the cave, each its own house (#2784): ask anyone of the town from
        // inside the room you want, and that room is the one let. A room with a bed that isn't the town's (a player's,
        // anyone's) is let by no one (#2789).
        if (cavern) {
            HouseScan.House here = scan(level, player.blockPosition());
            if (here.rooms().stream().anyMatch(r -> bed(r).isPresent())) {
                if (!Leases.townsOwn(level, player.blockPosition(), here)) return Optional.empty();
                house = here;
                at = player.blockPosition();
            }
        }
        if (house.rooms().stream().noneMatch(r -> bed(r).isPresent())) return Optional.empty();
        if (!Leases.someoneElses(player, level, at, house)) return Optional.empty();
        double tavern = -1;
        Optional<BlockPos> mine = Optional.empty(), free = Optional.empty();
        double nearest = Double.MAX_VALUE;
        String dim = level.dimension().location().toString();
        Optional<BlockPos> held = Leases.held(player).filter(l -> l.dimension().equals(dim)).map(Leases.Held::bed);
        for (RoomScan.Room room : house.rooms()) {
            if (RoomTypeRules.classify(RoomSummaries.of(level, room)).best() == RoomType.TAVERN) {
                tavern = Math.max(tavern, HomeScore.houseRoomScore(room, 0));
                continue;
            }
            BlockPos bed = bed(room).orElse(null);
            if (bed == null) continue;
            if (held.filter(h -> room.interior().contains(new Pos(h.getX(), h.getY(), h.getZ()))).isPresent()) mine = held;
            double d = bed.distSqr(player.blockPosition());
            if (d < nearest && Leases.free(level, bed, house, room)) {
                nearest = d;
                free = Optional.of(bed);
            }
        }
        boolean bunk = tavern < 0 && cavern;
        if (tavern < 0 && !bunk) return Optional.empty();
        long base = Math.round((bunk ? BUNK_FEE : Math.max(LEAST, PER_POINT * tavern))
                * (1 - ExileSkills.bonus(player, "freeloading.inn_tavern_prices")));
        long fee = ShopLots.warePrice(base, RingPrices.levelAt(level, player.blockPosition()), Mood.priceFactor(person.needs.mood()));
        boolean renewal = mine.isPresent();
        return (renewal ? mine : free).map(b -> new Offer(b, fee, renewal, bunk));
    }

    private static HouseScan.House scan(ServerLevel level, BlockPos at) {
        return HouseScan.scan(new LevelBlockGrid(level), new Pos(at.getX(), at.getY(), at.getZ()), RoomScan.DEFAULT_MAX_VOLUME);
    }

    private static Optional<BlockPos> bed(RoomScan.Room room) {
        return room.furniture().stream().filter(f -> f.spec().category().equals("bed")).map(RoomScan.Placed::pos)
                .min(Comparator.comparingInt(Pos::x).thenComparingInt(Pos::y).thenComparingInt(Pos::z))
                .map(p -> new BlockPos(p.x(), p.y(), p.z()));
    }
}
