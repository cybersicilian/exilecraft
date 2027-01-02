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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Removal revokes external diagnostics without replacing the native controller. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted03GameTest {
    private Fitted03GameTest() {}

    private static BlockState stock(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState();
    }

    private static FormedPartBlockEntity mount(GameTestHelper h, ServerPlayer player, BlockPos at, Direction face, Role role) {
        ItemStack stack = FacadeItem.stack(role, PanelGrade.DURATIUM);
        player.setPos(at.relative(face, 2).getBottomCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(at.getCenter().relative(face, .5), face, at, false);
        player.serverLevel().getBlockState(at).useItemOn(stack, player.serverLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(stack.isEmpty(), "fitting not paid: " + role);
        h.assertTrue(h.getLevel().getBlockEntity(at) instanceof FormedPartBlockEntity, "missing fitting");
        var part = (FormedPartBlockEntity) h.getLevel().getBlockEntity(at);
        h.assertTrue(part.fitted() && part.rack().role(face) == role, "wrong fitted role: " + role);
        return part;
    }

    @GameTest(template = "empty", batch = "beam_gantry")
    public static void removalRevokesDiagnosticPreservesController(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "pinned Oritech is required");
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 2, 4));
        var layout = NativeFrames.get("oritech:accelerator_controller" + ServicePosts.SUFFIX + "/0");
        h.assertTrue(layout != null && layout.service(), "missing gantry drawing");
        var outward = ServicePosts.outward(layout);
        var state = stock("oritech:accelerator_controller");
        h.assertTrue(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING), "controller has no facing");
        level.setBlockAndUpdate(root, state.setValue(BlockStateProperties.HORIZONTAL_FACING, outward));
        for (var offset : layout.frames()) level.setBlockAndUpdate(root.offset(offset), stock("exile_core:duratium_machine_frame"));
        h.assertTrue(layout.fits(level, root) && OrbitStation.valid(level, root, outward), "invalid gantry or controller");
        var controller = level.getBlockEntity(root);
        var controllerState = level.getBlockState(root);
        var panelPos = root.south(3).west(2);
        var inputPos = root.south(3).east(2);
        h.runAfterDelay(3, () -> {
            var player = MockPlayers.join(h, "Fitted03");
            try {
                var panel = mount(h, player, panelPos, Direction.WEST, Role.PANEL);
                var input = mount(h, player, inputPos, Direction.EAST, Role.RECEIVER);
                var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, inputPos, Direction.EAST);
                h.assertTrue(power != null && power.receiveEnergy(48, false) == 48, "station power unavailable");
                player.setPos(panelPos.west(2).getBottomCenter());
                h.assertTrue(NativeAccess.panel(player, panel, Direction.WEST), "authorized diagnostic unavailable");
                h.assertTrue(input.supply.getEnergyStored() == 24 && panel.supply.sample == 0, "diagnostic did not charge and sample");
                var removed = root.south(4).west(2);
                h.assertTrue(layout.frames().contains(removed.subtract(root)) && !level.isEmptyBlock(removed), "removal target is not a present frame member");
                h.assertTrue(level.removeBlock(removed, false) && level.isEmptyBlock(removed), "frame removal failed");
                h.assertTrue(!NativeAccess.panel(player, panel, Direction.WEST), "removed station still reads");
                h.assertTrue(power.receiveEnergy(1, false) == 0 && input.supply.getEnergyStored() == 24
                        && panel.supply.sample == 0, "revoked diagnostic changed station state");
                h.assertTrue(level.getBlockEntity(root) == controller && !controller.isRemoved()
                        && level.getBlockState(root).equals(controllerState) && OrbitStation.valid(level, root, outward),
                        "station removal changed native controller ownership");
            } finally { MockPlayers.leave(player); }
            h.succeed();
        });
    }
}
