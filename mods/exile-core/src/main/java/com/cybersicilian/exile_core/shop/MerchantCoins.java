package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.purse.Purse;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Other mods' merchants trade in coins (#640, rule 8: emeralds are never money). Before a player trades with any
 * {@link Merchant} entity not in {@link #KEEPS_OWN_TRADES} (townsfolk price in coins already), each offer is rewritten:
 * a cost or result in an old currency ({@code exile/merchant_coins}: copper per item, emeralds by default) becomes
 * the coins it is worth, and an offer whose goods are a cut item ({@code c:hidden_from_recipe_viewers}) is dropped.
 * With no coin items in the pack (no Exile Commons) the offers stay as they are. Mods reuse it with data only: a
 * merchant mod's currency gets a rate, its entity is covered by default (Duckling's quackling, Ribbits #591,
 * Stoneborn #617).
 */
public final class MerchantCoins extends SimpleJsonResourceReloadListener {
    public static final MerchantCoins INSTANCE = new MerchantCoins();
    /** Merchants whose own trades stand (ours, which already price in coins). */
    public static final TagKey<EntityType<?>> KEEPS_OWN_TRADES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "keeps_own_trades"));
    static final TagKey<Item> CUT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "hidden_from_recipe_viewers"));
    /** The largest coin count one side of an offer may ask (a coin stack). */
    static final int MAX_COINS = 100;

    private volatile Map<Item, Long> rates = Map.of();

    private MerchantCoins() { super(new Gson(), "exile/merchant_coins"); }

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        game.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (e.getLevel().isClientSide() || !(e.getTarget() instanceof Merchant m)) return;
            if (e.getTarget().getType().is(KEEPS_OWN_TRADES)) return;
            convert(m.getOffers());
        });
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<Item, Long> out = new HashMap<>();
        files.forEach((file, json) -> {
            JsonObject currency = GsonHelper.getAsJsonObject(json.getAsJsonObject(), "currency", new JsonObject());
            for (var e : currency.entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(e.getKey());
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
                out.put(BuiltInRegistries.ITEM.get(id), e.getValue().getAsLong());
            }
        });
        rates = Map.copyOf(out);
        ExileCore.LOGGER.info("Exile Core: {} merchant currencies become coins", rates.size());
    }

    /** Copper one of {@code item} is worth as an old currency, or 0 when it isn't one. */
    public static long rate(Item item) { return INSTANCE.rates.getOrDefault(item, 0L); }

    /** Rewrites the offers in place; returns how many changed or went. Stock, uses, XP and demand are kept. */
    public static int convert(MerchantOffers offers) {
        if (Purse.coin(Purse.Kind.COPPER, 1).isEmpty() || INSTANCE.rates.isEmpty()) return 0;
        int changed = 0;
        for (int i = offers.size() - 1; i >= 0; i--) {
            MerchantOffer o = offers.get(i);
            MerchantOffer to = rewrite(o);
            if (to == o) continue;
            changed++;
            if (to == null) offers.remove(i);
            else offers.set(i, to);
        }
        return changed;
    }

    /** The offer in coins, the same offer when nothing in it is an old currency, or null to drop it. */
    static MerchantOffer rewrite(MerchantOffer o) {
        ItemCost a = o.getItemCostA();
        Optional<ItemCost> b = o.getItemCostB();
        ItemStack result = o.getResult();
        long aRate = rate(a.item().value()), bRate = b.map(c -> rate(c.item().value())).orElse(0L), rRate = rate(result.getItem());
        if (aRate == 0 && bRate == 0 && rRate == 0) return o;
        // the goods on the other side: a cut item has no place in the pack, so the offer goes
        if ((aRate == 0 && cut(a.itemStack())) || (b.isPresent() && bRate == 0 && cut(b.get().itemStack()))
                || (rRate == 0 && cut(result))) return null;
        ItemCost newA = aRate > 0 ? coinsCost(aRate * a.count(), true) : a;
        Optional<ItemCost> newB = b.map(c -> bRate > 0 ? coinsCost(bRate * c.count(), true) : c);
        ItemStack newResult = rRate > 0 ? coinStack(rRate * result.getCount()) : result;
        if (newA == null || newResult.isEmpty() || (newB.isPresent() && newB.get() == null)) return null;
        return new MerchantOffer(newA, newB, newResult, o.getUses(), o.getMaxUses(), o.getXp(), o.getPriceMultiplier(), o.getDemand());
    }

    private static boolean cut(ItemStack s) { return !s.isEmpty() && s.is(CUT); }

    /**
     * One kind of coin worth {@code copper}: the largest kind that pays it exactly in at most a stack, else the
     * smallest kind that fits a stack, rounded up for a price and down for a payout.
     */
    static Coin coin(long copper, boolean roundUp) {
        Purse.Kind[] kinds = Purse.Kind.values();
        for (int k = kinds.length - 1; k >= 0; k--) {
            long v = kinds[k].value;
            if (copper % v == 0 && copper / v >= 1 && copper / v <= MAX_COINS) return of(kinds[k], copper / v);
        }
        for (Purse.Kind kind : kinds) {
            long n = roundUp ? (copper + kind.value - 1) / kind.value : copper / kind.value;
            if (n >= 1 && n <= MAX_COINS) return of(kind, n);
        }
        return null;
    }

    private static Coin of(Purse.Kind kind, long n) {
        ItemStack s = Purse.coin(kind, 1);
        return s.isEmpty() ? null : new Coin(s.getItem(), (int) n);
    }

    record Coin(Item item, int count) {}

    private static ItemCost coinsCost(long copper, boolean roundUp) {
        Coin c = coin(copper, roundUp);
        return c == null ? null : new ItemCost(c.item(), c.count());
    }

    private static ItemStack coinStack(long copper) {
        Coin c = coin(copper, false);
        return c == null ? ItemStack.EMPTY : new ItemStack(c.item(), c.count());
    }
}
