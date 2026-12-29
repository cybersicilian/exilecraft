package com.cybersicilian.exile_core.client.perf;

import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Format model keys without making a deferred property map permanent. */
public final class StateVariant {
    private StateVariant() {}

    public static String name(BlockState state) {
        if (state.getClass() != BlockState.class || !((Object) state instanceof DeferredPropertyViews views)
                || !views.exile$stateView$direct())
            return BlockModelShaper.statePropertiesToString(state.getValues());

        // The pinned FastMapEntryMap enumerates this exact property set, in order.
        // The holder's direct reads use the same table and index as its map wrapper.
        var text = new StringBuilder();
        for (var property : state.getProperties()) {
            if (!text.isEmpty()) text.append(',');
            append(text, state, property);
        }
        return text.toString();
    }

    private static <T extends Comparable<T>> void append(StringBuilder text, BlockState state, Property<T> property) {
        text.append(property.getName()).append('=').append(property.getName(state.getOptionalValue(property).orElse(null)));
    }
}
