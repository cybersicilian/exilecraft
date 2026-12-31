package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.common.Tags;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Borrower, Tally Stick and tavern tabs share one debt and one stock transaction per character. */
public final class CounterCredit {
    static final String PREFIX = "feat.borrower.";
    private static final String MARK = "loan", SERIAL = "loan:", ORIGIN = "creditTown";
    private static final long LIMIT = 128;
    private enum Kind { TOOL, TALLY, TAB }
    record Quote(String id, ItemStack tool, long garnets) {}

    /** Physical stock leaves on issue. Only a completed payment adds to the original seller's treasury. */
    public interface Ledger {
        boolean writable();
        boolean handles(Mob seller);
        boolean serves(ServerPlayer customer, Mob seller);
        /** Commit stock and return the issuing town. A refusal returns null without moving goods. */
        UUID supply(ServerPlayer customer, Mob seller, MerchantOffer offer, long garnets);
        boolean collect(ServerPlayer customer, UUID town, UUID seller, long garnets);
    }

    private static Ledger ledger;
    public static void register(Ledger value) { ledger = value; }
    private CounterCredit() {}

    private static boolean tool(ItemStack stack) {
        return stack.getCount() == 1 && (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES)
                || stack.is(ItemTags.HOES) || stack.is(ItemTags.SHOVELS) || stack.is(Tags.Items.TOOLS_SHEAR)
                || stack.is(Items.FISHING_ROD));
    }

    static boolean serves(PerkAction c) {
        if (!(c.mob instanceof Merchant shop) || shop.getTradingPlayer() != null || !c.mob.isAlive()
                || c.mob.isSleeping() || c.mob.isBaby() || Purse.free(c.p) || !c.p.hasLineOfSight(c.mob)
                || ledger != null && !ledger.writable()) return false;
        if (ledger != null && ledger.handles(c.mob)) return ledger.serves(c.p, c.mob);
        return c.mob instanceof net.minecraft.world.entity.npc.AbstractVillager;
    }

    private static MerchantOffer first(Merchant shop, Kind kind) {
        for (var offer : shop.getOffers()) {
            var output = offer.getResult();
            if (offer.isOutOfStock() || output.isEmpty() || ShopPrice.buysFromPlayer(offer) || ShopPrice.marked(output)) continue;
            if (kind == Kind.TOOL && !tool(output)) continue;
            if (kind == Kind.TAB && !TavernPerks.round(output)) continue;
            long price = ShopPrice.coins(offer);
            if (price > 0 && price <= LIMIT && ShopPrice.goods(offer).isEmpty()) return offer;
        }
        return null;
    }

    /** Bind a single priced reply to the existing menu, hands, character and seller. */
    static Quote options(PerkAction c, List<String> rows, Set<String> ids) {
        var q = visit(c, Kind.TOOL, null);
        if (q == null) return null;
        ids.add(q.id());
        String name = label(q.tool()).replace('\n', ' ');
        rows.add(q.id() + "\nBorrow " + name + " · " + Purse.format(q.garnets())
                + "\nBorrower · " + name + " · " + Purse.format(q.garnets())
                + "\nPay on your return. Keep this tool in hand to delay payment.");
        return q;
    }

    static boolean accept(PerkAction c, Quote q, String id) {
        return q != null && q.id().equals(id) && visit(c, Kind.TOOL, q) != null;
    }

    static boolean borrow(PerkAction c, boolean drink) {
        return visit(c, drink ? Kind.TAB : Kind.TALLY, null) != null;
    }

    private static Quote visit(PerkAction c, Kind kind, Quote agreed) {
        if (!(c.mob instanceof Merchant shop) || c.data.getLong("debt") > 0) return null;
        if (kind == Kind.TOOL && (!c.h.isEmpty() || !c.town() || !FeatKit.feat(c.p, "borrower"))) return null;
        if (kind == Kind.TALLY && !c.h.is(Items.STICK)) return null;
        if (!serves(c)) return null;
        long discount = TradePerks.calledBack(c.p, c.mob.getUUID()) ? c.data.getLong("discount") : 0;
        boolean issued = false;
        try {
            shop.setTradingPlayer(c.p);
            if (shop.getTradingPlayer() != c.p) return null;
            var offer = first(shop, kind);
            if (offer == null) return null;
            var out = offer.getResult().copy();
            long due = ShopPrice.coins(offer);
            if (kind == Kind.TOOL && agreed == null) return new Quote(PREFIX + UUID.randomUUID(), out, due);
            if (agreed != null && (agreed.garnets() != due || !ItemStack.matches(agreed.tool(), out))) return null;
            if (ledger != null && ledger.handles(c.mob)) {
                UUID town = ledger.supply(c.p, c.mob, offer, due);
                if (town == null) return null;
                c.data.putUUID(ORIGIN, town);
            } else {
                shop.notifyTrade(offer);
                c.data.remove(ORIGIN);
            }
            issued = true;
            issue(c, kind, out, due);
            return new Quote("", out, due);
        } finally {
            if (shop.getTradingPlayer() == c.p) shop.setTradingPlayer(null);
            // Opening a real stall can redeem Walk Away. Quoting or rejecting a loan leaves it intact.
            if (!issued && discount > c.now && !c.data.contains("discount")) c.data.putLong("discount", discount);
        }
    }

    private static void issue(PerkAction c, Kind kind, ItemStack out, long due) {
        c.data.putLong("debt", due);
        c.data.putUUID("creditor", c.mob.getUUID());
        c.data.putBoolean("tab", kind == Kind.TAB);
        start(c.p, "grace", 200);
        c.data.remove("onLoan");
        if (kind != Kind.TAB) {
            c.data.remove("leftCounter");
            state(c.mob).putLong("tally" + Characters.id(c.p), due);
            if (kind == Kind.TALLY) c.h.shrink(1);
            if (tool(out) && FeatKit.feat(c.p, "borrower")) {
                String serial = SERIAL + UUID.randomUUID();
                c.data.putString("onLoan", serial);
                mark(out, MARK, serial);
            }
        }
        if (kind == Kind.TOOL) c.p.setItemInHand(InteractionHand.MAIN_HAND, out);
        else give(c.p, out);
        c.say("Due · " + Purse.format(due));
    }

    static boolean inUse(ServerPlayer p, CompoundTag debt) {
        String id = debt.getString("onLoan");
        var held = p.getMainHandItem();
        if (id.isEmpty() || held.isEmpty() || !FeatKit.feat(p, "borrower")) return false;
        // Old saves recorded only the registry path. Never use that fallback for newly issued tools.
        return id.startsWith(SERIAL) ? id.equals(read(held, MARK)) : id.equals(name(held));
    }

    static boolean pay(ServerPlayer p, CompoundTag debt) {
        long amount = debt.getLong("debt");
        if (amount <= 0 || Purse.free(p) || p.isSpectator() || ledger != null && !ledger.writable()) return false;
        // Pre-existing tallies already credited the seller. They still owe the original amount once.
        if (!debt.contains(ORIGIN)) return Purse.pay(p, amount);
        return ledger != null && debt.hasUUID(ORIGIN) && debt.hasUUID("creditor") && amount <= LIMIT
                && ledger.collect(p, debt.getUUID(ORIGIN), debt.getUUID("creditor"), amount);
    }

    static void clear(ServerPlayer p, CompoundTag debt) {
        String id = debt.getString("onLoan");
        debt.remove(ORIGIN);
        debt.remove("onLoan");
        if (!id.startsWith(SERIAL)) return;
        var inventory = p.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var item = inventory.getItem(i);
            if (!item.isEmpty() && id.equals(read(item, MARK))) {
                CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.remove("exile_" + MARK));
                inventory.setChanged();
            }
        }
    }
}
