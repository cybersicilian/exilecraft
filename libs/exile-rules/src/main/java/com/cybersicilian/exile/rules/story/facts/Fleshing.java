package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.story.Outline;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.FigureFacts.Option;
import com.cybersicilian.exile.rules.story.facts.StoryFact.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Fleshing out the world (docs/exile-ai.md § Fleshing out the world, #1658): after the history, before the first
 * player, the director adds story facts: figures' inner lives, site stories with their last pages, the minor figures
 * those stories need, and the heirlooms' epithets. Closed fields are picked ({@link Picks}); each fact's one sentence is
 * a template unless the writer's passes {@link Wording#problems}. Pure and seeded: the same ledger, seed and picks give
 * the same facts.
 */
public final class Fleshing {
    private Fleshing() {
    }

    /** Names a minor figure from their people (Exile Core's Peoples, #1540); the same seed gives the same name. */
    public interface Namer {
        String name(CultureId people, Sex sex, long seed);
    }

    /**
     * The writer's slot (#1656): a sentence for a fact, with the fact's own slots and no names of its own. Empty means
     * the template stands.
     */
    public interface Writer {
        Writer NONE = f -> Optional.empty();

        Optional<String> write(StoryFact fact);
    }

    /** Everything one pass added, and the writer's sentences it turned down. */
    public record Fleshed(List<InnerLife> figures, List<SiteStory> sites, List<MinorFigure> minor,
                          List<ArtifactEpithet> artifacts, List<String> rejected) {
        public Fleshed {
            figures = List.copyOf(figures);
            sites = List.copyOf(sites);
            minor = List.copyOf(minor);
            artifacts = List.copyOf(artifacts);
            rejected = List.copyOf(rejected);
        }

        public static final Fleshed NONE = new Fleshed(List.of(), List.of(), List.of(), List.of(), List.of());

        public List<StoryFact> all() {
            return Stream.of(figures, sites, minor, artifacts).<StoryFact>flatMap(List::stream).toList();
        }

        public Optional<InnerLife> figure(Ref.PersonRef p) {
            return figures.stream().filter(f -> f.subject().equals(p)).findFirst();
        }
    }

    public static Fleshed run(StoryWorld w, long seed, Picks picks, Namer namer, Writer writer) {
        List<String> rejected = new ArrayList<>();
        Set<String> named = new HashSet<>();
        FigureFacts facts = new FigureFacts(w);
        List<InnerLife> figures = new ArrayList<>();
        for (Person p : figures(w)) facts.of(p).map(o -> inner(p, o, w, picks)).ifPresent(f -> figures.add(write(f, writer, rejected)));
        List<SiteStory> sites = new ArrayList<>();
        List<MinorFigure> minor = new ArrayList<>();
        SiteStories.of(w).forEach(s -> sites.add(write(s, writer, rejected)));
        SiteStories.survivors(w, sites, seed, namer, named).forEach(m -> minor.add(write(m, writer, rejected)));
        for (InnerLife f : figures) witness(f, w, seed, namer, named).ifPresent(m -> minor.add(write(m, writer, rejected)));
        List<ArtifactEpithet> artifacts = new ArrayList<>();
        Epithets.of(w, picks).forEach(a -> artifacts.add(write(a, writer, rejected)));
        return new Fleshed(figures, sites, minor, artifacts, rejected);
    }

    /** Plan the complete set of facts before requesting any written sentences. */
    public static Fleshed plan(StoryWorld w, long seed, Picks picks, Namer namer) {
        return run(w, seed, picks, namer, Writer.NONE);
    }

    /** Apply sentences to an already planned set, retaining templates for absent or invalid answers. */
    public static Fleshed writePlanned(Fleshed planned, Writer writer) {
        List<String> rejected = new ArrayList<>(planned.rejected());
        List<InnerLife> figures = planned.figures().stream().map(f -> write(f, writer, rejected)).toList();
        List<SiteStory> sites = planned.sites().stream().map(f -> write(f, writer, rejected)).toList();
        List<MinorFigure> minor = planned.minor().stream().map(f -> write(f, writer, rejected)).toList();
        List<ArtifactEpithet> artifacts = planned.artifacts().stream().map(f -> write(f, writer, rejected)).toList();
        return new Fleshed(figures, sites, minor, artifacts, rejected);
    }

    /** The figures worth an inner life: the living who hold a title or have earned an epithet. */
    static List<Person> figures(StoryWorld w) {
        return w.s.people().stream().filter(Person::alive)
                .filter(p -> !w.ix.heldBy(p.id()).isEmpty() || p.epithetKey().isPresent()).toList();
    }

    private static InnerLife inner(Person p, FigureFacts.Options o, StoryWorld w, Picks picks) {
        Map<String, List<? extends Option<?>>> by = new LinkedHashMap<>();
        by.put("want", o.want());
        by.put("wound", o.wound());
        by.put("fear", o.fear());
        by.put("secret", o.secret());
        by.put("voice", o.voice());
        by.put("habit", o.habit());
        by.put("habit2", o.habit());
        Map<String, Picks.Field> fields = new LinkedHashMap<>();
        Map<String, Object> sheet = new LinkedHashMap<>();
        Map<String, Map<String, String>> labelled = new LinkedHashMap<>();
        by.forEach((k, l) -> {
            List<String> labels = labels(l, w);
            fields.put(k, new Picks.Field(labels, (int) l.stream().filter(Option::deed).count()));
            Map<String, String> why = new LinkedHashMap<>();
            for (int i = 0; i < l.size(); i++) why.put(labels.get(i), evidence(l.get(i), w));
            labelled.put(k, why);
        });
        sheet.put("traits", p.traits().stream().map(Enum::name).toList());
        sheet.put("options", labelled);
        String id = "figure:" + p.id().v();
        Map<String, String> got = picks.pick("story_inner_life", id, sheet, fields);
        Option<Inner.Habit> h1 = chosen(o.habit(), fields.get("habit"), got.get("habit"));
        Option<Inner.Habit> h2 = chosen(o.habit(), fields.get("habit2"), got.get("habit2"));
        if (h2.value() == h1.value()) h2 = o.habit().stream().filter(x -> x.value() != h1.value()).findFirst().orElse(h2);
        InnerLife f = new InnerLife(id, Ref.of(p.id()), chosen(o.want(), fields.get("want"), got.get("want")).pick(),
                chosen(o.wound(), fields.get("wound"), got.get("wound")).pick(),
                chosen(o.fear(), fields.get("fear"), got.get("fear")).pick(),
                chosen(o.secret(), fields.get("secret"), got.get("secret")).pick(),
                chosen(o.voice(), fields.get("voice"), got.get("voice")).pick(),
                h1.value() == h2.value() ? List.of(h1.pick()) : List.of(h1.pick(), h2.pick()), FactText.EMPTY);
        return new InnerLife(f.id(), f.subject(), f.want(), f.wound(), f.fear(), f.secret(), f.voice(), f.habits(),
                FactText.line(f));
    }

    /** A witness to a murder or a betrayal behind a figure's wound, named by their people. */
    private static Optional<MinorFigure> witness(InnerLife f, StoryWorld w, long seed, Namer namer, Set<String> named) {
        Inner.Wound v = f.wound().value();
        if ((v != Inner.Wound.KIN_MURDERED && v != Inner.Wound.BETRAYED) || f.wound().about().isEmpty()) return Optional.empty();
        Optional<CultureId> people = w.houseOf(f.subject().id()).map(h -> w.ix.house(h).culture());
        if (people.isEmpty()) return Optional.empty();
        long event = f.wound().event();
        int turn = w.event(event).map(e -> e.turn()).orElse(0);
        Sex sex = Dice.roll(seed, turn, 9311, event, 1) < 0.5 ? Sex.FEMALE : Sex.MALE;
        String name = unique(namer, people.get(), sex, Dice.hash(seed, (int) event, 9312, 0), named);
        Ref about = f.wound().about().get();
        return Optional.of(new MinorFigure("witness:" + event, MinorFigure.Kind.WITNESS, name, people.get(), sex, about,
                event, FactText.witness(v == Inner.Wound.KIN_MURDERED, name, about, turn)));
    }

    /** A name no other minor figure of this world bears, when a few draws find one. */
    static String unique(Namer namer, CultureId people, Sex sex, long seed, Set<String> named) {
        String name = namer.name(people, sex, seed);
        for (int i = 1; i < 8 && named.contains(name); i++) name = namer.name(people, sex, seed + i);
        named.add(name);
        return name;
    }

    private static <E extends Enum<E>> Option<E> chosen(List<Option<E>> l, Picks.Field f, String label) {
        int i = label == null ? -1 : f.labels().indexOf(label);
        return l.get(Math.max(0, i));
    }

    /** One label per option: its value, and whom it names where two share a value. */
    static List<String> labels(List<? extends Option<?>> l, StoryWorld w) {
        List<String> out = new ArrayList<>();
        for (Option<?> o : l) {
            String label = o.value().name() + o.about().map(a -> ": " + Outline.name(a, w)).orElse("");
            while (out.contains(label)) label += "'";
            out.add(label);
        }
        return out;
    }

    /** What the judge reads of an option: the event behind it, by kind and year. */
    private static String evidence(Option<?> o, StoryWorld w) {
        return w.event(o.event()).map(e -> e.getClass().getSimpleName() + " in year " + e.turn() / StoryWorld.TURNS_A_YEAR
                + (o.deed() ? "" : " (a leaning of character)")).orElse("");
    }

    /** The writer's sentence in place of the template, when it passes the check; else the template, and why. */
    @SuppressWarnings("unchecked")
    static <F extends StoryFact> F write(F f, Writer writer, List<String> rejected) {
        Optional<String> text = writer.write(f);
        if (text.isEmpty()) return f;
        List<String> why = Wording.problems(text.get(), f.said().slots().keySet());
        if (!why.isEmpty()) {
            rejected.add(f.id() + ": " + String.join("; ", why));
            return f;
        }
        Said s = new Said(text.get(), f.said().slots(), Source.WRITER);
        return (F) switch (f) {
            case InnerLife x -> new InnerLife(x.id(), x.subject(), x.want(), x.wound(), x.fear(), x.secret(), x.voice(), x.habits(), s);
            case SiteStory x -> new SiteStory(x.id(), x.subject(), x.built(), x.fell(), x.dead(), x.page(), s);
            case MinorFigure x -> new MinorFigure(x.id(), x.kind(), x.name(), x.people(), x.sex(), x.subject(), x.event(), s);
            case ArtifactEpithet x -> new ArtifactEpithet(x.id(), x.subject(), x.deed(), x.event(), x.who(), x.where(), s);
        };
    }
}
