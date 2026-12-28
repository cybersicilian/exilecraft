package com.cybersicilian.exile_core.net;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server thread only. The authenticated sender supplies identity, never the payload. */
public final class TrialInbox {
    private TrialInbox() {}
    private static final History HISTORY = new History();
    static final class Visit {
        TrialSample last;
        long at, layers, spares, meshes;
        int samples, gaps;
        void accept(long now, TrialSample s) {
            gaps += s.sequence() - (last == null ? 0 : last.sequence()) - 1;
            at = now;
            last = s;
            samples++;
            layers += s.layers();
            spares += s.spares();
            meshes += s.meshes();
        }
    }

    static final class History {
        final LinkedHashMap<UUID,Visit> recent = new LinkedHashMap<>();
        void expire(long now) { recent.values().removeIf(v -> now-v.at >= 3600_000_000_000L); }
        boolean accept(UUID id, long now, TrialSample s) {
            expire(now);
            Visit v = recent.get(id);
            if (v != null && now-v.at < 2_000_000_000L) return false;
            if (!s.valid()) return false;
            if (v == null || v.last.session() != s.session()) v = new Visit();
            else if (s.sequence() <= v.last.sequence() || s.elapsed() < v.last.elapsed()
                    || s.visit() < v.last.visit() || !v.last.build().equals(s.build())) return false;
            v.accept(now,s);
            recent.putLast(id,v);
            if (recent.size() > 16) recent.pollFirstEntry();
            return true;
        }
    }

    public static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToServer(TrialSample.TYPE, TrialSample.CODEC, (s,ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    var server = player.getServer();
                    if (server == null || !server.isDedicatedServer() || !server.usesAuthentication()
                            || server.getPlayerList().getPlayer(player.getUUID()) != player
                            || player.connection == null || !player.connection.getConnection().isEncrypted()) return;
                    if (HISTORY.accept(player.getUUID(),System.nanoTime(),s))
                        ExileCore.LOGGER.info("Windows playtest {}",s.summary());
                })));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> HISTORY.recent.clear());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher()
                .register(Commands.literal("perfwatch").requires(source -> source.hasPermission(4))
                .executes(ctx -> {
                    long now = System.nanoTime();
                    HISTORY.expire(now);
                    var users = ctx.getSource().getServer().getPlayerList();
                    if (HISTORY.recent.isEmpty())
                        ctx.getSource().sendSuccess(() -> Component.literal("No Windows playtest samples in the past hour."),false);
                    HISTORY.recent.reversed().forEach((id,v) -> {
                        var player = users.getPlayer(id);
                        String name = player == null ? "Offline" : player.getGameProfile().getName();
                        String text = name + " · " + ((now-v.at)/1_000_000_000L) + "s ago · " + v.last.summary()
                                + " · received=" + v.samples + " gaps=" + v.gaps + " · total bytes layers/spares/mesh "
                                + v.layers + "/" + v.spares + "/" + v.meshes;
                        ctx.getSource().sendSuccess(() -> Component.literal(text),false);
                    });
                    return HISTORY.recent.size();
                })));
    }
}
