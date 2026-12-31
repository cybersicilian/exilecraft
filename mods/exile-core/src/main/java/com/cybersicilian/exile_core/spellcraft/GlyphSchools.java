package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The one glyph-school table (docs/progression/spellcraft.md, "Map a glyph to a school"), from
 * {@code data/<ns>/exile/spellcraft/glyph_schools/*.json}: <pre>{ "glyphs": { "ars_nouveau:glyph_harm": "evocation" } }</pre>
 * Generated from {@code tools/progression/generators/ars/ars_data.py} into the pack's progression datapack. Marks,
 * stains, scaling and dual-cast all read it. Keys are any spell part's id, so an addon's glyphs only need a file.
 */
public final class GlyphSchools extends SimpleJsonResourceReloadListener {
    public static final GlyphSchools INSTANCE = new GlyphSchools();

    private final Map<ResourceLocation, School> byGlyph = new HashMap<>();

    /** A remote client has no server datapack listeners. Keep its read-only replica apart from an integrated server. */
    private volatile Map<ResourceLocation,School> replica;
    private volatile int revision;
    public int revision(){return revision;}
    public Map<ResourceLocation,School> snapshot() { return Map.copyOf(byGlyph); }
    public void accept(Map<ResourceLocation,School> schools) { replica=Map.copyOf(schools);revision++; }
    private Map<ResourceLocation,School> current() {
        return replica!=null && net.neoforged.fml.util.thread.EffectiveSide.get().isClient()?replica:byGlyph;
    }

    private GlyphSchools() { super(new Gson(), "exile/spellcraft/glyph_schools"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        byGlyph.clear();
        files.forEach((file, json) -> {
            try {
                GsonHelper.getAsJsonObject(json.getAsJsonObject(), "glyphs").entrySet().forEach(e -> {
                    Optional<School> s = School.byId(e.getValue().getAsString());
                    if (s.isPresent()) byGlyph.put(ResourceLocation.parse(e.getKey()), s.get());
                    else ExileCore.LOGGER.warn("Glyph school file {}: no school {}", file, e.getValue());
                });
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad glyph school file {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} glyph schools", byGlyph.size());
    }

    /** The school this glyph belongs to; empty for shapes, inflections and glyphs no file names. */
    public Optional<School> of(ResourceLocation glyph) { return Optional.ofNullable(current().get(glyph)); }

    /** Every school among these glyphs. */
    public Set<School> of(Iterable<ResourceLocation> glyphs) {
        EnumSet<School> out = EnumSet.noneOf(School.class);
        for (ResourceLocation g : glyphs) of(g).ifPresent(out::add);
        return out;
    }

    /**
     * Adds a row the loaded files lack (a GameTest without the pack's datapack, or an addon wiring its glyphs in
     * code). A loaded row wins.
     */
    public void ensure(ResourceLocation glyph, School school) { byGlyph.putIfAbsent(glyph, school); }
}
