package com.cybersicilian.exile_core.character;

/**
 * An entity that is one of the playable species (docs/characters.md): a townsperson, a traveller, anyone drawn as a
 * species rather than as their entity type. What names them reads this before the type, so a Graven townsperson is
 * <i>Lithanthropus profundus</i> on Jade's panel, not the townsperson type's <i>Homo sapiens</i>. Players carry theirs
 * on {@link Characters#DATA} instead.
 */
public interface HasSpecies {
    /** A species id from {@code exile/characters/species.json}; "human" when they have none of their own. */
    String species();
}
