package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.compat.create.tank.TankTiers;
import com.cybersicilian.exile_core.compat.create.tank.TierTankEntity;
import com.cybersicilian.exile_core.multiblock.form.TierTankCapacityReadout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Joined hardware: a member's pipe endpoint and the controller's readout share one store. */
@PrefixGameTestTemplate(false)
public final class TierTankJoinedReadoutGameTest {
    private TierTankJoinedReadoutGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_readout")
    public static void reinforced(GameTestHelper h) { check(h, TankTiers.REINFORCED); }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_readout")
    public static void laminated(GameTestHelper h) { check(h, TankTiers.LAMINATED); }

    private static void check(GameTestHelper h, TankTiers grade) {
        var bottom = new BlockPos(1, 1, 1);
        var top = bottom.above();
        h.setBlock(bottom, grade.block());
        h.setBlock(top, grade.block());
        h.runAfterDelay(12, () -> {
            TierTankEntity a = h.getBlockEntity(bottom);
            TierTankEntity b = h.getBlockEntity(top);
            h.assertTrue(a != null && b != null && a.isController() != b.isController(), "tank did not join");
            var controller = a.isController() ? a : b;
            var member = a.isController() ? b : a;
            h.assertTrue(member.getControllerBE() == controller && controller.getHeight() == 2
                    && controller.getWidth() == 1, "wrong joined controller");
            var level = h.getLevel();
            var endpoint = level.getCapability(Capabilities.FluidHandler.BLOCK, member.getBlockPos(), Direction.UP);
            int capacity = controller.getTankInventory().getCapacity();
            h.assertTrue(capacity == 2L * grade.perBlock() && capacity > 17 && endpoint != null,
                    "wrong joined capacity or missing member endpoint");
            int amount = capacity - 17;
            h.assertTrue(endpoint.fill(new FluidStack(Fluids.WATER, amount), FluidAction.EXECUTE) == amount,
                    "member endpoint did not fill controller");
            h.assertTrue(("Fluid " + amount + "/" + capacity + " mB • Missing 17 mB")
                    .equals(TierTankCapacityReadout.read(level, controller.getBlockPos(), controller)),
                    "controller readout disagrees with endpoint");
            h.assertTrue("Tank capacity unavailable • inspect controller"
                    .equals(TierTankCapacityReadout.read(level, member.getBlockPos(), member)),
                    "member reported a local inventory");
            h.assertTrue(endpoint.drain(amount, FluidAction.EXECUTE).getAmount() == amount
                    && ("Fluid 0/" + capacity + " mB • Missing " + capacity + " mB")
                    .equals(TierTankCapacityReadout.read(level, controller.getBlockPos(), controller)),
                    "drain was not reflected in controller readout");
            h.succeed();
        });
    }
}
