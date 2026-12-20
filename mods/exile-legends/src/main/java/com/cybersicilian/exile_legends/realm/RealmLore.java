package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.People;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.FactText;
import com.cybersicilian.exile.rules.story.facts.Fleshing;
import com.cybersicilian.exile.rules.story.facts.Fleshing.Fleshed;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile.rules.story.facts.Picks;
import com.cybersicilian.exile.rules.story.facts.StoryFact;
import com.cybersicilian.exile.rules.story.facts.StoryFact.InnerLife;
import com.cybersicilian.exile.rules.story.facts.StoryFact.SiteStory;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Fleshing out the world in play (docs/exile-ai.md § Fleshing out the world, #1658): once the history is made, the
 * director's story facts are made off the server thread (Jev picks the closed fields where it is set up, within
 * {@link #JEV_CALLS}; else the seeded picks), written into the Chronicle, which the Archive (#1428) and rumours read, and
 * kept with the world, where talk reads what townsfolk say of the figure who rules their land.
 */
public final class RealmLore {
    /** Jev's questions per world: one per figure, the first figures in id order (the oldest houses' heads). */
    private static final int JEV_CALLS = 48;
    private static final Duration WAIT = Duration.ofSeconds(8);
    private RealmLore() {}

    /** A Chronicle entry made of a story fact: its kind, when, where, and its words. */
    public record Line(String kind, long dated, int x, int z, String line, String rumour, String place, String about) {
    }

    public record Told(Fleshed facts, List<Line> lines, Map<Integer, String> talk) {
    }

    /** The ledger as the director reads it: the records at the history's end, its lands and the events it told. */
    static StoryWorld world(SimService.Spec spec, RealmState records, List<RealmEvent> events) {
        return new StoryWorld(records, new WorldView(spec.lands(), List.of(), List.of(), List.of(), List.of(), List.of()),
                spec.config(), events);
    }

    /** The ledger's names as the Chronicle gives them, its seasons in the Reckoning of the Fall. */
    static LedgerNames names(StoryWorld w, long seed, Prehistory.Ages ages) {
        return new LedgerNames(w, PeopleNames.peoples(), seed, (int) ages.year(0),
                t -> ChronicleText.seasonOf(ages.day(Reckonings.FALL, t)));
    }

    /** Starts the fleshing of a world whose history was just made; what it makes lands on the server thread. */
    static void flesh(MinecraftServer server, SimService.Spec spec, StoryWorld w, LedgerNames n, Prehistory.Ages ages,
                      LandSurvey survey) {
        LoreData lore = LoreData.get(server);
        if (!lore.told() && lore.pending == null) lore.onStart = () -> begin(server, spec, w, n, ages, survey);
    }

    static void started(MinecraftServer server) {
        LoreData lore = LoreData.get(server);
        Runnable start = lore.onStart;
        lore.onStart = null;
        if (lore.pending != null) keep(server, lore.pending);
        else if (start != null) start.run();
    }

    private static void begin(MinecraftServer server, SimService.Spec spec, StoryWorld w, LedgerNames n,
                              Prehistory.Ages ages, LandSurvey survey) {
        var ai = ExileServices.ai();
        long seed = spec.config().seed();
        Map<String, String> naming = RealmPeoples.INSTANCE.peoples().stream()
                .collect(Collectors.toMap(p -> p.culture().id().v(), People::naming, (a, b) -> a));
        Peoples names = PeopleNames.peoples();
        Fleshing.Namer namer = (people, sex, s) -> names.person(naming.getOrDefault(people.v(), people.v()), sex, new SplittableRandom(s));
        Picks picks = Picks.judged(ExileServices.judge(), Picks.seeded(seed), JEV_CALLS, WAIT);
        Optional<java.util.function.Consumer<String>> bible = com.cybersicilian.exile_core.ai.AiSetup.bibleKeeper(server);
        CompletableFuture.supplyAsync(() -> {
            com.cybersicilian.exile_legends.delve.DelvePlans.keep(server, w, n, survey, spec, ages);   // every delve, kept with the world (#2344)
            bible.ifPresent(k -> RealmBible.keep(k, w, n, spec, ages));   // the writer's cached prefix, before it writes (#3464)
            return told(Fleshing.plan(w, seed, picks, namer), w, n, ages, survey);
        }).whenComplete((base, ex) -> {
            if (ex != null) {
                ExileLegends.LOG.error("The world's story facts could not be made", ex);
                return;
            }
            server.execute(() -> {
                if (!server.isRunning() || LoreData.get(server).told()) return;
                if (!ai.on()) {
                    keep(server, base);
                    return;
                }
                LoreData lore = LoreData.get(server);
                lore.pending = base;
                lore.setDirty();
                BlockPos home = server.overworld().getSharedSpawnPos().immutable();
                CompletableFuture.supplyAsync(() -> com.cybersicilian.exile.rules.ai.WrittenFacts.writeLater(
                                base.facts(), slot -> FactText.name(slot, n), ai::writeLater,
                                fact -> spot(fact.subject(), w, survey).map(at -> {
                                    double dx = (double) at.x() - home.getX(), dz = (double) at.z() - home.getZ();
                                    return dx * dx + dz * dz;
                                }).orElse(Double.POSITIVE_INFINITY)))
                        .thenCompose(f -> f)
                        .thenApplyAsync(f -> told(f, w, n, ages, survey))
                        .exceptionally(error -> base)
                        .thenAccept(done -> server.execute(() -> {
                            if (lore.pending == base) keep(server, done);
                        }));
            });
        });
    }

    private static Told told(Fleshed f, StoryWorld w, LedgerNames n, Prehistory.Ages ages, LandSurvey survey) {
        List<Line> lines = new ArrayList<>();
        Map<Integer, String> talk = new HashMap<>();
        for (StoryFact x : f.all()) {
            int turn = x.cites().stream().map(w::event).flatMap(Optional::stream).mapToInt(RealmEvent::turn).max().orElse(w.turn());
            Optional<LandSurvey.Spot> at = spot(x.subject(), w, survey);
            if (at.isEmpty()) continue;
            String place = w.landOf(x.subject()).flatMap(w::land).map(Land::name).orElse("");
            long dated = ages.day(Reckonings.FALL, turn);
            lines.add(new Line(kind(x), dated, at.get().x(), at.get().z(), FactText.fill(FactText.archive(x), n),
                    FactText.fill(FactText.rumour(x), n), place, about(x.subject())));
            if (x instanceof SiteStory s) FactText.page(s).ifPresent(p -> lines.add(new Line("story.page",
                    ages.day(Reckonings.FALL, w.event(s.page().get().event()).map(RealmEvent::turn).orElse(turn)),
                    at.get().x(), at.get().z(), FactText.fill(p, n), "", place, about(s.subject()))));
            if (x instanceof InnerLife l) talk.put(l.subject().id().v(), FactText.fill(FactText.talk(l), n));
        }
        return new Told(f, lines, talk);
    }

    private static String kind(StoryFact x) {
        return switch (x) {
            case InnerLife l -> "story.figure";
            case SiteStory s -> "story.site";
            case StoryFact.MinorFigure m -> m.kind() == StoryFact.MinorFigure.Kind.SURVIVOR ? "story.survivor" : "story.witness";
            case StoryFact.ArtifactEpithet a -> "story.heirloom";
        };
    }

    /** Whom a story line is about, as the Archive's volumes look it up (#1428); empty for a subject it has no volume of. */
    private static String about(Ref r) {
        return switch (r) {
            case Ref.PersonRef p -> "person:" + p.id().v();
            case Ref.SiteRef s -> "site:" + s.id().v();
            case Ref.ArtifactRef a -> "artifact:" + a.id().v();
            default -> "";
        };
    }

    private static Optional<LandSurvey.Spot> spot(Ref r, StoryWorld w, LandSurvey survey) {
        if (r instanceof Ref.SiteRef s) return w.site(s.id()).map(survey::at);
        return w.landOf(r).filter(l -> l.v() >= 0 && l.v() < survey.lands().size()).map(survey::middle);
    }

    private static void keep(MinecraftServer server, Told told) {
        if (!server.isRunning() || LoreData.get(server).told()) return;
        String overworld = Level.OVERWORLD.location().toString();
        int sea = server.overworld().getSeaLevel();
        for (Line l : told.lines()) {
            ChronicleData.recordOn(server, l.dated(), l.kind(), overworld, new BlockPos(l.x(), sea, l.z()),
                    Map.of("line", l.line(), "rumour", l.rumour(), "place", l.place(), "about", l.about()), List.of(), false);
        }
        LoreData.get(server).keep(told.facts(), told.talk());
        Fleshed f = told.facts();
        ExileLegends.LOG.info("The world fleshed out: {} figures, {} site stories, {} minor figures, {} heirloom epithets",
                f.figures().size(), f.sites().size(), f.minor().size(), f.artifacts().size());
    }

    /**
     * What a townsperson says of the figure who rules their land, nearest title first; empty when the land is ruled by
     * no one the world was fleshed out with (an heir since, or no history).
     */
    public static Optional<Component> talk(ServerPlayer player, BlockPos town) {
        MinecraftServer server = player.getServer();
        if (server == null) return Optional.empty();
        LoreData lore = LoreData.get(server);
        Optional<Index> ix = RealmTrade.index(server);
        Optional<Land> land = RealmTrade.landAt(server, player.serverLevel(), town);
        if (ix.isEmpty() || land.isEmpty()) return Optional.empty();
        Optional<Holding> h = ix.get().barony(land.get().id());
        for (int depth = 0; h.isPresent() && depth < 4; depth++) {
            Optional<String> said = h.get().holder().flatMap(p -> lore.talk(p.v()));
            if (said.isPresent()) return said.map(Component::literal);
            h = h.get().liege().map(ix.get()::holding);
        }
        return Optional.empty();
    }
}
