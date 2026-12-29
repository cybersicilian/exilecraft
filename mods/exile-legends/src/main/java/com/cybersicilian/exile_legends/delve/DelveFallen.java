package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.FolkHooks;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.roads.RoadPlanner;
import com.cybersicilian.exile_legends.roads.RoadsData;
import com.cybersicilian.exile_legends.roads.RoadsManager;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The record of a town that fell in play (#2328; Ian, 2026-12-13: Legends rewrites the town record when a town falls
 * into a delve). {@link DelveRuins} breaks the town's blocks; this rewrites what Exile Commons keeps of it, once, at
 * the same moment the ruin starts (the first look with no player on the town's ground), so the ledger agrees with what
 * the history says happened there:
 *
 * <ul>
 *   <li><b>Its people.</b> By the delve's scar a share of them die there, named in the Chronicle and grieved as any
 *   death is, their coffins left on the town's ground. The rest take the road as refugees to the nearest towns with a
 *   bedroom free, while the roads have room; those nobody has room for are scattered, and go off the ledger. A hand a
 *   player has hired and anyone away when it fell (on a Calling) are spared and stay on the roll.</li>
 *   <li><b>Its stores and coin.</b> A sacked town loses both, a burnt, star-struck or drowned one its stores; a place
 *   only left, cleared or emptied by plague keeps what lay in it. Players' accounts with the town are theirs and are
 *   never touched.</li>
 *   <li><b>Its standing.</b> Safety falls to nothing, and the town takes nobody in for {@link #SHUT_DAYS} days
 *   ({@link Settlement#SHUT}): no newcomer, migrant or lodger finds a bedroom there. After that it may be settled
 *   again over the ruin.</li>
 *   <li><b>The fall itself</b> is kept on the town ({@code lastDay}: {@link #FELL}, and {@link #GROUND}, the radius
 *   its ground had, so the ruin is laid over the town as it stood and not the hamlet its roll shrinks to) and told in
 *   the Chronicle at its hall.</li>
 * </ul>
 *
 * Who dies is a hash of the site and the person, so the same fall takes the same people however it is reached.
 */
final class DelveFallen {
    /** {@code Town.lastDay} keys: the settlement day the town fell, and the radius of its ground that day. */
    static final String FELL = "fell", GROUND = "fell_ground";
    /** Days a fallen town takes nobody in. */
    static final int SHUT_DAYS = 30;

    /**
     * What a fall costs a town: the share of its people who die and how the Chronicle says they died, how it says the
     * town fell, and whether its stores and its coin are lost.
     */
    record Toll(double dead, String how, String fell, boolean stores, boolean coin) {
        static final Toll LEFT = new Toll(0, "", "was left empty", false, false);
    }

    private DelveFallen() {}

    static void init() {
        Settlement.SHUT = DelveFallen::shut;
    }

    /** The toll of the worst scar the delve bears; a place with no scar was only left. */
    static Toll toll(Delve d) {
        Toll worst = Toll.LEFT;
        for (Content c : d.contents()) {
            if (!(c instanceof Content.Scar s)) continue;
            Toll t = switch (s.wound()) {
                case RAVAGED -> new Toll(0.5, "when the town was sacked", "was sacked", true, true);
                case BURNT -> new Toll(0.4, "when the town burned", "was burnt", true, false);
                case STARFALL -> new Toll(0.6, "under the fallen star", "was struck by a falling star", true, false);
                case PLAGUE -> new Toll(0.6, "of the plague", "was emptied by plague", false, false);
                case FLOOD -> new Toll(0.3, "in the flood", "was drowned by flood", true, false);
                case CLEARED -> new Toll(0, "", "was cleared", false, false);
                case ABANDONED -> Toll.LEFT;
            };
            if (t.dead() > worst.dead() || worst == Toll.LEFT) {
                worst = new Toll(t.dead(), t.how(), t.fell(), t.stores() || worst.stores(), t.coin() || worst.coin());
            } else {
                worst = new Toll(worst.dead(), worst.how(), worst.fell(), t.stores() || worst.stores(), t.coin() || worst.coin());
            }
        }
        return worst;
    }

    /** True once the town's record has been rewritten for its fall. */
    static boolean fallen(SettlementData.Town town) {
        return town.lastDay.containsKey(FELL);
    }

    /** Commons' hook: a fallen town takes nobody in for {@link #SHUT_DAYS} days of its own calendar. */
    static boolean shut(Settlement s) {
        return Towns.server().flatMap(server -> Towns.town(server, s)).map(DelveFallen::shut).orElse(false);
    }

    static boolean shut(SettlementData.Town town) {
        Long fell = town.lastDay.get(FELL);
        return fell != null && town.settlement.day - fell < SHUT_DAYS;
    }

    /** The radius of the ground the ruin is laid over: the town's as it stood when it fell, or as it stands. */
    static int ground(SettlementData.Town town) {
        Long fell = town.lastDay.get(GROUND);
        return Math.max(town.radius(), fell == null ? 0 : fell.intValue());
    }

    /**
     * Rewrites the town's record for its fall; false, and nothing changes, when that was done before. On the server's
     * thread, with no player on the town's ground ({@link DelveRuins#look}).
     */
    static boolean record(MinecraftServer server, SettlementData.Town town, DelvePlanned planned) {
        if (fallen(town)) return false;
        Settlement s = town.settlement;
        ServerLevel level = Towns.level(server, town);
        Toll toll = toll(planned.delve());
        int site = planned.site(), ground = town.radius();
        FolkData folk = FolkData.get(server);
        Map<UUID, Integer> rooms = rooms(server, town);
        long walking = RoadsData.get(server).travelers.stream().filter(t -> t.merchant == null && t.caravan == null).count();
        int road = (int) Math.max(0, RoadPlanner.MAX_ON_ROAD - walking);
        int dead = 0, fled = 0, scattered = 0;
        for (Townsperson p : List.copyOf(s.people)) {
            if (p.employed() || Absences.away(s, p)) continue;   // a player's hired hand, or away: spared, still on the roll
            String name = folk.name(p.id);
            if (roll(site, p.id) < toll.dead()) {
                FolkHooks.die(server, new Towns.Found(town, p), toll.how(), spot(level, town, ground, site, p.id));
                dead++;
            } else {
                Optional<UUID> to = road > 0 ? refuge(server, town, rooms) : Optional.empty();
                if (to.isPresent() && RoadsManager.walkOut(server, town, p, to.get(), name)) {
                    rooms.merge(to.get(), -1, Integer::sum);
                    road--;
                    fled++;
                } else {
                    s.remove(p.id);
                    TownEvents.left(s, p, "fell");
                    folk.folk.remove(p.id);
                    folk.setDirty();
                    scattered++;
                }
            }
            Entity body = level.getEntity(p.id);
            if (body != null && !(body instanceof Player)) body.discard();   // nobody is near, but a body may be loaded
        }
        plunder(s, toll);
        if (planned.delve().contents().stream().anyMatch(c -> c instanceof Content.Scar scar && scar.wound().name().equals("PLAGUE")))
            SettlementData.get(server).incident(town, com.cybersicilian.exile_commons.finance.Perils.Cause.PLAGUE,
                    server.overworld().getDayTime()/24000L,0);
        s.safety = 0;
        s.freeBedrooms = 0;
        s.freeBeds = 0;
        // The day itself, also for a town that falls on its day 0: clamped to 1, such a town stayed shut a day past
        // SHUT_DAYS (aFallenTownsRecordIsRewritten, 2026-12-14). fallen() asks for the key, not for a day above 0.
        town.lastDay.put(FELL, s.day);
        town.lastDay.put(GROUND, (long) ground);
        SettlementData.get(server).setDirty();

        int gone = fled + scattered;
        String kind = dead > 0 ? "town_fell" : gone > 0 ? "town_emptied" : "town_fell_empty";
        Towns.chronicle(server, town, kind, Map.of("town", s.name, "how", toll.fell(), "dead", Integer.toString(dead),
                "fled", Integer.toString(gone)), List.of(), true);
        ExileLegends.LOG.info("The record of {} is rewritten for its fall (site {}): {} dead, {} on the road, {} scattered, {} spared",
                s.name, site, dead, fled, scattered, s.population());
        return true;
    }

    /** What the fall takes from the town's own stores and coin. */
    static void plunder(Settlement s, Toll toll) {
        if (toll.stores()) {
            for (String good : List.copyOf(s.market.stockView().keySet())) s.market.setStock(good, 0);
        }
        if (toll.coin()) s.market.addTreasury(-s.market.treasury());
    }

    /** The free bedrooms of every other town in the dimension that is taking people in. */
    private static Map<UUID, Integer> rooms(MinecraftServer server, SettlementData.Town from) {
        Map<UUID, Integer> out = new HashMap<>();
        for (SettlementData.Town o : SettlementData.get(server).towns()) {
            if (o == from || !o.dimension.equals(from.dimension) || shut(o) || o.settlement.freeBedrooms <= 0) continue;
            out.put(o.settlement.id, o.settlement.freeBedrooms);
        }
        return out;
    }

    /** The nearest town that still has a bedroom for one more refugee. */
    private static Optional<UUID> refuge(MinecraftServer server, SettlementData.Town from, Map<UUID, Integer> rooms) {
        SettlementData towns = SettlementData.get(server);
        return rooms.entrySet().stream().filter(e -> e.getValue() > 0)
                .map(e -> towns.town(e.getKey())).flatMap(Optional::stream)
                .min(Comparator.<SettlementData.Town>comparingDouble(t -> t.center.distSqr(from.center))
                        .thenComparing(t -> t.settlement.id))
                .map(t -> t.settlement.id);
    }

    /** Where on the town's ground one of its dead lies, when that ground is loaded; else the hall takes them. */
    @Nullable
    private static BlockPos spot(ServerLevel level, SettlementData.Town town, int ground, int site, UUID person) {
        double turn = roll(site, person, 1) * Math.PI * 2, out = Math.sqrt(roll(site, person, 2)) * ground * 0.8;
        int x = town.center.getX() + (int) Math.round(Math.cos(turn) * out);
        int z = town.center.getZ() + (int) Math.round(Math.sin(turn) * out);
        if (!level.hasChunk(x >> 4, z >> 4)) return null;
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
    }

    /** A number in [0, 1) that is the same for the same site and person: under the toll's share, they die. */
    static double roll(int site, UUID person) {
        return roll(site, person, 0);
    }

    private static double roll(int site, UUID person, int salt) {
        long h = site * 0x9E3779B97F4A7C15L ^ person.getMostSignificantBits() * 0xBF58476D1CE4E5B9L
                ^ person.getLeastSignificantBits() * 0x94D049BB133111EBL ^ salt * 0xD6E8FEB86659FD93L;
        h ^= h >>> 30;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }
}
