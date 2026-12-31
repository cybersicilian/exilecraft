package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.FundedLot;
import com.cybersicilian.exile.rules.ask.Spread;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a town's builders are waiting on, pinned on its notice board (Ian 2026-12-11: towns grow with "resource needs"
 * and "we probably will want noticeboards of course too"). Exile Command's growth knows what its works under way and
 * its next project lack from the stores ({@code TownGrowth.wanted}) and hands it here through {@link #wanted}; the
 * board (Exile Legends' {@code NoticeBoard}) pins a note for each good, what it pays and how many to bring. Using the
 * note hands over what the player carries of it: the goods go into the town's construction reserve, where the builders take
 * them from, and the town pays for them out of its treasury at what its market would give, never more than it has.
 * With no growth installed, or nothing short, there are no notes.
 */
public final class BuildAsks {
    /** The id prefix of a building ask's card. */
    public static final String PREFIX = "build|";
    /** The most building cards one board shows. */
    public static final int MOST = 4;
    /** The most of one good a note asks for at a time: a stack, what one person carries in a trip. */
    public static final int LOAD = 64;

    /** What a town's building waits on, by item; set by Exile Command's growth. */
    public static volatile BiFunction<ServerLevel, SettlementData.Town, Map<Item, Integer>> wanted = (l, t) -> Map.of();

    @FunctionalInterface
    public interface Receiver {
        int accept(ServerLevel level, SettlementData.Town town, Item item, int offered, boolean simulate);
    }

    public static volatile Receiver receive = (l, t, i, n, s) -> 0;

    private BuildAsks() {
    }

    /** An advertised lot and the smaller load this particular seller can hand in right now. */
    public record Posting(String id, ItemStack icon, FundedLot lot, int onHand, int handIn) {
        public int remaining() { return lot.count(); }
        public boolean ready() { return handIn > 0; }
        public long each() { return lot.each(); }
        public String smallerId() { return id + "|half"; }
        public int smallerHandIn() { return handIn > 1 ? handIn / 2 : 0; }
    }

    /**
     * The building asks {@code town} posts: the most wanted first, one of each sort of good before a second of any, at
     * most {@link #MOST}, each for no more than a {@link #LOAD} a time. A town that waits on two hundred planks asks for a
     * stack of them, and asks again when that is in.
     */
    public static List<Posting> postings(ServerPlayer player, SettlementData.Town town) {
        if (!CountingHouse.local()) return List.of();
        List<Map.Entry<Item, Integer>> short_ = new ArrayList<>(wanted.apply(player.serverLevel(), town).entrySet());
        short_.removeIf(e -> e.getValue() <= 0);
        short_.sort(Map.Entry.<Item, Integer>comparingByValue(Comparator.reverseOrder())
                .thenComparing(e -> BuiltInRegistries.ITEM.getKey(e.getKey())));
        List<Posting> out = new ArrayList<>();
        long funds = town.settlement.market.treasury();
        if (funds <= 0) return out;
        for (Map.Entry<Item, Integer> e : Spread.of(short_, e -> sort(e.getKey()), 2, short_.size())) {
            ItemStack icon = new ItemStack(e.getKey());
            long price = Math.max(1, ShopValues.appraise(player, icon));
            FundedLot lot = FundedLot.quote(e.getValue(), Math.min(LOAD, icon.getMaxStackSize()),
                    price, funds, Purse.balance(player));
            if (lot.count() == 0) continue;
            int carried = carried(player, icon);
            int load = Math.min(carried, lot.count());
            int handIn = 0;
            if (load > 0 && !Purse.free(player) && !player.isSpectator()) {
                handIn = receive.accept(player.serverLevel(), town, icon.getItem(), load, true);
                if (handIn < 0 || handIn > load) handIn = 0;
            }
            // The client echoes this opaque key. Neither a quoted price nor a quantity is read from the packet.
            String key = PREFIX + town.settlement.id + "|" + BuiltInRegistries.ITEM.getKey(e.getKey())
                    + "|" + e.getValue() + "|" + lot.count() + "|" + price + "|" + carried + "|" + handIn;
            out.add(new Posting(key, icon, lot, carried, handIn));
            if (out.size() == MOST) break;
        }
        return out;
    }

    /** The sort of good an item is, so the board's few building notes differ: its commodity, else itself. */
    private static String sort(Item item) {
        return EconomyData.commodityFor(new ItemStack(item)).map(Commodity::id)
                .orElseGet(() -> BuiltInRegistries.ITEM.getKey(item).toString());
    }

    /**
     * Remake the board on the server thread before a transfer. A stale click just refreshes the board. Hand over
     * one ordinary stack at most, preserve named or otherwise modified goods, and settle only the accepted pieces.
     */
    public static boolean deliver(ServerPlayer player, SettlementData.Town town, String cardId, boolean sell) {
        if (!sell || cardId == null || !CountingHouse.local()) return false;
        if (!cardId.startsWith(PREFIX) || Purse.free(player) || player.isSpectator() || !player.isAlive()
                || !player.server.isSameThread() || !town.contains(player.serverLevel(), player.blockPosition())) return false;
        for (Posting posting : postings(player, town)) {
            if (!posting.ready()) continue;
            boolean smaller = posting.smallerId().equals(cardId);
            if (!smaller && !posting.id().equals(cardId)) continue;
            ServerLevel level = player.serverLevel();
            int offered = smaller ? posting.smallerHandIn() : posting.handIn();
            if (offered == 0 || !CountingHouse.local()) return false;
            int accepted = receive.accept(level, town, posting.icon().getItem(), offered, false);
            if (accepted <= 0 || accepted > offered) return false;
            int remaining = accepted;
            var items = player.getInventory().items;
            for (int slot = 0; slot < items.size(); slot++) {
                if (InventoryLock.isLocked(player, slot)) continue;
                ItemStack stack = items.get(slot);
                if (!ItemStack.isSameItemSameComponents(stack, posting.icon())) continue;
                int pieces = Math.min(stack.getCount(), remaining);
                stack.shrink(pieces);
                remaining -= pieces;
                if (remaining == 0) break;
            }
            player.getInventory().setChanged();
            long paid = posting.lot().payment(accepted);
            town.settlement.market.addTreasury(-paid);
            Purse.add(player, paid);
            SettlementData.get(level.getServer()).setDirty();
            return true;
        }
        return false;
    }

    private static int carried(ServerPlayer player, ItemStack icon) {
        int count = 0;
        var items = player.getInventory().items;
        for (int slot = 0; slot < items.size(); slot++) {
            if (InventoryLock.isLocked(player, slot)) continue;
            ItemStack stack = items.get(slot);
            if (ItemStack.isSameItemSameComponents(stack, icon)) count += stack.getCount();
        }
        return count;
    }
}
