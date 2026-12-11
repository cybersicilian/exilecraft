package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A town's books and its stores kept in step (Ian 2026-12-11: "shouldn't settlements have physical stockpiles?"). The
 * books (the market's stock, or the economy database's while linked) stay the truth of what a town has, since its
 * people make and use goods whether anyone is near or not. But a town's goods are not only numbers: while it is loaded,
 * once a minute,
 *
 * <ol>
 *   <li><b>its keepers carry goods out</b>: of each good the books hold beyond what the stores show, up to
 *   {@link #CARRY} at a time ({@link #CARRY_ALL} in all), the goods are set down in its stores (its stockpile yard,
 *   storehouses and crates), so a town's wealth stands where a player can see it, count it, buy it off the shelf, or
 *   steal it;</li>
 *   <li><b>what left the stores some other way is struck from the books</b>: goods gone since the last look, beyond what
 *   the town's own sales and buys moved ({@link #moved}, noted by {@link TownStock}), were taken: by the town's
 *   builders for its works, by a thief, by a fire. Either way the town no longer has them.</li>
 * </ol>
 *
 * Nothing here runs for a town nobody is near: its books carry on alone, and the next look starts from what stands.
 * The last look is kept in memory only, so a restart begins a fresh one rather than counting a loss.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.cybersicilian.exile_commons.ExileCommons.MOD_ID)
public final class StoreKeeping {
    /** Most of one good, and of all goods, carried out per look. */
    static final int CARRY = 16, CARRY_ALL = 64;

    /** What each town's stores held at the last look, by good, and what its own trade moved since. */
    private static final Map<UUID, Map<String, Long>> LAST = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, Long>> MOVED = new ConcurrentHashMap<>();
    /** Towns whose last look had goods to carry out and no room for them (#3340: growth then raises a storehouse). */
    private static final java.util.Set<UUID> FULL = ConcurrentHashMap.newKeySet();

    private StoreKeeping() {
    }

    /** The town's own trade moved {@code count} of a stack's good in (+) or out (-) of its stores ({@link TownStock}). */
    static void moved(SettlementData.Town town, ItemStack stack, long count) {
        if (count == 0 || stack.isEmpty()) return;
        EconomyData.commodityFor(stack).ifPresent(c -> moved(town, c.id(), count));
    }

    static void moved(SettlementData.Town town, String good, long count) {
        if (count == 0) return;
        MOVED.computeIfAbsent(town.settlement.id, k -> new ConcurrentHashMap<>()).merge(good, count, Long::sum);
    }

    /** One look at a loaded town's stores; true when its books changed. */
    public static boolean keep(ServerLevel level, SettlementData.Town town) {
        if (!level.isLoaded(town.center)) return false;
        UUID id = town.settlement.id;
        Map<String, Long> held = held(level, town);
        Map<String, Long> last = LAST.get(id), moved = MOVED.remove(id);
        boolean changed = false;
        if (last != null) {
            for (Map.Entry<String, Long> e : last.entrySet()) {
                long expected = e.getValue() + (moved == null ? 0 : moved.getOrDefault(e.getKey(), 0L));
                long gone = expected - held.getOrDefault(e.getKey(), 0L);
                if (gone <= 0) continue;
                double books = town.settlement.market.stock(e.getKey());
                town.settlement.market.setStock(e.getKey(), Math.max(0, books - gone));
                changed = true;
            }
        }
        int carried = 0;
        boolean full = false;
        for (Map.Entry<String, Double> e : town.settlement.market.stockView().entrySet()) {
            if (carried >= CARRY_ALL) break;
            long have = held.getOrDefault(e.getKey(), 0L);
            long beyond = (long) Math.floor(e.getValue()) - have;
            if (beyond <= 0) continue;
            Optional<Item> item = item(e.getKey());
            if (item.isEmpty()) continue;
            int n = (int) Math.min(Math.min(beyond, CARRY), CARRY_ALL - carried);
            ItemStack rest = TownStock.putQuiet(level, town, new ItemStack(item.get(), n));
            int put = n - rest.getCount();
            if (put <= 0) { // no room for it: the town wants more stores (a storehouse, another yard)
                full = true;
                continue;
            }
            held.merge(e.getKey(), (long) put, Long::sum);
            carried += put;
        }
        LAST.put(id, held);
        if (full) FULL.add(id);
        else FULL.remove(id);
        return changed;
    }

    /** Whether the town's last look found its stores too full for its books' goods. */
    public static boolean full(UUID town) {
        return FULL.contains(town);
    }

    /** What the town's stores hold, by good. */
    static Map<String, Long> held(ServerLevel level, SettlementData.Town town) {
        Map<String, Long> held = new HashMap<>();
        int r = SettlementData.TOWN_RADIUS;
        BlockPos min = new BlockPos(town.center.getX() - r, level.getMinBuildHeight(), town.center.getZ() - r);
        BlockPos max = new BlockPos(town.center.getX() + r, level.getMaxBuildHeight() - 1, town.center.getZ() + r);
        ExileServices.stockpiles().contents(level, min, max).forEach((id, count) -> {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
            EconomyData.commodityFor(stack).ifPresent(c -> held.merge(c.id(), count, Long::sum));
        });
        return held;
    }

    /** The item a good is set down as: the first in its tag. */
    static Optional<Item> item(String good) {
        Optional<TagKey<Item>> tag = EconomyData.tag(good);
        if (tag.isEmpty()) return Optional.empty();
        return BuiltInRegistries.ITEM.getTag(tag.get()).flatMap(t -> t.stream().findFirst()).map(Holder::value);
    }

    /** Forgets every town's last look when the server stops, so the next world starts fresh. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void onStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e) {
        forget();
    }

    /** Forgets every town's last look. */
    public static void forget() {
        LAST.clear();
        MOVED.clear();
        FULL.clear();
    }
}
