package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1284: a band member lays its snare at its feet, once; a townsperson who walks into a snare is held and the snare is
 * spent, while a monster steps over it and leaves it set. Roofless ({@code skyAccess}): (1, 2, 1) is in the barrier
 * ceiling of the one-block template otherwise, where no snare can be laid (#1995).
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SnareGameTest {
    private SnareGameTest() {}

    @GameTest(template = "empty", skyAccess = true)
    public static void aSnareHoldsATownspersonButNotAMonster(GameTestHelper h) {
        BlockPos villagerAt = new BlockPos(1, 2, 1), zombieAt = new BlockPos(3, 2, 1);
        for (BlockPos p : new BlockPos[] {villagerAt, zombieAt}) {
            h.setBlock(p.below(), Blocks.STONE);
            h.setBlock(p, RaidsInit.SNARE.get());
        }
        // With free will: a mob without AI never moves, so it never steps into the snare (#1995).
        Mob villager = h.spawn(EntityType.VILLAGER, villagerAt);
        h.spawn(EntityType.ZOMBIE, zombieAt);
        h.succeedWhen(() -> {
            h.assertBlockNotPresent(RaidsInit.SNARE.get(), villagerAt);
            h.assertTrue(villager.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the villager should be held");
            h.assertBlockPresent(RaidsInit.SNARE.get(), zombieAt);
        });
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void aMemberLaysASnareAtItsFeet(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at.below(), Blocks.STONE);
        Mob kobold = h.spawnWithNoFreeWill(EntityType.ZOMBIE, at);
        h.runAfterDelay(2, () -> {
            h.assertTrue(ForceHabits.lay(h.getLevel(), kobold, RaidsInit.SNARE.get()), "the first snare should be laid");
            h.assertBlockPresent(RaidsInit.SNARE.get(), at);
            h.assertTrue(kobold.getPersistentData().getBoolean(ForceHabits.LAID), "the member should remember it laid one");
            h.succeed();
        });
    }
}
