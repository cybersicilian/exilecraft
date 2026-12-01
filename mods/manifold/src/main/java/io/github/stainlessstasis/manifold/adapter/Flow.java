package io.github.stainlessstasis.manifold.adapter;

import com.mojang.serialization.Codec;
import io.github.stainlessstasis.manifold.Manifold;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * One thing crossing one of the engine's edges, one way (#1144, #1272): an item at a container, a fluid at a
 * container's tank, or {@link #FE} at the grid interface. {@code intoEngine} is the foreign line giving; otherwise the
 * line is taking. The kind keeps an item and a fluid that share an id apart.
 */
public record Flow(Kind kind, ResourceLocation resource, boolean intoEngine) {
    /** Energy, counted in FE. Not an item or a fluid: nothing else has this id. */
    public static final ResourceLocation FE = Manifold.id("fe");

    /** What crosses, and its unit. */
    public enum Kind implements StringRepresentable {
        /** Items, whole. */
        ITEM(true),
        /** Fluid in mB, whole (#35). */
        FLUID(true),
        /** FE, continuous. */
        ENERGY(false);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final boolean matter;

        Kind(boolean matter) {
            this.matter = matter;
        }

        /**
         * Items and fluid are matter: they move in whole units (items, mB) and never come from nothing, so a line that
         * gives the engine matter must take something from it. Energy is continuous and may (a generator).
         */
        public boolean matter() {
            return matter;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public boolean isEnergy() {
        return kind == Kind.ENERGY;
    }
}
