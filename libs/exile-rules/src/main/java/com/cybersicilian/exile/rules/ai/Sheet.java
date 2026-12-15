package com.cybersicilian.exile.rules.ai;

import java.util.List;
import java.util.Optional;

/**
 * A fact sheet: everything the writer may say (docs/exile-ai.md § The three faculties, #1656). The cast and the sites
 * come as names the ledger already gave them (rule 3: the writer gets names, it never makes them), the events as
 * facts with ids and their dates in the Reckoning of the Fall, with the teller and their voice. A piece meant for one
 * player also carries that character's dialogue tags. Plain data, so a request hashes the same every time.
 *
 * @param kind   what is asked for, e.g. "questline", "figure", "site"
 * @param names  every name the text may use (people, houses, places, heirlooms)
 * @param facts  the events and standing facts, each with an id a claim can cite
 * @param teller who tells it, by a name in {@code names}, or empty for the plain chronicle
 * @param voice  the teller's voice, a closed label the director picked
 * @param tags   one player's dialogue tags, empty for a piece everyone reads
 */
public record Sheet(String kind, List<String> names, List<Fact> facts, Optional<String> teller, String voice,
                    List<String> tags) {
    public Sheet {
        names = List.copyOf(names);
        facts = List.copyOf(facts);
        tags = List.copyOf(tags);
    }

    /**
     * One thing the ledger holds.
     *
     * @param id   what a claim cites, e.g. "event:412"
     * @param text the fact in plain words, names and numbers included
     * @param date its date as the calendar tells it, or empty for a standing fact
     */
    public record Fact(String id, String text, String date) {
    }

    public Optional<Fact> fact(String id) {
        return facts.stream().filter(f -> f.id().equals(id)).findFirst();
    }
}
