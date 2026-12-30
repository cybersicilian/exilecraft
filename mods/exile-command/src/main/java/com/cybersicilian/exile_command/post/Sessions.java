package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_command.CommandConfig;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.compat.CharterPlanning;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Who is looking out from which post, per player: one player's view changes nothing for anyone else. A session ends
 * when the player leaves the view, takes damage, dies, walks more than {@link #REACH} blocks from the post, the post
 * is broken, or they change dimension or log out. No order can be given without one: no key or item orders units
 * from first person. Several players can command from one post; a unit follows whoever ordered it last.
 */
public final class Sessions {
    public static final double REACH = 4;

    public record Session(ResourceKey<Level> dimension, BlockPos post, int range, @Nullable UUID charter) {
        public Session(ResourceKey<Level> dimension, BlockPos post, int range) {
            this(dimension, post, range, null);
        }

        public boolean planning() { return charter != null; }
    }

    private static final Map<UUID, Session> OPEN = new HashMap<>();

    private Sessions() {
    }

    public static void registerEvents(IEventBus bus) {
        bus.addListener(Sessions::onTick);
        bus.addListener((LivingIncomingDamageEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && OPEN.containsKey(p.getUUID())) end(p);
        });
        bus.addListener((LivingDeathEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) end(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> forget(e.getEntity().getUUID()));
        bus.addListener(com.cybersicilian.exile_command.net.Sync::onHurt);
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) end(p);
        });
    }

    /** Opens the player's view at this post. Any number of players may command from one post at once. */
    public static void open(ServerPlayer player, BlockPos post) {
        Session s = track(player.getUUID(), player.level().dimension(), post, CommandConfig.sightRange());
        PacketDistributor.sendToPlayer(player, new CommandNetwork.OpenView(post, s.range(), PostRules.territory(player.serverLevel(), post)));
        com.cybersicilian.exile_command.squad.SquadSync.send(player, s);
        com.cybersicilian.exile_command.net.Sync.defence(player, s);
    }

    /** A Charter can issue civic instructions. It never appears in the military commander's roster. */
    public static void plan(ServerPlayer player, BlockPos post, UUID town) {
        Session s = new Session(player.level().dimension(), post.immutable(), Math.min(CommandConfig.sightRange(), 48), town);
        if (!PostRules.commons() || !CharterPlanning.valid(player, s)) return;
        OPEN.put(player.getUUID(), s);
        PacketDistributor.sendToPlayer(player, new CommandNetwork.OpenView(post, s.range(),
                PostRules.territory(player.serverLevel(), post), true));
    }

    /** Only full command sessions are visible to orders, squads, alerts and skill awards. */
    public static Map<UUID, Session> open() {
        if (OPEN.values().stream().noneMatch(Session::planning)) return java.util.Collections.unmodifiableMap(OPEN);
        var posts = new HashMap<>(OPEN);
        posts.values().removeIf(Session::planning);
        return java.util.Collections.unmodifiableMap(posts);
    }

    /** Records a session, keyed by player and never by post. */
    public static Session track(UUID player, ResourceKey<Level> dimension, BlockPos post, int range) {
        Session s = new Session(dimension, post.immutable(), range);
        OPEN.put(player, s);
        return s;
    }

    @Nullable
    public static Session get(UUID player) {
        Session s = OPEN.get(player);
        return s == null || s.planning() ? null : s;
    }

    @Nullable
    public static Session get(ServerPlayer player) {
        Session s = get(player.getUUID());
        return s != null && s.dimension() == player.level().dimension() ? s : null;
    }

    /** Both desks see the same town. A Charter's authority is checked on every packet, even a read. */
    @Nullable
    public static Session civic(ServerPlayer player) {
        Session s = OPEN.get(player.getUUID());
        if (s == null || s.dimension() != player.level().dimension()) return null;
        return !s.planning() || PostRules.commons() && CharterPlanning.valid(player, s) ? s : null;
    }

    /** Ends the player's session and tells their client to close the view. */
    public static void end(ServerPlayer player) {
        if (OPEN.remove(player.getUUID()) != null) PacketDistributor.sendToPlayer(player, CommandNetwork.CloseView.INSTANCE);
    }

    /** The client left the view itself. */
    public static void left(ServerPlayer player) {
        forget(player.getUUID());
    }

    /**
     * Drops a session without telling the client. Orders are saved on the units, not the session, so they carry on
     * after the commander leaves the post.
     */
    public static void forget(UUID player) {
        OPEN.remove(player);
    }

    private static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (OPEN.isEmpty() || server.getTickCount() % 10 != 0) return;
        for (UUID id : List.copyOf(OPEN.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            Session s = OPEN.get(id);
            if (p == null) {
                OPEN.remove(id);
            } else if (civic(p) == null || !p.serverLevel().isLoaded(s.post())
                    || !s.planning() && !p.level().getBlockState(s.post()).is(CommandRegistries.COMMAND_POST.get())
                    || p.distanceToSqr(s.post().getCenter()) > (REACH + 1) * (REACH + 1)
                    || !PostRules.townStands(p.serverLevel(), s.post())) {
                end(p);
            }
        }
        if (!OPEN.isEmpty()) com.cybersicilian.exile_command.net.Sync.tick(server, java.util.Collections.unmodifiableMap(OPEN), server.getTickCount());
    }
}
