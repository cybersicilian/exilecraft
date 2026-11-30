package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.recipes.IdPatterns;
import com.cybersicilian.exile.rules.recipes.ReachRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Recipes that belong to a skill rather than to their station, from {@code data/<ns>/exile/recipe_skills/*.json}:
 * <pre>{ "skill": "farming", "level": 10, "xp": 4, "recipes": ["fruitsdelight:graft/*"] }</pre>
 * A rule's {@code level} is soft by default ({@link ReachRules}, Ian 2026-11-30: only bosses hard-gate): below it the
 * recipe still crafts, but each craft may botch, spending the ingredients for nothing but the XP, likelier the
 * further short. {@code "hard": true} refuses it below the level instead (with a line saying what it needs); keep that
 * for a boss rung's own key. A named recipe trains that skill in place of the station's, with {@code xp} per craft or,
 * without one, the station's per-ingredient XP. Recipes are ids or globs ({@link IdPatterns}). Opt-in: the ledger's skill and level columns
 * are not read here, only the recipes a file names ({@code tools/progression/pacing.py} writes the pacing keys'
 * file). The first rule naming a recipe wins.
 */
public final class RecipeSkills extends SimpleJsonResourceReloadListener {
    public static final RecipeSkills INSTANCE = new RecipeSkills();

    public record Rule(Skill skill, int level, double xp, boolean hard, IdPatterns recipes) {
        /** Whether a crafter at this skill level may craft it at all: always, unless the rule is hard. */
        public boolean allows(int skillLevel) { return !hard || skillLevel >= level; }

        public boolean allows(ServerPlayer player) { return allows(ExileXp.of(player).level(skill)); }

        /** How far a crafter at this skill level reaches for it, and the chance a craft botches. */
        public ReachRules.Reach reach(int skillLevel) { return ReachRules.assess(level, skillLevel, ReachRules.Config.DEFAULTS); }

        public ReachRules.Reach reach(ServerPlayer player) { return reach(ExileXp.of(player).level(skill)); }
    }

    private final List<Rule> rules = new ArrayList<>();

    private RecipeSkills() { super(new Gson(), "exile/recipe_skills"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        rules.clear();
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
        ExileCore.LOGGER.info("Exile Core: {} recipe skill rules", rules.size());
    }

    /** The rule naming this recipe, or null. */
    @Nullable
    public Rule rule(ResourceLocation recipe) {
        String id = recipe.toString();
        for (Rule r : rules) if (r.recipes().matches(id)) return r;
        return null;
    }

    /** Tells the player what the recipe needs and shakes the station. */
    static void refuse(ServerPlayer player, BlockPos at, Rule rule) {
        player.displayClientMessage(Component.translatable("exile_core.recipe_skill.needs",
                com.cybersicilian.exile_core.skills.SkillTable.name(rule.skill().id()), rule.level()), true);
        Cue.no(player, at);
    }

    /** Tells the player a craft botched and what level steadies it. */
    static void botched(ServerPlayer player, BlockPos at, Rule rule) {
        player.displayClientMessage(Component.translatable("exile_core.recipe_skill.botched",
                com.cybersicilian.exile_core.skills.SkillTable.name(rule.skill().id()), rule.level()), true);
        Cue.no(player, at);
    }
}
