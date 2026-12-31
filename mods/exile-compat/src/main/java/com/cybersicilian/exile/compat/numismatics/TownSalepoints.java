package com.cybersicilian.exile.compat.numismatics;

import com.cybersicilian.exile.compat.filters.FilterMode;
import com.cybersicilian.exile.compat.filters.ItemRules;
import com.cybersicilian.exile.compat.mixin.numismatics.ItemSalepointStateAccessor;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.ExileHints;
import dev.ithundxr.createnumismatics.content.salepoint.SalepointBlockEntity;
import dev.ithundxr.createnumismatics.content.salepoint.states.ItemSalepointState;
import dev.ithundxr.createnumismatics.content.vendor.VendorBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The town buys from a player's stocked Salepoint standing on town ground (#3283, Commons "A shop"): once per in-game
 * day per Salepoint, when the lot is stocked and fairly priced and the town's treasury covers it, the town buys one
 * lot, moves the copper from its treasury into the owner's Town Ledger account, adds market commodities to its stock,
 * and fires {@code exile_commons:sell} (immediately if online, or on next login if away).
 */
public final class TownSalepoints {
    /** Hint trigger fired on a completed Salepoint sale (subject: the sold item id). */
    public static final String SELL_HINT = "exile_commons:sell";
    /** Max copper per item a town pays for a non-commodity ware. */
    private static final long NON_COMMODITY_CAP = 100L;

    private static final Map<GlobalPos, Long> LAST_BUY_DAY = new ConcurrentHashMap<>();

    private TownSalepoints() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(TownSalepoints::onLogin);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> LAST_BUY_DAY.clear());
    }

    /** Called from {@code SalepointBlockEntityMixin#lazyTick}: at most one town purchase per Salepoint per day. */
    public static void tick(SalepointBlockEntity salepoint, @Nullable UUID owner) {
        if (!(salepoint.getLevel() instanceof ServerLevel level)) return;
        long today = level.getDayTime() / 24_000L;
        GlobalPos key = GlobalPos.of(level.dimension(), salepoint.getBlockPos());
        if (LAST_BUY_DAY.getOrDefault(key, -1L) >= today) return;
        if (buyOnce(level, salepoint, owner)) {
            LAST_BUY_DAY.put(key, today);
        }
    }

    /** Called when another player pays at a Salepoint: notifies the owner with {@link #SELL_HINT}. */
    public static void onSale(SalepointBlockEntity salepoint, @Nullable UUID owner) {
        if (!(salepoint.getLevel() instanceof ServerLevel level)) return;
        UUID recipient = owner != null ? owner : salepoint.getDepositAccount();
        if (recipient == null) return;
        ItemStack display = salepoint.getDisplayItem();
        if (display.isEmpty()) return;
        notifySale(level.getServer(), recipient, BuiltInRegistries.ITEM.getKey(display.getItem()).toString());
    }

    /**
     * Attempts one town purchase of the Salepoint's configured item lot: must stand inside a town's ground, have an
     * owner or deposit card, hold enough matching items in its buffer, be priced within the town's fair-price ceiling
     * and treasury, and have a positive price. Returns true when a lot was bought.
     */
    public static boolean buyOnce(ServerLevel level, SalepointBlockEntity salepoint, @Nullable UUID owner) {
        MinecraftServer server = level.getServer();
        SettlementData data = SettlementData.get(server);
        Optional<SettlementData.Town> found = data.townAt(level, salepoint.getBlockPos());
        if (found.isEmpty()) return false;
        UUID account = salepoint.getDepositAccount() != null ? salepoint.getDepositAccount() : owner;
        if (account == null) return false;
        if (!(salepoint.getSalepointState() instanceof ItemSalepointState state)) return false;
        ItemStack filter = state.getDisplayItem();
        int price = salepoint.getTotalPrice();
        if (filter.isEmpty() || price <= 0) return false;

        SimpleContainer buffer = ((ItemSalepointStateAccessor) state).exile_compat$buffer();
        int need = Math.max(1, filter.getCount());
        // Price, debit and credit one real variant. A broad rule cannot turn a cheap item into premium stock.
        boolean selected = FilterMode.supported(filter) && ItemRules.configured(filter);
        if (selected) {
            filter = resolveWare(buffer, filter, need);
            if (filter.isEmpty()) return false;
        } else if (!hasStock(buffer, filter, need, false)) return false;

        SettlementData.Town town = found.get();
        Settlement s = town.settlement;
        if (s.market.treasury() < price) return false;
        Optional<Commodity> commodity = EconomyData.commodityFor(filter);
        if (commodity.isPresent()) {
            long fair = Math.max(1L, s.market.price(commodity.get(), s.target(commodity.get()))) * need;
            if (price > Math.max(fair * 2L, fair + 10L)) return false;
        } else {
            if (s.population() <= 0 || price > NON_COMMODITY_CAP * need) return false;
        }

        takeStock(buffer, filter, need, selected);
        salepoint.setChanged();
        s.market.addTreasury(-price);
        commodity.ifPresent(c -> s.market.addStock(c.id(), need));
        data.deposit(town, account, price);
        data.setDirty();

        UUID recipient = owner != null ? owner : account;
        notifySale(server, recipient, BuiltInRegistries.ITEM.getKey(filter.getItem()).toString());
        return true;
    }

    private static ItemStack resolveWare(SimpleContainer buffer, ItemStack sample, int need) {
        var rule = ItemRules.compile(sample);
        var level = ItemRules.context();
        for (int i = 0; i < buffer.getContainerSize(); i++) {
            ItemStack stock = buffer.getItem(i);
            if (!stock.isEmpty() && rule.test(level, stock) && hasStock(buffer, stock, need, true))
                return stock.copyWithCount(need);
        }
        return ItemStack.EMPTY;
    }

    private static boolean hasStock(SimpleContainer buffer, ItemStack filter, int need, boolean exact) {
        int have = 0;
        for (int i = 0; i < buffer.getContainerSize(); i++) {
            ItemStack stack = buffer.getItem(i);
            if (!stack.isEmpty() && (exact ? ItemStack.isSameItemSameComponents(filter, stack)
                    : VendorBlockEntity.matchesFilterItem(filter, stack))) {
                have += stack.getCount();
                if (have >= need) return true;
            }
        }
        return false;
    }

    private static void takeStock(SimpleContainer buffer, ItemStack filter, int need, boolean exact) {
        int left = need;
        for (int i = 0; i < buffer.getContainerSize() && left > 0; i++) {
            ItemStack stack = buffer.getItem(i);
            if (!stack.isEmpty() && (exact ? ItemStack.isSameItemSameComponents(filter, stack)
                    : VendorBlockEntity.matchesFilterItem(filter, stack))) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                buffer.setItem(i, stack);
                left -= take;
            }
        }
    }

    private static void notifySale(MinecraftServer server, UUID owner, String ware) {
        ServerPlayer online = server.getPlayerList().getPlayer(owner);
        if (online == null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (owner.equals(Characters.id(p))) {
                    online = p;
                    break;
                }
            }
        }
        if (online != null) {
            ExileHints.fire(online, SELL_HINT, ware);
        } else {
            PendingSales.get(server).add(owner, ware);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        PendingSales pending = PendingSales.get(sp.server);
        for (String ware : pending.drain(sp.getUUID())) ExileHints.fire(sp, SELL_HINT, ware);
        UUID cid = Characters.id(sp);
        if (!cid.equals(sp.getUUID())) {
            for (String ware : pending.drain(cid)) ExileHints.fire(sp, SELL_HINT, ware);
        }
    }

    /** Offline Salepoint sales waiting to fire {@link #SELL_HINT} when the owner next logs in. */
    static final class PendingSales extends SavedData {
        private static final String NAME = "exile_compat_salepoint_sales";
        private final Map<UUID, List<String>> byOwner = new HashMap<>();

        static PendingSales get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(
                    new SavedData.Factory<>(PendingSales::new, PendingSales::load, null), NAME);
        }

        void add(UUID owner, String ware) {
            List<String> list = byOwner.computeIfAbsent(owner, k -> new ArrayList<>());
            if (!list.contains(ware)) {
                list.add(ware);
                setDirty();
            }
        }

        List<String> drain(UUID owner) {
            List<String> removed = byOwner.remove(owner);
            if (removed == null || removed.isEmpty()) return List.of();
            setDirty();
            return removed;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag owners = new CompoundTag();
            byOwner.forEach((id, wares) -> {
                ListTag list = new ListTag();
                for (String w : wares) list.add(StringTag.valueOf(w));
                owners.put(id.toString(), list);
            });
            tag.put("owners", owners);
            return tag;
        }

        private static PendingSales load(CompoundTag tag, HolderLookup.Provider registries) {
            PendingSales data = new PendingSales();
            CompoundTag owners = tag.getCompound("owners");
            for (String key : owners.getAllKeys()) {
                try {
                    UUID id = UUID.fromString(key);
                    List<String> wares = new ArrayList<>();
                    for (Tag t : owners.getList(key, Tag.TAG_STRING)) wares.add(t.getAsString());
                    if (!wares.isEmpty()) data.byOwner.put(id, wares);
                } catch (IllegalArgumentException ignored) { }
            }
            return data;
        }
    }
}
