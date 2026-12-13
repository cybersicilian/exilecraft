package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitheMoved;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.world.Gift;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_legends.realm.RealmStory;
import com.cybersicilian.exile_legends.story.StoryData;
import com.cybersicilian.exile_legends.story.StoryPlaces;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A realm's envoys (#1918, docs/plans/realm-politics-deepening.md R5): when a realm sends another its own gift (the
 * season's {@link TitheMoved} and the goodwill it leaves), an envoy sets out from the giver's court for the
 * receiver's with the gift on its back. It is a traveller like any other ({@link Traveler.Role#ENVOY}): a record out
 * of sight, a walker near a player. Three things can be done with one:
 *
 * <ul>
 *   <li>walk with it, and both courts' towns remember who brought it in safe;</li>
 *   <li>kill it, and the gift never comes: the purse spills, both towns hold it a theft, and the simulation is told,
 *       so the receiving seat takes its goodwill back next season ({@code step/Relate}, a gift of less than
 *       nothing);</li>
 *   <li>carry it: a character who holds the Envoy title of either house stoops to the envoy and takes the casket.
 *       The envoy goes home, and the gift is brought in when its carrier stands at the receiver's court. A carrier
 *       who never comes has lost it, the same as a robber.</li>
 * </ul>
 *
 * A fourth, short of killing: held up at weapon-point ({@link HoldUp}) it gives the casket up and goes home alive.
 *
 * <p><b>Goods</b> (#3456). A gift is coin, goods, or both, at the goods' worth. A realm's envoy carries up to half
 * its gift as what the town at its court has to spare ({@link #load}); the goods leave that town's stores and join
 * the receiving town's when the envoy comes in, and lie on the road if it is robbed.
 *
 * <p><b>A player house's own gift</b> (the Council Map Folio, {@code RealmOrders.gift}) sets out with an envoy too
 * ({@link #send}): the purse the player paid, or the goods they held. The simulation hears of it when it comes in
 * ({@link Traveler#owed}) and never if it is lost, so a robbed player's gift costs no goodwill that was never
 * made. Where no envoy can walk (no court stands, or three are out already) it is handed over at the Folio as before.
 *
 * <p>No coin is made: what spills from a robbed realm's envoy is taken out of the receiving court's town, which
 * never had it, or the giving one's where no town stands there; a player's purse is the coin they paid.
 */
public final class RealmEnvoys {
    /** Most envoys on the roads at once. */
    static final int MOST = 3;
    /** The share of a realm's gift that may travel as goods, and the kinds of goods one casket holds. */
    static final double GOODS_SHARE = 0.5;
    static final int GOODS_KINDS = 3;
    /** Blocks from the receiving court within which a carrier has brought the gift in. */
    static final double HANDED = 64;
    /** A carried gift is lost when this many times the envoy's own days on the road have gone by. */
    static final double PATIENCE = 3;

    private RealmEnvoys() {}

    static void init() {
        RealmStory.register(RealmEnvoys::season);
    }

    // --- setting out ---

    /** A season turned: each gift a realm sent of its own choosing puts an envoy on the road. */
    private static void season(MinecraftServer server, SimService.Season s, StoryWorld now) {
        for (RealmEvent e : s.events()) {
            if (!(e instanceof PactMade m) || m.pact().kind() != Pact.Kind.GOODWILL || e.figures().size() < 2) continue;
            long copper = 0;
            for (Cause c : e.head().causes()) {
                for (RealmEvent o : s.events()) if (o.id() == c.eventId() && o instanceof TitheMoved t) copper = t.copper();
            }
            if (copper <= 0) continue;   // a player's gift, handed over at the Folio
            HouseId from = new HouseId((int) (long) e.figures().get(0));
            HouseId to = new HouseId((int) (long) e.figures().get(1));
            plan(server, now, from, to, copper);
        }
    }

    /** Puts a realm's own envoy on the road from one house's court to another's; false when it cannot walk there. */
    static boolean plan(MinecraftServer server, StoryWorld now, HouseId from, HouseId to, long copper) {
        return plan(server, now, from, to, copper, 0, Map.of());
    }

    /**
     * Puts an envoy on the road. {@code owed} above nothing marks a player house's own gift of that worth, carrying
     * {@code goods} beside its coin; a realm's envoy takes its goods from the town at its court.
     */
    private static boolean plan(MinecraftServer server, StoryWorld now, HouseId from, HouseId to, long copper, long owed,
                                Map<String, Integer> goods) {
        RoadsData data = RoadsData.get(server);
        UUID a = Traveler.house(from.v()), b = Traveler.house(to.v());
        long out = data.travelers.stream().filter(t -> t.role == Traveler.Role.ENVOY && t.status == Traveler.Status.ON_ROAD).count();
        if (out >= MOST) return false;
        if (data.travelers.stream().anyMatch(t -> t.role == Traveler.Role.ENVOY && a.equals(t.from) && b.equals(t.to))) return false;
        Optional<StoryPlaces.Place> start = StoryPlaces.court(server, now, now.home(from));
        Optional<StoryPlaces.Place> end = StoryPlaces.court(server, now, now.home(to));
        if (start.isEmpty() || end.isEmpty()) return false;
        double length = Math.hypot(end.get().x() - start.get().x(), end.get().z() - start.get().z());
        if (length < 1) return false;
        String fromName = name(server, from, start.get()), toName = name(server, to, end.get());
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.ENVOY, a, b, fromName, toName,
                Level.OVERWORLD.location().toString(), start.get().x(), start.get().z(), end.get().x(), end.get().z(),
                RoadsManager.now(server), RoadPlanner.travelDays(length, "trail"));
        t.people = 1;
        t.purse = copper;
        if (owed > 0) {
            t.owed = owed;
            t.cargo.putAll(goods);
        } else {
            load(server, t);
        }
        data.travelers.add(t);
        data.setDirty();
        RoadsManager.record(server.overworld(), "envoy_left", start.get().pin(server.overworld()),
                Map.of("from", fromName, "to", toName), List.of(), false);
        return true;
    }

    /**
     * A player house's own gift sets out (#3456): {@code copper} in coin the player has paid and {@code goods} they
     * have handed over (commodity to units). False, with nothing kept, when no envoy can walk it there; the caller
     * then hands it over where it stands.
     */
    public static boolean send(MinecraftServer server, HouseId from, HouseId to, long copper, Map<String, Integer> goods) {
        Optional<StoryWorld> now = RealmStory.world(server);
        long worth = copper + worth(goods);
        return now.isPresent() && worth > 0 && plan(server, now.get(), from, to, copper, worth, goods);
    }

    /** What goods are worth as a gift: each at its base value, at today's price level; never less than one a unit. */
    public static long worth(Map<String, Integer> goods) {
        double sum = 0;
        for (Map.Entry<String, Integer> g : goods.entrySet()) {
            long base = DailyTick.goods.get(g.getKey()).map(Commodity::baseValue).orElse(1L);
            sum += Math.max(1, base * Market.priceLevel()) * g.getValue();
        }
        return Math.round(sum);
    }

    /**
     * A realm's gift partly in goods: up to {@link #GOODS_SHARE} of its worth is what the town at the giving court
     * holds above its own needs, the most plentiful first, a stack of each at most. The goods leave the town's stores
     * and the purse is lighter by their worth, so the gift is worth what the realm sent.
     */
    private static void load(MinecraftServer server, Traveler t) {
        Optional<SettlementData.Town> town = town(server, t.from);
        if (town.isEmpty()) return;
        Settlement s = town.get().settlement;
        long room = (long) (t.purse * GOODS_SHARE);
        List<Commodity> spare = new ArrayList<>();
        for (Commodity c : DailyTick.goods.all()) {
            if (RoadGoods.INSTANCE.item(c.id()).isPresent() && s.market.stock(c.id()) - s.target(c) >= 1) spare.add(c);
        }
        spare.sort(Comparator.comparingDouble((Commodity c) -> s.target(c) - s.market.stock(c.id())).thenComparing(Commodity::id));
        for (Commodity c : spare) {
            if (t.cargo.size() >= GOODS_KINDS) break;
            long each = worth(Map.of(c.id(), 1));
            int units = (int) Math.min(64, Math.min(room / each, (long) (s.market.stock(c.id()) - s.target(c))));
            if (units <= 0) continue;
            s.market.addStock(c.id(), -units);
            t.cargo.put(c.id(), units);
            room -= units * each;
            t.purse -= units * each;
        }
        if (!t.cargo.isEmpty()) SettlementData.get(server).setDirty();
    }

    /** The gift has come in: its goods join the receiving court's town's stores, and a player's gift is told. */
    private static void came(MinecraftServer server, Traveler t) {
        town(server, t.to).ifPresent(x -> {
            t.cargo.forEach((good, units) -> x.settlement.market.addStock(good, units));
            if (!t.cargo.isEmpty()) SettlementData.get(server).setDirty();
        });
        int from = Traveler.house(t.from), to = Traveler.house(t.to);
        if (t.owed > 0 && from >= 0 && to >= 0) {
            ExileServices.sim().deed("gift:" + t.id, new Gift(new HouseId(from), new HouseId(to), t.owed));
        }
    }

    /** A house as the Chronicle names it, else its court's name. */
    private static String name(MinecraftServer server, HouseId house, StoryPlaces.Place court) {
        String n = RealmStory.names(server).map(x -> x.name(Ref.of(house))).orElse("");
        return n.isBlank() ? court.name() : n;
    }

    // --- on the road ---

    /** The town that stands at the court an envoy's {@link Traveler#from} or {@link Traveler#to} names. */
    static Optional<SettlementData.Town> town(MinecraftServer server, @Nullable UUID end) {
        int house = Traveler.house(end);
        if (house < 0) return Optional.empty();
        return RealmStory.world(server).flatMap(w -> StoryPlaces.town(server, w.home(new HouseId(house))));
    }

    /** The charted road between the two courts' towns, where both stand and a road joins them; else null. */
    @Nullable
    static Route route(MinecraftServer server, SettlementData towns, Traveler t) {
        Optional<SettlementData.Town> a = town(server, t.from), b = town(server, t.to);
        if (a.isEmpty() || b.isEmpty()) return null;
        return RoadLinks.route(towns, a.get().settlement.id, b.get().settlement.id);
    }

    /**
     * A player spoke to an envoy. One who holds the Envoy title of either house and stoops takes the casket to carry;
     * anyone else hears where it is bound. True when the envoy has said its piece.
     */
    static boolean spoke(ServerLevel level, TravelerEntity e, Traveler t, Player player) {
        if (!(player instanceof ServerPlayer p) || !titled(p, t)) return false;
        if (!p.isShiftKeyDown()) {
            Cue.say(e, Component.translatable("message.exile_legends.envoy.talk.titled", t.fromName, t.toName));
            return true;
        }
        MinecraftServer server = level.getServer();
        t.carrier = Characters.id(p);
        t.departDay = RoadsManager.now(server);   // the days are counted from when it changed hands
        RoadsData.get(server).setDirty();
        Cue.say(e, Component.translatable("message.exile_legends.envoy.handed", t.toName));
        p.playNotifySound(SoundEvents.CHEST_CLOSE, SoundSource.PLAYERS, 0.8F, 1.1F);
        LedgerNotes.add(server, t.carrier, "exile_legends.envoy.note.carrying",
                List.of(Component.literal(t.fromName), Component.literal(t.toName)));
        RoadsManager.takeAway(level, t.id, e);
        return true;
    }

    /** Whether a character holds the Envoy title of the house that sends the gift or the one it is sent to. */
    private static boolean titled(ServerPlayer p, Traveler t) {
        int from = Traveler.house(t.from), to = Traveler.house(t.to);
        return StoryData.get(p.server).sheet(Characters.id(p)).titles().stream()
                .anyMatch(x -> x.rank() == Reward.Title.Rank.ENVOY && x.of() instanceof Ref.HouseRef h
                        && (h.id().v() == from || h.id().v() == to));
    }

    /**
     * A gift in a character's hands, looked at every few seconds: brought in when its carrier stands at the receiving
     * court, lost when the days run out. True when it ended either way.
     */
    static boolean carried(MinecraftServer server, ServerLevel level, Traveler t, double now) {
        ServerPlayer p = Characters.awake(server, t.carrier);
        BlockPos at = BlockPos.containing(t.toX, level.getSeaLevel(), t.toZ);
        if (p != null && p.serverLevel() == level && Math.hypot(p.getX() - t.toX, p.getZ() - t.toZ) <= HANDED) {
            t.status = Traveler.Status.ARRIVED;
            came(server, t);
            UUID who = Characters.id(p);
            SettlementData towns = SettlementData.get(server);
            town(server, t.to).ifPresent(x -> RoadsManager.feel(x.settlement, who, Relationship.Event.LIKED_GIFT));
            town(server, t.from).ifPresent(x -> RoadsManager.feel(x.settlement, who, Relationship.Event.DEFENDED_TOWN));
            towns.setDirty();
            RoadsManager.record(level, "envoy_carried", at, Map.of("who", Characters.name(p), "from", t.fromName,
                    "to", t.toName), List.of(p.getUUID()), false);
            LedgerNotes.add(server, who, "exile_legends.envoy.note.brought",
                    List.of(Component.literal(t.fromName), Component.literal(t.toName)));
            p.playNotifySound(SoundEvents.CHEST_OPEN, SoundSource.PLAYERS, 0.8F, 1.0F);
            Cue.done(level, p.blockPosition());
            return true;
        }
        if (now < t.departDay + PATIENCE * t.travelDays + 1) return false;
        t.status = Traveler.Status.ROBBED;
        never(server, t);
        RoadsManager.record(level, "envoy_failed", at, Map.of("from", t.fromName, "to", t.toName), List.of(), true);
        LedgerNotes.add(server, t.carrier, "exile_legends.envoy.note.failed",
                List.of(Component.literal(t.fromName), Component.literal(t.toName)));
        return true;
    }

    // --- the road's ends ---

    /** The envoy reached the receiving court. */
    static void arrived(MinecraftServer server, ServerLevel level, Traveler t, BlockPos at, List<UUID> escorts,
                        String escortNames) {
        came(server, t);
        if (escorts.isEmpty()) {
            RoadsManager.record(level, "envoy_arrived", at, Map.of("from", t.fromName, "to", t.toName), List.of(), false);
            return;
        }
        SettlementData towns = SettlementData.get(server);
        for (UUID p : escorts) {
            town(server, t.to).ifPresent(x -> RoadsManager.feel(x.settlement, p, Relationship.Event.DEFENDED_TOWN));
            town(server, t.from).ifPresent(x -> RoadsManager.feel(x.settlement, p, Relationship.Event.LIKED_GIFT));
        }
        towns.setDirty();
        RoadsManager.record(level, "envoy_escorted", at, Map.of("from", t.fromName, "to", t.toName, "who", escortNames),
                escorts, false);
    }

    /** The envoy died on the road: the gift never comes, and a player who killed it robbed two realms. */
    static void fell(ServerLevel level, TravelerEntity e, Traveler t, @Nullable ServerPlayer killer) {
        MinecraftServer server = level.getServer();
        never(server, t);
        spill(server, e, t);
        BlockPos at = e.blockPosition();
        if (killer == null) {
            RoadsManager.record(level, "envoy_lost", at, Map.of("from", t.fromName, "to", t.toName), List.of(), false);
            return;
        }
        UUID who = Characters.id(killer);
        SettlementData towns = SettlementData.get(server);
        town(server, t.from).ifPresent(x -> RoadsManager.feel(x.settlement, who, Relationship.Event.THEFT));
        town(server, t.to).ifPresent(x -> RoadsManager.feel(x.settlement, who, Relationship.Event.THEFT));
        towns.setDirty();
        RoadsManager.record(level, "envoy_robbed", at, Map.of("who", Characters.name(killer), "from", t.fromName,
                "to", t.toName), List.of(killer.getUUID()), true);
    }

    /**
     * Tells the simulation the gift never came: a gift of less than nothing, which takes back the goodwill the realm
     * reckoned on when it sent it. Counted once for an envoy, whatever ended it.
     */
    private static void never(MinecraftServer server, Traveler t) {
        int from = Traveler.house(t.from), to = Traveler.house(t.to);
        if (from < 0 || to < 0 || t.owed > 0) return;   // a player's gift was never reckoned on
        ExileServices.sim().deed("envoy:" + t.id, new Gift(new HouseId(from), new HouseId(to),
                -Math.max(1, t.purse + worth(t.cargo))));
    }

    /**
     * The purse on the ground, as beads. It is taken from the receiving court's town, which was reckoned to have it,
     * or from the giving one's where no town stands there; with neither, or an empty treasury, nothing spills.
     */
    private static void spill(MinecraftServer server, TravelerEntity e, Traveler t) {
        for (Map.Entry<String, Integer> c : t.cargo.entrySet()) {
            RoadGoods.INSTANCE.item(c.getKey())
                    .ifPresent(item -> e.spawnAtLocation(new ItemStack(item, Math.min(RoadsManager.MAX_DROP, c.getValue()))));
        }
        t.cargo.clear();
        Optional<SettlementData.Town> town = t.owed > 0 ? Optional.empty() : town(server, t.to).or(() -> town(server, t.from));
        if (t.purse <= 0 || t.owed <= 0 && town.isEmpty()) return;
        // A player's purse is coin they paid; a realm's is taken from the town that was reckoned to have it.
        long take = t.owed > 0 ? t.purse : Math.min(t.purse, Math.max(0, town.get().settlement.market.treasury()));
        if (take <= 0) return;
        long[] beads = Coins.split(take);
        Coins.Kind[] kinds = {Coins.Kind.GARNET, Coins.Kind.TOPAZ, Coins.Kind.SAPPHIRE, Coins.Kind.DIAMOND};
        long spilt = 0;
        for (int i = 0; i < kinds.length; i++) {
            int n = (int) Math.min(64, beads[i]);
            if (n <= 0) continue;
            e.spawnAtLocation(new ItemStack(CommonsRegistries.coin(kinds[i]), n));
            spilt += n * kinds[i].value;
        }
        t.purse = 0;
        if (town.isEmpty()) return;
        town.get().settlement.market.addTreasury(-spilt);
        SettlementData.get(server).setDirty();
    }

    // --- held up ---

    /** Whether an envoy has anything to give up at weapon-point. */
    static boolean laden(Traveler t) {
        return t.role == Traveler.Role.ENVOY && t.carrier == null && (t.purse > 0 || t.cargoUnits() > 0);
    }

    /**
     * An envoy held up (#3456, {@link HoldUp}): it sets the casket down, whole, and goes home alive. The gift never
     * comes, both courts' towns hold it a theft, and the Chronicle names the robber. Returns the gift's worth in
     * copper, and the town wronged (the giving court's, else the receiving one's) for the watch's report.
     */
    static HeldUp heldUp(ServerLevel level, TravelerEntity e, Traveler t, ServerPlayer robber) {
        MinecraftServer server = level.getServer();
        long worth = t.owed > 0 ? t.owed : t.purse + worth(t.cargo);
        never(server, t);
        spill(server, e, t);
        t.status = Traveler.Status.ROBBED;
        RoadsData.get(server).setDirty();
        UUID who = Characters.id(robber);
        SettlementData towns = SettlementData.get(server);
        Optional<SettlementData.Town> from = town(server, t.from), to = town(server, t.to);
        from.ifPresent(x -> RoadsManager.feel(x.settlement, who, Relationship.Event.THEFT));
        to.ifPresent(x -> RoadsManager.feel(x.settlement, who, Relationship.Event.THEFT));
        towns.setDirty();
        RoadsManager.record(level, "envoy_held_up", e.blockPosition(), Map.of("who", Characters.name(robber),
                "from", t.fromName, "to", t.toName), List.of(robber.getUUID()), true);
        RoadsManager.takeAway(level, t.id, e);
        return new HeldUp(Math.max(1, worth), from.or(() -> to).map(x -> x.settlement.id));
    }

    /** What a hold-up took: the gift's worth, and the town it is reported against, if one stands at either court. */
    record HeldUp(long worth, Optional<UUID> town) {}
}
