package com.cybersicilian.exile_core.food.husbandry.parlour;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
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
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** A removed vessel must not consume the fed animal's daily opportunity. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario12GameTest {
    private Scenario12GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "milking_parlour", timeoutTicks = 100)
    public static void vesselRemovalAndReturn(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(MilkingParlour.ID).map(d -> d.pattern());
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        h.assertTrue(pattern.isPresent() && hammer.isPresent(), "parlour definition and hammer required");
        var p = pattern.orElseThrow();
        h.assertTrue(TestMultiblocks.canBuild(p), "parlour frame providers required");
        var b = p.bounds(0);
        var controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        Animal cow = null;
        try {
            TestMultiblocks.build(level, p, controller);
            h.assertTrue(FormService.strike(level, controller.offset(1, 0, 0), h.makeMockPlayer(GameType.SURVIVAL), hammer.orElseThrow())
                    == FormService.Outcome.FORMED, "parlour forms");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("missing master");
            var rack = MilkingParlour.rack(master, level);
            h.assertTrue(rack != null, "loaded rack required");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(rack, new ItemStack(Items.BUCKET), false).isEmpty(), "vessel inserted");
            int slot = -1;
            for (int i = 0; i < rack.getSlots(); i++) if (rack.getStackInSlot(i).is(Items.BUCKET)) { slot = i; break; }
            h.assertTrue(slot >= 0, "vessel present before removal");
            h.assertTrue(rack.extractItem(slot, 1, false).is(Items.BUCKET), "vessel removed");
            var box = MilkingParlour.stalls(master);
            cow = EntityType.COW.create(level);
            if (cow == null) throw new AssertionError("missing cow");
            cow.moveTo(box.getCenter().x, box.minY, box.getCenter().z, 0f, 0f);
            cow.setNoAi(true);
            h.assertTrue(level.addFreshEntity(cow), "cow spawn failed");
            Livestock.ate(cow);
            h.assertTrue(MilkingParlour.round(master, level, 1).milk() == 0, "no vessel means no milk");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(rack, new ItemStack(Items.BUCKET), false).isEmpty(), "vessel returned");
            h.assertTrue(MilkingParlour.round(master, level, 1).milk() == 1, "same fed cow yields after vessel return");
            int milk = 0;
            for (int i = 0; i < rack.getSlots(); i++) if (rack.getStackInSlot(i).is(Items.MILK_BUCKET)) milk += rack.getStackInSlot(i).getCount();
            h.assertTrue(milk == 1, "filled vessel is in the rack");
            h.assertTrue(MilkingParlour.round(master, level, 1).milk() == 0, "same cow must not yield twice today");
            h.succeed();
        } finally {
            if (cow != null) cow.discard();
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 2))) level.removeBlock(q, false);
        }
    }
}
