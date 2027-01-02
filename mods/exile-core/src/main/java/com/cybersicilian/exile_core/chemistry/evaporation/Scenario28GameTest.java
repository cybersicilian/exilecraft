package com.cybersicilian.exile_core.chemistry.evaporation;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.work.Evaporation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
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
public final class Scenario28GameTest {
    private Scenario28GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "evaporation_tower", timeoutTicks = 100)
    public static void stageCountsBoilOnFormedTowers(GameTestHelper h) {
        var level = h.getLevel();
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer required"));
        int previous = 0;
        for (int height : Evaporation.HEIGHTS) {
            var id = EvaporationTower.id(height);
            MultiblockPattern p = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern())
                    .orElseThrow(() -> new AssertionError("missing tower " + id));
            var b = p.bounds(0);
            BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
            try {
                level.setBlockAndUpdate(controller, first(p.keys().get(p.controller())));
                for (var c : p.cells(0)) level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), first(p.keys().get(c.key())));
                BlockPos hearth = p.cells(0).stream().filter(c -> c.key() == 'H').findFirst()
                        .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).orElseThrow();
                level.setBlockAndUpdate(hearth, Blocks.MAGMA_BLOCK.defaultBlockState());
                BlockPos member = controller.offset(-1, 0, 0);
                h.assertTrue(FormService.strike(level, member, h.makeMockPlayer(GameType.SURVIVAL), hammer) == FormService.Outcome.FORMED, "tower formed " + height);
                h.assertTrue(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity, "master loaded " + height);
                var master = (FormedMasterBlockEntity) level.getBlockEntity(controller);
                h.assertTrue(level.getBlockEntity(member) != null, "formed member loaded " + height);
                IFluidHandler inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, controller, Direction.SOUTH);
                h.assertTrue(inlet != null, "inlet loaded " + height);
                int amount = Evaporation.SALT_MB;
                h.assertTrue(inlet.fill(new FluidStack(Brine.SOURCE.get(), amount), IFluidHandler.FluidAction.EXECUTE) == amount, "brine loaded " + height);
                int rate = EvaporationTower.rate(master);
                h.assertTrue(rate > previous && rate <= amount, "stage rate increases " + height);
                int before = EvaporationTower.brine(master);
                h.assertTrue(EvaporationTower.boil(master, level, 1) == rate && EvaporationTower.brine(master) == before - rate, "cycle debits its rate " + height);
                previous = rate;
            } finally {
                for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                        controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            }
        }
        h.succeed();
    }

    private static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(keys.get(0).value())).defaultBlockState();
    }
}
