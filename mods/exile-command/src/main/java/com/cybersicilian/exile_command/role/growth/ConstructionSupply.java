package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.role.GapBook;
import com.cybersicilian.exile_command.role.PlanBook;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Plain units sold to a town's builders. This inventory belongs to construction. No chest, pile, merchant, hopper,
 * personal pack or crafting recipe can redeem a unit. A changed project leaves paid goods with the same town.
 */
public final class ConstructionSupply {
    private final Map<ResourceLocation, Integer> units = new HashMap<>();

    private static ResourceLocation key(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    int count(Item item) {
        return units.getOrDefault(key(item), 0);
    }

    void includeIn(Map<ResourceLocation, Long> stock) {
        units.forEach((item, n) -> stock.merge(item, n.longValue(), Long::sum));
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        units.forEach((id, n) -> tag.putInt(id.toString(), n));
        return tag;
    }

    void read(CompoundTag tag) {
        units.clear();
        for (String name : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(name);
            int n = tag.getInt(name);
            if (id != null && n > 0) units.put(id, n);
        }
    }

    int accept(Item item, int offered, int outstanding, boolean simulate) {
        if (item == Items.AIR || item == Items.BARRIER || offered <= 0 || outstanding <= 0) return 0;
        int n = Math.min(outstanding, Math.min(offered, Integer.MAX_VALUE - count(item)));
        if (n > 0 && !simulate) units.merge(key(item), n, Integer::sum);
        return n;
    }

    /** Command installs this receiver only when the town growth system is present. */
    public static int receive(ServerLevel level, UUID town, BlockPos hall, Item item, int amount, boolean simulate) {
        if (!level.getServer().isSameThread() || !level.isLoaded(hall)) return 0;
        TownBuilds book = TownBuilds.get(level);
        TownBuilds.Town t = book.existing(town).orElse(null);
        if (t == null) return 0;
        // A preview is already capped by the board. Before committing, read the authoritative shortage again.
        int owed = simulate ? amount : TownGrowth.funded(level, town, hall).getOrDefault(item, 0);
        int n = t.supply.accept(item, amount, owed, simulate);
        if (n > 0 && !simulate) book.setDirty();
        return n;
    }

    /**
     * A finished recipe can produce several doors or torches at once. The crew has already paid the inputs.
     * Store the whole batch together, including the last recipe's spares. Player and board offers stay exact.
     */
    public static boolean finish(ServerLevel level, UUID town, BlockPos hall, BuildCrafts.Batch batch) {
        if (!batch.fitting() || batch.gave() < 1 || !level.getServer().isSameThread() || !level.isLoaded(hall)) return false;
        var book = TownBuilds.get(level);
        var t = book.existing(town).orElse(null);
        if (t == null || TownGrowth.funded(level, town, hall).getOrDefault(batch.item(), 0) < 1) return false;
        int n = batch.gave();
        if (t.supply.accept(batch.item(), n, n, true) != n) return false;
        t.supply.accept(batch.item(), n, n, false);
        book.setDirty();
        return true;
    }

    /** A player's confirmed delivery must still fit in full. Same construction stock as public board receipts. */
    static boolean receiveExact(ServerLevel level, UUID town, BlockPos hall, Item item, int amount) {
        if (amount < 1 || !level.getServer().isSameThread() || !level.isLoaded(hall)) return false;
        TownBuilds book = TownBuilds.get(level);
        var t = book.existing(town).orElse(null);
        if (t == null) return false;
        int owed = TownGrowth.funded(level, town, hall).getOrDefault(item, 0);
        if (t.supply.accept(item, amount, owed, true) != amount) return false;
        t.supply.accept(item, amount, owed, false);
        book.setDirty();
        return true;
    }

    /** Hold the one piece during setBlock callbacks. An unsuccessful placement returns it in place. */
    boolean spend(Item item, BooleanSupplier place) {
        if (count(item) <= 0) return false;
        ResourceLocation id = key(item);
        units.computeIfPresent(id, (k, n) -> n == 1 ? null : n - 1);
        boolean set = false;
        try {
            set = place.getAsBoolean();
            return set;
        } finally {
            if (!set) units.merge(id, 1, Integer::sum);
        }
    }

    static boolean spend(ServerLevel level, TownBuilds.Town t, Item item, BooleanSupplier place) {
        if (!t.supply.spend(item, place)) return false;
        TownBuilds.get(level).setDirty();
        return true;
    }

    /** Work can wait on another person's plan. Only a piece this work actually posted can draw from the town. */
    static boolean issued(TownBuilds.Work w, GapBook.Gap gap) {
        long pos = gap.pos().asLong();
        return w != null && w.outstanding.contains(pos) && Long.valueOf(gap.time()).equals(w.issued.get(pos));
    }

    /** Other people's plans and unstamped work from old saves still use ordinary stock. */
    static Map<Item, Integer> outside(PlanBook plans, TownBuilds.Town town) {
        Map<Item, Integer> all = new HashMap<>();
        for (TownBuilds.Work work : town.works.values()) if (!work.policy.paused()) outside(plans, work, all);
        if (town.cutting != null) outside(plans, town.cutting, all);
        return all;
    }

    private static void outside(PlanBook plans, TownBuilds.Work w, Map<Item, Integer> all) {
        for (long pos : w.outstanding) {
            BlockPos at = BlockPos.of(pos);
            GapBook.Gap gap = plans.at(at).orElse(null);
            if (gap != null && gap.cost() != Items.AIR && (!issued(w, gap) || plans.drawer(at).isPresent()))
                all.merge(gap.cost(), 1, Integer::sum);
        }
    }

    private static TownBuilds.Town owner(ServerLevel level, GapBook.Gap gap) {
        if (gap.cost() == Items.AIR) return null;
        PlanBook plans = PlanBook.get(level);
        if (plans.at(gap.pos()).orElse(null) != gap || plans.drawer(gap.pos()).isPresent()) return null;
        TownBuilds.Town owner = null;
        for (TownBuilds.Town town : TownBuilds.get(level).towns().values()) {
            if (!issued(town.cutting, gap) && town.works.values().stream().noneMatch(w -> !w.policy.paused() && issued(w, gap))) continue;
            if (owner != null) return null;
            owner = town;
        }
        return owner;
    }

    public static boolean available(ServerLevel level, GapBook.Gap gap) {
        TownBuilds.Town t = owner(level, gap);
        return t != null && t.supply.count(gap.cost()) > 0;
    }

    public static boolean build(ServerLevel level, GapBook.Gap gap, BooleanSupplier place) {
        TownBuilds.Town t = owner(level, gap);
        return t != null && spend(level, t, gap.cost(), place);
    }
}
