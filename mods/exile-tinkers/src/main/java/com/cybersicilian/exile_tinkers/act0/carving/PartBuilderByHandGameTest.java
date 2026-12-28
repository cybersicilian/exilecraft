package com.cybersicilian.exile_tinkers.act0.carving;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import com.cybersicilian.exile_tinkers.act0.knapping.Medium;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.partbuilder.IPartBuilderRecipe;
import slimeknights.tconstruct.library.recipe.partbuilder.PartRecipe;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Part Builder is retired (#2574): every part it made has a hand path. Soft stock is cut (leather into maille and
 * laces, string and vines into bowstrings, feathers into fletching), planks keep their wood's variant, every part the
 * Part Builder's recipes make is some knapping or carving pattern's result, and the plating dummies are laid on the
 * stump.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class PartBuilderByHandGameTest {
    private PartBuilderByHandGameTest() {
    }

    @GameTest(template = "empty")
    public static void softStockIsCutIntoSoftParts(GameTestHelper helper) {
        expect(helper, "tconstruct:string", "tconstruct:bowstring");
        expect(helper, "tconstruct:vine", "tconstruct:bowstring");
        expect(helper, "tconstruct:feather", "tconstruct:fletching");
        expect(helper, "tconstruct:leather", "tconstruct:maille");
        expect(helper, "tconstruct:leather", "tconstruct:laces");
        expect(helper, "exile_tinkers:dry_leather", "tconstruct:maille");
        expect(helper, "exile_tinkers:dry_leather", "tconstruct:laces");
        expect(helper, "exile_tinkers:dry_leather", "tconstruct:bowstring");
        expect(helper, "exile_tinkers:dry_leather", "tconstruct:tool_binding");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void planksKeepTheirWoodAndLeatherLays(GameTestHelper helper) {
        KnapTable.Stone wood = row(helper, "stones/wood_stock");
        KnapTable.Stone hide = row(helper, "stones/hide");
        if (wood == null || hide == null) {
            return;
        }
        helper.assertTrue("tconstruct:wood#crimson".equals(KnapTable.materialOf(wood, new ItemStack(Items.CRIMSON_PLANKS))),
                "crimson planks are crimson wood: " + KnapTable.materialOf(wood, new ItemStack(Items.CRIMSON_PLANKS)));
        helper.assertTrue("tconstruct:leather".equals(KnapTable.materialOf(hide, new ItemStack(Items.LEATHER))),
                "leather is leather: " + KnapTable.materialOf(hide, new ItemStack(Items.LEATHER)));
        helper.assertTrue(new ItemStack(Items.LEATHER).is(Act0.CARVING_STOCK), "leather is carving stock");
        ItemStack dry = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_core:dry_leather")));
        helper.assertTrue(dry.is(Act0.CARVING_STOCK), "dry leather is carving stock");
        helper.assertTrue("exile_tinkers:dry_leather".equals(KnapTable.materialOf(hide, dry)),
                "dry leather must keep its own material despite #c:leathers: " + KnapTable.materialOf(hide, dry));
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(at, Act0.CARVING.get().defaultBlockState().setValue(CarvingBlock.FACING, Direction.NORTH));
        CarvingBlockEntity carving = (CarvingBlockEntity) helper.getBlockEntity(at);
        helper.assertTrue(carving.lay(new ItemStack(Items.LEATHER), hide), "leather lays to be cut");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void dryingReinforcesTravelersBoots(GameTestHelper helper) {
        ModifierId reinforced = new ModifierId(ResourceLocation.parse("tconstruct:reinforced"));
        ToolStack soft = boots(helper, new ItemStack(Items.LEATHER), "tconstruct:leather");
        ToolStack dry = boots(helper, new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.parse("exile_core:dry_leather"))), "exile_tinkers:dry_leather");
        helper.assertTrue(dry.getModifierLevel(reinforced) == soft.getModifierLevel(reinforced) + 1,
                "drying should add one level of Reinforced to the same boots");
        helper.succeed();
    }

    private static ToolStack boots(GameTestHelper helper, ItemStack lining, String material) {
        CraftingInput grid = CraftingInput.of(3, 3, List.of(
                new ItemStack(Items.STRING), ItemStack.EMPTY, new ItemStack(Items.STRING),
                new ItemStack(Items.COPPER_INGOT), ItemStack.EMPTY, new ItemStack(Items.COPPER_INGOT),
                lining, ItemStack.EMPTY, lining.copy()));
        var level = helper.getLevel();
        ItemStack made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(r -> r.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(made.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:travelers_boots"))),
                "expected Travelers' Boots from " + lining + ", got " + made);
        ToolStack boots = ToolStack.from(made);
        helper.assertTrue(boots.getMaterials().get(1).getId().toString().equals(material),
                "expected lining " + material + ", got " + boots.getMaterials());
        return boots;
    }

    @GameTest(template = "empty")
    public static void everyPartBuilderPartHasAHandPath(GameTestHelper helper) {
        Set<String> patterned = new TreeSet<>();
        for (KnapTable.Pattern p : KnapTable.patterns()) {
            patterned.add(BuiltInRegistries.ITEM.getKey(p.result()).toString());
        }
        List<String> missing = new ArrayList<>();
        for (RecipeHolder<IPartBuilderRecipe> holder
                : helper.getLevel().getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.PART_BUILDER.get())) {
            if (!(holder.value() instanceof PartRecipe part)) {
                continue;   // casts are pressed on a casting table, plating dummies laid on the stump (below)
            }
            ItemStack made = part.getResultItem(helper.getLevel().registryAccess());
            String id = BuiltInRegistries.ITEM.getKey(made.getItem()).toString();
            if (!patterned.contains(id)) {
                missing.add(id);
            }
        }
        helper.assertTrue(missing.isEmpty(), "Part Builder parts with no hand path: " + missing);
        for (String piece : List.of("helmet", "chestplate", "leggings", "boots")) {
            ResourceLocation id = ExileTinkers.id("part_builder/" + piece + "_plating_dummy");
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isPresent(), "no recipe " + id);
        }
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, String material, String part) {
        List<String> made = KnapTable.patternsFor(material, Medium.CUT).stream()
                .map(p -> BuiltInRegistries.ITEM.getKey(p.result()).toString()).toList();
        helper.assertTrue(made.contains(part), material + " can be cut into " + part + ": " + made);
    }

    private static KnapTable.Stone row(GameTestHelper helper, String path) {
        KnapTable.Stone stone = KnapTable.stone(ExileTinkers.id(path)).orElse(null);
        if (stone == null) {
            helper.fail("no stock row " + path);
        }
        return stone;
    }
}
