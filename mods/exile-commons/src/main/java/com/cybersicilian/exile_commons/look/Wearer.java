package com.cybersicilian.exile_commons.look;

import com.cybersicilian.exile_core.character.HasSpecies;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

/**
 * An entity drawn by the folk renderer: a townsperson, a traveller, anyone with a {@link Looks} look. Implement it on
 * any {@code Mob} and register {@code FolkRenderer} for its type.
 */
public interface Wearer extends HasSpecies {
    /** The id the look is chosen from; usually the entity's or its ledger record's UUID. */
    UUID lookSeed();

    /** Outfit role: a profession id, a traveller role, or "" for common folk. */
    String outfit();

    /** The species whose skin and features they have (docs/characters.md), and whose Systema name they go by. */
    @Override
    default String species() {
        return Looks.HUMAN;
    }

    /** A named person's id (a specialist's), whose look is their own; "" for anyone else. */
    default String person() {
        return "";
    }

    /** Whether they have the slender body and arms. */
    default boolean slender() {
        return Looks.female(lookSeed());
    }

    /** The vanilla village type ("desert", "snow") whose accent this person wears, or "" for none (#453). */
    default String village() {
        return "";
    }

    /** The affliction a vampire shows: {@link #affliction}'s answer for one. */
    String VAMPIRE = "vampire";

    /**
     * The affliction this person shows in their body, or "" for none (#3059). {@link #VAMPIRE}: the folk renderer
     * draws them on the palest tone of their species with red irises and fangs, the same two steps that mark a
     * vampire player (Exile Core's {@code VampireLook}), so every species is afflicted in its own art.
     */
    default String affliction() {
        return "";
    }

    /** Something carried on the back: a merchant's pack. */
    default ItemStack backItem() {
        return ItemStack.EMPTY;
    }
}
