package com.cybersicilian.exile_core.food.husbandry.parlour;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.cybersicilian.exile_core.food.FoodStacks;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Run save then resume in separate JVMs using a copy of a disposable GameTest world. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore12GameTest {
    private static final BlockPos C = new BlockPos(168, 74, 168);
    private static final String COW = "fitrestore12_cow";
    private static final String DAY = "fitrestore12_day";
    private FitRestore12GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitrestore12", timeoutTicks = 100)
    public static void parlourTwoBoots(GameTestHelper h) {
        String phase = System.getProperty("exile.test.phase", "");
        h.assertTrue(phase.equals("save") || phase.equals("resume"), "dedicated save or resume phase required");
        var level = h.getLevel();
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(C) > 1024, "fixture intersects template");
        level.setChunkForced(10, 10, true);
        level.getChunkAt(C);
        if (phase.equals("save")) {
            h.assertTrue(level.getBlockState(C).isAir(), "expected a fresh disposable world");
            var pattern = MultiblockTable.INSTANCE.get(MilkingParlour.ID).map(d -> d.pattern()).orElseThrow();
            h.assertTrue(TestMultiblocks.canBuild(pattern), "parlour frame providers required");
            var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                    .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
            TestMultiblocks.build(level, pattern, C);
            h.assertTrue(FormService.strike(level, C.offset(1, 0, 0), h.makeMockPlayer(GameType.SURVIVAL), hammer)
                    == FormService.Outcome.FORMED, "parlour must form");
            if (!(level.getBlockEntity(C) instanceof FormedMasterBlockEntity master)) throw new AssertionError("missing master");
            var rack = MilkingParlour.rack(master, level);
            h.assertTrue(rack != null, "rack required");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(rack, new ItemStack(Items.BUCKET, 2), false).isEmpty(), "two pails inserted");
            var cow = EntityType.COW.create(level);
            if (cow == null) throw new AssertionError("missing cow");
            var box = MilkingParlour.stalls(master);
            cow.moveTo(box.getCenter().x, box.minY, box.getCenter().z, 0f, 0f);
            cow.setNoAi(true);
            cow.setPersistenceRequired();
            h.assertTrue(level.addFreshEntity(cow), "cow spawned");
            Livestock.ate(cow);
            h.assertTrue(MilkingParlour.round(master, level, 1).milk() == 1, "initial milk");
            h.assertTrue(count(rack, Items.MILK_BUCKET) == 1 && count(rack, Items.BUCKET) == 1, "initial quantities");
            master.data().putUUID(COW, cow.getUUID());
            master.data().putLong(DAY, cow.getPersistentData().getLong(MilkingParlour.MILKED_DAY));
            master.changed();
            System.out.println("FITRESTORE12 save OK");
            h.succeed();
            return;
        }
        // Entity loading can trail chunk loading; do not substitute a freshly created cow.
        h.runAfterDelay(20, () -> {
            if (!(level.getBlockEntity(C) instanceof FormedMasterBlockEntity master)) throw new AssertionError("saved master missing");
            h.assertTrue(master.definition().equals(MilkingParlour.ID) && master.controllerPos().equals(C), "same parlour owner");
            h.assertTrue(master.data().hasUUID(COW), "saved cow identity missing");
            var entity = level.getEntity(master.data().getUUID(COW));
            h.assertTrue(entity instanceof Animal && entity.getUUID().equals(master.data().getUUID(COW)), "same cow reloaded");
            var cow = (Animal) entity;
            h.assertTrue(MilkingParlour.stalls(master).contains(cow.position()), "cow remains in owner's stalls");
            h.assertTrue(master.data().getLong(DAY) != 0 && cow.getPersistentData().getLong(MilkingParlour.MILKED_DAY) == master.data().getLong(DAY), "daily marker reloaded");
            var rack = MilkingParlour.rack(master, level);
            h.assertTrue(rack != null && count(rack, Items.MILK_BUCKET) == 1 && count(rack, Items.BUCKET) == 1, "rack quantities reloaded");
            h.assertTrue(master.data().getLong(DAY) == FoodStacks.today(level) + 1, "resume must occur on saved day");
            Livestock.ate(cow);
            h.assertTrue(MilkingParlour.round(master, level, 1).milk() == 0, "same cow cannot produce twice on the saved day");
            h.assertTrue(count(rack, Items.MILK_BUCKET) == 1 && count(rack, Items.BUCKET) == 1, "repeat leaves quantities unchanged");
            var next = EntityType.COW.create(level);
            if (next == null) throw new AssertionError("missing second cow");
            var box = MilkingParlour.stalls(master);
            next.moveTo(box.getCenter().x, box.minY, box.getCenter().z, 0f, 0f);
            next.setNoAi(true);
            h.assertTrue(level.addFreshEntity(next), "second cow spawned");
            Livestock.ate(next);
            h.assertTrue(MilkingParlour.round(master, level, 1).milk() == 1, "reloaded parlour operates");
            h.assertTrue(count(rack, Items.MILK_BUCKET) == 2 && count(rack, Items.BUCKET) == 0, "one more pail produced");
            h.assertTrue(MilkingParlour.round(master, level, 1).milk() == 0 && count(rack, Items.MILK_BUCKET) == 2, "post-reload result is idempotent");
            level.setChunkForced(10, 10, false);
            System.out.println("FITRESTORE12 resume OK");
            h.succeed();
        });
    }

    private static int count(IItemHandler rack, Item item) {
        int total = 0;
        for (int i = 0; i < rack.getSlots(); i++) if (rack.getStackInSlot(i).is(item)) total += rack.getStackInSlot(i).getCount();
        return total;
    }
}
