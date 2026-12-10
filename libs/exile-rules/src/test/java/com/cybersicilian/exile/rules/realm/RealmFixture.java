package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.history.Genesis;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.BeastKind;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.RankNames;
import com.cybersicilian.exile.rules.realm.people.SuccessionLaw;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.*;

/**
 * A small irregular region map and the four landed peoples plus Starwatch, as test data. Lands are seeded points
 * joined to their 2 to 4 nearest (so sizes and degrees vary), with a culture's heartland by position: the Hollowed
 * dominion in the east, the Artificers north-west, the Gleaning south-west, Settlers between.
 */
public final class RealmFixture {
    public static final CultureId SETTLER = new CultureId("settler");
    public static final CultureId HOLLOWED = new CultureId("hollowed");
    public static final CultureId ARTIFICER = new CultureId("artificer");
    public static final CultureId GLEANING = new CultureId("gleaning");
    public static final CultureId STARWATCH = new CultureId("starwatch");
    /** A roster like the pack's: each kind dens where its land offers, raids in its reach, and names its slayer. */
    public static final List<BeastKind> BEASTS = List.of(
            new BeastKind("brood_mother", List.of(Kind.CAVE), false, 90, 2, 8, 60, "epithet.the_broodbane"),
            new BeastKind("mire_ooze", List.of(Kind.MARSH), true, 70, 1, 8, 50, "epithet.the_gelbreaker"),
            new BeastKind("star_wyrm", List.of(Kind.CRATER, Kind.VOLCANIC), false, 140, 3, 4, 80,
                    "epithet.the_wyrmslayer"),
            new BeastKind("swarm_queen", List.of(Kind.FLOODPLAIN), true, 80, 2, 6, 60, "epithet.the_swarmbane"));
    private static final String[] KINDS = {"plain", "forest", "marsh", "ridge", "coast"};

    private RealmFixture() {
    }

    public record Setup(List<Land> lands, TurnConfig config, RealmState genesis, WorldView world) {
    }

    public static Setup setup(long seed, int landCount) {
        double[][] pts = points(seed, landCount);
        List<Land> lands = lands(seed, pts);
        TurnConfig c = config(seed);
        RealmState g = Genesis.build(lands, founders(pts), c);
        return new Setup(lands, c, g, Genesis.world(lands, g, c));
    }

    public static double[][] points(long seed, int n) {
        double[][] p = new double[n][2];
        for (int i = 0; i < n; i++) {
            p[i][0] = Dice.roll(seed, i, 1, 0, 0);
            p[i][1] = Dice.roll(seed, i, 1, 0, 1);
        }
        return p;
    }

    static List<Land> lands(long seed, double[][] p) {
        int n = p.length;
        List<Set<Integer>> adj = new ArrayList<>();
        for (int i = 0; i < n; i++) adj.add(new TreeSet<>());
        for (int i = 0; i < n; i++) {
            int k = 2 + Dice.pick(seed, i, 2, 0, 0, 3);
            Integer[] order = new Integer[n];
            for (int j = 0; j < n; j++) order[j] = j;
            final int fi = i;
            Arrays.sort(order, Comparator.comparingDouble(j -> d2(p[fi], p[j])));
            for (int j = 1; j <= k && j < n; j++) {
                adj.get(i).add(order[j]);
                adj.get(order[j]).add(i);
            }
        }
        connect(p, adj);
        List<Land> out = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < n; i++) {
            String kind = KINDS[Dice.pick(seed, i, 3, 0, 0, KINDS.length)];
            int cap = 12 + Dice.pick(seed, i, 3, 0, 1, 44);
            int sites = 1 + Dice.pick(seed, i, 3, 0, 2, 2);
            List<Land.SiteSlot> slots = new ArrayList<>();
            for (int s = 0; s < sites; s++) slots.add(new Land.SiteSlot(s, kind));
            int ring = (int) (Math.sqrt(d2(p[i], new double[]{0.5, 0.5})) * 6);
            out.add(new Land(new LandId(i), "region_" + i, placeName(seed, i, names), ring, kind, cap,
                    adj.get(i).stream().map(LandId::new).toList(), slots));
        }
        return out;
    }

    /** Joins components through their closest pair until the graph is connected. */
    private static void connect(double[][] p, List<Set<Integer>> adj) {
        while (true) {
            int[] comp = new int[p.length];
            Arrays.fill(comp, -1);
            ArrayDeque<Integer> q = new ArrayDeque<>(List.of(0));
            comp[0] = 0;
            while (!q.isEmpty()) for (int v : adj.get(q.poll())) if (comp[v] < 0) { comp[v] = 0; q.add(v); }
            int bi = -1, bj = -1;
            double best = Double.MAX_VALUE;
            for (int i = 0; i < p.length; i++) for (int j = 0; j < p.length; j++) {
                if (comp[i] == 0 && comp[j] < 0 && d2(p[i], p[j]) < best) { best = d2(p[i], p[j]); bi = i; bj = j; }
            }
            if (bi < 0) return;
            adj.get(bi).add(bj);
            adj.get(bj).add(bi);
        }
    }

    static double d2(double[] a, double[] b) {
        return (a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]);
    }

    /** Twelve landed founding houses on spread-out seats, plus the Starwatch order. */
    static List<Genesis.Founder> founders(double[][] p) {
        List<Genesis.Founder> out = new ArrayList<>();
        List<Integer> seats = new ArrayList<>();
        Integer[] order = new Integer[p.length];
        for (int i = 0; i < p.length; i++) order[i] = i;
        Arrays.sort(order, Comparator.comparingDouble(i -> p[i][0] * 0.7 + p[i][1] * 0.3));
        double spacing = 0.18;
        while (seats.size() < 12 && spacing > 0.01) {
            double min = spacing * spacing;
            for (int i : order) {
                if (seats.size() >= 12) break;
                double[] at = p[i];
                if (seats.stream().allMatch(s -> d2(p[s], at) > min) && !seats.contains(i)) seats.add(i);
            }
            spacing *= 0.8;
        }
        for (int s : seats) out.add(new Genesis.Founder(peopleAt(p[s]), new LandId(s)));
        out.add(new Genesis.Founder(STARWATCH, LandId.NONE));
        return out;
    }

    static CultureId peopleAt(double[] xy) {
        if (xy[0] > 0.72) return HOLLOWED;
        if (xy[0] < 0.3) return xy[1] < 0.5 ? ARTIFICER : GLEANING;
        return SETTLER;
    }

    public static TurnConfig config(long seed) {
        SortedMap<CultureId, Culture> m = new TreeMap<>();
        Set<CultureId> friendly = Set.of(SETTLER, ARTIFICER, GLEANING);
        m.put(SETTLER, new Culture(SETTLER, SuccessionLaw.ELDEST_CHILD, 100, 150, 15, 1300, false, false, 60, 2, 24,
                180, 4, true, new TreeSet<>(friendly), new TreeSet<>(Set.of(HOLLOWED)), List.of("plain", "forest"),
                weights(3, 2, 3, 2, 2, 2, 3, 1, 2, 2),
                names("Steading", "March", "Crownland", "Steward", "Marcher", "Crown",
                        List.of("Ashlen", "Brannoc", "Cerrow", "Dovane", "Elsk", "Faerith", "Gorran", "Hesk", "Ilvy",
                                "Jorund", "Kestra", "Lowan", "Merrit", "Nysse", "Orrin", "Pell", "Rosk", "Tamsin",
                                "Aldwen", "Berrin", "Calder", "Dessaly", "Edda", "Fennick", "Galen", "Harla", "Ivo",
                                "Jessamy", "Kell", "Linnet", "Maddock", "Nell", "Oswy", "Perrin", "Quilla", "Ronan",
                                "Sabeth", "Torvin", "Ulla", "Varro", "Wenna", "Yestin", "Brisa", "Corin", "Isra",
                                "Hollis", "Mabry", "Tobin"),
                        List.of("Emberfall", "Ashgrove", "Coldwater", "Stonereach", "Wrenhollow", "Greymantle",
                                "Duskmere", "Larkspire", "Thornwick", "Saltmere"),
                        List.of("Ash", "Cold", "Stone", "Wren", "Grey", "Dusk", "Lark", "Thorn", "Salt", "Ember",
                                "Hart", "Brack", "Fen", "Holl", "Oak", "Rook", "Tarn", "Wether", "Elder", "Marl"),
                        List.of("fall", "grove", "water", "reach", "hollow", "mantle", "mere", "spire", "wick",
                                "moor", "ford", "field", "holt", "combe", "ley", "stead", "wood", "gate", "crest",
                                "well")),
                List.of("#c:ingots/iron", "#c:ingots/silver", "#c:gems/amethyst"),
                List.of(Kind.FORD, Kind.CONFLUENCE, Kind.HARBOUR, Kind.RIVER)));
        m.put(HOLLOWED, new Culture(HOLLOWED, SuccessionLaw.APPOINTED, 300, 220, -10, 1000, true, true, 80, 1, 20,
                140, 3, true, new TreeSet<>(Set.of(HOLLOWED)), new TreeSet<>(Set.of(SETTLER)), List.of("ridge", "marsh"),
                weights(3, 0, 4, 1, 4, 0, 0, 4, 1, 3),
                names("Hollow", "Dominion", "Pale Throne", "Warden", "Voice", "Pale One",
                        List.of("Vesh", "Karrow", "Ullith", "Morn", "Sisk", "Thane", "Oru", "Ghast", "Vael", "Ixen",
                                "Mourne", "Draith", "Hesh", "Quell", "Nix", "Ashka", "Velm", "Corvane", "Isk",
                                "Thrennow", "Pallis", "Sere", "Keth", "Ossery", "Vantha", "Liss", "Graive", "Murr",
                                "Teshk", "Yull", "Dravo", "Siv"),
                        List.of("the Ashen Choir", "the Quiet Ring", "the Unlit", "the Hollow Bell"),
                        List.of("the Ashen ", "the Quiet ", "the Pale ", "the Silent ", "the Hollow ", "the Last ",
                                "the Cold ", "the Sunken ", "the Veiled ", "the Bleak ", "the Waning ", "the Grey "),
                        List.of("Choir", "Ring", "Bell", "Lantern", "Vigil", "Crown", "Mask", "Hand", "Door", "Well",
                                "Tide", "Lamp")),
                List.of("#c:ingots/lead", "#c:gems/obsidian"), List.of(Kind.CAVE, Kind.CRATER, Kind.MARSH)));
        m.put(ARTIFICER, faction(ARTIFICER, SuccessionLaw.ELECTIVE, friendly, List.of("ridge", "coast"),
                List.of(Kind.ORE, Kind.PASS, Kind.HARBOUR),
                names("Works", "Guildhold", "Grand Works", "Foreman", "Guildmaster", "Archwright",
                        List.of("Cogsworth", "Brassa", "Tinne", "Rivet", "Gimble", "Solder", "Ferrule", "Tappet",
                                "Wicket", "Sprocket", "Cotter", "Bezel", "Pinion", "Ratchet", "Shim", "Tamper",
                                "Quillon", "Gauge", "Flux", "Burnish", "Caliper", "Dowel", "Hasp", "Mandrel", "Pawl",
                                "Spindle", "Toggle", "Vernier", "Grommet", "Lathe"),
                        List.of("Gearhouse", "Brasswell", "Copperline", "Lanternwright"),
                        List.of("Brass", "Copper", "Iron", "Tin", "Lantern", "Spring", "Gear", "Bolt", "Cog", "Anvil",
                                "Kettle", "Chain"),
                        List.of("well", "line", "wright", "works", "house", "forge", "hall", "gate", "smith", "mark",
                                "ward", "crank")),
                List.of("#c:ingots/copper", "#c:ingots/brass")));
        m.put(GLEANING, faction(GLEANING, SuccessionLaw.ELDEST_KIN, friendly, List.of("marsh", "forest"),
                List.of(Kind.FLOODPLAIN, Kind.MARSH, Kind.RIVER),
                names("Glean", "Reach", "Great Reach", "Gleaner", "Reachwarden", "Harvest-Queen",
                        List.of("Reed", "Barley", "Wick", "Sorrel", "Tansy", "Hollin", "Clover", "Rowan", "Sedge",
                                "Yarrow", "Fennel", "Heather", "Bryony", "Teasel", "Burdock", "Mallow", "Rue", "Sloe",
                                "Vetch", "Hazel", "Linden", "Thistle", "Rye", "Millet", "Nettle", "Bracken", "Chervil",
                                "Woad", "Madder", "Furze"),
                        List.of("Sheafbright", "Mosswater", "Bramblefoot", "Rushlight"),
                        List.of("Sheaf", "Moss", "Bramble", "Rush", "Thistle", "Clover", "Barley", "Hay", "Reed",
                                "Sedge", "Willow", "Fern"),
                        List.of("bright", "water", "foot", "light", "field", "bank", "hollow", "dell", "mead", "brook",
                                "croft", "row")),
                List.of("#c:gems/amber", "#c:ingots/gold")));
        m.put(STARWATCH, new Culture(STARWATCH, SuccessionLaw.LANDLESS, 0, 0, 45, 0, false, false, 40, 3, 0, 0, 0,
                false, new TreeSet<>(Set.of(STARWATCH)), new TreeSet<>(), List.of(), weights(0, 1, 0, 2, 0, 2, 3, 0, 3, 1),
                names("-", "-", "-", "-", "-", "-", List.of("Vigil", "Astra", "Lumen", "Orrery", "Sextant", "Zenith",
                                "Parallax", "Nadir", "Meridian", "Azimuth", "Halo", "Corona", "Perigee", "Solstice",
                                "Equinox", "Gnomon"),
                        List.of("the Starwatch"), List.of("the Far ", "the High ", "the Long "),
                        List.of("Watch", "Vigil", "Orrery")), List.of("#c:gems/quartz"), List.of(Kind.PEAK)));
        return new TurnConfig(RealmVersion.CURRENT, seed, m, Tuning.DEFAULTS, BEASTS);
    }

    private static Culture faction(CultureId id, SuccessionLaw law, Set<CultureId> friendly, List<String> prefers,
                                   List<Kind> settlesBy, RankNames names, List<String> materials) {
        return new Culture(id, law, 150, 120, 20, 600, false, false, 160, 2, 16, 160, 3, true,
                new TreeSet<>(friendly), new TreeSet<>(), prefers, weights(2, 2, 2, 3, 1, 2, 3, 1, 2, 3), names,
                materials, settlesBy);
    }

    private static SortedMap<TraitTag, Integer> weights(int... w) {
        SortedMap<TraitTag, Integer> m = new TreeMap<>();
        for (int i = 0; i < w.length; i++) if (w[i] > 0) m.put(TraitTag.values()[i], w[i]);
        return m;
    }

    private static RankNames names(String b, String d, String k, String br, String dr, String kr, List<String> given,
                                   List<String> houses, List<String> heads, List<String> tails) {
        return new RankNames(b, d, k, br, dr, kr, given, houses, heads, tails);
    }

    private static final List<String> PLACE_HEADS = List.of("Hart", "Brack", "Wether", "Fen", "Marl", "Sedge", "Rook",
            "Tarn", "Gale", "Briar", "Cinder", "Drake", "Frost", "Glen", "Heron", "Kestrel", "Lynn", "Mist", "Nettle",
            "Otter", "Pine", "Raven", "Shale", "Umber", "Wyvern", "Yew", "Alder", "Bittern", "Corrie", "Dunlin");
    private static final List<String> PLACE_TAILS = List.of("moor", "mere", "dale", "fell", "wold", "marsh", "reach",
            "holm", "down", "heath", "combe", "fen", "hollow", "strand", "water", "wood", "scar", "ness");

    /** A region's display name, seeded and unique in the map, as Wilderness's named geography would give one. */
    static String placeName(long seed, int i, Set<String> taken) {
        int n = PLACE_HEADS.size() * PLACE_TAILS.size();
        int start = Dice.pick(seed, i, 4, 0, 0, n);
        for (int k = 0; k < n; k++) {
            int c = (start + k * 7919) % n;
            String name = PLACE_HEADS.get(c / PLACE_TAILS.size()) + PLACE_TAILS.get(c % PLACE_TAILS.size());
            if (taken.add(name)) return name;
        }
        throw new IllegalStateException("more regions than place names");
    }
}
