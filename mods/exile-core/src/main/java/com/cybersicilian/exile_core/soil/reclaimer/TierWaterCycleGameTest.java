package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.continence.ExileContinence;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.compat.create.tank.TankTiers;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Form the existing farm-water plant around a player-placed Create tier tank. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TierWaterCycleGameTest {
    private TierWaterCycleGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "tier_water_cycle", timeoutTicks = 100)
    public static void reinforcedWaterCycle(GameTestHelper h) { cycle(h, TankTiers.REINFORCED); }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "tier_water_cycle", timeoutTicks = 100)
    public static void laminatedWaterCycle(GameTestHelper h) { cycle(h, TankTiers.LAMINATED); }

    private static void cycle(GameTestHelper h, TankTiers grade) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(Reclaimer.ID).orElseThrow().pattern();
        var bounds = pattern.bounds(0);
        var controller = h.absolutePos(new BlockPos(1 - bounds.minX(), 1 - bounds.minY(), 1 - bounds.minZ()));
        var tankAt = controller.offset(-3, 0, 0); // W and V in the authoritative unrotated pattern
        try {
            TestMultiblocks.build(level, pattern, controller);
            level.removeBlock(tankAt, false);
            var player = h.makeMockPlayer(GameType.CREATIVE);
            var stack = new ItemStack(grade.block());
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var support = tankAt.below();
            var hit = new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5, 0), Direction.UP, support, false);
            var placement = new BlockPlaceContext(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            h.assertTrue(((BlockItem) stack.getItem()).place(placement).consumesAction()
                    && level.getBlockState(tankAt).is(grade.block()), "creative tier placement failed");
            var nativeTank = level.getCapability(Capabilities.FluidHandler.BLOCK, tankAt, Direction.UP);
            h.assertTrue(nativeTank != null, "tier tank has no native fluid capability");
            h.assertTrue(nativeTank.fill(new FluidStack(Fluids.LAVA, 1000), FluidAction.EXECUTE) == 1000,
                    "could not arrange incompatible fluid");
            var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                    .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
            h.assertTrue(FormService.strike(level, controller.offset(1, 0, 0), player, hammer)
                    == FormService.Outcome.FORMED, "native reclaimer rejected tier tank");
            var master = (FormedMasterBlockEntity) level.getBlockEntity(controller);
            h.assertTrue(master != null && Reclaimer.cell(master, Reclaimer.WATER).orElseThrow().equals(tankAt),
                    "formed water cell changed");
            var tank = Reclaimer.water(master, level);
            var inlet = Reclaimer.items(master, level, Reclaimer.INLET);
            h.assertTrue(tank != null && inlet != null && tank.getFluidInTank(0).getFluid() == Fluids.LAVA,
                    "formed host did not retain native tank contents");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(ExileContinence.NIGHT_SOIL.get(), 4), false).isEmpty()
                    && ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(Items.BONE_MEAL, 2), false).isEmpty(), "feed rejected");
            var blocked = Reclaimer.cycle(master, level, 1);
            h.assertTrue(blocked.sewage() == 0 && tank.getFluidInTank(0).getAmount() == 1000,
                    "incompatible tank consumed sewage");
            h.assertTrue(tank.drain(1000, FluidAction.EXECUTE).getAmount() == 1000, "could not clear blockage");
            var dark = Reclaimer.cycle(master, level, 1);
            var spec = ReclaimerSpec.of(Reclaimer.ID);
            h.assertTrue(dark.sewage() == 4 && dark.pressed() == 0 && dark.step() == Reclaimer.Step.NO_BEAM
                    && tank.getFluidInTank(0).getAmount() == 4 * spec.waterPerSewage(), "water retry or unpowered press failed");
            var access = level.registryAccess();
            var savedMaster = master.saveWithId(access);
            var savedTank = level.getBlockEntity(tankAt).saveWithoutMetadata(access);
            h.assertTrue(savedTank.contains("TankContent"), "native tank NBT missing");
            master.loadWithComponents(savedMaster, access);
            level.getBlockEntity(tankAt).loadWithComponents(savedTank, access);
            tank = Reclaimer.water(master, level);
            h.assertTrue(tank != null && tank.getFluidInTank(0).getAmount() == 4 * spec.waterPerSewage(), "reload lost water");
            BeamCharge.fill(master, Reclaimer.CHARGE_FE, Reclaimer.CHARGE_FE);
            var powered = Reclaimer.cycle(master, level, 1);
            h.assertTrue(powered.sewage() == 0 && powered.pressed() == 1
                    && BeamCharge.get(master) == Reclaimer.CHARGE_FE - Reclaimer.PRESS_FE
                    && count(Reclaimer.items(master, level, Reclaimer.OUTLET), spec.fertiliser().item()) == 1,
                    "powered retry did not pay once");
            var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, tankAt, Direction.UP);
            h.assertTrue(pipe != null && pipe.drain(4 * spec.waterPerSewage(), FluidAction.EXECUTE).getAmount()
                    == 4 * spec.waterPerSewage() && tank.getFluidInTank(0).isEmpty(), "native pipe did not move water");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(controller.offset(bounds.minX() - 1, bounds.minY(), bounds.minZ() - 1),
                    controller.offset(bounds.maxX() + 1, bounds.maxY() + 1, bounds.maxZ() + 1))) level.removeBlock(p, false);
        }
    }

    private static int count(net.neoforged.neoforge.items.IItemHandler inventory, net.minecraft.world.item.Item item) {
        if (inventory == null) return 0;
        int total = 0;
        for (int i = 0; i < inventory.getSlots(); i++)
            if (inventory.getStackInSlot(i).is(item)) total += inventory.getStackInSlot(i).getCount();
        return total;
    }
}
