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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock07GameTest {
    private FitStock07GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitstock07_remove_input", timeoutTicks = 100)
    public static void withdrawBlockedStockBeforeWork(GameTestHelper h) {
        var level = h.getLevel();
        MultiblockPattern p = MultiblockTable.INSTANCE.get(Abattoir.ID)
                .map(d -> d.pattern()).orElseThrow(() -> new AssertionError("abattoir definition missing"));
        h.assertTrue(TestMultiblocks.canBuild(p), "abattoir frame blocks missing");
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer missing"));
        var b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        Animal cow = null;
        try {
            TestMultiblocks.build(level, p, controller);
            h.assertTrue(FormService.strike(level, controller.offset(-1, 0, 0),
                    h.makeMockPlayer(GameType.SURVIVAL), hammer) == FormService.Outcome.FORMED, "formation failed");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("master missing");
            var bin = Abattoir.bin(master, level);
            if (bin == null) throw new AssertionError("physical bin missing");
            h.assertTrue(bin.getSlots() > 0, "bin has no slots");
            for (int i = 0; i < bin.getSlots(); i++) {
                h.assertTrue(bin.getStackInSlot(i).isEmpty(), "fixture bin must start empty");
                bin.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false);
                h.assertTrue(!bin.getStackInSlot(i).isEmpty(), "could not fill bin slot");
            }
            h.assertFalse(Abattoir.hasRoom(bin), "bin must be full");
            var floor = Abattoir.floor(master);
            cow = EntityType.COW.create(level);
            if (cow == null) throw new AssertionError("cow missing");
            cow.setNoAi(true);
            cow.moveTo(floor.getCenter().x, floor.minY, floor.getCenter().z, 0, 0);
            h.assertTrue(level.addFreshEntity(cow), "cow spawn failed");
            h.assertTrue(Abattoir.stock(master, level).size() == 1 && Abattoir.stock(master, level).contains(cow), "expected one eligible animal");
            var blocked = Abattoir.kill(master, level, 1, 0);
            h.assertTrue(blocked.step() == Abattoir.Step.BIN_FULL && blocked.carcasses() == 0 && blocked.items() == 0, "full bin did not block work");
            h.assertTrue(cow.isAlive() && Abattoir.stock(master, level).size() == 1 && Abattoir.stock(master, level).contains(cow), "blocked work changed stock");
            for (int i = 0; i < bin.getSlots(); i++)
                h.assertTrue(bin.getStackInSlot(i).is(Items.COBBLESTONE) && bin.getStackInSlot(i).getCount() == 64, "blocked work changed bin");
            cow.moveTo(floor.maxX + 2.0, floor.minY, floor.getCenter().z, 0, 0);
            h.assertTrue(cow.isAlive() && Abattoir.takes(cow), "withdrawn animal must remain eligible and alive");
            h.assertTrue(Abattoir.stock(master, level).isEmpty(), "withdrawal did not remove stock");
            for (int i = 0; i < bin.getSlots(); i++) {
                ItemStack removed = bin.extractItem(i, 64, false);
                h.assertTrue(removed.is(Items.COBBLESTONE) && removed.getCount() == 64, "blocker changed before withdrawal");
                h.assertTrue(bin.getStackInSlot(i).isEmpty(), "bin did not reopen");
            }
            var withoutStock = Abattoir.kill(master, level, 1, 0);
            h.assertTrue(withoutStock.step() == Abattoir.Step.NO_STOCK && withoutStock.carcasses() == 0
                    && withoutStock.items() == 0, "work fabricated output without stock");
            h.assertTrue(cow.isAlive() && Abattoir.takes(cow) && Abattoir.stock(master, level).isEmpty(),
                    "work changed withdrawn stock");
            for (int i = 0; i < bin.getSlots(); i++)
                h.assertTrue(bin.getStackInSlot(i).isEmpty(), "work fabricated bin output");
            h.succeed();
        } finally {
            if (cow != null) cow.discard();
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }
}
