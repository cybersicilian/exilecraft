package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Cover late resource generators, tag resolution, station selection and actual recipe codec results. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AssemblyGameTest {
    private AssemblyGameTest() {}

    // One shared endpoint in every row of docs/progression/manufacturing.md.
    private static final Set<String> PRODUCTS = Set.of("minecraft:bucket", "minecraft:oak_boat", "minecraft:rail",
            "minecraft:glass_pane", "minecraft:ladder", "minecraft:white_carpet", "minecraft:paper",
            "minecraft:lantern", "minecraft:flower_pot", "minecraft:oak_sign", "minecraft:redstone_torch",
            "create:shaft", "minecraft:composter", "minecraft:note_block", "minecraft:oak_door");

    private static ItemStack stack(String name) {
        if (name.isEmpty()) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(name)).orElseThrow());
    }

    private static String copperRod() {
        var tag = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:rods/copper"));
        return BuiltInRegistries.ITEM.getTag(tag).flatMap(items -> items.stream().findFirst())
                .map(item -> BuiltInRegistries.ITEM.getKey(item.value()).toString())
                .orElseThrow(() -> new AssertionError("No copper rod for wooden chests"));
    }

    private static boolean takes(List<Ingredient> slots, String name) {
        var stack = stack(name);
        return slots.stream().anyMatch(i -> i.test(stack));
    }

    private static void craft(GameTestHelper h, int width, String result, int count, String... items) {
        var level = h.getLevel();
        var input = CraftingInput.of(width, items.length / width, Arrays.stream(items).map(AssemblyGameTest::stack).toList());
        var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        var wanted = stack(result).getItem();
        var outputs = matches.stream().map(r -> r.value().assemble(input, level.registryAccess()))
                .filter(s -> s.is(wanted)).toList();
        h.assertTrue(count == 0 ? outputs.isEmpty()
                        : outputs.size() == 1 && outputs.getFirst().getCount() == count,
                result + " expected " + count + ", found " + outputs);
    }

    @GameTest(template = "empty")
    public static void craftWithAlternateFittingsAndRecolourPaidGlass(GameTestHelper h) {
        if (!ModList.get().isLoaded("exile_tinkers")) {
            h.succeed();
            return;
        }
        String p = "minecraft:oak_planks", cord = "exile_tinkers:cordage", peg = FittedRecipes.PEG;
        for (String fastener : List.of(peg, "exile_wilderness:pitch", "cgs:nail", "satiscraftory:screws")) {
            if (!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(fastener))) continue;
            craft(h, 3, "minecraft:oak_boat", 1, "exile_core:paddle", cord, fastener, p, FittedRecipes.FRAME, p, p, p, p);
        }
        craft(h, 2, "minecraft:oak_pressure_plate", 1, p, p, peg, cord);
        craft(h, 3, "exile_core:oak_chest", 1, p, copperRod(), p, p, FittedRecipes.HINGE, p, p, p, p);
        craft(h, 2, "minecraft:bowl", 1, "exile_tinkers:chisel", p);
        if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("createdieselgenerators:chip_wood_block"))) {
            String chips = "createdieselgenerators:wood_chip", board = "createdieselgenerators:chip_wood_block";
            craft(h, 2, board, 0, chips, chips, chips, chips);
            craft(h, 3, board, 1, chips, chips, chips, chips, chips, chips, chips, chips, chips);
        }
        String g = "minecraft:glass_pane";
        craft(h, 3, "minecraft:red_stained_glass_pane", 8, g, g, g, g, "minecraft:red_dye", g, g, g, g);
        h.succeed();
    }

    private static void checkStock(GameTestHelper h, String id, String included, String excluded) {
        var manager = h.getLevel().getRecipeManager();
        var inputs = manager.byKey(ResourceLocation.parse(id)).orElseThrow().value().getIngredients();
        h.assertTrue(takes(inputs, included), id + " lost " + included);
        h.assertTrue(!takes(inputs, excluded), id + " accepts " + excluded);
    }

    private static void checkFinishes(GameTestHelper h) {
        var mods = ModList.get();
        if (mods.isLoaded("mcwpaths") && mods.isLoaded("everycomp") && mods.isLoaded("iceandfire")) {
            String path = "everycomp:mcp/iceandfire/dreadwood_planks_path";
            String board = "iceandfire:dreadwood_planks", saw = "exile_tinkers:saw";
            craft(h, 2, path, 6, board, FittedRecipes.PEG, saw, "");
            craft(h, 2, path, 0, board, saw);
            craft(h, 2, "minecraft:stick", 4, board, saw);
        }
        if (mods.isLoaded("interiors")) {
            craft(h, 2, "interiors:red_chair", 1, "interiors:white_chair", "minecraft:red_dye");
            craft(h, 2, "interiors:red_floor_chair", 1, "interiors:white_floor_chair", "minecraft:red_dye");
        }
        if (mods.isLoaded("immersiveengineering") && mods.isLoaded("farmersdelight")) {
            String cloth = "farmersdelight:canvas";
            for (var metal : List.of("copper", "electrum")) {
                String bare = "immersiveengineering:wirecoil_" + metal;
                craft(h, 3, bare + "_ins", 4, cloth, bare, cloth, bare, cloth, bare, cloth, bare, cloth);
                craft(h, 2, bare, 1, bare + "_ins", "immersiveengineering:wirecutter");
            }
        }
        if (!mods.isLoaded("mcwfurnitures")) return;
        String glass = "minecraft:glass", seal = "minecraft:clay_ball";
        craft(h, 2, "mcwfurnitures:oak_glass_table", 1, glass, seal, "mcwfurnitures:oak_coffee_table", "");
        if (mods.isLoaded("everycomp") && mods.isLoaded("alexscaves")) {
            String base = "everycomp:mcfur/alexscaves/pewen_";
            craft(h, 2, base + "glass_table", 1, glass, seal, base + "coffee_table", "");
            craft(h, 2, base + "glass_table", 0, glass, seal, "mcwfurnitures:oak_end_table", "");
        }
    }

    private static void checkRecovery(GameTestHelper h) {
        var mods = ModList.get();
        checkStock(h, "create:crushing/crimsite_recycling", "create:cut_crimsite", "create:cut_crimsite_stairs");
        checkStock(h, "create:milling/diorite_recycling", "create:cut_diorite", "create:cut_diorite_wall");
        if (mods.isLoaded("garnished")) {
            checkStock(h, "garnished:crushing/materials_from_abyssal_stone",
                    "garnished:abyssal_stone", "garnished:abyssal_stone_slab");
            checkStock(h, "garnished:crushing/solemn_dust",
                    "garnished:ritualistic_stone", "garnished:ritualistic_stone_stairs");
        }
        if (mods.isLoaded("delightfulcreators") && mods.isLoaded("farmersdelight")) {
            var manager = h.getLevel().getRecipeManager();
            for (var path : List.of("deploying/cabbage_rolls", "sequenced_assembly/mushroom_rice")) {
                var id = ResourceLocation.parse("delightfulcreators:" + path);
                h.assertTrue(manager.byKey(id).isPresent(), "Missing recipe after item codec " + id);
            }
        }
        if (mods.isLoaded("tconstruct")) {
            checkStock(h, "tconstruct:smeltery/melting/clay/terracotta", "minecraft:bricks", "minecraft:brick_stairs");
            checkStock(h, "exile_core:recycling/clay_stairs", "minecraft:brick_stairs", "minecraft:brick_wall");
            checkStock(h, "exile_core:recycling/copper_stairs", "minecraft:oxidized_cut_copper_stairs",
                    "minecraft:oxidized_cut_copper");
        }
        if (mods.isLoaded("createdieselgenerators") && mods.isLoaded("framedblocks")) {
            checkStock(h, "createdieselgenerators:crushing/wood_chip_hanging_signs",
                    "minecraft:oak_hanging_sign", "framedblocks:framed_hanging_sign");
            checkStock(h, "exile_core:recycling/board_hanging_signs",
                    "framedblocks:framed_hanging_sign", "minecraft:oak_hanging_sign");
        }
    }

    @GameTest(template = "empty")
    public static void fullPackHasDrivenLinesAndNoLooseTimberShortcuts(GameTestHelper h) {
        var mods = ModList.get();
        if (!mods.isLoaded("create") || !mods.isLoaded("exile_tinkers") || !mods.isLoaded("exile_wilderness")) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        for (var key : Set.of("pot_mould", "bowl_mould", "brick_tray", "paper", "pump", "rope_hinge")) {
            var row = manager.byKey(ResourceLocation.parse("exile_core:manufacturing/" + key)).orElseThrow().value();
            var type = BuiltInRegistries.RECIPE_SERIALIZER.getKey(row.getSerializer());
            h.assertTrue(type != null && type.getNamespace().equals("create"), "Wrong machine for " + key);
            h.assertTrue(!row.getResultItem(level.registryAccess()).isEmpty(), "No result for " + key);
        }
        checkRecovery(h);
        checkFinishes(h);
        var needHand = new HashSet<>(PRODUCTS);
        var needDrive = new HashSet<>(PRODUCTS);
        String rod = copperRod();
        int boats = 0, signs = 0, compat = 0, machines = 0, chests = 0;
        for (var holder : manager.getRecipes()) {
            var r = holder.value();
            String id = holder.id().toString();
            if (id.startsWith("exile_core:workshop/") || id.startsWith("exile_core:manufacturing/")) {
                if (r.getType() == RecipeType.CRAFTING) continue;
                var type = BuiltInRegistries.RECIPE_SERIALIZER.getKey(r.getSerializer());
                if (type == null || !type.getNamespace().equals("create")) continue;
                machines++;
                if (type.getPath().equals("mechanical_crafting"))
                    needDrive.remove(BuiltInRegistries.ITEM.getKey(r.getResultItem(level.registryAccess()).getItem()).toString());
                for (var slot : r.getIngredients())
                    h.assertTrue(slot.isEmpty() || Arrays.stream(slot.getItems()).anyMatch(s -> !s.isEmpty()),
                            "No stock for " + id + " in " + slot);
                continue;
            }
            if (r.getType() != RecipeType.CRAFTING && r.getType() != RecipeType.STONECUTTING) continue;
            var result = r.getResultItem(level.registryAccess());
            if (result.isEmpty()) continue;
            var out = BuiltInRegistries.ITEM.getKey(result.getItem());
            String path = out.getPath();
            if (r.getType() == RecipeType.CRAFTING) needHand.remove(out.toString());
            if (out.getNamespace().equals("everycomp")) compat++;
            if (!path.endsWith("_boat") && !path.endsWith("_raft") && !path.endsWith("_sign")
                    && !path.endsWith("_pressure_plate") && !path.endsWith("_chest")) continue;
            var slots = r.getIngredients().stream().filter(slot -> !slot.isEmpty()).toList();
            long planks = slots.stream().filter(slot -> Arrays.stream(slot.getItems())
                    .anyMatch(s -> s.is(ItemTags.PLANKS))).count();
            if (planks == 0) continue;
            if (out.toString().equals("create_high_seas:oar_of_boat")) {
                h.assertTrue(takes(slots, "exile_tinkers:cordage"), "Unbound oar " + id);
            } else if (path.endsWith("_boat") || path.endsWith("_raft")) {
                boats++;
                h.assertTrue(takes(slots, "exile_core:paddle") && takes(slots, FittedRecipes.FRAME)
                        && takes(slots, FittedRecipes.PEG) && takes(slots, "exile_tinkers:cordage"), "Loose hull " + id);
            } else if (path.endsWith("_sign") && planks >= 6) {
                signs++;
                h.assertTrue(takes(slots, FittedRecipes.PEG), "Unmounted sign " + id);
            } else if (path.endsWith("_pressure_plate") && planks == 2) {
                h.assertTrue(takes(slots, FittedRecipes.PEG) && takes(slots, "exile_tinkers:cordage"), "Loose plate " + id);
            } else if (path.endsWith("_chest") && planks == 7 && out.getNamespace().equals(ExileCore.MODID)) {
                chests++;
                h.assertTrue(takes(slots, rod), "Missing copper rod " + id);
                h.assertTrue(takes(slots, FittedRecipes.HINGE), "Unhinged chest " + id);
            }
        }
        h.assertTrue(chests > 0, "No seven-plank chest recipes checked");
        h.assertTrue(needHand.isEmpty(), "Missing hand recipes " + needHand);
        h.assertTrue(needDrive.isEmpty(), "Missing driven recipes " + needDrive);
        h.assertTrue(boats > 1 && signs > 1 && machines > 15, "Expected wood variants and powered production");
        if (mods.isLoaded("everycomp") && mods.isLoaded("mcwdoors"))
            h.assertTrue(compat > 0, "No generated Every Compat crafting results");
        h.succeed();
    }
}
