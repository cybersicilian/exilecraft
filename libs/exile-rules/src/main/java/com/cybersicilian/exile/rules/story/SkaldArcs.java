package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.skald.SkaldEval.Tri;
import com.cybersicilian.exile.rules.skald.SkaldIr;
import com.cybersicilian.exile.rules.skald.SkaldRun;
import com.cybersicilian.exile.rules.story.Objective.Carry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * An archetype written in Skald, built into the questline {@link Arcs} would build (docs/quest-script.md P6, #1722).
 * The script says the beats, the roads each tenor opens, the deeds and the rewards; this class is the host port: it
 * binds the script's roles to the lead's cast, answers its facts from the story world, and turns each goal, deed
 * and reward word into the record it names. The shape's reversal and the lead's place are {@link Arcs#finish}'s, as
 * for every arc. {@code SkaldRecoveryTest} holds the Recovery package to {@code Arcs}' Java on the story tests'
 * seeds.
 */
public final class SkaldArcs {
    private SkaldArcs() {
    }

    /**
     * The archetypes {@link Arcs#build} tells from a script instead of its own Java: empty unless the play side sets
     * it (Legends' {@code SkaldPlay} sets Recovery, unless the server runs with
     * {@code -Dexile.skald.recovery=false}). A script that has no quest on a lead's hook leaves that lead to the
     * Java, and so does one that fails to build it ({@link #onFault} hears why).
     */
    public static volatile Map<Archetype, SkaldIr.Package> scripted = Map.of();

    /** Told when a script could not build a lead's questline and the Java told it instead; the play side logs it. */
    public static volatile java.util.function.Consumer<String> onFault = why -> {
    };

    /** The quest of a package that starts on this lead's hook ({@code quest lost on lead HEIRLOOM_LOST}). */
    public static Optional<SkaldIr.Quest> questFor(SkaldIr.Package ir, Lead l) {
        List<String> on = List.of("lead", l.hook().kind().name());
        return ir.quests().stream().filter(q -> q.on().equals(on)).findFirst();
    }

    /** The lead's cast as the script's roles see it; a role the lead does not cast is bound to nothing. */
    private static final class Binding implements SkaldRun.World {
        final Plot p;
        final Map<String, Optional<Ref>> roles = new LinkedHashMap<>();

        Binding(Plot p, SkaldIr.Quest quest) {
            this.p = p;
            for (SkaldIr.Role r : quest.cast()) {
                Optional<Ref> ref = source(r.source());
                if (ref.isEmpty() && !r.optional()) {
                    throw new IllegalStateException(p.lead.subject() + " casts no " + r.name() + " (" + r.source() + ")");
                }
                roles.put(r.name(), ref);
            }
        }

        /** Where a role comes from: the lead's own cast, or a place the story world works out. */
        private Optional<Ref> source(String source) {
            if (source.equals("heirloom.rest")) return Optional.of(Arcs.restingPlace(p));
            if (source.startsWith("lead.")) {
                String word = source.substring("lead.".length()).toUpperCase(Locale.ROOT);
                for (Role role : Role.values()) if (role.name().equals(word)) return p.lead.role(role);
            }
            throw new IllegalArgumentException("no role source " + source + " for a lead");
        }

        /** The ledger reference a word names: a role, or a role's house ({@code patron.house}). */
        Ref ref(String word) {
            int dot = word.indexOf('.');
            String head = dot < 0 ? word : word.substring(0, dot);
            Ref x = roles.getOrDefault(head, Optional.empty())
                    .orElseThrow(() -> new IllegalStateException(p.lead.subject() + " casts no " + head));
            if (dot < 0) return x;
            if (!word.substring(dot + 1).equals("house")) throw new IllegalArgumentException("no part " + word);
            return switch (x) {
                case Ref.PersonRef person -> Ref.of(p.w.houseOf(person.id()).orElseThrow());
                case Ref.HouseRef house -> house;
                default -> throw new IllegalStateException(head + " is not a person or house in " + p.lead.subject());
            };
        }

        @Override
        public Tri fact(SkaldIr.FactRow fact) {
            List<String> words = fact.words();
            // `same.land a b`: yes when both are cast and lie in one land; no when either is not cast or they lie apart.
            if (words.size() == 3 && words.get(0).equals("same.land") && fact.cmp().isEmpty()) {
                Optional<Ref> a = roles.getOrDefault(words.get(1), Optional.empty());
                Optional<Ref> b = roles.getOrDefault(words.get(2), Optional.empty());
                return Tri.of(a.isPresent() && b.isPresent() && p.at(a.get()).equals(p.at(b.get())));
            }
            return Tri.DUNNO;
        }

        @Override
        public boolean names(String role) {
            return roles.containsKey(role);
        }

        @Override
        public String who(String role) {
            return roles.get(role).map(Ref::toString).orElse(null);
        }

        @Override
        public Optional<String> tenor() {
            return Optional.of(p.tenor.name().toLowerCase(Locale.ROOT));
        }
    }

    private static String arg(List<String> args, int i) {
        return i < args.size() ? args.get(i) : "";
    }

    private static Objective objective(SkaldIr.Step s, Binding b) {
        List<String> a = s.args();
        Verb verb = Verb.valueOf(arg(a, 0).toUpperCase(Locale.ROOT));
        Ref target = b.ref(arg(a, 1));
        Objective o = Objective.of(verb, target, b.p.at(target));
        if (a.size() == 3) return o.carrying(Carry.valueOf(a.get(2)));
        if (a.size() >= 4) return o.carrying(Carry.valueOf(a.get(2)), b.ref(a.get(3)));
        return o;
    }

    private static Deed deed(SkaldIr.Step s, Binding b) {
        List<String> a = s.args();
        Deed.Kind kind = Deed.Kind.valueOf(arg(a, 0));
        return a.size() >= 3 ? Deed.of(kind, b.ref(a.get(1)), b.ref(a.get(2))) : Deed.of(kind, b.ref(arg(a, 1)));
    }

    /** The reward a reward word makes; none when what it names cannot give it (coin from a role that is no town). */
    private static Optional<Reward> reward(SkaldIr.Step s, Binding b) {
        List<String> a = s.args();
        return switch (s.kind()) {
            case "gain" -> Optional.of(Reward.gain((Ref.HouseRef) b.ref(arg(a, 0))));
            case "loss" -> Optional.of(Reward.loss((Ref.HouseRef) b.ref(arg(a, 0))));
            case "title" -> Optional.of(Reward.title(Reward.Title.Rank.valueOf(arg(a, 0)), b.ref(arg(a, 1))));
            case "heirloom" -> Optional.of(new Reward.Heirloom((Ref.ArtifactRef) b.ref(arg(a, 0))));
            case "place" -> Optional.of(new Reward.Place((Ref.LandRef) b.ref(arg(a, 0))));
            case "coin" -> b.ref(arg(a, 0)) instanceof Ref.TownRef t ? Optional.of(new Reward.Coin(t)) : Optional.empty();
            default -> throw new IllegalArgumentException("no reward " + s.kind());
        };
    }

    /**
     * The questline a package's quest builds for a lead, in a shape and a tenor: what {@link Arcs#build} gives for
     * the archetype the package tells.
     *
     * @throws IllegalArgumentException when no quest of the package starts on the lead's hook
     */
    public static Questline build(SkaldIr.Package ir, Lead l, ArcShape shape, Tenor tenor, StoryWorld w,
                                  Director.Config cfg) {
        SkaldIr.Quest quest = questFor(ir, l)
                .orElseThrow(() -> new IllegalArgumentException(ir.name() + " has no quest on " + l.hook().kind()));
        Plot p = new Plot(l, tenor, w);
        Binding b = new Binding(p, quest);
        Optional<SkaldIr.Quest> q = Optional.of(quest);
        for (int id : quest.beats()) {
            SkaldIr.BeatRow beat = ir.beats().get(id);
            List<Objective> into = switch (beat.name()) {
                case "setup" -> p.setup;
                case "complication" -> p.complication;
                default -> throw new IllegalArgumentException("an arc's beats are setup and complication, not "
                        + beat.name() + " (the reversal is its shape's)");
            };
            for (int sid : beat.steps()) {
                SkaldIr.Step s = ir.steps().get(sid);
                if (s.kind().equals("goal") && SkaldRun.answer(ir, s.when(), q, b) == Tri.YES) into.add(objective(s, b));
            }
        }
        for (SkaldIr.EndingRow road : SkaldRun.openRoads(ir, quest, b)) {
            List<Objective> objectives = new ArrayList<>();
            List<Deed> deeds = new ArrayList<>();
            List<Reward> rewards = new ArrayList<>();
            for (int sid : road.steps()) {
                SkaldIr.Step s = ir.steps().get(sid);
                if (SkaldRun.answer(ir, s.when(), q, b) != Tri.YES) continue;
                switch (s.kind()) {
                    case "goal" -> objectives.add(objective(s, b));
                    case "deed" -> deeds.add(deed(s, b));
                    case "cue" -> {
                        // Cues are the telling; the play side says them (#1660).
                    }
                    default -> reward(s, b).ifPresent(rewards::add);
                }
            }
            p.end(road.name(), objectives, deeds, rewards);
        }
        return Arcs.finish(p, shape, cfg);
    }
}
