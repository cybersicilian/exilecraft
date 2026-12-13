package com.cybersicilian.exile.rules.ai;

import java.util.List;

/**
 * What a writer hands back: the text, and every claim the text makes with the id of the fact it rests on
 * (docs/exile-ai.md rule 2). Nothing in it is true because it was written; {@link FactCheck} decides.
 */
public record Piece(String text, List<Claim> claims) {
    public Piece {
        claims = List.copyOf(claims);
    }

    /** One claim of the text, in the writer's words, and the fact it cites. */
    public record Claim(String text, String fact) {
    }
}
