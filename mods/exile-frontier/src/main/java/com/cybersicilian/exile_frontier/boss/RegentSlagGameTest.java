package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Slag Regent's slag burns only those standing in it (#2165, {@link RegentSlagBlock}): a pig in a molten cell is
 * burned, one three blocks off is not, and one hanging just over its cell (feet above the layer, as a player leaping
 * over it) is not either. Pigs stand in for players because they tick and move, which is what touches a block; test
 * players are never ticked.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegentSlagGameTest {
    private RegentSlagGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "regent_slag_burn")
    public static void slagBurnsOnlyThoseStandingInIt(GameTestHelper helper) {
        // The runner's barrier cage roofs the template at y 2: the cell the first pig stands in was a barrier, so the
        // slag was laid a block over its head and it smothered unburned. Open the cage before the floor goes down.
        Arena.open(helper, new BlockPos(-1, 1, -1), new BlockPos(1, 2, 1));
        for (int x = -1; x <= 6; x++) {
            for (int z = -1; z <= 5; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        BlockPos inCell = new BlockPos(1, 2, 1);
        BlockPos overCell = new BlockPos(1, 2, 4);
        for (BlockPos cell : List.of(inCell, overCell)) {
            List<BlockPos> laid = RegentSlag.splash(helper.getLevel(), helper.absolutePos(cell), new int[][] {{0, 0}});
            helper.assertTrue(laid.size() == 1, "no slag was laid at " + cell);
        }
        Pig in = helper.spawnWithNoFreeWill(EntityType.PIG, Vec3.atBottomCenterOf(inCell));
        Pig off = helper.spawnWithNoFreeWill(EntityType.PIG, Vec3.atBottomCenterOf(inCell.east(3)));
        Pig over = helper.spawnWithNoFreeWill(EntityType.PIG, Vec3.atBottomCenterOf(overCell).add(0.0, 0.6, 0.0));
        over.setNoGravity(true); // its feet stay 0.6 over the layer: in the cell's block, above the wade
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(burned(in), "the pig standing in the slag was never burned"))
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(off.getHealth() == off.getMaxHealth(), "the slag burned a pig three blocks off");
                    helper.assertTrue(over.getHealth() == over.getMaxHealth(), "the slag burned a pig hanging over it");
                    helper.assertTrue(over.getY() > helper.absolutePos(overCell).getY() + 0.3,
                            "the hanging pig sank into the layer");
                })
                .thenSucceed();
    }

    private static boolean burned(Pig pig) {
        DamageSource last = pig.getLastDamageSource();
        return pig.getHealth() < pig.getMaxHealth() && last != null && last.is(DamageTypes.HOT_FLOOR);
    }
}
