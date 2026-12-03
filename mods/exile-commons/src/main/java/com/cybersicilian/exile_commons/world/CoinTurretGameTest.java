package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.defense.DefenseRegistry;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The coin turret (#505): Core's turret with Commons' coin shot. A chest of garnet beads beside it feeds it; it shoots a
 * hostile, and each shot spends a coin. Laid out as Core's TurretGameTest, in a batch of its own.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CoinTurretGameTest {
    private static final BlockPos TURRET = new BlockPos(3, 1, 0), CHEST = new BlockPos(4, 1, 0), TARGET = new BlockPos(3, 1, 6);
    private static final int COINS = 16;

    private CoinTurretGameTest() {}

    @GameTest(template = "empty", batch = "commons_coin_turret", timeoutTicks = 400)
    public static void aCoinTurretShootsAHostileAndSpendsItsCoins(GameTestHelper h) {
        Arena.whenLoaded(h, TURRET, new BlockPos(CHEST.getX(), TURRET.getY(), TARGET.getZ()), () -> {
            Arena.clear(h, TURRET, (int) Turrets.COIN.range() + 2);
            h.setBlock(TURRET, DefenseRegistry.COIN_TURRET.get());
            h.setBlock(CHEST, Blocks.CHEST);
            ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(CHEST);
            chest.setItem(0, new ItemStack(CommonsRegistries.GARNET_BEAD.get(), COINS));
            Spider spider = h.spawn(EntityType.SPIDER, TARGET);
            spider.setNoAi(true);
            h.succeedWhen(() -> {
                h.assertTrue(chest.getItem(0).getCount() < COINS, "the turret drew no coin from the chest");
                h.assertTrue(spider.getHealth() < spider.getMaxHealth() || !spider.isAlive(), "the spider was not hit");
                h.setBlock(CHEST, Blocks.AIR); // disarm: a fed turret would go on shooting later tests' mobs
                h.setBlock(TURRET, Blocks.AIR);
            });
        });
    }
}
