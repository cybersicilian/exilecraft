package com.cybersicilian.exile_core.client.optional;

import com.razz.decocraft.models.bbmodel.BBModel;
import com.razz.decocraft.models.bbmodel.BBModelParts.Element;
import com.razz.decocraft.models.bbmodel.BBModelParts.Face;
import com.razz.decocraft.models.bbmodel.BBModelParts.OutlinerCube;
import com.razz.decocraft.models.bbmodel.BBModelParts.OutlinerGroup;
import com.razz.decocraft.models.bbmodel.BBModelParts.OutlinerNode;
import com.razz.decocraft.models.bbmodel.BBModelParts.UVCoordinate;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.Direction;

/** The bundled Decocraft 3.0.11 model cache outlives every atlas reload. */
public final class DecoFaces {
    private DecoFaces() {}

    // Only the bakery and animated renderer read the face data after parse. They never write it.
    // Include the texture index and all four UV bit patterns, even on hidden faces.
    private static final Hash.Strategy<Face> EXACT = new Hash.Strategy<>() {
        private static int bits(float value) { return Float.floatToRawIntBits(value); }

        @Override public int hashCode(Face face) {
            var uv = face.uv;
            int hash = 31 * face.texture + bits(uv.u0);
            hash = 31 * hash + bits(uv.v0);
            hash = 31 * hash + bits(uv.u1);
            return 31 * hash + bits(uv.v1);
        }

        @Override public boolean equals(Face a, Face b) {
            return a == b || a != null && b != null && a.texture == b.texture
                    && bits(a.uv.u0) == bits(b.uv.u0) && bits(a.uv.v0) == bits(b.uv.v0)
                    && bits(a.uv.u1) == bits(b.uv.u1) && bits(a.uv.v1) == bits(b.uv.v1);
        }
    };

    // Decocraft 3.0.11 finishes linking parents and populating uuidMap before
    // returning. AnimatedRenderer and DecoSeatBlock only look up values by UUID.
    // Keep every existing binding (including groups), never reconstruct from elements.
    private static void compactIndex(BBModel model) {
        if (model.uuidMap == null || model.uuidMap.getClass() != HashMap.class) return;
        var labels = new ObjectOpenHashSet<String>();
        for (var part : model.elements) {
            if (part == null) continue;
            if (part.name != null) part.name = labels.addOrGet(part.name);
            if (part.type != null) part.type = labels.addOrGet(part.type);
        }
        shareIds(model, model.outliner);
        model.uuidMap = new Object2ObjectOpenHashMap<>(model.uuidMap);
    }

    // Only share immutable IDs within this model. Leave unknown references untouched.
    private static void shareIds(BBModel model, List<OutlinerNode> nodes) {
        if (nodes == null) return;
        for (var node : nodes) {
            if (node instanceof OutlinerGroup group) {
                shareIds(model, group.children);
            } else if (node instanceof OutlinerCube cube && cube.uuid != null) {
                var part = model.uuidMap.get(cube.uuid);
                if (part != null && cube.uuid.equals(part.uuid)) cube.uuid = part.uuid;
            }
        }
    }

    public static void compact(BBModel model) {
        if (model == null || model.elements == null) return;
        if (Boolean.getBoolean("exilecraft.optimize.furnitureIndex")) compactIndex(model);
        if (!Boolean.parseBoolean(System.getProperty("exilecraft.optimize.decocraftFaces", "true"))) return;
        var pool = new ObjectOpenCustomHashSet<>(EXACT);
        for (var part : model.elements) {
            if (!(part instanceof Element cube) || cube.faces == null
                    || cube.faces.getClass() != LinkedHashMap.class || cube.faces.size() != 6) continue;
            // Preserve JSON order for the bakery. EnumMap iteration would reorder the faces.
            var faces = new Object2ObjectArrayMap<Direction, Face>(6);
            for (var entry : cube.faces.entrySet()) {
                Face f = entry.getValue();
                if (entry.getKey() == null || f == null || f.getClass() != Face.class
                        || f.uv == null || f.uv.getClass() != UVCoordinate.class) break;
                faces.put(entry.getKey(), pool.addOrGet(f));
            }
            if (faces.size() == 6) cube.faces = faces;
        }
    }
}
