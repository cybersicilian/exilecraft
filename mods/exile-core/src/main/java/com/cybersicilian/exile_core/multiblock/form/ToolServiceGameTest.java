package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Admission smoke tests only. Formed native machines and paid lines require a separate fixture. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ToolServiceGameTest {
    private ToolServiceGameTest() {}

    private static BlockEntity place(GameTestHelper h, String name, BlockPos pos, String type) {
        var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:" + name)).orElseThrow();
        h.setBlock(pos, block);
        var owner = h.getBlockEntity(pos);
        h.assertTrue(owner != null && owner.getClass().getName().equals(type), "Wrong native controller: " + name);
        return owner;
    }

    @GameTest(template = "empty", batch = "celestech_tool_admission")
    public static void unformedNativeControllersDoNotOfferWork(GameTestHelper h) {
        if (!ModList.get().isLoaded("celestech")) { h.succeed(); return; }
        var forge = place(h, "forge_core", new BlockPos(1, 1, 1), "com.crist.celestech.forja.ForjaBE");
        var mill = place(h, "magnetic_rolling_mill", new BlockPos(3, 1, 1), "com.crist.celestech.procesado.ProcesadoBE");
        var fabricator = place(h, "stellar_fabricator", new BlockPos(5, 1, 1), "com.crist.celestech.fabricador.FabricadorBE");
        for (var face : Direction.values()) {
            for (var role : new FrameSocket.Role[] {FrameSocket.Role.INPUT, FrameSocket.Role.OUTPUT, FrameSocket.Role.RECEIVER}) {
                h.assertFalse(ForgeCoreAccess.permits(forge, face, role), "Unformed forge offered " + role + " " + face);
                h.assertFalse(MagneticRollingMillAccess.permits(mill, face, role), "Unformed mill offered " + role + " " + face);
                h.assertFalse(StellarFabricatorAccess.permits(fabricator, face, role), "Unformed fabricator offered " + role + " " + face);
            }
            h.assertFalse(ForgeCoreAccess.permits(mill, face, FrameSocket.Role.PANEL), "Forge accepted mill");
            h.assertFalse(StellarFabricatorAccess.permits(forge, face, FrameSocket.Role.PANEL), "Fabricator accepted forge");
            h.assertFalse(MagneticRollingMillAccess.permits(fabricator, face, FrameSocket.Role.INPUT), "Mill accepted fabricator");
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "celestech_tool_admission")
    public static void forgeViewsRejectUnrelatedStock(GameTestHelper h) {
        if (!ModList.get().isLoaded("celestech")) { h.succeed(); return; }
        var raw = new ItemStackHandler(2);
        var stock = new ItemStack(Items.DIAMOND, 3);
        var coreInput = ForgeCoreAccess.items(raw, true, Direction.NORTH);
        var cellInput = ForgeCoreAccess.items(raw, true, Direction.EAST);
        var output = ForgeCoreAccess.items(raw, false, Direction.EAST);
        h.assertTrue(coreInput.getSlots() == 2 && cellInput.getSlots() == 2, "Forge types unavailable");
        h.assertTrue(coreInput.insertItem(0, stock.copy(), false).getCount() == 3, "Unrelated core accepted");
        h.assertTrue(cellInput.insertItem(1, stock.copy(), false).getCount() == 3, "Unrelated cell accepted");
        raw.setStackInSlot(1, stock.copy());
        h.assertTrue(output.extractItem(1, 3, false).isEmpty(), "Unfilled unrelated stock extracted");
        h.assertTrue(raw.getStackInSlot(1).getCount() == 3, "Refused extraction changed stock");
        h.assertTrue(coreInput.extractItem(0, 1, false).isEmpty(), "Input view extracted stock");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "celestech_tool_admission")
    public static void removedOwnersCannotAuthorize(GameTestHelper h) {
        if (!ModList.get().isLoaded("celestech")) { h.succeed(); return; }
        var forge = place(h, "forge_core", new BlockPos(1, 1, 1), "com.crist.celestech.forja.ForjaBE");
        var mill = place(h, "magnetic_rolling_mill", new BlockPos(3, 1, 1), "com.crist.celestech.procesado.ProcesadoBE");
        var fabricator = place(h, "stellar_fabricator", new BlockPos(5, 1, 1), "com.crist.celestech.fabricador.FabricadorBE");
        h.getLevel().removeBlock(forge.getBlockPos(), false);
        h.getLevel().removeBlock(mill.getBlockPos(), false);
        h.getLevel().removeBlock(fabricator.getBlockPos(), false);
        for (var face : Direction.values()) {
            h.assertFalse(ForgeCoreAccess.permits(forge, face, FrameSocket.Role.PANEL), "Removed forge authorized panel");
            h.assertFalse(MagneticRollingMillAccess.permits(mill, face, FrameSocket.Role.INPUT), "Removed mill authorized input");
            h.assertFalse(StellarFabricatorAccess.permits(fabricator, face, FrameSocket.Role.PANEL), "Removed fabricator authorized panel");
        }
        h.succeed();
    }
}
