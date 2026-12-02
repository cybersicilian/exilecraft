package com.cybersicilian.exile.rules.look;

import com.cybersicilian.exile.rules.character.Appearance;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * What a sleeper's built look is made from (docs/characters.md, The Look page): skin tones, each with the species that
 * may take it and the eyes it is drawn with; eye colours; hair styles and colours; and clothes. The client reads it
 * from {@code assets/<ns>/exile_appearance/*.json} (written by tools/skins/build.py; tables merge by appending), and
 * turns an {@link Appearance} into {@link Layers} to bake. Pure: ids and texture strings only.
 *
 * <p>A tone that names no species is common to every species with no palette of its own (Humans, Smallfolk); a species
 * that some tone names wears only its own palette.
 */
public record LookKit(List<Tone> tones, List<Swatch> eyes, List<Part> hair, List<Swatch> hairColours, List<Part> outfits) {
    public static final LookKit EMPTY = new LookKit(List.of(), List.of(), List.of(), List.of(), List.of());

    /**
     * A skin tone. {@code body} is its body texture with {@code {eyes}} and {@code {sex}} in it ({@code female} for the
     * slender body, {@code male} for the broad); {@code eyes} are the eye ids it is drawn with.
     */
    public record Tone(String id, String name, int swatch, List<String> species, List<String> eyes, String body) {
        public Tone {
            species = List.copyOf(species);
            eyes = List.copyOf(eyes);
        }

        public String body(String eyes, boolean slender) {
            return body.replace("{eyes}", eyes).replace("{sex}", slender ? "female" : "male");
        }
    }

    /** A colour choice: an eye colour or a hair colour (the hair layer's tint). */
    public record Swatch(String id, String name, int rgb) {}

    /** A layer choice (a hair style, clothes); {@code slim} is its texture for the slender body. */
    public record Part(String id, String name, String texture, String slim) {
        public String forBody(boolean slender) { return slender ? slim : texture; }
    }

    public LookKit {
        tones = List.copyOf(tones);
        eyes = List.copyOf(eyes);
        hair = List.copyOf(hair);
        hairColours = List.copyOf(hairColours);
        outfits = List.copyOf(outfits);
    }

    public LookKit merge(LookKit o) {
        return new LookKit(join(tones, o.tones), join(eyes, o.eyes), join(hair, o.hair), join(hairColours, o.hairColours),
                join(outfits, o.outfits));
    }

    /** The tones a species may take: its own palette, or the common tones when it has none. */
    public List<Tone> tones(String species) {
        List<Tone> own = tones.stream().filter(t -> t.species().contains(species)).toList();
        return own.isEmpty() ? tones.stream().filter(t -> t.species().isEmpty()).toList() : own;
    }

    public Optional<Tone> tone(String id) { return find(tones, id, Tone::id); }

    /** The eyes a tone is drawn with, in the tone's order. */
    public List<Swatch> eyes(Tone tone) {
        List<Swatch> out = new ArrayList<>();
        for (String id : tone.eyes()) find(eyes, id, Swatch::id).ifPresent(out::add);
        return out;
    }

    public Optional<Part> hair(String id) { return find(hair, id, Part::id); }

    public Optional<Swatch> hairColour(String id) { return find(hairColours, id, Swatch::id); }

    public Optional<Part> outfit(String id) { return find(outfits, id, Part::id); }

    /** Whether a species can wear a built look at all here (the kit has a tone for it). */
    public boolean dresses(String species) { return !tones(species).isEmpty(); }

    /** The layers a look is baked from: the tone's body with its eyes, then the clothes, then the tinted hair. */
    public Optional<Layers> layers(Appearance a) {
        if (a.own()) return Optional.empty();
        Optional<Tone> tone = tone(a.tone());
        if (tone.isEmpty() || !tone.get().eyes().contains(a.eyes())) return Optional.empty();
        List<Layers.Layer> over = new ArrayList<>();
        outfit(a.outfit()).ifPresent(o -> over.add(new Layers.Layer(o.forBody(a.slender()), Layers.NO_TINT)));
        hair(a.hair()).ifPresent(h -> over.add(new Layers.Layer(h.forBody(a.slender()),
                hairColour(a.hairColour()).map(Swatch::rgb).orElse(Layers.NO_TINT))));
        return Optional.of(new Layers(tone.get().body(a.eyes(), a.slender()), over));
    }

    /** A whole built look for a species, every part at random; the own skin when the kit has nothing for it. */
    public Appearance roll(String species, RandomGenerator rng) {
        List<Tone> palette = tones(species);
        if (palette.isEmpty()) return Appearance.OWN;
        Tone tone = pick(palette, rng);
        List<Swatch> eyesOf = eyes(tone);
        return new Appearance(false, rng.nextBoolean(), tone.id(), eyesOf.isEmpty() ? "" : pick(eyesOf, rng).id(),
                hair.isEmpty() ? "" : pick(hair, rng).id(), hairColours.isEmpty() ? "" : pick(hairColours, rng).id(),
                outfits.isEmpty() ? "" : pick(outfits, rng).id());
    }

    /**
     * The look kept as far as it fits a species: a tone outside the species' palette is rolled again within it, and
     * eyes the tone isn't drawn with become its first. Everything else is kept; the own skin stays the own skin.
     */
    public Appearance fit(Appearance a, String species, RandomGenerator rng) {
        if (a.own()) return a;
        List<Tone> palette = tones(species);
        if (palette.isEmpty()) return Appearance.OWN;
        Tone tone = palette.stream().filter(t -> t.id().equals(a.tone())).findFirst().orElseGet(() -> pick(palette, rng));
        String eyes = tone.eyes().contains(a.eyes()) ? a.eyes() : tone.eyes().isEmpty() ? "" : tone.eyes().get(0);
        return a.withTone(tone.id()).withEyes(eyes);
    }

    private static <T> T pick(List<T> from, RandomGenerator rng) { return from.get(rng.nextInt(from.size())); }

    private static <T> Optional<T> find(List<T> in, String id, java.util.function.Function<T, String> key) {
        for (T t : in) if (key.apply(t).equals(id)) return Optional.of(t);
        return Optional.empty();
    }

    private static <T> List<T> join(List<T> a, List<T> b) {
        List<T> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }
}
