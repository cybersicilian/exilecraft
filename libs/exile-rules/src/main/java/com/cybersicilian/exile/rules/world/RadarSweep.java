package com.cybersicilian.exile.rules.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The pack's one radar (Create Things and Misc's, DESIGN-CALLS "One radar", 2026-11-30) sweeps for nests: of the
 * nests a level knows, the nearest few within its reach, where round the player each one's cue sits, and how full its
 * dial is. Pure rules, no Minecraft types; Exile Core's {@code NestRadar} runs them on the nests the pollution step
 * last found, so a sweep reads a list and never the world.
 */
public final class RadarSweep {
    private RadarSweep() {}

    /** A nest the sweep found: its index in the list it was given, and its flat (x, z) distance from the player. */
    public record Blip(int index, double distance) {}

    /**
     * The {@code most} nearest of {@code nests} ({@code {x, z}} block columns, measured from their centres) within
     * {@code reach} blocks of ({@code px}, {@code pz}) on the flat, nearest first.
     */
    public static List<Blip> nearest(double px, double pz, List<int[]> nests, double reach, int most) {
        List<Blip> out = new ArrayList<>();
        for (int i = 0; i < nests.size(); i++) {
            double dx = nests.get(i)[0] + 0.5 - px, dz = nests.get(i)[1] + 0.5 - pz, d = Math.sqrt(dx * dx + dz * dz);
            if (d <= reach) out.add(new Blip(i, d));
        }
        out.sort(Comparator.comparingDouble(Blip::distance));
        return out.size() > Math.max(0, most) ? List.copyOf(out.subList(0, Math.max(0, most))) : out;
    }

    /**
     * Where the cue for a nest at column ({@code nx}, {@code nz}) sits: {@code {dx, dz}}, {@code arm} blocks from the
     * player straight toward it, so each mark points the way to walk. {@code {0, 0}} for a nest underfoot.
     */
    public static double[] pointer(double px, double pz, int nx, int nz, double arm) {
        double dx = nx + 0.5 - px, dz = nz + 0.5 - pz, d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1e-9) return new double[] {0, 0};
        return new double[] {dx / d * arm, dz / d * arm};
    }

    /** The dial's share for a nest {@code distance} away: full underfoot, empty at the edge of {@code reach}. */
    public static double closeness(double distance, double reach) {
        if (reach <= 0) return 0;
        return Math.max(0, Math.min(1, 1 - distance / reach));
    }
}
