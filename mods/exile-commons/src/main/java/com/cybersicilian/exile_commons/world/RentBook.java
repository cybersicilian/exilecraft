package com.cybersicilian.exile_commons.world;

import static java.lang.Math.addExact;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Only opted-in rooms earn rent. A mark holds a private receipt, never a second copy in the chest's item slots.
 * All debits, custody and redemption live in the same SettlementData save as the resident and the Ledger. */
final class RentBook {
    static final int WEEK = 7;
    static final long GARNETS = 1;
    record Mark(long at, UUID seal, long held) {}
    private record Pair(UUID tenant, UUID owner) {}
    record Term(UUID by, long bed, long seen, long due) {
        boolean same(UUID owner, long head) { return by.equals(owner) && bed == head; }
    }

    final Map<UUID, Mark> marks = new HashMap<>();
    final Map<UUID, Term> terms = new HashMap<>();
    /** A promise survives stopping, moving or losing the chest, and a gap in observations. */
    private final Map<Pair, Long> holidays = new HashMap<>();

    boolean empty() { return marks.isEmpty() && holidays.isEmpty(); }

    long through(UUID who, UUID by) { return holidays.getOrDefault(new Pair(who, by), -1L); }

    RentBook draft(long day) {
        var copy = new RentBook();
        copy.marks.putAll(marks);
        copy.terms.putAll(terms);
        holidays.forEach((pair, through) -> { if (through >= day) copy.holidays.put(pair, through); });
        copy.last = last;
        return copy;
    }

    long last = -1;

    long held(UUID owner) { return marks.containsKey(owner) ? marks.get(owner).held() : 0; }

    long custody() {
        long sum = 0;
        for (var mark : marks.values()) sum = addExact(sum, mark.held());
        return sum;
    }

    /** Stop an agreement after transferring the money, without leaving a payable second copy. */
    void retire(UUID owner) {
        marks.remove(owner);
        terms.values().removeIf(t -> t.by().equals(owner));
    }

    boolean mark(UUID owner, long at, UUID seal) {
        if (marks.containsKey(owner) || marks.values().stream().anyMatch(m -> m.at() == at || m.seal().equals(seal))) return false;
        marks.put(owner, new Mark(at, seal, 0));
        return true;
    }

    /** Returns the amount to debit now. A missed day or change of bed restarts the qualifying week.
     * No missed payment creates arrears. Protect the priced household reserve including dependents. */
    long observe(UUID who, UUID by, long bed, long day, long purse, long reserve) {
        var mark = marks.get(by);
        if (mark == null || day < 0 || day > Long.MAX_VALUE - WEEK) return 0;
        var t = terms.get(who);
        if (t != null && t.seen() >= day) return 0;
        if (t == null || !t.same(by, bed) || t.seen() != day - 1) {
            terms.put(who, new Term(by, bed, day, day + WEEK));
            return 0;
        }
        boolean due = day == t.due();
        boolean pay = due && day > through(who, by) && purse >= GARNETS && reserve >= 0 && purse - GARNETS >= reserve
                && mark.held() <= Long.MAX_VALUE - GARNETS;
        terms.put(who, new Term(by, bed, day, due ? day + WEEK : t.due()));
        if (!pay) return 0;
        marks.put(by, new Mark(mark.at(), mark.seal(), mark.held() + GARNETS));
        return GARNETS;
    }

    /** Forgive the next seven settlement dates. A repeated click cannot extend the same holiday or earn liking. */
    boolean holiday(UUID tenant, UUID by, long bed, long day, boolean execute) {
        var t = terms.get(tenant);
        if (t == null || !t.same(by, bed) || !marks.containsKey(by) || t.seen() != day
                || through(tenant, by) >= day || day > Long.MAX_VALUE - WEEK || t.due() <= day || t.due() > day + WEEK) return false;
        if (execute) holidays.put(new Pair(tenant, by), day + WEEK);
        return true;
    }

    /** Check the destination before clearing the receipt. Never round through a physical denomination. */
    boolean redeem(UUID by, UUID seal, Map<UUID, Long> accounts, boolean end) {
        Mark m = marks.get(by);
        if (m == null || !m.seal().equals(seal)) return false;
        long balance = accounts.getOrDefault(by, 0L);
        if (balance < 0 || balance > Long.MAX_VALUE - m.held()) return false;
        if (m.held() != 0) accounts.put(by, balance + m.held());
        if (end) retire(by);
        else marks.put(by, new Mark(m.at(), m.seal(), 0));
        return true;
    }

    void write(CompoundTag tag) {
        if (empty()) return;
        var data = new CompoundTag();
        var chests = new ListTag();
        var leases = new ListTag();
        marks.forEach((by, m) -> {
            var row = new CompoundTag();
            row.putUUID("by", by);
            row.putUUID("seal", m.seal());
            row.putLong("at", m.at());
            row.putLong("held", m.held());
            chests.add(row);
        });
        terms.forEach((id, t) -> {
            var row = new CompoundTag();
            row.putUUID("tenant", id);
            row.putUUID("by", t.by());
            row.putLong("bed", t.bed());
            row.putLong("seen", t.seen());
            row.putLong("due", t.due());
            leases.add(row);
        });
        var waived = new ListTag();
        holidays.forEach((pair, through) -> {
            var row = new CompoundTag();
            row.putUUID("tenant", pair.tenant());
            row.putUUID("by", pair.owner());
            row.putLong("through", through);
            waived.add(row);
        });
        data.put("waivers", waived);
        data.putLong("last", last);
        data.put("marks", chests);
        data.put("terms", leases);
        tag.put("rentBook", data);
    }

    void read(CompoundTag tag) {
        if (!tag.contains("rentBook")) return;
        var data = tag.getCompound("rentBook");
        last = data.getLong("last");
        for (var value : data.getList("marks", 10)) {
            var row = (CompoundTag) value;
            UUID owner = row.getUUID("by"), seal = row.getUUID("seal");
            long at = row.getLong("at"), held = row.getLong("held");
            if (!row.contains("held", 4) || held < 0 || !mark(owner, at, seal))
                throw new IllegalArgumentException("Invalid or repeated rent receipt");
            marks.put(owner, new Mark(at, seal, held));
        }
        for (var value : data.getList("terms", 10)) {
            var row = (CompoundTag) value;
            var term = new Term(row.getUUID("by"), row.getLong("bed"), row.getLong("seen"),
                    row.getLong("due"));
            if (!marks.containsKey(term.by()) || term.seen() < 0 || term.due() <= term.seen()
                    || term.due() - term.seen() > WEEK || terms.putIfAbsent(row.getUUID("tenant"), term) != null)
                throw new IllegalArgumentException("Invalid or repeated rent term");
        }
        for (var value : data.getList("waivers", 10)) {
            var row = (CompoundTag) value;
            var pair = new Pair(row.getUUID("tenant"), row.getUUID("by"));
            long through = row.getLong("through");
            if (!row.contains("through", 4) || through < 0 || holidays.putIfAbsent(pair, through) != null)
                throw new IllegalArgumentException("Invalid or repeated rent holiday");
        }
        custody();
    }
}
