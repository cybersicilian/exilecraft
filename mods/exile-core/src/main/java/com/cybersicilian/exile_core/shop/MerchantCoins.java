package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.progress.CutItems;
import com.cybersicilian.exile_core.purse.Purse;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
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
 * merchant mod's currency gets a rate, its entity is covered by default (Duckling's quackling, Stoneborn #617). A file
 * that lists {@code merchants} (entity ids) scopes its currencies to them, for an item that is money only there: the
 * Ribbits' amethyst shards (#591), a material everywhere else. A file may also list {@code drop}: goods (item ids)
 * whose offers go from its merchants even though the pack keeps the item, for a merchant that would sell something
 * above its act (the Stratling's diamonds and enchanted books, #2647).
 */
public final class MerchantCoins extends SimpleJsonResourceReloadListener {
    public static final MerchantCoins INSTANCE = new MerchantCoins();
    /** Merchants whose own trades stand (ours, which already price in coins). */
    public static final TagKey<EntityType<?>> KEEPS_OWN_TRADES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "keeps_own_trades"));
    /** The largest coin count one side of an offer may ask (a coin stack). */
    static final int MAX_COINS = 100;

    private volatile Map<Item, Long> rates = Map.of();
    private volatile Map<EntityType<?>, Map<Item, Long>> scoped = Map.of();
    /** Goods a merchant may not trade, by merchant; the {@code null} key holds what no merchant trades. */
    private volatile Map<EntityType<?>, Set<Item>> dropped = Map.of();

    private MerchantCoins() { super(new Gson(), "exile/merchant_coins"); }

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        game.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (e.getLevel().isClientSide() || !(e.getTarget() instanceof Merchant m)) return;
            if (e.getTarget().getType().is(KEEPS_OWN_TRADES)) return;
            convert(m.getOffers(), e.getTarget().getType());
        });
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<Item, Long> out = new HashMap<>();
        Map<EntityType<?>, Map<Item, Long>> byMerchant = new HashMap<>();
        Map<EntityType<?>, Set<Item>> drops = new HashMap<>();
        files.forEach((file, json) -> {
            JsonObject o = json.getAsJsonObject();
            Map<Item, Long> these = new HashMap<>();
            for (var e : GsonHelper.getAsJsonObject(o, "currency", new JsonObject()).entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(e.getKey());
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
                these.put(BuiltInRegistries.ITEM.get(id), e.getValue().getAsLong());
            }
            Set<Item> gone = new HashSet<>();
            for (JsonElement d : GsonHelper.getAsJsonArray(o, "drop", new JsonArray())) {
                ResourceLocation id = ResourceLocation.tryParse(d.getAsString());
                if (id != null && BuiltInRegistries.ITEM.containsKey(id)) gone.add(BuiltInRegistries.ITEM.get(id));
            }
            if (!o.has("merchants")) {
                out.putAll(these);
                drops.computeIfAbsent(null, k -> new HashSet<>()).addAll(gone);
                return;
            }
            for (JsonElement m : GsonHelper.getAsJsonArray(o, "merchants")) {
                ResourceLocation id = ResourceLocation.tryParse(m.getAsString());
                if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                    EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
                    byMerchant.computeIfAbsent(type, k -> new HashMap<>()).putAll(these);
                    drops.computeIfAbsent(type, k -> new HashSet<>()).addAll(gone);
                }
            }
        });
        Set<Item> everywhere = drops.getOrDefault(null, Set.of());
        Map<EntityType<?>, Set<Item>> frozenDrops = new HashMap<>();
        drops.forEach((type, own) -> {
            Set<Item> all = new HashSet<>(everywhere);
            all.addAll(own);
            frozenDrops.put(type, Set.copyOf(all));
        });
        dropped = java.util.Collections.unmodifiableMap(frozenDrops);
        rates = Map.copyOf(out);
        Map<EntityType<?>, Map<Item, Long>> frozen = new HashMap<>();
        byMerchant.forEach((type, own) -> {
            Map<Item, Long> all = new HashMap<>(out);
            all.putAll(own);
            frozen.put(type, Map.copyOf(all));
        });
        scoped = Map.copyOf(frozen);
        ExileCore.LOGGER.info("Exile Core: {} merchant currencies become coins, {} merchants with their own", rates.size(), scoped.size());
    }

    /** Copper one of {@code item} is worth as an old currency, or 0 when it isn't one. */
    public static long rate(Item item) { return INSTANCE.rates.getOrDefault(item, 0L); }

    /** The currencies a merchant of {@code type} trades in: everyone's, and its own when a file names it. */
    static Map<Item, Long> ratesFor(@Nullable EntityType<?> type) {
        return type == null ? INSTANCE.rates : INSTANCE.scoped.getOrDefault(type, INSTANCE.rates);
    }

    /** As {@link #convert(MerchantOffers, EntityType)} for a merchant with no currency of its own. */
    public static int convert(MerchantOffers offers) { return convert(offers, null); }

    /** The goods a merchant of {@code type} may not trade: everyone's {@code drop} lists, and its own. */
    static Set<Item> droppedFor(@Nullable EntityType<?> type) {
        Map<EntityType<?>, Set<Item>> d = INSTANCE.dropped;
        Set<Item> own = type == null ? null : d.get(type);
        return own != null ? own : d.getOrDefault(null, Set.of());
    }

    /** Rewrites the offers in place; returns how many changed or went. Stock, uses, XP and demand are kept. */
    public static int convert(MerchantOffers offers, @Nullable EntityType<?> merchant) {
        Map<Item, Long> rates = ratesFor(merchant);
        Set<Item> gone = droppedFor(merchant);
        if (Purse.coin(Purse.Kind.GARNET, 1).isEmpty() || rates.isEmpty()) return 0;
        int changed = 0;
        for (int i = offers.size() - 1; i >= 0; i--) {
            MerchantOffer o = offers.get(i);
            MerchantOffer to = gone.contains(o.getResult().getItem()) ? null : rewrite(o, rates);
            if (to == o) continue;
            changed++;
            if (to == null) offers.remove(i);
            else offers.set(i, to);
        }
        return changed;
    }

    /** The offer in coins, the same offer when nothing in it is an old currency, or null to drop it. */
    static MerchantOffer rewrite(MerchantOffer o, Map<Item, Long> rates) {
        ItemCost a = o.getItemCostA();
        Optional<ItemCost> b = o.getItemCostB();
        ItemStack result = o.getResult();
        long aRate = rates.getOrDefault(a.item().value(), 0L), rRate = rates.getOrDefault(result.getItem(), 0L);
        long bRate = b.map(c -> rates.getOrDefault(c.item().value(), 0L)).orElse(0L);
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

    private static boolean cut(ItemStack s) { return CutItems.cut(s); }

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
