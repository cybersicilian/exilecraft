package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownVehicles;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1859 in a dev world: a townsperson running a {@code cart} work goal fetches a parked yard hand cart and hitches it
 * (through {@code DrawnPullMixin}'s hand-cart rule), and cleanly unhitches when stopped.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CartRunGameTest {
    private CartRunGameTest() {}

    @GameTest(template = "field", timeoutTicks = 100)
    public static void townspersonHitchesYardHandCartOnErrand(GameTestHelper h) {
        if (!Vehicles.available()) {
            h.succeed();
            return;
        }
        for (int x = 0; x < 14; x++) for (int z = 0; z < 14; z++) h.setBlock(x, 0, z, Blocks.STONE);
        BlockPos center = h.absolutePos(new BlockPos(10, 1, 7));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), center, "Cartford");

        BlockPos yard = h.absolutePos(new BlockPos(2, 1, 7));
        Optional<Entity> cart = Vehicles.park(h.getLevel(), VehicleKind.HAND_CART, WoodType.OAK, Vec3.atBottomCenterOf(yard), 0F);
        h.assertTrue(cart.isPresent(), "hand cart should park on clear stone");
        TownVehicles.markYard(cart.get(), town.settlement.id, yard);

        TownspersonEntity worker = h.spawn(RoleGameTest.townsperson(), new BlockPos(3, 1, 7));
        WorkGoal goal = new WorkGoal("hand_cart_errand", WorkGoal.CART, CartRun.HAND_CART, Set.of(), 25, 0,
                0, 0, WorkGoal.STUCK_TICKS, WorkGoal.RANGE, WorkGoal.Hours.DAYTIME, Map.of(), 0, 0, false, Optional.empty(), 40);
        CartRun run = new CartRun(worker);
        run.use(goal);
        h.assertTrue(run.find(), "cart run should find the parked yard hand cart and town centre");
        h.assertTrue(run.tick(), "first tick beside the cart hitches and starts delivery");
        h.assertTrue(Vehicles.drawing(worker).equals(cart), "townsperson should now be drawing the yard hand cart");
        run.stop();
        h.assertTrue(Vehicles.drawing(worker).isEmpty(), "stopping the cart run unhitches cleanly");
        h.succeed();
    }
}
