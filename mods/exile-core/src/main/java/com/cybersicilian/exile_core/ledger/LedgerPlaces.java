package com.cybersicilian.exile_core.ledger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's Places (#348): every place the player has found, buildings and land alike. Exile Wilderness writes two
 * records on the player, both key -> {name, kind, x, y, z, day, in?, below?, dim?, lo?, hi?}: {@value #KEY} holds landmarks and villages
 * ({@code LandmarkDiscovery.record}), {@value #LAND} the regions, rivers, lakes, peaks and landform sites
 * ({@code PlaceDiscovery}). Wilderness does not depend on Exile Core, so the Ledger reads those records by their keys,
 * coupled by data alone. Any mod that writes the same shape under either key shows up here too.
 */
public final class LedgerPlaces {
    /** Exile Wilderness' record of discovered buildings: landmarks and villages. */
    public static final String KEY = "exile_wilderness:landmarks";
    /** Exile Wilderness' record of discovered land: regions, rivers, lakes, peaks and landform sites. */
    public static final String LAND = "exile_wilderness:places";
    /**
     * How many places the Ledger has already noted, so each new one is noted once. A new key since the land joined
     * the page, so a save from before counts afresh without noting every region it already knew as news.
     */
    static final String KNOWN = "exile_core:places_seen";

    /**
     * One discovered place as the page draws it. kind: a landmark kind ({@code observatory}), a structure id, or a kind
     * of land ({@code region/fells}, {@code river}, {@code site/tor}); in: the region it lies in, or "". below: how many
     * blocks under the ground a place below it lies (a cavern town, #2753; x, y, z are then its way in), 0 on the ground.
     * dim: the dimension it lies in (#2760; the record's {@value #DIM}, absent for the overworld), and x, y, z are that
     * dimension's own (an Undergarden town's under the globe at 1:4), so a reader compares a place only with its own.
     * lo, hi: the levels the place is meant for (#2843; Ian, 2026-12-11): a region's ring band as Exile Wilderness
     * wrote it on the record, or for a place out of the overworld its dimension's own band ({@code exile/mob_levels});
     * both 0 where there is none.
     */
    public record Place(String name, String kind, String in, int x, int y, int z, long day, int below, String dim, int lo, int hi) {
        /** A place with no recommended levels. */
        public Place(String name, String kind, String in, int x, int y, int z, long day, int below, String dim) {
            this(name, kind, in, x, y, z, day, below, dim, 0, 0);
        }

        /** Whether the place has recommended levels. */
        public boolean hasLevels() {
            return hi > 0;
        }

        /** The level badge's figures: "50–200", or "50" for a single level. */
        public String levels() {
            return lo == hi ? Integer.toString(lo) : lo + "\u2013" + hi;
        }

        /** The dimension the place lies in. */
        public ResourceKey<Level> level() {
            ResourceLocation id = ResourceLocation.tryParse(dim);
            return id == null ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, id);
        }

        /** Whether the place lies in this dimension. */
        public boolean isIn(ResourceKey<Level> level) {
            return dim.equals(level.location().toString());
        }
    }

    /** A record's dimension id; absent in the overworld. */
    public static final String DIM = "dim";
    private static final String OVERWORLD = Level.OVERWORLD.location().toString();

    /** A record's dimension, the overworld when it names none. */
    private static String dim(CompoundTag e) {
        return e.contains(DIM) ? e.getString(DIM) : OVERWORLD;
    }

    private LedgerPlaces() {}

    /** Both records and the lore books read (kind {@code book}), newest first; places found the same day by name. */
    static List<Place> of(ServerPlayer player) {
        List<Place> out = new ArrayList<>();
        for (String record : List.of(KEY, LAND)) {
            CompoundTag all = player.getPersistentData().getCompound(record);
            for (String key : all.getAllKeys()) {
                CompoundTag e = all.getCompound(key);
                String dim = dim(e);
                int lo = e.getInt("lo"), hi = e.getInt("hi");
                if (hi <= 0 && !dim.equals(OVERWORLD)) {   // out of the overworld a place takes its dimension's band
                    int[] band = dimensionLevels(dim);
                    lo = band[0];
                    hi = band[1];
                }
                out.add(new Place(e.getString("name"), e.getString("kind"), e.getString("in"),
                        e.getInt("x"), e.getInt("y"), e.getInt("z"), e.getLong("day"), e.getInt("below"), dim, lo, hi));
            }
        }
        out.addAll(com.cybersicilian.exile_core.lore.LoreBooks.places(player));   // where each lore book was found (#45)
        out.sort(Comparator.comparingLong(Place::day).reversed().thenComparing(Place::name));
        return out;
    }

    /** A dimension's own level band ({@code exile/mob_levels}, scope dimension), {lo, hi}; {0, 0} when it has none. */
    static int[] dimensionLevels(String dimension) {
        return com.cybersicilian.exile_core.event.MobLevelTable.INSTANCE.bands().stream()
                .filter(b -> b.scope() == com.cybersicilian.exile.rules.LevelBands.Scope.DIMENSION && b.key().equals(dimension))
                .findFirst().map(b -> new int[] {b.min(), b.max()}).orElse(new int[] {0, 0});
    }

    /** How many places both records hold. */
    private static int count(CompoundTag data) {
        return data.getCompound(KEY).size() + data.getCompound(LAND).size();
    }

    static ListTag write(ServerPlayer player) {
        ListTag list = new ListTag();
        for (Place p : of(player)) {
            CompoundTag e = new CompoundTag();
            e.putString("name", p.name());
            e.putString("kind", p.kind());
            if (!p.in().isEmpty()) e.putString("in", p.in());
            e.putIntArray("at", new int[] {p.x(), p.y(), p.z()});
            e.putLong("day", p.day());
            if (p.below() > 0) e.putInt("below", p.below());
            if (!p.dim().equals(OVERWORLD)) e.putString(DIM, p.dim());
            if (p.hasLevels()) e.putIntArray("levels", new int[] {p.lo(), p.hi()});
            list.add(e);
        }
        return list;
    }

    static List<Place> read(ListTag list) {
        List<Place> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            int[] at = e.getIntArray("at");
            if (at.length < 3) at = new int[3];
            int[] levels = e.getIntArray("levels");
            if (levels.length < 2) levels = new int[2];
            out.add(new Place(e.getString("name"), e.getString("kind"), e.getString("in"), at[0], at[1], at[2], e.getLong("day"), e.getInt("below"), dim(e),
                    levels[0], levels[1]));
        }
        return out;
    }

    /**
     * Notes each newly discovered place in the Ledger, the way a new hint is noted. The first look only remembers
     * the count, so places found before this existed don't all arrive as news.
     */
    static boolean watch(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        int now = count(data);
        boolean first = !data.contains(KNOWN, Tag.TAG_INT);
        int known = data.getInt(KNOWN);
        if (now == known && !first) return false;
        data.putInt(KNOWN, now);
        if (first || now < known) return false;
        Ledger.placed(player);
        return true;
    }
}
