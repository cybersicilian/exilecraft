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

/** Two dedicated test-world boots; never point this fixture at a real save. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore03GameTest {
    private static final String HOST = "oritech:accelerator_controller";
    private static final String DRAWING = HOST + ServicePosts.SUFFIX + "/0";
    private static final BlockPos ROOT = new BlockPos(88, 74, 88);
    private static final BlockPos PANEL = ROOT.south(3).west(2);
    private static final BlockPos INPUT = ROOT.south(3).east(2);
    private FitRestore03GameTest() {}

    private static BlockState stock(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState();
    }

    private static void mount(GameTestHelper h, ServerPlayer player, BlockPos at, Direction face, Role role) {
        ItemStack stack = FacadeItem.stack(role, PanelGrade.DURATIUM);
        player.setPos(at.relative(face, 2).getBottomCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(at.getCenter().relative(face, .5), face, at, false);
        player.serverLevel().getBlockState(at).useItemOn(stack, player.serverLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(stack.isEmpty(), "fitting not paid: " + role);
    }

    private static void verify(GameTestHelper h) {
        var level = h.getLevel();
        var layout = NativeFrames.get(DRAWING);
        h.assertTrue(layout != null && layout.service(), "missing gantry drawing");
        var outward = ServicePosts.outward(layout);
        h.assertTrue(level.getBlockState(ROOT).is(stock(HOST).getBlock())
                && level.getBlockEntity(ROOT) != null && OrbitStation.valid(level, ROOT, outward), "controller owner lost");
        h.assertTrue(level.getBlockEntity(PANEL) instanceof FormedPartBlockEntity
                && level.getBlockEntity(INPUT) instanceof FormedPartBlockEntity, "fittings missing");
        var panel = (FormedPartBlockEntity) level.getBlockEntity(PANEL);
        var input = (FormedPartBlockEntity) level.getBlockEntity(INPUT);
        h.assertTrue(panel.fitted() && input.fitted() && panel.masterPos().equals(ROOT) && input.masterPos().equals(ROOT)
                && panel.nativeDesign().equals(DRAWING) && input.nativeDesign().equals(DRAWING), "fitting owner changed");
        h.assertTrue(panel.rack().role(Direction.WEST) == Role.PANEL && panel.rack().item(Direction.WEST).getCount() == 1
                && ItemStack.isSameItemSameComponents(panel.rack().item(Direction.WEST), FacadeItem.stack(Role.PANEL, PanelGrade.DURATIUM))
                && input.rack().role(Direction.EAST) == Role.RECEIVER && input.rack().item(Direction.EAST).getCount() == 1
                && ItemStack.isSameItemSameComponents(input.rack().item(Direction.EAST), FacadeItem.stack(Role.RECEIVER, PanelGrade.DURATIUM)),
                "paid fitting quantities changed");
        var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, INPUT, Direction.EAST);
        h.assertTrue(power != null && power.getEnergyStored() == 48 && input.supply.getEnergyStored() == 48,
                "stored station energy changed");
    }

    @GameTest(template = "empty", batch = "fit_restore_03", timeoutTicks = 100)
    public static void acceleratorFittingsTwoBoots(GameTestHelper h) {
        String phase = System.getProperty("exile.test.phase", "");
        boolean save = phase.equals("save");
        h.assertTrue(save || phase.equals("resume"), "expected dedicated save or resume boot");
        h.assertTrue(ModList.get().isLoaded("oritech"), "pinned Oritech is required");
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(ROOT) > 1024, "fixture intersects test structure");
        var level = h.getLevel();
        level.setChunkForced(5, 5, true);
        level.getChunkAt(ROOT);
        if (save) {
            h.assertTrue(level.getBlockState(ROOT).isAir(), "not a fresh test world");
            var layout = NativeFrames.get(DRAWING);
            h.assertTrue(layout != null && layout.service(), "missing gantry drawing");
            var outward = ServicePosts.outward(layout);
            var controller = stock(HOST);
            h.assertTrue(controller.hasProperty(BlockStateProperties.HORIZONTAL_FACING), "controller has no facing");
            level.setBlockAndUpdate(ROOT, controller.setValue(BlockStateProperties.HORIZONTAL_FACING, outward));
            for (var offset : layout.frames()) level.setBlockAndUpdate(ROOT.offset(offset), stock("exile_core:duratium_machine_frame"));
            h.assertTrue(layout.fits(level, ROOT) && OrbitStation.valid(level, ROOT, outward), "gantry invalid");
        }
        h.runAfterDelay(3, () -> {
            if (save) {
                var player = MockPlayers.join(h, "FitRestore03");
                try {
                    mount(h, player, PANEL, Direction.WEST, Role.PANEL);
                    mount(h, player, INPUT, Direction.EAST, Role.RECEIVER);
                    var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, INPUT, Direction.EAST);
                    h.assertTrue(power != null && power.receiveEnergy(48, false) == 48, "station charge refused");
                } finally { MockPlayers.leave(player); }
            }
            verify(h);
            h.runAfterDelay(5, () -> {
                verify(h); // Repeated passive inspection must not consume or duplicate saved state.
                level.setChunkForced(5, 5, false);
                System.out.println("FITRESTORE03-BOOT " + phase + " OK");
                h.succeed();
            });
        });
    }
}
