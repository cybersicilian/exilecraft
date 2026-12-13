package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Someone on the road between two places (Living world tab, idea 5). Out of sight a traveler is only this record:
 * it leaves on a day, walks its road's {@link #route} (the town link's charted road, or a straight line when there is
 * none) at its road's pace, and arrives when the days are spent. When a player
 * is near its interpolated position the world glue puts a walker there and, while it is in sight, the walker's own
 * steps move the record ({@link #syncTo}). No Minecraft types.
 */
public final class Traveler {
    /** Seconds a player must walk alongside before they count as an escort (or a pilgrim's guide). */
    public static final int ESCORT_SECONDS = 60;

    /**
     * {@code ENVOY} (#1918): one who walks from a realm's seat to another's with its gift ({@link #purse}); {@link #from}
     * and {@link #to} name the two houses ({@link #house}), not towns.
     */
    public enum Role { PEDDLER, REFUGEE, PILGRIM, ENVOY }

    /** The id an envoy's record carries for a house of the ledger, in place of a town's. */
    public static UUID house(int id) {
        return new UUID(0x656e766f79L, id);
    }

    /** The ledger house an envoy's {@link #from} or {@link #to} names; -1 for a town's id. */
    public static int house(@javax.annotation.Nullable UUID id) {
        return id != null && id.getMostSignificantBits() == 0x656e766f79L ? (int) id.getLeastSignificantBits() : -1;
    }

    public enum Status { ON_ROAD, ARRIVED, ROBBED }

    public final UUID id;
    public final Role role;
    public final UUID from;
    /** The destination town, or null for a pilgrim (who walks to a landmark). */
    public final UUID to;
    public final String fromName;
    /** The destination town's name, or the landmark's for a pilgrim. */
    public final String toName;
    public final String dimension;
    public final double fromX, fromZ, toX, toZ;
    public final double travelDays;
    /** Day (fractional) the traveler left; moved by {@link #syncTo} so progress stays continuous. */
    public double departDay;
    /** Commodity units carried (peddlers). */
    public final Map<String, Integer> cargo = new LinkedHashMap<>();
    /** People walking (refugees, pilgrims). */
    public int people;
    /** Refugees' townsperson ids, so they keep who they are in the town they reach. */
    public final java.util.List<UUID> folk = new java.util.ArrayList<>();
    /** Their town records (skills, regard, needs), by id; a record saved before 2026-12-02 has none. */
    public final Map<UUID, Townsperson> records = new HashMap<>();
    /** The name of someone who walked out alone (#1720), or null: a group, or any other traveler. */
    @javax.annotation.Nullable public String walker;
    /** Copper the traveler can pay out: a pilgrim's guide fee. */
    public long purse;
    /** A pilgrim's landmark (the Chronicle entry it walks to), or 0. */
    public long landmarkEntry;
    public Status status = Status.ON_ROAD;
    /** The {@link Merchant} walking this leg, or null for a one-off traveler. */
    @javax.annotation.Nullable public UUID merchant;
    /**
     * The economy database's caravan this carter walks for (its {@code econ_caravan} id, {@link CaravanRoads}), or
     * null. A peddler on the road, but the database delivers its cargo; never saved, it is read back from the rows.
     */
    @javax.annotation.Nullable public Long caravan;
    /**
     * The character who took an envoy's gift to carry it in themselves (#1918, {@link RealmEnvoys}), or null. The
     * envoy has gone home: no walker stands for the record, and it ends when the carrier reaches the court or the
     * days run out.
     */
    @javax.annotation.Nullable public UUID carrier;
    /**
     * A player house's own gift on an envoy's back (#3456): its whole worth in copper, coin and goods together. The
     * simulation has not heard of it: it is told when the gift comes in ({@link RealmEnvoys}), and never if it is
     * lost. 0 for a realm's own gift, which the simulation reckoned on when it sent it.
     */
    public long owed;
    /** Whether an envoy's road between the two courts' towns was looked for; not saved. */
    public boolean routeSought;
    /** Seconds each player has walked alongside, for escorts and guides. */
    public final Map<UUID, Integer> company = new HashMap<>();
    /**
     * The road walked, from the start to the destination; null walks the straight line. Not saved: the world glue
     * takes it from the town link again ({@link RoadLinks#route}).
     */
    @javax.annotation.Nullable public com.cybersicilian.exile_commons.town.Route route;

    public Traveler(UUID id, Role role, UUID from, UUID to, String fromName, String toName, String dimension,
                    double fromX, double fromZ, double toX, double toZ, double departDay, double travelDays) {
        this.id = id;
        this.role = role;
        this.from = from;
        this.to = to;
        this.fromName = fromName;
        this.toName = toName;
        this.dimension = dimension;
        this.fromX = fromX;
        this.fromZ = fromZ;
        this.toX = toX;
        this.toZ = toZ;
        this.departDay = departDay;
        this.travelDays = Math.max(0.05, travelDays);
    }

    /**
     * A merchant's half day at a town's square: a leg that starts and ends at the same place, so the walker machinery
     * shows them standing there, and it ends by the clock, not by reaching a point.
     */
    public boolean isStay() {
        return merchant != null && to != null && to.equals(from);
    }

    public double length() {
        return Math.hypot(toX - fromX, toZ - fromZ);
    }

    /** Share of the way walked at {@code now} (fractional day), 0 to 1. */
    public double progress(double now) {
        return progress(departDay, travelDays, now);
    }

    public double x(double now) {
        return at(route, fromX, fromZ, toX, toZ, progress(now))[0];
    }

    public double z(double now) {
        return at(route, fromX, fromZ, toX, toZ, progress(now))[1];
    }

    /** Share of the way walked at {@code now} for a leg not yet built as a traveler: the same as {@link #progress}. */
    public static double progress(double departDay, double travelDays, double now) {
        return clamp((now - departDay) / Math.max(0.05, travelDays));
    }

    /**
     * The point {@code progress} of the way along a road, as {x, z}: the route's, or the straight line's when there
     * is none. {@link #x} and {@link #z} read it, and so can a check made before the traveler is built.
     */
    public static double[] at(@javax.annotation.Nullable com.cybersicilian.exile_commons.town.Route route,
                              double fromX, double fromZ, double toX, double toZ, double progress) {
        if (route != null) return route.at(progress);
        return new double[] {fromX + (toX - fromX) * progress, fromZ + (toZ - fromZ) * progress};
    }

    public boolean due(double now) {
        return status == Status.ON_ROAD && progress(now) >= 1.0;
    }

    /** Share of the way at a point, projected onto the road (or the line between the ends). */
    public double fractionAt(double x, double z) {
        if (route != null) return route.fractionAt(x, z);
        double dx = toX - fromX, dz = toZ - fromZ;
        double len2 = dx * dx + dz * dz;
        if (len2 <= 0) return 1;
        return clamp(((x - fromX) * dx + (z - fromZ) * dz) / len2);
    }

    /**
     * The walker in the world reached {@code fraction}: the record follows it. Never moves backwards, so a walker
     * pushed off the road doesn't undo the trip.
     */
    public void syncTo(double fraction, double now) {
        if (isStay()) return;
        double f = Math.max(progress(now), clamp(fraction));
        departDay = now - f * travelDays;
    }

    public void walkedWith(UUID player, int seconds) {
        company.merge(player, seconds, Integer::sum);
    }

    /** Players who walked alongside long enough to count. */
    public Set<UUID> escorts() {
        return company.entrySet().stream().filter(e -> e.getValue() >= ESCORT_SECONDS)
                .map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    /** Takes someone off their town's ledger and on the road as they are; a hired hand's post is left behind. */
    public void carry(Settlement town, Townsperson p) {
        town.remove(p.id);
        com.cybersicilian.exile_commons.town.TownEvents.left(town, p, "took_the_road");
        p.employment = null;
        p.spawnPending = false;
        folk.add(p.id);
        records.put(p.id, p);
        people = folk.size();
    }

    /**
     * Puts someone carried on a town's ledger, the same person, to be given a body there. With no bed left they are
     * taken in unhoused: nobody who set out is lost for want of one.
     */
    public Townsperson settle(Settlement town, UUID id) {
        Townsperson p = records.getOrDefault(id, new Townsperson(id, null));
        p.housed = town.freeBedrooms > 0;
        p.ownsBedroom = true;
        p.spawnPending = true;
        if (p.housed) town.freeBedrooms--;
        town.people.add(p);
        return p;
    }

    public int cargoUnits() {
        return cargo.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Takes up to {@code units} of a commodity out of the cargo (a sale or a robbery); returns how many. */
    public int take(String commodity, int units) {
        int have = cargo.getOrDefault(commodity, 0);
        int took = Math.max(0, Math.min(have, units));
        if (have - took <= 0) cargo.remove(commodity);
        else cargo.put(commodity, have - took);
        return took;
    }

    static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
