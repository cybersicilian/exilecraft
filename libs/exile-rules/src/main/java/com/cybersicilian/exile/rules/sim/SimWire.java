package com.cybersicilian.exile.rules.sim;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Reducer calls and reads of one database, as one identity. Blocking, so never called on a game thread. */
public interface SimWire extends AutoCloseable {
    /**
     * A call's answer: empty when the reducer ran, else why it refused. {@code missing}: the database has no such
     * reducer (HTTP 404), as an older module lacks one added since.
     */
    record Answer(String refusal, boolean missing) {
        static final Answer DONE = new Answer("");

        public Answer(String refusal) {
            this(refusal, false);
        }

        public boolean done() {
            return refusal.isEmpty();
        }
    }

    /** @throws IOException when the outcome is unknown: the call may or may not have run */
    Answer call(String reducer, List<Object> args) throws IOException;

    /** A view's rows, by column. */
    List<Map<String, Object>> rows(String view) throws IOException;

    /** The token that stands for this identity. A secret: it is saved, never logged. */
    String token();

    @Override
    default void close() {
    }
}
