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
