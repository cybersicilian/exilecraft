package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Native fixture and paid frame; inventory seeding is a test input, not a forge production test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ForgeDispatchCycleGameTest {
    private ForgeDispatchCycleGameTest() {}
    private record Face(BlockPos at, Direction side) {}

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }
    private static void use(ServerLevel level, ServerPlayer player, Face face, ItemStack stack) {
        player.setPos(face.at().relative(face.side(), 2).getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        FrameAssembly.use(stack, level.getBlockState(face.at()), level, face.at(), player,
                InteractionHand.MAIN_HAND, face.side());
    }
    private static Object invoke(Object target, String name, Class<?>[] types, Object... args) {
        try { return target.getClass().getMethod(name, types).invoke(target, args); }
        catch (ReflectiveOperationException e) { throw new AssertionError("Native fixture: " + name, e); }
    }
    private static Object form(ServerLevel level, BlockPos root) {
        try {
            var forge = block("celestech:forge_core");
            var planType = Class.forName("com.crist.celestech.guia.Plano");
            var plan = planType.getMethod("porControlador", Block.class).invoke(null, forge);
            var shape = invoke(plan, "forma", new Class<?>[0]);
            int tier = (int) invoke(plan, "tierMinimo", new Class<?>[0]);
            var state = forge.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
            level.setBlock(root, state, 2);
            var casing = block("celestech:machine_structure_" + tier).defaultBlockState();
            invoke(shape, "construir", new Class<?>[]{Level.class, BlockPos.class, Direction.class, BlockState.class},
                    level, root, Direction.NORTH, casing);
            var owner = level.getBlockEntity(root);
            invoke(owner, "comprobarEstructura", new Class<?>[0]);
            return owner;
        } catch (ReflectiveOperationException e) { throw new AssertionError("Native blueprint unavailable", e); }
    }
    @SuppressWarnings("unchecked")
    private static ItemStack filledCell() {
        try {
            var cell = new ItemStack(BuiltInRegistries.ITEM.getOptional(
                    ResourceLocation.parse("celestech:containment_cell_1")).orElseThrow());
            var registry = Class.forName("com.crist.celestech.registro.ModComponentes");
            var type = (DataComponentType<Object>) ((Supplier<?>) registry.getField("ASTRO").get(null)).get();
            var astro = Class.forName("com.crist.celestech.astro.TipoAstro").getField("ENANA_MARRON").get(null);
            cell.set(type, astro);
            return cell;
        } catch (ReflectiveOperationException e) { throw new AssertionError("Native cell fixture unavailable", e); }
    }
    private static ItemStackHandler inventory(Object owner) {
        return (ItemStackHandler) invoke(owner, "inventario", new Class<?>[0]);
    }
    /** Configure the native controller's own port map for the selected physical side.
     * This fixture writes a native configuration, never a replacement capability. */
    private static void configureOutput(Object owner, BlockPos root, Direction side) {
        try {
            var portList = (java.util.List<?>) invoke(owner, "puertos", new Class<?>[0]);
            Object selected = null;
            for (var candidate : portList) {
                var kind = invoke(candidate, "tipo", new Class<?>[0]);
                if ("ITEM".equals(((Enum<?>) kind).name())
                        && (boolean) invoke(candidate, "sale", new Class<?>[0])) {
                    selected = candidate;
                    break;
                }
            }
            if (selected == null) throw new AssertionError("Native output port unavailable");
            String id = (String) invoke(selected, "id", new Class<?>[0]);
            var controller = Class.forName("com.crist.celestech.multibloque.ControladorBE");
            var automation = Class.forName("com.crist.celestech.automatizacion.Automatizacion");
            long key = (long) automation.getMethod("clave", controller, BlockPos.class, Direction.class)
                    .invoke(null, owner, root, side);
            var connection = Class.forName("com.crist.celestech.automatizacion.Conexiones$Conexion");
            var setting = connection.getConstructor(String.class, boolean.class).newInstance(id, false);
            var map = invoke(owner, "conexiones", new Class<?>[0]);
            invoke(map, "poner", new Class<?>[]{long.class, connection}, key, setting);
            invoke(owner, "conexionesCambian", new Class<?>[0]);
        } catch (ReflectiveOperationException e) { throw new AssertionError("Native port configuration unavailable", e); }
    }
    private static Face face(GameTestHelper h, NativeFrames.Layout layout, BlockPos root, FrameSocket.Role role,
                             Face excluded) {
        for (var offset : layout.sockets()) for (var side : Direction.Plane.HORIZONTAL) {
            var f = new Face(root.offset(offset), side);
            if (f.equals(excluded) || !layout.allows(offset, side, role)
                    || !FrameSocket.clear(h.getLevel(), f.at(), side)) continue;
            if (role == FrameSocket.Role.OUTPUT) {
                var owner = h.getLevel().getBlockEntity(root);
                configureOutput(owner, root, side);
                if (!NativeRoutes.permits(layout.drawing().block(), owner, side, role)) continue;
            }
            if (role != FrameSocket.Role.UPGRADE || equipmentClear(h.getLevel(), f)) return f;
        }
        throw new AssertionError("No available " + role + " face");
    }
    private static boolean equipmentClear(ServerLevel level, Face f) {
        var belt = f.at().relative(f.side(), 2);
        var right = f.side().getClockWise();
        for (int i = 0; i <= 3; i++) if (!level.isEmptyBlock(belt.relative(f.side(), i))) return false;
        return level.isEmptyBlock(belt.relative(right.getOpposite())) && level.isEmptyBlock(belt.relative(right))
                && level.isEmptyBlock(belt.relative(right, 2));
    }
    private static IItemHandler output(ServerLevel level, Face face) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, face.at(), face.side());
    }
    private static void drive(ServerLevel level, BlockPos motor, Direction facing) {
        level.setBlockAndUpdate(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, facing));
        ((CreativeMotorBlockEntity) level.getBlockEntity(motor)).generatedSpeed.setValue(16);
    }
    private static void toggle(GameTestHelper h, ServerPlayer player, Face out, boolean expected) {
        player.setShiftKeyDown(true);
        use(h.getLevel(), player, out, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        var part = (FormedPartBlockEntity) h.getLevel().getBlockEntity(out.at());
        h.assertTrue(part.rack().guarded(out.side()) == expected, "Output guard did not toggle");
    }

    @GameTest(template="annex20", batch="forge_fitted15", timeoutTicks=300)
    public static void fitted15MemberLossAndReattachment(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 5, 8));
        var owner = form(level, root);
        var layout = NativeFrames.get("celestech:forge_core/forja/horizontal/0");
        h.assertTrue(layout != null && layout.owner((net.minecraft.world.level.block.entity.BlockEntity) owner),
                "Native forge did not form");
        var frame = block("exile_core:steel_machine_frame").defaultBlockState();
        for (var offset : layout.frames()) {
            var at = root.offset(offset);
            h.assertTrue(level.isEmptyBlock(at), "Frame overlaps native structure " + at);
            level.setBlock(at, frame, 2);
        }
        h.assertTrue(layout.fits(level, root), "Native frame does not fit");
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Fitted15"));
        player.getAbilities().mayBuild = true;
        player.getAbilities().instabuild = false;
        var panel = face(h, layout, root, FrameSocket.Role.PANEL, null);
        var fitting = FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.STEEL);
        use(level, player, panel, fitting);
        h.assertTrue(fitting.isEmpty(), "Panel fitting was not paid");
        var part = (FormedPartBlockEntity) level.getBlockEntity(panel.at());
        var issued = NativeAccess.link(part, panel.side());
        h.assertTrue(issued != null && issued.open(), "Fitted access was not initially valid");
        var member = layout.frames().stream().map(root::offset)
                .filter(at -> !at.equals(panel.at())).findFirst().orElseThrow();
        level.removeBlock(member, false);
        h.assertFalse(layout.fits(level, root), "Frame still fits after member loss");
        h.assertFalse(issued.open(), "Issued access survived member loss");
        h.assertTrue(NativeAccess.link(part, panel.side()) == null, "Broken frame issued access");
        level.setBlock(member, frame, 2);
        h.assertTrue(layout.fits(level, root), "Repaired frame does not fit");
        h.assertTrue(issued.open(), "Existing access did not recover when the frame was repaired");
        // Reattach the paid face through the normal physical path, replacing its part entity.
        level.removeBlock(panel.at(), false);
        level.setBlock(panel.at(), frame, 2);
        var replacement = FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.STEEL);
        use(level, player, panel, replacement);
        h.assertTrue(replacement.isEmpty(), "Replacement fitting was not paid");
        var reattached = (FormedPartBlockEntity) level.getBlockEntity(panel.at());
        var fresh = NativeAccess.link(reattached, panel.side());
        h.assertTrue(fresh != null && fresh.open(), "Reattached access is unavailable");
        h.assertFalse(issued.open(), "Old access survived reattachment");
        h.succeed();
    }

    @GameTest(template="annex20", batch="forge_dispatch_cycle", timeoutTicks=300)
    public static void paidRecoveryControlsNativeOutput(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 5, 8));
        var owner = form(level, root);
        var layout = NativeFrames.get("celestech:forge_core/forja/horizontal/0");
        h.assertTrue(layout != null && layout.owner((net.minecraft.world.level.block.entity.BlockEntity) owner),
                "Native forge did not form");
        for (var offset : layout.frames()) {
            var at = root.offset(offset);
            h.assertTrue(level.isEmptyBlock(at), "Frame overlaps native structure " + at);
            level.setBlock(at, block("exile_core:steel_machine_frame").defaultBlockState(), 2);
        }
        h.assertTrue(layout.fits(level, root), "Native frame does not fit");
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ForgeDispatch"));
        player.getAbilities().mayBuild = true;
        player.getAbilities().instabuild = false;
        var out = face(h, layout, root, FrameSocket.Role.OUTPUT, null);
        var socket = FacadeItem.stack(FrameSocket.Role.OUTPUT, PanelGrade.STEEL);
        use(level, player, out, socket);
        h.assertTrue(socket.isEmpty(), "Output fitting was not paid");
        var outputPart = (FormedPartBlockEntity) level.getBlockEntity(out.at());
        h.assertTrue(NativeAccess.link(outputPart, out.side()) != null, "Output is not bound to native route");
        var nativePort = level.getCapability(Capabilities.ItemHandler.BLOCK, root, out.side());
        var port = output(level, out);
        h.assertTrue(nativePort != null && port != null, "Native sided output is not configured");
        var inv = inventory(owner);
        var emptyCell = new ItemStack(BuiltInRegistries.ITEM.getOptional(
                ResourceLocation.parse("celestech:containment_cell_1")).orElseThrow());
        inv.setStackInSlot(1, emptyCell);
        h.assertTrue(port.extractItem(1, 1, true).isEmpty() && port.extractItem(1, 1, false).isEmpty()
                && inv.getStackInSlot(1).getCount() == 1, "Empty native cell escaped the output restriction");
        inv.setStackInSlot(1, filledCell()); // Fixture input only; all extraction goes through the paid face.
        h.assertTrue(!port.extractItem(1, 1, true).isEmpty(), "Native output refused the filled cell");
        toggle(h, player, out, true);
        h.assertTrue(port.extractItem(1, 1, false).isEmpty(), "Pre-arm handler survived revision");
        var armed = output(level, out);
        h.assertTrue(armed != null, "Armed output disappeared");
        h.assertTrue(armed.extractItem(1, 1, false).isEmpty() && inv.getStackInSlot(1).getCount() == 1,
                "Armed output spent stock without recovery equipment");
        var mount = face(h, layout, root, FrameSocket.Role.UPGRADE, out);
        var assembly = FrameTool.stack("recovery_assembly", PanelGrade.STEEL);
        var assemblyItem = assembly.getItem();
        use(level, player, mount, assembly);
        h.assertTrue(assembly.isEmpty(), "Recovery Assembly was not paid");
        var part = (FormedPartBlockEntity) level.getBlockEntity(mount.at());
        h.assertTrue(RackGrid.firstService(level, root, DockInterlock.SORT) != null, "Assembly is not selected");
        h.assertTrue(armed.extractItem(1, 1, false).isEmpty() && inv.getStackInSlot(1).getCount() == 1,
                "Unpowered assembly released stock");
        var belt = mount.at().relative(mount.side(), 2);
        var right = mount.side().getClockWise();
        var motor = belt.relative(right.getOpposite());
        var comparator = belt.relative(right);
        BeltConnectorItem.createBelts(level, belt, belt.relative(mount.side(), 3));
        BeltBlock.initBelt(level, belt);
        drive(level, motor, right);
        level.setBlockAndUpdate(comparator, Blocks.COMPARATOR.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, right));
        level.setBlockAndUpdate(comparator.relative(right), Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAfterDelay(40, () -> {
            var live = NativeAccess.link(outputPart, out.side());
            h.assertTrue(live != null && DockInterlock.permits(live), "Real belt or signal not ready");
            long before = part.rack().worked(mount.side());
            h.assertTrue(!armed.extractItem(1, 1, true).isEmpty() && inv.getStackInSlot(1).getCount() == 1
                    && part.rack().worked(mount.side()) == before, "Simulation moved stock or recovery head");
            var delivered = armed.extractItem(1, 1, false);
            h.assertTrue(delivered.getCount() == 1 && ItemStack.isSameItemSameComponents(delivered, filledCell())
                    && inv.getStackInSlot(1).isEmpty() && part.rack().worked(mount.side()) == before + 1, "Native delivery was not accounted once");
            h.assertTrue(armed.extractItem(1, 1, false).isEmpty() && part.rack().worked(mount.side()) == before + 1,
                    "Empty output duplicated a delivery");
            inv.setStackInSlot(1, filledCell());
            level.removeBlock(comparator.relative(right), false);
            h.runAfterDelay(10, () -> {
                h.assertTrue(armed.extractItem(1, 1, false).isEmpty() && inv.getStackInSlot(1).getCount() == 1,
                        "Isolated signal spent stock");
                level.setBlockAndUpdate(comparator.relative(right), Blocks.REDSTONE_BLOCK.defaultBlockState());
                level.removeBlock(motor, false);
                h.runAfterDelay(30, () -> {
                    h.assertTrue(armed.extractItem(1, 1, false).isEmpty() && inv.getStackInSlot(1).getCount() == 1
                            && part.rack().worked(mount.side()) == before + 1, "Stopped drive spent stock");
                    drive(level, motor, right);
                    h.runAfterDelay(40, () -> {
                        var restored = NativeAccess.link(outputPart, out.side());
                        h.assertTrue(restored != null && DockInterlock.permits(restored), "Equipment did not recover");
                        h.assertTrue(!armed.extractItem(1, 1, true).isEmpty(), "Restored equipment did not release hold");
                        var hammer = FormGameTest.hammer();
                        h.assertFalse(hammer.isEmpty(), "No forming hammer");
                        int prior = player.getInventory().countItem(assemblyItem);
                        use(level, player, mount, hammer);
                        h.assertTrue(player.getInventory().countItem(assemblyItem) == prior + 1,
                                "Assembly recovery was not singular");
                        h.assertTrue(armed.extractItem(1, 1, false).isEmpty() && inv.getStackInSlot(1).getCount() == 1,
                                "Removed assembly retained guarded transfer");
                        toggle(h, player, out, false);
                        h.assertTrue(armed.extractItem(1, 1, false).isEmpty(), "Armed handler survived release");
                        var standard = output(level, out);
                        h.assertTrue(standard != null, "Standard output disappeared");
                        var released = standard.extractItem(1, 1, false);
                        h.assertTrue(released.getCount() == 1 && ItemStack.isSameItemSameComponents(released, filledCell())
                                && inv.getStackInSlot(1).isEmpty() && standard.extractItem(1, 1, false).isEmpty(),
                                "Standard route failed or duplicated stock");
                        h.succeed();
                    });
                });
            });
        });
    }
}
