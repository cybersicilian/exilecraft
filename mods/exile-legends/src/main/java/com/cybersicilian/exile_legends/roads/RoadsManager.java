package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.resident.StockActs;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.folk.FolkHooks;
import com.cybersicilian.exile_legends.realm.RealmStory;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The roads' world glue (Living world tab, idea 5). Once a day it turns Commons' towns into {@link RoadPlanner}
 * views and sends travelers out; every five seconds it walks the (short) list of travelers: arrivals settle, and a
 * traveler with a player within {@link #SPAWN_RANGE} blocks of its place on the line, in a ticking chunk, gets a
 * walker. No world scans: the work is one distance check per traveler per player.
 */
public final class RoadsManager {
    public static final double SPAWN_RANGE = 96;
    /** A walker with no player this close is taken away and the record walks on alone. */
    public static final double DESPAWN_RANGE = 128;
    /** Players this close to a walker count as walking with it. */
    public static final double COMPANY_RANGE = 16;
    private static final int CHECK_TICKS = 100;
    private static final int CHECK_SECONDS = CHECK_TICKS / 20;
    /** Most pieces of any one good a robbed peddler drops. */
    static final int MAX_DROP = 64;

    /** Traveler id to the walker standing in for it (this session only; walkers loaded from disk are refused). */
    private static final Map<UUID, UUID> WALKERS = new HashMap<>();
    /** A group's other walkers (refugees, pilgrims): traveler id to the walkers beside its lead. */
    private static final Map<UUID, List<UUID>> FOLLOWERS = new HashMap<>();
    /** Most walkers one group puts on the road, lead included; the rest of a big group is the record's count. */
    static final int MAX_GROUP = 4;
    private static final Random RNG = new Random();

    private RoadsManager() {
    }

    public static double now(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000.0;
    }

    // --- ticking ---

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 7) return;
        RoadsData data = RoadsData.get(server);
        long day = ChronicleData.day(server);
        if (data.lastDay < 0) {
            data.lastDay = day;
            data.setDirty();
        } else if (day > data.lastDay) {
            data.lastDay = day;
            daily(server, data, day);
            data.setDirty();
        }
        walk(server, data);
    }

    /**
     * A walker loaded from an old chunk save, or for a traveler that has arrived, never joins the world; nor does a
     * traveller's boat saved with a chunk ({@link Ferry}: it is tagged only once it has joined).
     */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (Ferry.is(event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getEntity() instanceof TravelerEntity t)) return;
        if (RoadsInit.TREAD_TRADER != null && t.getType() == RoadsInit.TREAD_TRADER.get()) return; // persistent Tread traders own their route state
        if (t.actor().isPresent()) {   // one of the story's people (#1660): this session's only, as a walker is
            if (!com.cybersicilian.exile_legends.story.StoryActors.known(t)) event.setCanceled(true);
            return;
        }
        UUID id = t.travelerId().orElse(null);
        boolean known = id != null && (t.getUUID().equals(WALKERS.get(id))
                || FOLLOWERS.getOrDefault(id, List.of()).contains(t.getUUID()));
        if (!known) event.setCanceled(true);
    }

    private static void daily(MinecraftServer server, RoadsData data, long day) {
        SettlementData towns = SettlementData.get(server);
        Map<UUID, RoadPlanner.TownView> views = new HashMap<>();
        for (SettlementData.Town t : towns.towns()) views.put(t.settlement.id, view(t));
        List<RoadPlanner.LinkView> links = RoadLinks.source.links(towns);
        List<RoadPlanner.Landmark> landmarks = landmarks(server);
        List<Traveler> onRoad = data.travelers.stream()
                .filter(t -> t.status == Traveler.Status.ON_ROAD && t.merchant == null && t.caravan == null).toList(); // merchants and caravans have their own caps
        List<Traveler> leaving = RoadPlanner.plan(day, views.values(), links, landmarks, onRoad, data.lastRefugees, RNG);
        for (Traveler t : leaving) depart(server, towns, t, links).ifPresent(data.travelers::add);
        data.travelers.removeIf(t -> t.status != Traveler.Status.ON_ROAD);
        MerchantCircuits.daily(server, data, views, links);
    }

    static RoadPlanner.TownView view(SettlementData.Town town) {
        Settlement s = town.settlement;
        Map<String, Double> surplus = new HashMap<>();
        Map<String, Long> price = new HashMap<>();
        for (Commodity c : DailyTick.goods.all()) {
            double target = s.target(c);
            surplus.put(c.id(), s.market.stock(c.id()) - target);
            price.put(c.id(), s.market.price(c, target));
        }
        return new RoadPlanner.TownView(s.id, s.name, town.dimension, town.center.getX(), town.center.getZ(),
                s.population(), s.averageMood(), s.freeBedrooms, surplus, price, s.market.treasury());
    }

    /** Major Chronicle entries with a place: what pilgrims walk to. */
    private static List<RoadPlanner.Landmark> landmarks(MinecraftServer server) {
        List<RoadPlanner.Landmark> out = new ArrayList<>();
        for (Chronicle.Entry e : ChronicleData.get(server).chronicle.all()) {
            if (!e.major() || e.day() < 0 || (e.x() == 0 && e.z() == 0)) continue;
            Map<String, String> a = e.args();
            String name = a.getOrDefault("where", a.getOrDefault("town", a.getOrDefault("what", a.getOrDefault("who", "an old place"))));
            out.add(new RoadPlanner.Landmark(e.id(), name, e.dimension(), e.x(), e.z()));
        }
        return out;
    }

    /**
     * Takes what the traveler carries out of its town and returns the record to put on the road (refugees may be
     * sent elsewhere by Commons' Migration), or empty when there was nothing to take after all.
     */
    private static Optional<Traveler> depart(MinecraftServer server, SettlementData towns, Traveler planned,
                                             List<RoadPlanner.LinkView> links) {
        Traveler t = planned;
        Optional<SettlementData.Town> from = towns.town(t.from);
        if (from.isEmpty()) return Optional.empty();
        Settlement s = from.get().settlement;
        ServerLevel found = level(server, t.dimension);
        ServerLevel level = found != null ? found : server.overworld();
        BlockPos at = from.get().center;
        switch (t.role) {
            case PEDDLER -> {
                // The peddler buys its load at the town's own prices; the town's treasury takes the coin.
                for (Map.Entry<String, Integer> e : new ArrayList<>(t.cargo.entrySet())) {
                    Optional<Commodity> c = DailyTick.goods.get(e.getKey());
                    int bought = c.map(cc -> s.market.buyFromTown(cc, e.getValue(), s.target(cc), 1.0, Long.MAX_VALUE).units())
                            .orElse(0);
                    if (bought <= 0) t.cargo.remove(e.getKey());
                    else t.cargo.put(e.getKey(), bought);
                }
                if (t.cargo.isEmpty()) return Optional.empty();
            }
            case REFUGEE -> {
                // Commons' Migration picks the destination when a happier town is in its range; else the planner's.
                t = redirect(towns, t, s, from.get(), links);
                List<Townsperson> going = s.people.stream().filter(p -> !p.isSpecialist())
                        .sorted(Comparator.comparingDouble(p -> p.needs.mood())).limit(t.people).toList();
                if (going.isEmpty()) return Optional.empty();
                for (Townsperson p : going) takeOut(level, s, t, p);
                record(level, "refugees_left", at, Map.of("town", s.name, "to", t.toName, "count", String.valueOf(t.people)),
                        List.of(), true);
            }
            case PILGRIM -> {
                long fee = Math.min(t.purse, s.market.treasury() / 10);
                s.market.addTreasury(-fee);
                t.purse = fee;
                record(level, "pilgrims_left", at, Map.of("town", s.name, "place", t.toName), List.of(), false);
            }
        }
        towns.setDirty();
        return Optional.of(t);
    }

    /** Takes someone out of their town and onto the road as they are: off the ledger, and their body with it. */
    private static void takeOut(ServerLevel level, Settlement s, Traveler t, Townsperson p) {
        t.carry(s, p);
        FolkHooks.tookTheRoad(level.getServer(), p.id);
        if (level.getEntity(p.id) instanceof TownspersonEntity e) e.discard();
    }

    /**
     * Where this person would go if they walked out (#1720), or empty: nowhere has a bed, the roads are full, or they
     * are someone who stays (a specialist or founder, a hired hand, one away on a Calling).
     */
    public static Optional<UUID> walkOutTo(MinecraftServer server, SettlementData.Town from, Townsperson p) {
        if (p.keepsRole() || p.employed() || Absences.away(from.settlement, p)) return Optional.empty();
        if (RoadsData.get(server).travelers.stream().filter(t -> t.merchant == null && t.caravan == null).count() >= RoadPlanner.MAX_ON_ROAD) {
            return Optional.empty();
        }
        SettlementData towns = SettlementData.get(server);
        UUID id = from.settlement.id;
        List<Migration.Place> places = new ArrayList<>();
        for (SettlementData.Town o : towns.towns()) {
            if (o != from && o.dimension.equals(from.dimension)) places.add(place(o));
        }
        return RoadPlanner.walkOutTo(place(from), places, linked(id, RoadLinks.source.links(towns)), Migration.ties)
                .map(Migration.Place::id);
    }

    /** Puts someone who walked out on the road to {@code to}, by their own name. */
    public static boolean walkOut(MinecraftServer server, SettlementData.Town from, Townsperson p, UUID to, String name) {
        Optional<SettlementData.Town> dest = SettlementData.get(server).town(to);
        ServerLevel level = level(server, from.dimension);
        if (dest.isEmpty() || level == null) return false;
        BlockPos a = from.center, b = dest.get().center;
        String kind = RoadLinks.source.links(SettlementData.get(server)).stream()
                .filter(l -> l.joins(from.settlement.id, to)).map(RoadPlanner.LinkView::kind).findFirst().orElse("trail");
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.REFUGEE, from.settlement.id, to, from.settlement.name,
                dest.get().settlement.name, from.dimension, a.getX(), a.getZ(), b.getX(), b.getZ(), now(server),
                RoadPlanner.travelDays(Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ()), kind));
        t.walker = name;
        takeOut(level, from.settlement, t, p);
        RoadsData data = RoadsData.get(server);
        data.travelers.add(t);
        data.setDirty();
        SettlementData.get(server).setDirty();
        return true;
    }

    private static Migration.Place place(SettlementData.Town t) {
        return new Migration.Place(t.settlement.id, t.center.getX(), t.center.getZ(), t.settlement.averageMood(),
                t.settlement.freeBedrooms);
    }

    private static Set<UUID> linked(UUID town, List<RoadPlanner.LinkView> links) {
        return links.stream().filter(l -> l.a().equals(town) || l.b().equals(town)).map(l -> l.other(town))
                .collect(Collectors.toSet());
    }

    /** Commons' Migration may know a happier linked town with room than the planner's nearest pick. */
    private static Traveler redirect(SettlementData towns, Traveler t, Settlement s, SettlementData.Town from,
                                     List<RoadPlanner.LinkView> links) {
        Set<UUID> linked = linked(s.id, links);
        List<Migration.Place> places = new ArrayList<>();
        for (SettlementData.Town o : towns.towns()) {
            if (linked.contains(o.settlement.id)) places.add(place(o));
        }
        Optional<SettlementData.Town> better = Migration.destination(place(from), places, Set.of())
                .filter(p -> !p.id().equals(t.to)).flatMap(p -> towns.town(p.id()));
        if (better.isEmpty()) return t;
        SettlementData.Town to = better.get();
        double length = Math.hypot(to.center.getX() - t.fromX, to.center.getZ() - t.fromZ);
        Traveler moved = new Traveler(t.id, t.role, t.from, to.settlement.id, t.fromName, to.settlement.name, t.dimension,
                t.fromX, t.fromZ, to.center.getX(), to.center.getZ(), t.departDay, RoadPlanner.travelDays(length, "trail"));
        moved.people = Math.min(t.people, Math.max(1, to.settlement.freeBedrooms));
        return moved;
    }

    private static void walk(MinecraftServer server, RoadsData data) {
        double now = now(server);
        boolean dirty = data.travelers.removeIf(t -> t.status != Traveler.Status.ON_ROAD);
        List<Traveler> next = new ArrayList<>();
        SettlementData towns = SettlementData.get(server);
        for (Traveler t : List.copyOf(data.travelers)) {
            ServerLevel level = level(server, t.dimension);
            if (level == null) continue;
            if (t.carrier != null) {   // an envoy's gift in a character's hands (#1918): no walker, no clock but its own
                if (RealmEnvoys.carried(server, level, t, now)) dirty = true;
                continue;
            }
            if (t.role == Traveler.Role.ENVOY) {   // its ends are courts, not towns: the road between their towns
                if (t.route == null && !t.routeSought) {
                    t.route = RealmEnvoys.route(server, towns, t);
                    t.routeSought = RealmStory.world(server).isPresent();   // asked again once the ledger is whole
                }
            } else if (t.route == null && !t.isStay()) t.route = RoadLinks.route(towns, t.from, t.to); // walk the town road
            UUID walkerId = WALKERS.get(t.id);
            Entity walker = walkerId == null ? null : level.getEntity(walkerId);
            if (walker instanceof TravelerEntity w && w.isAlive()) {
                t.syncTo(t.fractionAt(w.getX(), w.getZ()), now);
                double pace = 0;
                for (Player p : level.players()) {
                    if (p.isSpectator() || p.distanceToSqr(w) > COMPANY_RANGE * COMPANY_RANGE) continue;
                    if (p instanceof ServerPlayer escort) CaravanWork.lookout(escort, w, t);
                    t.walkedWith(Characters.id(p), CHECK_SECONDS);
                    pace = Math.max(pace, ExileSkills.bonus(p, "caravaneering.caravan_speed_travel"));
                }
                w.escortSpeed = pace;
                dirty = true;
                if (t.progress(now) >= 0.98 || !t.isStay() && Math.hypot(w.getX() - t.toX, w.getZ() - t.toZ) < 6) {
                    takeAway(level, t.id, w);
                    arrive(server, t).ifPresent(next::add);
                } else if (level.getNearestPlayer(w, DESPAWN_RANGE) == null) {
                    takeAway(level, t.id, w);
                }
                continue;
            }
            if (walkerId != null) takeAway(level, t.id, null); // unloaded with its chunk; the record walks on alone
            if (t.due(now)) {
                arrive(server, t).ifPresent(next::add);
                dirty = true;
                continue;
            }
            double x = t.x(now), z = t.z(now);
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator()) continue;
                double dx = p.getX() - x, dz = p.getZ() - z;
                if (dx * dx + dz * dz > SPAWN_RANGE * SPAWN_RANGE) continue;
                spawn(level, t, x, z);
                break;
            }
        }
        data.travelers.removeIf(t -> t.status != Traveler.Status.ON_ROAD);
        data.travelers.addAll(next);
        if (dirty || !next.isEmpty()) data.setDirty();
    }

    /** Puts the traveler's walker (and its group) on the road at (x, z); the lead, or null if none could stand there. */
    @Nullable
    static TravelerEntity spawn(ServerLevel level, Traveler t, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        BlockPos probe = new BlockPos(bx, level.getSeaLevel(), bz);
        if (!level.isPositionEntityTicking(probe)) return null;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        TravelerEntity e = RoadsInit.walkerType(t.role).create(level);
        if (e == null) return null;
        float yaw = (float) Math.toDegrees(Math.atan2(t.toZ - t.fromZ, t.toX - t.fromX)) - 90F;
        e.moveTo(bx + 0.5, y, bz + 0.5, yaw, 0F);
        e.bind(t, MerchantCircuits.merchant(RoadsData.get(level.getServer()), t.merchant).orElse(null));
        WALKERS.put(t.id, e.getUUID());
        if (!level.addFreshEntity(e)) {
            WALKERS.remove(t.id);
            return null;
        }
        if (t.caravan != null) CaravanRoads.dress(level, e, t); // a carter and their cart (#2212)
        // A group walks as a group: up to MAX_GROUP of its people on the road together, a step or two apart.
        // Where the masked Legend of the Road was named, they ride with twice the escort (RoadAgent.escorted).
        int others = RoadAgent.escorted(level, x, z,
                t.role == Traveler.Role.PEDDLER || t.merchant != null ? 0 : Math.min(t.people, MAX_GROUP) - 1);
        List<UUID> group = new ArrayList<>();
        FOLLOWERS.put(t.id, group);
        for (int i = 0; i < others; i++) {
            TravelerEntity f = RoadsInit.walkerType(t.role).create(level);
            if (f == null) break;
            double fx = bx + 0.5 + RNG.nextGaussian(), fz = bz + 0.5 + RNG.nextGaussian();
            f.moveTo(fx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(fx), (int) Math.floor(fz)),
                    fz, yaw, 0F);
            f.bind(t, null);
            group.add(f.getUUID());
            if (!level.addFreshEntity(f)) group.remove(f.getUUID());
        }
        return e;
    }

    /** Takes a traveler's walkers off the road (the lead, if given, and its group); the record walks on alone. */
    static void takeAway(ServerLevel level, UUID traveler, @Nullable Entity lead) {
        WALKERS.remove(traveler);
        if (lead != null) {
            CaravanRoads.dropCart(lead, traveler); // a carter's cart goes with them
            lead.discard();
        }
        for (UUID f : FOLLOWERS.getOrDefault(traveler, List.of())) {
            Entity e = level.getEntity(f);
            if (e != null) e.discard();
        }
        FOLLOWERS.remove(traveler);
    }

    // --- arrivals ---

    /** Settles a traveler at the end of its line; a merchant's next leg comes back to put on the road. */
    private static Optional<Traveler> arrive(MinecraftServer server, Traveler t) {
        t.status = Traveler.Status.ARRIVED;
        SettlementData towns = SettlementData.get(server);
        ServerLevel level = level(server, t.dimension);
        if (level == null) level = server.overworld();
        BlockPos at = BlockPos.containing(t.toX, level.getSeaLevel(), t.toZ);
        List<UUID> escorts = new ArrayList<>(t.escorts());
        String escortNames = names(server, escorts);
        com.cybersicilian.exile_core.event.NicheMods.caravanArrived(server, escorts);   // Caravaneering (#1000)
        if (t.merchant != null) return MerchantCircuits.legEnded(server, t, escorts);
        if (t.caravan != null) return CaravanRoads.arrived(server, t, escorts);
        switch (t.role) {
            case PEDDLER -> {
                Optional<SettlementData.Town> to = towns.town(t.to);
                if (to.isEmpty()) return Optional.empty();
                Settlement s = to.get().settlement;
                List<String> sold = new ArrayList<>();
                List<String> delivered = new ArrayList<>();
                for (Map.Entry<String, Integer> e : t.cargo.entrySet()) {
                    DailyTick.goods.get(e.getKey()).ifPresent(c -> {
                        int n = s.market.sellToTown(c, e.getValue(), s.target(c), 1.0).units();
                        if (n > 0) {
                            sold.add(n + " " + c.id());
                            delivered.add(c.id());
                        }
                    });
                }
                if (!escorts.isEmpty()) {
                    CaravanWork.delivery(server, t, escorts, delivered);
                    // Brought in safe: both towns remember who walked the road with it.
                    for (UUID p : escorts) {
                        feel(s, p, Relationship.Event.DEFENDED_TOWN);
                        towns.town(t.from).ifPresent(f -> feel(f.settlement, p, Relationship.Event.LIKED_GIFT));
                    }
                    record(level, "peddler_escorted", at, Map.of("from", t.fromName, "to", t.toName, "who", escortNames),
                            escorts, false);
                } else {
                    record(level, "peddler_arrived", at, Map.of("from", t.fromName, "to", t.toName,
                            "goods", sold.isEmpty() ? "nothing they wanted" : String.join(", ", sold)), List.of(), false);
                }
                towns.setDirty();
            }
            case REFUGEE -> {
                // Someone who walked out alone turns back if the town they set out for is gone.
                Optional<SettlementData.Town> to = towns.town(t.to).or(() -> t.walker == null ? Optional.empty() : towns.town(t.from));
                if (to.isEmpty()) {
                    FolkHooks.lost(server, t.folk);
                    record(level, "refugees_scattered", at, Map.of("from", t.fromName, "count", String.valueOf(t.people)),
                            List.of(), true);
                    return Optional.empty();
                }
                Settlement s = to.get().settlement;
                for (UUID id : t.folk) FolkHooks.cameIn(server, s, t.settle(s, id));
                for (UUID p : escorts) feel(s, p, Relationship.Event.DEFENDED_TOWN);
                if (t.walker != null) record(level, "townsfolk_walked_in", to.get().center,
                        Map.of("who", t.walker, "from", t.fromName, "town", s.name), t.folk, false);
                else record(level, "refugees_arrived", to.get().center,
                        Map.of("from", t.fromName, "town", s.name, "count", String.valueOf(t.folk.size())), t.folk, true);
                towns.setDirty();
            }
            case PILGRIM -> {
                if (!escorts.isEmpty() && t.purse > 0) {
                    long each = Math.max(1, t.purse / escorts.size());
                    for (UUID u : escorts) {
                        ServerPlayer p = Characters.awake(server, u);
                        if (p != null) {
                            giveCoins(p, each);
                            p.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7F, 1.6F);
                        }
                    }
                    record(level, "pilgrims_guided", at, Map.of("from", t.fromName, "place", t.toName, "who", escortNames),
                            escorts, false);
                } else {
                    record(level, "pilgrims_arrived", at, Map.of("from", t.fromName, "place", t.toName), List.of(), false);
                }
            }
            case ENVOY -> RealmEnvoys.arrived(server, level, t, at, escorts, escortNames);
        }
        return Optional.empty();
    }

    // --- the walker's verbs ---

    /** A player speaks to a walker: a line about where it goes, and for pilgrims the guide's offer. */
    static void talk(ServerLevel level, TravelerEntity e, Player player) {
        find(level.getServer(), e).ifPresent(t -> {
            Optional<Merchant> m = MerchantCircuits.merchant(RoadsData.get(level.getServer()), t.merchant);
            if (m.isPresent()) {
                Cue.say(e, t.isStay()
                        ? Component.translatable("message.exile_legends.merchant.stay", m.get().name, t.toName)
                        : Component.translatable("message.exile_legends.merchant.road", m.get().name, t.fromName, t.toName));
                return;
            }
            if (CaravanRoads.talk(e, t)) return;
            if (t.role == Traveler.Role.ENVOY && RealmEnvoys.spoke(level, e, t, player)) return;
            String key = switch (t.role) {
                case PEDDLER -> "message.exile_legends.peddler.talk";
                case REFUGEE -> t.walker != null ? "message.exile_legends.walker.talk" : "message.exile_legends.refugees.talk";
                case PILGRIM -> "message.exile_legends.pilgrims.talk";
                case ENVOY -> "message.exile_legends.envoy.talk";
            };
            Cue.say(e, Component.translatable(key, t.fromName, t.toName, Coins.format(t.purse)));
        });
    }

    /** Peddlers and circuit merchants carry the same mixed commodity tags as the town counter. */
    static boolean canSell(@Nullable Player player, Commodity good, Item item) {
        if (!(player instanceof ServerPlayer buyer)) return StockActs.open(item, Integer.MAX_VALUE);
        int act = Acts.of(buyer);
        return good.minAct() <= act && StockActs.open(item, act);
    }

    /** A peddler's offers: one per good in its cargo that has an item, at its home town's price. */
    static void fillOffers(ServerLevel level, TravelerEntity e, MerchantOffers offers, @Nullable Player player) {
        Optional<Traveler> found = find(level.getServer(), e);
        if (found.isEmpty()) return;
        Traveler t = found.get();
        Optional<Merchant> m = MerchantCircuits.merchant(RoadsData.get(level.getServer()), t.merchant);
        if (m.isPresent()) {
            MerchantCircuits.fillOffers(level.getServer(), m.get(), t, offers, player);
            return;
        }
        Optional<SettlementData.Town> from = SettlementData.get(level.getServer()).town(t.from);
        for (Map.Entry<String, Integer> c : t.cargo.entrySet()) {
            Optional<Item> item = RoadGoods.INSTANCE.item(c.getKey());
            Optional<Commodity> good = DailyTick.goods.get(c.getKey());
            if (item.isEmpty() || good.isEmpty() || !canSell(player, good.get(), item.get())) continue;
            long price = from.map(f -> f.settlement.market.price(good.get(), f.settlement.target(good.get())))
                    .orElse(good.get().baseValue());
            offers.add(new MerchantOffer(coinCost(price), Optional.empty(), new ItemStack(item.get()), c.getValue(), 0, 0F));
        }
    }

    /** A coin cost for a price in copper: garnet beads up to 99, else topaz (rounded up). */
    static ItemCost coinCost(long copper) {
        if (copper < Coins.TOPAZ) return new ItemCost(CommonsRegistries.coin(Coins.Kind.GARNET), (int) Math.max(1, copper));
        int silver = (int) Math.min(64, (copper + Coins.TOPAZ - 1) / Coins.TOPAZ);
        return new ItemCost(CommonsRegistries.coin(Coins.Kind.TOPAZ), silver);
    }

    static void sold(ServerLevel level, TravelerEntity e, MerchantOffer offer, @Nullable Player player) {
        Optional<Traveler> found = find(level.getServer(), e);
        Optional<Merchant> m = found.flatMap(t -> MerchantCircuits.merchant(RoadsData.get(level.getServer()), t.merchant));
        if (m.isPresent()) {
            MerchantCircuits.traded(level.getServer(), m.get(), found.get(), offer, player);
            return;
        }
        found.ifPresent(t -> RoadGoods.INSTANCE.commodity(offer.getResult().getItem())
                .ifPresent(c -> {
                    t.take(c, 1);
                    if (t.caravan != null) CaravanRoads.sold(level.getServer(), t, c);
                    RoadsData.get(level.getServer()).setDirty();
                }));
    }

    /** A walker died. A player who killed it robbed it: the cargo spills and both towns remember. */
    static void fell(ServerLevel level, TravelerEntity e, DamageSource source) {
        MinecraftServer server = level.getServer();
        Optional<Traveler> found = find(server, e);
        List<UUID> group = FOLLOWERS.get(e.travelerId().orElse(null));
        if (found.isPresent() && group != null && group.remove(e.getUUID())) {
            // One of a group fell: the group is one fewer, and a killer is remembered for the harm.
            Traveler t = found.get();
            t.people = Math.max(1, t.people - 1);
            RoadsData.get(server).setDirty();
            if (source.getEntity() instanceof ServerPlayer killer) {
                SettlementData towns = SettlementData.get(server);
                towns.town(t.from).ifPresent(f -> feel(f.settlement, Characters.id(killer), Relationship.Event.HARMED));
                towns.setDirty();
            }
            return;
        }
        if (found.isPresent()) takeAway(level, found.get().id, null);
        WALKERS.remove(e.travelerId().orElse(null));
        if (found.isEmpty()) return;
        Traveler t = found.get();
        // Nobody dies of a break (#1720): what falls on someone who walked out, short of a player, they get away from.
        if (t.walker != null && !(source.getEntity() instanceof ServerPlayer)) return;
        t.status = Traveler.Status.ROBBED;
        if (t.role == Traveler.Role.REFUGEE) FolkHooks.slain(server, t.folk, t.from);
        RoadsData.get(server).setDirty();
        BlockPos at = e.blockPosition();
        ServerPlayer killer = source.getEntity() instanceof ServerPlayer p ? p : null;
        if (t.role == Traveler.Role.ENVOY) {   // the gift never comes (#1918)
            RealmEnvoys.fell(level, e, t, killer);
            return;
        }
        if (t.role == Traveler.Role.PEDDLER) {
            for (Map.Entry<String, Integer> c : t.cargo.entrySet()) {
                RoadGoods.INSTANCE.item(c.getKey()).ifPresent(item -> e.spawnAtLocation(new ItemStack(item, Math.min(MAX_DROP, c.getValue()))));
            }
        }
        if (t.caravan != null) CaravanRoads.lost(e, t); // the economy database loses the load too
        if (t.merchant != null) {
            MerchantCircuits.died(level, t, at, killer);
            if (killer == null) return;
        } else if (killer == null) {
            record(level, t.role == Traveler.Role.PEDDLER ? "peddler_lost" : "travelers_lost", at,
                    Map.of("from", t.fromName, "to", t.toName), List.of(), false);
            return;
        }
        SettlementData towns = SettlementData.get(server);
        Relationship.Event wrong = t.role == Traveler.Role.PEDDLER ? Relationship.Event.THEFT : Relationship.Event.HARMED;
        towns.town(t.from).ifPresent(f -> feel(f.settlement, Characters.id(killer), wrong));
        if (t.to != null) towns.town(t.to).ifPresent(f -> feel(f.settlement, Characters.id(killer), wrong));
        towns.setDirty();
        String kind = switch (t.role) {
            case PEDDLER -> "peddler_robbed";
            case REFUGEE -> "refugees_slain";
            case PILGRIM -> "pilgrims_slain";
            case ENVOY -> "envoy_robbed";
        };
        if (t.merchant == null) record(level, kind, at, Map.of("who", Characters.name(killer), "from", t.fromName,
                "to", t.toName, "count", String.valueOf(t.people)), List.of(killer.getUUID()), t.role != Traveler.Role.PEDDLER);
    }

    // --- helpers ---

    /** How many walk with a group traveler beyond its leader (0 for one walking alone). */
    static int followers(UUID traveler) {
        return FOLLOWERS.getOrDefault(traveler, List.of()).size();
    }

    static Optional<Traveler> find(MinecraftServer server, TravelerEntity e) {
        UUID id = e.travelerId().orElse(null);
        if (id == null) return Optional.empty();
        return RoadsData.get(server).travelers.stream().filter(t -> t.id.equals(id) && t.status == Traveler.Status.ON_ROAD)
                .findFirst();
    }

    static void feel(Settlement s, UUID player, Relationship.Event event) {
        for (Townsperson p : s.people) p.feel(player, event);
    }

    static void record(ServerLevel level, String kind, BlockPos at, Map<String, String> args, List<UUID> people,
                               boolean major) {
        ChronicleData.record(level, kind, at, args, people, major);
    }

    static String names(MinecraftServer server, List<UUID> players) {
        return players.stream().map(u -> {
            ServerPlayer p = Characters.awake(server, u);
            return p != null ? Characters.name(p) : "a stranger";
        }).collect(Collectors.joining(" and "));
    }

    /** Pays a player into their purse (Exile Core). */
    public static void giveCoins(ServerPlayer p, long copper) {
        com.cybersicilian.exile_core.purse.Purse.add(p, copper);
    }

    static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        if (id == null) return server.overworld();
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }
}
