package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Spread;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopValues;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a town's builders are waiting on, pinned on its notice board (Ian 2026-12-11: towns grow with "resource needs"
 * and "we probably will want noticeboards of course too"). Exile Command's growth knows what its works under way and
 * its next project lack from the stores ({@code TownGrowth.wanted}) and hands it here through {@link #wanted}; the
 * board (Exile Legends' {@code NoticeBoard}) pins a note for each good, what it pays and how many to bring. Using the
 * note hands over what the player carries of it: the goods go straight into the town's stores, where the builders take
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

    private BuildAsks() {
    }

    /** One note: its id, the good, how many the builders want of it now, whether the player carries any, what it pays each. */
    public record Posting(String id, ItemStack icon, int remaining, boolean ready, long each) {
    }

    /**
     * The building asks {@code town} posts: the most wanted first, one of each sort of good before a second of any, at
     * most {@link #MOST}, each for no more than a {@link #LOAD} a time. A town that waits on two hundred planks asks for a
     * stack of them, and asks again when that is in.
     */
    public static List<Posting> postings(ServerPlayer player, SettlementData.Town town) {
        List<Map.Entry<Item, Integer>> short_ = new ArrayList<>(wanted.apply(player.serverLevel(), town).entrySet());
        short_.removeIf(e -> e.getValue() <= 0);
        short_.sort(Map.Entry.<Item, Integer>comparingByValue(Comparator.reverseOrder())
                .thenComparing(e -> BuiltInRegistries.ITEM.getKey(e.getKey())));
        List<Posting> out = new ArrayList<>();
        for (Map.Entry<Item, Integer> e : Spread.of(short_, e -> sort(e.getKey()), 2, MOST)) {
            ItemStack icon = new ItemStack(e.getKey());
            out.add(new Posting(PREFIX + BuiltInRegistries.ITEM.getKey(e.getKey()), icon, Math.min(LOAD, e.getValue()),
                    carried(player.getInventory(), e.getKey()) > 0, Math.max(1, ShopValues.appraise(player, icon))));
        }
        return out;
    }

    /** The sort of good an item is, so the board's few building notes differ: its commodity, else itself. */
    private static String sort(Item item) {
        return EconomyData.commodityFor(new ItemStack(item)).map(Commodity::id)
                .orElseGet(() -> BuiltInRegistries.ITEM.getKey(item).toString());
    }

    /**
     * Hands in what {@code player} carries toward the building ask {@code cardId}, up to all that is still wanted and what
     * the stores have room for, paid from the town's treasury; false when nothing went in.
     */
    public static boolean deliver(ServerPlayer player, SettlementData.Town town, String cardId) {
        if (!cardId.startsWith(PREFIX)) return false;
        ResourceLocation id = ResourceLocation.tryParse(cardId.substring(PREFIX.length()));
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return false;
        Item item = BuiltInRegistries.ITEM.get(id);
        ServerLevel level = player.serverLevel();
        int want = wanted.apply(level, town).getOrDefault(item, 0);
        if (want <= 0) return false;
        Inventory inv = player.getInventory();
        int given = 0;
        long paid = 0;
        for (int i = 0; i < inv.getContainerSize() && given < want; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(item)) continue;
            ItemStack offer = s.copyWithCount(Math.min(s.getCount(), want - given));
            ItemStack rest = TownStock.put(level, town, offer, false);
            int took = offer.getCount() - rest.getCount();
            if (took <= 0) break; // the stores are full: a bigger yard first
            long worth = Math.max(took, ShopValues.appraise(player, offer.copyWithCount(took)));
            long pay = Math.min(worth, Math.max(0, town.settlement.market.treasury() - paid));
            paid += pay;
            if (!player.getAbilities().instabuild) s.shrink(took);
            given += took;
        }
        if (given <= 0) return false;
        if (paid > 0) {
            town.settlement.market.addTreasury(-paid);
            Purse.add(player, paid);
        }
        SettlementData.get(level.getServer()).setDirty();
        return true;
    }

    private static int carried(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }
}
