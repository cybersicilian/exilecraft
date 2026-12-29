package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.cybersicilian.exile_core.lumber.Shelter;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Probe the merged recipe manager, including any alternate recipe IDs supplied by the pack. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ShelterGameTest {
    private ShelterGameTest() {}

    private static void check(GameTestHelper h, boolean expected, String output, int width, String... ids) {
        var level = h.getLevel();
        var registry = level.registryAccess();
        var stacks = Arrays.stream(ids).map(id -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)))).toList();
        var input = CraftingInput.of(width, ids.length / width, stacks);
        var wanted = BuiltInRegistries.ITEM.get(ResourceLocation.parse(output));
        var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        if (!expected) {
            h.assertTrue(matches.stream().noneMatch(r -> r.value().getResultItem(registry).is(wanted)), "shortcut: " + output);
            return;
        }
        h.assertTrue(matches.stream().anyMatch(r -> r.value().getResultItem(registry).is(wanted)
                && r.value().getResultItem(registry).getCount() == 1
                && StationAssignments.INSTANCE.assign(r, registry).station().equals(StationAssignments.STUMP)),
                "missing stump recipe: " + output);
    }

    @GameTest(template = "empty")
    public static void firstShelterAndUpgrades(GameTestHelper h) {
        var mods = ModList.get();
        if (!mods.isLoaded("exile_wilderness") || !mods.isLoaded("exile_tinkers")) {
            h.succeed();
            return;
        }
        String frame = "exile_core:wooden_frame", panel = "exile_core:woven_panel", hinge = "exile_core:rope_hinge";
        String door = "exile_core:wattle_door", cord = "exile_tinkers:cordage", fibre = "exile_tinkers:plant_fibre";
        String withy = "exile_wilderness:withy", stick = "minecraft:stick";
        h.assertTrue(Shelter.DOOR.get().defaultBlockState().is(BlockTags.WOODEN_DOORS), "room door tag");
        check(h, true, frame, 2, stick, stick, stick, cord);
        check(h, true, panel, 2, withy, fibre, fibre, withy);
        check(h, true, hinge, 1, "exile_core:wooden_peg", cord);
        check(h, true, door, 2, hinge, frame, hinge, panel);
        for (String wood : List.of("oak", "birch", "jungle", "spruce", "dark_oak", "mangrove", "acacia",
                "cherry", "bamboo", "crimson", "warped")) {
            String p = "minecraft:" + wood + "_planks", d = "minecraft:" + wood + "_door";
            check(h, false, d, 2, p, p, p, p, p, p);
            check(h, true, d, 2, p, p, door, p, p, p);
        }
        if (mods.isLoaded("meadow") && mods.isLoaded("twilightforest")) {
            String bed = "meadow:straw_bed", p = "minecraft:oak_planks", wheat = "minecraft:wheat";
            String mat = "exile_core:straw_mattress", straw = "exile_core:straw_stuffing";
            check(h, true, mat, 2, panel, panel, straw, straw);
            check(h, true, bed, 2, mat, cord, frame, frame);
            check(h, false, bed, 3, wheat, wheat, wheat, p, p, p);
            for (DyeColor colour : DyeColor.values()) {
                String wool = "minecraft:" + colour.getName() + "_wool", result = "minecraft:" + colour.getName() + "_bed";
                check(h, false, result, 3, wool, wool, wool, p, p, p);
                check(h, true, result, 3, wool, wool, wool, p, bed, p);
            }
        }
        h.succeed();
    }
}
