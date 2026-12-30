package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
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
 * The town saves expected shelf counts next to its books. When some shelves might be out of view,
 * both deductions and replenishment wait. Ordinary trade, freight and the daily economy still run.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.cybersicilian.exile_commons.ExileCommons.MOD_ID)
public final class StoreKeeping {
    /** Most of one good, and of all goods, carried out per look. */
    static final int CARRY = 16, CARRY_ALL = 64;

    /** Towns whose last look had goods to carry out and no room for them (#3340: growth then raises a storehouse). */
    private static final java.util.Set<UUID> FULL = ConcurrentHashMap.newKeySet();

    private StoreKeeping() {
    }

    /** The town's own trade moved {@code count} of a stack's good in (+) or out (-) of its stores ({@link TownStock}). */
    static void moved(ServerLevel level, SettlementData.Town town, ItemStack stack, long count) {
        if (count == 0 || stack.isEmpty()) return;
        EconomyData.commodityFor(stack).ifPresent(c -> moved(level, town, c.id(), count));
    }

    static void moved(ServerLevel level, SettlementData.Town town, String good, long count) {
        if (count == 0) return;
        town.shelves.moved(good, count);
        SettlementData.get(level.getServer()).setDirty();
    }

    /** Record the opening stock before a real transfer. No chunk loads, deductions or refills here.
     * Ready columns can arrive in any order. Keep only the coverage until a full look is possible. */
    static void observeOpening(ServerLevel level, SettlementData.Town town) {
        StoreCount shelves = town.shelves;
        if (shelves.surveyed() || !level.getServer().isSameThread()) return;
        BlockPos min = TownStock.min(level, town), max = TownStock.max(level, town);
        var fresh = new HashSet<Long>();
        boolean complete = true;
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                long column = ChunkPos.asLong(x, z);
                if (!LoadedBlockGrid.ready(level, x << 4, z << 4)) complete = false;
                else if (!shelves.covered(column)) fresh.add(column);
            }
        }
        if (fresh.isEmpty() && !complete) return;
        Map<String, Long> opening = new HashMap<>();
        if (!ExileServices.stockpiles().visitNewFixed(level, min, max,
                p -> shelves.covered(ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4)),
                (stack, units) -> EconomyData.commodityFor(stack).ifPresent(c -> opening.merge(c.id(), units, Long::sum))))
            return;
        shelves.opening(fresh, complete, opening, town.settlement.market.stockView());
        SettlementData.get(level.getServer()).setDirty();
    }

    /** One look at a loaded town's stores; true when its books changed. */
    public static boolean keep(ServerLevel level, SettlementData.Town town) {
        if (!level.isLoaded(town.center)
                || !LoadedBlockGrid.readyAround(level, town.center, SettlementData.TOWN_RADIUS)) return false;
        observeOpening(level, town);
        UUID id = town.settlement.id;
        var count = held(level, town);
        if (count.isEmpty()) return false;
        Map<String, Long> held = new HashMap<>(count.get());
        Map<String, Long> lost = town.shelves.reconcile(held);
        lost.forEach((good, units) -> {
            double books = town.settlement.market.stock(good);
            town.settlement.market.setStock(good, Math.max(held.getOrDefault(good, 0L), books - units));
        });
        // A loaded store hands over items already spent by today's workers. A shop refresh between
        // dawn and this survey sees only the uncommitted pieces, even through a save and reload.
        int collected = town.shelves.collect(CARRY_ALL, (good, units) -> {
            int took = TownStock.take(level, town, good, Math.min(CARRY, units), false);
            if (took > 0) held.computeIfPresent(good, (key, n) -> Math.max(0L, n - took));
            return took;
        });
        int act = ProfessionWares.townAct(level, town.center);
        int carried = collected;
        boolean full = false;
        for (Map.Entry<String, Double> e : town.settlement.market.stockView().entrySet()) {
            if (carried >= CARRY_ALL) break;
            long have = held.getOrDefault(e.getKey(), 0L);
            long beyond = (long) Math.floor(e.getValue()) - have;
            if (beyond <= 0) continue;
            var good = DailyTick.goods.get(e.getKey());
            if (good.isEmpty() || !good.get().canSupply(town.settlement.tier, act)) continue;
            Optional<Item> item = item(e.getKey());
            if (item.isEmpty()) continue;
            int n = (int) Math.min(Math.min(beyond, CARRY), CARRY_ALL - carried);
            ItemStack rest = TownStock.putQuiet(level, town, new ItemStack(item.get(), n));
            int put = n - rest.getCount();
            // A partial insertion also means this good has run out of usable storage.
            if (!rest.isEmpty()) full = true;
            if (put <= 0) continue;
            town.shelves.moved(e.getKey(), put);
            carried += put;
        }
        if (full) FULL.add(id);
        else FULL.remove(id);
        return collected > 0 || !lost.isEmpty();
    }

    /** Whether the town's last look found its stores too full for its books' goods. */
    public static boolean full(UUID town) {
        return FULL.contains(town);
    }

    /** What the town's stores hold, by good. */
    static Optional<Map<String, Long>> held(ServerLevel level, SettlementData.Town town) {
        Map<String, Long> held = new HashMap<>();
        // The same item can be meat or stores. Classify the marked cut before combining lots.
        BlockPos min = TownStock.min(level, town), max = TownStock.max(level, town);
        boolean available = ExileServices.stockpiles().visitFixed(level, min, max, (stack, count) ->
                EconomyData.commodityFor(stack).ifPresent(c -> held.merge(c.id(), count, Long::sum)));
        return available ? Optional.of(held) : Optional.empty();
    }

    /** The item a good is set down as: the first in its tag. */
    static Optional<Item> item(String good) {
        Optional<TagKey<Item>> tag = EconomyData.tag(good);
        if (tag.isEmpty()) return Optional.empty();
        return BuiltInRegistries.ITEM.getTag(tag.get()).flatMap(t -> t.stream().findFirst()).map(Holder::value);
    }

    /** The last capacity signal is local to the running server. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void onStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e) {
        forget();
    }

    /** Clear transient capacity signals. The next town reads its own saved counts. */
    public static void forget() {
        FULL.clear();
    }
}
