package com.cybersicilian.exile_commons.look;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * An entity drawn by the folk renderer: a townsperson, a traveller, anyone with a {@link Looks} look. Implement it on
 * any {@code Mob} and register {@code FolkRenderer} for its type.
 */
public interface Wearer {
    /** The id the look is chosen from; usually the entity's or its ledger record's UUID. */
    UUID lookSeed();

    /** Outfit role: a profession id, a traveller role, or "" for common folk. */
    String outfit();

    /** The vanilla village type ("desert", "snow") whose accent this person wears, or "" for none (#453). */
    default String village() {
        return "";
    }

    /** A finished skin that replaces the layered look (specialists). */
    default Optional<ResourceLocation> skin() {
        return Optional.empty();
    }

    /** Whether a finished skin is drawn for the slim (Alex) arms. Layered looks follow {@link Looks#female}. */
    default boolean slimSkin() {
        return false;
    }

    /** Something carried on the back: a merchant's pack. */
    default ItemStack backItem() {
        return ItemStack.EMPTY;
    }
}
