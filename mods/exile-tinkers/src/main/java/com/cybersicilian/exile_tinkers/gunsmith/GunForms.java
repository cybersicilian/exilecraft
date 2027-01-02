package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile.rules.gunsmithing.GunForm.Effect;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Gun forms as data (docs/gun-forms.md): {@code data/<ns>/exile_tinkers/gun_forms/<form>.json}.
 *
 * <pre>{@code {"part": "lock", "made": {"forging": "exile_tinkers:parts/gun_lock_kickwell"}, "house": true,
 *  "effects": [{"when": "airborne", "stat": "damage", "multiply": 1.5}]}}</pre>
 *
 * <ul>
 *   <li>{@code part}: {@code barrel}, {@code lock} or {@code stock}.</li>
 *   <li>{@code made}: the row that makes it, {@code forging} (an anvil part row, {@code <ns>:parts/<name>}) or
 *       {@code carving} (a carving row). A part made by that row carries the form ({@link #stamp}). A relic has
 *       none: it only drops.</li>
 *   <li>{@code house}: a lock form that names the gun's maker; its effects are the house's signature.</li>
 *   <li>{@code relic}: {@code {"from": [entity ids]}}, the bosses whose salvage can be this part.</li>
 *   <li>{@code feed}: {@code "cells"} for a form whose gun loads from charge cells, not bullets (the Coil barrel,
 *       #1173; Exile Core {@code gear/ChargeCells}).</li>
 *   <li>{@code effects}: each {@code when} ({@link GunForm.When}), {@code stat} ({@link GunForm.Stat}) and one of
 *       {@code multiply} or {@code add}.</li>
 * </ul>
 * Names and lines are lang keys: {@code exile_tinkers.gun_form.<ns>.<path>} (the word it puts in the gun's name),
 * {@code ….desc} (what it does), and for a relic {@code ….flavour}.
 */
public final class GunForms extends SimpleJsonResourceReloadListener {
    public static final GunForms INSTANCE = new GunForms();

    public enum Part {
        BARREL, LOCK, STOCK;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The part item a form of this kind is laid on. */
        public Item item() {
            return GunBuild.parts().get(ordinal());
        }
    }

    /** A form as data. {@code table} and {@code row} are empty for a relic. */
    public record Spec(ResourceLocation id, Part part, String table, Optional<ResourceLocation> row, boolean house,
                       List<ResourceLocation> relicFrom, List<Effect> effects, boolean cellFed) {
        public boolean relic() {
            return row.isEmpty();
        }

        public String key() {
            return GunForms.key(id);
        }
    }

    /** A form's lang key, from its id alone (the client has no form data). */
    public static String key(ResourceLocation form) {
        return "exile_tinkers.gun_form." + form.getNamespace() + "." + form.getPath().replace('/', '.');
    }

    private volatile List<Spec> specs = List.of();

    private GunForms() {
        super(new Gson(), "exile_tinkers/gun_forms");
    }

    public static List<Spec> all() {
        return INSTANCE.specs;
    }

    public static Optional<Spec> byId(ResourceLocation id) {
        return INSTANCE.specs.stream().filter(s -> s.id().equals(id)).findFirst();
    }

    /** The form a part carries, if any. */
    public static Optional<Spec> of(ItemStack part) {
        ResourceLocation id = part.get(Gunsmith.GUN_FORM.get());
        return id == null ? Optional.empty() : byId(id);
    }

    /** Bonus grades for hand-made gun parts only. The maker still faces the ordinary quality caps. */
    public static double grades(net.minecraft.server.level.ServerPlayer maker, ItemStack part) {
        return GunBuild.parts().contains(part.getItem()) ? ExileSkills.bonus(maker, "gunsmithing.quality") : 0;
    }

    /** Marks a part just made by a row ({@code "forging"} or {@code "carving"}) with that row's form, if it has one. */
    public static void stamp(ItemStack made, String table, ResourceLocation row) {
        for (Spec s : INSTANCE.specs) {
            if (s.table().equals(table) && s.row().filter(row::equals).isPresent() && made.is(s.part().item())) {
                made.set(Gunsmith.GUN_FORM.get(), s.id());
                return;
            }
        }
    }

    /** The forms of a part kind that salvage can be: made ones, or relics of this boss. */
    public static List<Spec> salvage(Part part, Optional<EntityType<?>> boss) {
        Optional<ResourceLocation> bossId = boss.map(EntityType::getKey);
        return INSTANCE.specs.stream().filter(s -> s.part() == part)
                .filter(s -> bossId.isPresent() ? s.relicFrom().contains(bossId.get()) : !s.relic())
                .toList();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Spec> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            try {
                out.add(parse(e.getKey(), e.getValue().getAsJsonObject()));
            } catch (RuntimeException ex) {
                ExileTinkers.LOGGER.error("Gun form {} skipped: {}", e.getKey(), ex.getMessage());
            }
        }
        specs = List.copyOf(out);
        ExileTinkers.LOGGER.info("Gun forms: {} of {} loaded", out.size(), files.size());
    }

    static Spec parse(ResourceLocation id, JsonObject json) {
        Part part = Part.valueOf(json.get("part").getAsString().toUpperCase(Locale.ROOT));
        String table = "";
        Optional<ResourceLocation> row = Optional.empty();
        if (json.has("made")) {
            JsonObject made = json.getAsJsonObject("made");
            table = made.has("forging") ? "forging" : "carving";
            row = Optional.of(ResourceLocation.parse(made.get(table).getAsString()));
        }
        List<ResourceLocation> from = new ArrayList<>();
        if (json.has("relic")) {
            json.getAsJsonObject("relic").getAsJsonArray("from")
                    .forEach(f -> from.add(ResourceLocation.parse(f.getAsString())));
        }
        if (row.isEmpty() && from.isEmpty()) {
            throw new IllegalArgumentException("a form needs a made row or relic sources");
        }
        List<Effect> effects = new ArrayList<>();
        for (JsonElement el : json.has("effects") ? json.getAsJsonArray("effects") : new com.google.gson.JsonArray()) {
            JsonObject fx = el.getAsJsonObject();
            String when = fx.has("when") ? fx.get("when").getAsString() : "always";
            GunForm.When w = GunForm.When.byId(when)
                    .orElseThrow(() -> new IllegalArgumentException("unknown when " + when));
            String statId = fx.get("stat").getAsString();
            GunForm.Stat stat = GunForm.Stat.byId(statId)
                    .orElseThrow(() -> new IllegalArgumentException("unknown stat " + statId));
            boolean multiply = fx.has("multiply");
            double amount = (multiply ? fx.get("multiply") : fx.get("add")).getAsDouble();
            effects.add(new Effect(w, stat, multiply ? GunForm.Op.MULTIPLY : GunForm.Op.ADD, amount));
        }
        boolean house = json.has("house") && json.get("house").getAsBoolean();
        if (house && part != Part.LOCK) {
            throw new IllegalArgumentException("only a lock names a house");
        }
        boolean cellFed = json.has("feed") && "cells".equals(json.get("feed").getAsString());
        return new Spec(id, part, table, row, house, List.copyOf(from), List.copyOf(effects), cellFed);
    }
}
