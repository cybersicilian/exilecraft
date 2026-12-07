package com.cybersicilian.exile_core.api;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * What a creature is doing, for the look-at panel (#2517): another mod registers a source, server side, that says for
 * an entity what it is busy with as an icon and a few plain words ("Felling the woodlot" with a log); the panel shows
 * the first source's line under the name, to the looker alone. Exile Command's workers show their work goal this way.
 * Without Jade nothing reads the sources, and registering one costs nothing.
 */
public final class LookLines {
    private LookLines() {}

    /** One line: the icon (empty for none) and the words. */
    public record Line(ItemStack icon, Component text) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, Line::icon,
                ComponentSerialization.STREAM_CODEC, Line::text,
                Line::new);
    }

    private static final List<Function<Entity, Optional<Line>>> SOURCES = new CopyOnWriteArrayList<>();

    /** Adds a source; it is asked on the server thread, each time someone looks at an entity, so keep it cheap. */
    public static void register(Function<Entity, Optional<Line>> source) {
        SOURCES.add(source);
    }

    /** Whether any source is registered, so the panel asks the server only when one could answer. */
    public static boolean any() {
        return !SOURCES.isEmpty();
    }

    /** The first line any source gives for {@code entity}; empty when none does. */
    public static Optional<Line> of(Entity entity) {
        for (Function<Entity, Optional<Line>> s : SOURCES) {
            Optional<Line> line = s.apply(entity);
            if (line.isPresent()) return line;
        }
        return Optional.empty();
    }
}
