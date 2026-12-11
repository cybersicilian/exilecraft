package com.hbm.ntm.nuke;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.StrikeGuard;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Slice 5's crater engine (#2527): a small crater in a stone cube empties its sphere and leaves the stone past it, and
 * a block on shielded ground stands. The guard is swapped for the test (spawn's no-go would refuse a GameTest near the
 * world origin) and put back after.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class CraterGameTest {
    private static final BlockPos CENTRE = new BlockPos(6, 6, 6), SHIELDED = new BlockPos(6, 6, 8);

    private CraterGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCraterEmptiesItsSphereAndSparesShieldedGround(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos shielded = h.absolutePos(SHIELDED);
        StrikeGuard test = new StrikeGuard() {
            @Override
            public boolean shields(ServerLevel l, BlockPos pos, @Nullable UUID owner) { return pos.equals(shielded); }

            @Override
            public double falloutShare(ServerLevel l, BlockPos pos, @Nullable UUID owner) { return 1; }

            @Override
            public boolean forbids(ServerLevel l, BlockPos centre) { return false; }

            @Override
            public void struck(ServerLevel l, BlockPos centre, @Nullable UUID owner, String device) {}
        };
        for (int x = 1; x <= 11; x++) for (int y = 1; y <= 11; y++) for (int z = 1; z <= 11; z++) h.setBlock(x, y, z, Blocks.STONE);
        StrikeGuard.install(test);
        h.assertTrue(Craters.detonate(level, h.absolutePos(CENTRE), NukeKind.IMPLOSION, null, 4), "the crater was refused");
        h.succeedWhen(() -> {
            h.assertFalse(Craters.busy(level), "the crater is still working");
            StrikeGuard.install(null);
            h.assertBlockPresent(Blocks.AIR, CENTRE);
            h.assertBlockPresent(Blocks.AIR, CENTRE.east(3));
            h.assertBlockPresent(Blocks.AIR, CENTRE.below(3));
            h.assertBlockPresent(Blocks.STONE, CENTRE.east(5));
            h.assertBlockPresent(Blocks.STONE, SHIELDED);
        });
    }
}
