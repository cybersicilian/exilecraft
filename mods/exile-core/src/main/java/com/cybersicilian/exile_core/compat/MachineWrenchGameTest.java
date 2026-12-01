package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Field Repair and Overclock on Create's own breaks (#1274). The rig: a creative motor drives a large cogwheel, which
 * meshes with a small one; at 256 RPM the small cog would turn at 512, past Create's limit, and the pair pops. Needs
 * Create in the dev run ({@code -PwithIntegratedFarming}); registered by {@link CreateCompat} only when Create is
 * loaded (no {@code @GameTestHolder}, as {@code FishTrapsGameTest}).
 */
@PrefixGameTestTemplate(false)
public final class MachineWrenchGameTest {
    private static final String BATCH = "exile_machine_wrench";
    private static final BlockPos LARGE = new BlockPos(1, 2, 2);
    private static final BlockPos SMALL = LARGE.offset(1, 1, 0);
    private static final BlockPos MOTOR = LARGE.north();

    private MachineWrenchGameTest() {}

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", path)); }

    private static void rig(GameTestHelper h) {
        h.setBlock(LARGE, block("large_cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        h.setBlock(SMALL, block("cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        h.setBlock(MOTOR, block("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
    }

    private static void motor(GameTestHelper h, int rpm) {
        ((CreativeMotorBlockEntity) h.getBlockEntity(MOTOR)).generatedSpeed.setValue(rpm);
    }

    private static ServerPlayer mechanic(GameTestHelper h, String name, String... perks) {
        ServerPlayer p = MockPlayers.join(h, name);
        for (String perk : perks) ExileXp.of(p).progress().restorePerk(perk);
        return p;
    }

    /** Over-speed pops a cog; a wrench without Field Repair can't put it back, one with it can, and the spot pays once. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 100)
    public static void fieldRepairWrenchesAnOverSpeedPopBack(GameTestHelper h) {
        rig(h);
        h.startSequence().thenIdle(5).thenExecute(() -> motor(h, 256)).thenIdle(5).thenExecute(() -> {
            BlockPos gone = h.getBlockState(LARGE).isAir() ? LARGE : h.getBlockState(SMALL).isAir() ? SMALL : null;
            if (gone == null) { h.fail("256 RPM through a large-to-small mesh popped no cog"); return; }
            BlockPos abs = h.absolutePos(gone);
            if (CreateBreaks.get(h.getLevel()).broken(abs, h.getLevel().getGameTime()).isEmpty()) { h.fail("the pop was not recorded"); return; }
            motor(h, 64);
            ServerPlayer novice = mechanic(h, "wrench_novice");
            ServerPlayer fixer = mechanic(h, "wrench_fixer", MachineWrench.FIELD_REPAIR);
            try {
                if (MachineWrench.fieldRepair(novice, h.getLevel(), abs)) { h.fail("a wrench without Field Repair repaired"); return; }
                if (!h.getBlockState(gone).isAir()) { h.fail("the cog came back without Field Repair"); return; }
                if (!MachineWrench.fieldRepair(fixer, h.getLevel(), abs) || h.getBlockState(gone).isAir()) {
                    h.fail("Field Repair did not put the cog back"); return;
                }
                if (!MachineBuilding.ledger(fixer).paidPositions().contains(~MachineBuilding.positionKey(h.getLevel(), abs))) {
                    h.fail("the repair paid no Engineering"); return;
                }
            } finally {
                MockPlayers.leave(novice);
                MockPlayers.leave(fixer);
            }
        }).thenIdle(5).thenExecute(() -> {
            if (h.getBlockState(LARGE).isAir() || h.getBlockState(SMALL).isAir()) h.fail("the repaired cog popped again at 64 RPM");
        }).thenSucceed();
    }

    /** An overclocked small cog turns at 512 without popping; a marked machine's stress impact doubles, and unmarks. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 100)
    public static void overclockRunsPastTheLimitAtTwiceTheStress(GameTestHelper h) {
        rig(h);
        BlockPos mill = new BlockPos(0, 1, 0);
        h.setBlock(mill, block("millstone").defaultBlockState());
        ServerPlayer gears = mechanic(h, "overclock_gears", MachineWrench.OVERCLOCK);
        ServerPlayer miller = mechanic(h, "overclock_miller", MachineWrench.OVERCLOCK);
        ServerPlayer novice = mechanic(h, "overclock_novice");
        h.startSequence().thenIdle(5).thenExecute(() -> {
            if (MachineWrench.toggleOverclock(novice, h.getLevel(), h.absolutePos(SMALL))) { h.fail("overclocked without the perk"); return; }
            if (!MachineWrench.toggleOverclock(gears, h.getLevel(), h.absolutePos(SMALL))) { h.fail("Overclock did not mark the cog"); return; }
            motor(h, 256);
        }).thenIdle(5).thenExecute(() -> {
            try {
                if (h.getBlockState(LARGE).isAir() || h.getBlockState(SMALL).isAir()) { h.fail("the overclocked cog's mesh popped"); return; }
                float speed = Math.abs(((KineticBlockEntity) h.getBlockEntity(SMALL)).getSpeed());
                if (speed < 500) { h.fail("the overclocked cog turns at " + speed + ", not 512"); return; }
                KineticBlockEntity m = (KineticBlockEntity) h.getBlockEntity(mill);
                float base = m.calculateStressApplied();
                if (base <= 0) { h.fail("the millstone has no stress impact to double"); return; }
                MachineWrench.toggleOverclock(miller, h.getLevel(), h.absolutePos(mill));
                if (m.calculateStressApplied() != base * 2) { h.fail("an overclocked millstone's stress is not doubled"); return; }
                MachineWrench.toggleOverclock(miller, h.getLevel(), h.absolutePos(mill));
                if (m.calculateStressApplied() != base) h.fail("a second wrench did not clear the overclock");
            } finally {
                MockPlayers.leave(gears);
                MockPlayers.leave(miller);
                MockPlayers.leave(novice);
            }
        }).thenSucceed();
    }
}
