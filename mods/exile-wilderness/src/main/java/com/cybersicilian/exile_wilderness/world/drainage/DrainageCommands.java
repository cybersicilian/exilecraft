package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Set;
import java.util.function.IntPredicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /exile_wilderness drainage: the plan's counts; "here" for the cell you stand on (its catchment, its water and how
 * far it runs to the sea); "nearest lake|stream|tunnel|sealed" for the closest such cell's node, to go and look;
 * "nearest <kind> tp" takes you there: above and behind it, facing it, or inside a tunnel looking downstream.
 */
final class DrainageCommands {
    private static final int SEARCH = 96;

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
                                .executes(ctx -> nearest(ctx, false))
                                .then(Commands.literal("tp").executes(ctx -> nearest(ctx, true)))))));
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
                "Drainage: %d x %d cells of %d blocks (%s, %d ms). Streams in %d cells (%.0f km), %d lakes over %d cells "
                        + "(%.2f km2), %d of them draining underground below their brim; %d wet cells, %d under ground.",
                g.size(), g.size(), g.cell(), p.cached() ? "read from the level" : "read from the terrain", p.millis(),
                s.streamCells(), s.streamCells() * (double) g.cell() / 1000, s.lakes(), s.lakeCells(),
                s.lakeCells() * area / 1e6, s.sealedWaters(), s.wetCells(), s.buriedCells())), false);
        return s.wetCells();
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
        int x = (int) Math.floor(at.x);
        int z = (int) Math.floor(at.z);
        int real = ctx.getSource().getLevel().getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        Watercourses.Ref ref = p.courses().of(cell);
        Geography geo = Places.of(ctx.getSource().getLevel());
        WaterBody named = ref == null || geo == null ? null : geo.nearest(x, z, ref.kind(), 96);
        String name = named == null ? "" : String.format(" It is %s, a %s about %d blocks long.", named.title(),
                named.kind().id, named.length());
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                "Cell [%d, %d]: ground y %d (here %d), catchment %.0f cells; %s%s. It drains to the sea in about %d blocks.%s",
                g.col(cell), g.row(cell), g.surface()[cell], real, plan.catchment(cell), water, toward, steps * g.cell(),
                name)), false);
        return steps;
    }

    private static int nearest(CommandContext<CommandSourceStack> ctx, boolean go) {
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
                        if (go) {
                            visit(ctx.getSource(), n[0], y, n[1], ch.flow(k), kind.equals("tunnel"));
                        }
                        return 1;
                    }
                }
            }
        }
        ctx.getSource().sendFailure(Component.literal("No " + kind + " within " + SEARCH * g.cell() + " blocks."));
        return 0;
    }

    /** Puts the source's entity where it can see the place: inside a tunnel looking downstream, else above and behind it. */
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

    private static String compass(double[] f) {
        String[] names = {"east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east"};
        double a = Math.atan2(f[1], f[0]);
        return names[Math.floorMod((int) Math.round(a / (Math.PI / 4)), 8)];
    }
}
