package com.cybersicilian.exile_tinkers.prefab;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.artefact.ArtefactSpecs;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.PlanSource;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Prefabs as plans on the assembly bench, from data: {@code data/<ns>/exile_tinkers/prefab_plans/<id>.json}.
 *
 * <pre>{@code {"output": "exile_tinkers:divine_helmet", "act": 4, "skill": "smithing",
 *  "parts": ["tconstruct:helmet_plating", "tconstruct:maille"],
 *  "fittings": [{"tag": "c:ingots/gold"}, {"tag": "c:ingots/gold"}],
 *  "technique": "exile_tinkers:celestial_solaris"}}</pre>
 *
 * The output is any Tinkers item ({@link IModifiable}); each laid part gives the material at its index in the output's
 * tool definition, so {@code parts} follows that definition's order. Fittings are consumed but not graded, and they
 * carry the act ({@code act} is for the ledger and viewers). The finished piece takes the grade, temper and fit
 * modifiers of any Tinkers tool ({@link ForgedTools#apply}). A plan whose output, parts or fittings don't resolve is
 * skipped, so a plan for an absent mod's set costs nothing. {@code technique} (optional) names the Exile Core technique
 * ({@code data/<ns>/exile/techniques}, {@code docs/techniques.md}) the piece's born skill plays; its use-key hook
 * reads it with {@link #techniqueFor} and passes it to {@code Techniques.play} (the celestial prefabs, #1454).
 */
public final class PrefabPlans extends SimpleJsonResourceReloadListener implements PlanSource {
    public static final PrefabPlans INSTANCE = new PrefabPlans();

    /** A prefab plan as data. */
    public record Spec(ResourceLocation id, IModifiable output, int act, Skill skill, List<IMaterialItem> parts,
                       List<Ingredient> fittings, Optional<ResourceLocation> technique) {
    }

    private volatile List<Spec> specs = List.of();

    private PrefabPlans() {
        super(new Gson(), "exile_tinkers/prefab_plans");
    }

    public List<Spec> specs() {
        return specs;
    }

    /** The technique a prefab of this item plays for its born skill, if its plan names one. */
    public static Optional<ResourceLocation> techniqueFor(Item item) {
        return INSTANCE.specs.stream().filter(s -> s.output().asItem() == item)
                .flatMap(s -> s.technique().stream()).findFirst();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Spec> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            parse(e.getKey(), e.getValue().getAsJsonObject()).ifPresent(out::add);
        }
        specs = List.copyOf(out);
        ExileTinkers.LOGGER.info("Prefab plans: {} of {} loaded", out.size(), files.size());
    }

    static Optional<Spec> parse(ResourceLocation id, JsonObject json) {
        Optional<Item> output = item(json.get("output").getAsString());
        if (output.isEmpty() || !(output.get() instanceof IModifiable modifiable)) {
            return Optional.empty();
        }
        List<IMaterialItem> parts = new ArrayList<>();
        for (JsonElement p : json.getAsJsonArray("parts")) {
            Optional<Item> part = item(p.getAsString());
            if (part.isEmpty() || !(part.get() instanceof IMaterialItem material)) {
                ExileTinkers.LOGGER.warn("Prefab plan {} skipped: {} is not a Tinkers part", id, p);
                return Optional.empty();
            }
            parts.add(material);
        }
        List<Ingredient> fittings = new ArrayList<>();
        for (JsonElement f : json.has("fittings") ? json.getAsJsonArray("fittings") : new JsonArray()) {
            var parsed = Ingredient.CODEC_NONEMPTY.parse(JsonOps.INSTANCE, f);
            if (parsed.isError()) {
                ExileTinkers.LOGGER.warn("Prefab plan {} skipped: fitting {} ({})", id, f, parsed.error().get().message());
                return Optional.empty();
            }
            fittings.add(parsed.getOrThrow());
        }
        Skill skill = json.has("skill") ? Skill.byId(json.get("skill").getAsString()).orElse(Skill.SMITHING)
                : Skill.SMITHING;
        return Optional.of(new Spec(id, modifiable, json.has("act") ? json.get("act").getAsInt() : 0, skill,
                List.copyOf(parts), List.copyOf(fittings),
                json.has("technique") ? Optional.of(ResourceLocation.parse(json.get("technique").getAsString()))
                        : Optional.empty()));
    }

    private static Optional<Item> item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id));
    }

    @Override
    public List<Plan> plans(Level level, List<ItemStack> laid) {
        List<Plan> out = new ArrayList<>();
        for (Spec spec : specs) {
            if (ArtefactSpecs.INSTANCE.craftedBy(spec.id()).isPresent()) continue;   // an Artefact's plan (ArtefactPlans)
            match(spec, laid).ifPresent(out::add);
        }
        return out;
    }

    /** The prefab {@code spec} makes of the laid stacks, if they are its parts and fittings. */
    public static Optional<PrefabPlan> match(Spec spec, List<ItemStack> laid) {
        List<Predicate<ItemStack>> wanted = new ArrayList<>();
        for (IMaterialItem part : spec.parts()) {
            wanted.add(stack -> stack.is(part.asItem())
                    && part.canUseMaterial(IMaterialItem.getMaterialFromStack(stack).getId()));
        }
        wanted.addAll(spec.fittings());
        return ToolPlans.match(wanted, laid).map(ordered -> new PrefabPlan(spec, ordered.subList(0, spec.parts().size())));
    }

    /** A fitting goes beside the parts already laid, never on an empty bench (a bench starts with a part, #2920). */
    @Override
    public boolean lays(ItemStack stack, List<ItemStack> laid) {
        return !laid.isEmpty() && specs.stream().anyMatch(s -> s.fittings().stream().anyMatch(f -> f.test(stack)));
    }

    /** A prefab the laid parts make; {@code parts} are the graded parts in the output's material order. */
    public record PrefabPlan(Spec spec, List<ItemStack> parts) implements Plan {
        @Override
        public ResourceLocation id() {
            return spec.id();
        }

        @Override
        public Item output() {
            return spec.output().asItem();
        }

        @Override
        public List<ItemStack> ordered() {
            return parts;
        }

        @Override
        public Skill skill() {
            return spec.skill();
        }

        /** The piece, of the parts' materials; empty if Tinkers refuses them. */
        @Override
        public ItemStack build() {
            List<MaterialVariant> materials = new ArrayList<>();
            for (ItemStack part : parts) {
                materials.add(MaterialVariant.of(IMaterialItem.getMaterialFromStack(part)));
            }
            return ToolBuildHandler.buildItemFromMaterials(spec.output(), new MaterialNBT(materials));
        }

        /** The piece with the grade, temper and fit modifiers its parts and fit call for, as any Tinkers tool. */
        @Override
        public ItemStack finish(ForgeQuality fit) {
            ItemStack piece = build();
            if (piece.isEmpty()) {
                return piece;
            }
            ToolStack tool = ToolStack.from(piece);
            if (ForgedTools.apply(tool, parts, Optional.of(fit))) {
                tool.rebuildStats();
                tool.updateStack(piece);
            }
            return piece;
        }
    }
}
