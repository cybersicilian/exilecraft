package com.cybersicilian.exile.rules.ai;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The fact check's second pass (docs/exile-ai.md § The three faculties): one question per claim, all of a piece's
 * claims in one request, each judged against the fact it cites. Exile Core's is Jev. A judge that can't answer returns
 * an empty list, which keeps nothing.
 */
public interface ClaimJudge {
    /** One verdict per claim of the piece, in the claims' order. */
    CompletableFuture<List<Verdict>> judge(Sheet sheet, Piece piece);

    /** What the judge says of a claim and its fact. */
    enum Stance { SUPPORTS, CONTRADICTS, SAYS_NOTHING }

    /** @param confidence 0 to 1 */
    record Verdict(Stance stance, double confidence) {
    }

    /** No judge: no verdicts, so no piece is kept. */
    ClaimJudge NONE = (sheet, piece) -> CompletableFuture.completedFuture(List.of());
    /** Upper bound for new checks right now. Other callers may use slots before replies arrive. */
    default int checksRemaining() { return this == NONE ? 0 : Integer.MAX_VALUE; }
}
