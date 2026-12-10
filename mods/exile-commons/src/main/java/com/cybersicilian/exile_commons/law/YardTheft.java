package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownVehicles;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A town's yard carts and barrows are the town's (#1860, Commons {@code world/TownVehicles}). Pushing one about town is
 * helping; drawing it off the town's ground, or breaking it for the item, is {@link CrimeKind#THEFT} from the town,
 * worth the vehicle's item ({@link ShopValues#appraise}), seen by whoever sees the thief as a stolen item is
 * ({@link Theft#seen}), and the guards answer it as any theft. A vehicle drawn off is taken off the yard's books
 * ({@link TownVehicles#unyard}), so it is stolen once. A player's own cart carries no town and is never counted.
 *
 * <p>Cost: one look a second at what each online player draws (on foot or from the animal they ride); a broken
 * vehicle is judged when it leaves the level, against the last player who struck it.
 */
public final class YardTheft {
    /** How often drawn vehicles are checked against their town's ground, in ticks. */
    private static final int EVERY = 20;
    /** A vehicle destroyed this soon after a player's blow was broken by them. */
    private static final long BLOW_WINDOW = 100;

    /** The last player to strike a yard vehicle, and when. */
    private record Blow(UUID player, long tick) {}

    private static final Map<UUID, Blow> BLOWS = new HashMap<>();

    private YardTheft() {}

    static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(YardTheft::onAttack);
        NeoForge.EVENT_BUS.addListener(YardTheft::onLeave);
        NeoForge.EVENT_BUS.addListener(YardTheft::onTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> BLOWS.clear());
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(YardTheftGameTest.class));
    }

    private static void onAttack(AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) struck(e.getTarget(), p);
    }

    /** {@code p} struck {@code vehicle}: if it breaks soon after, they broke it. */
    static void struck(Entity vehicle, ServerPlayer p) {
        if (!NicheActs.real(p) || TownVehicles.townOf(vehicle).isEmpty()) return;
        BLOWS.put(vehicle.getUUID(), new Blow(p.getUUID(), p.serverLevel().getGameTime()));
    }

    private static void onLeave(EntityLeaveLevelEvent e) {
        Blow blow = BLOWS.remove(e.getEntity().getUUID());
        if (blow == null || !(e.getLevel() instanceof ServerLevel level)) return;
        Entity vehicle = e.getEntity();
        Entity.RemovalReason why = vehicle.getRemovalReason();
        if (why == null || !why.shouldDestroy() || level.getGameTime() - blow.tick() > BLOW_WINDOW) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(blow.player());
        if (p != null) steal(level, vehicle, p);
    }

    private static void onTick(ServerTickEvent.Post e) {
        if (!Vehicles.available() || e.getServer().getTickCount() % EVERY != 0) return;
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) {
            if (!NicheActs.real(p)) continue;
            Vehicles.drawing(p).ifPresent(v -> carriedOff(p.serverLevel(), v, p));
            Entity mount = p.getVehicle();
            if (mount != null) Vehicles.drawing(mount).ifPresent(v -> carriedOff(p.serverLevel(), v, p));
        }
    }

    /**
     * {@code p} draws {@code vehicle}: off its town's ground, it is stolen. True when that made it a theft; a player's own
     * cart, one already stolen, or one inside its town is nothing.
     */
    static boolean carriedOff(ServerLevel level, Entity vehicle, ServerPlayer p) {
        Optional<SettlementData.Town> town = town(level, vehicle);
        if (town.isEmpty() || town.get().contains(level, vehicle.blockPosition())) return false;
        steal(level, vehicle, p);
        TownVehicles.unyard(vehicle);
        return true;
    }

    private static Optional<SettlementData.Town> town(ServerLevel level, Entity vehicle) {
        return TownVehicles.townOf(vehicle).flatMap(SettlementData.get(level.getServer())::town);
    }

    /** One theft of {@code vehicle} from its town by {@code p}, at its worth, seen by whoever sees them now. */
    private static void steal(ServerLevel level, Entity vehicle, ServerPlayer p) {
        Optional<SettlementData.Town> town = town(level, vehicle);
        if (town.isEmpty()) return;
        long value = ShopValues.appraise(p, item(vehicle));
        Crime crime = Crime.of(CrimeKind.THEFT, Characters.id(p), town.get().settlement.id, value);
        Witnesses.report(level, vehicle.blockPosition(), crime, List.copyOf(Theft.seen(level, p, false)));
    }

    private static ItemStack item(Entity vehicle) {
        ItemStack pick = vehicle.getPickResult(); // null for an entity with no item
        return pick == null ? ItemStack.EMPTY : pick;
    }
}
