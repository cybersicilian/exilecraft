package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.compat.oritech.PackageAssembly;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.repackager.PackageRepackageHelper;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;

/** Use Create's real repacker, including its mixin, and persist each physical package before accepting it. */
public final class AssemblyOrderChecks extends PackageRepackageHelper {
    public static void run(GameTestHelper h) {
        var level = h.getLevel();
        var repacker = new AssemblyOrderChecks();
        var random = RandomSource.create(700);
        boolean square = false;
        for (var holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!GridShapedRecipe.expanded(holder.value()) || holder.value().isIncomplete()) continue;
            var recipe = (GridShapedRecipe) holder.value();
            var stock = new InventorySummary();
            for (var part : recipe.getIngredients()) if (!part.isEmpty()) stock.add(part.getItems()[0], 1);
            var cells = AssemblyOrders.arrange(recipe, stock.getStacks(), true);
            h.assertTrue(cells.size() == recipe.getWidth() * recipe.getHeight(), "Wrong order size " + holder.id());
            var order = PackageOrderWithCrafts.singleRecipe(cells);
            var boxes = repacker.repackBasedOnRecipes(stock, order, "", random);
            h.assertTrue(boxes.size() == 1 && boxes.getFirst().count == 1, "Wrong package count " + holder.id());
            var box = boxes.getFirst().stack;
            var saved = ItemStack.parse(level.registryAccess(), box.save(level.registryAccess())).orElseThrow();
            var batch = AssemblyOrders.unpack(level, saved);
            h.assertTrue(batch != null && batch.hand().id().equals(holder.id())
                    && ItemStack.matches(batch.output(), recipe.getResultItem(level.registryAccess())), "Lost parts " + holder.id());
            h.assertTrue(stock.getStacks().stream().allMatch(s -> s.count == 0), "Uncharged stock");
            if (cells.size() == 9) continue;
            var first = cells.stream().filter(c -> !c.stack.isEmpty()).findFirst().orElseThrow().stack;
            stock.add(first, 1);
            h.assertTrue(repacker.repackBasedOnRecipes(stock, order, "", random).isEmpty()
                    && stock.getCountOf(first) == 1, "Partial order drained stock " + holder.id());
            var shortBox = PackageItem.containing(List.of(first));
            PackageItem.addOrderContext(shortBox, order);
            h.assertTrue(AssemblyOrders.unpack(level, shortBox) == null, "Trusted label over contents");
            var excess = PackageItem.getContents(saved);
            for (int i = 0; i < excess.getSlots(); i++) {
                var stack = excess.getStackInSlot(i);
                if (stack.isEmpty() || stack.getCount() >= stack.getMaxStackSize()) continue;
                stack.grow(1);
                var overpaid = PackageItem.containing(excess);
                PackageItem.addOrderContext(overpaid, order);
                h.assertTrue(AssemblyOrders.unpack(level, overpaid) == null, "Accepted surplus ingredients");
                break;
            }
            if (!square && cells.size() == 36 && ModList.get().isLoaded("oritech")) {
                var at = new BlockPos(1, 2, 1);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("oritech:assembler_block")));
                var machine = h.getBlockEntity(at);
                var owner = UUID.randomUUID();
                machine.setData(CompatAttachments.MACHINE_OWNER, owner);
                var job = PackageAssembly.resolve(level, saved, null);
                if (!Patterns.knows(level.getServer(), owner, holder.id())) {
                    h.assertTrue(job.ready(machine, ItemStack.EMPTY) == null, "Unlearned Oritech order");
                    Patterns.learn(level.getServer(), owner, holder.id());
                }
                h.assertTrue(job.ready(machine, ItemStack.EMPTY) != null
                        && PackageAssembly.resolve(level, saved, job) == job
                        && PackageAssembly.resolve(level, shortBox, job) == null, "Oritech order cache");
                nativeBatch(h, machine, saved, shortBox, batch);
                square = true;
            }
        }
        if (ModList.get().isLoaded("oritech")) h.assertTrue(square, "No complete 6×6 order");
        h.succeed();
    }

    /** Exercise the installed recipe lookup and debit. Power and multiblock operation use the combined play check. */
    @SuppressWarnings("unchecked")
    private static void nativeBatch(GameTestHelper h, BlockEntity machine, ItemStack box, ItemStack shortBox,
                                    AssemblyOrders.Batch batch) {
        try {
            Class<?> base = Class.forName("rearth.oritech.block.base.entity.MachineBlockEntity");
            var inputs = base.getDeclaredMethod("getInputView");
            var outputs = base.getDeclaredMethod("getOutputView");
            var lookup = base.getDeclaredMethod("getRecipe");
            var finish = base.getDeclaredMethod("craftItem", Class.forName("rearth.oritech.init.recipes.OritechRecipe"),
                    List.class, List.class);
            inputs.setAccessible(true);
            outputs.setAccessible(true);
            lookup.setAccessible(true);
            finish.setAccessible(true);
            var in = (List<ItemStack>) inputs.invoke(machine);
            var out = (List<ItemStack>) outputs.invoke(machine);
            in.set(0, shortBox.copy());
            h.assertTrue(((Optional<?>) lookup.invoke(machine)).isEmpty() && ItemStack.matches(shortBox, in.getFirst()),
                    "Assembler took an incomplete parcel");
            in.set(0, box.copy());
            var chosen = (RecipeHolder<?>) ((Optional<?>) lookup.invoke(machine)).orElseThrow();
            h.assertTrue(chosen.id().equals(batch.hand().id()), "Lost hand pattern");
            finish.invoke(machine, chosen.value(), out, in);
            h.assertTrue(in.getFirst().isEmpty() && ItemStack.matches(out.getFirst(), batch.output()), "Wrong native batch");
        } catch (ReflectiveOperationException e) {
            h.fail("Oritech assembler API changed: " + e);
        }
    }
}
