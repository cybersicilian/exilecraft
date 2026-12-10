package com.cybersicilian.exile.rules.realm.event;

import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.BeastId;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.GrudgeId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.PendingSiege;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.model.War;

import java.util.List;
import java.util.Optional;

/**
 * Every change the world turn makes to {@code RealmState} is one of these, so {@code Apply.fold} rebuilds the next
 * state from the events alone. Opinion, heat and lineage drift ride in one quiet {@link Drifted} per step (salience
 * 0, never told), which keeps the fold exact without making drift noisy. {@link HouseRaised} (a reeve's family takes
 * a masterless seat) is the one kind beyond the spec's list.
 *
 * <p>Money: {@link TitheMoved}, {@link SiegeSettled} loot and {@link PeaceMade} tribute name a copper amount that is
 * a ceiling. The core prices each from what the paying town has left this season (its frozen treasury less earlier
 * draws), so a season's draws never sum past the treasury it was given. The glue moves each atomically as
 * {@code min(amount, balance)} and credits only what it debited, so coins are never made.
 */
public sealed interface RealmEvent {
    Head head();

    default long id() { return head().id(); }

    default int turn() { return head().turn(); }

    default LandId where() { return head().where(); }

    default List<Long> figures() { return head().figures(); }

    default int salience() { return head().salience(); }

    default ChronicleKey key() { return ChronicleKey.of(this); }

    /** This event as a cause of later ones. */
    default Cause cause() { return new Cause(id(), turn()); }

    enum Death { AGE, PLAGUE, STARFALL, WAR, FLOOD, BEAST, MURDER }

    enum Outcome { HELD, SACKED, TAKEN, RAZED }

    enum Side { ATTACKER, DEFENDER, NONE }

    enum Term { CEDE, TRIBUTE, MARRIAGE, ARTIFACT, WHITE }

    enum Why { CEDED, LIEGE_TOOK, ESCHEAT, ELECTED, GRANTED }

    /** What an heirloom was commissioned to mark. */
    enum Occasion { CORONATION, VICTORY, WEDDING, FOUNDING }

    /** How an heirloom left its house: a peace term, a sack, its house's end, a mishap (fire, flood, a wreck), or a
     * thief's plot. */
    enum Loss { SURRENDERED, PLUNDERED, EXTINCTION, MISHAP, STOLEN }

    record HoldingDrift(HoldingId id, int opinion, int lowSeasons, int outgrowSeasons) {}

    record HeatDrift(GrudgeId id, int heat) {}

    /** Up to {@code copper} moves from {@code fromTown} to {@code toTown}; see the money note above. */
    record TitheMoved(Head head, HoldingId from, HoldingId to, TownId fromTown, TownId toTown, long copper) implements RealmEvent {}

    record PersonBorn(Head head, Person person) implements RealmEvent {}

    record PersonDied(Head head, PersonId person, Death death) implements RealmEvent {}

    record Married(Head head, PersonId a, PersonId b) implements RealmEvent {}

    record HeirSucceeded(Head head, HoldingId holding, Optional<PersonId> from, HouseId fromHouse, PersonId heir,
                         HouseId heirHouse, int legitimacy, boolean viaMarriage, boolean houseHead) implements RealmEvent {}

    record TitleSplit(Head head, HoldingId holding, PersonId heir, HoldingId liege, int opinion, int rate) implements RealmEvent {}

    record Contested(Head head, HoldingId holding, HouseId claimant, PersonId heir) implements RealmEvent {}

    record ClaimGained(Head head, Claim claim) implements RealmEvent {}

    record ClaimLapsed(Head head, HouseId house, HoldingId on, Claim.Kind kind) implements RealmEvent {}

    record GrudgeSworn(Head head, Grudge grudge) implements RealmEvent {}

    record GrudgeSettled(Head head, GrudgeId grudge) implements RealmEvent {}

    record GrudgeFaded(Head head, GrudgeId grudge) implements RealmEvent {}

    record FactionFormed(Head head, HoldingId liege, List<HoldingId> members, Grudge.Tag tag, int power) implements RealmEvent {}

    record DemandGranted(Head head, HoldingId liege, List<HoldingId> members) implements RealmEvent {}

    record DemandRefused(Head head, HoldingId liege, List<HoldingId> members) implements RealmEvent {}

    record Revolted(Head head, HoldingId rebel, HoldingId oldLiege, Optional<HoldingId> newLiege, int rate) implements RealmEvent {}

    record SworeFealty(Head head, HoldingId vassal, HoldingId liege, int opinion, int rate) implements RealmEvent {}

    record PactMade(Head head, Pact pact) implements RealmEvent {}

    record PactBroken(Head head, HouseId breaker, HouseId other, Pact.Kind kind) implements RealmEvent {}

    record WarDeclared(Head head, War war) implements RealmEvent {}

    record SiegeRaised(Head head, PendingSiege siege) implements RealmEvent {}

    /** {@code score} is the war's score after this siege; up to {@code lootCopper} moves from the town to
     * {@code lootTo}. */
    record SiegeSettled(Head head, WarId war, TownId town, Outcome outcome, long lootCopper, Optional<TownId> lootTo,
                        int dead, int score, Optional<PersonId> victor) implements RealmEvent {}

    /** Up to {@code tributeCopper} moves from {@code tributeFrom} to {@code tributeTo}; see the money note above. */
    record PeaceMade(Head head, WarId war, War.Casus casus, Side winner, List<Term> terms, long tributeCopper,
                     Optional<TownId> tributeFrom, Optional<TownId> tributeTo, int truceUntil) implements RealmEvent {}

    record Witnessed(Head head, WarId war, HouseId witness) implements RealmEvent {}

    record HoldingChangedHands(Head head, HoldingId holding, Optional<PersonId> holder, Optional<HoldingId> liege,
                               int opinion, int rate, int legitimacy, Why why) implements RealmEvent {}

    /** Creates a title (no {@code from}) or takes it from its holder; {@code rehomed} holdings swear to it. */
    record Usurped(Head head, Holding title, Optional<PersonId> from, List<HoldingId> rehomed) implements RealmEvent {}

    record Elevated(Head head, HoldingId holding, Optional<Holding> created) implements RealmEvent {}

    record Dissolved(Head head, HoldingId holding) implements RealmEvent {}

    record HamletFounded(Head head, LandId land, int site, Holding barony) implements RealmEvent {}

    /** An heirloom commissioned for an occasion; with the world seed it is all {@code calc.Heirlooms} needs. */
    record ArtifactMade(Head head, Artifact artifact, Occasion occasion) implements RealmEvent {}

    record ArtifactMoved(Head head, ArtifactId artifact, Optional<HouseId> to, Optional<LandId> lostAt,
                         Loss how) implements RealmEvent {}

    record EpithetEarned(Head head, PersonId person, String epithet) implements RealmEvent {}

    record HouseEnded(Head head, HouseId house) implements RealmEvent {}

    record HouseRaised(Head head, House house, Person founder) implements RealmEvent {}

    /** A place the history leaves: a hamlet's site, its mine, a battlefield, a crypt, a tower. Quiet when the event
     * that caused it is told (a founding, a death), told when the site is the deed itself (a tower raised). */
    record SiteMade(Head head, Site site) implements RealmEvent {}

    record SiteFell(Head head, SiteId site, Site.How how) implements RealmEvent {}

    /** A people gives a site its own name (a town taken by another people). */
    record SiteRenamed(Head head, SiteId site, Site.Name name) implements RealmEvent {}

    /** A beast wakes at its lair (the head names it; the lair is made by this event). */
    record BeastWoke(Head head, Beast beast) implements RealmEvent {}

    /** A beast falls on a town: {@code dead} of its people, the town razed when it was a hamlet left too few to stand,
     * the house that held it {@code wronged}, and its people name the beast when it had no name. */
    record BeastRaided(Head head, BeastId beast, TownId town, Optional<HouseId> wronged, int dead, boolean razed,
                       Optional<CultureId> named) implements RealmEvent {}

    /** A hero of a wronged house kills a beast at its lair. */
    record BeastSlain(Head head, BeastId beast, PersonId hero) implements RealmEvent {}

    /** A figure begins a plot (R1b, #1697). Secret: never told; the director and the play side read it. */
    record PlotHatched(Head head, Plot plot) implements RealmEvent {}

    /** The sign that comes before a strike on a player's house, a season ahead at least (Ian, 2026-12-01). */
    record PlotSigned(Head head, PlotId plot, Plot.Sign sign) implements RealmEvent {}

    /** A plot strikes. On a figure it is done here (a {@code PersonDied} by murder or an {@code ArtifactMoved} by
     * theft follows, citing it); on a player's house the play side stages it. */
    record PlotStruck(Head head, PlotId plot) implements RealmEvent {}

    /** A plot comes to light, before its strike or after: the plot is over and the wronged house swears a grudge. */
    record PlotFound(Head head, PlotId plot, Plot.Exposure how) implements RealmEvent {}

    /** A plot no one will carry on: its plotter died, its victim died another way, its prize moved on. */
    record PlotAbandoned(Head head, PlotId plot) implements RealmEvent {}

    record Drifted(Head head, List<HoldingDrift> holdings, List<HeatDrift> heats, List<PersonId> folded) implements RealmEvent {}

    // --- players in the records (step COURT, docs/plans/ck3-layer.md) ---

    /** A players' company (or a character alone) gets its house in the records. */
    record CompanyRaised(Head head, House house, String company) implements RealmEvent {}

    /** A player's character takes their place in the records, as a person of their company's house. */
    record PlayerSeated(Head head, Seat seat, Person person) implements RealmEvent {}

    /** A seated character moves to another company's house (joined a house, left one, or it disbanded). */
    record HouseJoined(Head head, PersonId person, HouseId from, HouseId to) implements RealmEvent {}

    /** A players' house makes a free barony of the wild land its seat town stands on. */
    record Chartered(Head head, Holding barony) implements RealmEvent {}

    /**
     * A character left the game (deleted, or gone from every company the game reports): the seat retires and the
     * person leaves the records as the dead do, without a death to tell (#2317). Their titles pass by their house's law
     * in the same season (a {@code HeirSucceeded} before this), else by their people's law the next.
     */
    record SeatRetired(Head head, Seat seat) implements RealmEvent {}
}
