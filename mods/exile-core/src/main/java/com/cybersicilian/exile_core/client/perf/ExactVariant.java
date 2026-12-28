package com.cybersicilian.exile_core.client.perf;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;

/** Match a fully specified model key without scanning the cartesian product for every variant. */
public record ExactVariant<S>(List<S> states, S selected, Predicate<S> original) implements Predicate<S> {
    // Other consumers (including a filtered list supplied by a loader) keep the original semantics.
    @Override public boolean test(S state) { return original.test(state); }

    public static <O, S extends StateHolder<O, S>> Predicate<S> select(StateDefinition<O, S> definition,
            Map<Property<?>, Comparable<?>> parsed, Predicate<S> original) {
        var states = definition.getPossibleStates();
        if (states.size() < 64 || definition.getClass() != StateDefinition.class
                || parsed.size() != definition.getProperties().size()) return original;
        // StateDefinition enumerates the sorted properties, last varying fastest. Verify
        // against the game's parser even if a mod has reordered the state list or values.
        long index = 0, count = 1;
        for (var property : definition.getProperties()) {
            var value = parsed.get(property);
            if (value == null) return original;
            var choices = property.getPossibleValues();
            int digit = 0;
            for (var option : choices) {
                if (value.equals(option)) break;
                digit++;
            }
            if (digit == choices.size()) return original;
            count *= choices.size();
            if (count > states.size()) return original;
            index = index * choices.size() + digit;
        }
        if (count != states.size()) return original;
        S selected = states.get((int) index);
        return original.test(selected) ? new ExactVariant<>(states, selected, original) : original;
    }
}
