package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.power.Breaker;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The breaker (#1117): a line battery above, a load below that only takes (a machine), both {@link TestBatteries}.
 * A load wanting more than the line gives trips it after {@link Breaker#TRIP_STRAIN} ticks and throwing the handle
 * resets it; a line that keeps up never trips it, nor does a dead one.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BreakerGameTest {
    private static final BlockPos LINE = new BlockPos(1, 3, 1), BREAKER = new BlockPos(1, 2, 1), LOAD = new BlockPos(1, 1, 1);

    private BreakerGameTest() {}

    /** Line gives {@code supply} FE a tick (holding plenty), load takes up to {@code demand} a tick and never gives back. */
    private static BreakerBlockEntity rig(GameTestHelper h, int supply, int stored, int demand, EnergyStorage[] load) {
        h.setBlock(LINE, Blocks.LODESTONE);
        h.setBlock(LOAD, Blocks.LODESTONE);
        TestBatteries.put(h.absolutePos(LINE), new EnergyStorage(10_000_000, 0, supply, stored));
        load[0] = TestBatteries.put(h.absolutePos(LOAD), new EnergyStorage(10_000_000, demand, 0, 0));
        h.setBlock(BREAKER, Wiring.BREAKER.get());
        return (BreakerBlockEntity) h.getBlockEntity(BREAKER);
    }

    private static void run(GameTestHelper h, BreakerBlockEntity be, int ticks) {
        for (int i = 0; i < ticks; i++) be.tick(h.getLevel());
    }

    @GameTest(template = "empty")
    public static void anOverloadTripsItAndThrowingTheHandleResetsIt(GameTestHelper h) {
        EnergyStorage[] load = new EnergyStorage[1];
        BreakerBlockEntity be = rig(h, 50, 5_000_000, 200, load);
        run(h, be, Breaker.TRIP_STRAIN - 1);
        h.assertFalse(be.tripped(), "tripped before ten seconds of overload");
        h.assertTrue(load[0].getEnergyStored() > 0, "the load got nothing while the breaker was closed");
        run(h, be, 1);
        h.assertTrue(be.tripped(), "a load drawing 200 FE/t on a 50 FE/t line did not trip the breaker");
        h.assertBlockProperty(BREAKER, BreakerBlock.TRIPPED, true);

        int had = load[0].getEnergyStored();
        run(h, be, 40);
        h.assertValueEqual(had, load[0].getEnergyStored(), "FE reaching the load through a tripped breaker");
        IEnergyStorage top = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(BREAKER), BreakerBlock.LINE);
        h.assertValueEqual(0, top == null ? -1 : top.receiveEnergy(100, false), "FE pushed into a tripped breaker");

        h.assertTrue(be.faulted(), "resetting an overload earns Engineering credit");
        be.throwHandle(h.getLevel());
        h.assertFalse(be.faulted(), "reset clears the fault");
        h.assertFalse(be.tripped(), "throwing the handle did not reset it");
        h.assertValueEqual(0, be.strain(), "strain left after the reset");
        run(h, be, 5);
        h.assertTrue(load[0].getEnergyStored() > had, "no FE reached the load after the reset");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void exactSupplyAndManualDisconnectAreNotFaults(GameTestHelper h) {
        EnergyStorage[] load = new EnergyStorage[1];
        BreakerBlockEntity be = rig(h, 200, 5_000_000, 200, load);
        run(h, be, 2 * Breaker.TRIP_STRAIN);
        h.assertFalse(be.tripped(), "200 FE/t supplied and requested");
        h.assertValueEqual(0, be.strain(), "full service never strains the breaker");
        be.throwHandle(h.getLevel());
        run(h, be, 2 * BreakerBlockEntity.CLEARED);
        h.assertTrue(be.tripped() && !be.faulted(), "manual open stays open without reset credit");
        be.throwHandle(h.getLevel());
        h.assertFalse(be.tripped() || be.faulted(), "manual close restores service");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pullingDoesNotMultiplyTheRating(GameTestHelper h) {
        BreakerBlockEntity be = rig(h, 0, 0, 0, new EnergyStorage[1]);
        var top = be.energyFace(BreakerBlock.LINE);
        var bottom = be.energyFace(BreakerBlock.LOAD);
        int limit = Breaker.RATED_FE;
        h.assertValueEqual(limit, top.receiveEnergy(limit, false), "fill");
        h.assertValueEqual(limit, bottom.extractEnergy(limit, false), "draw");
        h.assertValueEqual(0, top.receiveEnergy(limit, true), "no fresh budget in simulation");
        h.assertValueEqual(0, top.receiveEnergy(limit, false), "no fresh budget in reality");
        run(h, be, 1);
        h.assertValueEqual(limit, top.receiveEnergy(limit, false), "next tick");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aLineThatKeepsUpOrIsDeadNeverTripsIt(GameTestHelper h) {
        EnergyStorage[] load = new EnergyStorage[1];
        BreakerBlockEntity be = rig(h, 300, 5_000_000, 200, load);
        run(h, be, 3 * Breaker.TRIP_STRAIN);
        h.assertFalse(be.tripped(), "a 300 FE/t line feeding a 200 FE/t load tripped");
        h.assertValueEqual(3 * Breaker.TRIP_STRAIN * 200, load[0].getEnergyStored(), "FE the load took");

        BreakerBlockEntity dead = rig(h, 50, 0, 200, load);
        run(h, dead, 3 * Breaker.TRIP_STRAIN);
        h.assertFalse(dead.tripped(), "a dead line tripped the breaker");
        h.succeed();
    }
}
