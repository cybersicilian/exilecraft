package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The prices each town posts at dawn for its market board (#2123): the daily step writes today's ({@link #post}) and
 * keeps the day before's, so the board can show each good's price and which way it moved. A town that has not yet
 * seen a dawn since it was founded posts on first look ({@link #today}).
 */
public final class PriceBook extends SavedData {
    private static final String NAME = "exile_commons_price_book";

    /** One town's posting: today's prices and yesterday's, in copper by good. */
    public record Posted(Map<String, Long> today, Map<String, Long> yesterday, Map<String, Long> volume) {
        Posted(Map<String, Long> today, Map<String, Long> yesterday) {
            this(today, yesterday, new HashMap<>());
        }
    }

    /** Units settled over counters, trays and export posts since posting. Production and freight are separate. */
    public static void traded(MinecraftServer server, Settlement s, String good, int units) {
        if (units <= 0) return;
        today(server, s).volume().merge(good, (long) units, Long::sum);
        get(server).setDirty();
    }

    private final Map<UUID, Posted> towns = new HashMap<>();

    private PriceBook() {}

    public static PriceBook get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(PriceBook::new, PriceBook::load, null), NAME);
    }

    /** Dawn: every town's prices now become today's, and what was today's becomes yesterday's. */
    public static void post(MinecraftServer server, SettlementData data) {
        PriceBook book = get(server);
        for (SettlementData.Town t : data.towns()) {
            Posted was = book.towns.get(t.settlement.id);
            book.towns.put(t.settlement.id, new Posted(prices(t.settlement), was == null ? Map.of() : was.today()));
        }
        book.setDirty();
    }

    /** {@code s}'s posting, written now if it has none yet. */
    public static Posted today(MinecraftServer server, Settlement s) {
        PriceBook book = get(server);
        return book.towns.computeIfAbsent(s.id, id -> {
            book.setDirty();
            return new Posted(prices(s), Map.of());
        });
    }

    private static Map<String, Long> prices(Settlement s) {
        Map<String, Long> out = new HashMap<>();
        for (Commodity c : PriceSlips.dealt(s)) out.put(c.id(), PriceSlips.now(s, c));
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        towns.forEach((id, p) -> {
            CompoundTag town = new CompoundTag();
            town.put("today", write(p.today()));
            if (!p.volume().isEmpty()) town.put("volume", write(p.volume()));
            town.put("yesterday", write(p.yesterday()));
            tag.put(id.toString(), town);
        });
        return tag;
    }

    private static PriceBook load(CompoundTag tag, HolderLookup.Provider registries) {
        PriceBook book = new PriceBook();
        for (String key : tag.getAllKeys()) {
            CompoundTag town = tag.getCompound(key);
            book.towns.put(UUID.fromString(key), new Posted(read(town.getCompound("today")), read(town.getCompound("yesterday")),
                    read(town.getCompound("volume"))));
        }
        return book;
    }

    private static CompoundTag write(Map<String, Long> prices) {
        CompoundTag tag = new CompoundTag();
        prices.forEach(tag::putLong);
        return tag;
    }

    private static Map<String, Long> read(CompoundTag tag) {
        Map<String, Long> out = new HashMap<>();
        for (String good : tag.getAllKeys()) out.put(good, tag.getLong(good));
        return out;
    }
}
