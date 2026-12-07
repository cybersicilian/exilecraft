package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * Which things a set of laid parts makes: the bench's catalogue, the plans of every registered {@link PlanSource}.
 * The first source is Tinkers' own tool-building recipes ({@link #TINKERS}), so the pack's recipe removals and gates
 * hold: a tool whose recipe is gone can't be put together by hand either. Only recipes that are parts alone and make
 * one tool count ({@link #byHand}); armor and shuriken stay at the Tinker Station, and arrows have their own plan
 * ({@code station.ArrowPlans}, #2415).
 */
public final class ToolPlans {
    private static final List<PlanSource> SOURCES = new CopyOnWriteArrayList<>();

    /** Tinkers' tool-building recipes that are put together by hand. */
    public static final PlanSource TINKERS = (level, laid) -> {
        List<Plan> out = new ArrayList<>();
        for (RecipeHolder<ITinkerStationRecipe> holder
                : level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            if (holder.value() instanceof ToolBuildingRecipe recipe && offStation(recipe)) {
                match(partsOf(recipe), laid).ifPresent(ordered -> out.add(new TinkersPlan(holder.id(), recipe, ordered)));
            }
        }
        return out;
    };

    static {
        register(TINKERS);
    }

    private ToolPlans() {
    }

    /** Adds a catalogue of plans to every bench. */
    public static void register(PlanSource source) {
        SOURCES.add(source);
    }

    /** A Tinkers tool the parts make: its recipe's id, and the parts in the order the tool's definition wants them. */
    public record TinkersPlan(ResourceLocation id, ToolBuildingRecipe recipe, List<ItemStack> ordered) implements Plan {
        @Override
        public Item output() {
            return recipe.getOutput().asItem();
        }

        /**
         * The tool, built from the parts' materials, carrying each carved part's pixels by part index so it shows them
         * ({@link Forge#PART_MARKS}); empty if Tinkers refuses the materials.
         */
        @Override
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

        /** The tool with the grade, temper and fit modifiers its parts and fit call for ({@link ForgedTools}). */
        @Override
        public ItemStack finish(ForgeQuality fit) {
            ItemStack tool = build();
            if (tool.isEmpty()) {
                return tool;
            }
            ToolStack stack = ToolStack.from(tool);
            if (ForgedTools.apply(stack, ordered, Optional.of(fit))) {
                stack.rebuildStats();
                stack.updateStack(tool);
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

    /** Tinkers' arrows: fletched on a bench ({@code station/ArrowPlans}, #2415), so never at the station either. */
    private static final ResourceLocation ARROWS = ResourceLocation.fromNamespaceAndPath("tconstruct", "arrow");

    /**
     * Whether the Tinker Station refuses a tool-building recipe because a bench makes it: tools put together by hand
     * ({@link #byHand}) and arrows, which a bench fletches (Ian, 2026-12-06: "remove unnecessary menus").
     */
    public static boolean offStation(ToolBuildingRecipe recipe) {
        return byHand(recipe) || BuiltInRegistries.ITEM.getKey(recipe.getOutput().asItem()).equals(ARROWS);
    }

    /**
     * The tools a bench makes ({@link #offStation}), for which the Tinker Station shows no layout button
     * ({@code mixin/client/TinkerStationLayoutsMixin}).
     */
    public static Set<Item> assembledByHand(RecipeManager recipes) {
        Set<Item> out = new HashSet<>();
        for (RecipeHolder<ITinkerStationRecipe> holder : recipes.getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            if (holder.value() instanceof ToolBuildingRecipe recipe && byHand(recipe)) {
                out.add(recipe.getOutput().asItem());
            }
        }
        return out;
    }

    /** Whether the stack is a Tinkers part with a material, so it can be laid on a bench. */
    public static boolean isPart(ItemStack stack) {
        return stack.getItem() instanceof IToolPart
                && !IMaterialItem.getMaterialFromStack(stack).getId().equals(MaterialId.UNKNOWN);
    }

    /**
     * Whether the stack can be laid beside {@code laid} on a bench: a Tinkers part with a material, or a piece some
     * plan takes there.
     */
    public static boolean canLay(ItemStack stack, List<ItemStack> laid) {
        return isPart(stack) || SOURCES.stream().anyMatch(s -> s.lays(stack, laid));
    }

    /** Whether sneak-using the stack on an empty bench starts laying: a Tinkers part, or what some plan starts with. */
    public static boolean canStart(ItemStack stack) {
        return isPart(stack) || SOURCES.stream().anyMatch(s -> s.starts(stack));
    }

    /** Everything these laid stacks make exactly, from every source, sorted by output id. */
    public static List<Plan> plans(Level level, List<ItemStack> laid) {
        List<Plan> out = new ArrayList<>();
        for (PlanSource source : SOURCES) {
            out.addAll(source.plans(level, laid));
        }
        out.sort(Comparator.comparing((Plan p) -> BuiltInRegistries.ITEM.getKey(p.output()).toString())
                .thenComparing(p -> p.id().toString()));
        return out;
    }

    /** The plan with this id among the ones the parts make. */
    public static Optional<Plan> plan(Level level, List<ItemStack> parts, ResourceLocation id) {
        return plans(level, parts).stream().filter(p -> p.id().equals(id)).findFirst();
    }

    /** A recipe's parts, each as a test for a laid stack: that part, of a material it can be made of. */
    static List<Predicate<ItemStack>> partsOf(ToolBuildingRecipe recipe) {
        List<Predicate<ItemStack>> out = new ArrayList<>();
        for (IToolPart part : recipe.getToolParts()) {
            out.add(stack -> stack.is(part.asItem())
                    && part.canUseMaterial(IMaterialItem.getMaterialFromStack(stack).getId()));
        }
        return out;
    }

    /**
     * The laid stacks in the wanted order when they are exactly what is wanted, each matched by one test (first fit,
     * in the order wanted); empty otherwise.
     */
    public static Optional<List<ItemStack>> match(List<Predicate<ItemStack>> wanted, List<ItemStack> laid) {
        if (wanted.size() != laid.size()) {
            return Optional.empty();
        }
        List<ItemStack> left = new ArrayList<>(laid);
        List<ItemStack> ordered = new ArrayList<>();
        for (Predicate<ItemStack> want : wanted) {
            ItemStack found = left.stream().filter(want).findFirst().orElse(null);
            if (found == null) {
                return Optional.empty();
            }
            left.remove(found);
            ordered.add(found);
        }
        return Optional.of(ordered);
    }
}
