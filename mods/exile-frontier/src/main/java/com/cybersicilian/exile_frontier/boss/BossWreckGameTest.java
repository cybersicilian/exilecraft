package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@link BossWreck} (docs/bosses/wreck-and-passives.md): a crater breaks what its grade allows and never a block entity
 * or the boss's spared lever; a wipe mends it all; a kill mends only the arena's built stone; what it changed survives
 * a save. Each waits for its floor's chunks ({@code Arena.whenLoaded}, HANDOFF's 1-block template gotcha).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossWreckGameTest {
    private BossWreckGameTest() {
    }

    /** A 7 x 7 floor at y 1: forge stone in the west half, netherrack in the east, a chest at the middle's edge. */
    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), x < 3 ? FrontierRegistries.FORGE_STONE.get() : Blocks.NETHERRACK);
                helper.setBlock(new BlockPos(x, 0, z), Blocks.NETHERRACK);
            }
        }
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.CHEST);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_wreck")
    public static void craterBreaksByGradeAndAWipeMendsIt(GameTestHelper helper) {
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(7, 5, 7), () -> craterBreaksByGradeAndAWipeMendsItBody(helper));
    }

    private static void craterBreaksByGradeAndAWipeMendsItBody(GameTestHelper helper) {
        floor(helper);
        SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(3, 4, 6));
        regent.setNoAi(true);
        ServerLevel level = helper.getLevel();
        Vec3 mid = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3)));

        regent.wreck().crater(level, mid, 3.0, 1, BossWreck.Grade.of(1.0F)); // netherrack (0.4) only
        helper.assertBlockPresent(FrontierRegistries.FORGE_STONE.get(), new BlockPos(2, 1, 3));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 1, 3));
        helper.assertBlockPresent(Blocks.CHEST, new BlockPos(4, 1, 3));

        regent.wreck().crater(level, mid, 3.0, 1, RegentWreck.FLOOR); // and its own forge floor
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 1, 3));

        CompoundTag saved = regent.saveWithoutId(new CompoundTag());
        helper.assertTrue(saved.contains("Wreck"), "what it broke is not saved");

        regent.wreck().mend(level, true);
        helper.assertBlockPresent(FrontierRegistries.FORGE_STONE.get(), new BlockPos(2, 1, 3));
        helper.assertBlockPresent(Blocks.NETHERRACK, new BlockPos(3, 1, 3));
        regent.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_wreck")
    public static void aKillMendsOnlyTheBuiltStone(GameTestHelper helper) {
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(7, 5, 7), () -> aKillMendsOnlyTheBuiltStoneBody(helper));
    }

    private static void aKillMendsOnlyTheBuiltStoneBody(GameTestHelper helper) {
        floor(helper);
        SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(3, 4, 6));
        regent.setNoAi(true);
        ServerLevel level = helper.getLevel();
        regent.wreck().crater(level, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))), 3.0, 1,
                RegentWreck.FLOOR);
        regent.wreck().mend(level, false);
        helper.assertBlockPresent(FrontierRegistries.FORGE_STONE.get(), new BlockPos(2, 1, 3));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 1, 2)); // the wild ground keeps its scar
        regent.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_wreck")
    public static void aBlockSetInTheCraterIsNotSweptAway(GameTestHelper helper) {
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(7, 5, 7), () -> aBlockSetInTheCraterIsNotSweptAwayBody(helper));
    }

    private static void aBlockSetInTheCraterIsNotSweptAwayBody(GameTestHelper helper) {
        floor(helper);
        SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(3, 4, 6));
        regent.setNoAi(true);
        ServerLevel level = helper.getLevel();
        regent.wreck().crater(level, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))), 3.0, 1,
                BossWreck.Grade.of(1.0F));
        helper.setBlock(new BlockPos(4, 1, 2), Blocks.OAK_PLANKS); // a player built over the scar
        regent.wreck().mend(level, true);
        helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(4, 1, 2));
        regent.discard();
        helper.succeed();
    }
}
