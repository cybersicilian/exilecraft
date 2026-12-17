package com.cybersicilian.exile_legends.tale;

import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_legends.folk.Memory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What someone in a {@link Tale} would ask of a player, and what it does to the tale when they get it: a peace gift to
 * settle a hot feud, drink for a wake so a death is forgiven, stuff to practise on so a vow is kept. Goods are the
 * economy's own. Pure; {@link TaleErrands} is the world side.
 */
public final class TaleAsks {
    /** A peace gift and a wake, in units. */
    static final int GIFT_UNITS = 3, WAKE_UNITS = 4;
    /** What a wake is held with, and the gift from someone whose own work is no gift. */
    static final String DRINK = "drink";
    /** Days an apprentice works through what they were brought before they ask again. */
    static final int PRACTICE_DAYS = 4;
    static final int PRACTICE_MOST = 16;

    private TaleAsks() {}

    /** Who asks, for which good, and how many units of it. */
    public record Want(UUID asker, String good, int units) {}

    /** What the tale has someone asking for on {@code day}, if anything. Cheap: read for every mark over a head. */
    public static Optional<Want> want(Tale t, Settlement town, Map<String, Profession> jobs, long day) {
        if (!t.open()) return Optional.empty();
        return switch (t.kind) {
            case FEUD -> t.agreed == null || t.gift.isEmpty() ? Optional.empty()
                    : Optional.of(new Want(t.other(t.agreed), t.gift, GIFT_UNITS));
            case DEBT -> Optional.empty();   // coin, paid in talk
            case BLAME -> Optional.of(new Want(t.a, DRINK, WAKE_UNITS));
            case VOW -> t.helped >= 0 && day - t.helped < PRACTICE_DAYS ? Optional.empty()
                    : town.person(t.a).flatMap(p -> practice(p, jobs));
        };
    }

    /** What an apprentice practises on: what their trade works most of, more as they get better; tools for work of the land. */
    private static Optional<Want> practice(Townsperson p, Map<String, Profession> jobs) {
        Profession job = p.profession == null ? null : jobs.get(p.profession);
        if (job == null) return Optional.empty();
        Optional<Map.Entry<String, Double>> most = job.inputs().entrySet().stream().filter(e -> e.getValue() >= 0.1)
                .max(Comparator.comparingDouble((Map.Entry<String, Double> e) -> e.getValue()).thenComparing(Map.Entry::getKey));
        return Optional.of(most.map(e -> new Want(p.id, e.getKey(), Math.min(PRACTICE_MOST, 4 + p.level(job.skill()) / 5)))
                .orElseGet(() -> new Want(p.id, "tools", 1)));
    }

    /**
     * What the other side of a hot feud must be brought once {@code from} has agreed: something {@code from} makes when
     * it is {@code fit} to give, else drink. "" for a feud that words will settle.
     */
    static String peaceGift(Tale t, TaleRules.View v, UUID from, Predicate<String> fit) {
        if (t.heat < TaleRules.SIDES_AT) return "";
        Profession job = v.town().person(from).map(p -> p.profession).map(v.jobs()::get).orElse(null);
        if (job != null && job.product() != null && fit.test(job.product())) return job.product();
        return fit.test(DRINK) ? DRINK : "";
    }

    /** They have what they asked for: the tale moves. {@code by} is the character who brought it. */
    static List<TaleRules.Turn> given(Tale t, TaleRules.View v, UUID by, String byName) {
        List<TaleRules.Turn> out = new ArrayList<>();
        switch (t.kind) {
            case FEUD -> {
                TaleRules.mend(t, v, "brokered");
                out.add(new TaleRules.Turn(t, "brokered"));
            }
            case DEBT -> { }
            case BLAME -> {
                t.end("wake", v.day());
                v.folk().get(t.a).remember(new Memory("wake", 8, v.day(), 20, by, byName), v.day());
                out.add(new TaleRules.Turn(t, "wake"));
            }
            case VOW -> {
                Townsperson p = v.town().person(t.a).orElseThrow();
                Profession job = v.jobs().get(p.profession);
                long has = p.skillXp.getOrDefault(job.skill(), 0L);
                p.addXp(job.skill(), Math.max(0, Profession.xpForLevel(p.level(job.skill()) + 1) - has));
                t.helped = v.day();
                t.beat("helped", v.day());
                v.folk().get(t.a).remember(new Memory("vow_helped", 6, v.day(), 12, by, byName), v.day());
                out.add(new TaleRules.Turn(t, "helped"));
                TaleRules.vow(t, v, out);
            }
        }
        return out;
    }
}
