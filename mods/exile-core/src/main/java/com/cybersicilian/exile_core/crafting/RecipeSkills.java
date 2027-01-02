package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.recipes.IdPatterns;
import com.cybersicilian.exile.rules.recipes.ReachRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.data.ExileXp;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * Recipes that belong to a skill rather than to their station, from {@code data/<ns>/exile/recipe_skills/*.json}:
 * <pre>{ "skill": "farming", "level": 10, "xp": 4, "recipes": ["fruitsdelight:graft/*"] }</pre>
 * A rule's {@code level} is soft by default ({@link ReachRules}, README rule 12: soft by default): below it the
 * recipe still crafts, but each craft may botch, spending the ingredients for nothing but the XP, likelier the
 * further short. {@code "hard": true} refuses it below the level instead (with a line saying what it needs); use it
 * where a lock is the point. A named recipe trains that skill in place of the station's, with {@code xp} per craft or,
 * without one, the station's per-ingredient XP. Recipes are ids or globs ({@link IdPatterns}). Opt-in: the ledger's skill and level columns
 * are not read here, only the recipes a file names ({@code tools/progression/pacing.py} writes the pacing keys'
 * file). The first rule naming a recipe wins.
 */
public final class RecipeSkills extends SimpleJsonResourceReloadListener {
    public static final RecipeSkills INSTANCE = new RecipeSkills();

    public record Rule(Skill skill, int level, double xp, boolean hard, IdPatterns recipes) {
        /** Whether a crafter at this skill level may craft it at all: always, unless the rule is hard. */
        public boolean allows(int skillLevel) { return !hard || skillLevel >= level; }

        public boolean allows(ServerPlayer player) { return allows(effective(player)); }

        /** How far a crafter at this skill level reaches for it, and the chance a craft botches. */
        public ReachRules.Reach reach(int skillLevel) { return ReachRules.assess(level, skillLevel, ReachRules.Config.DEFAULTS); }

        public ReachRules.Reach reach(ServerPlayer player) { return reach(effective(player)); }

        private int effective(ServerPlayer player) {
            int ease = (int) Math.floor(Math.max(0.0,
                    com.cybersicilian.exile_core.skills.SkillStats.hook(player, com.cybersicilian.exile_core.skills.SkillStats.REACH_EASE)) + 1e-6);
            return com.cybersicilian.exile_core.skills.Teaching.level(player,skill) + ease;
        }
    }

    private volatile IdPatterns.Index<Rule> current = new IdPatterns.Index<>(List.of(), Rule::recipes);

    /**
     * A levelled rule as the Ledger's skill page draws it (Ian, 2026-12-04): its level, whether it is a hard lock, and
     * the items its recipes make, by recipe id (the first is its icon).
     */
    public record Shown(Skill skill, int level, boolean hard, List<ResourceLocation> items) {}

    private Map<Skill, List<Shown>> shown = Map.of();
    @Nullable
    private java.util.Collection<RecipeHolder<?>> shownFor;

    private RecipeSkills() { super(new Gson(), "exile/recipe_skills"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Rule> rules = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                Skill skill = Skill.named(o.get("skill").getAsString());
                List<String> ids = new ArrayList<>();
                o.getAsJsonArray("recipes").forEach(r -> ids.add(r.getAsString()));
                rules.add(new Rule(skill, o.has("level") ? o.get("level").getAsInt() : 0,
                        o.has("xp") ? o.get("xp").getAsDouble() : 0,
                        o.has("hard") && o.get("hard").getAsBoolean(), new IdPatterns(ids)));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad recipe skill file {}: {}", file, ex.getMessage());
            }
        });
        current = new IdPatterns.Index<>(rules, Rule::recipes);
        shownFor = null;
        ExileCore.LOGGER.info("Exile Core: {} recipe skill rules", rules.size());
    }

    /** The rule naming this recipe, or null. */
    @Nullable
    public Rule rule(ResourceLocation recipe) {
        return current.match(recipe.getNamespace(), recipe.getPath());
    }

    /** The skill's levelled rules that make something, in level order; worked out once per recipe set. */
    public List<Shown> shown(Skill skill, RecipeManager recipes, HolderLookup.Provider registries) {
        var edition = recipes.getRecipes();
        if (shownFor != edition) {
            shown = resolve(recipes, registries).stream().collect(java.util.stream.Collectors.groupingBy(
                    Shown::skill, java.util.stream.Collectors.toUnmodifiableList()));
            shownFor = edition;
        }
        return shown.getOrDefault(skill, List.of());
    }

    /** Each recipe goes to the first rule naming it (as {@link #rule} does); a rule with no level or no items is left out. */
    private List<Shown> resolve(RecipeManager recipes, HolderLookup.Provider registries) {
        var snapshot = current;
        List<Rule> rules = snapshot.rows();
        List<LinkedHashSet<ResourceLocation>> made = new ArrayList<>();
        for (int i = 0; i < rules.size(); i++) made.add(new LinkedHashSet<>());
        List<RecipeHolder<?>> all = new ArrayList<>(recipes.getRecipes());
        all.sort((a, b) -> a.id().toString().compareTo(b.id().toString()));
        for (RecipeHolder<?> h : all) {
            int i = snapshot.first(h.id().getNamespace(), h.id().getPath());
            if (i < 0 || rules.get(i).level() <= 0) continue;
            ItemStack out = result(h, registries);
            if (!out.isEmpty()) made.get(i).add(BuiltInRegistries.ITEM.getKey(out.getItem()));
        }
        List<Shown> out = new ArrayList<>();
        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            if (r.level() > 0 && !made.get(i).isEmpty()) out.add(new Shown(r.skill(), r.level(), r.hard(), List.copyOf(made.get(i))));
        }
        out.sort((a, b) -> Integer.compare(a.level(), b.level()));
        return List.copyOf(out);
    }

    private static ItemStack result(RecipeHolder<?> h, HolderLookup.Provider registries) {
        try {
            return h.value().getResultItem(registries);
        } catch (RuntimeException ex) {   // a special recipe with no fixed result
            return ItemStack.EMPTY;
        }
    }

    /** The hint trigger a refused or botched craft fires (subject: the skill), so the Ledger's Notes say why once. */
    static final String HINT = "exile_core:recipe_skill";

    /** A craft beyond the player's skill: the station knocks, and the first time the Notes say why. */
    public static void refuse(ServerPlayer player, BlockPos at, Rule rule) {
        Cue.no(player, at, Why.UNSKILLED);
        ExileHints.fire(player, HINT, rule.skill().id());
    }

    /** A craft that botched: the knock at the station, and the first time the Notes say practice steadies it. */
    public static void botched(ServerPlayer player, BlockPos at, Rule rule) {
        Cue.no(player, at, Why.UNSKILLED);
        ExileHints.fire(player, HINT, rule.skill().id());
    }
}
