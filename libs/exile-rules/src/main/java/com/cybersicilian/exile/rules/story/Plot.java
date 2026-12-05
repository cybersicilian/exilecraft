package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.story.Objective.Carry;
import com.cybersicilian.exile.rules.story.Reward.Title;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A questline being built from a lead: objectives, deeds and rewards made from its cast, so every one names a ledger
 * fact. {@link Arcs} fills the setup, complication and endings; the shape adds the reversal.
 */
final class Plot {
    final Lead lead;
    final StoryWorld w;
    final Tenor tenor;
    final String base;
    final List<Objective> setup = new ArrayList<>();
    final List<Objective> complication = new ArrayList<>();
    final List<Objective> reversal = new ArrayList<>();
    final List<Ending> endings = new ArrayList<>();

    Plot(Lead lead, Tenor tenor, StoryWorld w) {
        this.lead = lead;
        this.tenor = tenor;
        this.w = w;
        this.base = "story." + lead.archetype().name().toLowerCase(Locale.ROOT);
    }

    /** True when the tenor is one of these: a road only they open. */
    boolean asks(Tenor... any) { return Arrays.asList(any).contains(tenor); }

    Ref r(Role role) {
        return lead.role(role).orElseThrow(() -> new IllegalStateException(lead.subject() + " casts no " + role));
    }

    boolean has(Role role) { return lead.has(role); }

    Optional<Ref.LandRef> at(Ref x) { return w.landOf(x).map(l -> Ref.of(l)); }

    /** The house of a person role, or the role itself if it names a house. */
    Ref.HouseRef house(Role role) {
        return switch (r(role)) {
            case Ref.PersonRef p -> Ref.of(w.houseOf(p.id()).orElseThrow());
            case Ref.HouseRef h -> h;
            default -> throw new IllegalStateException(role + " is not a person or house in " + lead.subject());
        };
    }

    private Objective on(Verb v, Role role) {
        Ref x = r(role);
        return Objective.of(v, x, at(x));
    }

    Objective talk(Role who) { return on(Verb.TALK, who); }

    Objective find(Role who) { return on(Verb.FIND, who); }

    Objective slay(Role who) { return on(Verb.SLAY, who); }

    Objective reach(Role place) { return on(Verb.REACH, place); }

    Objective read(Role place) { return on(Verb.READ, place); }

    Objective recover(Role prize) { return on(Verb.RECOVER, prize); }

    Objective defend(Role town) { return on(Verb.DEFEND, town); }

    Objective take(Role prize) { return on(Verb.TAKE, prize); }

    /** Lift a proof (letters, a roll, a seal) from where it is kept. */
    Objective takeProof(Role place) { return on(Verb.TAKE, place).carrying(Carry.PROOF); }

    Objective deliver(Role to, Carry c) { return on(Verb.DELIVER, to).carrying(c); }

    Objective deliver(Role to, Carry c, Role what) { return on(Verb.DELIVER, to).carrying(c, r(what)); }

    Objective escort(Role town, Carry c) { return on(Verb.ESCORT, town).carrying(c); }

    Objective escort(Role town, Role who) { return on(Verb.ESCORT, town).carrying(Carry.PERSON, r(who)); }

    Reward gain(Role who) { return Reward.gain(house(who)); }

    Reward loss(Role who) { return Reward.loss(house(who)); }

    /** A title of a house, or Reeve of a town. */
    Reward title(Title.Rank rank, Role of) {
        return Reward.title(rank, r(of) instanceof Ref.TownRef t ? t : house(of));
    }

    Reward heirloom(Role prize) { return new Reward.Heirloom((Ref.ArtifactRef) r(prize)); }

    Reward place(Role land) { return new Reward.Place((Ref.LandRef) r(land)); }

    /** Coin from the treasury of a town role, if the lead cast one. */
    Optional<Reward> coin(Role town) {
        return lead.role(town).filter(t -> t instanceof Ref.TownRef).map(t -> new Reward.Coin((Ref.TownRef) t));
    }

    /** Coin from the treasury of a person role's seat town. */
    Optional<Reward> coinOf(Role who) {
        return w.seatTown(house(who).id()).map(t -> new Reward.Coin(Ref.of(t.id())));
    }

    static Deed deed(Deed.Kind k, Ref subject) { return Deed.of(k, subject); }

    static Deed deed(Deed.Kind k, Ref subject, Ref object) { return Deed.of(k, subject, object); }

    static List<Reward> pay(Optional<Reward> extra, Reward... rs) {
        List<Reward> l = new ArrayList<>(Arrays.asList(rs));
        extra.ifPresent(l::add);
        return l;
    }

    void end(String name, List<Objective> objectives, List<Deed> deeds, List<Reward> rewards) {
        endings.add(Ending.of(base + ".end." + name, objectives, deeds, rewards));
    }
}
