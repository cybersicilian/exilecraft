package com.cybersicilian.exile.rules.matter;

import java.util.*;

/** Explicit, bilateral subscriptions to future experiments. Times are overworld game ticks.
 * Matching the agreement ID at both ends of a run prevents retroactive or renewed grants. */
public final class ResearchAgreements {
    public static final long OFFER=1200, TERM=24000;
    public static final int LIMIT=1024;
    public record Member(UUID id,String name) {
        public Member {
            Objects.requireNonNull(id);
            if (name.isBlank() || name.length()>128 || name.chars().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("Invalid character");
        }
    }
    public record Agreement(UUID id,Member author,Member guest,boolean active,long until) {
        public Agreement {
            Objects.requireNonNull(id);
            if (author.id.equals(guest.id) || until<0) throw new IllegalArgumentException("Invalid agreement");
        }
        public boolean includes(UUID who) { return author.id.equals(who) || guest.id.equals(who); }
        public Member other(UUID who) {
            if (!includes(who)) throw new IllegalArgumentException("Not a party");
            return author.id.equals(who)?guest:author;
        }
    }
    private final Map<UUID,Agreement> rows=new LinkedHashMap<>();
    private final Runnable dirty;
    public ResearchAgreements(Collection<Agreement> saved,Runnable dirty) {
        this.dirty=dirty;
        if (saved.size()>LIMIT) throw new IllegalArgumentException("Too many agreements");
        var pairs=new HashSet<Set<UUID>>();
        for (var a:saved) {
            if (rows.putIfAbsent(a.id,a)!=null || !pairs.add(Set.of(a.author.id,a.guest.id)))
                throw new IllegalArgumentException("Duplicate agreement");
        }
    }
    public List<Agreement> snapshot() { return List.copyOf(rows.values()); }
    private void prune(long now) {
        if (rows.values().removeIf(a->a.until<=now)) dirty.run();
    }
    public List<Agreement> list(UUID who,long now) {
        prune(now);
        return rows.values().stream().filter(a->a.includes(who)).toList();
    }
    public Optional<Agreement> offer(Member from,Member to,long now) {
        prune(now);
        if (from.id.equals(to.id) || rows.size()>=LIMIT
                || list(from.id,now).stream().anyMatch(a->a.includes(to.id))
                || list(from.id,now).stream().filter(a->!a.active && a.author.id.equals(from.id)).count()>=4
                || list(to.id,now).size()>=12) return Optional.empty();
        return Optional.of(write(new Agreement(UUID.randomUUID(),from,to,false,now+OFFER)));
    }
    private Agreement write(Agreement a) { rows.put(a.id,a); dirty.run(); return a; }
    public Optional<Agreement> sign(UUID who,UUID id,long now) {
        prune(now);
        var a=rows.get(id);
        if (a==null || a.active || !a.guest.id.equals(who)) return Optional.empty();
        for (var person:List.of(a.author,a.guest))
            if (list(person.id,now).stream().filter(Agreement::active).count()>=4) return Optional.empty();
        return Optional.of(write(new Agreement(id,a.author,a.guest,true,now+TERM)));
    }
    public Optional<Agreement> end(UUID who,UUID id,long now) {
        prune(now);
        var a=rows.get(id);
        if (a==null || !a.includes(who)) return Optional.empty();
        rows.remove(id);
        dirty.run();
        return Optional.of(a);
    }
    public Set<UUID> active(UUID who,long now) {
        var result=new HashSet<UUID>();
        for (var a:list(who,now)) if (a.active) result.add(a.id);
        return Set.copyOf(result);
    }
    public List<Member> recipients(UUID author,Set<UUID> atStart,long now) {
        return list(author,now).stream().filter(a->a.active && atStart.contains(a.id))
                .map(a->a.other(author)).toList();
    }
}
