package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * What the overseers' factors sell (#3460): Thanok's own goods, the ore, iron and coal that do not go down the shaft
 * to the keep. Read from {@code legends/thanok/wares.json}: each ware is an item, how many to a lot and how many lots
 * a day. Nothing here names a price: a lot costs what the market reckons its goods worth where stock meets need
 * (Commons' {@link Commodity#baseValue}), marked up by {@code markup_permille}, so the factor is dearer than a town
 * that mines its own and never out of step with the economy. An item no market trades, or one not installed, is left
 * off the counter.
 */
public final class ThanokWares extends SimpleJsonResourceReloadListener {
    public static final ThanokWares INSTANCE = new ThanokWares();

    /** One line of the counter: an item, how many to a lot, and the lots a day. */
    public record Ware(ResourceLocation item, int units, int lots) {
    }

    private volatile List<Ware> wares = List.of();
    private volatile int markup = 1000;

    private ThanokWares() {
        super(new com.google.gson.Gson(), "legends/thanok");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Ware> out = new ArrayList<>();
        int up = 1000;
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            if (!file.getKey().getPath().equals("wares")) continue;
            try {
                JsonObject o = file.getValue().getAsJsonObject();
                up = Math.max(1000, o.get("markup_permille").getAsInt());
                for (JsonElement e : o.getAsJsonArray("sells")) {
                    JsonObject w = e.getAsJsonObject();
                    out.add(new Ware(ResourceLocation.parse(w.get("item").getAsString()),
                            Math.max(1, w.get("units").getAsInt()), Math.max(1, w.get("lots").getAsInt())));
                }
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Thanok's wares {} skipped: {}", file.getKey(), ex.getMessage());
            }
        }
        wares = List.copyOf(out);
        markup = up;
    }

    public List<Ware> wares() {
        return wares;
    }

    /** What a lot of {@code ware} costs in copper, if a market trades its goods. */
    public Optional<Long> price(Ware ware) {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(ware.item());
        if (item.isEmpty()) return Optional.empty();
        return EconomyData.commodityFor(new ItemStack(item.get()))
                .map(c -> Math.max(1L, (c.baseValue() * ware.units() * markup + 999) / 1000));
    }

    /** A day's counter: every ware a market prices, for coin. */
    public MerchantOffers counter() {
        MerchantOffers offers = new MerchantOffers();
        for (Ware ware : wares) {
            Optional<Long> price = price(ware);
            if (price.isEmpty()) continue;
            List<ShopLots.Coin> coins = ShopLots.cost(price.get());
            Optional<ItemCost> second = coins.size() > 1 ? Optional.of(cost(coins.get(1))) : Optional.empty();
            ItemStack goods = new ItemStack(BuiltInRegistries.ITEM.get(ware.item()), ware.units());
            offers.add(new MerchantOffer(cost(coins.get(0)), second, goods, 0, ware.lots(), 0, 0F));
        }
        return offers;
    }

    private static ItemCost cost(ShopLots.Coin coin) {
        return new ItemCost(CommonsRegistries.coin(coin.kind()), coin.count());
    }
}
