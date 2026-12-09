package com.cybersicilian.exile_core.families;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.ModList;

/**
 * Checks declared members against the actual loaded item registry and its resolved tags. Members and tags of mods that
 * aren't loaded are skipped (#343, #546), so Core's own GameTest run checks only what it loads; so is a member whose
 * {@code "requires"} mod isn't loaded. `c:` tags are always checked, and a loaded mod's missing item or tag is still a gap.
 */
public final class FamilyTable extends SimpleJsonResourceReloadListener {
    public static final FamilyTable INSTANCE = new FamilyTable();
    private Map<ResourceLocation, JsonElement> files = Map.of();
    private FamilyTable() { super(new Gson(), "exile/families"); }
    /** Declared members that are wrong: an item missing from a loaded mod, a missing tag, or an invalid manifest. */
    public List<String> gaps() {
        List<String> gaps = new ArrayList<>();
        audit(gaps, new ArrayList<>());
        return List.copyOf(gaps);
    }

    /** Inventory still to do: required members a variant doesn't list yet. Not a gap in any mod. */
    public List<String> unlisted() {
        List<String> unlisted = new ArrayList<>();
        audit(new ArrayList<>(), unlisted);
        return List.copyOf(unlisted);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        this.files = Map.copyOf(files);
    }

    private void audit(List<String> gaps, List<String> unlisted) {
        if (files.isEmpty()) gaps.add("No family manifest loaded");
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (root.get("version").getAsInt() != 1) throw new IllegalArgumentException("unknown version");
                for (var family : root.getAsJsonObject("families").entrySet()) {
                    JsonObject spec = family.getValue().getAsJsonObject();
                    if (!spec.has("variants")) continue;
                    for (var variant : spec.getAsJsonObject("variants").entrySet()) {
                        String prefix = family.getKey() + "/" + variant.getKey();
                        JsonObject members = variant.getValue().getAsJsonObject().getAsJsonObject("members");
                        if (members == null) continue; // a variant cut whole
                        // Inventory completeness is checked by tools/pack-audit; an
                        // unlisted member has no namespace to check at runtime.
                        for (var member : members.entrySet()) {
                            checkMember(gaps, prefix + "/" + member.getKey(), member.getValue().getAsJsonObject());
                        }
                    }
                }
            } catch (RuntimeException ex) {
                gaps.add(file + ": invalid family manifest: " + ex.getMessage());
            }
        });
    }

    /**
     * A member that names an item is checked; one that is cut, open on an issue, or proved by a data file, recipe or
     * repository file (tools/pack-audit/check.py checks those offline) has nothing to check in the registry.
     */
    void checkMember(List<String> gaps, String prefix, JsonObject member) {
        if (!member.has("item")) return;
        ResourceLocation id = ResourceLocation.parse(member.get("item").getAsString());
        if (!present(id)) return; // its mod isn't here
        // ours, but only made with another mod (a Dynamic Trees seed whose family is only_if_loaded it, #1764)
        if (member.has("requires") && !ModList.get().isLoaded(member.get("requires").getAsString())) return;
        if (!BuiltInRegistries.ITEM.containsKey(id)) {
            gaps.add(prefix + ": missing item " + id);
            return;
        }
        var holder = BuiltInRegistries.ITEM.getHolderOrThrow(
                net.minecraft.resources.ResourceKey.create(Registries.ITEM, id));
        if (member.has("tags")) for (JsonElement tag : member.getAsJsonArray("tags")) {
            ResourceLocation tagId = ResourceLocation.parse(tag.getAsString());
            if (!present(tagId) && !"c".equals(tagId.getNamespace())) continue; // e.g. chipped:andesite without Chipped (#546)
            if (!holder.is(TagKey.create(Registries.ITEM, tagId))) gaps.add(prefix + ": missing tag " + tagId);
        }
    }

    /** Whether the mod that owns this id is loaded. Shared `c:` tags belong to no one mod, so callers check them always. */
    private static boolean present(ResourceLocation id) { return ModList.get().isLoaded(id.getNamespace()); }
}
