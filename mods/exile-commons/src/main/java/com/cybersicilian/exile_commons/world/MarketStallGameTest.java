package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.PriceBook;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.pickpocket.LiftedMark;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The market stall by hand (#2147, #1838): a good bearing an owner's mark held to the counter is refused and stays in
 * hand; with a sapphire bead piled on the counter, an empty hand on the first tray buys one of the herder's meat, the
 * pile goes, and the change is dropped. The shop fixture is {@link TownShopGameTest#shop}: the herder at (1, 2, 1),
 * the customer at (3, 2, 1); the stall stands between them.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarketStallGameTest {
    private static final BlockPos STALL = new BlockPos(2, 2, 1);

    private MarketStallGameTest() {}

    @GameTest(template = "empty", batch = "hand_work")
    public static void aMarkedGoodIsRefusedAndABuyGivesChange(GameTestHelper helper) {
        TownShopGameTest.Shop1 s = TownShopGameTest.shop(helper, "butcher");
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TownShopGameTest.customer(helper, 0);
        helper.setBlock(STALL, CommonsRegistries.MARKET_STALL.get());   // faces north: tray 0 is on its north edge
        BlockPos at = helper.absolutePos(STALL);
        // the lower step's first tray, as the stall faces north (MarketStallBlock's PARTS, in sixteenths)
        BlockHitResult tray = new BlockHitResult(Vec3.atLowerCornerOf(at).add(13 / 16.0, 5 / 16.0, 2 / 16.0), Direction.NORTH, at, false);
        Item meat = TownShop.goods("meat").orElseThrow(), grain = TownShop.goods("grain").orElseThrow();

        // 1: grain bearing an owner's mark, held to the counter, is knocked back and stays in hand
        ItemStack marked = new ItemStack(grain, 4);
        marked.set(LiftedMark.TYPE.get(), new LiftedMark(UUID.randomUUID(), "Test Mark"));
        p.setItemInHand(InteractionHand.MAIN_HAND, marked);
        p.gameMode.useItemOn(p, level, marked, InteractionHand.MAIN_HAND, tray);
        if (marked.getCount() != 4 || copperDropped(level, at) != 0) {
            helper.fail("the stall should refuse marked grain: " + marked.getCount() + " left in hand, " + copperDropped(level, at) + "c paid");
            return;
        }

        // 2: a sapphire bead on the counter, an empty hand on the meat's tray: one meat, the pile gone, the change dropped
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.setBlock(STALL.above(), CommonsRegistries.pile(Coins.Kind.SAPPHIRE));
        long offered = Coins.Kind.SAPPHIRE.value, treasury = s.market().treasury();
        p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, tray);
        long paid = s.market().treasury() - treasury, change = copperDropped(level, at);
        if (!level.getBlockState(at.above()).isAir()) {
            helper.fail("the bead pile should be taken: " + level.getBlockState(at.above()));
            return;
        }
        helper.assertItemEntityPresent(meat, STALL.above(), 2.0);
        if (paid <= 0 || change <= 0 || paid + change != offered) {
            helper.fail("a sapphire bead (" + offered + "c) should pay the price and drop the rest: paid " + paid + "c, change " + change + "c");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "stall_cargo")
    public static void cargoRechecksThePileAndDebitsTheShelvesOnce(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "butcher");
        var level = h.getLevel();
        var customer = TownShopGameTest.customer(h, 0);
        var s = shop.town().settlement;
        var good = DailyTick.goods.get("meat").orElseThrow();
        var item = TownShop.goods("meat").orElseThrow();
        h.setBlock(STALL, CommonsRegistries.MARKET_STALL.get());
        BlockPos at = h.absolutePos(STALL);
        var tray = new BlockHitResult(Vec3.atLowerCornerOf(at).add(13 / 16.0, 5 / 16.0, 2 / 16.0), Direction.NORTH, at, false);
        var pile = CommonsRegistries.pile(Coins.Kind.SAPPHIRE).defaultBlockState();
        h.setBlock(STALL.above(), pile);
        s.market.setStock("meat", 0);
        TownStock.refresh(level, shop.town());
        double stock = s.market.stock("meat");
        long treasury = s.market.treasury();
        long offered = 2 * Coins.Kind.SAPPHIRE.value;
        var expected = s.market.quotePurchase(good, item.getDefaultMaxStackSize(), s.target(good),
                MarketStallBlock.factor(shop.person(), customer),
                com.cybersicilian.exile_core.skills.Precision.exactChange(customer), offered, TownWants.reserve(s, good));
        h.assertTrue(expected.units() > 1, "fixture needs a bulk order");
        Runnable use = () -> customer.gameMode.useItemOn(customer, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, tray);
        try {
            customer.setShiftKeyDown(true);
            use.run();
            use.run();
            h.assertTrue(level.getBlockState(at.above()) == pile, "holding use must never buy the cargo");
            customer.setShiftKeyDown(false);
            StallOrder.update(customer);
            h.setBlock(STALL.above(), pile.setValue(CoinPileBlock.COINS, 2));
            customer.setShiftKeyDown(true);
            use.run();
            h.assertTrue(s.market.treasury() == treasury && s.market.stock("meat") == stock
                    && copperDropped(level, at) == 0, "changed payment requires a fresh quote");
            customer.setShiftKeyDown(false);
            StallOrder.update(customer);
            customer.setShiftKeyDown(true);
            use.run();
            TownStock.refresh(level, shop.town());
            int items = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2)).stream()
                    .map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(items == expected.units() && s.market.stock("meat") == stock - items,
                    "the delivered units must stay off the books after counting the chest");
            h.assertTrue(level.getBlockState(at.above()).isAir() && s.market.treasury() == treasury + expected.coins()
                    && copperDropped(level, at) == offered - expected.coins(), "pay the quoted amount and drop exact change");
            h.assertTrue(PriceBook.today(level.getServer(), s).volume().getOrDefault("meat", 0L) == items,
                    "the board must count only the settled order");
        } finally {
            customer.setShiftKeyDown(false);
            StallOrder.cancel(customer);
        }
        h.succeed();
    }

    /** The copper value of the beads lying round the stall. */
    private static long copperDropped(ServerLevel level, BlockPos at) {
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2));
        long copper = 0;
        for (ItemEntity e : items) if (e.getItem().getItem() instanceof CoinItem) copper += Purse.value(e.getItem()) * e.getItem().getCount();
        return copper;
    }
}
