package com.cybersicilian.exile_commons.keeping;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Relationship;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Chunk loading as a product of the economy. Towns keep their own ground by tier; Outpost Deeds bind a remote
 * spot to a town for a daily fee and a resident keeper. Unpaid or unkept means unloaded. One server-wide cap.
 */
public final class ChunkKeeping {
    public static final long TOWN_FEE_PER_CHUNK = 20 * Coins.GARNET;
    public static final long OUTPOST_FEE_PER_CHUNK = 2 * Coins.TOPAZ;
    /** Share of each fee destroyed, to keep the coin supply bounded; the rest goes to the keeping town. */
    public static final double SINK_SHARE = 0.5;
    /** Days of missed upkeep before the chunks unload (the first missed day only warns). */
    public static final int GRACE_DAYS = 1;
    public static final int DEFAULT_SERVER_CAP = 100;
    /** Standing a player needs with a town to bind a deed to it. */
    public static final Relationship.Level DEED_STANDING = Relationship.Level.FRIENDLY;

    private ChunkKeeping() {
    }

    /** A request to keep some chunks loaded. */
    public static final class Claim {
        public final UUID id;
        public final UUID town;
        /** Who pays: the town itself for its own ground, or the player who placed the deed. */
        public final UUID payer;
        public final boolean outpost;
        public final int chunkX;
        public final int chunkZ;
        public final long placedDay;
        public int radius;
        public int missedDays;
        /** Last accepted upkeep decision, including tickets still waiting for terrain. */
        public boolean keepRequested;
        public boolean keeperPresent;
        public double keeperMood = 50;
        public int keeperRelationship;

        public Claim(UUID id, UUID town, UUID payer, boolean outpost, int chunkX, int chunkZ, int radius, long placedDay) {
            this.id = id;
            this.town = town;
            this.payer = payer;
            this.outpost = outpost;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.radius = radius;
            this.placedDay = placedDay;
        }

        public int chunks() {
            int side = radius * 2 + 1;
            return side * side;
        }

        /** Does this claim's square cover the chunk at (x, z)? */
        public boolean covers(int x, int z) {
            return radius >= 0 && Math.abs(x - chunkX) <= radius && Math.abs(z - chunkZ) <= radius;
        }

        /** The chunks this claim covers, packed as {@link TicketLedger#pack}. */
        public long[] cells() {
            if (radius < 0) {
                return new long[0];
            }
            long[] out = new long[chunks()];
            int i = 0;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    out[i++] = TicketLedger.pack(chunkX + dx, chunkZ + dz);
                }
            }
            return out;
        }

        /** The day's fee at the server's price level, so the sink keeps pace with inflation. */
        public long dailyFee() {
            return com.cybersicilian.exile_commons.economy.PriceLevel.apply(
                    chunks() * (outpost ? OUTPOST_FEE_PER_CHUNK : TOWN_FEE_PER_CHUNK),
                    com.cybersicilian.exile_commons.economy.Market.priceLevel());
        }
    }

    /** Pays for coins; returns false when the payer can't cover the fee. */
    public interface Purse {
        boolean pay(UUID payer, long copper);
    }

    /** What happened to one claim on a day's upkeep. */
    public enum Status { KEPT, WARNED, UNLOADED, KEEPER_LEFT, OVER_CAP }

    public record Outcome(Claim claim, Status status, long paid, long sunk) {
    }

    /** Can this player bind a deed to a town of this tier and standing? */
    public static boolean canBindDeed(Tier tier, double standing, boolean townHasScribe) {
        return tier.outpostKeepRadius >= 0 && townHasScribe && standing >= DEED_STANDING.from;
    }

    /** Does an outpost keeper stay today? A bad mood is survivable if they like you. */
    public static boolean keeperStays(Claim c) {
        if (!c.keeperPresent) {
            return false;
        }
        return c.keeperMood >= Mood.STRIKE_BELOW || c.keeperRelationship >= Relationship.Level.FRIENDLY.from;
    }

    /**
     * Runs one day of upkeep over every claim. Town ground goes first, then outposts oldest first, until the
     * server cap is spent. Returns an outcome per claim; the glue loads KEPT and WARNED claims and drops the rest.
     */
    public static List<Outcome> upkeep(List<Claim> claims, Purse purse, int serverCap) {
        List<Claim> order = new ArrayList<>(claims);
        order.sort(Comparator.comparing((Claim c) -> c.outpost).thenComparingLong(c -> c.placedDay));
        List<Outcome> out = new ArrayList<>();
        int used = 0;
        for (Claim c : order) {
            if (c.outpost && !keeperStays(c)) {
                out.add(new Outcome(c, Status.KEEPER_LEFT, 0, 0));
                continue;
            }
            if (used + c.chunks() > serverCap) {
                out.add(new Outcome(c, Status.OVER_CAP, 0, 0));
                continue;
            }
            long fee = c.dailyFee();
            if (purse.pay(c.payer, fee)) {
                c.missedDays = 0;
                used += c.chunks();
                long sunk = Math.round(fee * SINK_SHARE);
                out.add(new Outcome(c, Status.KEPT, fee, sunk));
            } else {
                c.missedDays++;
                if (c.missedDays <= GRACE_DAYS) {
                    used += c.chunks();
                    out.add(new Outcome(c, Status.WARNED, 0, 0));
                } else {
                    out.add(new Outcome(c, Status.UNLOADED, 0, 0));
                }
            }
        }
        return out;
    }
}
