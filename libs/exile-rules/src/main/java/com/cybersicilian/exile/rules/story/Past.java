package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Ledger-backed candidates for a newcomer's origin, what befell it during their lifetime, and the trait lean,
 * lasting memory weight, and personal tie that backstory brings (#1721).
 */
public final class Past {
    private Past() {}

    public enum OriginKind {
        STANDING_TOWN,
        BURNED_HAMLET,
        FALLEN_HALL,
        BEAST_RUIN
    }

    public enum BefellKind {
        SACK("homesick", -3),
        BATTLE("watchful", -3),
        BEAST_RAID("watchful", -3),
        PLAGUE("solitary", -3),
        WEDDING("gregarious", 3),
        LORD_SERVED("house_proud", 3);

        private final String traitLean;
        private final int memoryWeight;

        BefellKind(String traitLean, int memoryWeight) {
            this.traitLean = traitLean;
            this.memoryWeight = memoryWeight;
        }

        public String traitLean() {
            return traitLean;
        }

        public int memoryWeight() {
            return memoryWeight;
        }
    }

    public enum TieKind {
        WRONGED_BY_HOUSE,
        KIN_IN_TOWN,
        SITE_TO_TELL
    }

    /**
     * Two ledger-backed facts (origin site creation + an event there during the person's lifetime) plus
     * their classified origin kind, event kind, and tie.
     */
    public record Facts(
            SiteId origin,
            OriginKind originKind,
            long originEvent,
            BefellKind befell,
            long experienceEvent,
            TieKind tieKind,
            Optional<HouseId> wrongedByHouse,
            Optional<SiteId> tiedSite) {

        /** Backwards-compatible three-argument constructor. */
        public Facts(SiteId origin, long originEvent, long experienceEvent) {
            this(origin, OriginKind.STANDING_TOWN, originEvent, BefellKind.BATTLE, experienceEvent,
                    TieKind.KIN_IN_TOWN, Optional.empty(), Optional.of(origin));
        }

        /** Formats a first-person spoken line referencing the origin and what happened. */
        public String line(String originName, String detail) {
            String place = (originName == null || originName.isBlank()) ? "my old town" : originName;
            String extra = detail == null ? "" : detail.trim();
            return switch (befell) {
                case SACK -> extra.isEmpty()
                        ? "Came from " + place + " after the smoke cleared."
                        : "Came from " + place + ", after " + extra + " put it to the torch.";
                case BATTLE -> extra.isEmpty()
                        ? "Remember the fighting outside " + place + "."
                        : "Still hear the steel outside " + place + " under " + extra + ".";
                case BEAST_RAID -> "A beast tore through " + place + ". I left that road behind.";
                case PLAGUE -> "Lost kin to the sickness in " + place + ".";
                case WEDDING -> "There was dancing in " + place + " the summer I was young.";
                case LORD_SERVED -> extra.isEmpty()
                        ? "Served a house in " + place + " before taking the road."
                        : "Served " + extra + " in " + place + " before taking the road.";
            };
        }
    }

    /** Converts Legends' grown seen days into historical years for picking past events during life. */
    public static int ageYears(int seenDaysGrown) {
        return 20 + Math.max(0, seenDaysGrown) / 4;
    }

    public static OriginKind classifyOrigin(Site site) {
        return site.fell()
                .map(f -> switch (f.how()) {
                    case RAVAGED -> OriginKind.BEAST_RUIN;
                    case RAZED -> site.kind() == Site.Kind.SEAT ? OriginKind.FALLEN_HALL : OriginKind.BURNED_HAMLET;
                    default -> OriginKind.FALLEN_HALL;
                })
                .orElse(OriginKind.STANDING_TOWN);
    }

    public static Optional<BefellKind> classifyBefell(RealmEvent e) {
        if (e instanceof RealmEvent.SiegeSettled siege) {
            return Optional.of(switch (siege.outcome()) {
                case SACKED, RAZED -> BefellKind.SACK;
                case HELD, TAKEN -> BefellKind.BATTLE;
            });
        }
        if (e instanceof RealmEvent.SiteFell fall) {
            return Optional.of(fall.how() == Site.How.RAVAGED ? BefellKind.BEAST_RAID : BefellKind.SACK);
        }
        if (e instanceof RealmEvent.BeastRaided) {
            return Optional.of(BefellKind.BEAST_RAID);
        }
        if (e instanceof RealmEvent.PersonDied died && died.death() == RealmEvent.Death.PLAGUE) {
            return Optional.of(BefellKind.PLAGUE);
        }
        if (e instanceof RealmEvent.Married) {
            return Optional.of(BefellKind.WEDDING);
        }
        if (e instanceof RealmEvent.HouseRaised || e instanceof RealmEvent.HeirSucceeded) {
            return Optional.of(BefellKind.LORD_SERVED);
        }
        return Optional.empty();
    }

    /** A nearby settlement of the person's people, with an event at that precise site during their lifetime. */
    public static Optional<Facts> pick(StoryWorld world, LandId home, CultureId people, int ageYears, Random random) {
        if (ageYears < 0 || world.land(home).isEmpty()) return Optional.empty();
        long birth = (long) world.turn() - (long) ageYears * StoryWorld.TURNS_A_YEAR;
        List<LandId> nearby = new java.util.ArrayList<>(world.land(home).orElseThrow().neighbours());
        nearby.add(home);
        List<Facts> candidates = new java.util.ArrayList<>();
        for (Site s : world.s.sites()) {
            if (!s.settlement() || !nearby.contains(s.land()) || !s.builder().equals(people)) continue;
            if (s.made().turn() > birth || s.fell().map(f -> f.by().turn() < birth).orElse(false)) continue;
            if (world.event(s.made().eventId()).isEmpty()) continue;
            OriginKind originKind = classifyOrigin(s);
            long maxTurn = s.fell().map(f -> (long) f.by().turn()).orElse((long) world.turn());
            for (RealmEvent e : world.history()) {
                if (e.turn() < birth || e.turn() > world.turn() || e.turn() > maxTurn) continue;
                if (!atSite(e, s)) continue;
                Optional<BefellKind> befell = classifyBefell(e);
                if (befell.isEmpty()) continue;
                Optional<HouseId> wronged = Optional.empty();
                if (e instanceof RealmEvent.SiegeSettled siege
                        && (siege.outcome() == RealmEvent.Outcome.SACKED
                        || siege.outcome() == RealmEvent.Outcome.RAZED
                        || siege.outcome() == RealmEvent.Outcome.TAKEN)) {
                    Optional<War> war = world.war(siege.war().v());
                    if (war.isPresent() && s.house().map(h -> !h.equals(war.get().attacker())).orElse(true)) {
                        wronged = Optional.of(war.get().attacker());
                    }
                }
                TieKind tieKind = wronged.isPresent() ? TieKind.WRONGED_BY_HOUSE
                        : originKind == OriginKind.STANDING_TOWN ? TieKind.KIN_IN_TOWN : TieKind.SITE_TO_TELL;
                candidates.add(new Facts(
                        s.id(), originKind, s.made().eventId(), befell.get(), e.id(),
                        tieKind, wronged, Optional.of(s.id())));
            }
        }
        return candidates.isEmpty() ? Optional.empty() : Optional.of(candidates.get(random.nextInt(candidates.size())));
    }

    /** Fallback picker from persisted {@link Site} and {@link SiteAccount} records when full event history isn't loaded. */
    public static Optional<Facts> pickFromAccounts(List<Site> sites, List<SiteAccount> accounts, LandId home, Random random) {
        List<Site> pool = sites.stream()
                .filter(Site::settlement)
                .filter(s -> home.equals(LandId.NONE) || s.land().equals(home))
                .toList();
        if (pool.isEmpty()) {
            pool = sites.stream().filter(Site::settlement).toList();
        }
        if (pool.isEmpty()) return Optional.empty();
        Site origin = pool.get(random.nextInt(pool.size()));
        OriginKind originKind = classifyOrigin(origin);
        BefellKind befell = switch (originKind) {
            case BURNED_HAMLET -> BefellKind.SACK;
            case BEAST_RUIN -> BefellKind.BEAST_RAID;
            case FALLEN_HALL -> BefellKind.BATTLE;
            case STANDING_TOWN -> accounts.stream()
                    .filter(a -> a.site() == origin.id().v())
                    .findFirst()
                    .map(a -> a.house().isPresent() ? BefellKind.LORD_SERVED : BefellKind.WEDDING)
                    .orElse(BefellKind.WEDDING);
        };
        TieKind tieKind = originKind == OriginKind.STANDING_TOWN ? TieKind.KIN_IN_TOWN : TieKind.SITE_TO_TELL;
        return Optional.of(new Facts(
                origin.id(), originKind, origin.made().eventId(), befell, origin.made().eventId(),
                tieKind, Optional.empty(), Optional.of(origin.id())));
    }

    private static boolean atSite(RealmEvent e, Site site) {
        // Some SiteFell events name their site in the payload without setting Head.site.
        return e.head().site().filter(site.id()::equals).isPresent()
                || e instanceof RealmEvent.SiteFell fall && fall.site().equals(site.id());
    }
}
