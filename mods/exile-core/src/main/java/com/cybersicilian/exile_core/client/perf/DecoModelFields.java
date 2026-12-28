package com.cybersicilian.exile_core.client.perf;

import com.google.gson.ExclusionStrategy;
import com.google.gson.FieldAttributes;

/**
 * Decocraft 3.0.11 renders with pack textures. Its model cache also holds the editor's base64
 * copies, which have no runtime readers. Keep texture IDs, UVs, animation and all other fields.
 * Recheck consumers before allowing another version in CompatMixinPlugin.
 */
public enum DecoModelFields implements ExclusionStrategy {
    INSTANCE;

    @Override public boolean shouldSkipField(FieldAttributes field) {
        return field.getDeclaredClass() == String.class && "source".equals(field.getName())
                && "com.razz.decocraft.models.bbmodel.BBModelParts$Texture".equals(field.getDeclaringClass().getName());
    }

    @Override public boolean shouldSkipClass(Class<?> type) { return false; }
}
