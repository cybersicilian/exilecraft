package com.cybersicilian.exile_commons.law.fence;

import com.cybersicilian.exile.rules.crime.FenceRules;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.LawPerks;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The fence's window (docs/crime/stores.md): Core's shop window on the fence. Marked goods set on its counter are
 * quoted and sold to the fence alone ({@link ShopValues.Fence}); unmarked, it buys only what its town bans
 * ({@code law/contraband/Smuggling}, #2720). For marked goods it pays
 * {@link FenceRules#pays} of what an honest shop here would pay were the goods clean ({@link ShopValues#appraise}),
 * or for goods no market buys, of a price by rarity ({@link FenceRules#unlisted}). Each sale trains Fencing
 * ({@code exile_commons:fence_sale}) and counts as a trade with the fence.
 */
public final class FenceSale implements ShopValues.Fence {
    static final ResourceLocation SALE = ExileCommons.id("fence_sale");
    private static final String FENCING = "fencing";
    // Server thread only. A container number can be reused in the same login.
    private static final Map<AbstractContainerMenu, Session> SESSIONS = new WeakHashMap<>();

    private record Session(UUID customer, UUID fence, UUID town) {}

    private static Session session(ServerPlayer p) {
        Session s = SESSIONS.get(p.containerMenu);
        return s != null && Characters.is(p, s.customer()) ? s : null;
    }

    private FenceSale() {}

    static void init() {
        ShopValues.registerFence(new FenceSale());
        NeoForge.EVENT_BUS.addListener((PlayerContainerEvent.Close e) -> {
            if (e.getEntity() instanceof ServerPlayer) SESSIONS.remove(e.getContainer());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) SESSIONS.remove(p.containerMenu);
        });
    }

    /** Opens {@code fence}'s window to {@code player}; false when the fence is serving someone else. */
    public static boolean open(ServerPlayer player, TownspersonEntity fence, UUID town) {
        return open(player,fence,town,false);
    }

    public static boolean open(ServerPlayer player,TownspersonEntity fence,UUID town,boolean sign) {
        Player serving = fence.getTradingPlayer();
        if (serving != null && serving != player) return false;
        var previous = player.containerMenu;
        fence.setTradingPlayer(player);
        if (sign && !fence.showShelf(player,town)) {
            if (serving==null) fence.setTradingPlayer(null);
            return false;
        }
        fence.openTradingScreen(player, sign ? net.minecraft.network.chat.Component.translatableWithFallback(
                "exile_commons.fence.back_shelf","%s · Back Shelf",fence.getDisplayName()) : fence.getDisplayName(), 1);
        if (!(player.containerMenu instanceof MerchantMenu m) || m == previous) {
            if (serving == null) fence.setTradingPlayer(null);
            return false;
        }
        begin(player, m, fence.getUUID(), town);
        return true;
    }

    /** Makes {@code menu} {@code fence}'s window for {@code player} (GameTests set one up by hand). */
    static void begin(ServerPlayer player, AbstractContainerMenu menu, UUID fence, UUID town) {
        SESSIONS.put(menu, new Session(Characters.id(player), fence, town));
    }

    @Override
    public boolean keeps(ServerPlayer player, MerchantMenu menu) {
        return player.containerMenu == menu && session(player) != null;
    }

    @Override
    public Optional<ShopValues.Quote> quote(ServerPlayer player, ItemStack stack) {
        Session s = session(player);
        if (s == null) return Optional.empty();
        long base = Math.max(price(player, stack), banned(player, stack, s));
        long value = FenceJob.price(player, s.town(), s.fence(), base, false);
        return value > 0 ? Optional.of(new ShopValues.Quote(value, false)) : Optional.empty();
    }

    @Override
    public long sell(ServerPlayer player, ItemStack stack) {
        Session s = session(player);
        if (s == null) return 0;
        long marked = price(player, stack), banned = banned(player, stack, s), value = Math.max(marked, banned);
        if (value <= 0) return 0;
        stack.setCount(0);
        if (marked >= banned) NicheActs.credit(player, SALE, null, FenceRules.saleLevel(value));
        else com.cybersicilian.exile_commons.law.contraband.Smuggling.sold(player, value);
        traded(player, s);
        return FenceJob.price(player, s.town(), s.fence(), value, true);
    }

    /**
     * What the fence pays this seller for a marked stack; 0 for anything unmarked, and for an artifact unless the seller
     * has No Questions. Made takes the whole cut off; Far From Home adds to the marked-goods bonus ({@link LawPerks}).
     */
    public static long price(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || !Law.stolen(stack) || LawPerks.refused(player, stack)) return 0;
        double cutBonus = LawPerks.cutOff(player);
        // Reduce the remaining cut once. Keep the ordinary ceiling and artifact restrictions.
        if (Law.undiscovered(player, stack)) cutBonus = .5 + .5 * cutBonus;
        return FenceRules.pays(honest(player, stack), fencing(player), cutBonus,
                ExileSkills.bonus(player, "fencing.price_marked_goods") + LawPerks.farFromHome(player, stack),
                ExileSkills.bonus(player, "pickpocketing.lifted_items_sell"));
    }

    /** What this window's fence pays for goods its town bans (#2720); 0 outside a fence's window or for lawful goods. */
    private static long banned(ServerPlayer player, ItemStack stack, Session s) {
        if (stack.isEmpty()) return 0;
        return SettlementData.get(player.getServer()).town(s.town())
                .map(t -> com.cybersicilian.exile_commons.law.contraband.Smuggling.fencePrice(player, t, stack)).orElse(0L);
    }

    /** What an honest shop here would pay for the stack were it clean: the market's price, else a price by rarity. */
    public static long honest(ServerPlayer player, ItemStack stack) {
        long market = ShopValues.appraise(player, stack);
        return market > 0 ? market : FenceRules.unlisted(stack.getRarity().ordinal()) * stack.getCount();
    }

    /** The seller's Fencing level. */
    static int fencing(ServerPlayer player) {
        return CrimeActs.level(player, FENCING);
    }

    private static void traded(ServerPlayer player, Session s) {
        SettlementData data = SettlementData.get(player.getServer());
        data.town(s.town()).flatMap(t -> t.settlement.person(s.fence())).ifPresent(p -> {
            p.feel(Characters.id(player), Relationship.Event.TRADE);
            data.setDirty();
        });
    }
}
