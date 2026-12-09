package com.cybersicilian.exile.rules.company;

import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile.rules.company.Company.Member;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Every company in a world (docs/companies.md): at most one party and one house per character, and the offers
 * between characters that form them. An offer is made by reaching out (sneak-using the Ledger on someone) and
 * accepted by the same gesture back, before it lapses ({@link #OFFER_MILLIS}). Pure; Exile Core saves it.
 */
public final class Companies {
    /** How long an offer waits for the same gesture back. */
    public static final long OFFER_MILLIS = 60_000;

    /** What reaching out did. */
    public enum Outcome { OFFERED, JOINED, ALREADY, FULL, NOT_YOURS, NO_HOUSE, NAME_TAKEN, IN_A_HOUSE }

    /** A standing offer from one character to another, into {@code company} (a party may not exist yet: null). */
    public record Offer(UUID from, UUID to, Kind kind, UUID company, long until) {}

    private final Map<UUID, Company> companies = new LinkedHashMap<>();
    private final Map<UUID, UUID> parties = new HashMap<>(), houses = new HashMap<>();
    private final List<Offer> offers = new ArrayList<>();

    public Collection<Company> all() { return Collections.unmodifiableCollection(companies.values()); }

    public Optional<Company> get(UUID id) { return Optional.ofNullable(companies.get(id)); }

    public Optional<Company> partyOf(UUID character) { return of(parties, character); }

    public Optional<Company> houseOf(UUID character) { return of(houses, character); }

    public Optional<Company> of(Kind kind, UUID character) { return of(kind == Kind.PARTY ? parties : houses, character); }

    private Optional<Company> of(Map<UUID, UUID> index, UUID character) {
        UUID id = index.get(character);
        return id == null ? Optional.empty() : get(id);
    }

    public boolean sameParty(UUID a, UUID b) { return a != null && !a.equals(b) && together(parties, a, b); }

    public boolean sameHouse(UUID a, UUID b) { return a != null && !a.equals(b) && together(houses, a, b); }

    private static boolean together(Map<UUID, UUID> index, UUID a, UUID b) {
        UUID x = index.get(a);
        return x != null && x.equals(index.get(b));
    }

    /** The offers still standing at {@code now}. */
    public List<Offer> offers(long now) {
        offers.removeIf(o -> o.until() < now);
        return Collections.unmodifiableList(offers);
    }

    /** Whether {@code from} has a standing offer of {@code kind} to {@code to}. */
    public boolean offered(UUID from, UUID to, Kind kind, long now) {
        return offers(now).stream().anyMatch(o -> o.kind() == kind && o.from().equals(from) && o.to().equals(to));
    }

    /**
     * {@code from} reaches out to {@code to}: accepts {@code to}'s standing offer of that kind if there is one, else
     * makes an offer of its own. {@code newId} names a party made by an acceptance.
     */
    public Outcome reach(Member from, Member to, Kind kind, long now, int partySize, Supplier<UUID> newId) {
        Optional<Offer> theirs = offers(now).stream()
                .filter(o -> o.kind() == kind && o.from().equals(to.character()) && o.to().equals(from.character())).findFirst();
        if (theirs.isPresent()) {
            offers.remove(theirs.get());
            return kind == Kind.PARTY ? joinParty(to, from, partySize, newId) : joinHouse(theirs.get().company(), from);
        }
        Optional<Company> mine = of(kind, from.character());
        if (kind == Kind.HOUSE) {
            if (mine.isEmpty()) return Outcome.NO_HOUSE;
            if (!mine.get().mayInvite(from.character())) return Outcome.NOT_YOURS;
        }
        if (mine.isPresent() && mine.get().has(to.character())) return Outcome.ALREADY;
        if (mine.isPresent() && !mine.get().room(partySize)) return Outcome.FULL;
        offers.removeIf(o -> o.kind() == kind && o.from().equals(from.character()) && o.to().equals(to.character()));
        offers.add(new Offer(from.character(), to.character(), kind, mine.map(Company::id).orElse(null), now + OFFER_MILLIS));
        return Outcome.OFFERED;
    }

    /** {@code joiner} accepts {@code host}'s party: the host's, or a new one the host leads. */
    private Outcome joinParty(Member host, Member joiner, int partySize, Supplier<UUID> newId) {
        Company party = partyOf(host.character()).orElse(null);
        if (party != null && party.has(joiner.character())) return Outcome.ALREADY;
        if (party != null && !party.room(partySize)) return Outcome.FULL;
        leave(joiner.character(), Kind.PARTY);
        if (party == null) {
            party = Company.party(newId.get(), host);
            companies.put(party.id(), party);
            parties.put(host.character(), party.id());
        }
        party.add(joiner, partySize);
        parties.put(joiner.character(), party.id());
        return Outcome.JOINED;
    }

    private Outcome joinHouse(UUID houseId, Member joiner) {
        Company house = houseId == null ? null : companies.get(houseId);
        if (house == null) return Outcome.NO_HOUSE;
        if (house.has(joiner.character())) return Outcome.ALREADY;
        leave(joiner.character(), Kind.HOUSE);
        house.add(joiner, Integer.MAX_VALUE);
        houses.put(joiner.character(), house.id());
        return Outcome.JOINED;
    }

    /** Founds a house led by {@code founder}, who must not be in one. Names are unique, ignoring case. */
    public Outcome found(UUID id, String name, Company.Banner banner, Member founder) {
        if (houses.containsKey(founder.character())) return Outcome.IN_A_HOUSE;
        if (named(name).isPresent()) return Outcome.NAME_TAKEN;
        Company house = Company.house(id, name, banner, founder);
        companies.put(id, house);
        houses.put(founder.character(), id);
        return Outcome.JOINED;
    }

    /** The house called {@code name}, ignoring case. */
    public Optional<Company> named(String name) {
        String key = name.strip().toLowerCase(Locale.ROOT);
        return companies.values().stream().filter(c -> c.kind() == Kind.HOUSE && c.name().toLowerCase(Locale.ROOT).equals(key)).findFirst();
    }

    /** A character leaves its party or house; a company that ends with it is dissolved. Returns the company left. */
    public Optional<Company> leave(UUID character, Kind kind) {
        Map<UUID, UUID> index = kind == Kind.PARTY ? parties : houses;
        Optional<Company> c = of(index, character);
        if (c.isEmpty()) return Optional.empty();
        c.get().remove(character);
        index.remove(character);
        if (c.get().ended()) dissolve(c.get());
        return c;
    }

    /** {@code by} puts {@code target} out of their shared company of that kind, rank allowing. */
    public boolean expel(UUID by, UUID target, Kind kind) {
        Optional<Company> c = of(kind, by);
        if (c.isEmpty() || !c.get().mayExpel(by, target)) return false;
        leave(target, kind);
        return true;
    }

    /** The leader ends their house: every member is out. */
    public boolean disband(UUID by) {
        Optional<Company> c = houseOf(by);
        if (c.isEmpty() || c.get().leader().map(l -> !l.character().equals(by)).orElse(true)) return false;
        dissolve(c.get());
        return true;
    }

    private void dissolve(Company c) {
        companies.remove(c.id());
        Map<UUID, UUID> index = c.kind() == Kind.PARTY ? parties : houses;
        index.values().removeIf(c.id()::equals);
        offers.removeIf(o -> c.id().equals(o.company()));
    }

    /** Puts a saved company back, with its members indexed: for loading only. */
    public void restore(Company c) {
        if (c.ended() && c.kind() == Kind.PARTY) return;
        companies.put(c.id(), c);
        Map<UUID, UUID> index = c.kind() == Kind.PARTY ? parties : houses;
        for (Member m : c.members()) index.put(m.character(), c.id());
    }
}
