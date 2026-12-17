package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile.rules.work.Cadence;
import com.cybersicilian.exile.rules.work.Phrase;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Working in time (docs/station-work.md § Working in time) on a real clock: strokes a tempo apart fill the swing, the
 * same number held down stays at one each, and moving to another block starts over.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SwingGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3), OTHER = new BlockPos(5, 2, 3);
    private static final int TEMPO = 12, STROKES = 8;

    private SwingGameTest() {}

    /** Strikes {@code STROKES} times, {@code gap} ticks apart; {@code worth[0]} sums them, {@code worth[1]} is the last. */
    private static FakePlayer strike(GameTestHelper helper, int gap, int[] worth) {
        FakePlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "swing" + gap));
        for (int i = 0; i < STROKES; i++) helper.runAtTickTime(1 + i * gap, () -> {
            worth[1] = Swing.swing(p, Worker.of(p), helper.absolutePos(AT), TEMPO, null, Phrase.EVEN);
            worth[0] += worth[1];
        });
        return p;
    }

    @GameTest(template = "room7", timeoutTicks = 200)
    public static void strokesInTimeDoMore(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.STONE);
        helper.setBlock(OTHER, Blocks.STONE);
        int[] timed = new int[2], held = new int[2];
        FakePlayer p = strike(helper, TEMPO, timed);
        strike(helper, 4, held);
        int full = new Cadence(Cadence.FULL, 0).worth(TEMPO);
        helper.runAtTickTime(1 + STROKES * TEMPO, () -> {
            helper.assertTrue(timed[1] == full, "a full swing is worth " + full + ", got " + timed[1]);
            helper.assertTrue(held[0] == STROKES, "held strokes are worth one each, got " + held[0] + " from " + STROKES);
            helper.assertTrue(Swing.swing(p, Worker.of(p), helper.absolutePos(OTHER), TEMPO, null, Phrase.EVEN) == 1, "another block starts over");
            helper.succeed();
        });
    }
}
