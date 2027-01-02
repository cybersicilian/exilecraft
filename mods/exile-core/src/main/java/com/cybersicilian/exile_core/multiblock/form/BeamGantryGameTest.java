package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Exercises the external diagnostic station without starting an accelerator. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BeamGantryGameTest {
    private static final String HOST = "oritech:accelerator_controller";
    private static final String FRAME = "exile_core:duratium_machine_frame";
    private BeamGantryGameTest() {}

    private static BlockState stock(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState();
    }

    private static NativeFrames.Layout stand(GameTestHelper h, BlockPos root, int turn) {
        var level = h.getLevel();
        var layout = NativeFrames.get(HOST + ServicePosts.SUFFIX + "/" + turn);
        h.assertTrue(layout != null && layout.service(), "missing accelerator gantry drawing " + turn);
        var outward = ServicePosts.outward(layout);
        var controller = stock(HOST);
        h.assertTrue(controller.hasProperty(BlockStateProperties.HORIZONTAL_FACING), "controller has no horizontal facing");
        level.setBlockAndUpdate(root, controller.setValue(BlockStateProperties.HORIZONTAL_FACING, outward));
        for (var offset : layout.frames()) level.setBlockAndUpdate(root.offset(offset), stock(FRAME));
        h.assertTrue(layout.fits(level, root) && OrbitStation.valid(level, root, outward), "gantry or controller invalid " + turn);
        return layout;
    }

    private static void use(ServerPlayer player, BlockPos at, Direction face, ItemStack stack) {
        var level = player.serverLevel();
        player.setPos(at.relative(face, 2).getBottomCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(at.getCenter().relative(face, .5), face, at, false);
        level.getBlockState(at).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);
    }

    private static FormedPartBlockEntity mount(GameTestHelper h, ServerPlayer player, BlockPos at, Direction face, Role role) {
        var item = FacadeItem.stack(role, PanelGrade.DURATIUM);
        use(player, at, face, item);
        h.assertTrue(item.isEmpty(), "fitting not paid: " + role);
        h.assertTrue(h.getLevel().getBlockEntity(at) instanceof FormedPartBlockEntity, "missing fitted frame");
        var part = (FormedPartBlockEntity) h.getLevel().getBlockEntity(at);
        h.assertTrue(part.fitted() && part.rack().role(face) == role, "wrong fitted role: " + role);
        return part;
    }

    @GameTest(template = "empty", batch = "beam_gantry")
    public static void geometryAndAlignment(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "pinned Oritech is required for this test");
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 2, 7));
        for (int turn = 0; turn < 4; turn++) {
            var layout = stand(h, root, turn);
            var out = ServicePosts.outward(layout);
            var panel = root.relative(out, 3).relative(out.getClockWise(), 2);
            var receiver = root.relative(out, 3).relative(out.getCounterClockWise(), 2);
            h.assertTrue(layout.allows(panel.subtract(root), out.getClockWise(), Role.PANEL)
                    && layout.allows(receiver.subtract(root), out.getCounterClockWise(), Role.RECEIVER), "socket geometry " + turn);
            h.assertTrue(NativeFrames.prepare(level, panel, out.getClockWise(), Role.PANEL) != null, "panel site " + turn);
            h.assertTrue(!OrbitStation.valid(level, root, out.getOpposite()), "wrong facing accepted " + turn);
            var report = OrbitStation.report(level, root, out);
            h.assertTrue(report != null && report.signal() == 0 && report.text().contains("Injection ring: missing"), "missing ring report " + turn);
            var injection = root.relative(out.getOpposite());
            level.setBlockAndUpdate(injection, stock("oritech:accelerator_ring"));
            var first = injection.relative(out.getCounterClockWise());
            level.setBlockAndUpdate(first, Blocks.STONE.defaultBlockState());
            report = OrbitStation.report(level, root, out);
            h.assertTrue(report != null && report.text().contains("obstructed by minecraft:stone"), "obstruction report " + turn);
            level.removeBlock(first, false);
            level.removeBlock(injection, false);
            for (var offset : layout.frames()) level.removeBlock(root.offset(offset), false);
            level.removeBlock(root, false);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "beam_gantry")
    public static void paidIndependentPowerAndIsolation(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "pinned Oritech is required for this test");
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 2, 4));
        var layout = stand(h, root, 0);
        var panelPos = root.south(3).west(2);
        var inputPos = root.south(3).east(2);
        h.runAfterDelay(3, () -> {
            var player = MockPlayers.join(h, "BeamFitter");
            try {
                var wrong = FacadeItem.stack(Role.RECEIVER, PanelGrade.DURATIUM);
                use(player, panelPos, Direction.NORTH, wrong);
                h.assertTrue(wrong.getCount() == 1, "unsupported fitting consumed");
                var panel = mount(h, player, panelPos, Direction.WEST, Role.PANEL);
                var input = mount(h, player, inputPos, Direction.EAST, Role.RECEIVER);
                var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, inputPos, Direction.EAST);
                h.assertTrue(power != null && level.getCapability(Capabilities.EnergyStorage.BLOCK, inputPos, Direction.WEST) == null,
                        "incorrect receiver sides");
                player.setPos(panelPos.west(2).getBottomCenter());
                h.assertTrue(NativeAccess.panel(player, panel, Direction.WEST), "unpowered panel should show a fault");
                h.assertTrue(input.supply.getEnergyStored() == 0 && panel.supply.sample == -1, "unpowered read charged or succeeded");
                h.assertTrue(power.receiveEnergy(48, false) == 48, "independent input did not accept energy");
                h.assertTrue(NativeAccess.panel(player, panel, Direction.WEST), "powered read unavailable");
                h.assertTrue(input.supply.getEnergyStored() == 24 && panel.supply.sample == 0, "diagnostic cost or empty-beam sample wrong");
                h.assertTrue(NativeAccess.panel(player, panel, Direction.WEST), "repeat read unavailable");
                h.assertTrue(input.supply.getEnergyStored() == 24 && panel.supply.sample == 0,
                        "repeat read debited during the diagnostic cooldown");
                var isolator = ServicePosts.isolator(root, layout);
                var lever = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                        .setValue(LeverBlock.POWERED, true);
                level.setBlockAndUpdate(isolator, lever);
                h.assertTrue(!NativeAccess.panel(player, panel, Direction.WEST) && power.receiveEnergy(1, false) == 0
                        && input.supply.getEnergyStored() == 24, "isolated station remained active");
                level.removeBlock(isolator, false);
                level.removeBlock(root.south(4).west(2), false);
                h.assertTrue(!NativeAccess.panel(player, panel, Direction.WEST) && power.receiveEnergy(1, false) == 0,
                        "broken gantry remained active");
            } finally { MockPlayers.leave(player); }
            h.succeed();
        });
    }
}
