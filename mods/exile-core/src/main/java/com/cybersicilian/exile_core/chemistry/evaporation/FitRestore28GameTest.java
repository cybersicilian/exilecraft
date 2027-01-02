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
public final class FitRestore28GameTest {
    private FitRestore28GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "evaporation_tower", timeoutTicks = 100)
    public static void brineAndConcentrateDeserialize(GameTestHelper h) {
        var level = h.getLevel();
        var id = EvaporationTower.id(Evaporation.HEIGHTS[0]);
        var pattern = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern())
                .orElseThrow(() -> new AssertionError("tower definition required"));
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer required"));
        var b = pattern.bounds(0);
        var controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            level.setBlockAndUpdate(controller, first(pattern.keys().get(pattern.controller())));
            for (var c : pattern.cells(0))
                level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), first(pattern.keys().get(c.key())));
            var hearth = pattern.cells(0).stream().filter(c -> c.key() == 'H').findFirst()
                    .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).orElseThrow();
            level.setBlockAndUpdate(hearth, Blocks.MAGMA_BLOCK.defaultBlockState());
            h.assertTrue(FormService.strike(level, controller.offset(-1, 0, 0), h.makeMockPlayer(GameType.SURVIVAL), hammer)
                    == FormService.Outcome.FORMED, "tower must form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("formed master required");
            var inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, controller, Direction.SOUTH);
            if (inlet == null) throw new AssertionError("brine inlet required");
            int bucket = Evaporation.SALT_MB;
            h.assertTrue(inlet.fill(new FluidStack(Brine.SOURCE.get(), 4 * bucket), IFluidHandler.FluidAction.EXECUTE)
                    == 4 * bucket, "four buckets accepted");
            h.assertTrue(EvaporationTower.boil(master, level, 4 * bucket) == 4 * bucket, "four buckets boiled");
            h.assertTrue(inlet.fill(new FluidStack(Brine.SOURCE.get(), bucket), IFluidHandler.FluidAction.EXECUTE)
                    == bucket, "one bucket refilled");
            var salt = EvaporationTower.first(EvaporationTower.SALT, 1)
                    .orElseThrow(() -> new AssertionError("salt product required"));
            h.assertTrue(EvaporationTower.brine(master) == bucket && count(master, salt) == 4,
                    "one bucket and four salt remain before serialization");
            var saved = master.saveWithoutMetadata(level.registryAccess());
            var restored = new FormedMasterBlockEntity(controller, master.getBlockState());
            restored.setLevel(level);
            restored.loadWithComponents(saved, level.registryAccess());
            h.assertTrue(restored.definition().equals(id) && restored.controllerPos().equals(controller), "owner identity survives");
            h.assertTrue(EvaporationTower.brine(restored) == bucket && count(restored, salt) == 4,
                    "brine and concentrate survive deserialization");
            var once = restored.saveWithoutMetadata(level.registryAccess());
            restored.loadWithComponents(once, level.registryAccess());
            h.assertTrue(restored.definition().equals(id) && restored.controllerPos().equals(controller)
                    && EvaporationTower.brine(restored) == bucket && count(restored, salt) == 4,
                    "repeated deserialization preserves identity and quantities");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }

    private static int count(FormedMasterBlockEntity master, ItemStack kind) {
        return EvaporationTower.stock(master).table().stream().filter(i -> i.is(kind.getItem())).mapToInt(ItemStack::getCount).sum();
    }

    private static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(keys.get(0).value())).defaultBlockState();
    }
}
