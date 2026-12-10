package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;

/**
 * The forms table, {@code data/<ns>/exile/forms/<form>.json}: what each transformation is to the general systems.
 * <pre>{ "skill": "vampire", "discover_xp": 20, "needs_off": true, "silver_bane": true,
 *   "brew": "turn_vampire", "cure": "cure_vampirism",
 *   "carriers": "exile_core:forms/werewolf_carriers", "carrier_chance": 0.25, "carrier_at_night": true }</pre>
 * <ul>
 *   <li>{@code skill}: the form's own skill. Its tree shows in the Ledger and the level-up draft only while the player
 *   has the form, and taking the form for the first time discovers it with {@code discover_xp}.</li>
 *   <li>{@code needs_off}: the form has no bodily needs ({@link com.cybersicilian.exile_core.body.Needs}).</li>
 *   <li>{@code silver_bane}: silver oil bites it as it bites the undead.</li>
 *   <li>{@code brew} / {@code cure}: alchemy instants (the roster's {@code instant}) that give or lift the form.</li>
 *   <li>{@code carriers}: an entity type tag whose hits may pass the form on, at {@code carrier_chance} a hit, and only
 *   at night when {@code carrier_at_night}.</li>
 *   <li>{@code mod_skills}: when another mod keeps the form ({@link Forms#bridge}: Vampirism, Werewolves), that mod's
 *   skills our form skill grants, each at a level of ours, e.g. {@code {"werewolves:beast_form": 45}}: its own skill
 *   points are off by config, so these are its only way in (#3056).</li>
 * </ul>
 * What a player reads on taking or losing a form is hint data ({@code exile/hints/forms.json}, triggers
 * {@code exile_core:form_gained} and {@code form_cured}). A form another mod owns (Goety's lich) leaves {@code brew} and {@code cure} out and registers its own test with
 * {@link Forms#source}. The form's id is its file name.
 */
public final class FormTable extends SimpleJsonResourceReloadListener {
    public static final FormTable INSTANCE = new FormTable();

    /** One form. {@code carriers} is null when no creature passes it on. */
    public record Def(String id, Skill skill, int discoverXp, boolean needsOff, boolean silverBane, String brew,
                      String cure, TagKey<EntityType<?>> carriers, float carrierChance, boolean carrierAtNight,
                      Map<ResourceLocation, Integer> modSkills) {}

    private volatile Map<String, Def> forms = Map.of();
    private volatile Map<Skill, Def> bySkill = Map.of();

    private FormTable() { super(new Gson(), "exile/forms"); }

    public static Collection<Def> all() { return INSTANCE.forms.values(); }

    public static Optional<Def> get(String form) { return Optional.ofNullable(INSTANCE.forms.get(form)); }

    /** The form whose skill this is, or empty for every ordinary skill. */
    public static Optional<Def> ofSkill(Skill s) { return Optional.ofNullable(INSTANCE.bySkill.get(s)); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Def> out = new LinkedHashMap<>();
        Map<Skill, Def> skills = new LinkedHashMap<>();
        files.forEach((file, json) -> {
            try {
                Def d = parse(file.getPath(), json.getAsJsonObject());
                out.put(d.id(), d);
                skills.put(d.skill(), d);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad form file {}: {}", file, ex.getMessage());
            }
        });
        forms = Map.copyOf(out);
        bySkill = Map.copyOf(skills);
        ExileCore.LOGGER.info("Exile Core: {} forms", out.size());
    }

    static Def parse(String id, JsonObject o) {
        String carriers = GsonHelper.getAsString(o, "carriers", "");
        Map<ResourceLocation, Integer> modSkills = new LinkedHashMap<>();
        GsonHelper.getAsJsonObject(o, "mod_skills", new JsonObject()).entrySet()
                .forEach(e -> modSkills.put(ResourceLocation.parse(e.getKey()), e.getValue().getAsInt()));
        return new Def(id, Skill.named(GsonHelper.getAsString(o, "skill")), GsonHelper.getAsInt(o, "discover_xp", 20),
                GsonHelper.getAsBoolean(o, "needs_off", false), GsonHelper.getAsBoolean(o, "silver_bane", false),
                GsonHelper.getAsString(o, "brew", ""), GsonHelper.getAsString(o, "cure", ""),
                carriers.isEmpty() ? null : TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(carriers)),
                GsonHelper.getAsFloat(o, "carrier_chance", 0f), GsonHelper.getAsBoolean(o, "carrier_at_night", false),
                Map.copyOf(modSkills));
    }
}
