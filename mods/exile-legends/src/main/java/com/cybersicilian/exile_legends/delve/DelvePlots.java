package com.cybersicilian.exile_legends.delve;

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
