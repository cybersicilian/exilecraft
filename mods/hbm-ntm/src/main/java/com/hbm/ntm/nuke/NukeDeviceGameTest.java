package com.hbm.ntm.nuke;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.StrikeGuard;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Slice 5b (#3400): a gun-type bomb takes its core, refuses the key on forbidden ground, arms, counts down, goes, and a
 * crater starts with a mushroom cloud over it. The countdown is cut to two seconds and the crater to radius 3 so the
 * test stays small; the guard is swapped as in {@link CraterGameTest}.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class NukeDeviceGameTest {
    private static final BlockPos BOMB = new BlockPos(6, 6, 6);

    private NukeDeviceGameTest() {}

    private static StrikeGuard guard(boolean forbid) {
        return new StrikeGuard() {
            @Override public boolean shields(ServerLevel l, BlockPos pos, @Nullable UUID owner) { return false; }
            @Override public double falloutShare(ServerLevel l, BlockPos pos, @Nullable UUID owner) { return 1; }
            @Override public boolean forbids(ServerLevel l, BlockPos centre) { return forbid; }
            @Override public void struck(ServerLevel l, BlockPos centre, @Nullable UUID owner, String device) {}
        };
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anArmedGunTypeBombCountsDownAndCraters(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 1; x <= 11; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 11; z++) h.setBlock(x, y, z, Blocks.STONE);
        h.setBlock(BOMB, NukeRegistry.GUN_TYPE.get());
        NukeDevice d = (NukeDevice) h.getBlockEntity(BOMB);
        d.radius = 3;
        StrikeGuard.install(guard(false));
        h.assertFalse(d.arm(level, null), "an empty device took the key");
        d.load(level);
        StrikeGuard.install(guard(true));
        h.assertFalse(d.arm(level, null), "the key turned on forbidden ground");
        StrikeGuard.install(guard(false));
        h.assertTrue(d.arm(level, null), "the loaded device would not arm");
        h.assertTrue(d.armed() && d.countdown == NukeDevice.COUNTDOWN, "the countdown did not start at 30 s");
        h.assertBlockProperty(BOMB, NukeBlock.ARMED, true);
        d.countdown = 40;
        h.startSequence()
                .thenExecuteAfter(5, () -> h.assertTrue(d.countdown < 40, "the countdown is not running"))
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.AIR, BOMB))
                .thenExecute(() -> h.assertFalse(level.getEntitiesOfClass(MushroomCloud.class,
                        new AABB(h.absolutePos(BOMB)).inflate(4)).isEmpty(), "no mushroom cloud rose"))
                .thenWaitUntil(() -> h.assertFalse(Craters.busy(level), "the crater is still working"))
                .thenExecute(() -> {
                    StrikeGuard.install(null);
                    h.assertBlockPresent(Blocks.AIR, BOMB.below(2));
                    level.getEntitiesOfClass(MushroomCloud.class, new AABB(h.absolutePos(BOMB)).inflate(4)).forEach(MushroomCloud::discard);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aThermonuclearDeviceHasExcavationStatsAndCraters(GameTestHelper h) {
        h.assertTrue(NukeKind.THERMONUCLEAR.radius == 112, "thermonuclear radius is not 112");
        h.assertTrue(Math.abs(NukeKind.THERMONUCLEAR.fallout - 0.2) < 1e-6, "thermonuclear fallout share is not 0.2");
        h.assertTrue(NukeRegistry.core(NukeKind.THERMONUCLEAR) == NukeRegistry.THERMONUCLEAR_CORE.get(),
                "thermonuclear device does not take THERMONUCLEAR_CORE");
        ServerLevel level = h.getLevel();
        for (int x = 1; x <= 11; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 11; z++) h.setBlock(x, y, z, Blocks.STONE);
        h.setBlock(BOMB, NukeRegistry.THERMONUCLEAR.get());
        NukeDevice d = (NukeDevice) h.getBlockEntity(BOMB);
        d.radius = 3;
        StrikeGuard.install(guard(false));
        d.load(level);
        h.assertTrue(d.arm(level, null), "loaded thermonuclear device would not arm");
        d.countdown = 20;
        h.startSequence()
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.AIR, BOMB))
                .thenWaitUntil(() -> h.assertFalse(Craters.busy(level), "the crater is still working"))
                .thenExecute(() -> {
                    StrikeGuard.install(null);
                    h.assertBlockPresent(Blocks.AIR, BOMB.below(2));
                    level.getEntitiesOfClass(MushroomCloud.class, new AABB(h.absolutePos(BOMB)).inflate(4)).forEach(MushroomCloud::discard);
                })
                .thenSucceed();
    }
}
