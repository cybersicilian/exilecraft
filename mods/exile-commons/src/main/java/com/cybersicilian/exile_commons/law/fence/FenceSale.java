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
import java.util.concurrent.ConcurrentHashMap;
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
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    /** A fence's window open to a player: the window's id, the fence and its town. */
    private record Session(int containerId, UUID fence, UUID town) {}

    private FenceSale() {}

    static void init() {
        ShopValues.registerFence(new FenceSale());
        NeoForge.EVENT_BUS.addListener((PlayerContainerEvent.Close e) -> {
            Session s = SESSIONS.get(e.getEntity().getUUID());
            if (s != null && e.getContainer().containerId == s.containerId()) SESSIONS.remove(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SESSIONS.remove(e.getEntity().getUUID()));
    }

    /** Opens {@code fence}'s window to {@code player}; false when the fence is serving someone else. */
    public static boolean open(ServerPlayer player, TownspersonEntity fence, UUID town) {
        Player serving = fence.getTradingPlayer();
        if (serving != null && serving != player) return false;
        fence.setTradingPlayer(player);
        fence.openTradingScreen(player, fence.getDisplayName(), 1);
        if (player.containerMenu instanceof MerchantMenu m) begin(player, m, fence.getUUID(), town);
        return true;
    }

    /** Makes {@code menu} {@code fence}'s window for {@code player} (GameTests set one up by hand). */
    static void begin(ServerPlayer player, AbstractContainerMenu menu, UUID fence, UUID town) {
        SESSIONS.put(player.getUUID(), new Session(menu.containerId, fence, town));
    }

    @Override
    public boolean keeps(ServerPlayer player, MerchantMenu menu) {
        Session s = SESSIONS.get(player.getUUID());
        return s != null && player.containerMenu == menu && menu.containerId == s.containerId();
    }

    @Override
    public Optional<ShopValues.Quote> quote(ServerPlayer player, ItemStack stack) {
        long copper = Math.max(price(player, stack), banned(player, stack));
        Session session = SESSIONS.get(player.getUUID());
        if (session != null) copper = FenceJob.price(player,session.town(),session.fence(),copper,false);
        return copper > 0 ? Optional.of(new ShopValues.Quote(copper, false)) : Optional.empty();
    }

    @Override
    public long sell(ServerPlayer player, ItemStack stack) {
        long marked = price(player, stack), banned = banned(player, stack), copper = Math.max(marked, banned);
        if (copper <= 0) return 0;
        stack.setCount(0);
        if (marked >= banned) NicheActs.credit(player, SALE, null, FenceRules.saleLevel(copper));
        else com.cybersicilian.exile_commons.law.contraband.Smuggling.sold(player, copper);   // banned goods train Smuggling (#2720)
        Session s = SESSIONS.get(player.getUUID());
        if (s != null) {
            traded(player, s);
            return FenceJob.price(player,s.town(),s.fence(),copper,true);
        }
        return copper;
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
    private static long banned(ServerPlayer player, ItemStack stack) {
        Session s = SESSIONS.get(player.getUUID());
        if (s == null || stack.isEmpty()) return 0;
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
