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
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_legends.realm.RealmStory;
import com.cybersicilian.exile_legends.story.StoryData;
import com.cybersicilian.exile_legends.story.StoryPlaces;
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
 * A player house's own gift (the Council Map Folio, {@code RealmOrders.gift}) has no envoy: the player handed it
 * over. No coin is made: what spills from a robbed envoy is taken out of the receiving court's town, which never
 * had it, or the giving one's where no town stands there.
 */
public final class RealmEnvoys {
    /** Most envoys on the roads at once. */
    static final int MOST = 3;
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

    /** Puts an envoy on the road from one house's court to another's; false when it cannot walk there. */
    static boolean plan(MinecraftServer server, StoryWorld now, HouseId from, HouseId to, long copper) {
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
        data.travelers.add(t);
        data.setDirty();
        RoadsManager.record(server.overworld(), "envoy_left", start.get().pin(server.overworld()),
                Map.of("from", fromName, "to", toName), List.of(), false);
        return true;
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
        spill(server, e, t);
        never(server, t);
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
        if (from < 0 || to < 0) return;
        ExileServices.sim().deed("envoy:" + t.id, new Gift(new HouseId(from), new HouseId(to), -Math.max(1, t.purse)));
    }

    /**
     * The purse on the ground, as beads. It is taken from the receiving court's town, which was reckoned to have it,
     * or from the giving one's where no town stands there; with neither, or an empty treasury, nothing spills.
     */
    private static void spill(MinecraftServer server, TravelerEntity e, Traveler t) {
        Optional<SettlementData.Town> town = town(server, t.to).or(() -> town(server, t.from));
        if (town.isEmpty() || t.purse <= 0) return;
        long take = Math.min(t.purse, Math.max(0, town.get().settlement.market.treasury()));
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
        town.get().settlement.market.addTreasury(-spilt);
        SettlementData.get(server).setDirty();
    }
}
