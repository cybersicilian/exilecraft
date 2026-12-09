package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.verbs.Wares;
import com.cybersicilian.exile_core.progress.Acts;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/**
 * A trade's own stock beyond its product (#549): {@code data/<namespace>/exile/profession_wares/<profession>.json}
 * lists wares, each opening at an act. A townsperson of that profession sells up to {@code picks} of the wares the
 * town's act has opened, the same picks all day (rolled from the town and the day), through the shop's ware lots
 * ({@link TownShop}). A ware is an item (with components) or one roll of a loot table (an Iron's scroll of one school,
 * by {@code irons_spellbooks:randomize_spell}). An item or table that isn't here (its mod absent) is skipped.
 *
 * <p>The town's act is the act of the furthest-along player within {@link #WATCH_RANGE} of its centre (Exile Core's
 * {@link Acts}), the same reading raids make of a town (DESIGN-CALLS, 2026-12-09).
 */
public final class ProfessionWares extends SimpleJsonResourceReloadListener {
    /** Blocks from a town's centre within which a player's act counts as the town's. */
    public static final double WATCH_RANGE = 128;

    /** One ware: what it is, the act it opens at, its price in copper and how many sell a day. */
    public record Ware(int act, Optional<ResourceLocation> item, Optional<ResourceLocation> loot, int count, long copper,
                       int perDay, Optional<JsonElement> components) {
        static final Codec<Ware> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("act", 0).forGetter(Ware::act),
                ResourceLocation.CODEC.optionalFieldOf("item").forGetter(Ware::item),
                ResourceLocation.CODEC.optionalFieldOf("loot").forGetter(Ware::loot),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Ware::count),
                Codec.LONG.fieldOf("copper").forGetter(Ware::copper),
                Codec.INT.optionalFieldOf("per_day", 2).forGetter(Ware::perDay),
                net.minecraft.util.ExtraCodecs.JSON.optionalFieldOf("components").forGetter(Ware::components)
        ).apply(i, Ware::new));
    }

    /** A profession's stock: its wares and how many are offered a day. */
    public record Stock(int picks, List<Ware> wares) {
        static final Codec<Stock> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("picks", 8).forGetter(Stock::picks),
                Ware.CODEC.listOf().fieldOf("wares").forGetter(Stock::wares)
        ).apply(i, Stock::new));
    }

    /** A ware on offer today: the goods, its tally key, how many a day, and its base price. */
    public record Offered(ItemStack goods, String key, int perDay, long copper) {}

    private static final Gson GSON = new GsonBuilder().create();
    private static volatile Map<String, Stock> stocks = Map.of();

    public ProfessionWares() {
        super(GSON, "exile/profession_wares");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, Stock> loaded = new LinkedHashMap<>();
        files.forEach((id, json) -> Stock.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(error -> ExileCommons.LOG.error("Profession wares {} are invalid: {}", id, error))
                .ifPresent(stock -> loaded.put(id.getPath(), stock)));
        stocks = Map.copyOf(loaded);
    }

    /** The stock for a profession, or none. */
    public static Optional<Stock> of(String profession) {
        return profession == null ? Optional.empty() : Optional.ofNullable(stocks.get(profession));
    }

    /** The town's act: the furthest-along player near its centre (0 with nobody near). */
    public static int townAct(ServerLevel level, BlockPos center) {
        int act = 0;
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - center.getX(), dz = p.getZ() - center.getZ();
            if (!p.isSpectator() && dx * dx + dz * dz <= WATCH_RANGE * WATCH_RANGE) act = Math.max(act, Acts.of(p));
        }
        return act;
    }

    /**
     * Today's wares of {@code profession} in {@code town}: up to the stock's picks among the wares its act has opened,
     * in the stock's order. Empty for a profession with no stock.
     */
    public static List<Offered> today(ServerLevel level, SettlementData.Town town, String profession) {
        return today(level, town, profession, townAct(level, town.center));
    }

    /** Today's wares as {@link #today(ServerLevel, SettlementData.Town, String)}, for a town at {@code act}. */
    public static List<Offered> today(ServerLevel level, SettlementData.Town town, String profession, int act) {
        Stock stock = stocks.get(profession);
        if (stock == null) return List.of();
        long day = town.settlement.day;
        List<Integer> open = new ArrayList<>();
        for (int i = 0; i < stock.wares().size(); i++) if (stock.wares().get(i).act() <= act) open.add(i);
        Random roll = new Random(town.settlement.id.getMostSignificantBits() ^ town.settlement.id.getLeastSignificantBits() ^ day * 31L);
        while (open.size() > stock.picks()) open.remove(roll.nextInt(open.size()));
        List<Offered> out = new ArrayList<>();
        for (int i : open) {
            Ware w = stock.wares().get(i);
            ItemStack goods = make(level, w, roll.nextLong());
            if (!goods.isEmpty()) out.add(new Offered(goods, profession + "#" + i, w.perDay(), w.copper()));
        }
        return out;
    }

    /** The ware made: its item with its components, or the first item of one roll of its loot table. */
    private static ItemStack make(ServerLevel level, Ware w, long seed) {
        if (w.item().isPresent()) {
            return Wares.stack(level, new ResidentDefinition.Ware(w.item().get(), w.count(), w.copper(), Optional.empty(),
                    w.perDay(), w.components(), Optional.empty()));
        }
        if (w.loot().isEmpty()) return ItemStack.EMPTY;
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, w.loot().get());
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        if (table == LootTable.EMPTY) return ItemStack.EMPTY;
        List<ItemStack> rolled = table.getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY), seed);
        return rolled.isEmpty() ? ItemStack.EMPTY : rolled.get(0).copyWithCount(Math.max(1, w.count()));
    }
}
