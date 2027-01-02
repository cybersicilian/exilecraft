package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.compat.create.tank.TankTiers;
import com.cybersicilian.exile_core.compat.create.tank.TierTankEntity;
import com.cybersicilian.exile_core.multiblock.form.TierTankCapacityReadout;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Serialization and share inspection, without a service or discharge operation. */
@PrefixGameTestTemplate(false)
public final class TierTankCapacityReloadGameTest {
    private TierTankCapacityReloadGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_capacity")
    public static void reinforced(GameTestHelper h) { check(h, TankTiers.REINFORCED); }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_capacity")
    public static void laminated(GameTestHelper h) { check(h, TankTiers.LAMINATED); }

    private static void check(GameTestHelper h, TankTiers grade) {
        var at = new BlockPos(1, 1, 1);
        h.setBlock(at, grade.block());
        TierTankEntity tank = h.getBlockEntity(at);
        var level = h.getLevel();
        var access = level.registryAccess();
        int capacity = grade.perBlock();
        h.assertTrue(capacity > FluidTankBlockEntity.getCapacityMultiplier(), "tier is not above base");
        h.assertTrue(("Fluid 0/" + capacity + " mB • Missing " + capacity + " mB")
                .equals(TierTankCapacityReadout.read(level, tank.getBlockPos(), tank)), "incorrect empty reading");
        h.assertTrue(tank.getTankInventory().fill(new FluidStack(Fluids.WATER, capacity - 17),
                FluidAction.EXECUTE) == capacity - 17, "could not prepare partial tank");
        h.assertTrue(("Fluid " + (capacity - 17) + "/" + capacity + " mB • Missing 17 mB")
                .equals(TierTankCapacityReadout.read(level, tank.getBlockPos(), tank)), "incorrect missing capacity");
        int share = capacity + 1;
        var contents = new FluidTank(share);
        contents.setFluid(new FluidStack(Fluids.WATER, share));
        var saved = tank.saveWithoutMetadata(access);
        saved.put("TankContent", contents.writeToNBT(access, new CompoundTag()));
        tank.loadWithComponents(saved, access);
        var inventory = tank.getTankInventory();
        var offer = new FluidStack(Fluids.WATER, 1);
        h.assertTrue(inventory.fill(offer, FluidAction.SIMULATE) == 0
                && inventory.fill(offer, FluidAction.EXECUTE) == 0, "overfull fill was accepted");
        h.assertTrue(TankShares.share(tank).getAmount() == share, "above-base share was trimmed");
        var before = TierTankCapacityReadout.read(level, tank.getBlockPos(), tank);
        h.assertTrue(("Fluid " + share + "/" + capacity + " mB • Missing 0 mB • Excess 1 mB").equals(before),
                "incorrect overfull reading");
        var roundtrip = tank.saveWithoutMetadata(access);
        tank.loadWithComponents(roundtrip, access);
        h.assertTrue(before.equals(TierTankCapacityReadout.read(level, tank.getBlockPos(), tank))
                && tank.getTankInventory().getFluidAmount() == share
                && TankShares.share(tank).getAmount() == share, "reload changed reading or share");
        h.succeed();
    }
}
