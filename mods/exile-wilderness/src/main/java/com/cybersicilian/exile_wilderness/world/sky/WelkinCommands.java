package com.cybersicilian.exile_wilderness.world.sky;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /exile_wilderness welkin survey [radius]}: how much land pierces the cloud deck round you, and the highest
 * summits, for tuning data/exile_wilderness/sky/welkin.json. {@code /exile_wilderness welkin peak}: the nearest summit
 * above the clouds. Both read the overworld's wired terrain (heights before the crags), so they work from any dimension.
 */
public final class WelkinCommands {
    private WelkinCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("welkin")
                        .then(Commands.literal("survey").executes(c -> survey(c, 4096))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(256, 12000))
                                        .executes(c -> survey(c, IntegerArgumentType.getInteger(c, "radius")))))
                        .then(Commands.literal("peak").executes(WelkinCommands::peak))));
    }

    private record Summit(int x, int z, double height) {
    }

    private static int survey(CommandContext<CommandSourceStack> c, int radius) {
        if (Double.isNaN(SkyWiring.ground(0, 0))) {
            c.getSource().sendFailure(Component.literal("The overworld isn't wired for the Welkin (see the log)."));
            return 0;
        }
        Vec3 at = c.getSource().getPosition();
        int step = Math.max(32, radius / 128);
        int land = 0;
        int intoDeck = 0;
        int pierce = 0;
        List<Summit> summits = new ArrayList<>();
        for (int x = -radius; x <= radius; x += step) {
            for (int z = -radius; z <= radius; z += step) {
                int bx = (int) at.x + x;
                int bz = (int) at.z + z;
                double h = SkyWiring.ground(bx, bz);
                if (SkyWiring.naturalGround(bx, bz) >= 63) {
                    land++;
                }
                if (h >= Welkin.DECK_BASE) {
                    intoDeck++;
                }
                if (h >= Welkin.SEA_TOP) {
                    pierce++;
                    summits.add(new Summit(bx, bz, h));
                }
            }
        }
        summits.sort(Comparator.comparingDouble(Summit::height).reversed());
        List<Summit> top = new ArrayList<>();
        for (Summit s : summits) {
            if (top.size() >= 5) {
                break;
            }
            if (top.stream().noneMatch(t -> Math.hypot(t.x - s.x, t.z - s.z) < 512)) {
                top.add(s);
            }
        }
        CommandSourceStack src = c.getSource();
        String line = String.format(Locale.ROOT,
                "Within %d (every %d): %d land samples; %d reach the deck (%.1f%%), %d stand above the cloud sea (%.1f%%).",
                radius, step, land, intoDeck, pct(intoDeck, land), pierce, pct(pierce, land));
        src.sendSuccess(() -> Component.literal(line), false);
        for (Summit s : top) {
            src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "  summit at %d, %d: ground %.0f (was %.0f)",
                    s.x, s.z, s.height, SkyWiring.naturalGround(s.x, s.z))), false);
        }
        return pierce;
    }

    private static int peak(CommandContext<CommandSourceStack> c) {
        Vec3 at = c.getSource().getPosition();
        Summit best = null;
        for (int r = 64; r <= 4096 && best == null; r *= 2) {
            for (int x = -r; x <= r; x += 32) {
                for (int z = -r; z <= r; z += 32) {
                    double h = SkyWiring.ground((int) at.x + x, (int) at.z + z);
                    if (h >= Welkin.SEA_TOP && (best == null || h > best.height)) {
                        best = new Summit((int) at.x + x, (int) at.z + z, h);
                    }
                }
            }
        }
        if (best == null) {
            c.getSource().sendFailure(Component.literal("No ground above the clouds within 4,096."));
            return 0;
        }
        Summit s = best;
        c.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Summit near %d, %d: ground about %.0f, %.0f blocks off.", s.x, s.z, s.height,
                Math.hypot(s.x - at.x, s.z - at.z))), false);
        return (int) s.height;
    }

    private static double pct(int part, int whole) {
        return whole == 0 ? 0 : 100.0 * part / whole;
    }
}
