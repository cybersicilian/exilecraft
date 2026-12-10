package com.cybersicilian.exile_commons.commission;

import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.world.item.ItemStack;

/**
 * What a photograph shows (#3137): the entity type ids of the creatures in its frame, so a town can take a print as
 * proof (a reeve's bounty pays half for one) without naming the camera mod. The camera mod's adapter installs the
 * reader ({@code compat/ExposureSurveys}); with none, no item shows anything.
 */
public final class PhotoSubjects {
    private static Function<ItemStack, Set<String>> reader = stack -> Set.of();

    private PhotoSubjects() {
    }

    public static void setReader(Function<ItemStack, Set<String>> r) {
        reader = Objects.requireNonNull(r);
    }

    /** The reader in place, so a test can put it back. */
    public static Function<ItemStack, Set<String>> reader() {
        return reader;
    }

    /** The entity type ids ({@code minecraft:wolf}) of the creatures {@code stack}'s photograph shows; empty if none. */
    public static Set<String> of(ItemStack stack) {
        return stack.isEmpty() ? Set.of() : reader.apply(stack);
    }

    /** Whether {@code stack} is a photograph showing a {@code species}. */
    public static boolean shows(ItemStack stack, String species) {
        return of(stack).contains(species);
    }
}
