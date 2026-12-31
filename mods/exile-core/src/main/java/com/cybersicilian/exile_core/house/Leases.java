package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.BedRights;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Rooms rented in someone else's building (docs/houses.md, "Renting a room"): while the lease runs, the rented room and
 * the building's shared rooms may be the tenant's home. Who lets rooms and for how much is the caller's (Commons' inns).
 */
public final class Leases {
    private Leases() {}

    /** The bed the player rents now, if any, and the days left on it, today included. */
    public record Held(String dimension, BlockPos bed, long daysLeft) {}

    public static Optional<Held> held(ServerPlayer player) {
        HouseData.Lease l = HouseData.get(player.server).lease(Characters.id(player));
        long today = OthersBeds.today(player.serverLevel());
        return l == null || !l.runs(today) ? Optional.empty() : Optional.of(new Held(l.dimension(), l.bed(), l.until() - today + 1));
    }

    /** Rents the bed's room to the player for {@code days}, on top of what they have left there; traces it for them. Days left. */
    public static long rent(ServerPlayer player, ServerLevel level, BlockPos bed, int days) {
        HouseData data = HouseData.get(player.server);
        UUID tenant = Characters.id(player);
        HouseData.Lease old = data.lease(tenant);
        String dim = level.dimension().location().toString();
        long today = OthersBeds.today(level);
        boolean same = old != null && old.dimension().equals(dim) && old.bed().equals(bed);
        // Day zero is a real day. A new room has no paid days left to carry forward.
        long left = same ? old.until() : today - 1;
        long until = BedRights.leaseUntil(left, today, days);
        if (old != null && !same) unspawn(player, old);   // the room they gave up is no longer their spawn (#2765)
        // Other tenants' lapsed leases stay until each is next online ({@link #lapse}), so their spawn can be cleared too;
        // the map holds one lease a character at most.
        data.lease(tenant, new HouseData.Lease(dim, bed.immutable(), until));
        RoomScan.Room room = RoomScan.scan(new LevelBlockGrid(level), OthersBeds.pos(bed), RoomScan.DEFAULT_MAX_VOLUME);
        if (room.enclosed()) Houses.trace(player, level, List.of(room));
        return until - today + 1;
    }

    /**
     * Ends a lapsed lease (#2765): a bed slept in while rented set the player's spawn there, and when the lease runs out
     * the bed is let to others again, so it is no longer their spawn (they wake at the world's spawn until they sleep in
     * a bed of their own or rent again). Drops the lapsed lease from the record. Run at login and every few seconds for
     * those online ({@link Houses}). True when it cleared their spawn.
     */
    public static boolean lapse(ServerPlayer player) {
        HouseData data = HouseData.get(player.server);
        UUID tenant = Characters.id(player);
        HouseData.Lease l = data.lease(tenant);
        if (l == null || l.runs(OthersBeds.today(player.serverLevel()))) return false;
        data.leases().remove(tenant);
        data.setDirty();
        HouseData.House home = data.of(tenant);
        boolean ownBed = home != null && !home.lodging && l.dimension().equals(home.dimension) && home.bed != null
                && home.bed.distManhattan(l.bed()) <= 1;   // the building became theirs since: their bed, their spawn
        if (ownBed || !unspawn(player, l)) return false;
        com.cybersicilian.exile_core.cue.Words.letter(player, "Your lease", "The landlord",
                net.minecraft.network.chat.Component.translatable("exile_core.house.lease_lapsed"));
        return true;
    }

    /** Every online player's {@link #lapse}. */
    static void lapseAll(net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) lapse(p);
    }

    /** Clears the player's spawn if it is the lease's bed (either half). */
    private static boolean unspawn(ServerPlayer player, HouseData.Lease l) {
        BlockPos spawn = player.getRespawnPosition();
        if (spawn == null || !l.dimension().equals(player.getRespawnDimension().location().toString())
                || spawn.distManhattan(l.bed()) > 1) return false;
        player.setRespawnPosition(net.minecraft.world.level.Level.OVERWORLD, null, 0, false, false);
        return true;
    }

    /** Whether the bed's room may be let: in someone else's building, no townsperson sleeps in it and no one rents it. */
    public static boolean free(ServerLevel level, BlockPos bed, HouseScan.House house, RoomScan.Room room) {
        return !OthersBeds.slept(level, bed, house, room.interior())
                && HouseData.get(level.getServer()).leases().values().stream().noneMatch(l -> covers(l, level, bed, room.interior()));
    }

    /** Whether the building isn't a player's: the only kind a room is worth renting in. */
    public static boolean someoneElses(ServerPlayer player, ServerLevel level, BlockPos at, HouseScan.House house) {
        return OthersBeds.theirs(level, at, house, player);
    }

    /**
     * Whether the building is the town's or the world's to let (#2789): a bed the world was made with or a town laid
     * stands in it, or it is a lived-in structure. A player's building, anyone's, is not.
     */
    public static boolean townsOwn(ServerLevel level, BlockPos at, HouseScan.House house) {
        return OthersBeds.theirs(level, at, house, null);
    }

    /** Whether a lease of this character's runs on the bed's room, the house's first. */
    static boolean lodges(ServerLevel level, UUID tenant, BlockPos bed, HouseScan.House house) {
        HouseData.Lease l = HouseData.get(level.getServer()).lease(tenant);
        return l != null && covers(l, level, bed, BedRights.firstRoom(house));
    }

    /** Whether anyone rents this very bed. */
    static boolean rented(ServerLevel level, BlockPos bed) {
        return HouseData.get(level.getServer()).leases().values().stream().anyMatch(l -> covers(l, level, bed, Set.<Pos>of()));
    }

    private static boolean covers(HouseData.Lease l, ServerLevel level, BlockPos bed, Set<Pos> room) {
        return l.runs(OthersBeds.today(level)) && l.dimension().equals(level.dimension().location().toString())
                && BedRights.inRoom(room, OthersBeds.pos(bed), OthersBeds.pos(l.bed()));
    }
}
