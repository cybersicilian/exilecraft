package com.cybersicilian.exile_core.multiblock.form;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** Ordered literal block ids for extensions. The first is the example used by builders. */
public record BlockChoices(List<ResourceLocation> options) {
    public BlockChoices {
        options = List.copyOf(options);
        if (options.isEmpty()) throw new IllegalArgumentException("An extension cell needs a block");
    }

    public static BlockChoices parse(JsonElement key) {
        var ids = new ArrayList<ResourceLocation>();
        if (key != null && key.isJsonArray()) {
            for (var option : key.getAsJsonArray()) ids.add(ResourceLocation.parse(option.getAsString()));
        } else if (key != null) ids.add(ResourceLocation.parse(key.getAsString()));
        return new BlockChoices(ids);
    }

    public boolean accepts(ResourceLocation block) {
        return block != null && options.contains(block);
    }
}
