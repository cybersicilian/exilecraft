package com.cybersicilian.exile_portals.far;

import com.cybersicilian.exile_core.compat.portals.PortalGates;
import com.cybersicilian.exile_portals.net.Payloads;
import com.cybersicilian.exile_portals.window.Window;
import com.cybersicilian.exile_portals.window.Windows;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The server half of the far side. While a player is within {@link #WATCH} blocks of a window, the far box's chunks
 * are held by a ticket (and only then), the player is sent the box once, and block changes inside it follow as deltas.
 * A change that moves light (a torch set or taken, a wall opened) also has the light of its section and the sections
 * round it sent again, {@link #LIGHT_DELAY} ticks on, once the light engine has settled (#2993).
 * Out of range the player is told to drop it; with no viewer left the tickets go after {@link #GRACE} ticks.
 */
public final class FarViewers {
    public static final int WATCH = 64, KEEP = 72, GRACE = 100, PERIOD = 10;
    /**
     * Ticks from a block change to the resend of the light round it. The light engine works off the server thread and
     * has settled a torch's worth of light well inside this; a later change to the same section pushes its resend back.
     */
    public static final int LIGHT_DELAY = 4;
    static final TicketType<ChunkPos> TICKET = TicketType.create("exile_portals", Comparator.comparingLong(ChunkPos::toLong));

    /** A window with viewers (or lately had some). */
    static final class Active {
        final Window window;
        final BoxPlan plan;
        final Set<UUID> sent = new HashSet<>();
        final Long2IntLinkedOpenHashMap pending = new Long2IntLinkedOpenHashMap();
        /** Sections whose light a block change may have moved, by {@code SectionPos.asLong}, and the tick to resend it. */
        final Long2LongOpenHashMap relight = new Long2LongOpenHashMap();
        boolean ticketed;
        long idleSince = -1;

        Active(Window window, BoxPlan plan) {
            this.window = window;
            this.plan = plan;
        }
    }

    private static final Map<UUID, Active> ACTIVE = new HashMap<>();

    private FarViewers() {
    }

    /** Windows with a ticket held right now (tests, debugging). */
    public static int activeCount() {
        return ACTIVE.size();
    }

    public static boolean isTicketed(UUID id) {
        Active a = ACTIVE.get(id);
        return a != null && a.ticketed;
    }

    /** Server tick: refresh who watches what every {@link #PERIOD} ticks, and send deltas every tick. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % PERIOD == 0) refresh(server);
        flush(server);
    }

    private static void refresh(MinecraftServer server) {
        long now = server.getTickCount();
        for (ServerLevel near : server.getAllLevels()) {
            for (Window w : new ArrayList<>(Windows.get(near).all())) {
                ServerLevel far = server.getLevel(w.farLevel());
                if (far == null) continue;
                Active a = ACTIVE.get(w.id());
                List<ServerPlayer> want = new ArrayList<>();
                for (ServerPlayer p : near.players()) {
                    double lim = a != null && a.sent.contains(p.getUUID()) ? KEEP : WATCH;
                    if (p.distanceToSqr(w.center()) <= lim * lim && PortalGates.mayPreview(w.tag(), p)) want.add(p);
                }
                if (want.isEmpty() && a == null) continue;
                if (a == null) {
                    a = new Active(w, BoxPlan.of(w, far.getMinBuildHeight(), far.getMaxBuildHeight()));
                    ACTIVE.put(w.id(), a);
                }
                serve(server, far, a, want, now);
            }
        }
    }

    private static void serve(MinecraftServer server, ServerLevel far, Active a, List<ServerPlayer> want, long now) {
        if (!want.isEmpty()) {
            a.idleSince = -1;
            if (!a.ticketed) setTickets(far, a, true);
            if (loaded(far, a)) {
                for (ServerPlayer p : want) {
                    if (a.sent.add(p.getUUID())) sendBox(far, a, p);
                }
            }
        } else if (a.idleSince < 0) {
            a.idleSince = now;
        }
        Set<UUID> keep = new HashSet<>();
        want.forEach(p -> keep.add(p.getUUID()));
        for (Iterator<UUID> it = a.sent.iterator(); it.hasNext();) {
            UUID id = it.next();
            if (keep.contains(id)) continue;
            it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) PacketDistributor.sendToPlayer(p, new Payloads.Close(a.window.id()));
        }
        if (want.isEmpty() && a.idleSince >= 0 && now - a.idleSince > GRACE) release(server, a.window.id());
    }

    private static void setTickets(ServerLevel far, Active a, boolean on) {
        for (ChunkPos c : a.plan.columns()) {
            if (on) far.getChunkSource().addRegionTicket(TICKET, c, 0, c);
            else far.getChunkSource().removeRegionTicket(TICKET, c, 0, c);
        }
        a.ticketed = on;
    }

    private static boolean loaded(ServerLevel far, Active a) {
        for (ChunkPos c : a.plan.columns()) {
            if (far.getChunkSource().getChunkNow(c.x, c.z) == null) return false;
        }
        return true;
    }

    /** Drops the box of window {@code id}: tickets released, its viewers told. Called when a window closes. */
    public static void release(MinecraftServer server, UUID id) {
        Active a = ACTIVE.remove(id);
        if (a == null) return;
        ServerLevel far = server.getLevel(a.window.farLevel());
        if (far != null && a.ticketed) setTickets(far, a, false);
        for (UUID pid : a.sent) {
            ServerPlayer p = server.getPlayerList().getPlayer(pid);
            if (p != null) PacketDistributor.sendToPlayer(p, new Payloads.Close(id));
        }
    }

    public static void clear() {
        ACTIVE.clear();
    }

    private static void sendBox(ServerLevel far, Active a, ServerPlayer p) {
        Window w = a.window;
        BoxPlan plan = a.plan;
        PacketDistributor.sendToPlayer(p, new Payloads.Open(w, plan, far.dimensionType().hasSkyLight(),
                far.dimensionType().ambientLight()));
        for (int x = 0; x < plan.sx(); x++) {
            for (int z = 0; z < plan.sz(); z++) {
                LevelChunk chunk = far.getChunk(plan.minSx() + x, plan.minSz() + z);
                for (int y = 0; y < plan.sy(); y++) {
                    int sy = plan.minSy() + y;
                    if (chunk.getSectionIndexFromSectionY(sy) < 0 || chunk.getSectionIndexFromSectionY(sy) >= chunk.getSectionsCount()) continue;
                    PacketDistributor.sendToPlayer(p, section(far, chunk, w.id(), plan.minSx() + x, sy, plan.minSz() + z));
                }
            }
        }
    }

    private static Payloads.Section section(ServerLevel far, LevelChunk chunk, UUID id, int x, int y, int z) {
        LevelChunkSection sec = chunk.getSection(chunk.getSectionIndexFromSectionY(y));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer(sec.getSerializedSize()));
        sec.write(buf);
        byte[] states = new byte[buf.readableBytes()];
        buf.readBytes(states);
        SectionPos sp = SectionPos.of(x, y, z);
        return new Payloads.Section(id, x, y, z, states, light(far, LightLayer.SKY, sp), light(far, LightLayer.BLOCK, sp));
    }

    private static byte[] light(ServerLevel level, LightLayer layer, SectionPos sp) {
        DataLayer d = level.getLightEngine().getLayerListener(layer).getDataLayerData(sp);
        return d == null ? new byte[0] : d.getData().clone();
    }

    /** From {@code ServerLevel.sendBlockUpdated}: one box test per active window while any are open. */
    public static void blockChanged(ServerLevel level, BlockPos pos, BlockState old, BlockState state) {
        if (ACTIVE.isEmpty()) return;
        boolean light = movesLight(level, pos, old, state);
        for (Active a : ACTIVE.values()) {
            if (a.sent.isEmpty() || !a.window.farLevel().equals(level.dimension())) continue;
            if (a.plan.contains(pos)) a.pending.put(pos.asLong(), Block.getId(state));
            if (light) relight(a, pos, level.getServer().getTickCount() + LIGHT_DELAY);
        }
    }

    /** Whether swapping {@code old} for {@code state} can change light: what it gives off, or what it lets through. */
    public static boolean movesLight(ServerLevel level, BlockPos pos, BlockState old, BlockState state) {
        if (old == state) return false;
        return old.getLightEmission() != state.getLightEmission()
                || old.getLightBlock(level, pos) != state.getLightBlock(level, pos)
                || old.useShapeForLightOcclusion() || state.useShapeForLightOcclusion();
    }

    /**
     * Marks the section of {@code pos} and the 26 round it, where they lie in the box, to have their light sent again
     * at tick {@code due}: light reaches 15 blocks, so never past a neighbouring section. A change just outside the
     * box still lights sections inside it.
     */
    private static void relight(Active a, BlockPos pos, long due) {
        int sx = SectionPos.blockToSectionCoord(pos.getX()), sy = SectionPos.blockToSectionCoord(pos.getY()),
                sz = SectionPos.blockToSectionCoord(pos.getZ());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (a.plan.index(sx + dx, sy + dy, sz + dz) >= 0) {
                        a.relight.put(SectionPos.asLong(sx + dx, sy + dy, sz + dz), due);
                    }
                }
            }
        }
    }

    /** The light messages of the sections of {@code a} that are due at tick {@code now}; they leave the queue. */
    static List<Payloads.Light> dueLight(ServerLevel far, Active a, long now) {
        List<Payloads.Light> out = new ArrayList<>();
        for (Iterator<Long2LongMap.Entry> it = a.relight.long2LongEntrySet().iterator(); it.hasNext();) {
            Long2LongMap.Entry e = it.next();
            if (e.getLongValue() > now) continue;
            SectionPos sp = SectionPos.of(e.getLongKey());
            out.add(new Payloads.Light(a.window.id(), sp.x(), sp.y(), sp.z(), light(far, LightLayer.SKY, sp),
                    light(far, LightLayer.BLOCK, sp)));
            it.remove();
        }
        return out;
    }

    /** How many sections of window {@code id} wait to have their light sent again (tests). */
    public static int relightPending(UUID id) {
        Active a = ACTIVE.get(id);
        return a == null ? 0 : a.relight.size();
    }

    private static void flush(MinecraftServer server) {
        long now = server.getTickCount();
        for (Active a : ACTIVE.values()) {
            // A viewer can lose access between refreshes. Close before sending either blocks or light.
            if (!a.sent.isEmpty() && PortalGates.gated(a.window.tag())) {
                for (Iterator<UUID> it = a.sent.iterator(); it.hasNext();) {
                    ServerPlayer viewer = server.getPlayerList().getPlayer(it.next());
                    if (viewer != null && PortalGates.mayPreview(a.window.tag(), viewer)) continue;
                    it.remove();
                    if (viewer != null) PacketDistributor.sendToPlayer(viewer, new Payloads.Close(a.window.id()));
                }
            }
            if (!a.pending.isEmpty()) {
                Payloads.Delta d = new Payloads.Delta(a.window.id(), new ArrayList<>(a.pending.keySet()),
                        new ArrayList<>(a.pending.values()));
                a.pending.clear();
                for (UUID id : a.sent) {
                    ServerPlayer p = server.getPlayerList().getPlayer(id);
                    if (p != null) PacketDistributor.sendToPlayer(p, d);
                }
            }
            if (a.relight.isEmpty()) continue;
            ServerLevel far = server.getLevel(a.window.farLevel());
            if (far == null || a.sent.isEmpty()) {
                a.relight.clear();   // nobody is watching: whoever comes next is sent the whole box, light and all
                continue;
            }
            for (Payloads.Light l : dueLight(far, a, now)) {
                for (UUID id : a.sent) {
                    ServerPlayer p = server.getPlayerList().getPlayer(id);
                    if (p != null) PacketDistributor.sendToPlayer(p, l);
                }
            }
        }
    }
}
