package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.realm.model.Site;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a book, a stone or a lectern at a site may say of it (docs/lore-generation.md rule 4, #1634): every string here is
 * the ledger's own, named as the Chronicle names it, so a template that only arranges these says only what happened.
 * Plain strings, so it travels to worldgen and is saved with the world as it was told.
 *
 * @param site   the site's id in the ledger
 * @param kind   what the site is
 * @param people the id of the people who built it
 * @param name   the site's name now (its own, or the place it lies at: "the crypt of House Vell")
 * @param house  the house that built it, when one did
 * @param elder  the eldest of that house alive when it was built: "raised in the days of" them
 * @param keeper the last to die there, else the last born there: who wrote its last page
 * @param dead   up to {@link SiteStories#DEAD} who died there, the latest first
 * @param built  the season it was built in, when an event of the history built it (not genesis)
 * @param fell   the season it fell in, and how
 * @param lines  the Chronicle's lines at it, dated as the Chronicle dates them, oldest first
 */
public record SiteAccount(int site, Site.Kind kind, String people, String name, Optional<String> house,
                          Optional<String> elder, Optional<String> keeper, List<String> dead, Optional<String> built,
                          Optional<Fall> fell, List<String> lines) {
    public SiteAccount {
        dead = List.copyOf(dead);
        lines = List.copyOf(lines);
    }

    /** When and how a site fell. */
    public record Fall(String when, Site.How how) {
    }

    /** Every string the account holds: the facts a text written from it may name ({@link Wording#unbacked}). */
    public List<String> facts() {
        List<String> out = new ArrayList<>(List.of(name));
        house.ifPresent(out::add);
        elder.ifPresent(out::add);
        keeper.ifPresent(out::add);
        out.addAll(dead);
        built.ifPresent(out::add);
        fell.ifPresent(f -> out.add(f.when()));
        out.addAll(lines);
        return out;
    }
}
