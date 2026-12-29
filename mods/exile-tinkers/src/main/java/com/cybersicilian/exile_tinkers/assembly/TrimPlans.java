package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.progress.CutItems;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.modules.cosmetic.TrimModule;
import slimeknights.tconstruct.tools.recipe.ArmorTrimRecipe;

/**
 * Armor trims inlaid by hand on the assembly bench (Ian, 2026-11-29: "trims should also be manually applied like
 * assembly and materially affect the look"). Sneak-use a piece of Tinkers armor on a bench to lay it, lay a trim
 * template and a trim material beside it, and strike them in with a hammer like a tool's joint. The Tinker Station no
 * longer trims ({@code data/tconstruct/recipe/tools/modifiers/slotless/trim.json} is switched off); the trim itself is
 * Neo Tinkers' own ({@link ArmorTrimRecipe}, read here as a rule, not as a loaded recipe).
 *
 * <p>The fit shows on the trim. A Superior or better strike leaves a clean inlay; a looser one adds
 * {@link #INLAY_LOOSE} (gaps and lifted burrs along the trim line) and a Rough one {@link #INLAY_ASKEW} (a stretch of the
 * line set a pixel off, with the gaps and burrs). Both are look-only modifiers drawn in the trim's own metal: on the item
 * by a tinted overlay, worn by a trim pattern of ours ({@code exile_tinkers:inlay_<look>/<vanilla pattern>}) recoloured
 * like any trim. Art and data come from {@code tools/gen_trim_inlay.py}.
 */
public final class TrimPlans implements PlanSource {
    public static final TrimPlans INSTANCE = new TrimPlans();
    public static final ResourceLocation PLAN = ExileTinkers.id("trim");
    public static final ModifierId INLAY_LOOSE = new ModifierId(ExileTinkers.id("inlay_loose"));
    public static final ModifierId INLAY_ASKEW = new ModifierId(ExileTinkers.id("inlay_askew"));
    /** Trim materials whose palette the worn inlay textures were made with; others show the inlay on the item only. */
    public static final TagKey<Item> INLAY_PALETTES =
            TagKey.create(Registries.ITEM, ExileTinkers.id("inlay_trim_materials"));

    private static final Predicate<ItemStack> TEMPLATE = s -> s.is(ItemTags.TRIM_TEMPLATES) && !CutItems.cut(s);
    private static final Predicate<ItemStack> MATERIAL = s -> s.is(ItemTags.TRIM_MATERIALS);
    private static ArmorTrimRecipe rule;

    private TrimPlans() {
    }

    /** Whether the stack is a built piece of Tinkers armor that takes a trim. */
    public static boolean isArmor(ItemStack stack) {
        return stack.is(TinkerTags.Items.TRIM) && ToolStack.isInitialized(stack);
    }

    /** Test the primary inlay against the live material tag. Fit overlays carry no independent effects. */
    public static boolean hasMaterial(ItemStack stack, RegistryAccess registries, TagKey<TrimMaterial> tag) {
        if (!isArmor(stack)) return false;
        ToolStack tool = ToolStack.from(stack);
        ModifierId trim = TinkerModifiers.trim.getId();
        if (tool.getModifierLevel(trim) <= 0) return false;
        ResourceLocation id = ResourceLocation.tryParse(tool.getPersistentData().getString(TrimModule.materialKey(trim)));
        return id != null && registries.registryOrThrow(Registries.TRIM_MATERIAL)
                .getHolder(ResourceKey.create(Registries.TRIM_MATERIAL, id))
                .map(material -> material.is(tag)).orElse(false);
    }

    @Override
    public boolean starts(ItemStack stack) {
        return isArmor(stack);
    }

    @Override
    public boolean lays(ItemStack stack, List<ItemStack> laid) {
        if (laid.isEmpty()) {
            return isArmor(stack);
        }
        return laid.stream().anyMatch(TrimPlans::isArmor) && (TEMPLATE.test(stack) || MATERIAL.test(stack));
    }

    @Override
    public List<Plan> plans(Level level, List<ItemStack> laid) {
        Optional<List<ItemStack>> ordered = ToolPlans.match(List.of(TrimPlans::isArmor, TEMPLATE, MATERIAL), laid);
        if (ordered.isEmpty()) {
            return List.of();
        }
        List<ItemStack> pieces = ordered.get();
        RecipeResult<LazyToolStack> result = rule().getValidatedResult(
                new Laid(pieces.get(0), pieces.subList(1, 3)), level.registryAccess());
        if (!result.isSuccess()) {
            return List.of();
        }
        return List.of(new TrimPlan(pieces, result.getResult().getStack(), level.registryAccess()));
    }

    /** The look a fit leaves on the inlay: the tool-fit thresholds ({@link ForgedTools#fitModifier}), as inlays. */
    public static Optional<ModifierId> inlayFor(ForgeQuality fit) {
        return ForgedTools.fitModifier(fit).map(id -> id.equals(ForgedTools.FIT_ASKEW) ? INLAY_ASKEW : INLAY_LOOSE);
    }

    /** Neo Tinkers' trim rule; made once, on first use, since making it registers the trim as a recipe modifier. */
    private static synchronized ArmorTrimRecipe rule() {
        if (rule == null) {
            rule = new ArmorTrimRecipe(PLAN);
        }
        return rule;
    }

    /** Armor, template and material on the bench, trimmed: {@link #build} is the clean trim, {@link #finish} the inlay. */
    record TrimPlan(List<ItemStack> pieces, ItemStack trimmed, RegistryAccess registries) implements Plan {
        @Override
        public ResourceLocation id() {
            return PLAN;
        }

        @Override
        public Item output() {
            return trimmed.getItem();
        }

        @Override
        public List<ItemStack> ordered() {
            return List.of(pieces.getFirst());
        }

        @Override
        public ItemStack build() {
            return trimmed.copy();
        }

        @Override
        public ItemStack finish(ForgeQuality fit) {
            ItemStack out = trimmed.copy();
            Optional<ModifierId> inlay = inlayFor(fit);
            if (inlay.isEmpty()) {
                return out;
            }
            ToolStack tool = ToolStack.from(out);
            ModDataNBT data = tool.getPersistentData();
            ModifierId trim = TinkerModifiers.trim.getId();
            ResourceLocation pattern = ResourceLocation.tryParse(data.getString(TrimModule.patternKey(trim)));
            String material = data.getString(TrimModule.materialKey(trim));
            tool.addModifier(inlay.get(), 1);
            data.putString(TrimModule.materialKey(inlay.get()), material);   // the item overlay, tinted by it
            ResourceLocation worn = pattern == null ? null
                    : ExileTinkers.id(inlay.get().getPath() + "/" + pattern.getPath());
            if (worn != null && "minecraft".equals(pattern.getNamespace()) && pieces.get(2).is(INLAY_PALETTES)
                    && registries.registryOrThrow(Registries.TRIM_PATTERN).containsKey(worn)) {
                data.putString(TrimModule.patternKey(inlay.get()), worn.toString());   // the worn overlay
            }
            tool.rebuildStats();
            tool.updateStack(out);
            return out;
        }
    }

    /** The bench's pieces as Tinkers' trim rule reads a station: the armor in the middle, template and ingot beside. */
    private record Laid(ItemStack armor, List<ItemStack> inputs) implements ITinkerStationContainer {
        @Override
        public ItemStack getTinkerableStack() {
            return armor;
        }

        @Override
        public ItemStack getInput(int index) {
            return index < inputs.size() ? inputs.get(index) : ItemStack.EMPTY;
        }

        @Override
        public int getInputCount() {
            return inputs.size();
        }

        @Override
        public MaterialRecipe getInputMaterial(int index) {
            return null;
        }
    }
}
