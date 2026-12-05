package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.defence.Listening;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The listening drum (#1907): a dig within {@link Listening#RANGE} blocks turns its needle toward the dig and gives a
 * redstone signal by the distance, one past it doesn't, the signal falls quiet {@link Listening#HOLD} ticks after the
 * last dig, and a drum broken hears nothing more. Legends' sappers tell it their digs ({@code RaiderRoles.onDig}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ListeningDrumGameTest {
    private static final BlockPos DRUM = new BlockPos(1, 1, 1);

    private ListeningDrumGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDrumHearsDiggingInReachAndNotPastIt(GameTestHelper h) {
        h.setBlock(DRUM, DefenseRegistry.LISTENING_DRUM.get());
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(DRUM);
        BlockPos far = at.offset(Listening.RANGE + 6, 0, 0), near = at.offset(0, -4, -12);
        // Its block entity signs in with the drums as the world adds it, a tick or two after it is set.
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ListeningDrumBlockEntity drum = h.getBlockEntity(DRUM);
                    h.assertFalse(ListeningDrums.watched(level, far), "a dig past its reach isn't watched");
                    ListeningDrums.hear(level, far);
                    h.assertTrue(drum.power() == 0, "a dig past its reach gives no signal: " + drum.power());
                    h.assertTrue(ListeningDrums.watched(level, near), "a dig twelve blocks off is watched");
                    ListeningDrums.hear(level, near);
                    int want = Listening.signal(Math.sqrt(4 * 4 + 12 * 12));
                    h.assertTrue(drum.power() == want, "a dig twelve blocks off gives " + want + ", not " + drum.power());
                    h.assertTrue(h.getBlockState(DRUM).getSignal(level, at, Direction.UP) == want, "the block gives the signal");
                    h.assertTrue(Math.abs(drum.parts().target(ListeningDrumBlockEntity.NEEDLE)) < 1e-6,
                            "the needle points north at it: " + drum.parts().target(ListeningDrumBlockEntity.NEEDLE));
                })
                .thenIdle(Listening.HOLD + 5)
                .thenExecute(() -> {
                    ListeningDrumBlockEntity drum = h.getBlockEntity(DRUM);
                    h.assertTrue(drum.power() == 0, "it falls quiet once the digging stops: " + drum.power());
                    h.destroyBlock(DRUM);
                    h.assertFalse(ListeningDrums.watched(level, near), "a broken drum hears nothing");
                    ListeningDrums.hear(level, near);
                })
                .thenSucceed();
    }
}
