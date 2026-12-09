package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.story.Reward.Title.Rank;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Order lines: Skyrim's faction questlines on the R8 titles. A house's line is service that climbs its titles (Friend
 * of the realm, Warden of its roads) and then the house's own crisis, the questline the director already chose for it.
 * Its endings are the crisis's, so the line ends in the house's real history.
 *
 * <p>A core faction's line ({@link #line}, #2111) is its authored beats in band order with the crisis in the middle.
 * When beats follow the crisis, the crisis's endings become the choice its last step ends in, and the last beat's
 * choice is how the line ends.
 */
final class Orders {
    private Orders() {
    }

    static Questline wrap(Questline crisis, StoryWorld w) {
        Ref patron = crisis.role(Role.PATRON).orElseThrow();
        HouseId h = w.houseOf(((Ref.PersonRef) patron).id()).orElseThrow();
        Ref.HouseRef house = Ref.of(h);
        String base = "story.order_line";
        List<Undertaking> u = new ArrayList<>();
        List<Objective> friend = new ArrayList<>();
        w.at(h).ifPresent(l -> friend.add(Objective.of(Verb.REACH, l, Optional.of(l))));
        friend.add(Objective.of(Verb.TALK, patron, w.landOf(patron).map(l -> Ref.of(l))));
        u.add(Undertaking.of(Beat.SERVICE, base + ".friend", friend, List.of(Reward.title(Rank.FRIEND, house))));
        w.seatTown(h).ifPresent(t -> u.add(Undertaking.of(Beat.SERVICE, base + ".warden",
                List.of(Objective.of(Verb.DEFEND, Ref.of(t.id()), w.at(t.land()))),
                List.of(Reward.title(Rank.WARDEN, house)))));
        u.addAll(crisis.undertakings());
        return new Questline("order:" + crisis.id(), Archetype.ORDER_LINE, Optional.of(crisis.archetype()),
                crisis.shape(), crisis.hook(), crisis.band(), crisis.cast(), u, crisis.endings(), crisis.telling(),
                base + "." + crisis.archetype().name().toLowerCase(Locale.ROOT));
    }

    /**
     * A core faction's line around a crisis whose patron is of the faction's house: every beat cast from the ledger
     * and the whole line checked. Empty, with the reasons added to {@code rejected}, when a role finds no one or a
     * check fails.
     */
    static Optional<Questline> line(OrderBeats beats, Questline crisis, StoryWorld w, List<String> rejected) {
        String id = "order:" + beats.faction() + ":" + crisis.id();
        Ref patron = crisis.role(Role.PATRON).orElseThrow();
        HouseId h = w.houseOf(((Ref.PersonRef) patron).id()).orElseThrow();
        List<String> unmet = new ArrayList<>();
        List<Undertaking> before = new ArrayList<>();
        List<Undertaking> after = new ArrayList<>();
        int low = crisis.band().low();
        int high = crisis.band().high();
        for (OrderBeats.Spec s : beats.beats()) {
            Optional<Undertaking> u = beat(beats, s, h, patron, w, unmet);
            if (u.isEmpty()) continue;
            (s.band() < beats.crisisBand() ? before : after).add(u.get());
            low = Math.min(low, OrderBeats.BANDS.get(s.band() - 1).low());
            high = Math.max(high, OrderBeats.BANDS.get(s.band() - 1).high());
        }
        if (!unmet.isEmpty()) {
            rejected.add(id + ": " + String.join("; ", unmet));
            return Optional.empty();
        }
        List<Undertaking> u = new ArrayList<>(before);
        List<Undertaking> mid = new ArrayList<>(crisis.undertakings());
        List<Ending> endings = crisis.endings();
        if (!after.isEmpty()) {
            mid.set(mid.size() - 1, mid.get(mid.size() - 1).choosing(crisis.endings()));
            Undertaking last = after.get(after.size() - 1);
            endings = last.choice();
            after.set(after.size() - 1, last.choosing(List.of()));
        }
        u.addAll(mid);
        u.addAll(after);
        Questline q = Variety.moved(new Questline(id, Archetype.ORDER_LINE, Optional.of(crisis.archetype()),
                crisis.shape(), crisis.hook(), new ActBand(low, high), crisis.cast(), u, endings, crisis.telling(),
                "story.order." + beats.faction()));
        List<String> bad = Checks.check(q, w);
        if (!bad.isEmpty()) {
            rejected.add(id + ": " + String.join("; ", bad));
            return Optional.empty();
        }
        return Optional.of(q);
    }

    /** One beat cast on this world: its roles, steps, rewards and choice. */
    private static Optional<Undertaking> beat(OrderBeats beats, OrderBeats.Spec s, HouseId h, Ref patron,
                                              StoryWorld w, List<String> unmet) {
        OrderCast cast = new OrderCast(w, h, patron);
        Map<Role, Ref> parts = new EnumMap<>(Role.class);
        parts.put(Role.PATRON, patron);
        w.seatTown(h).ifPresent(t -> parts.put(Role.HOME, Ref.of(t.id())));
        s.cast().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            Optional<Ref> r = cast.cast(e.getValue());
            if (r.isPresent()) parts.put(e.getKey(), r.get());
            else unmet.add(s.key() + ": no " + e.getKey() + " from " + e.getValue());
        });
        Ref.HouseRef house = Ref.of(h);
        String key = beats.key(s.key());
        try {
            List<Ending> choice = new ArrayList<>();
            for (OrderBeats.End e : s.choice()) {
                choice.add(Ending.of(key + "." + e.key(), steps(e.steps(), parts, w),
                        e.deeds().stream().map(d -> new Deed(d.kind(), who(d.subject(), parts, house),
                                d.object().map(o -> who(o, parts, house)))).toList(),
                        gifts(e.rewards(), parts, house, w)));
            }
            return Optional.of(new Undertaking(Beat.ORDER, key, steps(s.steps(), parts, w).stream()
                    .map(o -> new Undertaking.Stage(List.of(o))).toList(), gifts(s.rewards(), parts, house, w), choice));
        } catch (IllegalStateException x) {
            unmet.add(s.key() + ": " + x.getMessage());
            return Optional.empty();
        }
    }

    private static List<Objective> steps(List<OrderBeats.Step> steps, Map<Role, Ref> parts, StoryWorld w) {
        return steps.stream().map(st -> {
            Ref t = part(st.target(), parts);
            Objective o = Objective.of(st.verb(), t, w.landOf(t).flatMap(w::at));
            return st.with().isPresent() ? o.carrying(st.carry(), part(st.with().get(), parts)) : o.carrying(st.carry());
        }).toList();
    }

    private static List<Reward> gifts(List<OrderBeats.Gift> gifts, Map<Role, Ref> parts, Ref.HouseRef house,
                                      StoryWorld w) {
        return gifts.stream().<Reward>map(g -> {
            Ref of = who(g.of(), parts, house);
            return switch (g.kind()) {
                case TITLE -> Reward.title(g.rank().orElseThrow(), houseOf(of, w, house));
                case STANDING_GAIN -> Reward.gain(houseOf(of, w, house));
                case STANDING_LOSS -> Reward.loss(houseOf(of, w, house));
                case HEIRLOOM -> {
                    if (!(of instanceof Ref.ArtifactRef a)) throw new IllegalStateException("an heirloom of " + of);
                    yield new Reward.Heirloom(a);
                }
                case COIN -> {
                    if (!(of instanceof Ref.TownRef t)) throw new IllegalStateException("coin from " + of);
                    yield new Reward.Coin(t);
                }
                case PLACE -> new Reward.Place(w.landOf(of).flatMap(w::at)
                        .orElseThrow(() -> new IllegalStateException("a plot by " + of)));
            };
        }).toList();
    }

    private static Ref.HouseRef houseOf(Ref r, StoryWorld w, Ref.HouseRef dflt) {
        return switch (r) {
            case Ref.HouseRef h -> h;
            case Ref.PersonRef p -> w.houseOf(p.id()).map(x -> Ref.of(x)).orElse(dflt);
            default -> dflt;
        };
    }

    private static Ref who(String name, Map<Role, Ref> parts, Ref.HouseRef house) {
        return name.equals(OrderBeats.HOUSE) ? house : part(Role.valueOf(name), parts);
    }

    private static Ref part(Role r, Map<Role, Ref> parts) {
        Ref x = parts.get(r);
        if (x == null) throw new IllegalStateException(r + " is not cast");
        return x;
    }
}
