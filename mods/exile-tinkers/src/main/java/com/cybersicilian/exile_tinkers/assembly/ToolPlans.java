package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Forge;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * Which tools a set of laid parts makes. The catalogue is Tinkers' own tool-building recipes, so the pack's recipe
 * removals and gates hold: a tool whose recipe is gone can't be put together by hand either. Only recipes that are
 * parts alone and make one tool count ({@link #byHand}); armor, arrows and shuriken stay at the Tinker Station.
 */
public final class ToolPlans {
    private ToolPlans() {
    }

    /** One tool the parts make: its recipe's id, and the parts in the order the tool's definition wants them. */
    public record Plan(ResourceLocation id, ToolBuildingRecipe recipe, List<ItemStack> ordered) {
        public Item output() {
            return recipe.getOutput().asItem();
        }

        /**
         * The tool, built from the parts' materials, carrying each carved part's pixels by part index so it shows them
         * ({@link Forge#PART_MARKS}); empty if Tinkers refuses the materials.
         */
        public ItemStack build() {
            List<MaterialVariant> materials = new ArrayList<>();
            Map<Integer, Carved> marks = new HashMap<>();
            for (int i = 0; i < ordered.size(); i++) {
                ItemStack part = ordered.get(i);
                materials.add(MaterialVariant.of(IMaterialItem.getMaterialFromStack(part)));
                Carved carved = part.get(Forge.CARVED.get());
                if (carved != null) {
                    marks.put(i, carved);
                }
            }
            ItemStack tool = ToolBuildHandler.buildItemFromMaterials(recipe.getOutput(), new MaterialNBT(materials));
            if (tool.isEmpty()) {
                return ItemStack.EMPTY;
            }
            if (!marks.isEmpty()) {
                tool.set(Forge.PART_MARKS.get(), new Carved.Parts(marks));
            }
            return tool;
        }
    }

    /**
     * Whether a tool-building recipe is put together by hand rather than at the station: parts alone, one tool out,
     * not armor.
     */
    public static boolean byHand(ToolBuildingRecipe recipe) {
        Item out = recipe.getOutput().asItem();
        return recipe.getExtraRequirements().isEmpty() && recipe.getOutputCount() == 1 && !(out instanceof ArmorItem)
                && !recipe.getToolParts().isEmpty();
    }

    /** Whether the stack is a Tinkers part with a material, so it can be laid on a bench. */
    public static boolean isPart(ItemStack stack) {
        return stack.getItem() instanceof IToolPart
                && !IMaterialItem.getMaterialFromStack(stack).getId().equals(MaterialId.UNKNOWN);
    }

    /** Every tool these parts make exactly (no part left over or missing), sorted by tool id. */
    public static List<Plan> plans(Level level, List<ItemStack> parts) {
        List<Plan> out = new ArrayList<>();
        for (RecipeHolder<ITinkerStationRecipe> holder
                : level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            if (holder.value() instanceof ToolBuildingRecipe recipe && byHand(recipe)) {
                match(recipe, parts).ifPresent(ordered -> out.add(new Plan(holder.id(), recipe, ordered)));
            }
        }
        out.sort(Comparator.comparing(p -> BuiltInRegistries.ITEM.getKey(p.output()).toString()));
        return out;
    }

    /** The plan with this id among the ones the parts make. */
    public static Optional<Plan> plan(Level level, List<ItemStack> parts, ResourceLocation id) {
        return plans(level, parts).stream().filter(p -> p.id().equals(id)).findFirst();
    }

    /** The parts in the recipe's order when they are exactly its parts, each of a material that part can be made of. */
    static Optional<List<ItemStack>> match(ToolBuildingRecipe recipe, List<ItemStack> parts) {
        List<IToolPart> wanted = recipe.getToolParts();
        if (wanted.size() != parts.size()) {
            return Optional.empty();
        }
        List<ItemStack> left = new ArrayList<>(parts);
        List<ItemStack> ordered = new ArrayList<>();
        for (IToolPart part : wanted) {
            ItemStack found = null;
            for (ItemStack stack : left) {
                if (stack.is(part.asItem())
                        && part.canUseMaterial(IMaterialItem.getMaterialFromStack(stack).getId())) {
                    found = stack;
                    break;
                }
            }
            if (found == null) {
                return Optional.empty();
            }
            left.remove(found);
            ordered.add(found);
        }
        return Optional.of(ordered);
    }
}
