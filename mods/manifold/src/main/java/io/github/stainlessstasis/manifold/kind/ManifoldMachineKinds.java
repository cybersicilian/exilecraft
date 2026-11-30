package io.github.stainlessstasis.manifold.kind;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.stainlessstasis.manifold.Manifold;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Loads {@link MachineKind}s from {@code data/<ns>/manifold/machine_kind/<id>.json}, keyed {@code <ns>:<id>}. */
public class ManifoldMachineKinds extends SimpleJsonResourceReloadListener {
    public static final String PATH = "manifold/machine_kind";
    private static volatile Map<ResourceLocation, MachineKind> kinds = Map.of();

    public ManifoldMachineKinds() {
        super(new Gson(), PATH);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> files, @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        kinds = Map.copyOf(parseAll(files));
        Manifold.LOGGER.info("Manifold loaded {} machine kinds", kinds.size());
    }

    /** Parses every file; a bad one is logged and skipped. */
    public static Map<ResourceLocation, MachineKind> parseAll(Map<ResourceLocation, JsonElement> files) {
        Map<ResourceLocation, MachineKind> parsed = new HashMap<>();
        files.forEach((id, json) -> {
            DataResult<MachineKind> result = MachineKind.CODEC.parse(JsonOps.INSTANCE, json);
            result.error().ifPresent(error -> Manifold.LOGGER.error("Skipping machine kind {}: {}", id, error.message()));
            if (result.error().isEmpty()) result.result().ifPresent(kind -> parsed.put(id, kind));
        });
        return parsed;
    }

    /** The kind for a component type; {@link MachineKind#NONE} when no file names it. */
    public static MachineKind get(@Nullable ResourceLocation type) {
        return type == null ? MachineKind.NONE : kinds.getOrDefault(type, MachineKind.NONE);
    }
}
