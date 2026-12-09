package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.raids.RaidLairs;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.roads.RoadLinks;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Outriders in the world (#2185, rules in {@link Outriders}): while an invasion that sends them is unlocked and neither
 * heralded nor under way, a watched town may get one a day. It appears {@link Outriders#ROAD_OUT} blocks down one of the
 * town's roads (its built route where it has one), walks in to look the town over, then walks out to its camp on the
 * same bearing. Killed, reported or tailed home, its end moves the town's {@link OutriderData}; a tailed one builds its
 * camp where the follower can see it, and the camp goes on the follower's atlas.
 *
 * <p>Riders are this session's only: one saved with a chunk is refused on load. The entity is the force's own raider
 * (a pillager for the Hollowed), on foot: a stand-in until the Hollowed have their own scout and mount.
 */
public final class OutriderManager {
    /** The persistent-data tag that marks an outrider (its value: the ride's id). */
    public static final String TAG = "exile_legends_outrider";
    private static final int CHECK_TICKS = 40;
    private static final int SEND_TICKS = 400;
    private static final int STRIDE = 20;
    private static final double SPEED = 1.25;
    /** Wilderness's record of a player's found places (its {@code LandmarkDiscovery.KEY}): the atlas letters them. */
    private static final String LANDMARKS = "exile_wilderness:landmarks";
    private static final Random RNG = new Random();
    /** Live rides: the outrider's entity id to its ride. */
    private static final Map<UUID, Ride> RIDES = new HashMap<>();

    private static final class Ride {
        final String invasion;
        final UUID town;
        final String dimension;
        final BlockPos home;
        final BlockPos camp;
        final double bearing;
        boolean seen;
        int checks;
        int watched;

        Ride(String invasion, UUID town, String dimension, BlockPos home, BlockPos camp, double bearing) {
            this.invasion = invasion;
            this.town = town;
            this.dimension = dimension;
            this.home = home;
            this.camp = camp;
            this.bearing = bearing;
        }
    }

    private OutriderManager() {
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 13) return;
        long day = ChronicleData.day(server);
        ride(server, day);
        if (server.getTickCount() % SEND_TICKS == 13) send(server, day);
    }

    // --- sending ---

    private static void send(MinecraftServer server, long day) {
        InvasionData inv = InvasionData.get(server);
        if (inv.herald != null || inv.active != null) return;
        OutriderData data = OutriderData.get(server);
        for (Map.Entry<String, String> rider : Outriders.RIDERS.entrySet()) {
            Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(rider.getKey());
            if (def.isEmpty() || !InvasionManager.unlocked(server, def.get()) || !InvasionManager.rested(inv, def.get(), day)) continue;
            for (SettlementData.Town t : SettlementData.get(server).towns()) {
                if (t.settlement.tier.ordinal() < def.get().minTier() || riding(def.get().id(), t.settlement.id)) continue;
                ServerLevel level = RaidManager.level(server, t.dimension);
                if (level == null || InvasionManager.watchers(level, t.center).isEmpty()) continue;
                OutriderData.Word w = data.word(def.get().id(), t.settlement.id);
                if (w.lastDay == day) continue;
                w.lastDay = day; // one roll a day, sent or not
                data.setDirty();
                if (RNG.nextDouble() < Outriders.DAILY_CHANCE) spawn(level, def.get().id(), rider.getValue(), t);
            }
        }
    }

    private static boolean riding(String invasion, UUID town) {
        return RIDES.values().stream().anyMatch(r -> r.invasion.equals(invasion) && r.town.equals(town));
    }

    /** Puts an outrider on one of the town's roads, bound for its centre; null if it couldn't stand there. */
    static Mob spawn(ServerLevel level, String invasion, String entity, SettlementData.Town town) {
        BlockPos c = town.center;
        double[] at = roadPoint(level.getServer(), town).orElseGet(() -> {
            double a = RNG.nextDouble() * Math.PI * 2;
            return new double[]{c.getX() + Math.cos(a) * Outriders.ROAD_OUT, c.getZ() + Math.sin(a) * Outriders.ROAD_OUT};
        });
        double bearing = Math.atan2(at[1] - c.getZ(), at[0] - c.getX());
        BlockPos start = InvasionSpawner.surface(level, BlockPos.containing(at[0], c.getY(), at[1]));
        if (!level.isPositionEntityTicking(start)) return null;
        Optional<EntityType<?>> type = EntityType.byString(entity);
        if (type.isEmpty() || !(type.get().create(level) instanceof Mob m)) return null;
        m.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, (float) Math.toDegrees(bearing) + 90F, 0F);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(start), MobSpawnType.EVENT, null);
        for (EquipmentSlot slot : EquipmentSlot.values()) m.setDropChance(slot, 0F);
        m.targetSelector.removeAllGoals(g -> true); // a scout looks and leaves; it picks no fights
        m.setCustomName(Component.translatable("exile_legends.outrider.name"));
        m.setPersistenceRequired();
        UUID id = UUID.randomUUID();
        m.getPersistentData().putUUID(TAG, id);
        BlockPos camp = BlockPos.containing(c.getX() + Math.cos(bearing) * Outriders.CAMP_OUT, c.getY(),
                c.getZ() + Math.sin(bearing) * Outriders.CAMP_OUT);
        RIDES.put(m.getUUID(), new Ride(invasion, town.settlement.id, town.dimension, c, camp, bearing));
        if (!level.addFreshEntity(m)) {
            RIDES.remove(m.getUUID());
            return null;
        }
        return m;
    }

    /** A point {@link Outriders#ROAD_OUT} blocks down one of the town's roads, at random among its links. */
    private static Optional<double[]> roadPoint(MinecraftServer server, SettlementData.Town town) {
        SettlementData towns = SettlementData.get(server);
        List<double[]> out = new ArrayList<>();
        for (Transport.Link link : towns.links()) {
            UUID other = link.a.equals(town.settlement.id) ? link.b : link.b.equals(town.settlement.id) ? link.a : null;
            if (other == null) continue;
            Route route = RoadLinks.route(towns, town.settlement.id, other);
            if (route != null && route.length() > 0) {
                out.add(route.at(Math.min(0.9, Outriders.ROAD_OUT / route.length())));
                continue;
            }
            towns.town(other).ifPresent(o -> {
                double dx = o.center.getX() - town.center.getX(), dz = o.center.getZ() - town.center.getZ();
                double d = Math.max(1, Math.hypot(dx, dz)), f = Math.min(0.9, Outriders.ROAD_OUT / d);
                out.add(new double[]{town.center.getX() + dx * f, town.center.getZ() + dz * f});
            });
        }
        return out.isEmpty() ? Optional.empty() : Optional.of(out.get(RNG.nextInt(out.size())));
    }

    // --- riding ---

    private static void ride(MinecraftServer server, long day) {
        for (Map.Entry<UUID, Ride> e : List.copyOf(RIDES.entrySet())) {
            Ride r = e.getValue();
            ServerLevel level = RaidManager.level(server, r.dimension);
            Entity ent = level == null ? null : level.getEntity(e.getKey());
            if (!(ent instanceof Mob m) || !m.isAlive()) {
                // Gone with its chunk: once it has seen the town, it is taken to have got home.
                RIDES.remove(e.getKey());
                if (level != null && r.seen) end(level, r, Outriders.Outcome.REPORTED, day, List.of());
                continue;
            }
            if (level.getNearestPlayer(m, RaidManager.WATCH_RANGE) == null) {
                RIDES.remove(e.getKey());
                m.discard();
                if (r.seen) end(level, r, Outriders.Outcome.REPORTED, day, List.of());
                continue;
            }
            m.setTarget(null);
            if (!r.seen) {
                if (m.distanceToSqr(Vec3.atBottomCenterOf(r.home)) <= Outriders.SEEN_AT * Outriders.SEEN_AT) r.seen = true;
                else stride(level, m, r.home);
                continue;
            }
            List<ServerPlayer> tail = followers(level, m);
            r.checks++;
            if (!tail.isEmpty()) r.watched++;
            double dx = m.getX() - (r.camp.getX() + 0.5), dz = m.getZ() - (r.camp.getZ() + 0.5);
            if (dx * dx + dz * dz <= Outriders.HOME_AT * Outriders.HOME_AT) {
                RIDES.remove(e.getKey());
                m.discard();
                boolean tailed = Outriders.tailed(r.watched, r.checks) && !tail.isEmpty();
                end(level, r, tailed ? Outriders.Outcome.TAILED : Outriders.Outcome.REPORTED, day, tail);
            } else {
                stride(level, m, r.camp);
            }
        }
    }

    /** With no path under way, walks a stride toward {@code goal} (mobs path only so far at once). */
    private static void stride(ServerLevel level, Mob m, BlockPos goal) {
        if (!m.getNavigation().isDone()) return;
        double dx = goal.getX() + 0.5 - m.getX(), dz = goal.getZ() + 0.5 - m.getZ();
        double d = Math.hypot(dx, dz);
        if (d < 1) return;
        double f = Math.min(STRIDE, d) / d;
        BlockPos to = InvasionSpawner.surface(level, BlockPos.containing(m.getX() + dx * f, m.getY(), m.getZ() + dz * f));
        m.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, SPEED);
    }

    private static List<ServerPlayer> followers(ServerLevel level, Mob m) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && p.distanceToSqr(m) <= Outriders.TAIL_RANGE * Outriders.TAIL_RANGE) out.add(p);
        }
        return out;
    }

    /** An outrider's end: the town's word moves, the Chronicle has it, and a tailed one shows its camp. */
    private static void end(ServerLevel level, Ride r, Outriders.Outcome outcome, long day, List<ServerPlayer> tail) {
        OutriderData.get(level.getServer()).end(r.invasion, r.town, outcome, day, r.bearing);
        String town = SettlementData.get(level.getServer()).town(r.town).map(t -> t.settlement.name).orElse("?");
        String force = InvasionDefinitions.INSTANCE.get(r.invasion).map(InvasionDefinition::name).orElse(r.invasion);
        Map<String, String> args = Map.of("invasion", force, "town", town);
        List<UUID> people = tail.stream().map(Entity::getUUID).toList();
        switch (outcome) {
            case SLAIN -> ChronicleData.record(level, "outrider_slain", r.home, args, people, false);
            case REPORTED -> ChronicleData.record(level, "outrider_reported", r.home, args, List.of(), false);
            case TAILED -> {
                BlockPos at = InvasionSpawner.surface(level, r.camp);
                RaidLairs.camp(level, at);
                for (ServerPlayer p : tail) mark(p, r, at);
                ChronicleData.record(level, "outrider_tailed", at, args, people, false);
            }
        }
    }

    /** Puts the camp in the player's found places, which Wilderness letters on their atlas (soft: no Wilderness types). */
    private static void mark(ServerPlayer p, Ride r, BlockPos at) {
        CompoundTag all = p.getPersistentData().getCompound(LANDMARKS);
        CompoundTag entry = new CompoundTag();
        entry.putString("name", "Outrider camp"); // a place name, plain like the rest (a server has no mod lang)
        entry.putString("kind", "exile_legends:outrider_camp");
        entry.putInt("x", at.getX());
        entry.putInt("y", at.getY());
        entry.putInt("z", at.getZ());
        entry.putLong("day", p.level().getDayTime() / 24000L);
        if (!"minecraft:overworld".equals(r.dimension)) entry.putString("dim", r.dimension);
        all.put("outrider_camp@" + r.invasion + "@" + r.town, entry);
        p.getPersistentData().put(LANDMARKS, all);
    }

    // --- events ---

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        Ride r = RIDES.remove(event.getEntity().getUUID());
        if (r == null) return;
        List<ServerPlayer> by = event.getSource().getEntity() instanceof ServerPlayer p ? List.of(p) : List.of();
        end(level, r, Outriders.Outcome.SLAIN, ChronicleData.day(level.getServer()), by);
    }

    /** An outrider saved with a chunk (its ride is over) never comes back. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity().getPersistentData().hasUUID(TAG) && !RIDES.containsKey(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }

    public static void onStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        RIDES.clear();
    }
}
