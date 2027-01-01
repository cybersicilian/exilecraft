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
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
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
 * hold: a tool whose recipe is gone can't be put together by hand either. Every recipe built from parts counts
 * ({@link #byHand}): tools, armour and shuriken, a recipe's extra items laid beside the parts (#2559); arrows have
 * their own plan ({@code station.ArrowPlans}, #2415).
 */
public final class ToolPlans {
    private static final List<PlanSource> SOURCES = new CopyOnWriteArrayList<>();

    /** Tinkers' tool-building recipes that are put together by hand. */
    public static final PlanSource TINKERS = (level, laid) -> {
        // A tool build keeps the material, but would consume a stone seated in the part.
        if (laid.stream().anyMatch(part -> part.has(com.cybersicilian.exile_tinkers.jewel.Jewelry.SET_GEM.get()))) {
            return List.of();
        }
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

    /**
     * A Tinkers tool the parts make: its recipe's id, and what was laid in the order the recipe wants it, the parts in
     * the tool definition's order and then the recipe's extra items.
     */
    public record TinkersPlan(ResourceLocation id, ToolBuildingRecipe recipe, List<ItemStack> laid) implements Plan {
        @Override
        public Item output() {
            return recipe.getOutput().asItem();
        }

        /** The graded parts: what was laid, without the recipe's extra items. */
        @Override
        public List<ItemStack> ordered() {
            return laid.subList(0, Math.min(laid.size(), recipe.getToolParts().size()));
        }

        /**
         * The tool (as many as the recipe makes), built from the parts' materials and then the recipe's own extra
         * materials, as the station built it, carrying each carved part's pixels by part index so it shows them
         * ({@link Forge#PART_MARKS}); empty if Tinkers refuses the materials.
         */
        @Override
        public ItemStack build() {
            List<ItemStack> ordered = ordered();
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
            recipe.getExtraMaterials().forEach(extra -> materials.add(MaterialVariant.of(extra)));
            ItemStack tool = ToolBuildHandler.buildItemFromMaterials(recipe.getOutput(), new MaterialNBT(materials));
            if (tool.isEmpty()) {
                return ItemStack.EMPTY;
            }
            tool.setCount(Math.max(1, recipe.getOutputCount()));
            if (!marks.isEmpty()) {
                tool.set(Forge.PART_MARKS.get(), new Carved.Parts(marks));
            }
            // a wand or staff built on a doped crystal is tuned to its school (the shard bath, #1123)
            for (ItemStack part : ordered) {
                if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED
                        && !part.is(com.cybersicilian.exile_tinkers.vessel.Vessels.FOCUS_CRYSTAL.get())) continue;
                if (com.cybersicilian.exile_core.chemistry.ShardBath.carry(part, tool)) {
                    break;
                }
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
            if (ForgedTools.apply(stack, ordered(), Optional.of(fit))) {
                stack.rebuildStats();
                stack.updateStack(tool);
            }
            return tool;
        }
    }

    /** Tinkers' arrows: fletched on a bench ({@code station/ArrowPlans}, #2415), so never at the station either. */
    private static final ResourceLocation ARROWS = ResourceLocation.fromNamespaceAndPath("tconstruct", "arrow");

    /**
     * Whether a tool-building recipe is put together by hand on a bench: any built from parts (tools, armour, shuriken,
     * with any extra items the recipe asks laid beside them; #2559), but arrows, which {@code station.ArrowPlans}
     * fletches. The Tinker Station is retired, so nothing is left for its menu.
     */
    public static boolean byHand(ToolBuildingRecipe recipe) {
        return !recipe.getToolParts().isEmpty()
                && !BuiltInRegistries.ITEM.getKey(recipe.getOutput().asItem()).equals(ARROWS);
    }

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
        return isPart(stack) || SOURCES.stream().anyMatch(s -> s.lays(stack, laid)) || (!laid.isEmpty() && isExtra(stack));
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

    /**
     * A recipe's parts, each as a test for a laid stack (that part, of a material it can be made of), then its extra
     * items.
     */
    static List<Predicate<ItemStack>> partsOf(ToolBuildingRecipe recipe) {
        List<Predicate<ItemStack>> out = new ArrayList<>();
        for (IToolPart part : recipe.getToolParts()) {
            out.add(stack -> stack.is(part.asItem())
                    && part.canUseMaterial(IMaterialItem.getMaterialFromStack(stack).getId()));
        }
        for (Ingredient extra : recipe.getExtraRequirements()) {
            out.add(extra);
        }
        return out;
    }

    /**
     * Whether the stack is an extra item some hand-built recipe asks laid beside its parts, so it can be laid on a
     * bench. Asked of the server's recipes; false where there is none (the client, which the server then corrects).
     */
    static boolean isExtra(ItemStack stack) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || stack.isEmpty()) {
            return false;
        }
        for (RecipeHolder<ITinkerStationRecipe> holder
                : server.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            if (holder.value() instanceof ToolBuildingRecipe recipe && byHand(recipe)
                    && recipe.getExtraRequirements().stream().anyMatch(extra -> extra.test(stack))) {
                return true;
            }
        }
        return false;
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
