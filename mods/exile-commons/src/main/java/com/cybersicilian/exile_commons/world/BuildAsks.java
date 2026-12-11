package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopValues;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
 * board (Exile Legends' {@code NoticeBoard}) shows each good as a card with how many are still wanted. Sneak-picking a
 * card hands over what the player carries of it: the goods go straight into the town's stores, where the builders take
 * them from, and the town pays for them out of its treasury at what its market would give, never more than it has.
 * With no growth installed, or nothing short, there are no cards.
 */
public final class BuildAsks {
    /** The id prefix of a building ask's card. */
    public static final String PREFIX = "build|";
    /** The most building cards one board shows. */
    public static final int MOST = 6;

    /** What a town's building waits on, by item; set by Exile Command's growth. */
    public static volatile BiFunction<ServerLevel, SettlementData.Town, Map<Item, Integer>> wanted = (l, t) -> Map.of();

    private BuildAsks() {
    }

    /** One card: its id, the good, how many are still wanted, whether the player carries any, its line. */
    public record Posting(String id, ItemStack icon, int remaining, boolean ready, MutableComponent line) {
    }

    /** The building asks {@code town} posts, most wanted first, at most {@link #MOST}. */
    public static List<Posting> postings(ServerPlayer player, SettlementData.Town town) {
        List<Map.Entry<Item, Integer>> short_ = new ArrayList<>(wanted.apply(player.serverLevel(), town).entrySet());
        short_.sort(Map.Entry.<Item, Integer>comparingByValue(Comparator.reverseOrder()));
        List<Posting> out = new ArrayList<>();
        for (Map.Entry<Item, Integer> e : short_) {
            if (out.size() >= MOST) break;
            if (e.getValue() <= 0) continue;
            ItemStack icon = new ItemStack(e.getKey());
            boolean carried = carried(player.getInventory(), e.getKey()) > 0;
            MutableComponent line = Component.translatable("exile_commons.build_ask.line", town.settlement.name,
                    e.getValue(), icon.getHoverName());
            out.add(new Posting(PREFIX + BuiltInRegistries.ITEM.getKey(e.getKey()), icon, e.getValue(), carried, line));
        }
        return out;
    }

    /**
     * Hands in what {@code player} carries toward the building ask {@code cardId}, up to what is still wanted and what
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
