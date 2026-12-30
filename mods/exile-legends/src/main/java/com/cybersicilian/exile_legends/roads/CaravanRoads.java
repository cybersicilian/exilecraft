package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.Caravans;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The economy database's caravans as people on the road (#2212, docs/townsfolk-and-merchants.md § Caravans). Commons'
 * {@link Caravans} knows the caravans on the move; when one's place on its town road (its progress by the clock) is
 * within {@link RoadsManager#SPAWN_RANGE} of a player, it becomes a {@link Traveler}: a peddler marked with its row id
 * ({@link Traveler#caravan}), so {@link RoadsManager} walks it, spawns its walker and settles it like any other. Here
 * are only the differences: the walker is a carter drawing a cart, the database delivers the cargo (an arrival only
 * thanks the escorts), and what a player takes off the cart, by trade or by robbery, is sent back as a loss.
 */
final class CaravanRoads {
    /** Most caravans on the road as travelers at once; the rest stay rows. */
    static final int MAX_ON_ROAD = 8;
    /** Marks a carter's cart, and (with the traveler's id after it) whose it is. */
    static final String CART = "exile_legends.caravan_cart";
    private static final int CHECK_TICKS = 100;
    /** Caravans already met and finished this session (arrived early, robbed): not put on the road again. */
    private static final Set<Long> DONE = new HashSet<>();

    private CaravanRoads() {
    }

    /** Every five seconds, before the roads walk: caravans near a player come onto the road. */
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 3) return;
        List<Caravans.Caravan> moving = Caravans.moving();
        Set<Long> ids = new HashSet<>();
        moving.forEach(c -> ids.add(c.id()));
        DONE.retainAll(ids);
        if (moving.isEmpty()) return;
        RoadsData data = RoadsData.get(server);
        Set<Long> have = new HashSet<>();
        data.travelers.stream().filter(t -> t.caravan != null).forEach(t -> have.add(t.caravan));
        SettlementData towns = SettlementData.get(server);
        long tick = server.overworld().getDayTime();
        double now = RoadsManager.now(server);
        for (Caravans.Caravan c : moving) {
            if (have.size() >= MAX_ON_ROAD) break;
            if (have.contains(c.id()) || DONE.contains(c.id()) || c.cargo() < 1 || !c.onTheRoad(tick)) continue;
            if (Caravans.link(towns, c).isEmpty()) continue;
            Optional<Leg> leg = leg(towns, c);
            if (leg.isEmpty() || !nearPlayer(server, leg.get(), now)) continue;
            data.travelers.add(leg.get().traveler(c));
            have.add(c.id());
        }
    }

    /**
     * A caravan's road between its two towns, market to market (#2464), before it is anyone on it: the proximity check
     * reads its point by the clock ({@link Traveler#at}) and only a caravan near a player is built as a
     * {@link Traveler} (#2872). Most caravans are far from everyone, so most checks build nothing.
     */
    private record Leg(SettlementData.Town a, SettlementData.Town b, @javax.annotation.Nullable Route route,
                       double departDay, double travelDays) {
        double[] at(double now) {
            return Traveler.at(route, a.square().getX(), a.square().getZ(), b.square().getX(), b.square().getZ(),
                    Traveler.progress(departDay, travelDays, now));
        }

        /** The carter for the caravan, at the same place the check found. */
        Traveler traveler(Caravans.Caravan c) {
            Traveler t = new Traveler(new UUID(0x636172617661L, c.id()), Traveler.Role.PEDDLER, c.from(), c.to(),
                    a.settlement.name, b.settlement.name, a.dimension, a.square().getX(), a.square().getZ(),
                    b.square().getX(), b.square().getZ(), departDay, travelDays);
            t.caravan = c.id();
            t.people = 1;
            t.cargo.put(c.good(), (int) Math.floor(c.cargo()));
            t.route = route;
            return t;
        }
    }

    /** The caravan's road, or empty when either town is gone or they are worlds apart. */
    private static Optional<Leg> leg(SettlementData towns, Caravans.Caravan c) {
        Optional<SettlementData.Town> from = towns.town(c.from()), to = towns.town(c.to());
        if (from.isEmpty() || to.isEmpty() || !from.get().dimension.equals(to.get().dimension)) return Optional.empty();
        return Optional.of(new Leg(from.get(), to.get(), RoadLinks.route(towns, c.from(), c.to()),
                c.leftAt() / 24000.0, (c.arrives() - c.leftAt()) / 24000.0));
    }

    private static boolean nearPlayer(MinecraftServer server, Leg leg, double now) {
        ServerLevel level = RoadsManager.level(server, leg.a().dimension);
        if (level == null) return false;
        double[] at = leg.at(now);
        double x = at[0], z = at[1], r = RoadsManager.SPAWN_RANGE;
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (!p.isSpectator() && dx * dx + dz * dz <= r * r) return true;
        }
        return false;
    }

    /** A cart saved with a chunk never joins the world again: it lives only as long as its carter. */
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity().getTags().contains(CART)) event.setCanceled(true);
    }

    /**
     * The carter put on the road: named for their town, and drawing a supply cart behind them (a hand cart if a person
     * may not draw that one). With no vehicle mod they walk without one.
     */
    static void dress(ServerLevel level, TravelerEntity e, Traveler t) {
        e.setCustomName(Component.translatable("entity.exile_legends.carter.named", t.fromName));
        if (t.cargoUnits()>0) PackTrain.accompany(level,e);
        Vehicles.accustom(e);
        Vec3 behind = e.position().subtract(e.getLookAngle().multiply(2.5, 0, 2.5));
        for (VehicleKind kind : List.of(VehicleKind.SUPPLY_CART, VehicleKind.HAND_CART)) {
            Optional<Entity> cart = Vehicles.park(level, kind, WoodType.OAK, behind, e.getYRot());
            if (cart.isEmpty()) continue;
            cart.get().addTag(CART); // after it joins: a tagged cart joining from a chunk save is refused
            cart.get().addTag(CART + "." + t.id);
            if (Vehicles.hitch(cart.get(), e)) return;
            cart.get().discard();
        }
    }

    /** Takes a carter's cart off the road with them. */
    static void dropCart(Entity carter, UUID traveler) {
        if (carter instanceof TravelerEntity lead) PackTrain.crew(lead).forEach(Entity::discard);
        String mine = CART + "." + traveler;
        carter.level().getEntities(carter, carter.getBoundingBox().inflate(8), x -> x.getTags().contains(mine))
                .forEach(Entity::discard);
    }

    /** A player spoke to a carter: where they haul what. False for any other walker. */
    static boolean talk(TravelerEntity e, Traveler t) {
        if (t.caravan == null) return false;
        String good = t.cargo.keySet().stream().findFirst().orElse("goods");
        Component what = RoadGoods.INSTANCE.item(good).<Component>map(Item::getDescription).orElse(Component.literal(good));
        Cue.say(e, Component.translatable("message.exile_legends.carter.talk", t.fromName, t.toName, what));
        return true;
    }

    /** Came in: the database delivers the cargo; both towns remember who walked the road with it. */
    static Optional<Traveler> arrived(MinecraftServer server, Traveler t, List<UUID> escorts) {
        DONE.add(t.caravan);
        if (escorts.isEmpty()) return Optional.empty();
        SettlementData towns = SettlementData.get(server);
        for (UUID p : escorts) {
            towns.town(t.to).ifPresent(to -> RoadsManager.feel(to.settlement, p, Relationship.Event.DEFENDED_TOWN));
            towns.town(t.from).ifPresent(f -> RoadsManager.feel(f.settlement, p, Relationship.Event.LIKED_GIFT));
        }
        towns.setDirty();
        ServerLevel level = RoadsManager.level(server, t.dimension);
        if (level != null) {
            BlockPos at = BlockPos.containing(t.toX, level.getSeaLevel(), t.toZ);
            RoadsManager.record(level, "peddler_escorted", at,
                    Map.of("from", t.fromName, "to", t.toName, "who", RoadsManager.names(server, escorts)), escorts, false);
        }
        return Optional.empty();
    }

    /** The carter fell: the whole load is lost on the road, and their cart goes with them. */
    static void lost(TravelerEntity e, Traveler t) {
        double load = Caravans.find(t.caravan).map(Caravans.Caravan::cargo).orElse((double) t.cargoUnits());
        Caravans.lost(t.caravan, load);
        DONE.add(t.caravan);
        dropCart(e, t.id);
    }

    /**
     * A player bought a piece off the cart: it is lost to the town it was bound for, which paid for it when it left,
     * so that town takes the price (the carter's price, its home town's; the economy link sends both on).
     */
    static void sold(MinecraftServer server, Traveler t, String commodity) {
        Caravans.lost(t.caravan, 1);
        Optional<Commodity> good = DailyTick.goods.get(commodity);
        if (good.isEmpty()) return;
        SettlementData towns = SettlementData.get(server);
        long price = towns.town(t.from).map(f -> f.settlement.market.price(good.get(), f.settlement.target(good.get())))
                .orElse(good.get().baseValue());
        towns.town(t.to).ifPresent(to -> to.settlement.market.addTreasury(price));
        towns.setDirty();
    }
}
