package com.cybersicilian.exile_legends.tale;

import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Tie;
import com.cybersicilian.exile_legends.folk.TraitBook;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * How {@link Tale}s open, move and end: one pass a town a day over its open tales and its people's ties, so fifty
 * people cost no more than a glance each. Everything here starts from something that happened: a quarrel, a fight, a day
 * at the market without coin, a couple taking up together, a raid, a death. Pure; {@link TaleHooks} is the world side.
 */
public final class TaleRules {
    /** Tales going on in one town at once, so each can be followed. */
    public static final int OPEN_CAP = 6;
    /** Days a tale that has ended is still talked of. */
    public static final int TOLD_DAYS = 8;
    /** From this heat each side's friends and kin are drawn in; from the next the two have it out in the open. */
    public static final int SIDES_AT = 7, BOIL_AT = 10;
    /** What is left of a feud's heat once they have had it out. */
    static final int AFTER_BOIL = 6;
    /** What coming through a raid together takes off a feud. */
    static final int RAID_COOLS = 3;
    /** Days before a feud that never came to anything goes cold (they still don't care for each other). */
    static final int FEUD_DAYS = 48;
    /** A loan: an eighth of what the lender has, in copper between these; and the days before it goes sour. */
    static final long LEND_LEAST = 10, LEND_MOST = 300;
    static final int LEND_SHARE = 8, DEBT_DAYS = 12;
    /** Days a death is held against the watch before it hardens, unless the dead are laid to rest first. */
    static final int BLAME_DAYS = 8;
    /** Ties a tale may still make for someone who already has {@link FolkRules#TIE_CAP}. */
    static final int TIE_ROOM = FolkRules.TIE_CAP + 2;

    /** A day's chance that two rivals in a town, not yet at odds over anything, have words. */
    static final double WORDS = 0.12;
    /** From this age a friendship no deed made (about town, the same work) may lapse, at this chance a day. */
    static final int LAPSE_DAYS = 40;
    static final double LAPSE = 0.02;

    private TaleRules() {}

    /** A town as its tales read it on one day. {@code kin}: close kin or married. */
    public record View(Settlement town, Map<UUID, Folk> folk, TraitBook book, Map<String, Profession> jobs,
                       BiPredicate<UUID, UUID> kin, long day) {
        boolean here(UUID id) {
            return folk.containsKey(id) && town.person(id).filter(p -> !p.isChild(town.day)).isPresent();
        }

        double warmth(UUID id) {
            Folk f = folk.get(id);
            return f == null ? 0 : FolkRules.warmth(f, book);
        }

        List<Folk> grown() {
            return town.people.stream().filter(p -> !p.isChild(town.day)).map(p -> folk.get(p.id))
                    .filter(java.util.Objects::nonNull).sorted(Comparator.comparing(f -> f.id)).toList();
        }
    }

    /** Something that happened in a tale today, to be told: {@code what} is the beat ("opened", "sides", "mended"). */
    public record Turn(Tale tale, String what) {}

    // --- opening ---

    private static Optional<Tale> open(List<Tale> tales, View v, Tale.Kind kind, UUID a, UUID b, String cause,
                                       String detail, UUID about, int heat, long owed) {
        Folk fa = v.folk.get(a), fb = v.folk.get(b);
        if (fa == null || a.equals(b)) return Optional.empty();
        if (tales.stream().anyMatch(t -> t.open() && t.between(a, b))) return Optional.empty();
        if (tales.stream().filter(t -> t.open() && t.town.equals(v.town.id)).count() >= OPEN_CAP) return Optional.empty();
        Tale t = new Tale(UUID.randomUUID(), v.town.id, kind, a, fa.name, b, fb == null ? detail : fb.name, cause, detail,
                about, v.day);
        t.heat = heat;
        t.owed = owed;
        t.beat("opened", v.day);
        tales.add(t);
        return Optional.of(t);
    }

    /** Two people at odds over something: their feud opens, or runs hotter when they have one. */
    public static Optional<Turn> atOdds(List<Tale> tales, View v, UUID a, UUID b, String cause, String detail, int heat) {
        if (!v.here(a) || !v.here(b)) return Optional.empty();
        Optional<Tale> had = tales.stream().filter(t -> t.open() && t.kind == Tale.Kind.FEUD && t.between(a, b)).findFirst();
        if (had.isPresent()) {
            had.get().heat = Math.min(BOIL_AT, had.get().heat + 2);
            return Optional.empty();
        }
        Optional<Tale> t = open(tales, v, Tale.Kind.FEUD, a, b, cause, detail, null, heat, 0);
        t.ifPresent(x -> retie(v.folk.get(a), v.folk.get(b), Tie.Kind.RIVAL, cause, v.day));
        return t.map(x -> new Turn(x, "opened"));
    }

    /** Makes two people this to each other now, whatever they were, if each has room for it. Couples and kin stay so. */
    static boolean retie(Folk a, Folk b, Tie.Kind kind, String why, long day) {
        Optional<Tie> was = a.tie(b.id);
        if (was.isPresent() && was.get().kind() == Tie.Kind.COUPLE) return false;
        if (was.isEmpty() && (a.ties.size() >= TIE_ROOM || b.ties.size() >= TIE_ROOM)) return false;
        FolkRules.tie(a, b, kind, kind, day, why);
        return true;
    }

    /**
     * Someone in town died by violence or mishap. Their tales end with them. Whoever was closest to one who was slain
     * asks who had the watch; an apprentice means to finish what their master began.
     *
     * @param ties the dead's own ties, as they were
     * @param job  the dead's trade and level in it, or null
     */
    public static List<Turn> died(List<Tale> tales, View v, UUID dead, String name, List<Tie> ties, boolean slain,
                                  Profession job, int level, Random r) {
        List<Turn> out = new ArrayList<>();
        for (Tale t : tales) {
            if (!t.open() || !t.of(dead)) continue;
            t.end("buried", v.day);
            UUID left = t.other(dead);
            if (t.kind == Tale.Kind.FEUD && v.folk.containsKey(left)) {
                v.folk.get(left).remember(new Memory("regret", -4, v.day, 12, dead, name), v.day);
                out.add(new Turn(t, "buried"));
            }
        }
        if (job != null && level > 1) {
            for (Tie t : ties) {
                // The dead held MENTOR toward them: they were the apprentice.
                if (t.kind() != Tie.Kind.MENTOR || !v.here(t.other())) continue;
                Townsperson p = v.town.person(t.other()).orElseThrow();
                if (!job.id().equals(p.profession) || p.level(job.skill()) >= level) continue;
                open(tales, v, Tale.Kind.VOW, t.other(), dead, "promise", name, dead, 0, level).ifPresent(x -> {
                    v.folk.get(x.a).remember(new Memory("vow", 2, v.day, 30, dead, name), v.day);
                    out.add(new Turn(x, "opened"));
                });
            }
        }
        if (!slain) return out;
        Optional<UUID> mourner = v.grown().stream().map(f -> f.id).filter(id -> !id.equals(dead))
                .filter(id -> v.kin.test(id, dead) || ties.stream().anyMatch(t -> t.other().equals(id) && t.kind() != Tie.Kind.RIVAL))
                .min(Comparator.comparing((UUID id) -> !v.kin.test(id, dead)).thenComparing(id -> id));
        List<Townsperson> watch = v.town.people.stream().filter(p -> Duties.watches(p.profession) && v.here(p.id)
                && !p.id.equals(dead) && !mourner.filter(p.id::equals).isPresent()
                && mourner.filter(m -> v.kin.test(m, p.id)).isEmpty()).toList();
        if (mourner.isEmpty() || watch.isEmpty()) return out;
        UUID blamed = watch.get(r.nextInt(watch.size())).id;
        open(tales, v, Tale.Kind.BLAME, mourner.get(), blamed, "watch", name, dead, 5, 0)
                .ifPresent(x -> out.add(new Turn(x, "opened")));
        return out;
    }

    // --- the day ---

    /** One day of a town's tales: those going on move, then what the day brought opens at most one more. */
    public static List<Turn> day(List<Tale> tales, View v, List<FolkRules.TieFormed> formed, Random r) {
        tales.removeIf(t -> t.town.equals(v.town.id) && !t.open() && v.day - t.endedOn > TOLD_DAYS);
        List<Turn> out = new ArrayList<>();
        for (Tale t : List.copyOf(tales)) {
            if (!t.open() || !t.town.equals(v.town.id)) continue;
            if (!v.here(t.a) || t.kind != Tale.Kind.VOW && !v.here(t.b)) {
                t.end("left", v.day);
                continue;
            }
            switch (t.kind) {
                case FEUD -> feud(tales, t, v, out, r);
                case DEBT -> debt(tales, t, v, out);
                case BLAME -> blame(tales, t, v, out);
                case VOW -> vow(t, v, out);
            }
        }
        raid(tales, v, out, r);
        int before = out.size();
        for (FolkRules.TieFormed f : formed) if (f.kind() == Tie.Kind.COUPLE && out.size() == before) jilted(tales, f, v, out);
        if (out.size() == before) outgrown(tales, v, out);
        if (out.size() == before) lent(tales, v, out);
        if (out.size() == before && r.nextDouble() < WORDS) words(tales, v, out, r);
        lapse(v, r);
        return out;
    }

    private static void feud(List<Tale> tales, Tale t, View v, List<Turn> out, Random r) {
        Folk a = v.folk.get(t.a), b = v.folk.get(t.b);
        if (joined(t, v)) {
            mend(t, v, "joined");
            out.add(new Turn(t, "joined"));
            return;
        }
        Townsperson pa = v.town.person(t.a).orElseThrow(), pb = v.town.person(t.b).orElseThrow();
        boolean grates = FolkRules.clash(a, b, v.book) || pa.profession != null && pa.profession.equals(pb.profession);
        double warm = v.warmth(t.a) + v.warmth(t.b);
        if (r.nextDouble() < 0.5) t.heat += grates ? 1 : -1;
        if (warm > 0 && r.nextDouble() < Math.min(0.5, warm / 2)) t.heat--;
        if (t.heat <= 0) {
            mend(t, v, "mended");
            out.add(new Turn(t, "mended"));
        } else if (v.day - t.since >= FEUD_DAYS) {
            t.end("cooled", v.day);
        } else if (t.heat >= BOIL_AT) {
            FolkRules.quarrel(a, b, v.day);
            t.heat = AFTER_BOIL;
            t.beat("quarrel", v.day);
            out.add(new Turn(t, "quarrel"));
        } else if (t.heat >= SIDES_AT && !t.had("sides")) {
            boolean one = side(t.a, t.b, v), two = side(t.b, t.a, v);
            t.beat("sides", v.day);
            if (one || two) out.add(new Turn(t, "sides"));
        }
    }

    /** Whether a marriage in town has made the two families one. */
    private static boolean joined(Tale t, View v) {
        for (Folk p : v.grown()) {
            if (!p.id.equals(t.a) && !v.kin.test(t.a, p.id)) continue;
            for (Tie tie : p.ties.values()) {
                if (tie.kind() == Tie.Kind.COUPLE && v.here(tie.other()) && v.kin.test(p.id, tie.other())
                        && (tie.other().equals(t.b) || v.kin.test(t.b, tie.other()))) return true;
            }
        }
        return false;
    }

    /** One of {@code of}'s friends or kin takes their side against {@code against}. */
    private static boolean side(UUID of, UUID against, View v) {
        Folk them = v.folk.get(against);
        for (Folk f : v.grown()) {
            if (f.id.equals(of) || f.id.equals(against) || f.tie(against).isPresent() || v.kin.test(f.id, against)) continue;
            boolean close = v.kin.test(f.id, of)
                    || f.tie(of).filter(t -> t.kind() == Tie.Kind.FRIEND || t.kind() == Tie.Kind.COUPLE).isPresent();
            if (close && retie(f, them, Tie.Kind.RIVAL, "side", v.day)) return true;
        }
        return false;
    }

    /** They make it up: friends now, and each is the better for it. */
    static void mend(Tale t, View v, String how) {
        t.end(how, v.day);
        Folk a = v.folk.get(t.a), b = v.folk.get(t.b);
        if (a == null || b == null) return;
        retie(a, b, Tie.Kind.FRIEND, "mended", v.day);
        a.remember(new Memory("mended", 5, v.day, 12, b.id, b.name), v.day);
        b.remember(new Memory("mended", 5, v.day, 12, a.id, a.name), v.day);
    }

    private static void debt(List<Tale> tales, Tale t, View v, List<Turn> out) {
        Townsperson owes = v.town.person(t.a).orElseThrow(), lent = v.town.person(t.b).orElseThrow();
        Folk a = v.folk.get(t.a), b = v.folk.get(t.b);
        if (v.day - t.since >= 2 && owes.purse >= 2 * t.owed) {
            owes.purse -= t.owed;
            paid(t, v, lent, "paid");
            out.add(new Turn(t, "paid"));
        } else if (v.day - t.since >= DEBT_DAYS) {
            if (v.kin.test(t.a, t.b) || v.warmth(t.b) >= 0.5) {
                t.end("forgiven", v.day);
                a.remember(new Memory("debt_forgiven", 8, v.day, 20, b.id, b.name), v.day);
                out.add(new Turn(t, "forgiven"));
            } else {
                t.end("soured", v.day);
                b.remember(new Memory("debt_soured", -6, v.day, 12, a.id, a.name), v.day);
                atOdds(tales, v, t.b, t.a, "debt", "", 5).ifPresent(out::add);
            }
        }
    }

    /** The money is back in the lender's purse, whoever's hand it came from. */
    static void paid(Tale t, View v, Townsperson lender, String how) {
        lender.purse += t.owed;
        t.end(how, v.day);
        Folk a = v.folk.get(t.a), b = v.folk.get(t.b);
        if (a == null || b == null) return;
        retie(a, b, Tie.Kind.FRIEND, "debt_paid", v.day);
        b.remember(new Memory("debt_paid", 4, v.day, 8, a.id, a.name), v.day);
    }

    private static void blame(List<Tale> tales, Tale t, View v, List<Turn> out) {
        Folk a = v.folk.get(t.a);
        if (a.memory("laid_to_rest", t.about).isPresent() || a.memory("headstone", t.about).isPresent()) {
            t.end("forgiven", v.day);
            out.add(new Turn(t, "forgiven"));
        } else if (v.day - t.since >= BLAME_DAYS) {
            if (v.warmth(t.a) >= 0.5) {
                t.end("forgiven", v.day);
                out.add(new Turn(t, "forgiven"));
            } else {
                t.end("hardened", v.day);
                atOdds(tales, v, t.a, t.b, "death", t.detail, 6).ifPresent(out::add);
            }
        }
    }

    static void vow(Tale t, View v, List<Turn> out) {
        Townsperson p = v.town.person(t.a).orElseThrow();
        Profession job = p.profession == null ? null : v.jobs.get(p.profession);
        if (job == null || p.level(job.skill()) < t.owed) return;
        t.end("kept", v.day);
        v.folk.get(t.a).remember(new Memory("vow_kept", 12, v.day, 40, t.b, t.bName), v.day);
        out.add(new Turn(t, "kept"));
    }

    /** The night after a raid: those at odds have had worse to think about, and two strangers have found each other. */
    private static void raid(List<Tale> tales, View v, List<Turn> out, Random r) {
        List<Folk> through = v.grown().stream()
                .filter(f -> f.memory("raid", null).filter(m -> m.day() == v.day - 1).isPresent()).toList();
        if (through.size() < 2) return;
        for (Tale t : tales) {
            if (t.open() && t.kind == Tale.Kind.FEUD && t.town.equals(v.town.id)) {
                t.heat -= RAID_COOLS;
                if (t.heat <= 0) {
                    mend(t, v, "raid");
                    out.add(new Turn(t, "raid"));
                }
            }
        }
        for (int tries = 0; tries < 6; tries++) {
            Folk a = through.get(r.nextInt(through.size())), b = through.get(r.nextInt(through.size()));
            if (a == b || a.tie(b.id).isPresent() || v.kin.test(a.id, b.id)) continue;
            if (!retie(a, b, Tie.Kind.FRIEND, "raid", v.day)) continue;
            a.remember(new Memory("stood_together", 4, v.day, 15, b.id, b.name), v.day);
            b.remember(new Memory("stood_together", 4, v.day, 15, a.id, a.name), v.day);
            return;
        }
    }

    /** Two took up together, and a friend of one had hoped it would be them. */
    private static void jilted(List<Tale> tales, FolkRules.TieFormed f, View v, List<Turn> out) {
        for (Folk x : v.grown()) {
            if (x.id.equals(f.a()) || x.id.equals(f.b()) || x.want == null
                    || x.want.kind() != com.cybersicilian.exile.rules.folk.Wants.Kind.COUPLE) continue;
            for (UUID loved : List.of(f.a(), f.b())) {
                UUID won = loved.equals(f.a()) ? f.b() : f.a();
                if (x.tie(loved).filter(t -> t.kind() == Tie.Kind.FRIEND).isEmpty() || v.kin.test(x.id, loved)
                        || v.kin.test(x.id, won)) continue;
                Folk love = v.folk.get(loved);
                Optional<Turn> t = atOdds(tales, v, x.id, won, "heart", love.name, 4);
                if (t.isEmpty()) continue;
                x.remember(new Memory("jilted", -8, v.day, 15, loved, love.name), v.day);
                out.add(t.get());
                return;
            }
        }
    }

    /** An apprentice who is better than their master now: pride in a warm one, and a sore point in a cold one. */
    private static void outgrown(List<Tale> tales, View v, List<Turn> out) {
        for (Folk f : v.grown()) {
            for (Tie t : List.copyOf(f.ties.values())) {
                if (t.kind() != Tie.Kind.APPRENTICE || !v.here(t.other())) continue;
                Townsperson p = v.town.person(f.id).orElseThrow(), master = v.town.person(t.other()).orElseThrow();
                Profession job = p.profession == null || !p.profession.equals(master.profession) ? null : v.jobs.get(p.profession);
                if (job == null || p.level(job.skill()) <= master.level(job.skill())) continue;
                Folk m = v.folk.get(master.id);
                if (v.warmth(m.id) >= 0) {
                    retie(m, f, Tie.Kind.FRIEND, "taught", v.day);
                    m.remember(new Memory("outgrown", 6, v.day, 20, f.id, f.name), v.day);
                } else {
                    Optional<Turn> o = atOdds(tales, v, m.id, f.id, "outdone", job.id(), 3);
                    o.ifPresent(out::add);
                    if (o.isPresent()) return;
                }
            }
        }
    }

    /** Two who never got on have words, and this time neither lets it go. */
    private static void words(List<Tale> tales, View v, List<Turn> out, Random r) {
        record Pair(UUID a, UUID b) {}
        List<Pair> rivals = new ArrayList<>();
        for (Folk f : v.grown()) {
            for (Tie t : f.ties.values()) {
                if (t.kind() == Tie.Kind.RIVAL && f.id.compareTo(t.other()) < 0 && v.here(t.other())
                        && tales.stream().noneMatch(x -> x.between(f.id, t.other()))) rivals.add(new Pair(f.id, t.other()));
            }
        }
        if (rivals.isEmpty()) return;
        Pair p = rivals.get(r.nextInt(rivals.size()));
        atOdds(tales, v, p.a(), p.b(), "quarrel", "", 3).ifPresent(t -> {
            FolkRules.quarrel(v.folk.get(p.a()), v.folk.get(p.b()), v.day);
            out.add(t);
        });
    }

    /** Easy friendships that nothing ever tested drift, which leaves people room for others. */
    private static void lapse(View v, Random r) {
        for (Folk f : v.grown()) {
            for (Tie t : List.copyOf(f.ties.values())) {
                boolean easy = t.kind() == Tie.Kind.FRIEND && List.of("", "town", "work").contains(t.why())
                        && v.day - t.since() >= LAPSE_DAYS;
                if (!easy || f.id.compareTo(t.other()) > 0 || r.nextDouble() >= LAPSE) continue;
                f.ties.remove(t.other());
                Folk o = v.folk.get(t.other());
                if (o != null) o.ties.remove(f.id);
            }
        }
    }

    /** Someone turned away at the market today is seen right by a friend or kin with coin to spare. */
    private static void lent(List<Tale> tales, View v, List<Turn> out) {
        for (Folk f : v.grown()) {
            if (f.memory("refused_market", null).filter(m -> m.day() == v.day).isEmpty()) continue;
            Townsperson p = v.town.person(f.id).orElseThrow();
            for (Folk g : v.grown()) {
                boolean friend = f.tie(g.id).filter(t -> t.kind() == Tie.Kind.FRIEND || t.kind() == Tie.Kind.APPRENTICE).isPresent();
                boolean couple = f.tie(g.id).filter(t -> t.kind() == Tie.Kind.COUPLE).isPresent();
                if (g == f || couple || !friend && !v.kin.test(f.id, g.id)) continue;
                Townsperson q = v.town.person(g.id).orElseThrow();
                long sum = Math.min(LEND_MOST, q.purse / LEND_SHARE);
                if (sum < LEND_LEAST || sum <= p.purse) continue;
                Optional<Tale> t = open(tales, v, Tale.Kind.DEBT, f.id, g.id, "market", "", null, 0, sum);
                if (t.isEmpty()) continue;
                q.purse -= sum;
                p.purse += sum;
                f.remember(new Memory("lent", 5, v.day, 8, g.id, g.name), v.day);
                out.add(new Turn(t.get(), "opened"));
                return;
            }
        }
    }

    // --- a player's hand in it ---

    /** What came of speaking to one side for peace. */
    public enum Word { REFUSED, AGREED, WAITING, GIFT, MENDED }

    /** The regard someone must have for a character before they will hear them on a feud this hot. */
    public static int trusts(Tale t) {
        return t.heat >= SIDES_AT ? com.cybersicilian.exile_commons.town.Relationship.Level.FRIENDLY.from
                : com.cybersicilian.exile_commons.town.Relationship.Level.NEUTRAL.from;
    }

    /**
     * A character asks one side of a feud to let it go. Both must be asked, by the same character; in a hot feud the
     * second wants more than words ({@link TaleAsks#peaceGift}, from goods that are {@code fit} to give).
     */
    public static Word plead(Tale t, View v, UUID who, UUID by, int regard, java.util.function.Predicate<String> fit) {
        if (regard < trusts(t)) return Word.REFUSED;
        if (t.agreed == null || !by.equals(t.broker)) {
            t.agreed = who;
            t.broker = by;
            t.gift = TaleAsks.peaceGift(t, v, who, fit);
            return Word.AGREED;
        }
        if (t.agreed.equals(who)) return Word.WAITING;
        if (!t.gift.isEmpty()) return Word.GIFT;
        mend(t, v, "brokered");
        return Word.MENDED;
    }

    private static final Comparator<Tale> FOREMOST =
            Comparator.comparingInt((Tale t) -> t.heat).thenComparingLong(t -> t.since).thenComparing(t -> t.id);

    /** The tale someone is in that matters most now: the hottest, then the newest. */
    public static Optional<Tale> of(List<Tale> tales, UUID who) {
        Tale best = null;   // a plain loop: read for every mark over a head
        for (Tale t : tales) {
            if (t.of(who) && t.open() && (best == null || FOREMOST.compare(t, best) > 0)) best = t;
        }
        return Optional.ofNullable(best);
    }

    /** The town's tales still talked of, the one that last turned first. */
    public static List<Tale> told(List<Tale> tales, UUID town, long day) {
        return tales.stream().filter(t -> t.town.equals(town) && day - t.turned() <= TOLD_DAYS)
                .sorted(Comparator.comparingLong(Tale::turned).reversed().thenComparing(t -> t.id)).toList();
    }
}
