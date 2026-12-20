package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.ai.Scribe;
import com.cybersicilian.exile.rules.ai.Sheet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The pack's writer, behind {@code ExileServices.ai()} (docs/exile-ai.md § Phases 2, #1656): a text for a fact sheet
 * and a brief, checked against the sheet, kept in the world save and never asked for twice. Off is a mode: with no
 * key, no budget or no network the template comes back, and callers never need to ask which it was.
 */
public interface AiService {
    /** The text for this sheet and brief; {@code template} stands when nothing better passes the check. */
    CompletableFuture<Scribe.Written> write(Sheet sheet, String brief, String template);

    /** Non-urgent first drafts. A host without batch support keeps templates without making live calls. */
    default List<CompletableFuture<Scribe.Written>> writeLater(List<Scribe.Request> requests) {
        return requests.stream().map(r -> CompletableFuture.completedFuture(
                new Scribe.Written(r.template(), Scribe.Source.TEMPLATE_OFF, List.of()))).toList();
    }

    /** True when a live writer is installed (it may still be out of budget). */
    boolean on();

    /** Writer calls spent this UTC day; -1 when off. */
    int usedToday();

    /** Writer calls spent in this world; -1 when off. */
    int usedInWorld();

    /** No writer: every text is its template. */
    AiService NONE = new AiService() {
        @Override public CompletableFuture<Scribe.Written> write(Sheet sheet, String brief, String template) {
            return CompletableFuture.completedFuture(new Scribe.Written(template, Scribe.Source.TEMPLATE_OFF, List.of()));
        }

        @Override public boolean on() { return false; }

        @Override public int usedToday() { return -1; }

        @Override public int usedInWorld() { return -1; }
    };
}
