package com.cybersicilian.exile_legends.family;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.Tie;
import com.cybersicilian.exile_legends.folk.TraitBook;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Marriage, children and growing up (#674), as rules over Commons' ledger and Legends' folk. No Minecraft types.
 * A household is a townsfolk couple (a COUPLE tie) or a player and the townsperson they married.
 */
public final class FamilyRules {
    /** Settlement days from birth to coming of age. */
    public static final int CHILD_DAYS = 8;
    /** Days a household waits for a child. */
    public static final int EXPECTING_DAYS = 3;
    /** Children a household has together before it stops. */
    public static final int MAX_CHILDREN = 3;
    /** A townsfolk couple's daily chance of a child when the town could feed one. */
    public static final double CONCEIVE_CHANCE = 0.08;
    /** A child's regard for a player parent at birth. */
    public static final int CHILD_REGARD = 95;

    private FamilyRules() {}

    /** Why a townsperson says no to a ring, or empty when they say yes. Keys pick the line they say. */
    public static Optional<String> refusesProposal(Folk f, Townsperson p, UUID player, FamilyTree tree, long settlementDay) {
        if (p.isChild(settlementDay)) return Optional.of("child");
        if (tree.married(player)) return Optional.of("you_are_married");
        if (tree.married(f.id) || f.ties.values().stream().anyMatch(t -> t.kind() == Tie.Kind.COUPLE)) {
            return Optional.of("taken");
        }
        if (tree.related(f.id, player)) return Optional.of("kin");
        if (Relationship.level(p.relationship(player)).ordinal() < Relationship.Level.DEVOTED.ordinal()) {
            return Optional.of("not_yet");
        }
        return Optional.empty();
    }

    /** Could this town feed and please one more: Commons' growth test without the free bedroom (a child shares). */
    public static boolean townCanGrow(Settlement s, CommodityRegistry goods) {
        double food = goods.all().stream().filter(Commodity::food).mapToDouble(c -> s.market.stock(c.id())).sum();
        return food >= Settlement.GROW_FOOD_DAYS * Math.max(1, s.population()) && s.averageMood() >= Mood.GROW_AT_LEAST;
    }

    /** Why a household can't have a child now, or empty when it can. */
    public static Optional<String> cannotConceive(UUID a, UUID b, Settlement s, CommodityRegistry goods, FamilyTree tree) {
        if (tree.expecting(a).isPresent() || tree.expecting(b).isPresent()) return Optional.of("expecting");
        if (tree.childrenTogether(a, b) >= MAX_CHILDREN) return Optional.of("enough");
        if (!townCanGrow(s, goods)) return Optional.of("hard_times");
        return Optional.empty();
    }

    /** Townsfolk couples in this town who start expecting today (each pair once; children and the grieving don't). */
    public static List<FamilyTree.Expecting> conceive(Settlement s, Map<UUID, Folk> folk, FamilyTree tree,
                                                      CommodityRegistry goods, long day, Random r) {
        List<FamilyTree.Expecting> out = new ArrayList<>();
        if (!townCanGrow(s, goods)) return out;
        for (Townsperson p : s.people) {
            Folk f = folk.get(p.id);
            if (f == null || p.isChild(s.day)) continue;
            for (Tie t : f.ties.values()) {
                if (t.kind() != Tie.Kind.COUPLE || p.id.compareTo(t.other()) > 0) continue; // each pair once
                boolean partnerHere = s.person(t.other()).filter(o -> !o.isChild(s.day)).isPresent();
                if (!partnerHere || cannotConceive(p.id, t.other(), s, goods, tree).isPresent()) continue;
                boolean grieving = f.memories().stream().anyMatch(m -> m.kind().equals("grief") && !m.faded(day));
                if (grieving || r.nextDouble() >= CONCEIVE_CHANCE) continue;
                FamilyTree.Expecting e = new FamilyTree.Expecting(p.id, t.other(), s.id, day + EXPECTING_DAYS);
                tree.expecting.add(e);
                out.add(e);
            }
        }
        return out;
    }

    /** A player household starts expecting, by the player's own choice. Returns why not, or empty when it began. */
    public static Optional<String> startFamily(UUID player, Folk spouse, Settlement s, CommodityRegistry goods,
                                               FamilyTree tree, long day) {
        if (!spouse.id.equals(tree.spouse(player).orElse(null))) return Optional.of("not_married");
        Optional<String> why = cannotConceive(player, spouse.id, s, goods, tree);
        if (why.isEmpty()) tree.expecting.add(new FamilyTree.Expecting(player, spouse.id, s.id, day + EXPECTING_DAYS));
        return why;
    }

    /**
     * The child's own folk record: a given name for their drawn sex, the family name of their townsperson parent, and
     * one trait from each townsperson parent where it doesn't clash, the rest drawn as for anyone.
     */
    public static Folk child(UUID id, UUID town, Folk first, Folk second, TraitBook book, Random r, boolean female) {
        Folk c = FolkRules.create(id, town, book, r, female);
        Folk named = first != null ? first : second;
        if (named != null) c.name = given(c.name) + " " + family(named.name);
        List<String> inherited = new ArrayList<>();
        for (Folk parent : new Folk[] {first, second}) {
            if (parent == null || parent.traits.isEmpty()) continue;
            String t = parent.traits.get(r.nextInt(parent.traits.size()));
            if (!inherited.contains(t) && inherited.stream().noneMatch(o -> FolkRules.clashes(book, o, t))) inherited.add(t);
        }
        for (String t : c.traits) {
            if (inherited.size() >= 2) break;
            if (!inherited.contains(t) && inherited.stream().noneMatch(o -> FolkRules.clashes(book, o, t))) inherited.add(t);
        }
        c.traits.clear();
        c.traits.addAll(inherited);
        return c;
    }

    static String given(String name) {
        int at = name.indexOf(' ');
        return at < 0 ? name : name.substring(0, at);
    }

    static String family(String name) {
        int at = name.lastIndexOf(' ');
        return at < 0 ? name : name.substring(at + 1);
    }
}
