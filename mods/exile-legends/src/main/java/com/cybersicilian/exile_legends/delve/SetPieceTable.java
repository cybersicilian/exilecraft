package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.SetPiece;
import com.cybersicilian.exile_legends.ExileLegends;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads hand-drawn delve set pieces from {@code data/<namespace>/exile/set_pieces/*.txt} (#3241).
 * Sorted by resource path so deterministic seeding never depends on filesystem traversal order.
 */
public final class SetPieceTable extends SimplePreparableReloadListener<List<SetPiece>> {
    public static final SetPieceTable INSTANCE = new SetPieceTable();
    private static final String FOLDER = "exile/set_pieces";
    private static volatile List<SetPiece> pieces = List.of();

    private SetPieceTable() {}

    public static List<SetPiece> all() {
        return pieces;
    }

    @Override
    protected List<SetPiece> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Resource> found = manager.listResources(FOLDER, rl -> rl.getPath().endsWith(".txt"));
        List<Map.Entry<ResourceLocation, Resource>> sorted = new ArrayList<>(found.entrySet());
        sorted.sort(Comparator.comparing(e -> e.getKey().toString()));
        List<SetPiece> loaded = new ArrayList<>(sorted.size());
        for (Map.Entry<ResourceLocation, Resource> entry : sorted) {
            ResourceLocation id = entry.getKey();
            String fallbackName = id.getPath().substring(FOLDER.length() + 1, id.getPath().length() - 4);
            try (BufferedReader reader = entry.getValue().openAsReader()) {
                String text = reader.lines().collect(Collectors.joining("\n"));
                loaded.add(SetPiece.parse(fallbackName, text));
            } catch (IOException | RuntimeException ex) {
                ExileLegends.LOG.error("Bad set piece {}: {}", id, ex.getMessage());
            }
        }
        return List.copyOf(loaded);
    }

    @Override
    protected void apply(List<SetPiece> loaded, ResourceManager manager, ProfilerFiller profiler) {
        pieces = loaded;
        ExileLegends.LOG.info("Loaded {} delve set pieces", loaded.size());
    }
}
