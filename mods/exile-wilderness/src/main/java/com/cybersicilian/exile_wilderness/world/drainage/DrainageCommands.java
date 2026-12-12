package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import com.cybersicilian.exile_wilderness.world.landform.StreamWorks;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Set;
import java.util.function.IntPredicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /exile_wilderness drainage: the plan's counts; "here" for the cell you stand on (its catchment, its water and how
 * far it runs to the sea, its name, and the water laid below you); "nearest lake|stream|tunnel|sealed" for the
 * closest such water, or the nearest stream work ("beaver_dam", "cut_bank", #3428); "nearest <kind> tp" takes you
 * there (above and behind it, facing it, or inside a tunnel looking downstream), "nearest <kind> above" right over it,
 * looking straight down.
 */
final class DrainageCommands {
    private static final int SEARCH = 96;
    /** Blocks out from the Foundry per band of the stream-order line. */
    private static final int BAND = 2000;
    /** How far from a cell's node to look for its painted water. */
    private static final int SNAP = 16;

    private enum Go { SAY, TP, ABOVE }

    private DrainageCommands() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("drainage").executes(DrainageCommands::info)
                        .then(Commands.literal("here").executes(DrainageCommands::here))
                        .then(Commands.literal("nearest").then(Commands.argument("kind", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    for (String s : new String[] {"lake", "stream", "river", "fall", "tunnel", "sealed", "beaver_dam", "cut_bank"}) {
                                        b.suggest(s);
                                    }
                                    return b.buildFuture();
                                })
                                .executes(ctx -> nearest(ctx, Go.SAY))
                                .then(Commands.literal("tp").executes(ctx -> nearest(ctx, Go.TP)))
                                .then(Commands.literal("above").executes(ctx -> nearest(ctx, Go.ABOVE)))))));
    }

    private static Drainage.Planned ready(CommandSourceStack src) {
        Drainage.Planned p = Drainage.now();
        if (p == null) {
            src.sendFailure(Component.literal(Drainage.working() ? "The drainage plan is still being worked out."
                    : "There is no drainage plan (off, or the overworld has no rings)."));
        }
        return p;
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        Drainage.Planned p = ready(ctx.getSource());
        if (p == null) {
            return 0;
        }
        DrainagePlan.Stats s = p.plan().stats;
        DrainageGrid g = p.plan().grid();
        long area = (long) g.cell() * g.cell();
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                "Drainage: %d x %d cells of %d blocks (%s, %d ms). Streams in %d cells (%.0f km of ground), %d lakes over "
                        + "%d cells (%.2f km2), %d of them draining underground below their brim; %d wet cells, %d under ground.",
                g.size(), g.size(), g.cell(), p.cached() ? "read from the level" : "read from the terrain", p.millis(),
                s.streamCells(), s.streamLength() / 1000, s.lakes(), s.lakeCells(),
                s.lakeCells() * area / 1e6, s.sealedWaters(), s.wetCells(), s.buriedCells())), false);
        ctx.getSource().sendSuccess(() -> Component.literal("Highest stream order by distance out: " + ordersByBand(p.plan())), false);
        return s.wetCells();
    }

    /** The highest Strahler order in each band of BAND blocks out from the Foundry: it falls off toward the rim (#1616). */
    private static String ordersByBand(DrainagePlan plan) {
        DrainageGrid g = plan.grid();
        int[] order = plan.orders();
        int[] best = new int[(int) Math.ceil((double) g.radius() / BAND) + 1];
        for (int k = 0; k < order.length; k++) {
            int band = (int) (Math.hypot(g.centre(g.col(k)), g.centre(g.row(k))) / BAND);
            if (order[k] > 0 && band < best.length) {
                best[band] = Math.max(best[band], order[k]);
            }
        }
        StringBuilder out = new StringBuilder();
        for (int b = 0; b < best.length; b++) {
            out.append(b == 0 ? "" : ", ").append(b * BAND / 1000).append('-').append((b + 1) * BAND / 1000).append("k ").append(best[b]);
        }
        return out.toString();
    }

    private static int here(CommandContext<CommandSourceStack> ctx) {
        Drainage.Planned p = ready(ctx.getSource());
        if (p == null) {
            return 0;
        }
        Vec3 at = ctx.getSource().getPosition();
        Channel ch = p.channel();
        DrainagePlan plan = ch.plan();
        DrainageGrid g = plan.grid();
        int cell = ch.cellAt((int) Math.floor(at.x), (int) Math.floor(at.z));
        if (cell < 0) {
            ctx.getSource().sendFailure(Component.literal("Off the drainage grid."));
            return 0;
        }
        String water;
        if (plan.sea(cell)) {
            water = "the sea (or water level with it)";
        } else if (plan.lake(cell) != DrainagePlan.DRY && plan.level(cell) == plan.lake(cell)) {
            water = "a lake standing at y " + plan.lake(cell);
        } else if (plan.wet(cell)) {
            int cover = g.top(cell) - plan.level(cell);
            double half = p.config().halfWidth(plan.catchment(cell));
            water = String.format("a stream about %d wide at y %d, %s", (int) Math.round(half * 2), plan.level(cell),
                    p.config().tunnels(plan.catchment(cell), cover) ? "running underground (" + cover + " blocks of ground over it)" : "open to the sky");
        } else {
            water = "dry ground";
        }
        double[] f = ch.flow(cell);
        String toward = f[0] == 0 && f[1] == 0 ? "" : ", flowing " + compass(f);
        double blocks = plan.distanceToSea(cell);
        int x = (int) Math.floor(at.x);
        int z = (int) Math.floor(at.z);
        int real = ctx.getSource().getLevel().getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        Watercourses.Ref ref = p.courses().of(cell);
        Geography geo = Places.of(ctx.getSource().getLevel());
        WaterBody named = ref == null || geo == null ? null : geo.nearest(x, z, ref.kind(), 96);
        String name = named == null ? "" : String.format(" It is %s, a %s about %d blocks long.", named.title(),
                named.kind().id, named.length());
        String laid = laid(ctx.getSource().getLevel(), x, (int) Math.floor(at.y), z);
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                "Cell [%d, %d]: ground y %d (here %d), catchment %.0f cells; %s%s. It drains to the sea in about %.0f blocks of ground.%s%s",
                g.col(cell), g.row(cell), g.surface()[cell], real, plan.catchment(cell), water, toward, blocks,
                name, laid)), false);
        return (int) blocks;
    }

    /** How far a cell's water stands over the next cell's for "nearest fall" to find it: a steep run, a fall likely. */
    private static final int FALL = 4;

    private static int nearest(CommandContext<CommandSourceStack> ctx, Go go) {
        Drainage.Planned p = ready(ctx.getSource());
        if (p == null) {
            return 0;
        }
        String kind = StringArgumentType.getString(ctx, "kind");
        Channel ch = p.channel();
        DrainagePlan plan = ch.plan();
        DrainageGrid g = plan.grid();
        DrainageConfig c = p.config();
        ServerLevel world = ctx.getSource().getLevel();
        IntPredicate test = switch (kind) {
            case "beaver_dam", "cut_bank" -> k -> StreamWorks.stands(world, ch, p.courses(), kind, k);
            case "lake" -> k -> plan.lake(k) != DrainagePlan.DRY && plan.level(k) == plan.lake(k) && !g.water(k);
            case "stream" -> k -> plan.wet(k) && plan.lake(k) == DrainagePlan.DRY && !c.tunnels(plan.catchment(k), g.top(k) - plan.level(k));
            case "river" -> k -> plan.wet(k) && plan.lake(k) == DrainagePlan.DRY && plan.catchment(k) >= c.riverArea()
                    && !c.tunnels(plan.catchment(k), g.top(k) - plan.level(k));
            case "fall" -> k -> plan.wet(k) && plan.lake(k) == DrainagePlan.DRY && !c.tunnels(plan.catchment(k), g.top(k) - plan.level(k))
                    && plan.parent(k) >= 0 && !plan.sea(plan.parent(k)) && plan.level(k) - plan.level(plan.parent(k)) >= FALL;
            case "tunnel" -> k -> plan.wet(k) && c.tunnels(plan.catchment(k), g.top(k) - plan.level(k));
            case "sealed" -> k -> g.water(k) && plan.lake(k) != DrainagePlan.DRY;
            default -> null;
        };
        if (test == null) {
            ctx.getSource().sendFailure(Component.literal("Kinds: lake, stream, river, fall, tunnel, sealed, beaver_dam, cut_bank."));
            return 0;
        }
        Vec3 at = ctx.getSource().getPosition();
        int ci = g.cellOf((int) Math.floor(at.x));
        int cj = g.cellOf((int) Math.floor(at.z));
        for (int r = 0; r <= SEARCH; r++) {
            for (int dj = -r; dj <= r; dj++) {
                for (int di = -r; di <= r; di++) {
                    if (Math.max(Math.abs(di), Math.abs(dj)) != r || !g.inside(ci + di, cj + dj)) {
                        continue;
                    }
                    int k = g.index(ci + di, cj + dj);
                    if (!g.sink(k) && test.test(k)) {
                        double[] n = snap(ch, ch.node(k));
                        int y = plan.wet(k) ? plan.level(k) : g.surface()[k];
                        ctx.getSource().sendSuccess(() -> Component.literal(String.format("Nearest %s: %d %d %d (%d blocks away).",
                                kind, (int) n[0], y, (int) n[1], (int) Math.hypot(n[0] - at.x, n[1] - at.z))), false);
                        if (go == Go.TP) {
                            visit(ctx.getSource(), n[0], y, n[1], ch.flow(k), kind.equals("tunnel"));
                        } else if (go == Go.ABOVE && ctx.getSource().getEntity() != null) {
                            ServerLevel level = ctx.getSource().getLevel();
                            ctx.getSource().getEntity().teleportTo(level, n[0] + 0.5,
                                    clear(level, (int) Math.floor(n[0]), y, (int) Math.floor(n[1])), n[1] + 0.5, Set.of(), 0, 90);
                        }
                        return 1;
                    }
                }
            }
        }
        ctx.getSource().sendFailure(Component.literal("No " + kind + " within " + SEARCH * g.cell() + " blocks."));
        return 0;
    }

    /**
     * Where to hang over water at y to look down on it: 9 blocks up, or just under whatever is over the water first (a
     * canopy, a tunnel's roof, an overhang), so the view is not leaves or rock.
     */
    private static double clear(ServerLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y + 1, z);
        for (; p.getY() <= y + 9; p.move(0, 1, 0)) {
            if (!level.getBlockState(p).isAir()) {
                return Math.max(y + 1, p.getY() - 2);
            }
        }
        return y + 9;
    }

    /**
     * Mid-channel near a node (a reach bends past its node): of the painted water columns within half the widest stream
     * of the one nearest the node, the one farthest from dry ground, so a view or a dropped boat is over open water and
     * not on the bank. The node itself when no water is near.
     */
    private static double[] snap(Channel ch, double[] node) {
        int x0 = (int) Math.floor(node[0]) - SNAP;
        int z0 = (int) Math.floor(node[1]) - SNAP;
        int side = 2 * SNAP + 1;
        Channel.Columns cols = ch.paint(x0, z0, side, side);
        int n = side * side;
        // Steps from each column to dry ground, spreading out from every dry column.
        int[] dry = new int[n];
        int[] queue = new int[n];
        int size = 0;
        int near = -1;
        double best = Double.MAX_VALUE;
        for (int k = 0; k < n; k++) {
            if (cols.level[k] == DrainagePlan.DRY && cols.lake[k] == DrainagePlan.DRY) {
                queue[size++] = k;
                continue;
            }
            dry[k] = -1;
            double d = Math.hypot(x0 + k % side - node[0], z0 + k / side - node[1]);
            if (d < best) {
                best = d;
                near = k;
            }
        }
        if (near < 0) {
            return node;
        }
        for (int h = 0; h < size; h++) {
            int c = queue[h];
            for (int d = 0; d < 4; d++) {
                int i = c % side + (d == 0 ? 1 : d == 1 ? -1 : 0);
                int j = c / side + (d == 2 ? 1 : d == 3 ? -1 : 0);
                if (i >= 0 && j >= 0 && i < side && j < side && dry[j * side + i] < 0) {
                    dry[j * side + i] = dry[c] + 1;
                    queue[size++] = j * side + i;
                }
            }
        }
        int reach = (int) Math.ceil(ch.plan().config().maxHalf());
        int out = near;
        for (int k = 0; k < n; k++) {
            int di = k % side - near % side;
            int dj = k / side - near / side;
            if (dry[k] > dry[out] && di * di + dj * dj <= reach * reach) {
                out = k;
            }
        }
        return new double[] {x0 + out % side, z0 + out / side};
    }

    private static void visit(CommandSourceStack src, double x, int y, double z, double[] flow, boolean inside) {
        Entity e = src.getEntity();
        if (e == null) {
            return;
        }
        double len = Math.hypot(flow[0], flow[1]);
        double fx = len == 0 ? 0 : flow[0] / len;
        double fz = len == 0 ? 1 : flow[1] / len;
        double back = inside ? 3 : 22;
        double cx = x + 0.5 - fx * back;
        double cz = z + 0.5 - fz * back;
        double cy = inside ? y - 0.1 : Math.max(y + 16, src.getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, (int) cx, (int) cz) + 6);
        double tx = inside ? x + 0.5 + fx * 8 : x + 0.5;
        double ty = inside ? y + 1.2 : y; // the eye is 1.6 over the feet: in the tunnel's air, over the water
        double tz = inside ? z + 0.5 + fz * 8 : z + 0.5;
        float yaw = (float) Math.toDegrees(-Math.atan2(tx - cx, tz - cz));
        float pitch = (float) Math.toDegrees(-Math.atan2(ty - cy, Math.hypot(tx - cx, tz - cz)));
        e.teleportTo(src.getLevel(), cx, cy, cz, Set.of(), yaw, pitch);
    }

    /** The first water below (x, y, z) within 32 blocks: running water and its heading, or still water. */
    private static String laid(ServerLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, y, z);
        for (int i = 0; i < 32; i++, m.move(0, -1, 0)) {
            BlockState s = level.getBlockState(m);
            if (s.getBlock() instanceof StreamWaterBlock) {
                Vec3 f = StreamWaterBlock.flow(s);
                return String.format(" Below, at y %d: running water heading %s.", m.getY(), compass(new double[] {f.x, f.z}));
            }
            if (s.getFluidState().is(FluidTags.WATER)) {
                return String.format(" Below, at y %d: %s water.", m.getY(), s.getFluidState().isSource() ? "still" : "flowing");
            }
            if (!s.isAir() && !s.canBeReplaced()) {
                return "";
            }
        }
        return "";
    }

    private static String compass(double[] f) {
        String[] names = {"east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east"};
        double a = Math.atan2(f[1], f[0]);
        return names[Math.floorMod((int) Math.round(a / (Math.PI / 4)), 8)];
    }
}
