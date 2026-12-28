package com.cybersicilian.exile.rules;

import com.cybersicilian.exile.rules.RoomClimate.Effects;
import com.cybersicilian.exile.rules.RoomClimate.Outdoor;
import com.cybersicilian.exile.rules.RoomClimate.Reading;
import java.util.ArrayList;
import java.util.List;

/** Steady-state heat and moisture exchange. Solve once at scan time, then reuse the weights as weather changes. */
public final class Ventilation {
    public static final int MAX_ROOMS = 8;
    private static final double PER_FACE = 12;
    private Ventilation() {}

    /** One open block face. A two-block door contributes two faces. */
    public record Link(int a, int b) {}
    public record Room(Effects sealed, int outsideFaces, boolean crossDraft) {}
    public record Share(Effects sealed, double weight) {}
    public record Mix(int outsideFaces, int sharedFaces, boolean crossDraft,
                      double local, double outdoor, List<Share> others) {
        public static final Mix STILL = new Mix(0, 0, false, 1, 0, List.of());
        public Mix { others = List.copyOf(others); }

        public Reading blend(Reading here, Outdoor out, double sun) {
            if (this == STILL) return here;
            double t = local * here.tempC() + outdoor * out.tempC();
            double h = local * here.humidity() + outdoor * Math.clamp(out.humidity(), 0.0, 1.0);
            for (Share share : others) {
                var air = RoomClimate.sealed(share.sealed, out, sun);
                t += share.weight * air.tempC();
                h += share.weight * air.humidity();
            }
            return new Reading(Math.clamp(t, -30, 60), Math.clamp(h, 0, 1));
        }
    }

    /**
     * Each room tends toward its own sealed climate in proportion to its volume. An interior link
     * transfers equal and opposite amounts. Opposed exterior openings draw extra outdoor air.
     * Eliminate the other rooms from this strictly diagonally dominant balance to get room zero's mix.
     */
    public static Mix solve(List<Room> rooms, List<Link> links) {
        int n = rooms.size();
        if (n < 1 || n > MAX_ROOMS) throw new IllegalArgumentException("Room count outside scan budget");
        Room root = rooms.getFirst();
        if (links.isEmpty() && root.outsideFaces == 0) return Mix.STILL;
        double[][] a = new double[n][2 * n + 1];
        for (int i = 0; i < n; i++) {
            Room room = rooms.get(i);
            if (room.outsideFaces < 0 || !room.sealed.enclosed()) throw new IllegalArgumentException("Invalid room");
            double capacity = Math.max(16, room.sealed.volume());
            double draft = room.outsideFaces * PER_FACE * (room.crossDraft ? 1.5 : 1);
            a[i][i] = capacity + draft;
            a[i][n + i] = capacity;
            a[i][2 * n] = draft;
        }
        int shared = 0;
        for (Link link : links) {
            int i = link.a, j = link.b;
            if (i == j) continue;
            if (i == 0 || j == 0) shared++;
            a[i][i] += PER_FACE;
            a[j][j] += PER_FACE;
            a[i][j] -= PER_FACE;
            a[j][i] -= PER_FACE;
        }
        if (shared == 0 && root.outsideFaces == 0) return Mix.STILL;
        for (int k = n - 1; k > 0; k--) {
            for (int i = 0; i < k; i++) {
                double factor = a[i][k] / a[k][k];
                for (int j = 0; j <= 2 * n; j++) a[i][j] -= factor * a[k][j];
            }
        }
        List<Share> shares = new ArrayList<>();
        for (int i = 1; i < n; i++) {
            if (a[0][n + i] > 0) shares.add(new Share(rooms.get(i).sealed, a[0][n + i] / a[0][0]));
        }
        return new Mix(root.outsideFaces, shared, root.crossDraft, a[0][n] / a[0][0], a[0][2 * n] / a[0][0], shares);
    }
}
