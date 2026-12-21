package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.ai.Sheet;
import com.cybersicilian.exile.rules.ai.WrittenQuestlines;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Role;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile_core.api.AiService;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.realm.RealmStory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

/**
 * The writer ahead of the players (docs/exile-ai.md § At world creation, #3466): after the director plans, every open
 * questline whose hook has no text kept from its template as it is now goes to {@code ExileServices.ai()}, the home
 * region's first (by its patron's distance from the world's spawn) and then outward, one at a time. A text that passes
 * the check is kept in the story ledger and told in the template's place ({@link StoryText#hook}). The sheets are made
 * on the server thread, which knows the names; the service answers off it, and what comes back lands on it again.
 * With the writer off nothing is asked; a piece turned down is kept as its template in the answer store, so it is not
 * paid for twice.
 */
final class StoryWriting {
    /** The server a round of asking is running for; another server (a world opened anew) starts its own. */
    private static MinecraftServer asking;

    private StoryWriting() {}

    record Ask(Questline questline, Sheet sheet, String template, double far) {
    }

    /** Starts a round for the hooks still unwritten, unless one is running or the writer is off. Server thread. */
    static void ask(MinecraftServer server, StoryWorld w, StoryData data) {
        if (asking == server || !ExileServices.ai().on()) return;
        Optional<LedgerNames> names = RealmStory.names(server);
        if (names.isEmpty()) return;
        BlockPos home = server.overworld().getSharedSpawnPos();
        List<Ask> asks = new ArrayList<>();
        for (Questline q : data.open()) {
            if (StoryEvents.is(q)) continue;   // an event's road is its reader's own, told by the storyteller
            String template = StoryText.hookTemplate(server, w, q).getString();
            if (template.isBlank() || !WrittenQuestlines.wanted(data.written(q.id()), template)) continue;
            Ask pending = data.pendingHooks.get(q.id());
            if (pending != null && pending.questline().equals(q) && pending.template().equals(template)) continue;
            double far = q.role(Role.PATRON).flatMap(r -> StoryPlaces.of(server, w, r))
                    .map(p -> p.distance(home.getX(), home.getZ())).orElse(Double.MAX_VALUE);
            Sheet sheet = WrittenQuestlines.sheet(q, template, names.get()::name,
                    List.of(StoryText.hookPlace(server, w, q)), names.get()::when);
            asks.add(new Ask(q, sheet, template, far));
        }
        if (asks.isEmpty()) return;
        asks.sort(Comparator.comparingDouble(Ask::far));
        List<Ask> backlog = asks.stream().filter(a -> data.catchUp(a.questline())).toList();
        if (!backlog.isEmpty()) asks.removeIf(a -> data.catchUp(a.questline()));
        if (!asks.isEmpty()) {
            // Start the nearest active request before offering the remaining capacity to the backlog.
            asking = server;
            next(server, ExileServices.ai(), data, asks, 0, 0);
        }
        if (!backlog.isEmpty()) catchUp(server, data, backlog);
    }

    private static void catchUp(MinecraftServer server, StoryData data, List<Ask> backlog) {
        var service = ExileServices.ai();
        var results = service.writeLater(backlog.stream()
                .map(a -> WrittenQuestlines.request(a.questline(), a.sheet(), a.template())).toList());
        for (int i = 0; i < backlog.size(); i++) {
            Ask a = backlog.get(i);
            Questline q = a.questline();
            data.pendingHooks.put(q.id(), a);
            results.get(i).whenComplete((answer, error) -> server.execute(() -> {
                if (data.pendingHooks.get(q.id()) != a) return;
                data.pendingHooks.remove(q.id());
                if (error == null && answer != null && current(server, service, data, a)) {
                    WrittenQuestlines.answer(q, a.template(), answer).ifPresent(data::written);
                }
            }));
        }
    }

    private static boolean current(MinecraftServer server, AiService service, StoryData data, Ask ask) {
        var quest = ask.questline();
        return server.isRunning() && service == ExileServices.ai()
                && data.questline(quest.id()).filter(quest::equals).isPresent()
                && RealmStory.world(server).filter(world ->
                        ask.template().equals(StoryText.hookTemplate(server, world, quest).getString())).isPresent();
    }

    private static void next(MinecraftServer server, AiService service, StoryData data, List<Ask> asks, int at, int kept) {
        while (at < asks.size() && server.isRunning() && service == ExileServices.ai() && service.on()) {
            Ask a = asks.get(at++);
            if (!current(server, service, data, a)) continue;
            int nextIndex = at;
            WrittenQuestlines.write(service::write, a.questline(), a.sheet(), a.template())
                    .whenComplete((text, ex) -> server.execute(() -> {
                        boolean keep = ex == null && text.isPresent() && current(server, service, data, a);
                        if (keep) data.written(text.get());
                        next(server, service, data, asks, nextIndex, kept + (keep ? 1 : 0));
                    }));
            return;
        }
        if (asking == server) asking = null;
        if (kept > 0) ExileLegends.LOG.info("The writer wrote {} of {} questline hooks", kept, at);
    }
}
