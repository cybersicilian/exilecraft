package com.hbm.ntm.missile;

import com.hbm.ntm.HbmNtm;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Slice 6 (#2528): a loaded, powered pad aimed 2,000 blocks off refuses what it lacks, fires on a redstone edge and
 * its EMP warhead comes down on the mark about 25 seconds later; an ABM battery shoots down a missile coming down on
 * its ground. Superb Warfare and the radar are not in the dev run, so the engine slot is filled directly and the
 * battery is cued by hand.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class MissileGameTest {
    private static final BlockPos PAD = new BlockPos(2, 2, 2);

    private MissileGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aMissileLandsOnAMarkTwoThousandBlocksOff(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        h.setBlock(PAD, MissileRegistry.LAUNCH_PAD.get());
        ServerLevel level = h.getLevel();
        LaunchPad pad = (LaunchPad) level.getBlockEntity(h.absolutePos(PAD));
        BlockPos mark = h.absolutePos(PAD).offset(2000, 0, 0);
        h.assertTrue(pad.launch(level) == LaunchPad.Result.NO_AIRFRAME, "an empty pad has nothing to fire");
        pad.items.set(LaunchPad.AIRFRAME, new ItemStack(MissileRegistry.AIRFRAME.get()));
        pad.items.set(LaunchPad.ENGINE, new ItemStack(Items.FIREWORK_ROCKET));   // stands in for Superb Warfare's engine
        pad.items.set(LaunchPad.WARHEAD, new ItemStack(MissileRegistry.EMP_WARHEAD.get()));
        h.assertTrue(pad.launch(level) == LaunchPad.Result.NO_TARGET, "a pad needs a mark");
        pad.aim(mark, null);
        pad.items.set(LaunchPad.FUEL_SLOT, new ItemStack(Items.GUNPOWDER, 2));
        h.assertTrue(pad.launch(level) == LaunchPad.Result.OUT_OF_RANGE, "two fuel reach 500 blocks, not 2,000");
        pad.items.set(LaunchPad.FUEL_SLOT, new ItemStack(Items.GUNPOWDER, 9));
        h.assertTrue(pad.launch(level) == LaunchPad.Result.NO_POWER, "an unpowered pad does not fire");
        pad.energy.set(LaunchPad.LAUNCH_FE);
        h.setBlock(PAD.east(), Blocks.REDSTONE_BLOCK);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Flights.of(level).all().size() == 1, "a redstone edge fires it"))
                .thenExecute(() -> {
                    h.assertTrue(pad.items.get(LaunchPad.FUEL_SLOT).getCount() == 1, "the trip burns eight fuel");
                    h.assertTrue(pad.energy.getEnergyStored() == 0, "and the launch's power");
                })
                .thenWaitUntil(() -> h.assertTrue(Flights.of(level).all().isEmpty(), "the missile comes down"))
                .thenExecute(() -> {
                    BlockPos hit = Flights.of(level).lastImpact();
                    h.assertTrue(hit != null && hit.getX() == mark.getX() && hit.getZ() == mark.getZ(), "on its mark");
                    h.assertTrue(Emp.stopped(level, hit), "the EMP blacks the mark out");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void anAbmBatteryShootsDownAnIncomingMissile(GameTestHelper h) {
        h.setBlock(PAD, MissileRegistry.ABM_BATTERY.get());
        ServerLevel level = h.getLevel();
        AbmBattery battery = (AbmBattery) level.getBlockEntity(h.absolutePos(PAD));
        battery.cued = true;
        battery.energy.set(AbmBattery.SHOT_FE);
        battery.items.set(0, new ItemStack(MissileRegistry.INTERCEPTOR.get(), 2));
        Vec3 aim = Vec3.atBottomCenterOf(h.absolutePos(PAD).offset(10, 0, 0));
        Vec3 from = aim.add(-3000, 0, 0);
        Vec3 here = Vec3.atCenterOf(h.absolutePos(PAD));
        Vec3 by = here.add(-1000, 0, 0), beyond = here.add(1000, 0, 300);
        Flight overhead = Flight.launch(by, beyond, Warhead.HE, null, 0);
        Flight passing = new Flight(UUID.randomUUID(), by, beyond, Warhead.HE, null,
                level.getGameTime() - (long) (overhead.duration * 0.55), overhead.duration);
        Flights.of(level).add(passing);
        h.assertTrue(!Flights.of(level).near(here, AbmBattery.REACH, level.getGameTime()).isEmpty(), "one passes overhead");
        h.assertFalse(battery.watch(level), "a missile bound elsewhere is let pass");
        Flight probe = Flight.launch(from, aim, Warhead.HE, null, 0);
        long launched = level.getGameTime() - (long) (probe.duration * 0.9);
        Flight incoming = new Flight(UUID.randomUUID(), from, aim, Warhead.HE, null, launched, probe.duration);
        Flights.of(level).add(incoming);
        h.assertTrue(battery.watch(level), "one coming down on its ground is met");
        h.assertTrue(incoming.intercepted && battery.items.get(0).getCount() == 1, "with one interceptor");
        Flights.of(level).intercept(level, passing);
        h.succeed();
    }
}
