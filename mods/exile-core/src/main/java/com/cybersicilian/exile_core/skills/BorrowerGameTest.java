package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.CreatureFeatVerbsGameTest;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BorrowerGameTest {
    private BorrowerGameTest() {}

    /** Also used by Commons to exercise the real choice and the regular collection tick. */
    public record Price(String id, long garnets) {}

    public static Price quote(ServerPlayer p, Mob seller) {
        p.lookAt(Anchor.EYES, seller.getEyePosition());
        PerkAction.state(p).remove("picker");
        PerkAction.use(p, "");
        var menu = PerkAction.offers.get(p);
        if (menu == null || menu.loan() == null) return null;
        return new Price(menu.loan().id(), menu.loan().garnets());
    }

    public static void choose(ServerPlayer p, Price price) {
        PerkAction.state(p).remove("action");
        PerkAction.use(p, price.id());
    }

    public static long debt(ServerPlayer p) { return PerkAction.state(p).getLong("debt"); }
    public static long tally(ServerPlayer p, Mob m) {
        return PerkAction.state(m).getLong("tally" + Characters.id(p));
    }

    public static void tick(ServerPlayer p) {
        int age = p.tickCount;
        try {
            p.tickCount = 20;
            FieldSociety.tick(p);
        } finally { p.tickCount = age; }
    }

    public static void returnToCounter(ServerPlayer p) {
        var here = p.position();
        p.moveTo(here.add(9,0,0));
        tick(p);
        p.moveTo(here);
        tick(p);
    }

    public static void oldTally(ServerPlayer p, Mob m, long amount) {
        var d = PerkAction.state(p);
        d.putUUID("creditor", m.getUUID());
        d.putLong("debt", amount);
        d.putString("onLoan", "iron_pickaxe");
        d.putBoolean("leftCounter", true);
        d.putBoolean("tab", false);
        PerkAction.state(m).putLong("tally" + Characters.id(p), amount);
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void onlyTheQuotedToolDefersTheBill(GameTestHelper h) {
        var p = CreatureFeatVerbsGameTest.player(h, "tool_borrower", new BlockPos(1,1,2), "borrower");
        var plain = CreatureFeatVerbsGameTest.player(h, "tool_guest", new BlockPos(3,1,1));
        var m = h.spawn(EntityType.WANDERING_TRADER, new BlockPos(3,1,2));
        m.setNoAi(true);
        MockPlayers.check(h, List.of(p,plain), () -> {
            var bead = Purse.coin(Purse.Kind.GARNET, 1);
            if (Purse.value(bead) != 1) return "Missing garnet bead";
            var offer = new MerchantOffer(new ItemCost(bead.getItem(), 4), Optional.empty(),
                    new ItemStack(Items.IRON_PICKAXE), 5, 1, 0F);
            m.getOffers().clear();
            m.getOffers().add(offer);
            for (var who : List.of(p, plain)) {
                who.getInventory().clearContent();
                who.setData(Purse.COPPER, 0L);
            }
            if (quote(plain,m) != null || ExileSkills.has(p,"trade.tally_stick")) return "Wrong grant";
            m.setTradingPlayer(plain);
            if (quote(p,m) != null || m.getTradingPlayer() != plain) return "Interrupted someone else's visit";
            m.setTradingPlayer(null);
            var stale = quote(p,m);
            if (stale == null || stale.garnets() != 4 || m.getTradingPlayer() != null) return "Preview";
            offer.setSpecialPriceDiff(1);
            choose(p,stale);
            offer.resetSpecialPriceDiff();
            if (offer.getUses() != 0 || debt(p) != 0 || !p.getMainHandItem().isEmpty()) return "Accepted a new price";
            var live = quote(p,m);
            if (live == null) return "Missing quote";
            choose(p,live);
            choose(p,live);
            var loan = p.getMainHandItem();
            if (!loan.is(Items.IRON_PICKAXE) || debt(p) != 4 || tally(p,m) != 4 || offer.getUses() != 1
                    || m.getTradingPlayer() != null) return "Issue or repeated reply";
            loan.setDamageValue(1);
            Purse.add(p, 6);
            returnToCounter(p);
            if (debt(p) != 4 || Purse.balance(p) != 6) return "Charged for a tool still in use";
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            p.getInventory().setItem(10, loan);
            tick(p);
            tick(p);
            if (debt(p) != 0 || tally(p,m) != 0 || Purse.balance(p) != 2 || PerkAction.marked(loan,"loan"))
                return "A second pickaxe delayed payment, or paid twice";
            return null;
        });
    }
}
