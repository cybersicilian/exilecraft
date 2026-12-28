package com.cybersicilian.exile.rules.realm.history;

import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.artifact.ArtifactCard;
import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest;
import com.cybersicilian.exile.rules.realm.calc.Heirlooms;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.DeJure;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.*;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.world.Land;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Renders realm events as plain chronicle lines, for the Chronicle, a test or a debug command. It must hear every
 * event, in order: it learns
 * names as it goes: people from genesis and births, houses from genesis and raisings, holdings from their lands (by
 * the lands' display names), wars from their declaring, heirlooms from their commissioning. A siege that holds
 * season after season is told once, when its town falls or its war ends.
 */
public final class Annals {
    private static final String[] SEASONS = {"spring", "summer", "autumn", "winter"};
    private static final String[] MISHAPS = {"was lost to fire", "was lost in a flood", "went down with a ship",
            "was lost on the road"};
    private final TurnConfig c;
    private final Map<Integer, Person> people = new HashMap<>();
    private final Map<Integer, House> houses = new HashMap<>();
    private final Map<Integer, String> holdings = new HashMap<>();
    private final Map<Integer, String> lands = new HashMap<>();
    private final Map<Integer, War> wars = new HashMap<>();
    private final Map<Integer, Grudge> grudges = new HashMap<>();
    private final Map<Integer, Integer> held = new HashMap<>();
    private final Map<Integer, LandId> siegedAt = new HashMap<>();
    private final Map<Integer, String> heirlooms = new HashMap<>();
    /** Each heirloom as its making and subsequent moves generated it (#1425, #3278), its title as {@link #heirlooms} has it. */
    private final Map<Integer, ArtifactCard> cards = new HashMap<>();
    /** Each heirloom's generated runtime stats profile (#3287), keyed by realm artifact id. */
    private final Map<Integer, ArtifactProfile> profiles = new HashMap<>();
    private final Map<Integer, HeirloomRecord> heirloomRecords = new HashMap<>();
    private final Map<Integer, HouseId> keepers = new HashMap<>();
    private final Map<Integer, String> beasts = new HashMap<>();
    private final int yearZero;

    private record HeirloomRecord(Artifact artifact, String maker, String house, HouseId madeHouse, int madeYear,
                                  List<ArtifactRequest.LifeEvent> life) {
    }

    /**
     * From the records at any turn: genesis for a history told from its start, or the records a live season begins
     * from. What only the told events knew (how many seasons a siege has held) starts again from nothing.
     */
    public Annals(RealmState genesis, List<Land> landList, TurnConfig c, int yearZero) {
        this.c = c;
        this.yearZero = yearZero;
        DeJure dj = genesis.deJure();
        genesis.people().forEach(p -> people.put(p.id().v(), p));
        genesis.houses().forEach(h -> houses.put(h.id().v(), h));
        landList.forEach(l -> lands.put(l.id().v(), l.name()));
        genesis.holdings().forEach(this::name);
        dj.duchies().forEach((id, ls) -> holdings.put(id.v(), "the Duchy of " + lands.get(ls.get(0).v())));
        dj.kingdoms().forEach((id, ds) -> holdings.put(id.v(), "the Kingdom of "
                + lands.get(dj.duchies().get(ds.get(0)).get(0).v())));
        if (genesis.turn() > 0) genesis.holdings().forEach(this::name);   // titles raised since, in their people's words
        genesis.wars().forEach(w -> wars.put(w.id().v(), w));
        genesis.grudges().forEach(g -> grudges.put(g.id().v(), g));
        genesis.beasts().forEach(b -> beasts.put(b.id().v(), b.kind().replace('_', ' ')));
        genesis.artifacts().forEach(this::keep);
    }

    /**
     * The heirlooms' titles told so far, by artifact id. A title is spelled for the house its maker was of then, which
     * the records forget, so a teller resumed later {@link #recall}s them.
     */
    public Map<Integer, String> titles() {
        return Map.copyOf(heirlooms);
    }

    /** The heirlooms' cards (title as told, trait, history and art), by artifact id, for what a find carries. */
    public Map<Integer, ArtifactCard> cards() {
        Map<Integer, ArtifactCard> out = new HashMap<>();
        cards.forEach((id, c) -> out.put(id, c.titled(heirlooms.get(id))));
        return out;
    }

    /** The heirlooms' generated runtime stats profiles (#3287), by artifact id, for what a find turns into. */
    public Map<Integer, ArtifactProfile> profiles() {
        return Map.copyOf(profiles);
    }

    /**
     * The ledger facts (maker, house, years, and every deed's actor and place) behind each heirloom's card history, by
     * artifact id, for {@code Wording.unbacked} checks (#3278).
     */
    public Map<Integer, List<String>> cardFacts() {
        Map<Integer, List<String>> out = new HashMap<>();
        heirloomRecords.forEach((id, rec) -> {
            List<String> facts = new ArrayList<>();
            facts.add(rec.maker());
            facts.add(rec.house());
            facts.add(String.valueOf(Math.abs(rec.madeYear())));
            for (ArtifactRequest.LifeEvent e : rec.life()) {
                facts.add(e.who());
                facts.add(e.where());
                facts.add(String.valueOf(Math.abs(e.year())));
            }
            out.put(id, List.copyOf(facts));
        });
        return out;
    }

    /** Takes titles told before, over the ones spelled from the records (for the maker's house as it is now). */
    public void recall(Map<Integer, String> told) {
        heirlooms.putAll(told);
    }

    /** The opening snapshot alone has no deed actors or places. Keep the saved roll and restore its inputs
     * before any new move, so a live season cannot erase the prehistory of every item. */
    public void resume(Map<Integer, ArtifactCard> saved, Map<Integer, ArtifactProfile> stats) {
        saved.forEach((id, card) -> {
            HeirloomRecord rec = heirloomRecords.get(id);
            if (rec == null) return;
            cards.put(id, card);
            rec.life().clear();
            rec.life().addAll(card.life());
            ArtifactProfile profile = stats.get(id);
            if (profile == null) return;
            profiles.put(id, profile);
            // A legacy commission may predate the new variants. Keep its original physical form.
            Artifact a = rec.artifact();
            if (Heirlooms.form(a.form()) != profile.form()) {
                Artifact.Form form = profile.form() == com.cybersicilian.exile.rules.artifact.ArtifactForm.CHALICE
                        ? Artifact.Form.RELIC : Artifact.Form.valueOf(profile.form().name());
                var old = new Artifact(a.id(), form, profile.mainMaterialId(), a.maker(), a.holder(),
                        a.lostAt(), a.lostIn(), a.life());
                heirloomRecords.put(id, new HeirloomRecord(old, rec.maker(), rec.house(), rec.madeHouse(),
                        rec.madeYear(), rec.life()));
            }
        });
    }

    /**
     * Learns an heirloom: its keeper, and its title as its making named it, for the maker's house (an heirloom is made
     * for its maker's house, which holds it then).
     */
    private void keep(Artifact a) {
        int turn = a.life().isEmpty() ? 0 : a.life().get(0).turn();
        keep(a, turn, Optional.empty(), null);
    }

    private void keepMade(ArtifactMade m) {
        keep(m.artifact(), m.turn(), Optional.of(m.occasion()), m.where());
    }

    private void keep(Artifact commission, int turn, Optional<Occasion> occasion, LandId where) {
        Artifact a = Heirlooms.commissioned(commission, c.seed());
        Person maker = people.get(a.maker().v());
        a.holder().ifPresent(h -> keepers.put(a.id().v(), h));
        HouseId made = maker != null ? maker.house() : a.holder().orElse(null);
        String makerName = bare(a.maker());
        String houseName = made == null || !houses.containsKey(made.v()) ? "a fallen house" : house(made);
        int madeYear = -(yearZero + turn / 4);
        List<ArtifactRequest.LifeEvent> life = new ArrayList<>();
        if (occasion.isPresent()) {
            String styledHouse = made == null || !houses.containsKey(made.v()) ? houseName : styled(made);
            String place = where == null ? "the wilds" : land(where);
            switch (occasion.get()) {
                case WEDDING -> life.add(new ArtifactRequest.LifeEvent(ArtifactRequest.Deed.WED, madeYear, styledHouse, place));
                case VICTORY -> life.add(new ArtifactRequest.LifeEvent(ArtifactRequest.Deed.WAR, madeYear, styledHouse, place));
                case CORONATION, FOUNDING -> { }
            }
        }
        var titled = Heirlooms.generate(a, c.seed(), makerName, houseName, madeYear);
        heirlooms.put(a.id().v(), titled.title());
        HeirloomRecord rec = new HeirloomRecord(a, makerName, houseName, made, madeYear, life);
        heirloomRecords.put(a.id().v(), rec);
        var generated = life.isEmpty() ? titled : Heirlooms.generate(a, c.seed(), makerName, houseName, madeYear, life);
        cards.put(a.id().v(), ArtifactCard.of(generated, life).titled(titled.title()));
        profiles.put(a.id().v(), ArtifactProfile.of(generated));
    }

    /** Names a holding by its people's word for its rank and its first land (a higher title keeps its de jure land). */
    private void name(Holding h) {
        String place = h.lands().isEmpty() ? holdings.getOrDefault(h.id().v(), "the Realm of the Wilds")
                .replaceFirst("^the [^ ]+( [^ ]+)? of ", "") : lands.get(h.lands().get(0).v());
        holdings.put(h.id().v(), "the " + c.culture(h.culture()).names().title(h.rank()) + " of " + place);
    }

    public String date(int turn) {
        return String.format("Year %4d, %-6s", yearZero + turn / 4, SEASONS[Math.floorMod(turn, 4)]);
    }

    /** A person's name and ordinal, without house or epithet: {@code Kestra II}. */
    String bare(PersonId id) {
        Person p = people.get(id.v());
        if (p == null || p.given().isEmpty()) return "someone";
        return p.given() + (p.ordinal() > 1 ? " " + roman(p.ordinal()) : "");
    }

    String who(PersonId id) {
        Person p = people.get(id.v());
        if (p == null) return "someone";
        return bare(id) + " of " + house(p.house()) + p.epithetKey().map(e -> " " + epithet(e)).orElse("");
    }

    /** A house's own name: {@code Coldwater}, {@code the Ashen Choir}. */
    String house(HouseId id) {
        return houses.get(id.v()).nameKey().replaceFirst("^house\\.", "");
    }

    /** A house as a sentence names it: {@code House Coldwater}, or {@code the Ashen Choir} as it stands. */
    String styled(HouseId id) {
        String n = house(id);
        return n.startsWith("the ") ? n : "House " + n;
    }

    static String epithet(String key) {
        String[] w = key.replace("epithet.", "").split("_");
        StringBuilder b = new StringBuilder();
        for (String s : w) {
            if (!b.isEmpty()) b.append(' ');
            b.append(s.equals("the") || s.equals("of") ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1));
        }
        return b.toString();
    }

    static String roman(int n) {
        String[] r = {"X", "IX", "V", "IV", "I"};
        int[] v = {10, 9, 5, 4, 1};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < v.length; i++) while (n >= v[i]) { b.append(r[i]); n -= v[i]; }
        return b.toString();
    }

    String holding(HoldingId id) {
        return holdings.getOrDefault(id.v(), "a holding");
    }

    String land(LandId id) {
        return lands.getOrDefault(id.v(), "the wilds");
    }

    /** {@link #tell} with its date, for anything a season talks of. */
    public Optional<String> line(RealmEvent e) {
        return tell(e, 30).map(t -> date(e.turn()) + " | " + t);
    }

    /** Learns from the event, then says what happened; empty when it is quieter than {@code salience}. */
    public Optional<String> tell(RealmEvent e, int salience) {
        learn(e);
        boolean counts = e instanceof SiegeSettled || e instanceof PeaceMade || e instanceof ArtifactMoved; // these learn as they tell
        if (e.salience() < salience && !counts) return Optional.empty();
        String text = switch (e) {
            case PersonDied d -> who(d.person()) + switch (d.death()) {
                case AGE -> " died of old age";
                case PLAGUE -> " died of plague";
                case STARFALL -> " was killed by the Starfall";
                case WAR -> " fell in battle";
                case FLOOD -> " drowned when the river rose";
                case BEAST -> " was killed by a beast";
                case MURDER -> " was murdered";
            };
            case Married m -> who(m.a()) + " wed " + who(m.b());
            case HeirSucceeded h -> who(h.heir()) + " succeeded to " + holding(h.holding())
                    + (h.viaMarriage() ? ", by marriage" : "") + (h.legitimacy() < 100 ? ", doubted" : "");
            case TitleSplit t -> holding(t.holding()) + " was split off to " + who(t.heir());
            case Contested ct -> styled(ct.claimant()) + " contested " + who(ct.heir()) + "'s right to "
                    + holding(ct.holding());
            case FactionFormed f -> f.members().size() + " vassals of " + holding(f.liege()) + " banded together";
            case DemandGranted d -> holding(d.liege()) + " lowered its tithe";
            case DemandRefused d -> holding(d.liege()) + " refused its vassals' demand";
            case Revolted r -> holding(r.rebel()) + " rose against " + holding(r.oldLiege())
                    + r.newLiege().map(n -> " and swore to " + holding(n)).orElse(" and went free");
            case SworeFealty f -> holding(f.vassal()) + " swore fealty to " + holding(f.liege());
            case PactBroken p -> styled(p.breaker()) + switch (p.kind()) {
                case TRADE -> " shut its roads to ";
                case TRIBUTE -> " stopped its tribute to ";
                case GOODWILL -> " took back its goodwill from ";
                default -> " broke faith with ";
            } + styled(p.other());
            case WarDeclared w -> styled(w.war().attacker()) + " made war on " + styled(w.war().defender()) + " "
                    + casus(w.war().casus(), holding(w.war().goal()));
            case SiegeSettled s -> siege(s);
            case PeaceMade p -> peace(p);
            case Witnessed w -> styled(w.witness()) + " of the Starwatch witnessed the peace";
            case HoldingChangedHands h -> holding(h.holding()) + " passed to "
                    + h.holder().map(this::who).orElse("no one") + switch (h.why()) {
                        case CEDED -> " by treaty";
                        case LIEGE_TOOK -> ", its liege";
                        case ESCHEAT -> ", a reeve of the land";
                        case ELECTED -> " by election";
                        case GRANTED -> ", by grant of its liege";
                    };
            case Usurped u -> who(u.title().holder().get()) + (u.from().isPresent() ? " usurped " : " raised ")
                    + holding(u.title().id());
            case Elevated el -> holding(el.holding()) + " rose to independence"
                    + el.created().map(t -> " as " + holding(t.id())).orElse("");
            case Dissolved d -> holding(d.holding()) + " dissolved";
            case HamletFounded f -> who(f.barony().holder().get()) + " founded a hamlet at " + land(f.land());
            case ArtifactMade a -> who(a.artifact().maker()) + " had " + heirlooms.get(a.artifact().id().v())
                    + " made " + switch (a.occasion()) {
                        case CORONATION -> "for a coronation";
                        case VICTORY -> "for a victory";
                        case WEDDING -> "for a wedding";
                        case FOUNDING -> "for the founding of " + land(e.where());
                    };
            case ArtifactMoved m -> moved(m);
            case EpithetEarned ep -> bare(ep.person()) + " of " + house(people.get(ep.person().v()).house())
                    + " was named " + epithet(ep.epithet());
            case HouseEnded h -> styled(h.house()) + " ended";
            case HouseRaised r -> styled(r.house().id()) + " rose from a reeve's family at " + land(e.where());
            case GrudgeSworn g -> styled(g.grudge().holder()) + " swore a grudge ("
                    + g.grudge().tag().name().toLowerCase().replace('_', ' ') + ") against "
                    + styled(g.grudge().against());
            case GrudgeSettled g -> settled(grudges.get(g.grudge().v()));
            case PactMade p -> switch (p.pact().kind()) {
                case TRADE -> styled(p.pact().a()) + " and " + styled(p.pact().b()) + " opened their roads to each other";
                case TRIBUTE -> styled(p.pact().payer().get()) + " paid tribute to " + styled(p.pact().protector().get())
                        + " for its protection";
                case GOODWILL -> "a gift passed between " + styled(p.pact().a()) + " and " + styled(p.pact().b());
                default -> styled(p.pact().a()) + " and " + styled(p.pact().b()) + " allied";
            };
            case BeastWoke w -> "a " + beasts.get(w.beast().id().v()) + " woke at " + land(e.where());
            case BeastRaided r -> "the " + beasts.get(r.beast().v()) + (r.razed() ? " laid waste to " : " fell on ")
                    + "a town in " + land(e.where()) + ", and " + r.dead() + " died";
            case PlotFound f -> "a plot came to light (" + f.how().name().toLowerCase().replace('_', ' ') + ")";
            case BeastSlain sl -> who(sl.hero()) + " slew the " + beasts.get(sl.beast().v()) + " in its lair at "
                    + land(e.where());
            default -> e.key().value();
        };
        return text.isEmpty() || e.salience() < salience ? Optional.empty() : Optional.of(text);
    }

    private static String casus(War.Casus casus, String goal) {
        return switch (casus) {
            case CLAIM -> "to press its claim on " + goal;
            case CONTEST -> "contesting " + goal;
            case REVOLT -> "to bring " + goal + " back to heel";
            case CONQUEST -> "to take " + goal;
            case HOSTILITY -> "over old hatreds, for " + goal;
        };
    }

    /** A held siege is counted, not told; a fall is told with the seasons it took. */
    private String siege(SiegeSettled s) {
        int w = s.war().v();
        if (s.outcome() == Outcome.HELD) {
            held.merge(w, 1, Integer::sum);
            siegedAt.put(w, s.where());
            return "";
        }
        int seasons = held.getOrDefault(w, 0) + 1;
        held.remove(w);
        siegedAt.remove(w);
        War war = wars.get(w);
        String by = war == null ? "its besiegers" : styled(war.attacker());
        String how = switch (s.outcome()) {
            case SACKED -> " was sacked by ";
            case RAZED -> " was razed by ";
            default -> " fell to ";
        };
        return land(s.where()) + how + by + (seasons > 1 ? " after a siege of " + seasons + " seasons" : "")
                + (s.dead() > 0 ? ", " + s.dead() + " dead" : "");
    }

    private String peace(PeaceMade p) {
        War w = wars.remove(p.war().v());
        int seasons = held.getOrDefault(p.war().v(), 0);
        String siege = seasons > 0 ? "after " + seasons + (seasons == 1 ? " season" : " seasons") + " of siege at "
                + land(siegedAt.get(p.war().v())) + ", " : "";
        held.remove(p.war().v());
        siegedAt.remove(p.war().v());
        if (w == null) return "";
        if (p.winner() == Side.NONE) {
            return siege + "the war of " + styled(w.attacker()) + " on " + styled(w.defender())
                    + " ended in a white peace";
        }
        boolean attackerWon = p.winner() == Side.ATTACKER;
        HouseId winner = attackerWon ? w.attacker() : w.defender();
        HouseId loser = attackerWon ? w.defender() : w.attacker();
        List<String> gave = new ArrayList<>();
        for (Term t : p.terms()) {
            switch (t) {
                case CEDE -> gave.add("ceded " + holding(w.goal()));
                case TRIBUTE -> gave.add("paid tribute");
                case ARTIFACT -> gave.add("gave up an heirloom");
                default -> { }
            }
        }
        if (gave.isEmpty()) return siege + styled(winner) + " won its war with " + styled(loser);
        String terms = gave.size() == 1 ? gave.get(0)
                : String.join(", ", gave.subList(0, gave.size() - 1)) + " and " + gave.get(gave.size() - 1);
        return siege + styled(loser) + " made peace: it " + terms + " to " + styled(winner);
    }

    private String moved(ArtifactMoved m) {
        String it = heirlooms.getOrDefault(m.artifact().v(), "an heirloom");
        HouseId from = keepers.get(m.artifact().v());
        m.to().ifPresentOrElse(h -> keepers.put(m.artifact().v(), h), () -> keepers.remove(m.artifact().v()));
        recordMove(m, from);
        return switch (m.how()) {
            case SURRENDERED -> it + " passed to " + m.to().map(this::styled).orElse("no one");
            case PLUNDERED -> m.to().map(h -> styled(h) + " carried off " + it)
                    .orElse(it + " was lost in the sack of " + land(m.where()));
            case EXTINCTION -> (from == null ? "its house" : styled(from)) + " ended" + m.to()
                    .map(h -> ", and " + it + " passed to " + styled(h)).orElse(", and " + it + " was lost");
            case MISHAP -> it + " " + MISHAPS[Math.floorMod(m.artifact().v(), MISHAPS.length)];
            case STOLEN -> it + " was stolen" + m.to().map(h -> " (by " + styled(h) + ", though none could prove it)").orElse("");
        };
    }

    /** Appends an {@link ArtifactMoved} deed to its heirloom's history card (#3278). */
    private void recordMove(ArtifactMoved m, HouseId from) {
        HeirloomRecord rec = heirloomRecords.get(m.artifact().v());
        if (rec == null) return;
        int year = -(yearZero + m.turn() / 4);
        String place = land(m.where());
        String fromHouse = from == null || !houses.containsKey(from.v()) ? rec.house() : styled(from);
        String toHouse = m.to().filter(h -> houses.containsKey(h.v())).map(this::styled).orElse("unknown hands");
        ArtifactRequest.Deed deed;
        String who;
        if (m.to().isPresent() && rec.madeHouse() != null && m.to().get().equals(rec.madeHouse()) && !rec.life().isEmpty()) {
            deed = ArtifactRequest.Deed.RECOVERED;
            who = toHouse;
        } else {
            switch (m.how()) {
                case PLUNDERED -> {
                    deed = m.to().isPresent() ? ArtifactRequest.Deed.PLUNDERED : ArtifactRequest.Deed.LOST;
                    who = m.to().isPresent() ? toHouse : fromHouse;
                }
                case STOLEN -> {
                    deed = ArtifactRequest.Deed.STOLEN;
                    who = toHouse;
                }
                case SURRENDERED, EXTINCTION -> {
                    deed = m.to().isPresent() ? ArtifactRequest.Deed.TREASURED : ArtifactRequest.Deed.LOST;
                    who = m.to().isPresent() ? toHouse : fromHouse;
                }
                case MISHAP -> {
                    deed = ArtifactRequest.Deed.LOST;
                    who = fromHouse;
                }
                default -> {
                    deed = ArtifactRequest.Deed.LOST;
                    who = fromHouse;
                }
            }
        }
        rec.life().add(new ArtifactRequest.LifeEvent(deed, year, who, place));
        var updated = Heirlooms.generate(rec.artifact(), c.seed(), rec.maker(), rec.house(), rec.madeYear(), rec.life());
        cards.put(m.artifact().v(), ArtifactCard.of(updated, rec.life()).titled(heirlooms.get(m.artifact().v())));
        profiles.put(m.artifact().v(), ArtifactProfile.of(updated));
    }

    /** A grudge laid down, with its two houses and what it was over (#1562); one sworn before the telling began is unnamed. */
    private String settled(Grudge g) {
        if (g == null) return "an old grudge was settled";
        return styled(g.holder()) + " laid down its grudge against " + styled(g.against()) + " over " + switch (g.tag()) {
            case TAXED -> "a hard tithe";
            case BLED_IN_WAR -> "the blood spilt in its wars";
            case DISPUTED_HEIR -> "a disputed heir";
            case SACKED -> "a sacked town";
            case BETRAYED -> "a betrayal";
            case KIN_SLAIN -> "slain kin";
        };
    }

    private void learn(RealmEvent e) {
        switch (e) {
            case PersonBorn b -> people.put(b.person().id().v(), b.person());
            case HouseRaised r -> {
                houses.put(r.house().id().v(), r.house());
                people.put(r.founder().id().v(), r.founder());
            }
            case HamletFounded f -> name(f.barony());
            case Usurped u -> name(u.title());
            case Elevated el -> el.created().ifPresent(this::name);
            case WarDeclared w -> wars.put(w.war().id().v(), w.war());
            case GrudgeSworn g -> grudges.put(g.grudge().id().v(), g.grudge());
            // A grudge passes to the heir's house with the headship, as the ledger folds it, so a chronicle told from
            // the start names the house that lays it down, as one resumed from the records does.
            case HeirSucceeded h when h.houseHead() -> grudges.replaceAll((k, g) ->
                    g.holder().equals(h.fromHouse()) ? g.passedTo(h.heirHouse()) : g);
            case BeastWoke w -> beasts.put(w.beast().id().v(), w.beast().kind().replace('_', ' '));
            case EpithetEarned ep -> people.computeIfPresent(ep.person().v(), (k, p) -> p.withEpithet(ep.epithet()));
            case ArtifactMade a -> keepMade(a);
            default -> { }
        }
    }
}
