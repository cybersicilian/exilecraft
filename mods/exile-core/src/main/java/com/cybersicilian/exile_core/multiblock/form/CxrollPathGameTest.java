package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Native mill, paid frame, real sided item handlers. Does not simulate a recipe. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CxrollPathGameTest {
    private static final String HOST = "celestech:magnetic_rolling_mill";
    private static final String DRAWING = HOST + "/magnetic_rolling_mill/horizontal/0";
    private CxrollPathGameTest() {}

    private static net.minecraft.world.level.block.Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    private static void use(GameTestHelper h, net.minecraft.server.level.ServerPlayer player,
                            BlockPos pos, Direction side, ItemStack stack) {
        player.setPos(pos.relative(side, 2).getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(pos.getCenter().relative(side, .5), side, pos, false);
        h.getLevel().getBlockState(pos).useItemOn(stack, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
    }

    @GameTest(template = "empty", batch = "cxroll_path")
    public static void blockedFitFeedDisconnectAndGuardRetry(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        var mill = block(HOST);
        var state = mill.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        // Use the native compact placement/formation path, never set its formed flag.
        mill.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var owner = level.getBlockEntity(root);
        h.assertTrue(owner != null && owner.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE"), "native controller");
        owner.getClass().getMethod("comprobarEstructura").invoke(owner);
        var layout = NativeFrames.get(DRAWING);
        h.assertTrue(layout != null && layout.anchor(level, root), "native mill did not form");
        var frame = block("exile_core:steel_machine_frame");
        for (var offset : layout.frames()) {
            var at = root.offset(offset);
            h.assertTrue(level.isEmptyBlock(at), "frame conflicts with native member " + offset);
            level.setBlockAndUpdate(at, frame.defaultBlockState());
        }
        h.assertTrue(layout.fits(level, root), "mill frame unavailable");
        var input = root.offset(1, -1, -1);
        var output = root.offset(2, -1, -1);
        var side = Direction.NORTH;
        h.assertTrue(layout.allows(input.subtract(root), side, FrameSocket.Role.INPUT)
                && layout.allows(output.subtract(root), side, FrameSocket.Role.OUTPUT), "drawing changed");
        var player = MockPlayers.join(h, "MillPathFitter");
        try {
            var paid = FacadeItem.stack(FrameSocket.Role.INPUT, PanelGrade.STEEL);
            level.setBlockAndUpdate(input.relative(side), Blocks.STONE.defaultBlockState());
            use(h, player, input, side, paid);
            h.assertTrue(!paid.isEmpty() && !MachineFrame.staged(level.getBlockState(input)), "blocked fit charged");
            level.setBlockAndUpdate(input.relative(side), Blocks.AIR.defaultBlockState());
            use(h, player, input, side, paid);
            h.assertTrue(paid.isEmpty(), "input fitting not paid");
            var outPaid = FacadeItem.stack(FrameSocket.Role.OUTPUT, PanelGrade.STEEL);
            use(h, player, output, side, outPaid);
            h.assertTrue(outPaid.isEmpty(), "output fitting not paid");
            var inlet = level.getCapability(Capabilities.ItemHandler.BLOCK, input, side);
            var outlet = level.getCapability(Capabilities.ItemHandler.BLOCK, output, side);
            h.assertTrue(inlet != null && outlet != null, "configure native item faces before fitting");
            var tag = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/steel"));
            var steel = BuiltInRegistries.ITEM.getTag(tag).orElseThrow().iterator().next().value();
            var stock = (IItemHandlerModifiable) owner.getClass().getMethod("inventario").invoke(owner);
            var type = owner.getClass().getMethod("tipo").invoke(owner);
            int outputSlot = (int) type.getClass().getMethod("entradas").invoke(type);
            h.assertTrue(stock.getStackInSlot(0).isEmpty() && stock.getStackInSlot(outputSlot).isEmpty(), "fixture stock not empty");
            var offered = new ItemStack(steel, 2);
            h.assertTrue(inlet.insertItem(0, offered.copy(), true).isEmpty() && stock.getStackInSlot(0).isEmpty(), "feed quote changed stock");
            h.assertTrue(inlet.insertItem(0, offered.copy(), false).isEmpty() && stock.getStackInSlot(0).getCount() == 2, "physical feed did not reach native input");
            var spare = layout.frames().stream().map(root::offset).filter(p -> !p.equals(input) && !p.equals(output)).findFirst().orElseThrow();
            level.setBlockAndUpdate(spare, Blocks.AIR.defaultBlockState());
            h.assertTrue(inlet.insertItem(0, offered.copy(), false).getCount() == 2 && stock.getStackInSlot(0).getCount() == 2, "disconnected feed spent stock");
            level.setBlockAndUpdate(spare, frame.defaultBlockState());
            h.assertTrue(inlet.insertItem(0, new ItemStack(steel), false).getCount() == 1
                    && stock.getStackInSlot(0).getCount() == 2, "stale inlet revived");
            var freshInlet = level.getCapability(Capabilities.ItemHandler.BLOCK, input, side);
            h.assertTrue(freshInlet != null && freshInlet.insertItem(0, new ItemStack(steel), false).isEmpty() && stock.getStackInSlot(0).getCount() == 3, "feed did not retry after repair");
            // Arrange a native product to exercise extraction; no production claim.
            var plate = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("celestech:steel_plate")).orElseThrow();
            stock.setStackInSlot(outputSlot, new ItemStack(plate, 3));
            int visible = -1;
            for (int i = 0; i < outlet.getSlots(); i++) if (outlet.getStackInSlot(i).is(plate)) visible = i;
            h.assertTrue(visible >= 0, "native output side does not expose product");
            var part = (FormedPartBlockEntity) level.getBlockEntity(output);
            player.setShiftKeyDown(true);
            use(h, player, output, side, ItemStack.EMPTY);
            player.setShiftKeyDown(false);
            h.assertTrue(part.rack().guarded(side), "player did not arm optional recovery guard");
            h.assertTrue(outlet.extractItem(visible, 2, false).isEmpty(), "stale output lease remained open");
            var guarded = level.getCapability(Capabilities.ItemHandler.BLOCK, output, side);
            h.assertTrue(guarded != null && guarded.extractItem(visible, 2, false).isEmpty()
                    && stock.getStackInSlot(outputSlot).getCount() == 3, "missing recovery debited product");
            player.setShiftKeyDown(true); use(h, player, output, side, ItemStack.EMPTY); player.setShiftKeyDown(false);
            h.assertTrue(!part.rack().guarded(side), "standard transfer not restored");
            var retry = level.getCapability(Capabilities.ItemHandler.BLOCK, output, side);
            h.assertTrue(retry != null && retry.extractItem(visible, 2, true).getCount() == 2
                    && stock.getStackInSlot(outputSlot).getCount() == 3, "output quote changed stock");
            h.assertTrue(retry.extractItem(visible, 2, false).getCount() == 2
                    && stock.getStackInSlot(outputSlot).getCount() == 1, "output retry failed");
            h.assertTrue(level.getBlockEntity(root) == owner && layout.anchor(level, root), "native owner or formation changed");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }
}
