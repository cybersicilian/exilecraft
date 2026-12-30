package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_command.order.Lookout;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The server side of the post's district tray (docs/plans/districts.md § 4, #2442): a commander paints, grows and
 * erases districts over the town's ground from the view, draws roads as lines and renames districts from the roster.
 * A drag counts only when one of its ends is in sight of the post, as an order would be; each cell it covers must lie
 * on the town's land and within the post's range. The book itself is Commons' ({@link CommonsDistricts}).
 */
public final class Zoning {
    private Zoning() {}

    /** Paints (or with {@code erase}, strikes off) the box between two ground spots. Returns the cells changed. */
    public static int paint(ServerPlayer player, Sessions.Session s, DistrictKind kind, BlockPos from, BlockPos to, boolean erase) {
        Optional<Context> c = context(player, s, List.of(from, to));
        if (c.isEmpty()) return 0;
        Districts book = c.get().book().districts();
        int before = cells(book);
        if (erase) {
            int n = book.erase(from.getX(), from.getZ(), to.getX(), to.getZ(), c.get().ground());
            if (n > 0) CommonsDistricts.changed(player.serverLevel());
            return n;
        }
        if (kind.crosses()) return road(player, s, List.of(from, to), Districts.NARROW);
        BlockPos hall = c.get().book().hall();
        if (book.paint(kind, from.getX(), from.getZ(), to.getX(), to.getZ(), c.get().ground(), hall.getX(), hall.getZ()).isEmpty()) return 0;
        CommonsDistricts.changed(player.serverLevel());
        return Math.max(1, cells(book) - before);
    }

    /** Draws a road through the clicked points, {@code width} wide. Returns its cell count. */
    public static int road(ServerPlayer player, Sessions.Session s, List<BlockPos> points, int width) {
        if (points.isEmpty()) return 0;
        Optional<Context> c = context(player, s, points);
        if (c.isEmpty()) return 0;
        List<int[]> line = new ArrayList<>();
        for (BlockPos p : points) line.add(new int[] {p.getX(), p.getZ()});
        BlockPos hall = c.get().book().hall();
        return c.get().book().districts().road(line, width, c.get().ground(), hall.getX(), hall.getZ()).map(d -> {
            CommonsDistricts.changed(player.serverLevel());
            return d.cells.size();
        }).orElse(0);
    }

    /** Renames a district of the post's town. */
    public static boolean rename(ServerPlayer player, Sessions.Session s, int id, String name) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != s.dimension() || !PostRules.commons()) return false;
        Optional<CommonsDistricts.Book> book = CommonsDistricts.of(level, s.post());
        if (book.isEmpty() || !book.get().districts().rename(id, name)) return false;
        CommonsDistricts.changed(level);
        return true;
    }

    /**
     * Sets a district's peg (#2466) when the value fits its kind: a sapling for a woodlot, a crop seed for a field, one
     * of the pit depths for a mine; "" puts it back to its default.
     */
    public static boolean peg(ServerPlayer player, Sessions.Session s, int id, String value) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != s.dimension() || !PostRules.commons()) return false;
        Optional<CommonsDistricts.Book> book = CommonsDistricts.of(level, s.post());
        Optional<Districts.District> d = book.flatMap(b -> b.districts().get(id));
        if (d.isEmpty() || !com.cybersicilian.exile_command.role.work.DistrictPegs.fits(d.get().kind, value)) return false;
        book.get().districts().peg(id, value);
        CommonsDistricts.changed(level);
        return true;
    }

    /** The post's town's districts, for the view; empty without Commons or outside a town. */
    public static List<Districts.District> view(ServerLevel level, BlockPos post) {
        if (!PostRules.commons()) return List.of();
        return CommonsDistricts.of(level, post).map(b -> b.districts().all()).orElse(List.of());
    }

    private record Context(CommonsDistricts.Book book, Districts.Ground ground) {}

    /** The town's book and its ground rule, when the post can act and one of {@code ends} is in its sight. */
    private static Optional<Context> context(ServerPlayer player, Sessions.Session s, List<BlockPos> ends) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != s.dimension() || !PostRules.commons()) return Optional.empty();
        Optional<CommonsDistricts.Book> book = CommonsDistricts.of(level, s.post());
        if (book.isEmpty()) return Optional.empty();
        Lookout look = PostRules.lookout(level, player, s.post(), s.range());
        if (ends.stream().noneMatch(p -> level.isLoaded(p) && look.reachesBlock(level, p.below()))) return Optional.empty();
        return Optional.of(new Context(book.get(), ground(PostRules.territory(level, s.post()), look.eye(), s.range())));
    }

    /** A cell may be painted when it lies on the town's land and within the post's range of the commander's eye. */
    public static Districts.Ground ground(Territory land, net.minecraft.world.phys.Vec3 eye, int range) {
        double reach = (double) range * range;
        return (x, z) -> land.contains(x + 0.5, z + 0.5) && eye.distanceToSqr(x + 0.5, eye.y, z + 0.5) <= reach;
    }

    private static int cells(Districts book) {
        int n = 0;
        for (Districts.District d : book.all()) n += d.cells.size();
        return n;
    }
}
