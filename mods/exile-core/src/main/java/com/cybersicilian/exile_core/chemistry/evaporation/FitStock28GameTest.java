package com.cybersicilian.exile_core.chemistry.evaporation;

import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.work.Evaporation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock28GameTest {
    private FitStock28GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "evaporation_tower", timeoutTicks = 100)
    public static void removedBrineCannotAdvanceBlockedTower(GameTestHelper h) {
        var level = h.getLevel();
        var id = EvaporationTower.id(Evaporation.HEIGHTS[0]);
        MultiblockPattern p = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern())
                .orElseThrow(() -> new AssertionError("tower definition required"));
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer required"));
        h.assertTrue(EvaporationTower.first(EvaporationTower.SALT, 1).isPresent(), "salt product required");
        var b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            level.setBlockAndUpdate(controller, first(p.keys().get(p.controller())));
            for (var c : p.cells(0)) level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), first(p.keys().get(c.key())));
            BlockPos hearth = p.cells(0).stream().filter(c -> c.key() == 'H').findFirst()
                    .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).orElseThrow();
            level.setBlockAndUpdate(hearth, Blocks.MAGMA_BLOCK.defaultBlockState());
            h.assertTrue(FormService.strike(level, controller.offset(-1, 0, 0), h.makeMockPlayer(GameType.SURVIVAL), hammer)
                    == FormService.Outcome.FORMED, "tower formed");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("master required");
            IFluidHandler inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, controller, Direction.SOUTH);
            h.assertTrue(inlet != null, "inlet required");
            int amount = Evaporation.SALT_MB;
            h.assertTrue(inlet.fill(new FluidStack(Brine.SOURCE.get(), amount), IFluidHandler.FluidAction.EXECUTE) == amount, "brine loaded");
            h.assertTrue(EvaporationTower.rate(master) > 0, "passive hearth heats tower");
            var full = FormedStock.empty(EvaporationTower.OUTLET_SLOTS);
            for (int i = 0; i < EvaporationTower.OUTLET_SLOTS; i++) full.lay(FormGameTest.fullStack(Blocks.STONE));
            EvaporationTower.save(master, full);
            master.data().putInt(EvaporationTower.BOILED, Evaporation.SALT_MB - 1);
            h.assertTrue(TowerPanel.state(master).kind() == MachinePanel.Kind.BLOCKED, "next concentrate blocked");
            h.assertTrue(EvaporationTower.boil(master, level, 1) == 0 && EvaporationTower.brine(master) == amount, "blocked cycle holds brine");
            h.assertTrue(inlet.drain(amount, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "inlet denies external drain");
            FluidStack removed = FormedFluidFaces.Tank.use(master, EvaporationTower.BRINE, amount);
            h.assertTrue(removed.is(Brine.SOURCE.get()) && removed.getAmount() == amount && EvaporationTower.brine(master) == 0, "all actual brine withdrawn");
            h.assertTrue(TowerPanel.state(master).kind() == MachinePanel.Kind.STARVED, "empty inlet holds tower");
            var before = master.data().copy();
            h.assertTrue(EvaporationTower.boil(master, level, 3) == 0, "empty tower cannot advance");
            h.assertTrue(master.data().equals(before), "empty attempt changes no stock, output, work or stored state");
            h.assertTrue(EvaporationTower.brine(master) == 0 && removed.getAmount() == amount, "withdrawn brine conserved");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }

    private static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(keys.get(0).value())).defaultBlockState();
    }
}
