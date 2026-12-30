package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.DistrictYield;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CoreStores;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Unloaded districts keep yielding (docs/plans/districts.md § 5, D10, #2452): each district a hand works has a
 * {@link DistrictYield.Tally}, saved with the dimension. Its hands' finished jobs are recorded; at each day's turn a
 * loaded district's ground is counted (grown trees, blocks left to dig, cells, heads) and its day becomes the rate,
 * while an unloaded one gives that rate's goods into the town's stores, never more than its ground holds. Goods for a
 * town whose stores are unloaded too wait, owed, until they load.
 */
public final class DistrictYields extends SavedData {
    private static final String NAME = "exile_command_district_yields";
    /** How often (ticks) the day is checked. */
    static final int CHECK = 200;
    /** The kinds that yield, and whether their ground renews each day. */
    static final Map<DistrictKind, Boolean> RENEWS = Map.of(DistrictKind.WOODLOT, false, DistrictKind.MINE, false,
            DistrictKind.FIELD, true, DistrictKind.PASTURE, true, DistrictKind.FISHERY, true, DistrictKind.GARDEN, true,
            DistrictKind.HUNTING_GROUND, true);

    private final Map<String, DistrictYield.Tally> tallies = new HashMap<>();
    /** Goods owed to a town (its hall's key) whose stores were unloaded at the day's turn. */
    private final Map<Long, Map<String, Long>> owed = new HashMap<>();
    private long day = -1;
    /** The last day a hand finished a job on each district (#2453: real work replaces the trade's figure). */
    private final Map<String, Long> lastWorked = new HashMap<>();
    /** Who worked each district today (not saved: the roster's live count). */
    private final Map<String, java.util.Set<java.util.UUID>> workers = new HashMap<>();

    public static DistrictYields get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(DistrictYields::new, DistrictYields::load, null), NAME);
    }

    private static String key(BlockPos hall, Districts.District d) {
        return hall.asLong() + "/" + d.id;
    }

    private DistrictYield.Tally tally(BlockPos hall, Districts.District d) {
        return tallies.computeIfAbsent(key(hall, d), k -> new DistrictYield.Tally(RENEWS.getOrDefault(d.kind, true)));
    }

    /** A hand finished a job on {@code d}: its units and goods count toward today. */
    static void record(ServerLevel level, BlockPos hall, Districts.District d, DistrictJob job, java.util.UUID worker) {
        DistrictYields book = get(level);
        visited(level, hall, d, worker);
        book.lastWorked.put(key(hall, d), level.getDayTime() / 24000L);
        book.setDirty();
        if (job.units == 0 || !RENEWS.containsKey(d.kind)) return;
        book.tally(hall, d).record(job.units, job.made);
        if ((d.kind == DistrictKind.FIELD || d.kind == DistrictKind.GARDEN) && !job.made.isEmpty()
                && ModList.get().isLoaded("exile_commons")) {
            CommonsDistricts.gathered(level, hall, job.made);
        }
        book.setDirty();
    }

    /** A temporary crew is visible today but cannot establish a permanent, offscreen rate of production. */
    static void visited(ServerLevel level, BlockPos hall, Districts.District d, java.util.UUID worker) {
        get(level).workers.computeIfAbsent(key(hall, d), k -> new java.util.HashSet<>()).add(worker);
    }

    /** How many hands worked {@code d} today, and the units worked there (the roster's Districts tab, #2463). */
    static long[] today(ServerLevel level, BlockPos hall, Districts.District d) {
        DistrictYields book = get(level);
        String k = key(hall, d);
        DistrictYield.Tally t = book.tallies.get(k);
        return new long[] {book.workers.getOrDefault(k, java.util.Set.of()).size(), t == null ? 0 : t.today()};
    }

    /**
     * Whether a town's district of this kind is worked for real (#2453): a hand finished a job there today or
     * yesterday, or it lies unloaded with a rate from its loaded days, which D10 gives into the stores. A district
     * nobody works is no reason to drop the trade's figure (never leave a hole).
     */
    static boolean worked(ServerLevel level, BlockPos hall, Districts.District d) {
        DistrictYields book = get(level);
        String k = key(hall, d);
        long today = level.getDayTime() / 24000L;
        if (book.lastWorked.getOrDefault(k, Long.MIN_VALUE / 2) >= today - 1) return true;
        int[] m = d.cells.middle();
        DistrictYield.Tally t = book.tallies.get(k);
        return t != null && t.rate() > 0 && !level.shouldTickBlocksAt(new BlockPos(m[0], 0, m[1]));
    }

    /** Once a day per level: close every district's day. */
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % CHECK != 0 || !ModList.get().isLoaded("exile_commons")) return;
        DistrictYields book = get(level);
        long today = level.getDayTime() / 24000L;
        if (book.day == today) return;
        boolean first = book.day < 0;
        book.day = today;
        book.workers.clear();
        book.setDirty();
        if (first) return;
        for (CommonsDistricts.Book town : CommonsDistricts.towns(level)) book.close(level, town);
    }

    private void close(ServerLevel level, CommonsDistricts.Book town) {
        Map<String, Long> give = owed.computeIfAbsent(town.hall().asLong(), k -> new HashMap<>());
        for (Districts.District d : town.districts().all()) {
            if (!RENEWS.containsKey(d.kind)) continue;
            DistrictYield.Tally t = tally(town.hall(), d);
            int[] m = d.cells.middle();
            boolean loaded = level.shouldTickBlocksAt(new BlockPos(m[0], 0, m[1]));
            if (loaded) t.standing(ground(level, d));
            t.close(loaded).forEach((item, n) -> give.merge(item, n, Long::sum));
        }
        if (give.isEmpty() || !level.shouldTickBlocksAt(town.hall())) return;
        var it = give.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getKey()));
            long left = e.getValue();
            while (left > 0 && item != Items.AIR) {
                int n = (int) Math.min(left, item.getDefaultMaxStackSize());
                ItemStack rest = CoreStores.put(level, town.hall(), Hauler.STORES, new ItemStack(item, n));
                left -= n - rest.getCount();
                if (!rest.isEmpty()) break;          // the stores are full: the rest stays owed
            }
            if (left <= 0 || item == Items.AIR) it.remove();
            else e.setValue(left);
        }
    }

    /** What a loaded district's ground holds, in its units. */
    private static long ground(ServerLevel level, Districts.District d) {
        return switch (d.kind) {
            case WOODLOT -> Felling.grown(level, d);
            case MINE -> Mining.remaining(level, d);
            case PASTURE -> Herding.herd(level, d).size();
            case HUNTING_GROUND -> Hunting.spare(level, d);     // never more than the head past each kind's pair
            default -> d.cells.size();
        };
    }

    // --- save ---

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("day", day);
        CompoundTag all = new CompoundTag();
        tallies.forEach((k, t) -> {
            CompoundTag one = new CompoundTag();
            one.putBoolean("renews", t.renews);
            one.putLong("rate", t.numbers()[0]);
            one.putLong("standing", t.numbers()[1]);
            one.put("goods", goods(t.goods()));
            all.put(k, one);
        });
        tag.put("tallies", all);
        CompoundTag debts = new CompoundTag();
        owed.forEach((hall, g) -> { if (!g.isEmpty()) debts.put(Long.toString(hall), goods(g)); });
        tag.put("owed", debts);
        CompoundTag worked = new CompoundTag();
        lastWorked.forEach(worked::putLong);
        tag.put("worked", worked);
        return tag;
    }

    private static CompoundTag goods(Map<String, Long> g) {
        CompoundTag t = new CompoundTag();
        g.forEach(t::putLong);
        return t;
    }

    private static Map<String, Long> goods(CompoundTag t) {
        Map<String, Long> g = new HashMap<>();
        for (String k : t.getAllKeys()) g.put(k, t.getLong(k));
        return g;
    }

    private static DistrictYields load(CompoundTag tag, HolderLookup.Provider registries) {
        DistrictYields book = new DistrictYields();
        book.day = tag.contains("day") ? tag.getLong("day") : -1;
        CompoundTag all = tag.getCompound("tallies");
        for (String k : all.getAllKeys()) {
            CompoundTag one = all.getCompound(k);
            DistrictYield.Tally t = new DistrictYield.Tally(one.getBoolean("renews"));
            t.restore(one.getLong("rate"), one.getLong("standing"), goods(one.getCompound("goods")));
            book.tallies.put(k, t);
        }
        CompoundTag debts = tag.getCompound("owed");
        Set<String> halls = debts.getAllKeys();
        for (String h : halls) book.owed.put(Long.parseLong(h), goods(debts.getCompound(h)));
        book.lastWorked.putAll(goods(tag.getCompound("worked")));
        return book;
    }
}
