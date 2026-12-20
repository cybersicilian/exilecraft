package com.cybersicilian.exile.rules.ai;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Provider-neutral submission of independent first drafts, keyed by request hash. */
@FunctionalInterface
public interface BatchWriter {
    record Request(String id, Sheet sheet, String brief) {}

    /** Missing or empty results mean that the corresponding template should stand. */
    CompletableFuture<Map<String, Optional<Piece>>> write(List<Request> requests);
}
