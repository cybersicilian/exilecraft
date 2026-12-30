package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.ToolShapelessRecipe;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler.GroupedItems;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.createmod.catnip.math.Pointing;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Check the final manager, after addon injection, substitutions and duplicate removal. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WorkshopStockGameTest {
    private WorkshopStockGameTest() {}

    private static ItemStack item(String id) {
        if (id.isEmpty()) return ItemStack.EMPTY;
        var key = ResourceLocation.parse(id);
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(key).orElseThrow(
                () -> new IllegalStateException("Missing workshop item " + id)));
    }

    private static void expect(GameTestHelper h, ItemStack stack, String id, int count) {
        h.assertTrue(stack.is(item(id).getItem()) && stack.getCount() == count,
                "Expected " + count + " " + id + ", got " + stack);
    }

    private static void grid(GameTestHelper h, int width, String id, int count, String... parts) {
        var level = h.getLevel();
        var input = CraftingInput.of(width, parts.length / width,
                Arrays.stream(parts).map(WorkshopStockGameTest::item).toList());
        var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        if (count == 0) {
            for (var recipe : matches)
                h.assertTrue(!recipe.value().getResultItem(level.registryAccess()).is(item(id).getItem()),
                        "Unpaid " + id + " from " + recipe.id());
            return;
        }
        h.assertTrue(matches.size() == 1, "Expected one route for " + id + ", got " + matches);
        var recipe = matches.getFirst().value();
        expect(h, recipe.assemble(input, level.registryAccess()), id, count);
        if (recipe instanceof ToolShapelessRecipe) {
            var remaining = recipe.getRemainingItems(input);
            int returned = 0;
            for (int i = 0; i < input.size(); i++) {
                var stack = input.getItem(i);
                if (!stack.is(ToolShapelessRecipe.TOOLS)) continue;
                var tool = remaining.get(i);
                h.assertTrue(tool.is(stack.getItem()) && tool.getCount() == 1, "Lost or copied tool " + stack);
                if (stack.isDamageableItem() && stack.getMaxDamage() > 1)
                    h.assertTrue(tool.getDamageValue() == stack.getDamageValue() + 1, "Expected one use of " + stack);
                returned++;
            }
            h.assertTrue(returned == 1, "Expected one reusable tool for " + id);
        }
    }

    @GameTest(template = "empty")
    public static void handToolsAndPoweredStockAgree(GameTestHelper h) {
        var mods = ModList.get();
        if (!mods.isLoaded("exile_tinkers") || !mods.isLoaded("exile_wilderness")
                || !mods.isLoaded("create") || !mods.isLoaded("createaddition") || !mods.isLoaded("satiscraftory")) {
            ExileCore.LOGGER.warn("Workshop stock GameTest skipped without the full workshop pack");
            h.succeed();
            return;
        }
        String file = "exile_tinkers:file", rod = "createaddition:iron_rod", screws = "satiscraftory:screws";
        String iron = "minecraft:iron_ingot", sheet = "create:iron_sheet", copper = "create:copper_sheet";
        String cutters = "exile_tinkers:wire_cutters", wire = "createaddition:copper_wire";
        var level = h.getLevel();
        grid(h, 2, "exile_core:wooden_peg", 2, "minecraft:stick", "exile_tinkers:saw");
        grid(h, 2, rod, 1, iron, file);
        grid(h, 1, rod, 0, iron, iron);
        grid(h, 2, wire, 1, copper, cutters);
        grid(h, 1, screws, 0, rod);
        grid(h, 2, screws, 0, "minecraft:stick", file);
        grid(h, 2, screws, 2, rod, file);
        grid(h, 2, screws, 2, "exile_core:tin_rod", file);
        grid(h, 3, "exile_core:iron_gear", 0, "", sheet, "", sheet, rod, sheet, "", sheet, "");
        grid(h, 3, "exile_core:iron_gear", 1, sheet, sheet, sheet, sheet, rod, "exile_tinkers:soft_mallet");
        grid(h, 1, "create:chute", 0, sheet, screws, sheet);
        grid(h, 2, "create:chute", 4, sheet, sheet, screws, "exile_tinkers:screwdriver");
        grid(h, 3, "minecraft:hopper", 1, sheet, "", sheet, iron, "exile_core:oak_chest", iron, "", sheet, "");
        expect(h, MetalStock.rolled(level, item(iron)), rod, 2);
        expect(h, MetalStock.rolled(level, item(copper)), wire, 2);
        expect(h, MetalStock.filed(item(rod)), screws, 4);
        if (mods.isLoaded("immersiveengineering")) {
            grid(h, 2, wire, 1, copper, "immersiveengineering:wirecutter");
            grid(h, 2, screws, 2, "immersiveengineering:stick_iron", file);
            grid(h, 1, "immersiveengineering:stick_netherite", 0, "minecraft:netherite_ingot", "minecraft:netherite_ingot");
            if (mods.isLoaded("chemlib"))
                expect(h, MetalStock.rolled(level, item("chemlib:aluminum_ingot")), "immersiveengineering:stick_aluminum", 2);
        }
        if (mods.isLoaded("tfmg")) grid(h, 2, screws, 0, "tfmg:rebar", file);
        if (mods.isLoaded("tfmg") && mods.isLoaded("createdeco") && mods.isLoaded("almostunified"))
            CastIron.check(h);
        h.succeed();
    }

    // Keep Create linkage behind the full-pack guard. These two finishes share one ingot.
    private static final class CastIron {
        private static final String INGOT = "tfmg:cast_iron_ingot";
        private static final String ROD = "exile_core:cast_iron_rod";
        private static final Set<String> PRODUCTS = Set.of("tfmg:cast_iron_bars", "tfmg:cast_iron_ladder",
                "createdeco:industrial_iron_bars", "createdeco:industrial_iron_ladder");

        static void check(GameTestHelper h) {
            var hand = new HashSet<>(PRODUCTS);
            var powered = new HashSet<>(PRODUCTS);
            var ingot = item(INGOT);
            var rod = item(ROD);
            for (var holder : h.getLevel().getRecipeManager().getRecipes()) {
                if (!(holder.value() instanceof ShapedRecipe recipe)) continue;
                boolean driven = recipe instanceof MechanicalCraftingRecipe;
                if (!driven && recipe.getType() != RecipeType.CRAFTING) continue;
                var result = recipe.getResultItem(h.getLevel().registryAccess());
                String product = BuiltInRegistries.ITEM.getKey(result.getItem()).toString();
                if (!PRODUCTS.contains(product)) continue;
                h.assertTrue((driven ? powered : hand).remove(product), "Duplicate profile " + holder.id());
                String[] parts = recipe.getIngredients().stream().map(slot -> {
                    if (slot.isEmpty()) return "";
                    if (slot.test(ingot)) return INGOT;
                    h.assertTrue(!driven && slot.test(rod), "Expected shared cast iron in " + holder.id());
                    return ROD;
                }).toArray(String[]::new);
                boolean ladder = product.endsWith("_ladder");
                int count = ladder ? 6 : driven ? 18 : 16;
                var bill = Arrays.asList(parts);
                h.assertTrue(Collections.frequency(bill, INGOT) == (ladder ? 3 : driven ? 6 : 4)
                                && Collections.frequency(bill, ROD) == (driven ? 0 : ladder ? 2 : 4),
                        "Wrong cast iron inputs for " + holder.id() + " " + bill);
                if (driven) drive(h, recipe.getWidth(), product, count, parts);
                else grid(h, recipe.getWidth(), product, count, parts);
            }
            h.assertTrue(hand.isEmpty() && powered.isEmpty(), "Missing profiles by hand " + hand + ", driven " + powered);
        }

        // Join each row towards the right, then feed rows down. Create tries regular recipes first
        // when enabled, so looking up the mechanical recipe by its own id would miss a collision.
        private static void drive(GameTestHelper h, int width, String product, int count, String[] parts) {
            GroupedItems rows = null;
            for (int i = 0; i < parts.length; i += width) {
                var row = new GroupedItems(item(parts[i]));
                for (int j = 1; j < width; j++) {
                    var next = new GroupedItems(item(parts[i + j]));
                    row.mergeOnto(next, Pointing.RIGHT);
                    row = next;
                }
                if (rows != null) rows.mergeOnto(row, Pointing.DOWN);
                rows = row;
            }
            var actual = RecipeGridHandler.tryToApplyRecipe(h.getLevel(), rows);
            h.assertTrue(actual != null, "Crafter found no recipe for " + product);
            expect(h, actual, product, count);
        }
    }
}
