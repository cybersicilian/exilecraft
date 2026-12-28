package com.cybersicilian.exile.rules.look;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.Appearance.Pick;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * What a sleeper's built look is made from (docs/characters.md, The Look page): skin tones, each with the species that
 * may take it; palettes of colours; and slots (hair, beard, scars, paint, ...) with the parts that fill them.
 * The client reads it from {@code assets/<ns>/exile_appearance/*.json} (written by tools/skins/build.py; tables merge by
 * appending), and turns an {@link Appearance} into {@link Layers} to bake. Pure: ids and texture strings only, so a new
 * row on the page, a new style or a new colour is data.
 *
 * <p>A tone that names no species is common to every species with no palette of its own (Humans, Smallfolk); a species
 * that some tone names wears only its own palette. Eyes are the {@link #EYES} palette: a tone takes the eyes it is drawn
 * with and every common one, whose irises are painted over the body ({@code iris}).
 */
public record LookKit(List<Tone> tones, Map<String, List<Swatch>> palettes, List<Slot> slots, List<Part> parts,
                      String iris, List<Form> forms) {
    public static final LookKit EMPTY = new LookKit(List.of(), Map.of(), List.of(), List.of(), "");
    /** The palette eye colours are in. */
    public static final String EYES = "eyes";
    /** {@link Slot#follows}: a pick with no colour takes the skin's. */
    public static final String TONE = "tone";

    /**
     * A skin tone. {@code body} is its body texture with {@code {eyes}} and {@code {sex}} in it ({@code female} for the
     * slender body, {@code male} for the broad); {@code eyes} are the eye ids it is drawn with; {@code light} is its
     * lightest shade, which a part painted in the skin's own colour is multiplied by.
     */
    public record Tone(String id, String name, int swatch, int light, List<String> species, List<String> eyes,
                       String body) {
        public Tone {
            species = List.copyOf(species);
            eyes = List.copyOf(eyes);
        }

        public String body(String eyes, boolean slender) {
            return body.replace("{eyes}", eyes).replace("{sex}", slender ? "female" : "male");
        }
    }

    /**
     * A colour choice: {@code rgb} as it shows, {@code tint} as a grey layer is multiplied by it. {@code common} eyes
     * suit any tone; the others only tones drawn with them.
     */
    public record Swatch(String id, String name, int rgb, int tint, boolean common) {}

    /**
     * One thing a look chooses: a row on the Look page.
     *
     * @param palette  the palette its colours come from, "" when its parts take none
     * @param follows  whose colour a pick without one takes: {@link #TONE}, another slot's id, or "" for none
     * @param required whether it can't be empty
     * @param slender  how often (0 to 100) a rolled slender look fills it
     * @param broad    the same for a broad one
     * @param z        where it is painted: lower under higher
     * @param view     what of the body its choices are shown on: {@code head}, {@code body} or {@code back}
     * @param firm     how firm its boxes are: a box is cut round the boxes of a firmer part worn with it (0: never cut,
     *                 cuts nothing; docs/characters.md, Boxes)
     */
    public record Slot(String id, String name, String palette, String follows, boolean required, int slender, int broad,
                       int z, String view, int firm) {
        public Slot(String id, String name, String palette, String follows, boolean required, int slender, int broad,
                    int z, String view) {
            this(id, name, palette, follows, required, slender, broad, z, view, 0);
        }
    }

    /** How a part's layer is coloured: as drawn, by the pick's colour, or by the skin's. */
    public enum Tint { NONE, COLOUR, TONE }

    /** One texture of a part; {@code slim} is it for the slender body. */
    public record PartLayer(String texture, String slim, Tint tint) {
        String forBody(boolean slender) { return slender ? slim : texture; }
    }

    /** Boxes a part stands on the body (a ponytail, ears, a tail): a shape's id, and the layers of its own texture. */
    public record Shape(String id, List<PartLayer> layers) {
        public static final Shape NONE = new Shape("", List.of());

        public Shape { layers = List.copyOf(layers); }
    }

    /** A shape as a look wears it: the slot it fills, its id, its texture's layers, coloured, and its slot's firmness. */
    public record Worn(String slot, String shape, Layers layers, int firm) {
        public Worn(String slot, String shape, Layers layers) { this(slot, shape, layers, 0); }
    }

    /**
     * The shapes {@code w} is cut round among those drawn with it: those of firmer slots, so that hair parts round a horn
     * and a beard round a snout instead of passing through them (docs/characters.md, Boxes).
     */
    /** A worn garment's firmness: hair and beards part round its boxes, and they part round tails, backs, faces, ears, horns. */
    public static final int CLOTHES_FIRM = 3;

    /** A garment's shape as something worn among a look's parts, to cut and be cut by them. */
    public static Worn garment(String shape) { return new Worn("clothes", shape, new Layers("", List.of()), CLOTHES_FIRM); }

    public static List<String> around(Worn w, List<Worn> drawn) {
        if (w.firm() <= 0) return List.of();
        List<String> result = null;
        for (Worn other : drawn) {
            if (other.firm() > w.firm()) {
                if (result == null) result = new ArrayList<>();
                result.add(other.shape());
            }
        }
        return result == null ? List.of() : Collections.unmodifiableList(result);
    }

    /**
     * Something that fills a slot: painted on the body as its layers in order, and standing on it as its shape;
     * {@code species} may wear it (empty: any). A {@code build} (a physique) is multiplied into the species' own.
     */
    public record Part(String id, String name, String slot, List<String> species, List<PartLayer> layers, Shape shape,
                       Build build) {
        public Part {
            species = List.copyOf(species);
            layers = List.copyOf(layers);
            if (shape == null) shape = Shape.NONE;
            if (build == null) build = Build.HUMAN;
        }

        public Part(String id, String name, String slot, List<String> species, List<PartLayer> layers, Shape shape) {
            this(id, name, slot, species, layers, shape, Build.HUMAN);
        }

        boolean fits(String who) { return species.isEmpty() || species.contains(who); }

        /** Whether a picked colour shows anywhere on it. */
        public boolean coloured() {
            return Stream.concat(layers.stream(), shape.layers().stream()).anyMatch(l -> l.tint() == Tint.COLOUR);
        }
    }

    /** A kit with no species' own bodies in it. */
    public LookKit(List<Tone> tones, Map<String, List<Swatch>> palettes, List<Slot> slots, List<Part> parts, String iris) {
        this(tones, palettes, slots, parts, iris, List.of());
    }

    public LookKit {
        forms = List.copyOf(forms);
        tones = List.copyOf(tones);
        palettes = Map.copyOf(palettes);
        slots = List.copyOf(slots);
        parts = List.copyOf(parts);
    }

    public LookKit merge(LookKit o) {
        Map<String, List<Swatch>> all = new LinkedHashMap<>(palettes);
        o.palettes.forEach((id, colours) -> all.merge(id, colours, LookKit::join));
        return new LookKit(join(tones, o.tones), all, join(slots, o.slots), join(parts, o.parts),
                iris.isEmpty() ? o.iris : iris, join(forms, o.forms));
    }

    /** The tones a species may take: its own palette, or the common tones when it has none. */
    public List<Tone> tones(String species) {
        List<Tone> own = tones.stream().filter(t -> t.species().contains(species)).toList();
        return own.isEmpty() ? tones.stream().filter(t -> t.species().isEmpty()).toList() : own;
    }

    public Optional<Tone> tone(String id) { return find(tones, id, Tone::id); }

    /** The eyes a tone may have: those it is drawn with, in its order, then the common ones. */
    public List<Swatch> eyes(Tone tone) {
        List<Swatch> out = new ArrayList<>();
        for (String id : tone.eyes()) colour(EYES, id).ifPresent(out::add);
        for (Swatch s : palette(EYES)) if (s.common() && !tone.eyes().contains(s.id())) out.add(s);
        return out;
    }

    public List<Swatch> palette(String id) { return palettes.getOrDefault(id, List.of()); }

    /** The colours a slot offers on a tone: its palette, cut to the tone's eyes when that is the eyes'. */
    public List<Swatch> colours(Slot slot, Tone tone) {
        return slot.palette().equals(EYES) ? eyes(tone) : palette(slot.palette());
    }

    public Optional<Slot> slot(String id) { return find(slots, id, Slot::id); }

    /** The parts a species may fill a slot with, in the kit's order. */
    public List<Part> parts(String slot, String species) {
        return parts.stream().filter(p -> p.slot().equals(slot) && p.fits(species)).toList();
    }

    public Optional<Part> part(String slot, String id) {
        return parts.stream().filter(p -> p.slot().equals(slot) && p.id().equals(id)).findFirst();
    }

    /** The slots a species chooses from, in the page's order: those it can wear some part in. */
    public List<Slot> slots(String species) {
        return slots.stream().filter(s -> !parts(s.id(), species).isEmpty()).toList();
    }

    /** What marks a species' body. */
    public Form form(String species) { return find(forms, species, Form::species).orElseGet(() -> Form.plain(species)); }

    /** The slot whose colour a coat of fur grown over a look takes, when the look fills it ({@link #coat}). */
    public static final String HAIR = "hair";

    /**
     * The colour a coat of fur grown over this look takes (a werewolf's beast, #3059): its hair's, as the hair would
     * grow out, or with no hair its skin's (a Mosskin's moss, a Grimalkin's tabby); {@link Layers#NO_TINT} for the own
     * skin or a tone the kit lacks.
     */
    public int coat(Appearance a) {
        Tone tone = a.own() ? null : tone(a.tone()).orElse(null);
        if (tone == null) return Layers.NO_TINT;
        Slot hair = slot(HAIR).orElse(null);
        if (hair == null || part(HAIR, a.pick(HAIR).part()).isEmpty()) return tone.light();
        return tint(hair, a, tone, 0);
    }

    /** How a look is built: its species' build, times what its picks change (a physique); the own skin keeps the species'. */
    public Build build(String species, Appearance a) {
        Build b = form(species).build();
        if (a == null || a.own()) return b;
        for (Slot slot : slots) b = b.times(part(slot.id(), a.pick(slot.id()).part()).map(Part::build).orElse(Build.HUMAN));
        return b;
    }

    /** Whether a species can wear a built look at all here (the kit has a tone for it). */
    public boolean dresses(String species) { return !tones(species).isEmpty(); }

    /** The layers a look is baked from: the tone's body with its eyes, then each filled slot's part, lowest first. */
    public Optional<Layers> layers(Appearance a) {
        if (a.own()) return Optional.empty();
        Tone tone = tone(a.tone()).orElse(null);
        if (tone == null) return Optional.empty();
        Swatch eyes = find(eyes(tone), a.eyes(), Swatch::id).orElse(null);
        if (eyes == null) return Optional.empty();
        boolean drawn = tone.eyes().contains(eyes.id());
        if (!drawn && tone.eyes().isEmpty()) return Optional.empty();
        List<Layers.Layer> over = new ArrayList<>();
        if (!drawn) over.add(new Layers.Layer(iris, eyes.tint()));
        for (Slot slot : slots.stream().sorted(Comparator.comparingInt(Slot::z)).toList()) {
            part(slot.id(), a.pick(slot.id()).part()).ifPresent(p -> over.addAll(painted(p.layers(), slot, a, tone)));
        }
        return Optional.of(new Layers(tone.body(drawn ? eyes.id() : tone.eyes().get(0), a.slender()), over));
    }

    /** The shapes a look wears, in the slots' order: none for the own skin. */
    public List<Worn> shapes(Appearance a) {
        Tone tone = a.own() ? null : tone(a.tone()).orElse(null);
        if (tone == null) return List.of();
        List<Worn> out = new ArrayList<>();
        for (Slot slot : slots) {
            part(slot.id(), a.pick(slot.id()).part()).map(Part::shape).filter(s -> !s.id().isEmpty())
                    .ifPresent(s -> out.add(new Worn(slot.id(), s.id(), new Layers("", painted(s.layers(), slot, a, tone)),
                            slot.firm())));
        }
        return out;
    }

    /** A part's layers in a look's colours: its painted ones, or its shape's. */
    public List<Layers.Layer> painted(List<PartLayer> layers, Slot slot, Appearance a, Tone tone) {
        int colour = tint(slot, a, tone, 0);
        return layers.stream().map(l -> new Layers.Layer(l.forBody(a.slender()), switch (l.tint()) {
            case NONE -> Layers.NO_TINT;
            case COLOUR -> colour;
            case TONE -> tone.light();
        })).toList();
    }

    /** The colour a slot is painted in: its pick's, else the one it follows (a tone, or another slot, once). */
    private int tint(Slot slot, Appearance a, Tone tone, int hops) {
        Optional<Swatch> picked = colour(slot.palette(), a.pick(slot.id()).colour());
        if (picked.isPresent()) return picked.get().tint();
        if (slot.follows().equals(TONE)) return tone.light();
        return hops > 0 ? Layers.NO_TINT : slot(slot.follows()).map(s -> tint(s, a, tone, hops + 1)).orElse(Layers.NO_TINT);
    }

    /** A whole built look for a species, every part at random; the own skin when the kit has nothing for it. */
    public Appearance roll(String species, RandomGenerator rng) {
        List<Tone> palette = tones(species);
        if (palette.isEmpty()) return Appearance.OWN;
        Tone tone = pick(palette, rng);
        Appearance a = new Appearance(false, rng.nextBoolean(), tone.id(), rollEyes(tone, rng), Map.of());
        Form form = form(species);
        for (Slot slot : slots) {
            if (form.bare().contains(slot.id())) continue;
            if (form.features().containsKey(slot.id())) {
                a = a.with(slot.id(), feature(slot, species, rng));
                continue;
            }
            boolean fills = slot.required() || rng.nextInt(100) < (a.slender() ? slot.slender() : slot.broad());
            if (fills) a = a.with(slot.id(), rollPick(slot, species, tone, rng));
        }
        return a;
    }

    /** A tone's own eyes as often as not, else any it may have. */
    private String rollEyes(Tone tone, RandomGenerator rng) {
        List<Swatch> all = eyes(tone);
        if (all.isEmpty()) return "";
        int own = (int) all.stream().filter(s -> tone.eyes().contains(s.id())).count();
        return all.get(rng.nextInt(own > 0 && rng.nextBoolean() ? own : all.size())).id();
    }

    private Pick rollPick(Slot slot, String species, Tone tone, RandomGenerator rng) {
        List<Part> from = parts(slot.id(), species);
        List<Swatch> colours = colours(slot, tone);
        if (from.isEmpty()) return Pick.NONE;
        return new Pick(pick(from, rng).id(), colours.isEmpty() || !slot.follows().isEmpty() ? "" : pick(colours, rng).id());
    }

    /**
     * The look kept as far as it fits a species: a tone outside the species' palette is rolled again within it, eyes
     * the tone can't have become its first, and a part the species can't wear is dropped (a required one becomes the
     * first that fits). Everything else is kept; the own skin stays the own skin.
     */
    public Appearance fit(Appearance a, String species, RandomGenerator rng) {
        if (a.own()) return a;
        List<Tone> palette = tones(species);
        if (palette.isEmpty()) return Appearance.OWN;
        Tone tone = palette.stream().filter(t -> t.id().equals(a.tone())).findFirst().orElseGet(() -> pick(palette, rng));
        Appearance out = withTone(a, tone);
        for (Slot slot : slots) {
            Pick pick = out.pick(slot.id());
            List<Part> from = parts(slot.id(), species);
            if (from.stream().anyMatch(p -> p.id().equals(pick.part()))) continue;
            if (slot.required() && !from.isEmpty()) out = out.with(slot.id(), pick.withPart(from.get(0).id()));
            else if (!pick.isNone()) out = out.with(slot.id(), Pick.NONE);
        }
        return out;
    }

    /** One of the parts only a species (or those like it) has in a slot it is born with something in. */
    private Pick feature(Slot slot, String species, RandomGenerator rng) {
        List<Part> own = parts(slot.id(), species).stream().filter(p -> !p.species().isEmpty()).toList();
        return own.isEmpty() ? Pick.NONE : new Pick(pick(own, rng).id(), "");
    }

    /**
     * The look as another species wears it: {@link #fit}, with the old species' features gone, the new one's in the
     * slots that leaves empty, and its bare slots emptied. The own skin stays the own skin.
     */
    public Appearance become(Appearance a, String from, String to, RandomGenerator rng) {
        if (a.own()) return a;
        Appearance shed = a;
        for (var f : form(from).features().entrySet()) {
            if (a.pick(f.getKey()).part().equals(f.getValue())) shed = shed.with(f.getKey(), Pick.NONE);
        }
        Appearance out = fit(shed, to, rng);
        if (out.own()) return out;
        return born(out, to);
    }

    /** A look with a species' features in their empty slots and nothing in its bare ones. */
    private Appearance born(Appearance a, String species) {
        Form form = form(species);
        for (String slot : form.bare()) a = a.with(slot, Pick.NONE);
        for (var f : form.features().entrySet()) {
            if (a.pick(f.getKey()).isNone()) a = a.with(f.getKey(), new Pick(f.getValue(), ""));
        }
        return a;
    }

    /** The plainest look of a species, always the same: what stands for it in a list. */
    public Appearance portrait(String species) {
        List<Tone> palette = tones(species);
        if (palette.isEmpty()) return Appearance.OWN;
        int nth = Math.floorMod(species.hashCode(), 97);
        Tone tone = palette.get(nth % palette.size());
        List<Swatch> eyes = eyes(tone);
        Appearance a = new Appearance(false, false, tone.id(), eyes.isEmpty() ? "" : eyes.get(0).id(), Map.of());
        for (Slot slot : slots) {
            List<Part> from = parts(slot.id(), species);
            if (from.isEmpty() || !(slot.required() || slot.broad() > 80)) continue;
            List<Swatch> colours = slot.follows().isEmpty() ? colours(slot, tone) : List.of();
            a = a.with(slot.id(), new Pick(from.get(nth % from.size()).id(), colours.isEmpty() ? "" : colours.get(nth % colours.size()).id()));
        }
        return born(a, species);
    }

    /** The look in another tone, its eyes kept when the tone can have them, else the tone's first. */
    public Appearance withTone(Appearance a, Tone tone) {
        List<Swatch> can = eyes(tone);
        boolean keep = can.isEmpty() || can.stream().anyMatch(s -> s.id().equals(a.eyes()));
        return a.withTone(tone.id()).withEyes(keep ? a.eyes() : can.get(0).id());
    }

    private Optional<Swatch> colour(String palette, String id) { return find(palette(palette), id, Swatch::id); }

    private static <T> T pick(List<T> from, RandomGenerator rng) { return from.get(rng.nextInt(from.size())); }

    private static <T> Optional<T> find(List<T> in, String id, java.util.function.Function<T, String> key) {
        for (T t : in) if (key.apply(t).equals(id)) return Optional.of(t);
        return Optional.empty();
    }

    private static <T> List<T> join(List<T> a, List<T> b) {
        List<T> out = new ArrayList<>(a);
        out.addAll(b);
        return List.copyOf(out);
    }
}
