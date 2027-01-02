package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Source-contract and drawing checks only. Native transfer cases require a real formed fixture. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GasServiceGameTest {
    private GasServiceGameTest() {}

    @GameTest(template = "empty", batch = "gas_service")
    public static void pinnedGetterSignatures(GameTestHelper h) throws ReflectiveOperationException {
        h.assertTrue(ModList.get().isLoaded("celestech"), "pinned CelesTech required");
        var cryo = Class.forName("com.crist.celestech.criogenia.CriogenizadorBE");
        var centrifuge = Class.forName("com.crist.celestech.criogenia.CentrifugadoraBE");
        var base = Class.forName("com.crist.celestech.criogenia.MaquinaFluidosBE");
        var processor = Class.forName("com.crist.celestech.procesado.ProcesadoBE");
        h.assertTrue(cryo.getMethod("tanques").getReturnType() == FluidTank[].class, "cryo tanks signature");
        h.assertTrue(centrifuge.getMethod("tanques").getReturnType() == FluidTank[].class, "centrifuge tanks signature");
        h.assertTrue(base.getMethod("fluidos").getReturnType() == IFluidHandler.class, "fluid machine signature");
        h.assertTrue(base.getMethod("energia").getReturnType() == IEnergyStorage.class, "energy signature");
        h.assertTrue(processor.getMethod("fluidos").getReturnType() == IFluidHandler.class, "processor fluids signature");
        h.assertTrue(processor.getMethod("items").getReturnType() == IItemHandler.class, "processor items signature");
        h.assertTrue(processor.getMethod("energia").getReturnType() == IEnergyStorage.class, "processor energy signature");
        h.assertTrue(processor.getDeclaredMethod("tanqueDeGas", FluidStack.class).getReturnType() == FluidTank.class,
                "processor gas lookup signature");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "gas_service")
    public static void declaredSocketSites(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("celestech"), "pinned CelesTech required");
        for (var name : new String[]{"cryogenizer", "gas_centrifuge", "pem_electrolyzer", "plasma_arc_furnace"}) {
            var layout = NativeFrames.get("celestech:" + name + "/" + name + "/horizontal/0");
            h.assertTrue(layout != null, "missing drawing " + name);
            if (name.equals("pem_electrolyzer")) {
                allowed(h, layout, new BlockPos(2, -1, -1), Direction.NORTH, Role.FLUID);
                allowed(h, layout, new BlockPos(1, -1, -1), Direction.NORTH, Role.DRAIN);
                allowed(h, layout, new BlockPos(2, -1, 0), Direction.EAST, Role.RECEIVER);
            } else if (name.equals("plasma_arc_furnace")) {
                allowed(h, layout, new BlockPos(-1, -1, -1), Direction.NORTH, Role.FLUID);
                allowed(h, layout, new BlockPos(1, -1, -1), Direction.NORTH, Role.INPUT);
                allowed(h, layout, new BlockPos(1, -1, 0), Direction.EAST, Role.OUTPUT);
                allowed(h, layout, new BlockPos(1, 0, 1), Direction.EAST, Role.RECEIVER);
            } else {
                allowed(h, layout, new BlockPos(1, -1, -1), Direction.NORTH, Role.FLUID);
                allowed(h, layout, new BlockPos(-1, -1, -1), Direction.NORTH, Role.DRAIN);
                allowed(h, layout, new BlockPos(1, -1, 0), Direction.EAST, Role.RECEIVER);
            }
        }
        h.succeed();
    }

    private static void allowed(GameTestHelper h, NativeFrames.Layout layout, BlockPos offset, Direction side, Role role) {
        h.assertTrue(layout.frames().contains(offset) && layout.allows(offset, side, role),
                "missing frame face " + layout.key() + " " + offset + " " + side + " " + role);
    }
}
