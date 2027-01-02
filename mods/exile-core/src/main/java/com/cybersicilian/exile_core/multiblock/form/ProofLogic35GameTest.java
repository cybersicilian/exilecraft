package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.lumber.LumberMill;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireMode;
import com.cybersicilian.exile_core.wiring.WireSignals;
import com.cybersicilian.exile_core.wiring.Wiring;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real lumber ticks, signal fitting, stock and charge; no queue or auxiliary saws. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ProofLogic35GameTest {
    private ProofLogic35GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "proof_logic35", timeoutTicks = 1000)
    public static void lumberSignalAndHoldControlLoadedWork(GameTestHelper h) {
        var f = FormGameTest.build(h, LumberMill.ID, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(c.offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "mill formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "ProofLogic35"));
        actor.getAbilities().mayBuild = true;
        var mill = (LumberMill) FormBehaviours.of(LumberMill.ID).orElseThrow();
        var power = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                h.absolutePos(c.offset(0, 0, -1)), Direction.NORTH);
        h.assertTrue(power != null && power.receiveEnergy(800, false) == 800, "charge feed");
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG));
        h.assertTrue(mill.act(m, actor, MachinePanels.PUT, MachinePanels.IN, 0), "load first log");
        h.assertFalse(OrderBook.enabled(m), "unexpected queue service");
        h.assertTrue(RackDispatch.heads(RackGrid.view(h.getLevel(), m.controllerPos())) == 0, "unexpected auxiliary saws");
        // No signal fitting and default Always: the actual controller must cut.
        h.runAfterDelay(120, () -> {
            check(h, m, 0, 6, power.getEnergyStored(), 400, "default cut");
            actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG));
            h.assertTrue(mill.act(m, actor, MachinePanels.PUT, MachinePanels.IN, 0), "load held log");
            MachineSettings.set(m, MachineSettings.REDSTONE, 1);
            h.runAfterDelay(120, () -> {
                h.assertFalse(MachineSettings.running(m), "missing interface should inhibit");
                check(h, m, 1, 6, power.getEnergyStored(), 400, "missing interface");
                var at = c.offset(-2, 0, 1);
                var face = Direction.SOUTH;
                h.assertTrue(FrameSocket.mount(m, h.absolutePos(at), face,
                        FacadeItem.stack(FrameSocket.Role.SIGNAL, PanelGrade.BRONZE)), "signal fit");
                var wirePos = at.relative(face);
                var source = wirePos.relative(face);
                h.setBlock(wirePos, Wiring.SIGNAL_BUNDLE.get());
                var wire = (WireBundleBlockEntity) h.getBlockEntity(wirePos);
                wire.add(WireColour.RED);
                wire.setMode(WireColour.RED, face.getOpposite(), WireMode.INSERT);
                WireSignals.update(h.getLevel(), wire.getBlockPos());
                h.runAfterDelay(120, () -> {
                    h.assertTrue(FrameTelemetry.strength(m).orElse(-1) == 0 && !MachineSettings.running(m), "low signal");
                    check(h, m, 1, 6, power.getEnergyStored(), 400, "low signal");
                    h.setBlock(source, Blocks.REDSTONE_BLOCK);
                    WireSignals.update(h.getLevel(), wire.getBlockPos());
                    MachineSettings.set(m, MachineSettings.RUN, 1);
                    h.runAfterDelay(120, () -> {
                        h.assertTrue(FrameTelemetry.strength(m).orElse(-1) > 0 && !MachineSettings.running(m), "hold on high");
                        h.assertTrue(mill.state(m).kind() == MachinePanel.Kind.IDLE, "held controller state");
                        check(h, m, 1, 6, power.getEnergyStored(), 400, "hold");
                        MachineSettings.set(m, MachineSettings.RUN, 0);
                        h.runAfterDelay(120, () -> {
                            h.assertTrue(MachineSettings.running(m), "release on high");
                            check(h, m, 0, 12, power.getEnergyStored(), 0, "high cut");
                            h.assertFalse(OrderBook.enabled(m), "queue took over");
                            h.assertTrue(RackDispatch.heads(RackGrid.view(h.getLevel(), m.controllerPos())) == 0, "auxiliary saw took over");
                            MachineSettings.set(m, MachineSettings.RUN, 0);
                            MachineSettings.set(m, MachineSettings.REDSTONE, 0);
                            h.setBlock(source, Blocks.AIR);
                            h.setBlock(wirePos, Blocks.AIR);
                            h.assertTrue(FrameSocket.mount(m, h.absolutePos(at), face, ItemStack.EMPTY), "remove signal fit");
                            FormGameTest.clear(h, f);
                            h.succeed();
                        });
                    });
                });
            });
        });
    }

    private static void check(GameTestHelper h, FormedMasterBlockEntity m, int logs, int planks,
                              int energy, int expectedEnergy, String phase) {
        var stock = FormedStock.read(m.data(), "mill", 12, h.getLevel().registryAccess());
        h.assertTrue(stock.total() == logs && stock.onTable(new ItemStack(Items.OAK_PLANKS)) == planks
                && energy == expectedEnergy, phase + " changed stock or charge");
    }
}
