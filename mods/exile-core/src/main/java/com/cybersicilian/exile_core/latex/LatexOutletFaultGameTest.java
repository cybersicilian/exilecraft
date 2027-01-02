package com.cybersicilian.exile_core.latex;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.List;
import java.util.Optional;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Checks the missing-output failure at the real retained outlet. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LatexOutletFaultGameTest {
    private LatexOutletFaultGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "latex_outlet_fault", timeoutTicks = 100)
    public static void missingSheetCannotReportAnAvailableOutlet(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(LatexWorks.ID).orElseThrow().pattern();
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
        var b = pattern.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            build(level, pattern, controller);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, controller.offset(0, 0, -1), player, hammer)
                    == FormService.Outcome.FORMED, "line must form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("missing master");
            var valid = LatexWorks.Spec.of(LatexWorks.ID);
            h.assertTrue(valid.sheet() != Items.AIR, "fixture requires registered sheet");
            h.assertTrue(LatexWorks.outletReady(master, level, valid), "empty retained outlet should accept sheet");
            var missing = new LatexWorks.Spec(valid.latex(), valid.perSheet(), valid.waterMb(), valid.dryTicks(),
                    Items.AIR, valid.fePerSheet(), valid.container());
            h.assertFalse(LatexWorks.outletReady(master, level, missing), "missing sheet must block, not look ready");
            h.assertTrue(LatexWorks.count(LatexWorks.items(master, level, LatexWorks.OUTPUT), valid.sheet()) == 0,
                    "outlet checks must not insert stock");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }

    private static boolean isOpen(List<BlockMatcher> ms) {
        for (BlockMatcher m : ms) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return true;
        return false;
    }

    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, state(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), state(pattern.keys().get(c.key())));
    }

    private static BlockState state(List<BlockMatcher> ms) {
        if (isOpen(ms)) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value())).orElse(Blocks.AIR).defaultBlockState();
    }
}
