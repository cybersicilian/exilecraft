package com.cybersicilian.exile.rules.story;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * An event as a page the player reads (docs/exile-ai.md § Events, Ian's card: letters they answer): keys for its title
 * and body, who writes, and a line per reply with its price beside it. Exile Core's {@code Words.letter} lays it out;
 * a talk option or a visitor says the same lines.
 */
public record Letter(String title, String body, Optional<Ref> from, List<Line> lines) {
    /** One reply at the foot of the page. */
    public record Line(String key, List<Reply.Price> prices) {
    }

    public static Letter of(Happening h) {
        String base = "story.event." + h.kind().name().toLowerCase(Locale.ROOT);
        Optional<Ref> from = h.scheme().isPresent() ? h.role(Role.WITNESS) : h.role(Role.PATRON);
        return new Letter(base + ".title", base + ".body", from,
                h.replies().stream().map(r -> new Line(r.key(), r.prices())).toList());
    }
}
