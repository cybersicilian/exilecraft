package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.Sheet;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.CharacterNet.BackgroundLine;
import com.cybersicilian.exile_core.character.CharacterNet.Line;
import com.cybersicilian.exile_core.character.CharacterNet.SpeciesLine;
import com.cybersicilian.exile_core.naming.PeopleNames;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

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
    final Set<String> boons = new LinkedHashSet<>(), flaws = new LinkedHashSet<>();
    Appearance look;
    String name;
    /** The last rolled name: while the sheet still holds it, a new species or body rolls one to match. */
    private String lastRoll = "";

    Draft(CharacterNet.CreationView view) {
        this.view = view;
        species = view.species().isEmpty() ? null : view.species().get(0);
        background = view.backgrounds().isEmpty() ? null : view.backgrounds().get(0);
        look = kit().roll(speciesId(), rng);
        name = rollNameFor();
    }

    static LookKit kit() { return LookKitLoader.current(); }

    String speciesId() { return species == null ? "" : species.id(); }

    void species(String id) {
        species = view.species().stream().filter(s -> s.id().equals(id)).findFirst().orElse(species);
        if (species != null) flaws.removeAll(species.spared());
        look = kit().fit(look, speciesId(), rng);
        renameIfRolled();
    }

    void background(String id) {
        background = view.backgrounds().stream().filter(b -> b.id().equals(id)).findFirst().orElse(background);
        flaws.remove(background.flaw());
        boons.remove(background.boon());
    }

    /** Whether a background suits the species picked. */
    boolean suits(String background) { return species != null && species.recommended().contains(background); }

    void look(Appearance next) {
        boolean bodyChanged = next.slender() != look.slender() || next.own() != look.own();
        look = next;
        if (bodyChanged) renameIfRolled();
    }

    void rollLook() { look = kit().roll(speciesId(), rng); }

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

    /** A whole sleeper at random: species, background, traits within the budget, look and name. */
    void rollAll() {
        if (!view.species().isEmpty()) species = view.species().get(rng.nextInt(view.species().size()));
        if (!view.backgrounds().isEmpty()) background = view.backgrounds().get(rng.nextInt(view.backgrounds().size()));
        flaws.clear();
        boons.clear();
        List<Line> flawPool = new ArrayList<>(view.flaws());
        flawPool.removeIf(f -> !open(f.id()));
        Collections.shuffle(flawPool, rng);
        int flawCount = rng.nextInt(Math.min(view.maxFlaws(), flawPool.size()) + 1);
        for (int i = 0; i < flawCount; i++) flaws.add(flawPool.get(i).id());
        List<Line> boonPool = new ArrayList<>(view.feats());
        boonPool.removeIf(f -> background != null && f.id().equals(background.boon()));
        Collections.shuffle(boonPool, rng);
        int boonCount = Math.min(Math.min(view.maxBoons(), boonPool.size()), Math.max(0, budget()));
        for (int i = 0; i < boonCount; i++) boons.add(boonPool.get(i).id());
        look = kit().roll(speciesId(), rng);
        name = rollNameFor();
    }

    /** Trait points: the species' plus one per flaw. */
    int budget() { return (species == null ? 0 : species.points()) + flaws.size(); }

    /** Trait points left after the boons. */
    int pointsLeft() { return budget() - boons.size(); }

    boolean canTakeBoon(String id) {
        return boons.size() < view.maxBoons() && (background == null || !background.boon().equals(id));
    }

    boolean canTakeFlaw(String id) { return flaws.size() < view.maxFlaws() && open(id); }

    /** Whether a flaw is neither the background's own nor one the species is spared. */
    private boolean open(String flaw) {
        return (background == null || !background.flaw().equals(flaw)) && (species == null || !species.spared().contains(flaw));
    }

    void toggle(Set<String> set, String id) {
        if (!set.remove(id)) set.add(id);
    }

    /** What stops the sheet now, as a lang key suffix, or null when it can be woken. */
    String problem() {
        if (species == null) return "species";
        if (background == null) return "background";
        if (Naming.clean(name).isEmpty()) return "name";
        if (pointsLeft() < 0) return "points";
        if (!look.wellFormed()) return "look";
        return null;
    }

    Sheet sheet() {
        return new Sheet(name, species.id(), background.id(), List.copyOf(boons), List.copyOf(flaws), look);
    }

    Optional<Line> feat(String id) { return find(view.feats(), id); }

    Optional<Line> flaw(String id) { return find(view.flaws(), id); }

    private static Optional<Line> find(List<Line> in, String id) {
        return in.stream().filter(l -> l.id().equals(id)).findFirst();
    }
}
