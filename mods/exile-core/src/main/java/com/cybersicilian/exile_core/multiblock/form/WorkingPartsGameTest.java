package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.dressing.SifterMesh;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Uses the loaded definitions, inventory, hammer tag and real master save format. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WorkingPartsGameTest {
    private WorkingPartsGameTest() {}

    @GameTest(template = "empty", batch = "working_parts", timeoutTicks = 200)
    public static void meshSetsRecovery(GameTestHelper h) {
        var id = ResourceLocation.parse("exile_core:gravel_riddle");
        var level = h.getLevel();
        for (var grade : SifterMesh.values()) {
            var block = BuiltInRegistries.BLOCK.getOptional(grade.id).orElseThrow();
            var frame = FormGameTest.build(h, id, FormGameTest.hammer());
            try {
                h.setBlock(frame.controller(), block);
                var at = h.absolutePos(frame.controller());
                var outcome = FormGameTest.strikeAt(h, frame.controller(), frame.hammer());
                h.assertTrue(outcome == FormService.Outcome.FORMED, grade + " failed to form");
                var master = (FormedMasterBlockEntity)level.getBlockEntity(at);
                var job = (HandProcess) FormBehaviours.of(id).orElseThrow();
                var port = job.ports(master);
                var bed = port.read().get();
                bed.load(new ItemStack(Items.GRAVEL, 6), 64);
                port.save().accept(bed);
                job.work(master, level);
                job.work(master, level);
                var spent = port.read().get();
                h.assertTrue(spent.count() == 3 && spent.table().size() == 1
                        && ItemStack.matches(spent.table().getFirst(), new ItemStack(Items.FLINT)), grade + " wrong catch");
                h.assertTrue(master.data().getInt("stroke_period") == grade.ticks, grade + " wrong timing");
                var side = frame.placed().keySet().stream().filter(p -> !p.equals(frame.controller()))
                        .filter(p -> h.getBlockState(p).is(FormRegistry.PART.get())).findFirst().orElseThrow();
                level.destroyBlock(h.absolutePos(side), true);
                h.assertBlockPresent(block, frame.controller());
            } finally {
                FormGameTest.clear(h, frame);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "working_parts", timeoutTicks = 300)
    public static void eachFittingHasACraftAndReturns(GameTestHelper h) {
        var level = h.getLevel();
        boolean pack = ModList.get().isLoaded("exile_tinkers") && ModList.get().isLoaded("create")
                && ModList.get().isLoaded("exile_frontier");
        var stone = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("exile_tinkers:loose_stone"));
        ItemStack tool = stone.map(ItemStack::new).orElseGet(FormGameTest::hammer);
        if (pack) h.assertTrue(stone.isPresent() && tool.is(FormRegistry.FORMING_HAMMERS), "missing starting hammer");
        var registered = new HashSet<String>();
        var tested = new HashSet<String>();
        for (var entry : FormTable.INSTANCE.all().entrySet()) {
            var id = entry.getKey();
            if (!id.getNamespace().equals(ExileCore.MODID)) continue;
            var def = MultiblockTable.INSTANCE.get(id).orElseThrow();
            var pattern = def.pattern();
            var options = pattern.keys().get(pattern.controller());
            if (options == null || options.isEmpty() || options.getFirst().kind() != BlockMatcher.Kind.EXACT) continue;
            var socket = ResourceLocation.parse(options.getFirst().value());
            String name = socket.getPath();
            if (!socket.getNamespace().equals(ExileCore.MODID) || !WorkingParts.NAMES.contains(name)) continue;
            // When variants exist, use the primary plan. Some Works only have a full layout.
            var family = entry.getValue().group();
            if (!family.isBlank() && !id.getPath().equals(family)
                    && FormTable.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), family)).isPresent())
                continue;
            if (!registered.add(name)) continue;
            var block = BuiltInRegistries.BLOCK.getOptional(socket).orElseThrow();
            var item = BuiltInRegistries.ITEM.getOptional(socket).orElseThrow();
            h.assertTrue(block.asItem() == item, id + " part is not placeable");
            int act = def.act();
            String bench = act == 0 ? "crafting_stump" : act < 5 ? "workbench" : "engineering_bench";
            var key = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "working_part/" + bench + "/" + name);
            var rule = RecipeSkills.INSTANCE.rule(key);
            h.assertTrue(rule != null && !rule.hard() && rule.level() > 0, key + " should train a skill with soft reach");
            if (pack) {
                var recipe = level.getRecipeManager().byKey(key).orElseThrow(() -> new AssertionError("missing " + key));
                var result = recipe.value().getResultItem(level.registryAccess());
                h.assertTrue(result.is(item) && result.getCount() == 1, key + " wrong result");
            }
            if (!FormGameTest.placeable(id) || tool.isEmpty()) continue;
            var f = FormGameTest.build(h, id, tool.copy());
            try {
                var at = h.absolutePos(f.controller());
                h.setBlock(f.controller(), Blocks.STONE);
                h.assertTrue(FormGameTest.strikeAt(h, f.struck(), tool) != FormService.Outcome.FORMED,
                        id + " accepts a wrong controller");
                h.assertBlockNotPresent(FormRegistry.MASTER.get(), f.controller());
                h.setBlock(f.controller(), block);
                h.assertTrue(FormGameTest.strikeAt(h, f.controller(), new ItemStack(Items.STICK)) != FormService.Outcome.FORMED,
                        id + " accepted a stick");
                h.assertTrue(FormGameTest.strikeAt(h, f.controller(), tool) == FormService.Outcome.FORMED,
                        id + " failed to form with the fitting");
                var master = (FormedMasterBlockEntity)level.getBlockEntity(at);
                h.assertTrue(master != null && master.definition().equals(id), id + " wrong machine");
                var saved = master.saveWithId(level.registryAccess());
                var copy = new FormedMasterBlockEntity(at, master.getBlockState());
                copy.loadWithComponents(saved, level.registryAccess());
                h.assertTrue(copy.originals().equals(master.originals()) && copy.originalAt(BlockPos.ZERO).is(block),
                        id + " lost original stock on save and load");
                if (name.equals("riddle_mesh")) {
                    var legacy = saved.copy();
                    for (var old : legacy.getList("originals", Tag.TAG_COMPOUND)) {
                        var cell = (net.minecraft.nbt.CompoundTag)old;
                        if (cell.getLong("at") == BlockPos.ZERO.asLong())
                            cell.put("state", FormedParts.writeState(Blocks.GRAVEL.defaultBlockState()));
                    }
                    copy.loadWithComponents(legacy, level.registryAccess());
                    h.assertTrue(copy.definition().equals(id) && copy.originalAt(BlockPos.ZERO).is(Blocks.GRAVEL),
                            "loading an old riddle should retain the old gravel");
                }
                // The four Works must be struck at the controller. Dismantle at a *different*
                // occupied part so the controller should be restored, not dropped, in every layout.
                var release = f.placed().keySet().stream().filter(p -> !p.equals(f.controller()))
                        .filter(p -> h.getBlockState(p).is(FormRegistry.PART.get())).findFirst()
                        .orElseThrow(() -> new AssertionError(id + " missing a removable frame member"));
                h.assertTrue(level.destroyBlock(h.absolutePos(release), true), id + " failed to dismantle");
                h.assertBlockPresent(block, f.controller());
                int extra = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3)).stream()
                        .map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
                h.assertTrue(extra == 0, id + " duplicated its working part");
                level.destroyBlock(at, true);
                int loose = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3)).stream()
                        .map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
                h.assertTrue(loose == 1, id + " should return exactly one loose fitting");
                tested.add(name);
            } finally {
                FormGameTest.clear(h, f);
            }
        }
        var missing = new HashSet<>(WorkingParts.NAMES);
        missing.removeAll(registered);
        h.assertTrue(missing.isEmpty(), "fittings without plans " + missing);
        if (pack) {
            registered.removeAll(tested);
            h.assertTrue(registered.isEmpty(), "missing pack coverage " + registered);
        }
        h.succeed();
    }
}
