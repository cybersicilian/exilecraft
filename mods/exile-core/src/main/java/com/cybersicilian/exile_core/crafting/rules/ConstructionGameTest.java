package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Arrays;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Check the final recipe manager, including other providers' recipes under unrelated IDs. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ConstructionGameTest {
    private ConstructionGameTest() {}

    private static ItemStack item(String id) {
        return id.isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static void grid(GameTestHelper h, String out, int count, String... ids) {
        var level = h.getLevel();
        var input = CraftingInput.of(3, ids.length / 3, Arrays.stream(ids).map(ConstructionGameTest::item).toList());
        var wanted = item(out).getItem();
        var results = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level).stream()
                .map(r -> r.value().getResultItem(level.registryAccess())).filter(s -> s.is(wanted)).toList();
        h.assertTrue(count == 0 ? results.isEmpty() : results.size() == 1 && results.getFirst().getCount() == count,
                out + " expected " + count + " got " + results);
    }

    @GameTest(template = "empty")
    public static void workshopProfiles(GameTestHelper h) {
        var mods = ModList.get();
        if (!mods.isLoaded("exile_tinkers") || !mods.isLoaded("exile_wilderness")
                || !mods.isLoaded("createaddition") || !mods.isLoaded("create")) {
            h.succeed();
            return;
        }
        String iron = "minecraft:iron_ingot", rod = "createaddition:iron_rod", log = "minecraft:oak_log";
        grid(h, "minecraft:bucket", 0, iron, "", iron, "", iron, "");
        grid(h, "minecraft:bucket", 1, "", rod, "", iron, "", iron, "", iron, "");
        grid(h, "minecraft:hopper", 0, iron, log, iron, iron, log, iron, "", iron, "");
        grid(h, "minecraft:chest_minecart", 0, iron, "minecraft:chest", iron, iron, iron, iron);
        String glass = "minecraft:glass", paper = "minecraft:paper", plank = "minecraft:oak_planks";
        grid(h, "minecraft:glass_pane", 0, glass, glass, glass, glass, glass, glass);
        grid(h, "minecraft:glass_pane", 16, glass, glass, glass, glass, glass, glass, "exile_tinkers:chisel", "", "");
        grid(h, "minecraft:book", 0, paper, paper, paper, "minecraft:leather", "", "");
        grid(h, "minecraft:oak_boat", 0, plank, "", plank, plank, plank, plank);
        grid(h, "minecraft:oak_chest_boat", 0, plank, "minecraft:chest", plank, plank, plank, plank);
        var manager = h.getLevel().getRecipeManager();
        for (var holder : manager.getRecipesFor(RecipeType.STONECUTTING,
                new SingleRecipeInput(item("minecraft:copper_ingot")), h.getLevel())) {
            var out = holder.value().getResultItem(h.getLevel().registryAccess());
            h.assertTrue(!out.is(item("create:copper_bars").getItem()) && !out.is(item("create:copper_ladder").getItem()),
                    "unpowered shortcut " + holder.id());
        }
        for (String path : new String[]{"minecraft/bucket", "minecraft/rail", "minecraft/iron_bars",
                "minecraft/oak_boat",
                "minecraft/glass_pane", "minecraft/book", "minecraft/oak_sign", "minecraft/white_carpet",
                "minecraft/candle", "minecraft/flower_pot", "minecraft/composter", "minecraft/note_block",
                "minecraft/lever", "minecraft/ladder", "create/crafting/kinetics/windmill_bearing"}) {
            var recipe = manager.byKey(ResourceLocation.parse("exile_core:workshop/" + path)).orElseThrow().value();
            var serializer = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
            h.assertTrue(ResourceLocation.parse("create:mechanical_crafting").equals(serializer), "wrong crafter " + path);
            int expected = switch (path) {
                case "minecraft/rail", "minecraft/iron_bars" -> 18;
                case "minecraft/glass_pane" -> 20;
                case "minecraft/white_carpet" -> 4;
                default -> 0;
            };
            if (expected > 0) {
                int actual = recipe.getResultItem(h.getLevel().registryAccess()).getCount();
                h.assertTrue(actual == expected, path + " expected " + expected + " powered, got " + actual);
            }
            if (path.endsWith("windmill_bearing"))
                h.assertTrue(recipe.getIngredients().stream().anyMatch(i -> i.test(item("exile_core:installation_sail_boss"))),
                        "missing Sail Boss");
        }
        h.succeed();
    }

    private static void logStairs(GameTestHelper h, String wood, String prefix) {
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        String log = wood + "_log", stripped = wood.replace(":", ":stripped_") + "_log";
        String frame = FittedRecipes.FRAME, peg = FittedRecipes.PEG;
        grid(h, prefix + "_compact_stairs", 4, stripped, frame, peg, stripped, stripped, peg,
                stripped, stripped, stripped);
        grid(h, prefix + "_bulk_stairs", 4, stripped, frame, peg, log, stripped, peg, log, log, stripped);
        for (String style : new String[]{"compact", "loft", "bulk", "skyline", "terrace"}) {
            String out = prefix + "_" + style + "_stairs";
            String id = out.replace(':', '/');
            var saw = manager.byKey(ResourceLocation.parse("exile_core:joinery/saw/" + id));
            var assembly = manager.byKey(ResourceLocation.parse("exile_core:joinery/assembly/" + id));
            int logs = switch (style) {
                case "bulk" -> 6;
                case "skyline" -> 3;
                case "terrace" -> 5;
                default -> 1;
            };
            h.assertTrue(saw.isPresent() == (logs == 1) && assembly.isPresent() == (logs > 1),
                    "Unexpected machine for " + out);
            var powered = saw.orElseGet(assembly::orElseThrow).value();
            var result = powered.getResultItem(level.registryAccess());
            var stock = powered.getIngredients().stream().filter(i -> !i.isEmpty()).toList();
            int bare = (logs + 1) / 2;
            h.assertTrue(stock.size() == logs && stock.stream().filter(i -> i.test(item(stripped))).count() == bare
                            && stock.stream().filter(i -> i.test(item(log))).count() == logs - bare
                            && result.is(item(out).getItem()) && result.getCount() == (logs == 3 ? 4 : logs),
                    "Wrong log bill or yield for " + out);
        }
    }

    @GameTest(template = "empty")
    public static void handAndPoweredProfiles(GameTestHelper h) {
        var mods = ModList.get();
        if (!mods.isLoaded("exile_tinkers") || !mods.isLoaded("exile_wilderness")) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        String peg = FittedRecipes.PEG, frame = FittedRecipes.FRAME, stick = "minecraft:stick";
        for (String wood : new String[]{"minecraft:oak", "minecraft:spruce", "exile_wilderness:redwood", "exile_core:cured"}) {
            String p = wood + "_planks", stairs = wood + "_stairs";
            grid(h, stairs, 0, p, "", "", p, p, "", p, p, p);
            grid(h, stairs, 4, "", "", p, "", p, peg, p, peg, frame);
            grid(h, wood + "_fence", 0, p, stick, p, p, stick, p);
            grid(h, wood + "_fence", 4, stick, p, stick, peg, "", peg, stick, p, stick);
            grid(h, wood + "_fence_gate", 0, stick, p, stick, stick, p, stick);
            grid(h, wood + "_trapdoor", 0, p, p, p, p, p, p);
            grid(h, wood + "_slab", 0, p, p, p);
            if (mods.isLoaded("create")) {
                var saw = manager.byKey(ResourceLocation.parse("exile_core:joinery/saw/" + stairs.replace(':', '/')))
                        .orElseThrow().value();
                var result = saw.getResultItem(level.registryAccess());
                h.assertTrue(saw.getIngredients().size() == 1 && saw.getIngredients().getFirst().test(item(p))
                        && result.is(item(stairs).getItem()) && result.getCount() == 1, "wrong saw cut " + stairs);
            }
        }
        if (mods.isLoaded("create") && mods.isLoaded("mcwstairs")) {
            logStairs(h, "minecraft:oak", "mcwstairs:oak");
            if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("everycomp:mws/spawn/date_bulk_stairs")))
                logStairs(h, "spawn:date", "everycomp:mws/spawn/date");
        }
        String b = "minecraft:bricks", s = "minecraft:brick_slab", tool = "exile_tinkers:chisel";
        grid(h, "minecraft:brick_wall", 0, b, b, b, b, b, b);
        grid(h, "minecraft:brick_wall", 6, b, b, b, b, s, s, tool, "minecraft:clay_ball", "");
        grid(h, "minecraft:brick_stairs", 4, b, b, s, s, tool, "");
        for (var holder : manager.getRecipesFor(RecipeType.STONECUTTING, new SingleRecipeInput(item(b)), level)) {
            String path = BuiltInRegistries.ITEM.getKey(holder.value().getResultItem(level.registryAccess()).getItem()).getPath();
            h.assertTrue(!path.endsWith("_stairs") && !path.endsWith("_wall"), "raw brick shortcut " + holder.id());
        }
        h.succeed();
    }
}
