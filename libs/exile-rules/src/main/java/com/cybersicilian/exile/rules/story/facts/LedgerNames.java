package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.LifeEvent;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.calc.BeastNames;
import com.cybersicilian.exile.rules.realm.calc.Heirlooms;
import com.cybersicilian.exile.rules.realm.calc.SiteNames;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.Said.Slot;

import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;

/**
 * The ledger's names as players read them: people by their given name and house, places by the names their peoples gave
 * them (Peoples, #1540), heirlooms by R9's naming, seasons by the calendar the caller gives. What the Chronicle says of
 * the same things uses the same words.
 */
public final class LedgerNames implements FactText.Names {
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
    private final StoryWorld w;
    private final Peoples peoples;
    private final long seed;
    private final int yearZero;
    private final IntFunction<String> when;

    /**
     * @param yearZero the history's first year, as the Chronicle counts it ({@code Prehistory.Ages#year(0)})
     * @param when     a season of the history in words
     */
    public LedgerNames(StoryWorld w, Peoples peoples, long seed, int yearZero, IntFunction<String> when) {
        this.w = w;
        this.peoples = peoples;
        this.seed = seed;
        this.yearZero = yearZero;
        this.when = when;
    }

    @Override
    public String name(Ref r) {
        return switch (r) {
            case Ref.PersonRef p -> person(p.id());
            case Ref.HouseRef h -> house(h.id());
            case Ref.HoldingRef h -> holding(w.ix.holding(h.id()));
            case Ref.LandRef l -> land(l.id());
            case Ref.TownRef t -> w.town(t.id()).map(x -> "the town in " + land(x.land())).orElse("a town now gone");
            case Ref.ArtifactRef a -> w.artifact(a.id()).map(x -> made(x, List.of()).name()).orElse("a lost heirloom");
            case Ref.WarRef x -> w.war(x.v()).map(v -> "the war of " + house(v.attacker()) + " on " + house(v.defender()))
                    .orElse("an old war");
            case Ref.SiteRef x -> w.site(x.id()).map(this::site).orElse("a place forgotten");
            case Ref.BeastRef x -> w.beast(x.id()).map(b -> {
                String n = BeastNames.spell(peoples, seed, b);
                return n.isEmpty() ? "the " + b.kind().replace('_', ' ') + " of " + land(b.land()) : n;
            }).orElse("a beast of old");
        };
    }

    @Override
    public String when(int turn) {
        return when.apply(turn);
    }

    @Override
    public String epithet(Slot.Epithet e) {
        return w.artifact(e.artifact().id()).map(a -> made(a, List.of(new LifeEvent(e.deed(), year(e.turn()),
                e.who().map(this::name).orElse("its keepers"), e.where().map(this::name).orElse("the wilds")))).epithet())
                .orElse("the lost one");
    }

    private com.cybersicilian.exile.rules.artifact.Artifact made(Artifact a, List<LifeEvent> life) {
        HouseId madeFor = w.person(a.maker()).map(p -> p.house()).or(a::holder).orElse(null);
        int turn = a.life().isEmpty() ? 0 : a.life().get(0).turn();
        String maker = w.person(a.maker()).map(p -> bare(p.given(), p.ordinal())).orElse("a forgotten smith");
        return Heirlooms.generate(Heirlooms.commissioned(a, seed), seed, maker, madeFor == null ? "a fallen house" : house(madeFor), year(turn), life);
    }

    /** Years before the Wake, as R9 counts them (negative after it). */
    private int year(int turn) {
        return -(yearZero + turn / StoryWorld.TURNS_A_YEAR);
    }

    private String person(PersonId id) {
        return w.person(id).map(p -> bare(p.given(), p.ordinal()) + " of " + house(p.house()))
                .or(() -> w.lineage(id).map(l -> bare(l.given(), l.ordinal()) + " of " + house(l.house())))
                .orElse("someone long forgotten");
    }

    private static String bare(String given, int ordinal) {
        if (given.isEmpty()) return "someone";
        return given + (ordinal > 1 ? " " + (ordinal < ROMAN.length ? ROMAN[ordinal] : Integer.toString(ordinal)) : "");
    }

    private String house(HouseId id) {
        House h = w.ix.house(id);
        if (h == null) return "a fallen house";
        String n = h.nameKey().replaceFirst("^house\\.", "");
        return n.startsWith("the ") ? n : "House " + n;
    }

    private String holding(Holding h) {
        if (h == null) return "a lost title";
        return "the " + w.ix.culture(h.culture()).names().title(h.rank()) + " of " + land(w.ix.seat(h));
    }

    private String land(LandId id) {
        return w.land(id).map(Land::name).orElse("the wilds");
    }

    private String site(Site s) {
        String named = SiteNames.current(peoples, seed, s);
        if (!named.isEmpty()) return named;
        String of = s.house().map(this::house).orElse(land(s.land()));
        return switch (s.kind()) {
            case TOMB -> "the crypt of " + of;
            case VAULT -> "the vault of " + of;
            case CAMP -> "the camp of " + of;
            case SEAT, HAMLET -> "the town in " + land(s.land());
            default -> "the " + s.kind().name().toLowerCase(Locale.ROOT).replace('_', ' ') + " in " + land(s.land());
        };
    }
}
