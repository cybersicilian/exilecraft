package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Casts an authored beat's roles from the ledger, around the house whose line it is (#2111). A pick names what to look
 * for, and of several the nearest to the house's seat (by hops, then id) is taken; a role's picks are tried in order,
 * and none takes a part already cast in the same beat. The picks:
 * <ul>
 * <li>{@code patron}, {@code ruler}: the crisis's patron; the house's living ruler.</li>
 * <li>{@code seat}, {@code home}: the house's seat land; its seat town.</li>
 * <li>{@code town}: the realm's most peopled town besides the seat; {@code march}: the same among towns on a land
 * that borders another realm.</li>
 * <li>{@code rival}: the ruler of a house that holds a grudge with this one, or is at war with it;
 * {@code neighbour}: the ruler of the nearest other living house; {@code cadet}: a living member of another house who
 * is not its ruler (a Vigil cell's member passes as one of them, #2119).</li>
 * <li>{@code foe}: the most peopled town of a rival's realm, else of the nearest other house's (the Muster's mark,
 * #2117).</li>
 * <li>{@code site:KIND}: a standing site of that {@link Site.Kind}; {@code ruin}: a fallen site of any kind.</li>
 * <li>{@code heirloom}: an artifact the house holds, else one lost in a land; {@code beast}: a living beast.</li>
 * <li>{@code ring:N}: a land in ring N; {@code far}: a land in the outermost ring.</li>
 * </ul>
 */
final class OrderCast {
    private final StoryWorld w;
    private final HouseId house;
    private final Ref patron;
    private final LandId seat;
    private final Set<Ref> taken = new HashSet<>();

    OrderCast(StoryWorld w, HouseId house, Ref patron) {
        this.w = w;
        this.house = house;
        this.patron = patron;
        this.seat = w.home(house);
    }

    /** The first of the picks that finds a part not cast yet in this beat. */
    Optional<Ref> cast(List<String> picks) {
        for (String p : picks) {
            Optional<Ref> r = pick(p);
            if (r.isPresent()) {
                taken.add(r.get());
                return r;
            }
        }
        return Optional.empty();
    }

    private Optional<Ref> pick(String p) {
        String[] k = p.split(":", 2);
        return switch (k[0]) {
            case "patron" -> free(Stream.of(patron));
            case "ruler" -> free(w.ruler(house).map(x -> (Ref) Ref.of(x.id())).stream());
            case "seat" -> free(w.at(house).map(x -> (Ref) x).stream());
            case "home" -> free(w.seatTown(house).map(t -> (Ref) Ref.of(t.id())).stream());
            case "town" -> town(t -> true);
            case "march" -> town(this::bordersAnother);
            case "rival" -> nearest(rivals().flatMap(h -> w.ruler(h).stream()), x -> w.home(x.house()),
                    x -> Ref.of(x.id()));
            case "neighbour" -> nearest(w.s.houses().stream().filter(House::living).filter(h -> !h.player())
                            .map(House::id).filter(h -> !h.equals(house)).flatMap(h -> w.ruler(h).stream()),
                    x -> w.home(x.house()), x -> Ref.of(x.id()));
            case "cadet" -> nearest(w.s.people().stream().filter(Person::alive).filter(x -> !x.house().equals(house))
                            .filter(x -> w.living(x.house()))
                            .filter(x -> w.ruler(x.house()).map(r -> !r.id().equals(x.id())).orElse(true)),
                    x -> w.home(x.house()), x -> Ref.of(x.id()));
            case "foe" -> foe();
            case "site" -> {
                Site.Kind kind = Site.Kind.valueOf(k[1].toUpperCase(Locale.ROOT));
                yield nearest(w.s.sites().stream().filter(s -> s.kind() == kind && s.standing()), Site::land,
                        s -> Ref.of(s.id()));
            }
            case "ruin" -> nearest(w.s.sites().stream().filter(s -> !s.standing()), Site::land, s -> Ref.of(s.id()));
            case "heirloom" -> free(w.s.artifacts().stream().filter(a -> a.holder().equals(Optional.of(house)))
                    .map(a -> (Ref) Ref.of(a.id())))
                    .or(() -> nearest(w.s.artifacts().stream().filter(a -> a.lostAt().isPresent()),
                            a -> a.lostAt().orElseThrow(), a -> Ref.of(a.id())));
            case "beast" -> nearest(w.s.beasts().stream().filter(b -> b.alive()), b -> b.land(), b -> Ref.of(b.id()));
            case "ring" -> lands(l -> l.ring() == Integer.parseInt(k[1]));
            case "far" -> {
                int far = w.w.lands().stream().mapToInt(Land::ring).max().orElse(0);
                yield lands(l -> l.ring() == far);
            }
            default -> throw new IllegalArgumentException("no such pick: " + p);
        };
    }

    private Optional<Ref> free(Stream<Ref> refs) {
        return refs.filter(r -> !taken.contains(r)).findFirst();
    }

    private <T> Optional<Ref> nearest(Stream<T> all, Function<T, LandId> land, Function<T, Ref> ref) {
        return all.map(x -> new Near(ref.apply(x), w.ix.geo.hops(seat, land.apply(x))))
                .filter(n -> !taken.contains(n.ref()))
                .min(Comparator.comparingInt(Near::hops).thenComparing(Near::ref)).map(Near::ref);
    }

    private record Near(Ref ref, int hops) {
    }

    private Optional<Ref> town(Predicate<TownView> ok) {
        Optional<TownView> seatTown = w.seatTown(house);
        return w.realm(house).stream().flatMap(r -> w.ix.townsUnder(r).stream())
                .filter(t -> seatTown.map(s -> !s.id().equals(t.id())).orElse(true)).filter(ok)
                .map(t -> new Near(Ref.of(t.id()), -t.population())).filter(n -> !taken.contains(n.ref()))
                .min(Comparator.comparingInt(Near::hops).thenComparing(Near::ref)).map(Near::ref);
    }

    /** The most peopled town not yet cast in the realm of the nearest rival with towns, else of the nearest house's. */
    private Optional<Ref> foe() {
        Comparator<HouseId> near = Comparator.<HouseId>comparingInt(h -> w.ix.geo.hops(seat, w.home(h)))
                .thenComparingInt(HouseId::v);
        List<HouseId> rivals = rivals().sorted(near).toList();
        List<HouseId> others = w.s.houses().stream().filter(House::living).filter(h -> !h.player()).map(House::id)
                .filter(h -> !h.equals(house) && !rivals.contains(h)).sorted(near).toList();
        return Stream.concat(rivals.stream(), others.stream())
                .map(h -> w.realm(h).stream().flatMap(r -> w.ix.townsUnder(r).stream())
                        .sorted(Comparator.comparingInt(TownView::population).reversed()
                                .thenComparing(t -> t.id().v()))
                        .map(t -> (Ref) Ref.of(t.id())).filter(r -> !taken.contains(r)).findFirst())
                .flatMap(Optional::stream).findFirst();
    }

    private boolean bordersAnother(TownView t) {
        return w.w.lands().stream().filter(l -> w.ix.geo.adjacent(t.land(), l.id()))
                .anyMatch(l -> w.ix.realmHouse(l.id()).filter(h -> !h.equals(house)).isPresent());
    }

    private Optional<Ref> lands(Predicate<Land> ok) {
        return nearest(w.w.lands().stream().filter(ok), Land::id, l -> Ref.of(l.id()));
    }

    /** Houses with a grudge either way with this one, or at war with it, that still have a living ruler. */
    private Stream<HouseId> rivals() {
        Stream<HouseId> grudges = w.wrongs().stream()
                .filter(g -> g.holder().equals(house) || g.against().equals(house))
                .map((Grudge g) -> g.holder().equals(house) ? g.against() : g.holder());
        Stream<HouseId> wars = w.s.wars().stream().flatMap((War x) -> {
            List<HouseId> a = Stream.concat(Stream.of(x.attacker()), x.alliesA().stream()).toList();
            List<HouseId> d = Stream.concat(Stream.of(x.defender()), x.alliesD().stream()).toList();
            return a.contains(house) ? d.stream() : d.contains(house) ? a.stream() : Stream.empty();
        });
        return Stream.concat(grudges, wars).filter(h -> !h.equals(house)).distinct()
                .filter(h -> w.ruler(h).map(Person::alive).orElse(false));
    }
}
