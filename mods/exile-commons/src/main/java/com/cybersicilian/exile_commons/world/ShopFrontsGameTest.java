package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.ShopRank;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A trader's shop in the world ({@link ShopFronts}): put up at the size they earn, theirs alone, gone when they are. */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShopFrontsGameTest {
    private ShopFrontsGameTest() {}

    @GameTest(template = "empty", batch = "shop_fronts", timeoutTicks = 200)
    public static void aTraderWhoProspersGetsAShopOfTheirOwn(GameTestHelper h) {
        BlockPos a = new BlockPos(-8, 1, -8), b = new BlockPos(10, 8, 10);
        Arena.whenLoaded(h, a, b, () -> {
            Arena.open(h, a.above(), b);
            for (BlockPos p : BlockPos.betweenClosed(a, new BlockPos(b.getX(), a.getY(), b.getZ()))) h.setBlock(p, Blocks.STONE);
            TownShopGameTest.Shop1 s = TownShopGameTest.shop(h, "butcher");
            ServerLevel level = h.getLevel();

            s.person().turnover = ShopRank.SHOP.opens + 1;
            s.town().shopLooked.clear();
            ShopFronts.tend(level, s.town());
            Optional<ShopFronts.Front> shop = ShopFronts.of(s.town(), s.person().id);
            h.assertTrue(shop.filter(f -> f.rank() == ShopRank.SHOP).isPresent(), "a good trade earns a shop, got " + shop);
            ShopFronts.Front f = shop.orElseThrow();
            for (int i = 0; i < f.cells().size(); i++) {
                BlockPos at = f.cells().get(i);
                h.assertTrue(level.getBlockState(at).is(CommonsRegistries.SHOP_COUNTER.get())
                        && level.getBlockEntity(at) instanceof MarketStallBlockEntity e && s.person().id.equals(e.keeper()),
                        "block " + i + " of the shop stands and is its keeper's: " + level.getBlockState(at));
                h.assertTrue(Block.getDrops(level.getBlockState(at), level, at, level.getBlockEntity(at)).isEmpty(),
                        "a shop the town put up gives nothing back");
            }
            h.assertTrue(f.cells().stream().map(c -> MarketStallBlock.column(level, c, level.getBlockState(c))).distinct().count() == 2,
                    "its two blocks show different goods");
            h.assertTrue(MarketHalls.anchor(DayPlan.Phase.MARKET, s.town(), s.person()).equals(Optional.of(f.stand())),
                    "its keeper stands behind it at the market hour");

            s.town().settlement.people.remove(s.person());
            ShopFronts.tend(level, s.town());
            h.assertTrue(s.town().shops.isEmpty() && f.cells().stream().allMatch(c -> level.getBlockState(c).isAir()),
                    "a shop goes with its keeper");
            h.succeed();
        });
    }
}
