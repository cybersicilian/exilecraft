package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.ai.WorldBible;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.Director;
import com.cybersicilian.exile.rules.story.Saga;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile_core.ai.AiSetup;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.delve.DelvePlans;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.server.MinecraftServer;

/**
 * The world's bible for the writer (docs/exile-ai.md § Cost and budgets, #3464): {@link WorldBible} over this world's
 * ledger, its saga's beats in the Chronicle's words, kept once in Exile Core's AI save ({@link AiSetup#bibleKeeper}).
 * A new world keeps it when its history is made, before the first written sentence ({@link RealmLore}); a world made
 * before the bible keeps it at the first season its ledger is whole. Built off the server thread: the saga and the
 * Chronicle's words read the whole history.
 */
final class RealmBible {
    /** A season's build under way, so seasons that turn meanwhile start no second one. */
    private static final AtomicBoolean BUSY = new AtomicBoolean();

    private RealmBible() {}

    static void init() {
        RealmStory.register(RealmBible::season);
    }

    /**
     * Builds the bible of this ledger and keeps it; off the server thread, as it is slow. A bible that cannot be made
     * is logged and left for the next season to try: the writer works without one, uncached.
     */
    static void keep(Consumer<String> keeper, StoryWorld w, LedgerNames n, SimService.Spec spec, Prehistory.Ages ages) {
        try {
            keeper.accept(text(w, n, spec, ages));
        } catch (RuntimeException ex) {
            ExileLegends.LOG.warn("The writer's world bible could not be made", ex);
        }
    }

    /** The bible of this ledger: pure and slow. */
    static String text(StoryWorld w, LedgerNames n, SimService.Spec spec, Prehistory.Ages ages) {
        Optional<Saga> saga = Saga.of(w, Director.Config.inPlay());
        Set<Long> beats = saga.map(s -> s.beats().stream().map(b -> b.fact().event()).collect(Collectors.toSet()))
                .orElse(Set.of());
        return WorldBible.of(w, n, saga, DelvePlans.lines(w.history(), spec, ages, beats));
    }

    /** A world without its bible yet (made before #3464): built once its ledger is whole, and kept. */
    private static void season(MinecraftServer server, SimService.Season s, StoryWorld now) {
        Optional<Consumer<String>> keeper = AiSetup.bibleKeeper(server);
        if (keeper.isEmpty()) return;
        Optional<SimService.Spec> spec = RealmStory.spec(server);
        Optional<Prehistory.Ages> ages = RealmStory.ages();
        if (spec.isEmpty() || ages.isEmpty() || !BUSY.compareAndSet(false, true)) return;
        LedgerNames names = RealmLore.names(now, spec.get().config().seed(), ages.get());
        CompletableFuture.runAsync(() -> keep(keeper.get(), now, names, spec.get(), ages.get()))
                .whenComplete((v, ex) -> BUSY.set(false));
    }
}
