package com.cybersicilian.exile.compat.trains;

import com.cybersicilian.exile.compat.ExileCompat;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * The vehicle parts the pack completes (#958), as {@code mods/exile-compat/tools/gen_train_parts.py} writes them to
 * {@code exile_compat/train_parts.json} from the family manifest: a track for each pack wood Steam 'n' Rails lacks, and
 * the metals Bells & Whistles' parts lack. Registration reads it at mod construction, so the list is data, not code.
 */
public record TrainPartsTable(List<Track> tracks, List<Metal> metals) {
    /** A pack wood's track: its family variant name, the mod that owns the wood, its display name and planks texture. */
    public record Track(String wood, String mod, String name, ResourceLocation particle) {
        String blockName() {
            return "track_" + wood;
        }
    }

    /** A pack metal: its family variant name (the block prefix) and display name. */
    public record Metal(String metal, String name) {}

    private static final Logger LOG = LogUtils.getLogger();
    private static final String[] PATH = {"exile_compat", "train_parts.json"};

    /** The table in this mod's jar; empty when it is missing, so a broken table costs the parts, not the game. */
    public static TrainPartsTable load() {
        var file = ModList.get().getModFileById(ExileCompat.MOD_ID);
        Path path = file == null ? null : file.getFile().findResource(PATH);
        if (path == null || !Files.exists(path)) {
            LOG.error("Exile Compat: {} missing; no pack wood tracks or metal train parts", String.join("/", PATH));
            return new TrainPartsTable(List.of(), List.of());
        }
        try (Reader in = Files.newBufferedReader(path)) {
            JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
            return new TrainPartsTable(
                    list(root, "tracks", o -> new Track(o.get("wood").getAsString(), o.get("mod").getAsString(),
                            o.get("name").getAsString(), ResourceLocation.parse(o.get("particle").getAsString()))),
                    list(root, "metals", o -> new Metal(o.get("metal").getAsString(), o.get("name").getAsString())));
        } catch (IOException | RuntimeException e) {
            LOG.error("Exile Compat: unreadable {}", String.join("/", PATH), e);
            return new TrainPartsTable(List.of(), List.of());
        }
    }

    private static <T> List<T> list(JsonObject root, String key, Function<JsonObject, T> read) {
        return root.getAsJsonArray(key).asList().stream().map(JsonElement::getAsJsonObject).map(read).toList();
    }
}
