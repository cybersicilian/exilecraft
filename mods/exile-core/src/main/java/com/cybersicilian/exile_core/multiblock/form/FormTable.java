package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/**
 * The optional {@code "form"} block of every {@code data/<ns>/exile/multiblocks/*.json} file, as a {@link FormSpec} by
 * definition id (#2298). The rest of the file stays {@code MultiblockTable}'s; the pattern is looked up there when a
 * frame is struck. A bad form block is logged and skipped; the definition itself still loads.
 */
public final class FormTable extends SimpleJsonResourceReloadListener {
    public static final FormTable INSTANCE = new FormTable();

    private volatile Map<ResourceLocation, FormSpec> specs = Map.of();
    private volatile Map<ResourceLocation, ControlPart> controls = Map.of();
    private volatile Map<ResourceLocation, FormLook> looks = Map.of();
    private volatile Map<ResourceLocation, FormedBehaviour> processes = Map.of();

    Optional<FormedBehaviour> process(ResourceLocation id) { return Optional.ofNullable(processes.get(id)); }

    /** Project the same paid operations for a local book and a synced client. */
    public record Exchange(ItemStack feed, ItemStack product) {}

    public List<Exchange> exchanges(ResourceLocation id) {
        var process = processes.get(id);
        if (process instanceof HandProcess hand) return exchanges(hand);
        if (process instanceof GlazingLehr lehr) return exchanges(lehr.unframed());
        return List.of();
    }

    public static List<Exchange> exchangesFrom(JsonElement layout) {
        if (layout == null) return List.of();
        var form = layout.getAsJsonObject().getAsJsonObject("form");
        return form == null || !form.has("process") ? List.of() : exchanges(HandProcess.parse(form.getAsJsonObject("process")));
    }

    private static List<Exchange> exchanges(HandProcess base) {
        if (base == null) return List.of();
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(base), base.alternatives().stream())
                .filter(job -> job.result() instanceof HandProcess.Product)
                .map(job -> new Exchange(new ItemStack(job.input(), job.cost()), job.result().display())).toList();
    }

    private FormTable() { super(new Gson(), "exile/multiblocks"); }

    public Optional<FormSpec> get(ResourceLocation id) { return Optional.ofNullable(specs.get(id)); }

    /** The control part a definition names ({@link ControlPart}, #2552), if any. */
    public Optional<ControlPart> control(ResourceLocation id) { return Optional.ofNullable(controls.get(id)); }

    /** How a definition's machine moves and sounds while it works ({@link FormLook}, #2547); NONE when it names neither. */
    public FormLook look(ResourceLocation id) { return looks.getOrDefault(id, FormLook.NONE); }

    /** Every definition that forms, in file order. */
    public Map<ResourceLocation, FormSpec> all() { return specs; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, FormSpec> out = new LinkedHashMap<>();
        Map<ResourceLocation, ControlPart> controlParts = new LinkedHashMap<>();
        Map<ResourceLocation, FormLook> lookOf = new LinkedHashMap<>();
        Map<ResourceLocation, FormedBehaviour> jobs = new LinkedHashMap<>();
        files.forEach((id, json) -> {
            if (!json.isJsonObject() || !json.getAsJsonObject().has("form")) return;
            try {
                JsonObject form = GsonHelper.getAsJsonObject(json.getAsJsonObject(), "form");
                FormSpec spec = parse(form);
                if (form.has("process")) {
                    JsonObject job = GsonHelper.getAsJsonObject(form, "process");
                    // A Core-only world can lack a material supplied by a companion mod.
                    String ns = ResourceLocation.parse(GsonHelper.getAsString(job, "input")).getNamespace();
                    if (!ns.equals("minecraft") && !net.neoforged.fml.ModList.get().isLoaded(ns)) return;
                    if (job.has("output")) {
                        String output = ResourceLocation.parse(GsonHelper.getAsString(job, "output")).getNamespace();
                        if ((id.equals(DressingFrames.MILL) || id.equals(DressingFrames.BOX))
                                && !output.equals("minecraft") && !net.neoforged.fml.ModList.get().isLoaded(output)) return;
                    }
                    var hand = HandProcess.parse(job);
                    jobs.put(id, id.toString().equals("exile_core:glazing_lehr") ? new GlazingLehr(hand) : hand);
                }
                out.put(id, spec);
                ControlPart.parse(form).ifPresent(c -> controlParts.put(id, c));
                FormLook look = FormLook.parse(form);
                if (!look.isEmpty()) lookOf.put(id, look);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad form block in multiblock file {}: {}", id, ex.getMessage());
            }
        });
        processes = Collections.unmodifiableMap(jobs);
        specs = Collections.unmodifiableMap(out);
        controls = Collections.unmodifiableMap(controlParts);
        looks = Collections.unmodifiableMap(lookOf);
        ExileCore.LOGGER.info("Exile Core: {} multiblocks form", out.size());
    }

    /** Reads one {@code "form"} block (see {@link FormSpec} for its fields). */
    public static FormSpec parse(JsonObject o) {
        Map<Character, String> parts = new LinkedHashMap<>();
        if (o.has("parts")) {
            for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "parts").entrySet())
                parts.put(key(e.getKey()), e.getValue().getAsString());
        }
        Set<Character> keep = new LinkedHashSet<>();
        if (o.has("keep")) for (JsonElement e : GsonHelper.getAsJsonArray(o, "keep")) keep.add(key(e.getAsString()));
        return new FormSpec(GsonHelper.getAsString(o, "tool", null), GsonHelper.getAsString(o, "model", null), parts,
                GsonHelper.getAsString(o, "group", null), keep);
    }

    private static char key(String s) {
        if (s.length() != 1) throw new IllegalArgumentException("form key \"" + s + "\" must be one character");
        return s.charAt(0);
    }
}
