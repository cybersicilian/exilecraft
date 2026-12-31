package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.world.SurfaceMetric;
import java.util.function.Function;
import net.minecraft.world.entity.LivingEntity;

/**
 * The live shared services every Exile mod uses, one instance each: the judge and stockpile access. Other mods call
 * these instead of defining their own interfaces (the one-mod rule, #49).
 */
public final class ExileServices {
    private static volatile JudgeService judge = JudgeService.NONE;
    private static volatile AiService ai = AiService.NONE;
    private static volatile ItemSelectors itemSelectors = (level, stack) -> java.util.Optional.empty();
    private static volatile StockpileAccess stockpiles = StockpileAccess.NONE;
    private static volatile com.cybersicilian.exile.rules.RoomTyper roomTyper = com.cybersicilian.exile.rules.RoomTyper.HINTS;
    private static volatile TrophyWards trophyWards = TrophyWards.NONE;
    private static volatile TownsNear townsNear = TownsNear.NONE;
    private static volatile MultiblockAccess multiblocks = MultiblockAccess.NONE;
    private static volatile PollutionAccess pollution = PollutionAccess.NONE;
    private static volatile CropTraits cropTraits = CropTraits.NONE;
    private static volatile Sight sight = Sight.PLAIN;
    private static volatile CrimeAccess crimes = CrimeAccess.NONE;
    private static volatile ChronicleAccess chronicle = ChronicleAccess.NONE;
    private static volatile RealmAccess realm = RealmAccess.NONE;
    private static volatile ChronicleAccess realmHistory = ChronicleAccess.NONE;
    private static volatile ChronicleAccess both = ChronicleAccess.NONE;
    private static volatile SimService sim = SimService.NONE;
    private static volatile LandSurveyor lands = LandSurveyor.NONE;
    private static volatile RealmSites realmSites = RealmSites.NONE;
    private static volatile AtlasRoads atlasRoads = AtlasRoads.NONE;
    private static volatile Function<String, SurfaceMetric> surfaces = d -> SurfaceMetric.FLAT;
    private static volatile java.util.function.BiFunction<net.minecraft.server.level.ServerLevel, net.minecraft.core.BlockPos, String> rings = (l, p) -> null;

    private ExileServices() {}

    /** Other things near a player that teach the bestiary a creature's weaknesses, as a trophy does (#3191). */
    private static final java.util.List<TrophyWards> reveals = new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * Mounted hunt trophies (#299), and every reveal added with {@link #addWeaknessReveal}: true when any of them
     * shows the species' weaknesses near the player. {@link TrophyWards#NONE} answers until Exile Commons installs
     * its settlements' wards.
     */
    public static TrophyWards trophyWards() {
        TrophyWards wards = trophyWards;
        if (reveals.isEmpty()) return wards;
        return (player, species) -> {
            if (wards.revealsNear(player, species)) return true;
            for (TrophyWards r : reveals) if (r.revealsNear(player, species)) return true;
            return false;
        };
    }

    /** Adds a reveal beside the trophy wards, such as a hung war banner (#3191). */
    public static void addWeaknessReveal(TrophyWards r) {
        if (r != null) reveals.add(r);
    }

    public static void installTrophyWards(TrophyWards w) {
        trophyWards = w == null ? TrophyWards.NONE : w;
    }

    /** Whether a town stands near a place (#3015); {@link TownsNear#NONE} until Exile Commons installs its towns. */
    public static TownsNear townsNear() { return townsNear; }

    public static void installTownsNear(TownsNear t) {
        townsNear = t == null ? TownsNear.NONE : t;
    }

    public static JudgeService judge() { return judge; }

    /** The writer service (#1656); {@link AiService#NONE} (templates) unless a server runs with a key and an adapter. */
    public static AiService ai() { return ai; }

    public static ItemSelectors itemSelectors() { return itemSelectors; }
    public static void installItemSelectors(ItemSelectors selectors) {
        itemSelectors = java.util.Objects.requireNonNull(selectors);
    }

    public static StockpileAccess stockpiles() { return stockpiles; }

    /** Names what a room is for. Exile Commons installs its rules and judge here; without it, furniture hints. */
    public static com.cybersicilian.exile.rules.RoomTyper roomTyper() { return roomTyper; }

    /** Exile Commons calls this once at construction; null restores the furniture-hint typer. */
    public static void installRoomTyper(com.cybersicilian.exile.rules.RoomTyper t) {
        roomTyper = t == null ? com.cybersicilian.exile.rules.RoomTyper.HINTS : t;
    }

    public static MultiblockAccess multiblocks() { return multiblocks; }

    /** Set by Exile Core's multiblock framework when the mod loads (#16). */
    public static void installMultiblocks(MultiblockAccess m) {
        multiblocks = m == null ? MultiblockAccess.NONE : m;
    }

    public static PollutionAccess pollution() { return pollution; }

    /** Set by Exile Core's pollution system (#16); null turns it back to {@link PollutionAccess#NONE}. */
    public static void installPollution(PollutionAccess p) {
        pollution = p == null ? PollutionAccess.NONE : p;
    }

    /** A planted crop's own traits (#54); {@link CropTraits#NONE} until Exile Genomics installs its genes. */
    public static CropTraits cropTraits() { return cropTraits; }

    /** Exile Genomics calls this once at construction; null turns it back to {@link CropTraits#NONE}. */
    public static void installCropTraits(CropTraits t) {
        cropTraits = t == null ? CropTraits.NONE : t;
    }

    /** Who notices whom (docs/realms.md § R10); {@link Sight#PLAIN} until stealth installs the real one. */
    public static Sight sight() { return sight; }

    /** Set once by the stealth system; null turns it back to {@link Sight#PLAIN}. */
    public static void installSight(Sight s) {
        sight = s == null ? Sight.PLAIN : s;
    }

    private static final java.util.List<java.util.function.ToDoubleBiFunction<LivingEntity, LivingEntity>> SIGHT_DAMPS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Scales how well observers notice a target (gem bonuses, cloaks); each returns a factor, 1 when it doesn't apply. */
    public static void dampSight(java.util.function.ToDoubleBiFunction<LivingEntity, LivingEntity> factor) {
        SIGHT_DAMPS.add(factor);
    }

    /** The product of every registered damp for {@code observer} noticing {@code target}; 1 with none. */
    public static double sightFactor(LivingEntity observer, LivingEntity target) {
        double f = 1;
        for (var d : SIGHT_DAMPS) f *= d.applyAsDouble(observer, target);
        return f;
    }

    /** The law (docs/realms.md § R10); {@link CrimeAccess#NONE} until Exile Commons installs it. */
    public static CrimeAccess crimes() { return crimes; }

    /** Set once by the law (Exile Commons); null turns it back to {@link CrimeAccess#NONE}. */
    public static void installCrimes(CrimeAccess c) {
        crimes = c == null ? CrimeAccess.NONE : c;
    }

    /** What the world has recorded (docs/history-skill.md); {@link ChronicleAccess#NONE} until Exile Legends installs it. */
    public static ChronicleAccess chronicle() { return both; }

    /** Exile Legends calls this once at construction; null turns it back to {@link ChronicleAccess#NONE}. */
    public static void installChronicle(ChronicleAccess c) {
        chronicle = c == null ? ChronicleAccess.NONE : c;
        both = merge();
    }

    /**
     * The realms' own 300 years (#1421, #1726), as events whose ids carry {@link com.cybersicilian.exile.rules.annals.Event#REALM}
     * so they never clash with the Chronicle's; read with it on the one timeline. Null removes it.
     */
    public static void installRealmHistory(ChronicleAccess c) {
        realmHistory = c == null ? ChronicleAccess.NONE : c;
        both = merge();
    }

    private static ChronicleAccess merge() {
        if (realmHistory == ChronicleAccess.NONE) return chronicle;
        if (chronicle == ChronicleAccess.NONE) return realmHistory;
        return ChronicleAccess.combine(java.util.List.of(chronicle, realmHistory));
    }

    /** A character's place in the realm records (the Ledger's Realm page, #2318); {@link RealmAccess#NONE} until Exile Legends installs it. */
    public static RealmAccess realm() { return realm; }

    /** Exile Legends calls this once at construction; null turns it back to {@link RealmAccess#NONE}. */
    public static void installRealm(RealmAccess r) {
        realm = r == null ? RealmAccess.NONE : r;
    }

    /** The off-screen world (docs/spacetime.md); {@link SimService#NONE} when there is no link to it. */
    public static SimService sim() { return sim; }

    /** Exile Core's SimSetup calls it on server start and stop (#1755). */
    public static void installSim(SimService s) {
        sim = s == null ? SimService.NONE : s;
    }

    /** The map as the history's lands; {@link LandSurveyor#NONE} until Exile Wilderness installs its regions. */
    public static LandSurveyor lands() { return lands; }

    public static void installLands(LandSurveyor l) {
        lands = l == null ? LandSurveyor.NONE : l;
    }

    /** The history's sites on the map (#1685); {@link RealmSites#NONE} until Exile Legends installs a world's. */
    public static RealmSites realmSites() { return realmSites; }

    /** Exile Legends calls this before each start's spawn is prepared, and with null when the server stops. */
    public static void installRealmSites(RealmSites s) {
        realmSites = s == null ? RealmSites.NONE : s;
        for (java.util.function.Consumer<RealmSites> l : REALM_SITE_LISTENERS) l.accept(realmSites);
    }

    private static final java.util.List<java.util.function.Consumer<RealmSites>> REALM_SITE_LISTENERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Called with each world's sites as they are installed (and NONE when the server stops): Wayworks levels them (#3488). */
    public static void onRealmSites(java.util.function.Consumer<RealmSites> listener) {
        REALM_SITE_LISTENERS.add(listener);
    }

    /** Overworld roads and live towns for the in-game fantasy atlas (#3207); {@link AtlasRoads#NONE} until Commons installs them. */
    public static AtlasRoads atlasRoads() { return atlasRoads; }

    /** Exile Commons calls this once at construction; null turns it back to {@link AtlasRoads#NONE}. */
    public static void installAtlasRoads(AtlasRoads r) {
        atlasRoads = r == null ? AtlasRoads.NONE : r;
    }

    /**
     * The ground a dimension's map stands for (#1617), by its id ({@code minecraft:overworld}): the overworld's sphere
     * once Exile Wilderness installs it, {@link SurfaceMetric#FLAT} elsewhere.
     * Roads and town links measure their lengths with it.
     */
    public static SurfaceMetric surface(String dimension) {
        return surfaces.apply(dimension);
    }

    /**
     * The globe ring a place stands in ({@code wake}, {@code settling}, ... {@code default}), or null where the level
     * has no ring layout (#2474: mob levels follow the rings). Exile Wilderness installs its layout.
     */
    public static String ring(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at) {
        return rings.apply(level, at);
    }

    /** The ring lookup in place now (a GameTest swaps it and puts it back). */
    public static java.util.function.BiFunction<net.minecraft.server.level.ServerLevel, net.minecraft.core.BlockPos, String> ringLookup() {
        return rings;
    }

    /** Exile Wilderness calls this once at construction; null turns every place back to ringless. */
    public static void installRings(java.util.function.BiFunction<net.minecraft.server.level.ServerLevel, net.minecraft.core.BlockPos, String> r) {
        rings = r == null ? (l, p) -> null : r;
    }

    /** Exile Wilderness calls this once at construction; null turns every dimension back to flat. */
    public static void installSurfaces(Function<String, SurfaceMetric> s) {
        surfaces = s == null ? d -> SurfaceMetric.FLAT : s;
    }

    /** Sets the judge; null or {@link JudgeService#NONE} turns it off. Exile Core's JevSetup calls it on server start and stop (#62). */
    public static void installJudge(JudgeService j) {
        judge = j == null ? JudgeService.NONE : j;
    }

    /** Sets the writer service; null or {@link AiService#NONE} turns it off. Exile Core's AiSetup calls it (#1656). */
    public static void installAi(AiService a) {
        ai = a == null ? AiService.NONE : a;
    }

    /** Set by Exile Core when the server starts with a key (judge) and when stockpiles ship (#16). */
    public static void install(JudgeService j, StockpileAccess s) {
        if (j != null) judge = j;
        if (s != null) stockpiles = s;
    }
}
