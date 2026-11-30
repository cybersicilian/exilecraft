package com.cybersicilian.exile_legends.family;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Who is kin to whom, townsfolk and players alike (#674). Unlike {@code Folk}, members stay when they die or move
 * away, so a grandchild still knows their grandmother's name. No Minecraft types; saved by {@link FamilyData}.
 */
public final class FamilyTree {
    /** One person in the tree. {@code born} and {@code died} are Legends days, -1 when unknown or alive. */
    public static final class Member {
        public final UUID id;
        public String name;
        public final boolean player;
        public final List<UUID> parents = new ArrayList<>();
        public UUID spouse;
        public long born = -1;
        public long died = -1;

        public Member(UUID id, String name, boolean player) {
            this.id = Objects.requireNonNull(id);
            this.name = name;
            this.player = player;
        }

        public boolean alive() {
            return died < 0;
        }
    }

    /** A household waiting on a child: two parents (either may be a player), the town it will be born in, the day. */
    public record Expecting(UUID a, UUID b, UUID town, long due) {
        public boolean of(UUID who) {
            return a.equals(who) || b.equals(who);
        }
    }

    private final Map<UUID, Member> members = new LinkedHashMap<>();
    public final List<Expecting> expecting = new ArrayList<>();

    public Optional<Member> get(UUID id) {
        return Optional.ofNullable(members.get(id));
    }

    public Iterable<Member> all() {
        return members.values();
    }

    /** The member for this id, made if new; a known member takes the newer name. */
    public Member member(UUID id, String name, boolean player) {
        Member m = members.computeIfAbsent(id, k -> new Member(k, name, player));
        if (name != null && !name.isEmpty()) m.name = name;
        return m;
    }

    public String name(UUID id) {
        return get(id).map(m -> m.name).orElse("someone");
    }

    public Optional<UUID> spouse(UUID id) {
        return get(id).map(m -> m.spouse);
    }

    public boolean married(UUID id) {
        return spouse(id).isPresent();
    }

    public void marry(UUID a, UUID b) {
        members.get(a).spouse = b;
        members.get(b).spouse = a;
    }

    /** Parting ways: neither keeps the other as spouse, and a child on the way is still born. */
    public void part(UUID a, UUID b) {
        get(a).filter(m -> b.equals(m.spouse)).ifPresent(m -> m.spouse = null);
        get(b).filter(m -> a.equals(m.spouse)).ifPresent(m -> m.spouse = null);
    }

    public List<UUID> parents(UUID id) {
        return get(id).map(m -> List.copyOf(m.parents)).orElse(List.of());
    }

    public List<UUID> children(UUID id) {
        return members.values().stream().filter(m -> m.parents.contains(id)).map(m -> m.id).toList();
    }

    /** Children both of them are parents of. */
    public int childrenTogether(UUID a, UUID b) {
        return (int) members.values().stream().filter(m -> m.parents.contains(a) && m.parents.contains(b)).count();
    }

    public List<UUID> siblings(UUID id) {
        List<UUID> mine = parents(id);
        if (mine.isEmpty()) return List.of();
        return members.values().stream()
                .filter(m -> !m.id.equals(id) && m.parents.stream().anyMatch(mine::contains)).map(m -> m.id).toList();
    }

    /** Close kin, who never court: parent and child, grandparent and grandchild, siblings. */
    public boolean related(UUID a, UUID b) {
        if (a.equals(b)) return true;
        List<UUID> pa = parents(a), pb = parents(b);
        if (pa.contains(b) || pb.contains(a) || siblings(a).contains(b)) return true;
        for (UUID p : pa) if (parents(p).contains(b)) return true;
        for (UUID p : pb) if (parents(p).contains(a)) return true;
        return false;
    }

    public void born(UUID child, String name, List<UUID> parents, long day) {
        Member m = member(child, name, false);
        m.parents.clear();
        m.parents.addAll(parents);
        m.born = day;
    }

    public void died(UUID id, long day) {
        get(id).ifPresent(m -> m.died = day);
    }

    public Optional<Expecting> expecting(UUID who) {
        return expecting.stream().filter(e -> e.of(who)).findFirst();
    }

    /** Households whose child is due by {@code day} in this town, taken off the waiting list. */
    public List<Expecting> dueIn(UUID town, long day) {
        List<Expecting> due = expecting.stream().filter(e -> e.town().equals(town) && e.due() <= day).toList();
        expecting.removeAll(due);
        return due;
    }
}
