package com.cybersicilian.exile.compat.tradingpost;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.MarketHalls;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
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
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Fuzs' Trading Post in the pack's towns (run with {@code -PwithTradingPost}): out of doors it won't open; in a Market
 * Hall it lists the butcher keeping shop inside and not the one standing just outside, and a trade there moves the
 * town's market. A post opened in a hall tells the town it has one, and forgets it once the post is gone (#1005); at
 * the market hour a butcher walks in through the door and stands by the post (#1006). Each test builds its own hall
 * above the test's spot, in a batch of its own. Registered by {@link ExileCompat} only when Exile Commons is on the
 * runtime: no {@code @GameTestHolder}, because NeoForge loads every holder class and this one names Commons types
 * (a flagless compat run crashed on it, #1129).
 */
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
        TownspersonEntity e = walker(helper, town, at);
        e.setNoAi(true);
        return e;
    }

    /** A herder of the town standing at {@code at}, with their wits about them and their home there. */
    private static TownspersonEntity walker(GameTestHelper helper, SettlementData.Town town, BlockPos at) {
        ServerLevel level = helper.getLevel();
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.profession = "butcher";
        town.settlement.people.add(person);
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        e.setUUID(person.id);
        e.setOutfit("butcher");
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        e.setHome(at);
        level.addFreshEntity(e);
        return e;
    }

    /** A mock player (a FakePlayer can't open menus) uses the post at {@code at}. */
    private static ServerPlayer use(GameTestHelper helper, BlockPos at, BlockPos stand) {
        ServerPlayer p = MockPlayers.join(helper, "post_trader");
        p.setData(Purse.COPPER, 10_000L);
        p.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        helper.getLevel().getBlockState(at).useWithoutItem(helper.getLevel(), p,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        return p;
    }

    private static void done(GameTestHelper helper, ServerPlayer p) {
        p.closeContainer();
        MockPlayers.leave(p);
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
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

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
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

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH + "_known")
    public static void aTownKnowsItsHallUntilThePostGoes(GameTestHelper helper) {
        if (!loaded()) {
            helper.succeed();
            return;
        }
        // The daily check judges a hall only with its surroundings loaded: load them now (nothing here needs ticking).
        int r = MarketHalls.SCAN_REACH;
        BlockPos a = helper.absolutePos(new BlockPos(2 + W / 2 - r, 0, 2 + D / 2 - r));
        BlockPos b = helper.absolutePos(new BlockPos(2 + W / 2 + r, 0, 2 + D / 2 + r));
        for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++)
            for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++)
                helper.getLevel().getChunk(cx, cz);
        hallKnownThenForgotten(helper);
    }

    private static void hallKnownThenForgotten(GameTestHelper helper) {
        BlockPos in = hall(helper);
        BlockPos at = in.offset(W / 2, 0, D / 2);
        SettlementData.Town town = town(helper, at);
        helper.getLevel().setBlockAndUpdate(at, post().defaultBlockState());
        done(helper, use(helper, at, in.offset(W / 2, 0, 1)));
        if (!at.equals(town.marketHall)) {
            helper.fail("Opening a post in a Market Hall should record the hall, but the town has " + town.marketHall);
            return;
        }
        SettlementData data = SettlementData.get(helper.getLevel().getServer());
        MarketHalls.check(helper.getLevel(), data, town);
        if (town.marketHall == null) {
            helper.fail("The daily check forgot a hall that is still a hall");
            return;
        }
        helper.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        MarketHalls.check(helper.getLevel(), data, town);
        if (town.marketHall != null) helper.fail("With its post gone the room is no hall, but the town still records " + town.marketHall);
        else helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH + "_market_hour", timeoutTicks = 1200)
    public static void aShopkeeperWalksToTheHallAtTheMarketHour(GameTestHelper helper) {
        if (!loaded()) {
            helper.succeed();
            return;
        }
        Arena.whenLoaded(helper, new BlockPos(0, 0, 0), new BlockPos(W + 10, 8, D + 4), () -> marketHour(helper));
    }

    private static void marketHour(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos in = hall(helper);
        for (int x = W; x <= W + 6; x++) for (int z = -1; z <= D; z++) level.setBlockAndUpdate(in.offset(x, -1, z), Blocks.STONE_BRICKS.defaultBlockState());
        BlockPos door = in.offset(W, 0, 2);
        level.setBlockAndUpdate(door, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos at = in.offset(W / 2, 0, D / 2);
        SettlementData.Town town = town(helper, at);
        level.setBlockAndUpdate(at, post().defaultBlockState());
        MarketHalls.record(level, at);
        TownspersonEntity herder = walker(helper, town, in.offset(W + 4, 0, 2));
        TownClock.Source clock = TownClock.worldClock(town); // the world clock, not the local sun over the test (#2781)
        TownClock.install(clock);
        level.setDayTime(10_000); // the market hour, whatever the herder's own offset
        Item meat = TownShop.goods("meat").orElseThrow();
        helper.succeedWhen(() -> {
            RoomsAt.Room hall = RoomsAt.roomAt(level, at).orElse(null);
            helper.assertTrue(hall != null && hall.holds(herder), "the herder is not inside the hall yet: " + herder.blockPosition()
                    + ", anchored at " + herder.getRestrictCenter() + " within " + herder.getRestrictRadius() + ", hall " + at);
            ServerPlayer p = use(helper, at, in.offset(W / 2, 0, 1));
            try {
                long meats = p.containerMenu instanceof MerchantMenu m
                        ? m.getOffers().stream().filter(o -> o.getResult().is(meat)).count() : -1;
                helper.assertTrue(meats == 1, "the post should list the herder who walked in once, listed meat " + meats);
            } finally {
                done(helper, p);
            }
            TownClock.remove(clock);
        });
    }
}
