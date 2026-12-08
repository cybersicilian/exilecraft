package com.cybersicilian.exile_core.ui.board;

import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.ui.board.BoardPayloads.Face;
import com.cybersicilian.exile_core.ui.board.BoardPayloads.State;
import com.cybersicilian.exile_core.ui.client.board.BoardMirrors;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Lets everyone near a world board see it (Ian, 2026-12-02: the rack's search and slip "should show up to other
 * players"). A board is stood up on its owner's client; the owner's client tells the server what it shows and where
 * its owner is on it, and the server passes both on to every other player within {@link #SEEN} blocks, and to each
 * who comes near later. A board folds for them when its owner folds it, walks off, leaves the world or the dimension.
 * The server keeps only what it passes on: the cards themselves came from the server, and a board can't do anything
 * for anyone but its owner, whose picks go through the board's own messages.
 */
public final class BoardRelay {
    private BoardRelay() {}

    /**
     * How near a player sees someone else's board, how far off a watcher lets it go (folded for them, shown again when
     * they come back within {@code SEEN}), and how near its owner must stay for it to stand.
     */
    private static final double SEEN = 24, LOST = SEEN + 8, KEPT = 8;
    private static final int EVERY = 10;

    private static final class Shown {
        final ServerPlayer owner;
        Face face;
        State state = State.NONE;
        final Set<UUID> seers = new HashSet<>();

        Shown(ServerPlayer owner, Face face) {
            this.owner = owner;
            this.face = face;
        }
    }

    private static final Map<UUID, Shown> UP = new HashMap<>();

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(BoardPayloads.Stand.TYPE, BoardPayloads.Stand.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) stand(sp, m.face());
                }))
                .playToServer(BoardPayloads.Point.TYPE, BoardPayloads.Point.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) point(sp, m.state());
                }))
                .playToServer(BoardPayloads.Fold.TYPE, BoardPayloads.Fold.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) fold(sp);
                }))
                .playToClient(BoardPayloads.Seen.TYPE, BoardPayloads.Seen.CODEC,
                        (m, ctx) -> ctx.enqueueWork(() -> BoardMirrors.seen(m)))
                .playToClient(BoardPayloads.Moved.TYPE, BoardPayloads.Moved.CODEC,
                        (m, ctx) -> ctx.enqueueWork(() -> BoardMirrors.moved(m)))
                .playToClient(BoardPayloads.Gone.TYPE, BoardPayloads.Gone.CODEC,
                        (m, ctx) -> ctx.enqueueWork(() -> BoardMirrors.gone(m))));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % EVERY == 0) tick(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) left(sp);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) left(sp);
        });
    }

    static void stand(ServerPlayer owner, Face face) {
        if (face.facing().getAxis().isVertical() || !near(owner, face, KEPT)) return;
        Shown s = UP.get(owner.getUUID());
        if (s != null && !s.face.pos().equals(face.pos())) {
            fold(owner);
            s = null;
        }
        if (s == null) UP.put(owner.getUUID(), s = new Shown(owner, face));
        s.face = face;
        if (!s.state.fits(face.entries().size())) s.state = State.NONE;
        for (UUID seer : s.seers) send(owner.server, seer, new BoardPayloads.Seen(owner.getId(), face, s.state));
        reach(s);
    }

    static void point(ServerPlayer owner, State state) {
        Shown s = UP.get(owner.getUUID());
        if (s == null || !state.fits(s.face.entries().size())) return;
        s.state = state;
        for (UUID seer : s.seers) send(owner.server, seer, new BoardPayloads.Moved(owner.getId(), state));
    }

    static void fold(ServerPlayer owner) {
        Shown s = UP.remove(owner.getUUID());
        if (s != null) for (UUID seer : s.seers) send(owner.server, seer, new BoardPayloads.Gone(owner.getId()));
    }

    /** Folds the boards whose owners left them, and shows the rest to whoever came near. */
    private static void tick(MinecraftServer server) {
        for (Iterator<Shown> it = UP.values().iterator(); it.hasNext(); ) {
            Shown s = it.next();
            ServerPlayer owner = s.owner;
            if (owner.isRemoved() || owner.hasDisconnected() || !near(owner, s.face, KEPT + 2)) {
                it.remove();
                for (UUID seer : s.seers) send(server, seer, new BoardPayloads.Gone(owner.getId()));
                continue;
            }
            Vec3 at = Vec3.atCenterOf(s.face.pos());
            s.seers.removeIf(seer -> {   // a watcher gone off, or into another world, is shown it again on coming back
                ServerPlayer p = server.getPlayerList().getPlayer(seer);
                if (p == null) return true;
                if (p.level() == owner.level() && p.distanceToSqr(at) <= LOST * LOST) return false;
                ToClient.send(p, new BoardPayloads.Gone(owner.getId()));
                return true;
            });
            reach(s);
        }
    }

    /** A player left the world or the dimension: their board folds, and they see none of the boards here any more. */
    private static void left(ServerPlayer p) {
        fold(p);
        for (Shown s : UP.values()) s.seers.remove(p.getUUID());
    }

    /** Shows the board to each player near it who hasn't seen it yet. */
    private static void reach(Shown s) {
        Vec3 at = Vec3.atCenterOf(s.face.pos());
        for (ServerPlayer p : s.owner.serverLevel().players()) {
            if (p == s.owner || s.seers.contains(p.getUUID()) || p.distanceToSqr(at) > SEEN * SEEN) continue;
            if (ToClient.send(p, new BoardPayloads.Seen(s.owner.getId(), s.face, s.state))) s.seers.add(p.getUUID());
        }
    }

    private static boolean near(ServerPlayer p, Face face, double within) {
        return p.distanceToSqr(Vec3.atCenterOf(face.pos())) <= within * within;
    }

    private static void send(MinecraftServer server, UUID to, CustomPacketPayload payload) {
        ServerPlayer p = server.getPlayerList().getPlayer(to);
        if (p != null) ToClient.send(p, payload);
    }
}
