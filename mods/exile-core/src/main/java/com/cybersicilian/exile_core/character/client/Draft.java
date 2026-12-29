package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.TraitRules;
import com.cybersicilian.exile.rules.character.TraitDraw;
import com.cybersicilian.exile.rules.character.DialogueTags;
import com.cybersicilian.exile.rules.character.Garment;
import com.cybersicilian.exile.rules.character.Sheet;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.CharacterNet.BackgroundLine;
import com.cybersicilian.exile_core.character.CharacterNet.Line;
import com.cybersicilian.exile_core.character.CharacterNet.OriginLine;
import com.cybersicilian.exile_core.character.CharacterNet.SpeciesLine;
import com.cybersicilian.exile_core.character.Wardrobe;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;

/**
 * The sleeper being made (docs/characters.md, The creation sheet): every choice so far, shared by the sheet's pages,
 * its figure and its character sheet. Everything starts filled in (the first species and background, a rolled look
 * and name), so it can be woken at once.
 */
final class Draft {
    final CharacterNet.CreationView view;
    private final Random rng = new Random();
    SpeciesLine species;
    BackgroundLine background;
    /** The origin: the Background page's pick, the life before the pod; null when the view offers none. */
    OriginLine origin;
    final Set<String> boons = new LinkedHashSet<>(), flaws = new LinkedHashSet<>();
    List<Line> offeredBoons, offeredFlaws;

    Appearance look;
    /** What a species without hair took off the look, for the next that has it. */
    private final Map<String, Appearance.Pick> shed = new HashMap<>();
    /** The clothes picked, by vanity place ({@link Garment#PLACES}); the background's until one is. */
    private Map<String, Garment> clothes = Map.of();
    private boolean dressed;
    private Map<Place, ItemStack> worn;
    String name;
    /** The key of the home picked among the species' offered ones ({@code CharacterNet.HomeLine}); "" when none is offered. */
    String home = "";
    /** One pattern only: the sleeper's first death is final (docs/characters.md § One-pattern sleepers). Off by default. */
    boolean onePattern;
    /** The last rolled name: while the sheet still holds it, a new species or body rolls one to match. */
    private String lastRoll = "";
    /** The dialogue tags table the view carries. */
    private final DialogueTags tagTable;

    Draft(CharacterNet.CreationView view) {
        this.view = view;
        tagTable = new DialogueTags(view.tags());
        species = view.species().isEmpty() ? null : view.species().get(0);
        background = view.backgrounds().isEmpty() ? null : view.backgrounds().get(0);
        origin = view.origins().isEmpty() ? null : view.origins().get(0);
        refreshTraits();
        look = kit().roll(speciesId(), rng);
        redress();
        name = rollNameFor();
        home = homes().isEmpty() ? "" : homes().get(0).key();
    }

    Draft(CharacterNet.LookView view) {
        this(new CharacterNet.CreationView(false, List.of(new SpeciesLine(view.species(), "", "", "", "", "", "", "", 0,
                view.scale(), List.of(), List.of(), List.of())), List.of(), List.of(), List.of(), 0, 0, List.of(), List.of(), List.of(), TraitRules.STANDARD));
        look = view.look();
    }

    static LookKit kit() { return LookKitLoader.current(); }

    String speciesId() { return species == null ? "" : species.id(); }

    private void refreshTraits() {
        String boon = background == null ? "" : background.boon();
        String flaw = classFlaw(background);
        java.util.function.Predicate<String> barred = id -> view.traits().barred(id, boon, flaw);
        offeredBoons = TraitDraw.choices(view.feats(), Line::id, boon, barred);
        offeredFlaws = TraitDraw.choices(view.flaws(), Line::id, flaw,
                barred.or(id -> species != null && species.spared().contains(id)));
        boons.removeIf(id -> !known(offeredBoons, id));
        flaws.removeIf(id -> !known(offeredFlaws, id));
    }

    void species(String id) {
        String from = speciesId();
        Appearance whole = look;
        for (String slot : kit().form(from).bare()) {
            if (whole.pick(slot).isNone()) whole = whole.with(slot, shed.getOrDefault(slot, Appearance.Pick.NONE));
        }
        species = view.species().stream().filter(s -> s.id().equals(id)).findFirst().orElse(species);
        refreshTraits();
        for (String slot : kit().form(speciesId()).bare()) shed.put(slot, whole.pick(slot));
        look = kit().become(whole, from, speciesId(), rng);
        renameIfRolled();
        if (!speciesId().equals(from)) home = homes().isEmpty() ? "" : homes().get(0).key();
    }

    /** The homes offered to the species picked, in the order the sheet lists them. */
    List<CharacterNet.HomeLine> homes() {
        return view.homes().stream().filter(h -> h.species().equals(speciesId())).toList();
    }

    /** The home picked, if any is offered. */
    Optional<CharacterNet.HomeLine> homeLine() {
        return homes().stream().filter(h -> h.key().equals(home)).findFirst();
    }

    String classFlaw(BackgroundLine b) {
        if (b == null) return "";
        return view.traits().classFlaw(b.flaw(), id -> species != null && species.spared().contains(id));
    }

    String flawText(BackgroundLine b) {
        return flaw(classFlaw(b)).map(f -> f.name() + ". " + f.text()).orElse(b.flawText());
    }

    void background(String id) {
        background = view.backgrounds().stream().filter(b -> b.id().equals(id)).findFirst().orElse(background);
        refreshTraits();
        redress();
    }

    void origin(String id) {
        origin = view.origins().stream().filter(o -> o.id().equals(id)).findFirst().orElse(origin);
    }

    /** A species' name as the sheet shows it; its id when the view has none. */
    String speciesName(String id) {
        return view.species().stream().filter(s -> s.id().equals(id)).map(SpeciesLine::name).findFirst().orElse(id);
    }

    /** Whether a background suits the species picked. */
    boolean suits(String background) { return species != null && species.recommended().contains(background); }

    void look(Appearance next) {
        boolean bodyChanged = next.slender() != look.slender() || next.own() != look.own();
        look = next;
        if (bodyChanged) renameIfRolled();
    }

    void rollLook() { look(kit().roll(speciesId(), rng)); }

    /** What is worn in a vanity place, {@link Garment#NONE} when nothing is. */
    Garment garment(Place place) { return clothes.getOrDefault(Wardrobe.id(place), Garment.NONE); }

    void garment(Place place, Garment g) {
        Map<String, Garment> next = new HashMap<>(clothes);
        if (g.isNone()) next.remove(Wardrobe.id(place));
        else next.put(Wardrobe.id(place), g);
        clothes(next);
        dressed = true;
    }

    /** The clothes as the items they will be, but none in a place the species' body is bare in. */
    Map<Place, ItemStack> worn() {
        if (worn == null) worn = Wardrobe.stacks(clothes, registries());
        if (Place.TOP_DOWN.stream().noneMatch(this::barred)) return worn;
        Map<Place, ItemStack> out = new EnumMap<>(Place.class);
        worn.forEach((place, stack) -> { if (!barred(place)) out.put(place, stack); });
        return out;
    }

    /** Whether the species picked takes nothing in this vanity place (BareBody): the sheet doesn't offer it. */
    boolean barred(Place place) {
        return species != null && place.over != null && species.bare().contains(place.over.getName());
    }

    static RegistryAccess registries() { return Minecraft.getInstance().getConnection().registryAccess(); }

    private void clothes(Map<String, Garment> next) {
        clothes = Map.copyOf(next);
        worn = null;
    }

    /** The background's clothes, unless others were picked. */
    private void redress() {
        if (!dressed && background != null) clothes(background.clothes());
    }

    /** How often a roll puts something in a place, in a hundred: most bodies clothed, fewer hats, a cloak or a mask on some. */
    private static int rollOdds(Place place) {
        return switch (place) {
            case CAPE -> 25;
            case HEAD -> 55;
            case FACE -> 15;
            case NECK, HANDS -> 25;
            case WAIST -> 40;
            case CHEST, LEGS, FEET -> 85;
        };
    }

    /** Clothes at random, in any colour: something on most places, a cloak (in any cut) on some. */
    void rollClothes() {
        dressed = true;
        Map<String, Garment> next = new HashMap<>();
        for (Place place : Place.values()) {
            List<Item> from = Wardrobe.choices(place);
            if (from.isEmpty() || barred(place) || rng.nextInt(100) >= rollOdds(place)) continue;
            Item item = from.get(rng.nextInt(from.size()));
            String colour = Wardrobe.dyeable(item) && rng.nextBoolean() ? DyeColor.byId(rng.nextInt(16)).getName() : "";
            String second = item instanceof ClothesItem c && c.piece().second() && rng.nextBoolean() ? DyeColor.byId(rng.nextInt(16)).getName() : "";
            var designs = place == Place.CAPE ? Wardrobe.designs(registries()) : List.<Holder<BannerPattern>>of();
            String design = designs.isEmpty() ? "" : designs.get(rng.nextInt(designs.size())).getRegisteredName();
            String cut = item instanceof CloakItem ? CloakItem.Cut.values()[rng.nextInt(CloakItem.Cut.values().length)].getSerializedName() : "";
            next.put(Wardrobe.id(place), new Garment(BuiltInRegistries.ITEM.getKey(item).toString(), colour, design, second, cut));
        }
        clothes(next);
    }

    void rollName() { name = rollNameFor(); }

    private void renameIfRolled() {
        if (name.equals(lastRoll)) name = rollNameFor();
    }

    /** A name from the species' people; a slender body draws a woman's name, a broad one a man's, the own skin either. */
    private String rollNameFor() {
        String culture = species == null || species.culture().isEmpty() ? "settler" : species.culture();
        boolean female = look.own() ? rng.nextBoolean() : look.slender();
        lastRoll = PeopleNames.peoples().person(culture, Sex.of(female), rng);
        return lastRoll;
    }

    /** Fill as many boon slots as possible, paying with the species' points first. */
    void rollAll() {
        if (!view.species().isEmpty()) species = view.species().get(rng.nextInt(view.species().size()));
        if (!view.backgrounds().isEmpty()) background = view.backgrounds().get(rng.nextInt(view.backgrounds().size()));
        if (!view.origins().isEmpty()) origin = view.origins().get(rng.nextInt(view.origins().size()));
        flaws.clear();
        boons.clear();
        refreshTraits();
        List<Line> flawPool = new ArrayList<>(offeredFlaws);
        Collections.shuffle(flawPool, rng);
        List<Line> boonPool = new ArrayList<>(offeredBoons);
        Collections.shuffle(boonPool, rng);
        TraitRules.Roll roll = view.traits().roll(budget(), boonPool.stream().map(Line::id).toList(), view.maxBoons(),
                flawPool.stream().map(Line::id).toList(), view.maxFlaws());
        boons.addAll(roll.boons());
        flaws.addAll(roll.flaws());
        look = kit().roll(speciesId(), rng);
        dressed = false;
        redress();
        name = rollNameFor();
        List<CharacterNet.HomeLine> offered = homes();
        home = offered.isEmpty() ? "" : offered.get(rng.nextInt(offered.size())).key();
    }

    /** Trait points: the species' plus the value of each selected flaw. */
    int budget() { return (species == null ? 0 : species.points()) + view.traits().total(flaws); }

    int spent() { return view.traits().total(boons); }

    /** Trait points left after the boons. */
    int pointsLeft() { return budget() - spent(); }

    /**
     * Why a boon or flaw can't be taken now, as a lang key suffix ({@code exile_core.creation.why.}): "background" when
     * the background already gives it, "spared" when the species can't take it, "full" when the slots are; null when
     * it can, or is taken.
     */
    String closed(boolean boon, String id) {
        if (background != null && id.equals(boon ? background.boon() : classFlaw(background))) return "background";
        if (!boon && species != null && species.spared().contains(id)) return "spared";
        Set<String> set = boon ? boons : flaws;
        if (view.traits().conflicts(id, boons) || view.traits().conflicts(id, flaws)) return "conflict";
        return !set.contains(id) && set.size() >= (boon ? view.maxBoons() : view.maxFlaws()) ? "full" : null;
    }

    String conflictName(String id) {
        for (String held : boons) if (view.traits().conflicts(id, held)) return feat(held).map(Line::name).orElse(held);
        for (String held : flaws) if (view.traits().conflicts(id, held)) return flaw(held).map(Line::name).orElse(held);
        return "";
    }

    /** Takes a boon or flaw, or drops it when it is taken. */
    void toggle(boolean boon, String id) {
        Set<String> set = boon ? boons : flaws;
        if (!set.remove(id) && known(boon ? offeredBoons : offeredFlaws, id) && closed(boon, id) == null) set.add(id);
    }

    /** What stops the sheet now, as a lang key suffix, or null when it can be woken. */
    String problem() {
        if (species == null) return "species";
        if (background == null) return "background";
        if (origin == null && !view.origins().isEmpty()) return "origin";
        if (Naming.clean(name).isEmpty()) return "name";
        if (!view.traits().compatible(boons, flaws)) return "flaw";
        if (pointsLeft() < 0) return "points";
        if (!look.wellFormed()) return "look";
        // The server's own checks (Creation.problem) that the picks above don't already rule out: a sheet it refuses
        // comes back as a fresh creation screen, so the sheet says so here first instead of losing every pick.
        if (!Garment.PLACES.containsAll(clothes.keySet()) || !clothes.values().stream().allMatch(Garment::wellFormed)) return "clothes";
        if (boons.size() > view.maxBoons() || boons.stream().anyMatch(b -> !known(offeredBoons, b))) return "boon";
        if (flaws.size() > view.maxFlaws() || flaws.stream().anyMatch(f -> !known(offeredFlaws, f))) return "flaw";
        return null;
    }

    private static boolean known(List<Line> lines, String id) {
        return lines.stream().anyMatch(l -> l.id().equals(id));
    }

    Sheet sheet() {
        return new Sheet(name, species.id(), background.id(), origin == null ? "" : origin.id(), List.copyOf(boons),
                List.copyOf(flaws), look, clothes, onePattern);
    }

    /**
     * The dialogue tags this sleeper will carry (docs/characters.md § Dialogue tags), each with the pick that gives it,
     * read as {@code CharacterTags.of} reads a woken one: the background's boon and flaw count with those taken.
     */
    Map<String, DialogueTags.Given> tags() {
        List<String> withBoons = new ArrayList<>(boons), withFlaws = new ArrayList<>(flaws);
        if (background != null && !background.boon().isEmpty()) withBoons.add(background.boon());
        String price = classFlaw(background);
        if (!price.isEmpty()) withFlaws.add(price);
        return tagTable.given(new DialogueTags.Who(speciesId(), background == null ? "" : background.id(),
                background == null ? "" : background.group(), origin == null ? "" : origin.id(), withBoons, withFlaws));
    }

    /** A dialogue tag's name as a reply's label shows it; its id when the table has none. */
    String tagName(String id) {
        DialogueTags.Tag t = tagTable.all().get(id);
        return t == null ? id : t.name();
    }

    /** The name of the pick that gave a tag ({@link #tags}): a class group's is the background's. */
    String pickName(DialogueTags.Given given) {
        String id = given.id();
        return switch (given.source()) {
            case SPECIES -> speciesName(id);
            case GROUP, BACKGROUND -> background == null ? id : background.name();
            case ORIGIN -> origin == null ? id : origin.name();
            case BOON -> feat(id).map(Line::name).orElse(id);
            case FLAW -> flaw(id).map(Line::name).orElse(background != null && classFlaw(background).equals(id)
                    ? background.flawText().split("\\.")[0] : id);
        };
    }

    Optional<Line> feat(String id) { return find(view.feats(), id); }

    Optional<Line> flaw(String id) { return find(view.flaws(), id); }

    private static Optional<Line> find(List<Line> in, String id) {
        return in.stream().filter(l -> l.id().equals(id)).findFirst();
    }
}
