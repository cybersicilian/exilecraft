package com.cybersicilian.exile_core.budget;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Map;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.Tag;

/** One per compressed structure. Mirrors NbtAccounter.unlimitedHeap() on NeoForge 21.1.267. */
public final class TemplateInput extends NbtAccounter {
    private boolean blocks;

    public TemplateInput() {
        super(Long.MAX_VALUE, 512);
    }

    @Override public String readUTF(String input) {
        String key = super.readUTF(input);
        if (getDepth() == 1) blocks = "blocks".equals(key);
        if (!blockRow() || key == null) return key;
        return switch (key) {
            case "pos" -> "pos";
            case "state" -> "state";
            case "nbt" -> "nbt";
            default -> key;
        };
    }

    private boolean blockRow() {
        // Root compound -> blocks list -> row. Contents of block entity tags are deeper.
        return blocks && getDepth() == 3;
    }

    /** Lithium 0.15.4 discards the original argument and always creates an independent map.
     * Eight slots preserve its iteration order for state, pos and nbt. Four would swap state and pos. */
    public static Map<String, Tag> map(Map<String, Tag> ignored, NbtAccounter reader) {
        return reader instanceof TemplateInput input && input.blockRow()
                ? new Object2ObjectOpenHashMap<>(4) : new Object2ObjectOpenHashMap<>();
    }
}
