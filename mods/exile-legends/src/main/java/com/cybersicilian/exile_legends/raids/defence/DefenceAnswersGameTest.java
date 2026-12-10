package com.cybersicilian.exile_legends.raids.defence;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_core.defense.DefenseRegistry;
import com.cybersicilian.exile_core.defense.ListeningDrumBlockEntity;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The answers to the raider roles at work (docs/invasions-and-defense.md; #1907, #556): barbed coping cuts a climber
 * down and holds it in; a thief passes a bound chest by and robs the crate beyond it; a listening drum hears a sapper
 * dig through an earth wall. Each raider is a husk (it doesn't burn by day) penned in a 3 by 3 yard with its goal twelve
 * blocks east, as in the roles' own tests.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DefenceAnswersGameTest {
    /** The pen's east wall stands at x 4; a raider past this x is out. */
    private static final double OUT = 5;

    private DefenceAnswersGameTest() {
    }

    /** A stone floor at y 1 from x 0 to 12, and a pen round x 1 to 3, z 1 to 3: walls {@code high} tall, the east one of {@code east}. */
    private static void pen(GameTestHelper h, int high, Block east) {
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        for (int y = 2; y < 2 + high; y++) {
            for (int i = 0; i <= 4; i++) {
                h.setBlock(new BlockPos(0, y, i), Blocks.STONE_BRICKS);
                h.setBlock(new BlockPos(i, y, 0), Blocks.STONE_BRICKS);
                h.setBlock(new BlockPos(i, y, 4), Blocks.STONE_BRICKS);
                h.setBlock(new BlockPos(4, y, i), i == 0 || i == 4 ? Blocks.STONE_BRICKS : east);
            }
        }
    }

    private static Mob raider(GameTestHelper h, RaidRole role) {
        Mob m = h.spawn(EntityType.HUSK, new BlockPos(2, 2, 2));
        RaiderRoles.give(m, role, null, h.absolutePos(new BlockPos(12, 2, 2)));
        return m;
    }

    private static boolean out(GameTestHelper h, Mob m) {
        return m.getX() > h.absolutePos(new BlockPos(0, 0, 0)).getX() + OUT;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void barbedCopingCutsAClimberDown(GameTestHelper h) {
        pen(h, 3, Blocks.STONE_BRICKS);
        // Coping along the top of the east wall, its lip leaning in over the yard, toward the climber.
        for (int z = 0; z <= 4; z++) {
            h.setBlock(new BlockPos(4, 5, z), DefenseRegistry.BARBED_COPING.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
        }
        Mob m = raider(h, RaidRole.CLIMBER);
        float whole = m.getMaxHealth();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!m.isAlive() || m.getHealth() < whole, "the barbs should cut the climber"))
                .thenIdle(100)
                .thenExecute(() -> h.assertFalse(out(h, m), "the coping should hold the climber in"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, skyAccess = true)
    public static void aThiefPassesABoundChestBy(GameTestHelper h) {
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 4; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 2, z), Blocks.AIR); // the template's barrier walls (x 2, z 2) stand in the way (#1995)
            }
        }
        BlockPos bound = new BlockPos(3, 2, 2), crate = new BlockPos(7, 2, 2);
        h.setBlock(bound, StorageRegistry.BOUND_CHEST.get());
        h.setBlock(crate, Blocks.CHEST);
        StorageBoxBlockEntity strongbox = h.getBlockEntity(bound);
        strongbox.setItem(0, new ItemStack(Items.GOLD_INGOT, 16));
        ChestBlockEntity chest = h.getBlockEntity(crate);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 16));
        Mob m = h.spawn(EntityType.HUSK, new BlockPos(1, 2, 2));
        RaiderRoles.give(m, RaidRole.THIEF, null, h.absolutePos(new BlockPos(1, 2, -20)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(m.getMainHandItem().is(Items.IRON_INGOT), "the thief should rob the chest"))
                .thenExecute(() -> {
                    h.assertTrue(strongbox.getItem(0).is(Items.GOLD_INGOT) && strongbox.getItem(0).getCount() == 16,
                            "the bound chest should keep its gold");
                    m.discard();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aListeningDrumHearsASapper(GameTestHelper h) {
        pen(h, 3, Blocks.DIRT);
        BlockPos at = new BlockPos(10, 2, 2);
        h.setBlock(at, DefenseRegistry.LISTENING_DRUM.get());
        Mob m = raider(h, RaidRole.SAPPER);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(((ListeningDrumBlockEntity) h.getBlockEntity(at)).power() > 0,
                        "the drum should hear the sapper dig"))
                .thenExecute(m::discard)
                .thenSucceed();
    }
}
