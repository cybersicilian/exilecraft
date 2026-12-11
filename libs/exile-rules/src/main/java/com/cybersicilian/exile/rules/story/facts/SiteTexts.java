package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.realm.model.Site;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Ledger-backed inscriptions and site-account pages (#3278, docs/lore-generation.md rule 4): every name, place and
 * date comes straight from {@link SiteAccount}, so every line rendered passes {@link Wording#unbacked} with no extra
 * lexicon.
 */
public final class SiteTexts {
    /** Latest Chronicle lines shown on a placed book's account pages (matches {@code LandmarkPages.TOLD}). */
    public static final int BOOK_LINES = 3;

    private SiteTexts() {
    }

    /**
     * Memorial stone inscription for a battlefield or tomb ({@link Site.Kind#BATTLEFIELD}, {@link Site.Kind#TOMB}),
     * rendered from its {@link SiteAccount} ({@code dead}, {@code lines}, {@code fell}, {@code house}, {@code built}).
     * Empty for other site kinds, or when the account holds nothing beyond a bare name.
     */
    public static Optional<String> memorialStone(SiteAccount account) {
        if (account.kind() != Site.Kind.BATTLEFIELD && account.kind() != Site.Kind.TOMB) {
            return Optional.empty();
        }
        List<String> parts = new ArrayList<>();
        if (account.kind() == Site.Kind.BATTLEFIELD) {
            if (!account.lines().isEmpty()) {
                parts.add(stop(account.lines().get(account.lines().size() - 1)));
            } else if (account.built().isPresent()) {
                parts.add("Fought in " + account.built().get() + ".");
            }
            account.fell().ifPresent(f -> parts.add(fallLine(f)));
            if (!account.dead().isEmpty()) {
                parts.add("Here fell " + joinList(account.dead()) + ".");
            }
        } else {
            if (account.house().isPresent()) {
                String built = account.built().map(b -> ", laid in " + b).orElse("");
                parts.add("Tomb of " + account.house().get() + built + ".");
            } else if (account.built().isPresent()) {
                parts.add("Laid in " + account.built().get() + ".");
            }
            if (!account.dead().isEmpty()) {
                parts.add("Here lie " + joinList(account.dead()) + ".");
            }
            account.fell().ifPresent(f -> parts.add(fallLine(f)));
            if (!account.lines().isEmpty()) {
                parts.add(stop(account.lines().get(account.lines().size() - 1)));
            }
        }
        if (parts.isEmpty()) return Optional.empty();
        if (!account.name().isBlank()) parts.add(0, stop(account.name()));
        return Optional.of(String.join("\n", parts));
    }

    /**
     * Account pages for any placed lore book standing at a ledger site (#3278, #45): one summary page of who raised it,
     * when, how it fell and who died there, followed by up to {@link #BOOK_LINES} latest Chronicle lines at the site.
     */
    public static List<String> bookAccountPages(SiteAccount account) {
        List<String> summary = new ArrayList<>();
        if (!account.name().isBlank()) summary.add(stop(account.name()));
        if (account.house().isPresent()) {
            String days = account.elder().map(e -> " in the days of " + e).orElse("");
            String when = account.built().map(b -> ", in " + b).orElse("");
            summary.add("Raised by " + account.house().get() + days + when + ".");
        } else if (account.built().isPresent()) {
            summary.add("Raised in " + account.built().get() + ".");
        }
        account.fell().ifPresent(f -> summary.add(fallLine(f)));
        if (!account.dead().isEmpty()) {
            String verb = account.kind() == Site.Kind.BATTLEFIELD ? "Here fell " : "Here lie ";
            summary.add(verb + joinList(account.dead()) + ".");
        }
        List<String> pages = new ArrayList<>();
        if (!summary.isEmpty()) pages.add(String.join("\n\n", summary));
        List<String> lines = account.lines();
        for (int i = Math.max(0, lines.size() - BOOK_LINES); i < lines.size(); i++) {
            pages.add(stop(lines.get(i)));
        }
        return List.copyOf(pages);
    }

    private static String fallLine(SiteAccount.Fall f) {
        return switch (f.how()) {
            case RAZED -> "Razed";
            case ABANDONED -> "Abandoned";
            case RAVAGED -> "Ravaged by a beast";
            case CLEARED -> "Cleared of its beast";
        } + " in " + f.when() + ".";
    }

    private static String joinList(List<String> items) {
        if (items.size() == 1) return items.get(0);
        return String.join(", ", items.subList(0, items.size() - 1)) + " and " + items.get(items.size() - 1);
    }

    private static String stop(String s) {
        String trimmed = s.strip();
        if (trimmed.isEmpty()) return trimmed;
        char last = trimmed.charAt(trimmed.length() - 1);
        return ".!?".indexOf(last) >= 0 ? trimmed : trimmed + ".";
    }
}
