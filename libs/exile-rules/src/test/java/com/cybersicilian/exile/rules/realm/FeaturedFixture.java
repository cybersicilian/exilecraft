package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.history.Genesis;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.Land.Crossing;

import java.util.*;

/**
 * {@link RealmFixture}'s map with its land read as Wilderness reads a real one (docs/lore-generation.md): rivers with
 * fords, floodplains and confluences through the low lands, passes over every ridge border, peaks, ore and caves in
 * the ridges, harbours on the coast, marsh, and one Starfall crater near the middle. Each feature a people might
 * settle by has a free site on it. Founding seats come from {@link Genesis#seats}, by what each people wants, inside
 * the same heartlands the plain fixture uses.
 */
public final class FeaturedFixture {
    private static final Set<Kind> SETTLED = EnumSet.of(Kind.FORD, Kind.CONFLUENCE, Kind.HARBOUR, Kind.ORE, Kind.CAVE,
            Kind.FLOODPLAIN, Kind.MARSH, Kind.RIVER, Kind.PEAK, Kind.CRATER);
    private static final String[] ORES = {"silver", "iron", "copper", "tin", "lead"};
    private static final String[] RIVERS = {"Greywater", "Ashbourne", "Lune", "Wend", "Tarrow", "Sile", "Corran",
            "Esk", "Frome", "Meave"};

    private FeaturedFixture() {
    }

    public static RealmFixture.Setup setup(long seed, int landCount) {
        double[][] pts = RealmFixture.points(seed, landCount);
        List<Land> lands = feature(seed, pts, RealmFixture.lands(seed, pts));
        TurnConfig c = RealmFixture.config(seed);
        RealmState g = Genesis.build(lands, Genesis.seats(lands, quotas(pts), c, 3), c);
        return new RealmFixture.Setup(lands, c, g, Genesis.world(lands, g, c));
    }

    private static List<Genesis.Quota> quotas(double[][] p) {
        Map<CultureId, Set<LandId>> home = new HashMap<>();
        for (int i = 0; i < p.length; i++) home.computeIfAbsent(RealmFixture.peopleAt(p[i]), k -> new TreeSet<>()).add(new LandId(i));
        return List.of(
                new Genesis.Quota(RealmFixture.SETTLER, 5, home.getOrDefault(RealmFixture.SETTLER, Set.of())),
                new Genesis.Quota(RealmFixture.HOLLOWED, 3, home.getOrDefault(RealmFixture.HOLLOWED, Set.of())),
                new Genesis.Quota(RealmFixture.ARTIFICER, 2, home.getOrDefault(RealmFixture.ARTIFICER, Set.of())),
                new Genesis.Quota(RealmFixture.GLEANING, 2, home.getOrDefault(RealmFixture.GLEANING, Set.of())),
                new Genesis.Quota(RealmFixture.STARWATCH, 1, Set.of()));
    }

    static List<Land> feature(long seed, double[][] p, List<Land> plain) {
        int n = plain.size();
        boolean[] river = new boolean[n];
        int crater = 0;
        for (int i = 0; i < n; i++) {
            String k = plain.get(i).kindTag();
            double r = Dice.roll(seed, i, 5, 0, 0);
            river[i] = (k.equals("plain") || k.equals("forest") || k.equals("marsh")) ? r < 0.6 : k.equals("coast") && r < 0.3;
            if (RealmFixture.d2(p[i], new double[]{0.5, 0.5}) < RealmFixture.d2(p[crater], new double[]{0.5, 0.5})) crater = i;
        }
        List<Land> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Land l = plain.get(i);
            String kind = l.kindTag();
            int x = (int) ((p[i][0] - 0.5) * 8000);
            int z = (int) ((p[i][1] - 0.5) * 8000);
            List<Feature> fs = new ArrayList<>();
            String stem = l.name().substring(0, Math.min(4, l.name().length()));
            if (river[i]) {
                String rv = "the " + RIVERS[Dice.pick(seed, i, 5, 0, 1, RIVERS.length)];
                fs.add(new Feature(Kind.RIVER, rv, "", x, z));
                if (!kind.equals("marsh") && !kind.equals("coast")) fs.add(new Feature(Kind.FORD, stem + " Ford", "", x + 40, z));
                if ((kind.equals("plain") || kind.equals("marsh")) && Dice.roll(seed, i, 5, 0, 2) < 0.5) {
                    fs.add(new Feature(Kind.FLOODPLAIN, "", "", x - 60, z + 30));
                }
                long rivers = l.neighbours().stream().filter(nb -> river[nb.v()]).count();
                if (rivers >= 2 && Dice.roll(seed, i, 5, 0, 3) < 0.5) fs.add(new Feature(Kind.CONFLUENCE, "", "", x, z + 50));
            }
            if (kind.equals("marsh")) fs.add(new Feature(Kind.MARSH, "", "", x + 20, z - 20));
            if (kind.equals("coast")) {
                fs.add(new Feature(Kind.COAST, "", "", x, z - 80));
                if (Dice.roll(seed, i, 5, 0, 4) < 0.7) fs.add(new Feature(Kind.HARBOUR, stem + " Haven", "", x + 30, z - 70));
            }
            if (kind.equals("ridge")) {
                fs.add(new Feature(Kind.PEAK, stem + " Pike", "", x, z + 10));
                fs.add(new Feature(Kind.ORE, "", ORES[Dice.pick(seed, i, 5, 0, 5, ORES.length)], x - 30, z + 40));
                if (Dice.roll(seed, i, 5, 0, 6) < 0.5) fs.add(new Feature(Kind.CAVE, "", "", x + 50, z + 60));
            }
            if (i == crater) fs.add(new Feature(Kind.CRATER, "the Starfall crater", "", x, z));
            List<Land.Link> links = new ArrayList<>();
            for (LandId nb : l.neighbours()) {
                int j = nb.v();
                boolean ridge = kind.equals("ridge") || plain.get(j).kindTag().equals("ridge");
                Crossing c = ridge ? Crossing.PASS
                        : river[i] && river[j] ? (has(plain, river, i) && has(plain, river, j) ? Crossing.FORD : Crossing.BRIDGE)
                        : kind.equals("coast") && plain.get(j).kindTag().equals("coast") ? Crossing.SEA : Crossing.OPEN;
                Optional<Integer> at = Optional.empty();
                if (c == Crossing.PASS) {
                    fs.add(new Feature(Kind.PASS, stem + " Pass to " + plain.get(j).name(), "", x + j, z - j));
                    at = Optional.of(fs.size() - 1);
                } else if (c == Crossing.FORD) at = index(fs, Kind.FORD);
                else if (c == Crossing.BRIDGE) at = index(fs, Kind.RIVER);
                else if (c == Crossing.SEA) at = index(fs, Kind.HARBOUR);
                links.add(new Land.Link(nb, c, at));
            }
            List<Land.SiteSlot> slots = new ArrayList<>(List.of(new Land.SiteSlot(0, kind)));
            for (int f = 0; f < fs.size(); f++) {
                if (SETTLED.contains(fs.get(f).kind())) slots.add(new Land.SiteSlot(slots.size(), kind, Optional.of(f)));
            }
            out.add(new Land(l.id(), l.regionKey(), l.name(), l.ring(), kind, l.capacity(), links, slots, fs));
        }
        return out;
    }

    /** A river land has a ford when it is neither marsh nor coast. */
    private static boolean has(List<Land> plain, boolean[] river, int i) {
        String k = plain.get(i).kindTag();
        return river[i] && !k.equals("marsh") && !k.equals("coast");
    }

    private static Optional<Integer> index(List<Feature> fs, Kind k) {
        for (int i = 0; i < fs.size(); i++) if (fs.get(i).is(k)) return Optional.of(i);
        return Optional.empty();
    }

    /** A feature in words, as a test prints it. */
    static String words(Feature f) {
        String what = f.kind().name().toLowerCase(Locale.ROOT);
        if (f.is(Kind.ORE)) return "the " + f.tag() + " vein";
        return f.name().isBlank() ? "the " + what : f.name() + " (" + what + ")";
    }
}
