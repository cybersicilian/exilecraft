package com.cybersicilian.exile.rules.artifact;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a reader shows of an artifact (#1425, docs/realms.md R9): its title, its trait's line, its history and the
 * parts its sprite is assembled from, as plain strings a save, an item's data or a packet can keep. A found heirloom
 * carries one; {@link #recipe} gives {@link ArtSprite} back its layers.
 *
 * @param title   the name as shown
 * @param trait   its trait's line ({@link Artifact.Trait#text})
 * @param history one sentence per event, oldest first
 * @param life    typed deeds for resuming the world history
 * @param power   saved roll, absent on old cards
 * @param art     its sprite's parts library ids, bottom layer first
 */
public record ArtifactCard(String title, String trait, List<String> history, List<String> art,
                           Optional<HeirloomPower.Roll> power, List<ArtifactRequest.LifeEvent> life) {
    public ArtifactCard(String title, String trait, List<String> history, List<String> art) {
        this(title, trait, history, art, Optional.empty(), List.of());
    }

    public ArtifactCard {
        Objects.requireNonNull(power);
        Objects.requireNonNull(title);
        Objects.requireNonNull(trait);
        history = List.copyOf(history);
        art = List.copyOf(art);
        life = List.copyOf(life);
    }

    /** The card of a generated artifact. */
    public static ArtifactCard of(Artifact a) {
        return of(a, List.of());
    }

    public static ArtifactCard of(Artifact a, List<ArtifactRequest.LifeEvent> life) {
        return new ArtifactCard(a.title(), a.trait().text(), a.history(),
                a.art().layers().stream().map(ArtRecipe.Layer::part).toList(),
                Optional.of(a.power()), life);
    }

    /** The same card under the title the Chronicle told it by. */
    public ArtifactCard titled(String told) {
        return told == null || told.isBlank() || told.equals(title) ? this : new ArtifactCard(told, trait, history, art, power, life);
    }

    /** A tooltip's width for a card's lines, in characters. */
    public static final int LORE_WIDTH = 42;

    /** {@code text} broken at spaces into lines of at most {@code width} characters (a longer word stands alone). */
    public static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.strip().split("\\s+")) {
            if (word.isEmpty()) continue;
            if (!line.isEmpty() && line.length() + 1 + word.length() > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) out.add(line.toString());
        return out;
    }

    /** Its sprite's recipe, each layer's slot read from its id. */
    public ArtRecipe recipe() {
        return new ArtRecipe(art.stream().map(id -> new ArtRecipe.Layer(ArtLibrary.slot(id), id)).toList());
    }
}
