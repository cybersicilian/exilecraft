package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@link PassiveRows} (#2717): each built boss lists its row's passives once spawned, and each runs its rest passives a
 * while without failing; the light wreckers' turns change what their row names and leave the rest.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PassiveRowsGameTest {
    private PassiveRowsGameTest() {
    }

    /** Spawns {@code type} on an open floor, checks it lists passives and ticks them in both stances. */
    private static <T extends FrontierBoss> void lists(GameTestHelper helper, Supplier<EntityType<T>> type) {
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(7, 5, 7), () -> {
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
            T boss = helper.spawn(type.get(), new BlockPos(3, 1, 3));
            boss.setNoAi(true);
            helper.assertFalse(boss.passives().isEmpty(), type.get().getDescriptionId() + " lists no passives");
            for (int t = 0; t < 120; t++) { // at rest (no target): every period of its rest passives comes round
                boss.tickCount++;
                boss.passives().tick(boss, helper.getLevel());
            }
            boss.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void tollingRingListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.TOLLING_RING);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void oozeRegentListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.OOZE_REGENT);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void splinterMatriarchListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.SPLINTER_MATRIARCH);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void thrummotherListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.THRUMMOTHER);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void mossbackEngineListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.MOSSBACK_ENGINE);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void foundryKeeperListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.FOUNDRY_KEEPER);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void galeOrreryListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.GALE_ORRERY);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void selenarchListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.SELENARCH);
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void vohrYmTeratListsItsRow(GameTestHelper helper) {
        lists(helper, FrontierRegistries.VOHR_YM_TERAT);
    }

    /** The Ooze's gel trail: the cell it stood on is slick once it has moved off it, and dry after its time. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_passives")
    public static void gelTrailWetsAndDries(GameTestHelper helper) {
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(7, 5, 7), () -> {
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
            var boss = helper.spawn(FrontierRegistries.OOZE_REGENT.get(), new BlockPos(3, 1, 3));
            boss.setNoAi(true);
            boss.setOnGround(true);
            GelTrail trail = new GelTrail(1.0, net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER);
            boss.tickCount = 4;
            trail.tick(boss, helper.getLevel(), Stance.FIGHT);
            helper.assertTrue(trail.slick(boss.blockPosition()), "the cell under it is not slick");
            trail.end(boss, helper.getLevel(), false);
            helper.assertFalse(trail.slick(boss.blockPosition()), "the trail outlived the fight");
            boss.discard();
            helper.succeed();
        });
    }

    /** The Ooze dissolves wool and leaves, not stone; the Orrery strips snow and blows a lit candle out. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "boss_passives")
    public static void lightWreckersTurnWhatTheirRowNames(GameTestHelper helper) {
        helper.assertTrue(PassiveRows.dissolve(Blocks.WHITE_WOOL.defaultBlockState()) != null, "wool kept");
        helper.assertTrue(PassiveRows.dissolve(Blocks.OAK_LEAVES.defaultBlockState()) != null, "leaves kept");
        helper.assertTrue(PassiveRows.dissolve(Blocks.STONE.defaultBlockState()) == null, "stone dissolved");
        helper.assertTrue(PassiveRows.dissolve(Blocks.TALL_GRASS.defaultBlockState()) == null, "half a tall plant taken");
        helper.assertTrue(PassiveRows.strip(Blocks.SNOW.defaultBlockState()) != null, "snow layer kept");
        helper.assertTrue(PassiveRows.strip(Blocks.TORCH.defaultBlockState()) == null, "torch stripped");
        BlockState lit = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true);
        BlockState out = PassiveRows.snuff(lit);
        helper.assertTrue(out != null && !out.getValue(CandleBlock.LIT), "candle still lit");
        helper.assertTrue(PassiveRows.snuff(Blocks.CANDLE.defaultBlockState()) == null, "an unlit candle turned");
        helper.succeed();
    }
}
