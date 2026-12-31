package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.CreatureFeatVerbsGameTest;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.FieldSociety;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.skills.BorrowerGameTest.*;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownCreditGameTest {
    private TownCreditGameTest() {}

    private static int stock(TownShopGameTest.Shop1 s) {
        return TownStock.take((net.minecraft.server.level.ServerLevel) s.entity().level(), s.town(), "tools", 64, true);
    }

    private static long loose(ServerPlayer p) {
        long total = 0;
        for (var stack : p.getInventory().items) total += Purse.value(stack) * stack.getCount();
        return total;
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void theToolsmithReceivesOnlyCollectedBeads(GameTestHelper h) {
        var s = TownShopGameTest.shop(h, "toolsmith");
        TownShopGameTest.stock(h, "tools", 10);
        var p = CreatureFeatVerbsGameTest.player(h, "shop_borrower", new BlockPos(3,2,1), "borrower");
        MockPlayers.check(h, List.of(p), () -> {
            TownClock.Source work = (level,town) -> town == s.town() ? level.dimensionType().timeOfDay(5000) : Double.NaN;
            TownClock.install(work);
            try {
                p.getInventory().clearContent();
                p.setData(Purse.COPPER, 0L);
                return exercise(s,p);
            } finally {
                TownClock.remove(work);
                if (s.entity().getTradingPlayer() == p) s.entity().setTradingPlayer(null);
            }
        });
    }

    private static String exercise(TownShopGameTest.Shop1 s, ServerPlayer p) {
        var m = s.entity();
        var market = s.market();
        var town = s.town().settlement.id;
        long start = market.treasury();
        var tool = TownShop.goods("tools").orElseThrow();
        var price = quote(p,m);
        if (price == null || price.garnets() <= 0 || m.getTradingPlayer() != null) return "No priced tool";
        long due = price.garnets();
        double books = market.stock("tools");
        int physical = stock(s);
        var readOnly = new TownCredit(FinanceAccess.HOSTED::writable);
        m.setTradingPlayer(p);
        try {
            var offer = m.getOffers().stream().filter(o -> o.getResult().is(tool)).findFirst().orElseThrow();
            if (readOnly.serves(p,m) || readOnly.supply(p,m,offer,due) != null || offer.getUses() != 0)
                return "Read-only shop issued stock";
        } finally { m.setTradingPlayer(null); }
        if (stock(s) != physical || market.stock("tools") != books || market.treasury() != start || debt(p) != 0)
            return "Preview changed stock or treasury";
        choose(p,price);
        if (!p.getMainHandItem().is(tool) || debt(p) != due || tally(p,m) != due || stock(s) != physical-1
                || market.stock("tools") != books-1 || market.treasury() != start || loose(p) + Purse.balance(p) != 0)
            return "Issue must move just one tool, with no spendable credit";
        returnToCounter(p);
        var loan = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.getInventory().setItem(10, loan);
        Purse.add(p,due-1);
        tick(p);
        if (debt(p) != due || Purse.balance(p) != due-1 || market.treasury() != start) return "Partial collection";
        p.getInventory().setItem(11,Purse.coin(Purse.Kind.GARNET,1));
        if (readOnly.collect(p,town,m.getUUID(),due)) return "Read-only collection";
        p.setGameMode(GameType.CREATIVE);
        tick(p);
        p.setGameMode(GameType.SURVIVAL);
        if (debt(p) != due || tally(p,m) != due || market.treasury() != start || Purse.balance(p) != due-1
                || loose(p) != 1) return "Read-only or creative return changed the debt or funds";
        tick(p);
        tick(p);
        if (debt(p) != 0 || tally(p,m) != 0 || market.treasury() != start+due || Purse.balance(p) + loose(p) != 0)
            return "Survival return must transfer purse and loose beads exactly once";

        var next = quote(p,m);
        if (next == null) return "Second visit";
        choose(p,next);
        if (debt(p) != next.garnets() || stock(s) != physical-2) return "Second loan";
        FieldSociety.discharge(p,m.getUUID());
        returnToCounter(p);
        if (debt(p) != 0 || tally(p,m) != 0 || stock(s) != physical-2 || market.treasury() != start+due
                || loose(p) + Purse.balance(p) != 0) return "Discharge created money or restocked a kept tool";

        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));
        oldTally(p,m,3);
        Purse.add(p,4);
        tick(p);
        if (debt(p) != 3 || Purse.balance(p) != 4) return "Legacy tool in use";
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setGameMode(GameType.CREATIVE);
        tick(p);
        p.setGameMode(GameType.SURVIVAL);
        if (debt(p) != 3 || tally(p,m) != 3 || Purse.balance(p) != 4) return "Legacy tally lost";
        tick(p);
        if (debt(p) != 0 || tally(p,m) != 0 || Purse.balance(p) != 1 || market.treasury() != start+due)
            return "Legacy seller credited twice";
        var beforeRefusal = quote(p,m);
        if (beforeRefusal == null) return "Expected service before hostility";
        for (int i = 0; i < 5; i++) s.person().feel(Characters.id(p),Relationship.Event.HARMED);
        m.getOffers(); // already visible generic stall
        choose(p,beforeRefusal);
        if (quote(p,m) != null || !p.getMainHandItem().isEmpty() || m.getTradingPlayer() != null || debt(p) != 0
                || market.treasury() != start+due || Purse.balance(p) != 1 || stock(s) != physical-2)
            return "A refused customer borrowed through the generic stall";
        return null;
    }
}
