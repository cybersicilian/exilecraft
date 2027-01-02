package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.PlanSource;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Guns as plans on the assembly bench, from data: {@code data/<ns>/exile_tinkers/gun_plans/<gun>.json}.
 *
 * <pre>{@code {"output": "irons_artifice:musket", "act": 1, "damage": 1.5, "fittings": [{"item": "minecraft:flint"}]}}</pre>
 *
 * Every gun is a barrel, a lock and a stock ({@link GunBuild#parts()}) plus its fittings (ingredients: a Create part,
 * an air tank, clockwork components), which carry its act: {@code act} is recorded for the ledger and viewers, the
 * fittings' own recipes are the gate. A plan whose output isn't registered (its mod absent) or whose fittings don't
 * parse is skipped. The finished gun carries {@link GunBuild} and is handed to its mod's {@link GunAdapter}.
 * {@code damage} (1 when absent) is the kind's own factor on its mod's damage, so each gun sits on its act's road
 * (docs/progression/balance.md; the yardstick reads the same field); the adapters apply it with the parts' scale.
 */
public final class GunPlans extends SimpleJsonResourceReloadListener implements PlanSource {
    public static final GunPlans INSTANCE = new GunPlans();

    /** A gun plan as data. */
    public record Spec(ResourceLocation id, Item output, int act, List<Ingredient> fittings, double damage) {
    }

    private volatile List<Spec> specs = List.of();

    private GunPlans() {
        super(new Gson(), "exile_tinkers/gun_plans");
    }

    public List<Spec> specs() {
        return specs;
    }

    /** The damage factor of this gun kind's plan; 1 for a gun with no plan or a plan that names none. */
    public double damage(Item gun) {
        for (Spec spec : specs) {
            if (spec.output() == gun) {
                return spec.damage();
            }
        }
        return 1.0;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Spec> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            parse(e.getKey(), e.getValue().getAsJsonObject()).ifPresent(out::add);
        }
        specs = List.copyOf(out);
        ExileTinkers.LOGGER.info("Gun plans: {} of {} loaded", out.size(), files.size());
    }

    private static Optional<Spec> parse(ResourceLocation id, JsonObject json) {
        ResourceLocation outId = ResourceLocation.parse(json.get("output").getAsString());
        Optional<Item> output = BuiltInRegistries.ITEM.getOptional(outId);
        if (output.isEmpty()) {
            return Optional.empty();   // its mod isn't loaded
        }
        List<Ingredient> fittings = new ArrayList<>();
        for (JsonElement f : json.has("fittings") ? json.getAsJsonArray("fittings") : new com.google.gson.JsonArray()) {
            var parsed = Ingredient.CODEC_NONEMPTY.parse(JsonOps.INSTANCE, f);
            if (parsed.isError()) {
                ExileTinkers.LOGGER.warn("Gun plan {} skipped: fitting {} ({})", id, f, parsed.error().get().message());
                return Optional.empty();
            }
            fittings.add(parsed.getOrThrow());
        }
        double damage = json.has("damage") ? Math.max(0.1, Math.min(4.0, json.get("damage").getAsDouble())) : 1.0;
        return Optional.of(new Spec(id, output.get(), json.has("act") ? json.get("act").getAsInt() : 0, fittings,
                damage));
    }

    /** Shared by exact assembly and the bench's missing-ingredient cue. */
    public static List<Predicate<ItemStack>> inputs(Spec spec) {
        List<Predicate<ItemStack>> wanted = new ArrayList<>();
        for (Item part : GunBuild.parts()) {
            wanted.add(stack -> stack.is(part) && part instanceof IMaterialItem m
                    && m.canUseMaterial(IMaterialItem.getMaterialFromStack(stack).getId()));
        }
        wanted.addAll(spec.fittings());
        return wanted;
    }

    @Override
    public List<Plan> plans(Level level, List<ItemStack> laid) {
        List<Plan> out = new ArrayList<>();
        for (Spec spec : specs) {
            ToolPlans.match(inputs(spec), laid).ifPresent(ordered ->
                    out.add(new GunPlan(spec, ordered.subList(0, GunBuild.parts().size()), level.registryAccess())));
        }
        return out;
    }

    /** A fitting goes beside the parts already laid, never on an empty bench (a bench starts with a part, #2920). */
    @Override
    public boolean lays(ItemStack stack, List<ItemStack> laid) {
        return !laid.isEmpty() && specs.stream().anyMatch(s -> s.fittings().stream().anyMatch(f -> f.test(stack)));
    }

    /** A gun the laid parts make. */
    public record GunPlan(Spec spec, List<ItemStack> ordered, HolderLookup.Provider registries) implements Plan {
        @Override
        public com.cybersicilian.exile.rules.Skill skill() { return com.cybersicilian.exile.rules.Skill.GUNSMITHING; }

        @Override
        public int tolerance(int drive) {
            // Finish barrel, lock and stock in plan order. Cast blanks need the same trimming as Rough work.
            if (drive >= ordered.size()) return 2;
            return finishingTolerance(ordered.get(drive));
        }

        public static int finishingTolerance(ItemStack part) {
            var made = part.get(com.cybersicilian.exile_tinkers.forge.Forge.FORGED.get());
            if (made == null) return 1;
            return switch (made.quality()) {
                case ROUGH -> 1;
                case PLAIN -> 2;
                case FINE, SUPERIOR, MASTERWORK -> 3;
            };
        }

        @Override
        public ResourceLocation id() {
            return spec.id();
        }

        @Override
        public Item output() {
            return spec.output();
        }

        @Override
        public ItemStack build() {
            return new ItemStack(spec.output());
        }

        @Override
        public ItemStack finish(ForgeQuality fit) {
            ItemStack gun = build();
            Gunsmith.rebuild(gun, GunBuild.of(ordered, fit), registries);
            return gun;
        }
    }
}
