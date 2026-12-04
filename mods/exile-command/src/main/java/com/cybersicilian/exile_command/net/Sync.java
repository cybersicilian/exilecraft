package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.order.Sight;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.Repairs;
import com.cybersicilian.exile_command.role.Roles;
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
 * Keeps each open view current: the units it can see (every 10 ticks), the town line (every 40), and an alert when
 * a unit in sight is hurt (at most once per unit every {@link #ALERT_TICKS}). Only open sessions cost anything.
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
        open.forEach((id, s) -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || p.level().dimension() != s.dimension()) return;
            ServerLevel level = p.serverLevel();
            List<UnitState> units = new ArrayList<>();
            for (PathfinderMob m : inSight(level, p, s)) {
                if (units.size() >= MAX_UNITS) break;
                units.add(UnitState.of(m.getId(), Roles.role(m), Roles.task(m), m.getHealth(), m.getMaxHealth(),
                        m.hasData(CommandRegistries.ORDER) ? Optional.of(m.getData(CommandRegistries.ORDER)) : Optional.empty()));
            }
            PacketDistributor.sendToPlayer(p, new CommandNetwork.Units(units));
            if (tickCount % TOWN_EVERY == 0) {
                PacketDistributor.sendToPlayer(p, new CommandNetwork.Town(Repairs.pending(level, s.post(), s.range()),
                        top(Repairs.missing(level, s.post(), s.range()))));
            }
        });
    }

    /** A hurt unit alerts every commander whose post sees it. */
    public static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof PathfinderMob m) || !(m.level() instanceof ServerLevel level)) return;
        if (!m.getType().is(CommandRegistries.COMMANDABLE) || Sessions.open().isEmpty()) return;
        long now = level.getGameTime();
        Sessions.open().forEach((id, s) -> {
            if (s.dimension() != level.dimension()) return;
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p == null || !Sight.commandable(m, p) || !Sight.sees(level, Sight.viewpoint(p, s.post()), s.range(), m)) return;
            Map<Integer, Long> last = ALERTED.computeIfAbsent(id, k -> new HashMap<>());
            Long at = last.get(m.getId());
            if (at != null && now - at < ALERT_TICKS) return;
            last.put(m.getId(), now);
            PacketDistributor.sendToPlayer(p, new CommandNetwork.Alert(m.getId()));
        });
    }

    static List<PathfinderMob> inSight(ServerLevel level, ServerPlayer p, Sessions.Session s) {
        Vec3 eye = Sight.viewpoint(p, s.post());
        return level.getEntitiesOfClass(PathfinderMob.class, new AABB(s.post()).inflate(s.range()),
                e -> Sight.commandable(e, p) && Sight.sees(level, eye, s.range(), e));
    }

    /** The {@link #MAX_LACKING} items lacked most, most first. */
    private static Map<ResourceLocation, Integer> top(Map<ResourceLocation, Integer> lacking) {
        Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
        lacking.entrySet().stream().sorted(Map.Entry.<ResourceLocation, Integer>comparingByValue().reversed())
                .limit(MAX_LACKING).forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }
}
