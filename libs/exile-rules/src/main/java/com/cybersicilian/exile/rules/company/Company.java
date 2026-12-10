package com.cybersicilian.exile.rules.company;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A company of characters (docs/companies.md): a {@link Kind#PARTY} on the road together, or a {@link Kind#HOUSE}, the
 * players' guild and the house of the realms design (docs/realms.md § The player house). Members are characters, not
 * accounts (docs/characters.md: claims and standing are per character), each with a {@link Rank}. Pure state and
 * rules; Exile Core keeps every company in one register and saves it.
 */
public final class Company {
    public enum Kind { PARTY, HOUSE }

    /**
     * How a house passes its realm titles (#3110, the realm's {@code CompanyView.Law}): LEADER, they follow the lead;
     * HEIR, they stay with their holder until that character is gone, then go to the named heir; ELDEST, as HEIR but
     * to the member longest in the records.
     */
    public enum Succession { LEADER, HEIR, ELDEST }

    /** A member's standing in the company, lowest first. A party has a leader and members only. */
    public enum Rank {
        MEMBER, OFFICER, LEADER;

        public boolean above(Rank other) { return ordinal() > other.ordinal(); }
    }

    /**
     * A member: the character, the account that plays it, its name and character level as last seen (for the roll
     * and the rubber band while it is away), its rank, and when it joined (the eldest leads when a leader goes).
     */
    public record Member(UUID character, UUID account, String name, int level, Rank rank, long joined) {
        public Member {
            name = name == null ? "" : name;
            level = Math.max(1, level);
            rank = rank == null ? Rank.MEMBER : rank;
        }

        public Member ranked(Rank r) { return new Member(character, account, name, level, r, joined); }

        public Member seen(String newName, int newLevel) { return new Member(character, account, newName, newLevel, rank, joined); }
    }

    /** A loom banner as data: its base dye and its layers, bottom first, by pattern and dye id. */
    public record Banner(String base, List<Layer> layers) {
        public record Layer(String pattern, String dye) {}

        public static final int MAX_LAYERS = 16;

        public Banner {
            base = base == null || base.isEmpty() ? "white" : base;
            layers = layers == null ? List.of() : List.copyOf(layers.subList(0, Math.min(layers.size(), MAX_LAYERS)));
        }
    }

    /** The most characters in a party when the server says nothing else. */
    public static final int DEFAULT_PARTY_SIZE = 8;
    public static final int MAX_NAME = 32;

    private final UUID id;
    private final Kind kind;
    private String name;
    private Banner banner;
    private final Map<UUID, Member> members = new LinkedHashMap<>();
    /** The progression criteria any member has earned ("advancement#criterion"), shared with every member. */
    private final Set<String> earned = new LinkedHashSet<>();
    private Succession succession = Succession.LEADER;
    private UUID heir;

    public Company(UUID id, Kind kind, String name, Banner banner) {
        this.id = id;
        this.kind = kind;
        this.name = name == null ? "" : name;
        this.banner = banner;
    }

    /** A new party led by {@code leader}. */
    public static Company party(UUID id, Member leader) {
        Company c = new Company(id, Kind.PARTY, "", null);
        c.members.put(leader.character(), leader.ranked(Rank.LEADER));
        return c;
    }

    /** A new house founded by {@code founder}, who leads it. */
    public static Company house(UUID id, String name, Banner banner, Member founder) {
        Company c = new Company(id, Kind.HOUSE, name, banner);
        c.members.put(founder.character(), founder.ranked(Rank.LEADER));
        return c;
    }

    public UUID id() { return id; }

    public Kind kind() { return kind; }

    public String name() { return name; }

    public Optional<Banner> banner() { return Optional.ofNullable(banner); }

    public Collection<Member> members() { return Collections.unmodifiableCollection(members.values()); }

    public Optional<Member> member(UUID character) { return Optional.ofNullable(members.get(character)); }

    public boolean has(UUID character) { return members.containsKey(character); }

    public int size() { return members.size(); }

    public Set<String> earned() { return Collections.unmodifiableSet(earned); }

    /** Notes a criterion earned by a member; true if it is new to the company. */
    public boolean earn(String criterion) { return earned.add(criterion); }

    /** How this house passes its titles; a party keeps the default. */
    public Succession succession() { return succession; }

    /** The member the house named its heir, if any. */
    public Optional<UUID> heir() { return Optional.ofNullable(heir); }

    /** The house's leader sets its law. False for a party or anyone else. */
    public boolean setSuccession(UUID by, Succession law) {
        if (kind != Kind.HOUSE || law == null || member(by).map(m -> m.rank() != Rank.LEADER).orElse(true)) return false;
        succession = law;
        return true;
    }

    /** The house's leader names another member heir, or names the current heir again to clear it. */
    public boolean nameHeir(UUID by, UUID target) {
        if (kind != Kind.HOUSE || by.equals(target) || !has(target)
                || member(by).map(m -> m.rank() != Rank.LEADER).orElse(true)) return false;
        heir = target.equals(heir) ? null : target;
        return true;
    }

    /** Restores a saved law and heir (an heir no longer a member is dropped). */
    public void restoreSuccession(Succession law, UUID savedHeir) {
        succession = law == null ? Succession.LEADER : law;
        heir = savedHeir != null && has(savedHeir) ? savedHeir : null;
    }

    public Optional<Member> leader() {
        return members.values().stream().filter(m -> m.rank() == Rank.LEADER).findFirst();
    }

    /** Whether one more member fits ({@code partySize} caps a party; a house has no cap). */
    public boolean room(int partySize) { return kind == Kind.HOUSE || members.size() < Math.max(2, partySize); }

    /** Adds a member at the lowest rank. False when it is already in or there is no room. */
    public boolean add(Member m, int partySize) {
        if (has(m.character()) || !room(partySize)) return false;
        members.put(m.character(), m.ranked(Rank.MEMBER));
        return true;
    }

    /**
     * Takes a member out (leaving or expelled). A leader who goes hands the lead to the highest rank left, the
     * eldest among equals. Returns the member taken out.
     */
    public Optional<Member> remove(UUID character) {
        Member gone = members.remove(character);
        if (gone == null) return Optional.empty();
        if (character.equals(heir)) heir = null;
        if (gone.rank() == Rank.LEADER && !members.isEmpty()) {
            Member next = members.values().stream()
                    .max(Comparator.comparing(Member::rank).thenComparing(Comparator.comparingLong(Member::joined).reversed()))
                    .orElseThrow();
            members.put(next.character(), next.ranked(Rank.LEADER));
        }
        return Optional.of(gone);
    }

    /** A party of one is no party; a house lasts while it has anyone. */
    public boolean ended() { return members.isEmpty() || (kind == Kind.PARTY && members.size() < 2); }

    /** Whether {@code who} may offer a place: any party member, a house's officers and leader. */
    public boolean mayInvite(UUID who) {
        return member(who).map(m -> kind == Kind.PARTY || m.rank() != Rank.MEMBER).orElse(false);
    }

    /** Whether {@code who} may put {@code target} out: a rank above it, and at least an officer (a party's leader). */
    public boolean mayExpel(UUID who, UUID target) {
        Optional<Member> a = member(who), b = member(target);
        return a.isPresent() && b.isPresent() && !who.equals(target) && a.get().rank().above(b.get().rank())
                && a.get().rank() != Rank.MEMBER;
    }

    /**
     * The leader raises {@code target} a rank: a member to officer, an officer to leader (the old leader becomes an
     * officer). A party has no officers: promoting there hands over the lead.
     */
    public boolean promote(UUID by, UUID target) {
        Optional<Member> l = member(by), t = member(target);
        if (l.isEmpty() || t.isEmpty() || l.get().rank() != Rank.LEADER || by.equals(target)) return false;
        Rank to = kind == Kind.PARTY || t.get().rank() == Rank.OFFICER ? Rank.LEADER : Rank.OFFICER;
        if (to == Rank.LEADER) members.put(by, l.get().ranked(kind == Kind.PARTY ? Rank.MEMBER : Rank.OFFICER));
        members.put(target, t.get().ranked(to));
        return true;
    }

    /** The leader lowers an officer to member. */
    public boolean demote(UUID by, UUID target) {
        Optional<Member> l = member(by), t = member(target);
        if (l.isEmpty() || t.isEmpty() || l.get().rank() != Rank.LEADER || t.get().rank() != Rank.OFFICER) return false;
        members.put(target, t.get().ranked(Rank.MEMBER));
        return true;
    }

    /** Notes a member's name and level as they stand now. */
    public void saw(UUID character, String newName, int level) {
        Member m = members.get(character);
        if (m != null) members.put(character, m.seen(newName, level));
    }

    /** A house's leader renames it or changes its banner. */
    public boolean restyle(UUID by, String newName, Banner newBanner) {
        if (kind != Kind.HOUSE || member(by).map(m -> m.rank() != Rank.LEADER).orElse(true)) return false;
        if (newName != null && !newName.isBlank()) name = newName;
        if (newBanner != null) banner = newBanner;
        return true;
    }

    /** The members' mean character level, as last seen. */
    public double averageLevel() {
        return members.values().stream().mapToInt(Member::level).average().orElse(1);
    }

    /** Members by rank, highest first, then by when they joined. */
    public List<Member> roll() {
        List<Member> out = new ArrayList<>(members.values());
        out.sort(Comparator.comparing(Member::rank).reversed().thenComparingLong(Member::joined));
        return out;
    }

    /** Restores a saved member as it was (rank and all): for loading only. */
    public void restore(Member m) { members.put(m.character(), m); }

    /** Restores a saved criterion: for loading only. */
    public void restoreEarned(String criterion) { earned.add(criterion); }
}
