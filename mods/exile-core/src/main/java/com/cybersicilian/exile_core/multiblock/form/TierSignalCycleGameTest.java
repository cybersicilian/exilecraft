package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.create.tank.TankTiers;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireMode;
import com.cybersicilian.exile_core.wiring.WireSignals;
import com.cybersicilian.exile_core.wiring.Wiring;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A formed machine receives a real wire while a Create tier tank retains its fluid. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TierSignalCycleGameTest {
    private TierSignalCycleGameTest() {}

    @GameTest(template = "empty", batch = "exile_machine_frame", timeoutTicks = 100)
    public static void reinforcedSignalCycle(GameTestHelper h) {
        cycle(h, TankTiers.REINFORCED);
    }

    @GameTest(template = "empty", batch = "exile_machine_frame", timeoutTicks = 100)
    public static void laminatedSignalCycle(GameTestHelper h) {
        cycle(h, TankTiers.LAMINATED);
    }

    private static void cycle(GameTestHelper h, TankTiers grade) {
        var f = FormGameTest.build(h, ResourceLocation.parse("exile_core:lumber_factory"), FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(c.offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "failed to form");
        var master = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var at = c.offset(-2, 0, 1);
        var face = Direction.SOUTH;
        h.assertTrue(FrameSocket.mount(master, h.absolutePos(at), face,
                FacadeItem.stack(FrameSocket.Role.SIGNAL, PanelGrade.BRONZE)), "missing signal face");
        MachineSettings.set(master, MachineSettings.REDSTONE, 1);
        var wirePos = at.relative(face);
        var source = wirePos.relative(face);
        h.setBlock(wirePos, Wiring.SIGNAL_BUNDLE.get());
        var wire = (WireBundleBlockEntity) h.getBlockEntity(wirePos);
        wire.add(WireColour.RED);
        wire.setMode(WireColour.RED, face.getOpposite(), WireMode.INSERT);

        // The tank is a separate Create owner, not a signal subscriber or invented route.
        var tankPos = c.offset(0, 8, 0);
        h.setBlock(tankPos, grade.block());
        var tank = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(tankPos), Direction.UP);
        h.assertTrue(tank != null, "missing tier tank fluid capability");
        int amount = Math.min(1000, grade.perBlock());
        h.assertTrue(amount > 0 && tank.fill(new FluidStack(Fluids.WATER, amount), FluidAction.EXECUTE) == amount,
                "tier tank did not accept water");
        h.setBlock(source, Blocks.REDSTONE_BLOCK);
        WireSignals.update(h.getLevel(), wire.getBlockPos());
        h.runAfterDelay(6, () -> {
            h.assertTrue(FrameTelemetry.strength(master).orElse(-1) > 0 && MachineSettings.running(master),
                    "powered wire did not reach the machine");
            h.assertTrue(tank.getFluidInTank(0).getAmount() == amount, "high signal changed tank stock");
            h.setBlock(source, Blocks.AIR);
            WireSignals.update(h.getLevel(), wire.getBlockPos());
            h.runAfterDelay(6, () -> {
                h.assertTrue(FrameTelemetry.strength(master).orElse(-1) == 0 && !MachineSettings.running(master),
                        "machine did not stop on low signal");
                h.assertTrue(tank.getFluidInTank(0).getAmount() == amount, "low signal changed tank stock");
                h.setBlock(source, Blocks.REDSTONE_BLOCK);
                WireSignals.update(h.getLevel(), wire.getBlockPos());
                h.runAfterDelay(6, () -> {
                    h.assertTrue(FrameTelemetry.strength(master).orElse(-1) > 0 && MachineSettings.running(master),
                            "machine did not recover on high signal");
                    wire.setMode(WireColour.RED, face.getOpposite(), WireMode.OFF);
                    h.runAfterDelay(6, () -> {
                        h.assertTrue(wire.strength(WireColour.RED) > 0,
                                "source did not remain high while the machine face was muted");
                        h.assertTrue(FrameTelemetry.strength(master).orElse(-1) == 0 && !MachineSettings.running(master),
                                "muted wire still reached the machine");
                        h.assertTrue(tank.getFluidInTank(0).getAmount() == amount, "muting changed tank stock");
                        wire.setMode(WireColour.RED, face.getOpposite(), WireMode.INSERT);
                        h.runAfterDelay(6, () -> {
                            h.assertTrue(FrameTelemetry.strength(master).orElse(-1) > 0 && MachineSettings.running(master),
                                    "machine did not recover when the wire was unmuted");
                            h.assertTrue(tank.drain(amount, FluidAction.EXECUTE).getAmount() == amount,
                                    "tank did not retain its water through the cycle");
                            FormGameTest.clear(h, f);
                            h.succeed();
                        });
                    });
                });
            });
        });
    }
}
