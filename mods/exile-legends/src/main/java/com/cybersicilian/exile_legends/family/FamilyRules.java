package com.cybersicilian.exile_legends.family;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityKind;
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
import java.util.Comparator;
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
    /** The most a conception food adds to a couple's daily chance: it can at most double it. */
    public static final double FOOD_BONUS_CAP = CONCEIVE_CHANCE;
    /** A food's worth, in copper, that earns the whole {@link #FOOD_BONUS_CAP}; cheaper fare adds in proportion. */
    public static final double FOOD_BONUS_AT = 15;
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
                if (grieving) continue;
                Optional<Commodity> food = conceptionFood(s, goods);   // a fine supper, eaten whether or not it takes
                food.ifPresent(c -> s.market.addStock(c.id(), -1));
                if (r.nextDouble() >= CONCEIVE_CHANCE + food.map(FamilyRules::foodBonus).orElse(0.0)) continue;
                FamilyTree.Expecting e = new FamilyTree.Expecting(p.id, t.other(), s.id, day + EXPECTING_DAYS);
                tree.expecting.add(e);
                out.add(e);
            }
        }
        return out;
    }

    /**
     * The best conception food the town has a unit of (after Millenaire's conception foods): any food that isn't a bulk
     * staple (a cooked meal, the coast's fish, a people's delicacy), the dearest first. Empty when there is none.
     */
    public static Optional<Commodity> conceptionFood(Settlement s, CommodityRegistry goods) {
        return goods.all().stream().filter(c -> c.food() && c.kind() != CommodityKind.STAPLE && s.market.stock(c.id()) >= 1)
                .max(Comparator.comparingDouble(FamilyRules::foodBonus).thenComparing(Commodity::id));
    }

    /** What a conception food adds to the daily chance: in proportion to its worth, up to {@link #FOOD_BONUS_CAP}. */
    public static double foodBonus(Commodity food) {
        return Math.min(FOOD_BONUS_CAP, FOOD_BONUS_CAP * food.baseValue() / FOOD_BONUS_AT);
    }

    /**
     * The trade a townsperson coming of age takes up (after Millenaire's grown children taking the house's open job):
     * the trade the town is short of, which is a work site nobody works, else the one with the fewest hands for its
     * sites. Empty when the town has no work sites; the job market then chooses as for anyone.
     */
    public static Optional<String> missingTrade(Settlement s) {
        Optional<String> open = s.openTrade();
        if (open.isPresent()) return open;
        return s.workSites.stream().min(Comparator.comparingLong((String t) -> s.people.stream()
                .filter(p -> t.equals(p.profession) && !p.isChild(s.day)).count()).thenComparing(t -> t));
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
     * The child's own folk record: a name drawn by their people's custom, which passes the family name of their
     * townsperson parent down where the custom has one, and one trait from each townsperson parent where it doesn't
     * clash, the rest drawn as for anyone. No maiden-name rule: whichever parent is a townsperson gives the name.
     */
    public static Folk child(UUID id, UUID town, Folk first, Folk second, TraitBook book, Random r, boolean female) {
        Folk c = FolkRules.create(id, town, book, r, female);
        Folk named = first != null ? first : second;
        if (named != null) c.name = inherit(c.name, named.name);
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

    /**
     * {@code drawn} with the parent's family name, where both names are in the plain "given family" form. A custom that
     * names otherwise (a patronym, "of the place", an epithet, a single name) keeps the drawn name whole: the people's
     * own form already says whose child they are, or that no family name passes down.
     */
    static String inherit(String drawn, String parent) {
        return plain(drawn) && plain(parent) ? given(drawn) + " " + family(parent) : drawn;
    }

    /** Two capitalised words: a given name and a family name. */
    static boolean plain(String name) {
        String[] w = name.trim().split(" ");
        return w.length == 2 && !w[0].isEmpty() && !w[1].isEmpty()
                && Character.isUpperCase(w[0].charAt(0)) && Character.isUpperCase(w[1].charAt(0));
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
