package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.power.LaserOptics;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Private full-pack checks for a stock Enderic Laser and an unmodified Deep Bore.
 * Actual server ticks own aiming, firing, FE withdrawal and cutting. No simulated
 * sinks or direct work calls. Missing prerequisites fail this selection.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BoreLaserGameTest {
    private BoreLaserGameTest() {}

    @GameTest(template = "room7", templateNamespace = ExileCore.MODID, batch = "bore_beam", timeoutTicks = 110)
    public static void aStockArmFundsOneRealCut(GameTestHelper h) {
        runCut(h, null);
    }

    @GameTest(template = "room7", templateNamespace = ExileCore.MODID, batch = "bore_fitted", timeoutTicks = 110)
    public static void aRefittedLensPowersTheBoreWithoutExposingFE(GameTestHelper h) {
        runCut(h, new BoreLensFixture(h));
    }

    private static void runCut(GameTestHelper h, BoreLensFixture kit) {
        Rig r = assemble(h, kit == null ? "cut" : "fitted", kit);
        r.expect(0, 0, 0);
        r.supply(159);
        r.schedule(90, tick -> {
            if (tick == 3) {
                r.expect(159, 0, 0);
                r.supply(1);
            } else if (tick == 6) {
                r.expect(0, 128, 0);
                // Close the path while the old target is still cached. An indestructible
                // obstacle also prevents native mining from consuming FE.
                r.window(Blocks.BEDROCK);
                r.supply(160);
            } else if (tick == 9) {
                r.expect(160, 128, 0);
                if (kit != null) kit.remove(r.bore);
                r.window(LaserOptics.SAPPHIRE_GLASS.get());
                r.aim();
            } else if (tick >= 12 && tick <= (kit == null ? 40 : 47) && (tick - 12) % 7 == 0) {
                if (kit != null && tick == 12) {
                    // Three real ticks aimed at the bare frame. No mining, debit or diverted charge.
                    r.expect(160, 128, 0);
                    kit.refit(r.bore);
                    r.aim();
                    return;
                }
                // The first deadline precedes the last six shots.
                int paid = 2 + 6 * ((tick - (kit == null ? 12 : 19)) / 7);
                r.expect(0, paid * 128L, 0);
                r.supply(960);
            } else if (tick == (kit == null ? 50 : 57)) r.expect(0, 4096, 0);
            else if (tick == 90) {
                r.expect(0, 0, 1);
                r.finish(5120);
            }
        });
    }

    @GameTest(template = "room7", templateNamespace = ExileCore.MODID, batch = "bore_beam", timeoutTicks = 75)
    public static void aFullBoreHoldsTheNextPulseUntilItCuts(GameTestHelper h) {
        Rig r = assemble(h, "partial", null);
        r.expect(0, 0, 0);
        // A declared starting balance for this separate boundary case. Only the
        // emitter can top it off. Never count the seed as incoming beam energy.
        long initial = DeepBore.CHARGE_FE - 39;
        h.assertTrue(BeamCharge.fill(r.bore, initial, DeepBore.CHARGE_FE) == initial, "initial reservoir");
        r.expect(0, initial, 0);
        r.supply(320);
        r.schedule(50, tick -> {
            if (tick == 4 || tick == 30) r.expect(160, 8192, 0);
            if (tick == 50) {
                r.expect(0, 8192 - 4096 + 128, 1);
                r.finish(320);
            }
        });
    }

    private static Rig assemble(GameTestHelper h, String key, BoreLensFixture kit) {
        var level = h.getLevel();
        BlockPos armPos = h.absolutePos(kit == null ? new BlockPos(3, 7, 3) : new BlockPos(3, 4, 0));
        var armState = oritech("laser_arm_block").defaultBlockState()
                .setValue(BlockStateProperties.FACING, kit == null ? Direction.NORTH : Direction.WEST);
        level.setBlockAndUpdate(armPos, armState);
        BlockEntity arm = level.getBlockEntity(armPos);
        if (arm == null) throw new AssertionError("no Enderic Laser");
        BlockPos head = (BlockPos) call(arm, "getLaserHeadPosition");
        h.assertTrue(head.equals(call(arm, "getNextMissingCore")) && head.getY() == armPos.getY()
                && head.distManhattan(armPos) == 1, "unexpected head or core position");
        level.setBlockAndUpdate(head, oritech("machine_core_1").defaultBlockState());
        h.assertTrue(Boolean.TRUE.equals(call(arm, "initMultiblock", BlockState.class, arm.getBlockState())),
                "the real arm did not assemble");
        h.assertTrue(Integer.valueOf(128).equals(call(arm, "energyRequiredToFire")), "expected stock 128 FE beam");
        BlockPos port = kit == null ? head.below(4) : kit.port(head);
        var pattern = MultiblockTable.INSTANCE.get(DeepBore.ID).orElseThrow().pattern();
        var box = pattern.bounds(0);
        h.assertTrue(box.minY() == -3 && box.maxY() == 0 && box.minX() == -1 && box.maxX() == 1
                && box.minZ() == -1 && box.maxZ() == 1, "bore no longer fits the fixture");
        h.assertTrue(TestMultiblocks.canBuild(pattern), "bore inputs missing");
        TestMultiblocks.build(level, pattern, port);
        if (kit != null) kit.prepare(port);
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(it -> new ItemStack(it.value())).orElseThrow();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(FormService.strike(level, port.east(), player, hammer) == FormService.Outcome.FORMED,
                "the bore did not form");
        if (!(level.getBlockEntity(port) instanceof FormedMasterBlockEntity bore)
                || !DeepBore.ID.equals(bore.definition())) throw new AssertionError("wrong bore port");
        var wire = level.getCapability(Capabilities.EnergyStorage.BLOCK, armPos, Direction.UP);
        if (wire == null || !wire.canReceive()) throw new AssertionError("no FE input at the laser");
        if (kit != null) kit.formed(bore);
        Rig rig = new Rig(h, key, arm, wire, bore, kit == null ? head.below(2) : head.south(2),
                kit == null ? port : kit.seat());
        rig.window(LaserOptics.SAPPHIRE_GLASS.get());
        rig.aim();
        return rig;
    }

    private static Block oritech(String path) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("oritech", path))
                .orElseThrow(() -> new AssertionError("missing Oritech block " + path));
    }

    private static Object call(BlockEntity arm, String name, Class<?> type, Object value) {
        try {
            return type == null ? arm.getClass().getMethod(name).invoke(arm)
                    : arm.getClass().getMethod(name, type).invoke(arm, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("public laser API " + name, e);
        }
    }

    private static Object call(BlockEntity arm, String name) { return call(arm, name, null, null); }

    private static final class Rig {
        private final GameTestHelper h;
        private final BlockPos target;
        private final String key;
        private final BlockEntity arm;
        private final IEnergyStorage wire;
        private final FormedMasterBlockEntity bore;
        private final BlockPos window;
        private int supplied;

        private Rig(GameTestHelper h, String key, BlockEntity arm, IEnergyStorage wire,
                    FormedMasterBlockEntity bore, BlockPos window, BlockPos target) {
            this.target = target;
            this.h = h;
            this.key = key;
            this.arm = arm;
            this.wire = wire;
            this.bore = bore;
            this.window = window;
        }

        private void window(Block block) {
            h.getLevel().setBlockAndUpdate(window, block.defaultBlockState());
            h.assertTrue(h.getLevel().getBlockState(window).is(block), "beam window");
        }

        private void aim() {
            BlockPos pos = target;
            h.assertTrue(Boolean.TRUE.equals(call(arm, "setTargetFromDesignator", BlockPos.class, pos))
                    && pos.equals(call(arm, "getCurrentTarget")), "the ray did not reach the port");
        }

        private void supply(int fe) {
            h.assertTrue(wire.receiveEnergy(fe, true) == fe && wire.receiveEnergy(fe, false) == fe, "laser FE insertion");
            supplied += fe;
            trace("input");
        }

        private int spoil() {
            var items = DeepBore.items(bore, h.getLevel());
            if (items == null) throw new AssertionError("bore has no accessible output");
            int count = 0;
            for (int i = 0; i < items.getSlots(); i++) count += items.getStackInSlot(i).getCount();
            return count;
        }

        private void expect(int fe, long beam, int out) {
            trace("sample");
            h.assertTrue(h.getLevel().getBlockEntity(arm.getBlockPos()) == arm
                    && h.getLevel().getBlockEntity(bore.getBlockPos()) == bore, "lost fixture");
            h.assertTrue(wire.getEnergyStored() == fe, "arm balance " + fe);
            h.assertTrue(BeamCharge.get(bore) == beam, "bore balance " + beam);
            h.assertTrue(spoil() == out && BeamCharge.source() == null, "spoil count or leaked source");
        }

        private void schedule(int last, IntConsumer act) {
            for (int tick = 1; tick <= last; tick++) {
                int when = tick;
                h.runAtTickTime(when, () -> {
                    trace("tick");
                    act.accept(when);
                });
            }
        }

        private void trace(String event) {
            MachinePanelSource source = DeepBore.INSTANCE;
            long charge = BeamCharge.get(bore);
            var state = source.state(bore);
            var why = state.why().getContents() instanceof TranslatableContents text ? text.getKey() : "";
            String reading = source.gauges(bore).getFirst().figure();
            boolean low = charge < DeepBore.CUT_FE;
            String expected = "exile_core.deep_bore.panel.why." + (low ? "no_beam" : "no_lens");
            ExileCore.LOGGER.info("BORE-BEAM,{},{},{},{},{},{},{},{},{},{},{},{},{}", key, event, h.getTick(),
                    h.getLevel().getGameTime(), supplied, wire.getEnergyStored(), charge, spoil(),
                    h.getLevel().getBlockState(window).is(Blocks.BEDROCK), bore.data().getLong(DeepBore.NEXT),
                    state.kind(), why, reading);
            h.assertTrue(expected.equals(why), "bore reason " + why);
            h.assertTrue(state.kind() == (low ? MachinePanel.Kind.STARVED : MachinePanel.Kind.WORKING),
                    "bore state " + state.kind());
            h.assertTrue(!low || bore.getBlockPos().equals(state.at()), "missing optical target");
            h.assertTrue(Long.toString(charge).equals(reading), "incorrect charge gauge");
        }

        private void finish(int total) {
            h.assertTrue(supplied == total, "incorrect external supply");
            trace("end");
            h.succeed();
        }
    }
}
