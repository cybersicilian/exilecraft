package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile_wilderness.geo.RegionOutline.Step;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * How two neighbouring regions meet (docs/lore-generation.md: open ground, a ford, a bridge site, a pass, a sea lane),
 * read along the lattice steps of their shared border (RegionOutline), first match wins:
 * <ol>
 *   <li><b>Sea</b>: no step has land at both ends, so they meet only across open water.</li>
 *   <li><b>Pass</b>: the border runs through high ground. Even its lowest point stands highGround over the sea, and its
 *   highest stands saddle over that, so it is a ridge; the pass is its lowest point, where the way over is.</li>
 *   <li><b>Ford or bridge</b>: a river parts them. Of the steps with land at both ends, at least alongShare cross a river
 *   within riverReach of the border (the plan's rivers, and river biomes, which claims stop at). The crossing is the
 *   narrowest of those: a ford up to fordWidth wide, else a bridge.</li>
 *   <li><b>Open</b> ground otherwise, where the border's land lies nearest its middle.</li>
 * </ol>
 * A river that flows out of one region into the other, with the border beside it dry, is open ground: it joins the two,
 * it doesn't part them. The steps are the same from either side, so the answer is too. Heights are read at each land
 * step's middle, on the border (SurfaceHeights: the plan's surface); reaches and middles are measured on the ball.
 */
final class RegionCrossings {
    /** A crossing: its kind, where it is, and the river it spans, named, when it is a ford or a bridge. */
    record Crossing(Land.Crossing kind, int x, int z, Optional<WaterBody> river) {
    }

    private final Geography geo;
    private final Terrain terrain;
    private final Ball ball;
    private final SurfaceHeights heights;
    private final PlannedRivers rivers;
    private final FeatureTuning tuning;

    RegionCrossings(Geography geo, Ball ball, SurfaceHeights heights, PlannedRivers rivers, FeatureTuning tuning) {
        this.geo = geo;
        this.terrain = geo.terrain();
        this.ball = ball;
        this.heights = heights;
        this.rivers = rivers;
        this.tuning = tuning;
    }

    /** The crossing along a border's steps; empty when there are none (the regions don't touch). */
    Optional<Crossing> read(List<Step> border) {
        if (border.isEmpty()) {
            return Optional.empty();
        }
        List<Step> land = new ArrayList<>();
        for (Step s : border) {
            if (terrain.ground(s.ix(), s.iz()) != Ground.OCEAN && terrain.ground(s.ox(), s.oz()) != Ground.OCEAN) {
                land.add(s);
            }
        }
        if (land.isEmpty()) {
            Step at = middle(border);
            return Optional.of(new Crossing(Land.Crossing.SEA, at.midX(), at.midZ(), Optional.empty()));
        }
        Optional<Crossing> pass = pass(land);
        if (pass.isPresent()) {
            return pass;
        }
        Optional<Crossing> river = river(land);
        if (river.isPresent()) {
            return river;
        }
        Step at = middle(land);
        return Optional.of(new Crossing(Land.Crossing.OPEN, at.midX(), at.midZ(), Optional.empty()));
    }

    private Optional<Crossing> pass(List<Step> land) {
        Step low = null;
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (Step s : land) {
            int h = heights.at(s.midX(), s.midZ());
            if (h < lo) {
                lo = h;
                low = s;
            }
            hi = Math.max(hi, h);
        }
        if (lo - terrain.seaLevel() < tuning.highGround() || hi - lo < tuning.saddle()) {
            return Optional.empty();
        }
        return Optional.of(new Crossing(Land.Crossing.PASS, low.midX(), low.midZ(), Optional.empty()));
    }

    /** A river crossing on a step: how wide, where, and whose (a planned river's index, or -1 for river ground). */
    private record Wet(double width, int x, int z, int planned) {
    }

    private Optional<Crossing> river(List<Step> land) {
        List<Wet> wet = new ArrayList<>();
        List<Step> at = new ArrayList<>();
        for (Step s : land) {
            Wet w = wet(s);
            if (w != null) {
                wet.add(w);
                at.add(s);
            }
        }
        if (wet.isEmpty() || wet.size() < tuning.alongShare() * land.size()) {
            return Optional.empty();
        }
        double[] mid = centre(land);
        int best = 0;
        for (int i = 1; i < wet.size(); i++) {
            double d = wet.get(i).width() - wet.get(best).width();
            if (d < 0 || d == 0 && chord(at.get(i), mid) < chord(at.get(best), mid)) {
                best = i;
            }
        }
        Wet w = wet.get(best);
        Land.Crossing kind = w.width() <= tuning.fordWidth() ? Land.Crossing.FORD : Land.Crossing.BRIDGE;
        return Optional.of(new Crossing(kind, w.x(), w.z(), body(w)));
    }

    /** The widest river a step crosses, read riverReach into each region; null when it crosses none. */
    private Wet wet(Step s) {
        double len = Math.hypot(s.ox() - s.ix(), s.oz() - s.iz());
        double ux = (s.ox() - s.ix()) / len;
        double uz = (s.oz() - s.iz()) / len;
        double reach = tuning.riverReach() / Math.max(1e-6, ball.step(s.midX(), s.midZ(), ux, uz));
        double ax = s.ix() - ux * reach;
        double az = s.iz() - uz * reach;
        double bx = s.ox() + ux * reach;
        double bz = s.oz() + uz * reach;
        Wet out = null;
        Optional<PlannedRivers.Cut> cut = rivers.widest(ax, az, bx, bz);
        if (cut.isPresent()) {
            out = new Wet(cut.get().width(), cut.get().x(), cut.get().z(), cut.get().river());
        }
        Optional<RiverGround.Run> run = RiverGround.widest(terrain, ax, az, bx, bz, tuning.scan());
        if (run.isPresent() && (out == null || run.get().width() > out.width())) {
            out = new Wet(run.get().width(), run.get().x(), run.get().z(), -1);
        }
        return out;
    }

    /** The named river a crossing spans: the plan's, or the one the place index traces on the river ground. */
    private Optional<WaterBody> body(Wet w) {
        if (w.planned() >= 0) {
            return Optional.of(rivers.rivers().get(w.planned()).body());
        }
        return Optional.ofNullable(geo.waterAt(w.x(), w.z())).filter(b -> b.kind() == WaterBody.Kind.RIVER);
    }

    /** The step nearest the middle of a stretch of border (measured on the ball); the first such on a tie. */
    private Step middle(List<Step> steps) {
        double[] mid = centre(steps);
        Step best = steps.get(0);
        for (Step s : steps) {
            if (chord(s, mid) < chord(best, mid)) {
                best = s;
            }
        }
        return best;
    }

    /** The mean of the steps' middles as points on the ball (or the map, when flat). */
    private double[] centre(List<Step> steps) {
        double[] m = new double[3];
        for (Step s : steps) {
            double[] p = ball.point(s.midX(), s.midZ());
            for (int a = 0; a < 3; a++) {
                m[a] += p[a] / steps.size();
            }
        }
        return m;
    }

    private double chord(Step s, double[] to) {
        double[] p = ball.point(s.midX(), s.midZ());
        double dx = p[0] - to[0];
        double dy = p[1] - to[1];
        double dz = p[2] - to[2];
        return dx * dx + dy * dy + dz * dz;
    }
}
