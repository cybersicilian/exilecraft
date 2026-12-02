package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.function.IntPredicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /exile_wilderness drainage: the plan's counts; "here" for the cell you stand on (its catchment, its water and how
 * far it runs to the sea); "nearest lake|stream|tunnel|sealed" for the closest such cell's node, to go and look.
 */
final class DrainageCommands {
    private static final int SEARCH = 96;
    /** Blocks out from the Foundry per band of the stream-order line. */
    private static final int BAND = 2000;

    private DrainageCommands() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("drainage").executes(DrainageCommands::info)
                        .then(Commands.literal("here").executes(DrainageCommands::here))
                        .then(Commands.literal("nearest").then(Commands.argument("kind", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    for (String s : new String[] {"lake", "stream", "tunnel", "sealed"}) {
                                        b.suggest(s);
                                    }
                                    return b.buildFuture();
                                })
                                .executes(DrainageCommands::nearest)))));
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
                    cover > p.config().tunnelCover() ? "running underground (" + cover + " blocks of ground over it)" : "open to the sky");
        } else {
            water = "dry ground";
        }
        double[] f = ch.flow(cell);
        String toward = f[0] == 0 && f[1] == 0 ? "" : ", flowing " + compass(f);
        int steps = plan.stepsToSea(cell);
        double blocks = plan.distanceToSea(cell);
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                "Cell [%d, %d]: ground y %d, catchment %.0f cells; %s%s. It drains to the sea in about %.0f blocks of ground.",
                g.col(cell), g.row(cell), g.surface()[cell], plan.catchment(cell), water, toward, blocks)), false);
        return steps;
    }

    private static int nearest(CommandContext<CommandSourceStack> ctx) {
        Drainage.Planned p = ready(ctx.getSource());
        if (p == null) {
            return 0;
        }
        String kind = StringArgumentType.getString(ctx, "kind");
        Channel ch = p.channel();
        DrainagePlan plan = ch.plan();
        DrainageGrid g = plan.grid();
        DrainageConfig c = p.config();
        IntPredicate test = switch (kind) {
            case "lake" -> k -> plan.lake(k) != DrainagePlan.DRY && plan.level(k) == plan.lake(k) && !g.water(k);
            case "stream" -> k -> plan.wet(k) && plan.lake(k) == DrainagePlan.DRY && g.top(k) - plan.level(k) <= c.tunnelCover();
            case "tunnel" -> k -> plan.wet(k) && g.top(k) - plan.level(k) > c.tunnelCover();
            case "sealed" -> k -> g.water(k) && plan.lake(k) != DrainagePlan.DRY;
            default -> null;
        };
        if (test == null) {
            ctx.getSource().sendFailure(Component.literal("Kinds: lake, stream, tunnel, sealed."));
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
                        double[] n = ch.node(k);
                        int y = plan.wet(k) ? plan.level(k) : g.surface()[k];
                        ctx.getSource().sendSuccess(() -> Component.literal(String.format("Nearest %s: %d %d %d (%d blocks away).",
                                kind, (int) n[0], y, (int) n[1], (int) Math.hypot(n[0] - at.x, n[1] - at.z))), false);
                        return 1;
                    }
                }
            }
        }
        ctx.getSource().sendFailure(Component.literal("No " + kind + " within " + SEARCH * g.cell() + " blocks."));
        return 0;
    }

    private static String compass(double[] f) {
        String[] names = {"east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east"};
        double a = Math.atan2(f[1], f[0]);
        return names[Math.floorMod((int) Math.round(a / (Math.PI / 4)), 8)];
    }
}
