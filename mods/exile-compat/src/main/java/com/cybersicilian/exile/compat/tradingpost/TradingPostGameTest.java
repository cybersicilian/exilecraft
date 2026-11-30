package com.cybersicilian.exile.compat.tradingpost;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.Shop;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Fuzs' Trading Post in the pack's towns (run with {@code -PwithTradingPost}): out of doors it won't open; in a Market
 * Hall it lists the herder keeping shop inside and not the one standing just outside, and a trade there moves the
 * town's market. Each test builds its own hall above the test's spot, in a batch of its own.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TradingPostGameTest {
    private static final String BATCH = "exile_trading_post";
    private static final long TREASURY = 5_000;
    /** The hall's inside: 8 by 3 by 6, 144 open blocks, above the Market Hall minimum. */
    private static final int W = 8, H = 3, D = 6;

    private TradingPostGameTest() {}

    private static boolean loaded() {
        return ModList.get().isLoaded("tradingpost") && ModList.get().isLoaded("exile_commons");
    }

    private static Block post() {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("tradingpost", "trading_post"));
    }

    /** The inside corner of the hall: stone-brick floor, walls and roof around W x H x D open blocks. */
    private static BlockPos hall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos in = helper.absolutePos(new BlockPos(2, 4, 2));
        for (int x = -1; x <= W; x++) for (int y = -1; y <= H; y++) for (int z = -1; z <= D; z++) {
            boolean shell = x == -1 || x == W || y == -1 || y == H || z == -1 || z == D;
            level.setBlockAndUpdate(in.offset(x, y, z), shell ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        return in;
    }

    private static SettlementData.Town town(GameTestHelper helper, BlockPos at) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, at, "Market Test");
        Market market = town.settlement.market;
        market.addTreasury(TREASURY - market.treasury());
        // A town's stock is what its storage holds (#1002): a chest under the spot with 40 meat.
        level.setBlockAndUpdate(at.below(2), Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(at.below(2)) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(TownShop.goods("meat").orElseThrow(), 40));
        }
        return town;
    }

    private static TownspersonEntity herder(GameTestHelper helper, SettlementData.Town town, BlockPos at) {
        ServerLevel level = helper.getLevel();
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.profession = "herder";
        town.settlement.people.add(person);
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        e.setUUID(person.id);
        e.setOutfit("herder");
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        e.setNoAi(true);
        level.addFreshEntity(e);
        return e;
    }

    /** A mock player (a FakePlayer can't open menus) uses the post at {@code at}. */
    private static ServerPlayer use(GameTestHelper helper, BlockPos at, BlockPos stand) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        p.setData(Purse.COPPER, 10_000L);
        p.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        helper.getLevel().getBlockState(at).useWithoutItem(helper.getLevel(), p,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        return p;
    }

    private static void done(GameTestHelper helper, ServerPlayer p) {
        p.closeContainer();
        helper.getLevel().getServer().getPlayerList().remove(p);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aTradingPostOutOfDoorsWontOpen(GameTestHelper helper) {
        if (!loaded()) {
            helper.succeed(); // not in this run; -PwithTradingPost adds it
            return;
        }
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town town = town(helper, at);
        herder(helper, town, at.east(2));
        helper.getLevel().setBlockAndUpdate(at, post().defaultBlockState());
        ServerPlayer p = use(helper, at, at.west(2));
        boolean opened = p.containerMenu instanceof MerchantMenu;
        done(helper, p);
        if (opened) helper.fail("A Trading Post out of doors opened its window");
        else helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aMarketHallTradesOnlyWithTheMerchantsInside(GameTestHelper helper) {
        if (!loaded()) {
            helper.succeed();
            return;
        }
        BlockPos in = hall(helper);
        BlockPos at = in.offset(W / 2, 0, D / 2);
        SettlementData.Town town = town(helper, at);
        helper.getLevel().setBlockAndUpdate(at, post().defaultBlockState());
        herder(helper, town, in.offset(1, 0, 1));
        herder(helper, town, in.offset(W + 3, 0, 1)); // outside the wall, well within the post's 24 blocks
        Item meat = TownShop.goods("meat").orElseThrow();
        ServerPlayer p = use(helper, at, in.offset(W / 2, 0, 1));
        try {
            if (!(p.containerMenu instanceof MerchantMenu m) || !m.getClass().getName().startsWith("fuzs.tradingpost")) {
                helper.fail("The Trading Post in a Market Hall opened " + p.containerMenu.getClass().getName());
                return;
            }
            MerchantOffers offers = m.getOffers();
            int sells = -1, meats = 0;
            for (int i = 0; i < offers.size(); i++) {
                if (offers.get(i).getResult().is(meat)) {
                    meats++;
                    sells = i;
                }
            }
            if (meats != 1) {
                helper.fail("The hall should list the one herder inside, but it listed meat " + meats + " times");
                return;
            }
            int units = offers.get(sells).getResult().getCount();
            Market market = town.settlement.market;
            double before = market.stock("meat");
            int made = Shop.trade(p, sells, false);
            if (made != 1 || market.stock("meat") != before - units || market.treasury() <= TREASURY) {
                helper.fail("A trade at the hall made " + made + ", meat stock " + market.stock("meat")
                        + ", treasury " + market.treasury());
                return;
            }
            helper.succeed();
        } finally {
            done(helper, p);
        }
    }
}
