package com.cybersicilian.exile_wilderness.world.sea;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /exile_wilderness sea soundings [radius]}: how the sea round you divides into shelf and deeps, and the deepest
 * floor before and after the sounding, how much of the sea opens onto the Fathom and its deepest floor, for tuning data/exile_wilderness/sea/deeps.json. Reads the overworld's wired
 * terrain (the floor before its roughness), so it works from any dimension and loads no chunk.
 */
public final class SeaCommands {
    private static final int SEA = 63;

    private SeaCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("sea")
                        .then(Commands.literal("soundings").executes(c -> soundings(c, 4096))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(256, 12000))
                                        .executes(c -> soundings(c, IntegerArgumentType.getInteger(c, "radius")))))));
    }

    private static int soundings(CommandContext<CommandSourceStack> c, int radius) {
        CommandSourceStack src = c.getSource();
        if (Double.isNaN(SeaDeeps.floor(0, 0))) {
            src.sendFailure(Component.literal("The overworld's deep sea isn't wired (see the log, and sea/deeps.json)."));
            return 0;
        }
        Vec3 at = src.getPosition();
        int step = Math.max(32, radius / 128);
        int samples = 0, sea = 0, deeps = 0, open = 0;
        double abyss = 0;
        int ax = 0, az = 0;
        double sum = 0, sumBefore = 0;
        double deepest = SEA, deepestBefore = SEA;
        int dx = 0, dz = 0;
        // Depth bands of the sunk floor: under 24 (sunlit), to 48, to 72, to 96, past 96.
        int[] bands = new int[5];
        for (int x = -radius; x <= radius; x += step) {
            for (int z = -radius; z <= radius; z += step) {
                int bx = (int) at.x + x;
                int bz = (int) at.z + z;
                samples++;
                double before = SeaDeeps.naturalFloor(bx, bz);
                if (before >= SEA) {
                    continue;
                }
                double now = SeaDeeps.floor(bx, bz);
                sea++;
                sum += SEA - now;
                sumBefore += SEA - before;
                if (now < before - 0.5) {
                    deeps++;
                }
                if (SeaDeeps.share(bx, bz) >= 1) {
                    open++;
                    double f = SeaDeeps.fathomFloor(bx, bz);
                    if (f < abyss) {
                        abyss = f;
                        ax = bx;
                        az = bz;
                    }
                }
                bands[(int) Math.min(4, Math.max(0, (SEA - now) / 24))]++;
                deepestBefore = Math.min(deepestBefore, before);
                if (now < deepest) {
                    deepest = now;
                    dx = bx;
                    dz = bz;
                }
            }
        }
        if (sea == 0) {
            src.sendFailure(Component.literal("No sea within " + radius + "."));
            return 0;
        }
        int total = sea;
        String head = String.format(Locale.ROOT,
                "Within %d (every %d): %d of %d samples are sea (%.1f%%); %.1f%% of the sea is past the shelf. "
                        + "Mean depth %.0f (was %.0f); deepest floor y %.0f at %d, %d (was y %.0f).",
                radius, step, sea, samples, 100.0 * sea / samples, 100.0 * deeps / total, sum / total, sumBefore / total,
                deepest, dx, dz, deepestBefore);
        String split = String.format(Locale.ROOT,
                "  by depth: to 24 %.0f%%, to 48 %.0f%%, to 72 %.0f%%, to 96 %.0f%%, deeper %.0f%%",
                100.0 * bands[0] / total, 100.0 * bands[1] / total, 100.0 * bands[2] / total, 100.0 * bands[3] / total,
                100.0 * bands[4] / total);
        src.sendSuccess(() -> Component.literal(head), false);
        src.sendSuccess(() -> Component.literal(split), false);
        String fathom = !SeaDeeps.fathomOpen() ? "  the Fathom: closed (sea/deeps.json)" : String.format(Locale.ROOT,
                "  the Fathom: %.1f%% of the sea opens onto the abyss; deepest floor y %.0f at %d, %d",
                100.0 * open / total, abyss, ax, az);
        src.sendSuccess(() -> Component.literal(fathom), false);
        return deeps;
    }
}
