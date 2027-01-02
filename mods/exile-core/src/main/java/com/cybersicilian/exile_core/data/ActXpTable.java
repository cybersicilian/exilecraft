package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * XP for acts that aren't breaking a block or running a machine (#99): a cast, an inscription, a summoning, from
 * {@code data/<ns>/exile/act_xp/*.json}:
 * <pre>{ "irons_spellbooks:cast": { "skill": "channeling", "xp": 2, "per_level": 1 },
 *   "irons_spellbooks:summon_vex": { "skill": "summoning", "xp": 3, "per_level": 1 } }</pre>
 * A mod's hook names its act and, when it has one, the act's subject (a spell id): the subject's own row wins over the
 * act's, so a summon spell trains Summoning instead of Channeling. An act trains each skill its row names, through
 * {@link ExileXp#award} (fake players train nothing there). An act with no row trains nothing.
 */
public final class ActXpTable extends SimpleJsonResourceReloadListener {
    public static final ActXpTable INSTANCE = new ActXpTable();

    /** One act's row: {@code xp + per_level x level} to each of {@code skills} (a {@code "skill"} may be a list). */
    public record Act(List<Skill> skills, double xp, double perLevel) {
        public Skill skill() { return skills.get(0); }

        public double at(int level) { return xp + perLevel * Math.max(0, level); }
    }

    private volatile VariantTable<Act> acts = new VariantTable<>();

    private ActXpTable() { super(new Gson(), "exile/act_xp"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        var out = new VariantTable<Act>();
        var profiles = new ObjectOpenHashSet<Act>();
        files.forEach((file, json) -> {
            try {
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                    if (e.getKey().startsWith("_")) continue;
                    JsonObject o = e.getValue().getAsJsonObject();
                    out.put(ResourceLocation.parse(e.getKey()), profiles.addOrGet(new Act(JsonTables.skills(o, null),
                            JsonTables.num(o, "xp", 0), JsonTables.num(o, "per_level", 0))));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad act XP file {}: {}", file, ex.getMessage());
            }
        });
        acts = out;
    }

    /** The row for this act and subject: the subject's own, else the act's, else null. */
    @Nullable
    public static Act of(ResourceLocation act, @Nullable ResourceLocation subject) {
        Act a = subject == null ? null : INSTANCE.acts.get(subject);
        return a != null ? a : INSTANCE.acts.get(act);
    }

    /** Pays one act at {@code level} (a spell's level, 0 when it has none); returns the XP given. */
    public static long award(ServerPlayer player, ResourceLocation act, @Nullable ResourceLocation subject, int level) {
        return award(player, act, subject, level, s -> 1);
    }

    /** As {@link #award}, each skill's XP times {@code scale} of it (a kill's level gap for that skill, say). */
    public static long award(ServerPlayer player, ResourceLocation act, @Nullable ResourceLocation subject, int level,
            java.util.function.ToDoubleFunction<Skill> scale) {
        Act a = of(act, subject);
        if (a == null || a.at(level) <= 0) return 0;
        long given = 0;
        for (Skill s : a.skills()) given += ExileXp.award(player, s, a.at(level) * scale.applyAsDouble(s));
        return given;
    }
}
