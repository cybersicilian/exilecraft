package com.cybersicilian.exile.rules.ai;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The provider-neutral writer (docs/exile-ai.md § Phases 2, #1656). Exile Core holds the live one (Claude, behind
 * {@code ExileServices.ai()}); rules and tests see only this. Asynchronous and off the main thread. Empty means "use
 * the template": no key, no network, a timeout or an answer that would not parse (rule 4: off is a mode).
 */
public interface Writer {
    /**
     * @param sheet the facts the text may use
     * @param brief what to write, in the director's words (length, form, the template it replaces)
     * @param notes what was wrong with the last try, empty on the first; a rewrite is asked once
     */
    CompletableFuture<Optional<Piece>> write(Sheet sheet, String brief, String notes);

    /** No writer: always empty. */
    Writer NONE = (sheet, brief, notes) -> CompletableFuture.completedFuture(Optional.empty());
}
