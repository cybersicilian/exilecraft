package com.cybersicilian.exile_core.food.husbandry.abattoir;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore07GameTest {
    private FitRestore07GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_restore_07", timeoutTicks = 100)
    public static void abattoirOutstandingCycleAndBinDeserialize(GameTestHelper h) {
        var level = h.getLevel();
        MultiblockPattern p = MultiblockTable.INSTANCE.get(Abattoir.ID)
                .map(d -> d.pattern()).orElseThrow(() -> new AssertionError("abattoir definition missing"));
        h.assertTrue(TestMultiblocks.canBuild(p), "abattoir frame blocks missing");
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer missing"));
        var b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            TestMultiblocks.build(level, p, controller);
            h.assertTrue(FormService.strike(level, controller.offset(-1, 0, 0),
                    h.makeMockPlayer(GameType.SURVIVAL), hammer) == FormService.Outcome.FORMED, "formation failed");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("master missing");
            var binPos = Abattoir.cell(master, Abattoir.BIN).orElseThrow(() -> new AssertionError("bin cell missing"));
            var binOwner = level.getBlockEntity(binPos);
            if (binOwner == null) throw new AssertionError("bin owner missing");
            var bin = Abattoir.bin(master, level);
            if (bin == null || bin.getSlots() == 0) throw new AssertionError("bin capability missing");
            h.assertTrue(bin.getStackInSlot(0).isEmpty(), "bin must start empty");
            h.assertTrue(bin.insertItem(0, new ItemStack(Items.COBBLESTONE, 7), false).isEmpty(), "bin rejected stock");
            long due = master.data().getLong(Abattoir.NEXT);
            int period = master.data().getInt(Abattoir.PERIOD);
            h.assertTrue(due > level.getGameTime() && period > 0, "no outstanding formed cycle");
            var savedMaster = master.saveWithoutMetadata(level.registryAccess());
            var savedBin = binOwner.saveWithoutMetadata(level.registryAccess());
            master.data().putLong(Abattoir.NEXT, 0);
            bin.extractItem(0, 7, false);
            for (int i = 0; i < 2; i++) {
                master.loadWithComponents(savedMaster, level.registryAccess());
                binOwner.loadWithComponents(savedBin, level.registryAccess());
                h.assertTrue(master.definition().equals(Abattoir.ID) && master.controllerPos().equals(controller), "owner identity changed");
                h.assertTrue(Abattoir.cell(master, Abattoir.BIN).orElseThrow().equals(binPos)
                        && level.getBlockEntity(binPos) == binOwner, "bin owner changed");
                h.assertTrue(master.data().getLong(Abattoir.NEXT) == due && master.data().getInt(Abattoir.PERIOD) == period,
                        "outstanding cycle changed on reload");
                var restored = Abattoir.bin(master, level);
                h.assertTrue(restored != null && restored.getStackInSlot(0).is(Items.COBBLESTONE)
                        && restored.getStackInSlot(0).getCount() == 7, "stock changed or duplicated on reload");
            }
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }
}
