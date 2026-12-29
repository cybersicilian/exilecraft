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
    public static void firstShelterAndFittedJoinery(GameTestHelper h) {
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
        String peg = "exile_core:wooden_peg", strip = "exile_tinkers:rawhide_strip";
        String oak = "minecraft:oak_planks";
        if (mods.isLoaded("mcwdoors")) {
            check(h, false, "mcwdoors:oak_barn_door", 2, stick, stick, oak, oak, oak, oak);
            check(h, true, "mcwdoors:oak_barn_door", 3, hinge, stick, stick, frame, oak, oak, strip, oak, oak);
        }
        if (mods.isLoaded("framedblocks")) {
            String cube = "framedblocks:framed_cube";
            check(h, false, "framedblocks:framed_door", 2, cube, cube, cube, cube, cube, cube);
            check(h, true, "framedblocks:framed_door", 3, hinge, cube, peg, frame, cube, cube, hinge, cube, strip);
        }
        if (mods.isLoaded("camping")) {
            String wool = "minecraft:white_wool";
            check(h, false, "camping:sleeping_bag_white", 1, wool, wool, wool);
            check(h, true, "camping:sleeping_bag_white", 3, wool, panel, strip, wool, panel, wool, strip, panel, strip);
        }
        for (String wood : List.of("oak", "birch", "jungle", "spruce", "dark_oak", "mangrove", "acacia",
                "cherry", "bamboo", "crimson", "warped")) {
            String p = "minecraft:" + wood + "_planks", d = "minecraft:" + wood + "_door";
            check(h, false, d, 2, p, p, p, p, p, p);
            check(h, false, d, 2, p, p, door, p, p, p);
            check(h, true, d, 3, hinge, p, peg, frame, p, p, hinge, p, strip);
        }
        if (mods.isLoaded("meadow") && mods.isLoaded("twilightforest")) {
            String bed = "meadow:straw_bed", p = "minecraft:oak_planks", wheat = "minecraft:wheat";
            String mat = "exile_core:straw_mattress", straw = "exile_core:straw_stuffing";
            check(h, true, mat, 2, panel, panel, straw, straw);
            check(h, true, bed, 2, mat, cord, frame, frame);
            check(h, false, bed, 3, wheat, wheat, wheat, p, p, p);
            String cloth = "meadow:linen";
            check(h, false, "meadow:linen_bed", 3, cloth, cloth, cloth, p, p, p);
            check(h, true, "meadow:linen_bed", 3, cloth, cloth, cloth, strip, panel, strip, p, frame, p);
            for (DyeColor colour : DyeColor.values()) {
                String wool = "minecraft:" + colour.getName() + "_wool", result = "minecraft:" + colour.getName() + "_bed";
                check(h, false, result, 3, wool, wool, wool, p, p, p);
                check(h, false, result, 3, wool, wool, wool, p, bed, p);
                check(h, true, result, 3, wool, wool, wool, strip, panel, strip, p, frame, p);
            }
        }
        h.succeed();
    }
}
