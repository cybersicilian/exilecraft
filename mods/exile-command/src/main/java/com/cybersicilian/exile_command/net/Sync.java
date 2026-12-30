package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.order.Sight;
import com.cybersicilian.exile_command.post.Planning;
import com.cybersicilian.exile_command.post.Readout;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.Repairs;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.squad.SquadSync;
import com.cybersicilian.exile_command.squad.SquadTowns;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Keeps each open view current: the units it can see (every 10 ticks), the town line, squads, planned spots and the
 * defence readout (every 40), and an alert when a unit in sight is hurt (at most once per unit every {@link #ALERT_TICKS}). Only open sessions
 * cost anything.
 */
public final class Sync {
    static final int TOWN_EVERY = 40, ALERT_TICKS = 60, MAX_UNITS = 512, MAX_LACKING = 8;
    /** Per commander, per unit: the game time of the last alert. */
    private static final Map<UUID, Map<Integer, Long>> ALERTED = new HashMap<>();

    private Sync() {
    }

    /** Called from {@code Sessions} every 10 ticks while any view is open. */
    public static void tick(MinecraftServer server, Map<UUID, Sessions.Session> open, int tickCount) {
        ALERTED.keySet().retainAll(open.keySet());
        // The entity query over a post's whole range is most of a sync's cost (#467): one per post, shared by its commanders.
        Map<Sessions.Session, List<PathfinderMob>> around = new HashMap<>();
        Map<Sessions.Session, CommandNetwork.Town> towns = new HashMap<>(); // the town line doesn't depend on who asks
        Map<Sessions.Session, CommandNetwork.SquadList> squads = new HashMap<>(); // nor do the town's squads
        Map<Sessions.Session, CommandNetwork.PlanSpots> plans = new HashMap<>(); // nor what is planned round the post
        Map<Sessions.Session, DefenceView> defence = new HashMap<>(); // nor the town's alarm and prep list
        Map<Sessions.Session, TownView> townViews = new HashMap<>(); // nor its stations, rooms and figures (#2440)
        Map<Sessions.Session, DistrictNetwork.Book> districts = new HashMap<>(); // nor its districts (#2442)
        open.forEach((id, s) -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || p.level().dimension() != s.dimension()) return;
            ServerLevel level = p.serverLevel();
            List<UnitState> units = new ArrayList<>();
            List<PathfinderMob> near = around.computeIfAbsent(s, k -> units(level, k)); // sessions are equal by post
            for (PathfinderMob m : inSight(level, p, s, near)) {
                if (units.size() >= MAX_UNITS) break;
                units.add(UnitState.of(m.getId(), Roles.role(m), Roles.task(m), m.getHealth(), m.getMaxHealth(),
                        m.hasData(CommandRegistries.ORDER) ? Optional.of(m.getData(CommandRegistries.ORDER)) : Optional.empty(),
                        Roles.station(m)));
            }
            PacketDistributor.sendToPlayer(p, new CommandNetwork.Units(units));
            if (tickCount % TOWN_EVERY == 0) {
                PacketDistributor.sendToPlayer(p, towns.computeIfAbsent(s, k -> new CommandNetwork.Town(
                        Repairs.pending(level, k.post(), k.range()), Repairs.planned(level, k.post(), k.range()),
                        top(Repairs.missing(level, k.post(), k.range())), Planning.palette(level, k.post()))));
                PacketDistributor.sendToPlayer(p, plans.computeIfAbsent(s, k -> new CommandNetwork.PlanSpots(
                        Planning.spots(level, k.post(), k.range()))));
                PacketDistributor.sendToPlayer(p, districts.computeIfAbsent(s, k -> DistrictNetwork.list(level, k.post())));
                if (!s.planning()) {
                    PacketDistributor.sendToPlayer(p, squads.computeIfAbsent(s, k -> SquadSync.list(level, SquadTowns.key(level, k.post()))));
                    PacketDistributor.sendToPlayer(p, defence.computeIfAbsent(s, k -> Readout.view(level, k, near)).forCommander(level, p.getUUID()));
                }
                PacketDistributor.sendToPlayer(p, townViews.computeIfAbsent(s, k -> com.cybersicilian.exile_command.post.TownReadout.view(level, k, near)));
            }
        });
    }

    /** The readout for one commander who has just opened the view. */
    public static void defence(ServerPlayer p, Sessions.Session s) {
        List<PathfinderMob> near = units(p.serverLevel(), s);
        PacketDistributor.sendToPlayer(p, Readout.view(p.serverLevel(), s, near).forCommander(p.serverLevel(), p.getUUID()));
        PacketDistributor.sendToPlayer(p, com.cybersicilian.exile_command.post.TownReadout.view(p.serverLevel(), s, near));
    }

    /** The town's alarm or rally moved (#1922): every open view over that town gets its readout now. */
    public static void defence(ServerLevel level, UUID town) {
        Map<Sessions.Session, DefenceView> made = new HashMap<>();
        Sessions.open().forEach((id, s) -> {
            if (s.dimension() != level.dimension() || !SquadTowns.key(level, s.post()).equals(town)) return;
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null) {
                PacketDistributor.sendToPlayer(p, made.computeIfAbsent(s, k -> Readout.view(level, k, units(level, k))).forCommander(level, id));
            }
        });
    }

    /** A hurt unit alerts every commander whose post sees it. */
    public static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof PathfinderMob m) || !(m.level() instanceof ServerLevel level)) return;
        if (!Roles.unit(m) || Sessions.open().isEmpty()) return;
        long now = level.getGameTime();
        Sessions.open().forEach((id, s) -> {
            if (s.dimension() != level.dimension()) return;
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p == null || !Sight.commandable(m, p) || !PostRules.lookout(level, p, s.post(), s.range()).sees(level, m)) return;
            Map<Integer, Long> last = ALERTED.computeIfAbsent(id, k -> new HashMap<>());
            Long at = last.get(m.getId());
            if (at != null && now - at < ALERT_TICKS) return;
            last.put(m.getId(), now);
            PacketDistributor.sendToPlayer(p, new CommandNetwork.Alert(m.getId()));
        });
    }

    /** Every live commandable mob within the post's range box, for anyone. */
    static List<PathfinderMob> units(ServerLevel level, Sessions.Session s) {
        return level.getEntitiesOfClass(PathfinderMob.class, new AABB(s.post()).inflate(s.range()),
                e -> e.isAlive() && Roles.unit(e));
    }

    static List<PathfinderMob> inSight(ServerLevel level, ServerPlayer p, Sessions.Session s) {
        return inSight(level, p, s, units(level, s));
    }

    /** Of {@code near}, those this commander may order and the post's lookout sees. */
    static List<PathfinderMob> inSight(ServerLevel level, ServerPlayer p, Sessions.Session s, List<PathfinderMob> near) {
        Lookout look = PostRules.lookout(level, p, s.post(), s.range());
        List<PathfinderMob> out = new ArrayList<>();
        for (PathfinderMob e : near) if (Sight.commandable(e, p) && look.sees(level, e)) out.add(e);
        return out;
    }

    /** The {@link #MAX_LACKING} items lacked most, most first. */
    private static Map<ResourceLocation, Integer> top(Map<ResourceLocation, Integer> lacking) {
        Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
        lacking.entrySet().stream().sorted(Map.Entry.<ResourceLocation, Integer>comparingByValue().reversed())
                .limit(MAX_LACKING).forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }
}
