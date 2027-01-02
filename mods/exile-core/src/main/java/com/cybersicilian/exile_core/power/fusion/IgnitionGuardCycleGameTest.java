package com.cybersicilian.exile_core.power.fusion;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real formed receiver and stock laser; the fuel is a deliberately local test double. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IgnitionGuardCycleGameTest {
    private IgnitionGuardCycleGameTest() {}

    @GameTest(template="room7", templateNamespace=ExileCore.MODID, batch="fusion_ignition_guard", timeoutTicks=80)
    public static void partialBeamAndPaidIgnition(GameTestHelper h) {
        var level = h.getLevel();
        var armPos = h.absolutePos(new BlockPos(3, 7, 5));
        var armBlock = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("oritech:laser_arm_block")).orElseThrow();
        level.setBlockAndUpdate(armPos, armBlock.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        BlockEntity arm = level.getBlockEntity(armPos);
        if (arm == null) throw new AssertionError("missing laser arm");
        BlockPos head = (BlockPos) call(arm, "getLaserHeadPosition");
        h.assertTrue(head.equals(call(arm, "getNextMissingCore")), "unexpected laser core position");
        var core = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("oritech:machine_core_1")).orElseThrow();
        level.setBlockAndUpdate(head, core.defaultBlockState());
        h.assertTrue(Boolean.TRUE.equals(call(arm, "initMultiblock", BlockState.class, arm.getBlockState())), "laser did not form");
        h.assertTrue(Integer.valueOf(128).equals(call(arm, "energyRequiredToFire")), "unexpected pulse");
        BlockPos port = head.below(4);
        var pattern = MultiblockTable.INSTANCE.get(FusionReactor.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "fusion inputs missing");
        TestMultiblocks.build(level, pattern, port);
        var frame = pattern.cells(0).stream().filter(c -> c.key() == 'F').findFirst().orElseThrow();
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(item -> new ItemStack(item.value())).orElseThrow();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(FormService.strike(level, port.offset(frame.dx(), frame.dy(), frame.dz()), player, hammer)
                == FormService.Outcome.FORMED, "reactor did not form");
        if (!(level.getBlockEntity(port) instanceof FormedMasterBlockEntity reactor)
                || !FusionReactor.ID.equals(reactor.definition())) throw new AssertionError("wrong reactor");
        IEnergyStorage wire = level.getCapability(Capabilities.EnergyStorage.BLOCK, armPos, Direction.UP);
        if (wire == null || !wire.canReceive()) throw new AssertionError("missing laser input");
        long cost = FusionReactor.ignition(reactor);
        h.assertTrue(cost > 257 && FusionReactor.rings(reactor) == 1, "unexpected fixture cost");
        Fuel fuel = new Fuel();
        h.assertFalse(FusionReactor.ignite(reactor, fuel), "empty charge ignited");
        h.assertTrue(Boolean.TRUE.equals(call(arm, "setTargetFromDesignator", BlockPos.class, port)), "laser target");
        h.assertTrue(wire.receiveEnergy(160, false) == 160, "first laser payment");
        h.runAfterDelay(4, () -> {
            h.assertTrue(wire.getEnergyStored() == 0 && BeamCharge.get(reactor) == 128, "first real partial beam/payment");
            h.assertFalse(FusionReactor.ignite(reactor, fuel), "real partial beam ignited");
            h.assertTrue(BeamCharge.get(reactor) == 128 && fuel.held() == 1, "partial attempt spent resources");
            // Declared seed reaches the one-short boundary with one more real pulse.
            // It is not counted as incoming beam energy.
            h.assertTrue(BeamCharge.fill(reactor, cost - 257, cost) == cost - 257, "seed failed");
            h.assertTrue(wire.receiveEnergy(160, false) == 160, "second laser payment");
            h.runAfterDelay(4, () -> {
                h.assertTrue(wire.getEnergyStored() == 0 && BeamCharge.get(reactor) == cost - 1, "one-short real pulse/payment");
                h.assertFalse(FusionReactor.ignite(reactor, fuel), "one-short charge ignited");
                h.assertTrue(BeamCharge.get(reactor) == cost - 1 && fuel.held() == 1, "one-short attempt spent resources");
                var obstruction = head.below(2);
                level.setBlockAndUpdate(obstruction, Blocks.BEDROCK.defaultBlockState());
                h.assertTrue(wire.receiveEnergy(160, false) == 160, "third laser payment");
                h.runAfterDelay(4, () -> {
                    h.assertTrue(wire.getEnergyStored() == 160 && BeamCharge.get(reactor) == cost - 1, "blocked beam charged or spent");
                    level.removeBlock(obstruction, false);
                    h.assertTrue(Boolean.TRUE.equals(call(arm, "setTargetFromDesignator", BlockPos.class, port)), "laser re-aim");
                    h.runAfterDelay(4, () -> {
                        h.assertTrue(wire.getEnergyStored() == 0 && BeamCharge.get(reactor) == cost + 127, "third real pulse/payment");
                        h.assertFalse(FusionReactor.ignite(reactor, FusionReactor.Fuel.NONE), "empty fuel ignited");
                        h.assertTrue(BeamCharge.get(reactor) == cost + 127, "empty fuel spent beam");
                        h.assertTrue(FusionReactor.ignite(reactor, fuel), "funded ignition refused");
                        h.assertTrue(BeamCharge.get(reactor) == 127 && fuel.held() == 1 && FusionReactor.lit(reactor), "ignition payment");
                        reactor.data().putLong(FusionReactor.ENERGY, FusionReactor.capacity(reactor));
                        h.assertTrue(FusionReactor.burn(reactor, 1, fuel) == 0 && fuel.held() == 1, "full buffer spent fuel");
                        reactor.data().putLong(FusionReactor.ENERGY, 0);
                        h.assertTrue(FusionReactor.burn(reactor, 1, fuel) == FusionReactor.fePerTick()
                                && fuel.held() == 0, "first paid burn");
                        h.succeed();
                    });
                });
            });
        });
    }

    private static final class Fuel implements FusionReactor.Fuel {
        private int held = 1;
        @Override public int held() { return held; }
        @Override public int draw(int n) { if (n != 1 || held < n) return 0; held -= n; return n; }
    }

    private static Object call(BlockEntity target, String method) { return call(target, method, null, null); }
    private static Object call(BlockEntity target, String method, Class<?> type, Object arg) {
        try {
            return type == null ? target.getClass().getMethod(method).invoke(target)
                    : target.getClass().getMethod(method, type).invoke(target, arg);
        } catch (ReflectiveOperationException e) { throw new AssertionError("laser API " + method, e); }
    }
}
