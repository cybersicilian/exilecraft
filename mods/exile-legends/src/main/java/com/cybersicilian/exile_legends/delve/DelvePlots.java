package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveChange;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.delve.DelveData.Return;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The delves' interiors (docs/emergent-dungeons.md § Calls, #2344): one plot per delve in {@code exile_legends:delves},
 * a void dimension with no sky. A delve's plot is its place in the world's plans, laid on a grid of
 * {@link #CELL}-block cells with the plot in the middle of its cell, so the same world always puts a site in the same
 * plot. A plot is built the first time anyone goes in ({@code DelveBuilder}, from {@code Layouts.lay}); going in is a
 * plain teleport until Exile Portals windows stand at the mouths (#1572).
 */
public final class DelvePlots {
    private DelvePlots() {}

    public static final ResourceKey<Level> DIMENSION =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "delves"));
    /** A cell's side; its plot ({@link DelveLayout#PLOT}) stands in the middle, the rest is void between plots. */
    public static final int CELL = 256;
    /** Plots a row. */
    public static final int COLUMNS = 64;
    /** The plot's floor level. */
    public static final int FLOOR = 64;
    private static final int MARGIN = (CELL - DelveLayout.PLOT) / 2;

    /** A place in a delve: the site and the room of its plan. */
    public record InRoom(int site, int room) {
    }

    /** The lowest corner of plot {@code plot}: the layout's local cell (0, 0, 0). */
    public static BlockPos origin(int plot) {
        return new BlockPos(Math.floorMod(plot, COLUMNS) * CELL + MARGIN, FLOOR, Math.floorDiv(plot, COLUMNS) * CELL + MARGIN);
    }

    /** The lowest corner of a site's plot, if the site has a delve. */
    public static Optional<BlockPos> origin(MinecraftServer server, int site) {
        OptionalInt plot = DelveData.get(server).plot(site);
        return plot.isPresent() ? Optional.of(origin(plot.getAsInt())) : Optional.empty();
    }

    /** A site's layout, as the world's seed lays it, with matching set pieces spliced in (#3241). */
    public static Optional<DelveLayout> layout(MinecraftServer server, int site) {
        DelveData data = DelveData.get(server);
        long seed = server.overworld().getSeed();
        return data.delve(site).map(p -> data.layout(site,
                s -> Layouts.lay(p.delve(), seed, SetPieceTable.all(), 0, Set.of())));
    }

    /** True while any player stands in a site's plot. */
    public static boolean occupied(MinecraftServer server, int site) {
        ServerLevel interior = server.getLevel(DIMENSION);
        OptionalInt plot = DelveData.get(server).plot(site);
        if (interior == null || plot.isEmpty()) return false;
        BlockPos o = origin(plot.getAsInt());
        for (ServerPlayer p : interior.players()) {
            double x = p.getX() - o.getX(), z = p.getZ() - o.getZ();
            if (x >= 0 && x < DelveLayout.PLOT && z >= 0 && z < DelveLayout.PLOT) return true;
        }
        return false;
    }

    /**
     * Brings a built plot up to its site's plan after the live turn changed it (#2328), never while a player is inside
     * ({@code DelveChange.mayLay}). A plan that only grew, and whose old rooms the new layout leaves where they stood,
     * gets just its added rooms and contents ({@code DelveBuilder.grow}); anything else is laid again whole. True when
     * the plot shows the plan now.
     */
    public static boolean catchUp(MinecraftServer server, int site) {
        DelveData data = DelveData.get(server);
        Optional<DelvePlanned> was = data.behind(site);
        if (was.isEmpty()) return true;
        Optional<DelvePlanned> now = data.delve(site);
        ServerLevel interior = server.getLevel(DIMENSION);
        Optional<DelveLayout> layout = layout(server, site);
        if (now.isEmpty() || interior == null || layout.isEmpty()) return false;
        if (!DelveChange.mayLay(data.built(site), occupied(server, site))) return false;
        BlockPos origin = origin(data.plot(site).getAsInt());
        DelveLayout old = Layouts.lay(was.get().delve(), server.overworld().getSeed(), SetPieceTable.all(), 0, Set.of());
        bring(interior, origin, was.get(), old, now.get(), layout.get());
        data.caughtUp(site);
        return true;
    }

    /**
     * Brings a plot built from {@code was} (laid out as {@code old}) to {@code now} (laid out as {@code layout}):
     * true when it grew in place, only its added rooms and contents laid; false when it was laid again whole, or
     * nothing had changed.
     */
    static boolean bring(ServerLevel interior, BlockPos origin, DelvePlanned was, DelveLayout old, DelvePlanned now,
                         DelveLayout layout) {
        DelveChange change = DelveChange.between(Optional.of(was.delve()), now.delve());
        if (change.kind() == DelveChange.Kind.GREW && sameRooms(was.delve(), now.delve(), old, layout)) {
            Set<Integer> rooms = new java.util.HashSet<>();
            for (Delve.Room r : change.rooms()) rooms.add(r.id());
            java.util.List<DelveLayout.Thing> added = new java.util.ArrayList<>();
            for (DelveChange.Added a : change.contents()) {
                Optional<Delve.Room> room = now.delve().room(a.room());
                int i = room.map(r -> r.contents().indexOf(a.content())).orElse(-1);
                for (DelveLayout.Thing t : layout.things()) if (t.room() == a.room() && t.index() == i) added.add(t);
            }
            DelveBuilder.grow(interior, origin, now, layout, rooms, added);
            return true;
        }
        if (change.kind() != DelveChange.Kind.NONE) {
            clear(interior, origin, old);
            DelveBuilder.build(interior, origin, now, layout);
        }
        return false;
    }

    /** Whether every room of the old plan stands in the same box in the new layout (rooms matched by kind, in order). */
    private static boolean sameRooms(Delve before, Delve after, DelveLayout old, DelveLayout next) {
        for (Delve.Room.Kind k : Delve.Room.Kind.values()) {
            java.util.List<Delve.Room> a = before.rooms().stream().filter(r -> r.kind() == k).toList();
            java.util.List<Delve.Room> b = after.rooms().stream().filter(r -> r.kind() == k).toList();
            if (b.size() < a.size()) return false;
            for (int i = 0; i < a.size(); i++) {
                Optional<DelveLayout.Box> x = old.box(a.get(i).id()), y = next.box(b.get(i).id());
                if (x.isEmpty() || y.isEmpty() || !x.get().min().equals(y.get().min()) || !x.get().max().equals(y.get().max())) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Empties what an old layout laid (its rooms and corridors with their shells), before the plot is laid again. */
    private static void clear(ServerLevel interior, BlockPos origin, DelveLayout old) {
        int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        net.minecraft.world.level.block.state.BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        java.util.List<DelveLayout.Box> boxes = new java.util.ArrayList<>(old.rooms());
        for (DelveLayout.Corridor c : old.corridors()) {
            for (DelveLayout.Cell p : c.path()) boxes.add(new DelveLayout.Box(-1, p, new DelveLayout.Cell(p.x(), p.y() + 1, p.z())));
        }
        for (DelveLayout.Box b : boxes) {
            for (int x = b.min().x() - 2; x <= b.max().x() + 2; x++) {
                for (int y = b.min().y() - 3; y <= b.max().y() + 3; y++) {
                    for (int z = b.min().z() - 2; z <= b.max().z() + 2; z++) {
                        if (x < 0 || z < 0 || x >= DelveLayout.PLOT || z >= DelveLayout.PLOT) continue;
                        BlockPos p = origin.offset(x, y, z);
                        if (!interior.getBlockState(p).isAir()) interior.setBlock(p, air, flags);
                    }
                }
            }
        }
    }

    public static boolean inside(Level level) {
        return level.dimension() == DIMENSION;
    }

    /**
     * Takes a player into a site's delve, building its plot the first time; they arrive at the layout's entrance,
     * facing in. False when the site has no delve or the dimension is missing.
     */
    public static boolean enter(ServerPlayer player, int site) {
        MinecraftServer server = player.getServer();
        if (server == null) return false;
        DelveData data = DelveData.get(server);
        Optional<DelvePlanned> planned = data.delve(site);
        ServerLevel interior = server.getLevel(DIMENSION);
        Optional<DelveLayout> layout = layout(server, site);
        if (planned.isEmpty() || interior == null || layout.isEmpty()) return false;
        BlockPos origin = origin(data.plot(site).getAsInt());
        if (!data.built(site)) {
            DelveBuilder.build(interior, origin, planned.get(), layout.get());
            data.build(site);
        } else {
            catchUp(server, site);
        }
        // Where they go back to: where they stood, unless they are already in a delve (then where they first came from).
        Optional<Return> before = data.returnOf(player.getUUID()).filter(r -> inside(player.serverLevel()));
        data.went(player.getUUID(), before.map(r -> new Return(r.dimension(), r.x(), r.y(), r.z(), r.yaw(), site))
                .orElseGet(() -> new Return(player.serverLevel().dimension().location().toString(), player.getX(),
                        player.getY(), player.getZ(), player.getYRot(), site)));
        DelveLayout.Cell in = layout.get().entrance();
        player.teleportTo(interior, origin.getX() + in.x() + 0.5, origin.getY() + in.y(), origin.getZ() + in.z() + 0.5,
                Set.<RelativeMovement>of(), 0F, 0F);   // yaw 0 faces +z, inward
        climbed(player);
        DelveQuests.onEnter(interior, site, player);
        // Skald's `delve.entered` triggers (#1722), after the delve's quest is cast so its roles have names.
        data.returnOf(player.getUUID()).ifPresent(r -> com.cybersicilian.exile_legends.story.SkaldPlay.onDelve(interior, site,
                player, r.dimension(), BlockPos.containing(r.x(), r.y(), r.z())));
        return true;
    }

    /**
     * Brings a player out of a delve: back where they came from, else onto the ground at the site's mouth, else to
     * where they respawn.
     */
    public static void leave(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        DelveData data = DelveData.get(server);
        Optional<Return> r = data.back(player.getUUID());
        ServerLevel to = r.flatMap(x -> level(server, x.dimension())).orElse(null);
        if (to != null) {
            Return back = r.get();
            player.teleportTo(to, back.x(), back.y(), back.z(), Set.<RelativeMovement>of(), back.yaw(), 0F);
        } else {
            OptionalInt site = r.isPresent() ? OptionalInt.of(r.get().site()) : siteAt(player.serverLevel(), player.blockPosition());
            Optional<DelvePlanned> planned = site.isPresent() ? data.delve(site.getAsInt()) : Optional.empty();
            ServerLevel home = server.overworld();
            BlockPos at;
            if (planned.isPresent()) {
                at = home.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        new BlockPos(planned.get().x() + 1, 0, planned.get().z() + 1));
            } else {
                ServerLevel spawn = server.getLevel(player.getRespawnDimension());
                if (spawn != null) home = spawn;
                at = player.getRespawnPosition() != null ? player.getRespawnPosition() : home.getSharedSpawnPos();
            }
            player.teleportTo(home, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.<RelativeMovement>of(), player.getYRot(), 0F);
        }
        climbed(player);
    }

    /** Going down or coming up is heard where the player arrives; no chat line (docs/feedback.md). */
    private static void climbed(ServerPlayer player) {
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.LADDER_STEP, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    /** The delve whose plot holds {@code pos}, in the delves dimension. */
    public static OptionalInt siteAt(ServerLevel level, BlockPos pos) {
        if (!inside(level)) return OptionalInt.empty();
        int col = Math.floorDiv(pos.getX(), CELL), row = Math.floorDiv(pos.getZ(), CELL);
        if (col < 0 || col >= COLUMNS || row < 0) return OptionalInt.empty();
        return DelveData.get(level.getServer()).atPlot(row * COLUMNS + col).map(p -> OptionalInt.of(p.site()))
                .orElse(OptionalInt.empty());
    }

    /** The site and room a position in the delves dimension lies in (for objectives anchored to rooms, #1660). */
    public static Optional<InRoom> at(ServerLevel level, BlockPos pos) {
        OptionalInt site = siteAt(level, pos);
        if (site.isEmpty()) return Optional.empty();
        MinecraftServer server = level.getServer();
        BlockPos o = origin(DelveData.get(server).plot(site.getAsInt()).getAsInt());
        DelveLayout.Cell local = new DelveLayout.Cell(pos.getX() - o.getX(), pos.getY() - o.getY(), pos.getZ() - o.getZ());
        return layout(server, site.getAsInt()).flatMap(l -> l.roomAt(local)).map(b -> new InRoom(site.getAsInt(), b.room()));
    }

    /** The room of its delve a position in the delves dimension lies in. */
    public static Optional<Integer> roomAt(ServerLevel level, BlockPos pos) {
        return at(level, pos).map(InRoom::room);
    }

    /** True when {@code pos} is within {@code reach} blocks of the entrance of the plot it lies in. */
    static boolean nearEntrance(ServerLevel level, BlockPos pos, int reach) {
        OptionalInt site = siteAt(level, pos);
        if (site.isEmpty()) return false;
        BlockPos o = origin(DelveData.get(level.getServer()).plot(site.getAsInt()).getAsInt());
        return layout(level.getServer(), site.getAsInt()).map(l -> {
            DelveLayout.Cell e = l.entrance();
            return Math.abs(pos.getX() - o.getX() - e.x()) <= reach && Math.abs(pos.getZ() - o.getZ() - e.z()) <= reach
                    && Math.abs(pos.getY() - o.getY() - e.y()) <= reach + 1;
        }).orElse(false);
    }

    private static Optional<ServerLevel> level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? Optional.empty() : Optional.ofNullable(server.getLevel(ResourceKey.create(Registries.DIMENSION, id)));
    }
}
