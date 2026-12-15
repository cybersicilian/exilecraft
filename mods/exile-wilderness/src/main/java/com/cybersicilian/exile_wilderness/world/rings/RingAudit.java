package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.ClimateMatch.Niche;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /exile_wilderness rings audit: how well the ringed map keeps the climate map's climate and ground. It samples a grid
 * over the border, compares each column's ring biome with the biome the climate map put there, and counts breaks.
 *
 * <ul>
 * <li><b>swapped</b>: columns whose biome the rings changed.</li>
 * <li><b>unfit</b>: swaps whose stand-in doesn't fit the original (ClimateMatch.fits), and of those, <b>snow</b>
 * breaks (snow where it rained, or the reverse).</li>
 * <li><b>frozen beside hot</b>: neighbouring columns, one snowy and one hot (base temperature 1.0 or more), on the
 * climate map and on the ringed map. The rings should add none.</li>
 * <li><b>gating biomes</b>: how many of the rings' guaranteed biomes the grid met, which it missed, and how many
 * anchor cells were sited for them and forced. On the sphere the outer rings hold fewer cells (#1615); every gating
 * biome should still be met.</li>
 * </ul>
 */
public final class RingAudit {
    private RingAudit() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("rings").then(Commands.literal("audit").executes(RingAudit::run))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getServer().overworld();
        if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource rings)
                || rings.layout() == null) {
            ctx.getSource().sendFailure(Component.literal("The overworld has no rings."));
            return 0;
        }
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        int radius = rings.layout().rings.get(rings.layout().rings.size() - 1).outer();
        String report = audit(rings, sampler, radius, 96);
        ExileWilderness.LOGGER.info("Rings audit: {}", report);
        ctx.getSource().sendSuccess(() -> Component.literal(report), false);
        return 1;
    }

    static String audit(RingBiomeSource rings, Climate.Sampler sampler, int radius, int spacing) {
        Map<Holder<Biome>, Niche> niches = rings.niches();
        int n = radius * 2 / spacing + 1;
        Holder<Biome>[][] nat = grid(n);
        Holder<Biome>[][] ring = grid(n);
        int land = 0, swapped = 0, unfit = 0, snow = 0;
        double dist = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int x = -radius + i * spacing, z = -radius + j * spacing;
                Holder<Biome> a = rings.delegate().getNoiseBiome(x >> 2, 20, z >> 2, rings.climate(sampler));
                Holder<Biome> b = rings.getNoiseBiome(x >> 2, 20, z >> 2, sampler);
                nat[i][j] = a;
                ring[i][j] = b;
                if (rings.kindOf(a) == RingBiomeSource.Kind.PASS) {
                    continue;
                }
                land++;
                if (a.equals(b)) {
                    continue;
                }
                swapped++;
                Niche na = niche(niches, a), nb = niche(niches, b);
                double d = ClimateMatch.distance(na, nb);
                dist += d;
                if (d > ClimateMatch.FITS) {
                    unfit++;
                }
                if (na.snowy() != nb.snowy()) {
                    snow++;
                }
            }
        }
        return String.format("%d land columns, %d swapped (%.1f%%); mean stand-in distance %.2f; unfit %d (%.1f%% of swaps), "
                        + "snow breaks %d; frozen beside hot: climate map %d, rings %d; %s",
                land, swapped, 100.0 * swapped / Math.max(1, land), dist / Math.max(1, swapped), unfit,
                100.0 * unfit / Math.max(1, swapped), snow, frozenBesideHot(nat, niches), frozenBesideHot(ring, niches),
                gating(rings.layout(), ring));
    }

    /**
     * Whether every gating biome made it onto the map (#1615: the cells are laid on the sphere, so the outer rings
     * hold fewer): how many the grid met, which it missed, and the anchor cells sited for them and forced.
     */
    static String gating(RingLayout layout, Holder<Biome>[][] ring) {
        Set<Holder<Biome>> seen = new HashSet<>();
        for (Holder<Biome>[] row : ring) {
            seen.addAll(Arrays.asList(row));
        }
        Set<Holder<Biome>> anchored = new HashSet<>();
        layout.anchors.values().forEach(a -> anchored.add(a.biome()));
        List<String> missing = new ArrayList<>();
        List<String> unanchored = new ArrayList<>();
        int gates = 0;
        for (RingLayout.Ring r : layout.rings) {
            for (Holder<Biome> b : r.guaranteed()) {
                gates++;
                if (!seen.contains(b)) {
                    missing.add(RingBiomeSource.keyName(b));
                }
                if (!anchored.contains(b)) {
                    unanchored.add(RingBiomeSource.keyName(b));
                }
            }
        }
        return String.format("gating biomes on the grid %d of %d%s; anchor cells %d (%d forced)%s",
                gates - missing.size(), gates, missing.isEmpty() ? "" : " (missing " + String.join(", ", missing) + ")",
                layout.anchors.size(), layout.forced.size(),
                unanchored.isEmpty() ? "" : ", none for " + String.join(", ", unanchored));
    }

    private static int frozenBesideHot(Holder<Biome>[][] g, Map<Holder<Biome>, Niche> niches) {
        int count = 0;
        for (int i = 0; i < g.length; i++) {
            for (int j = 0; j < g.length; j++) {
                if (i + 1 < g.length && clash(niche(niches, g[i][j]), niche(niches, g[i + 1][j]))) {
                    count++;
                }
                if (j + 1 < g.length && clash(niche(niches, g[i][j]), niche(niches, g[i][j + 1]))) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean clash(Niche a, Niche b) {
        return (a.snowy() && b.temperature() >= 1.0) || (b.snowy() && a.temperature() >= 1.0);
    }

    private static Niche niche(Map<Holder<Biome>, Niche> niches, Holder<Biome> b) {
        Niche n = niches.get(b);
        return n != null ? n : RingNiches.own(b);
    }

    @SuppressWarnings("unchecked")
    private static Holder<Biome>[][] grid(int n) {
        return (Holder<Biome>[][]) new Holder[n][n];
    }
}
