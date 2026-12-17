package com.cybersicilian.exile_legends.tale;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.family.FamilyData;
import com.cybersicilian.exile_legends.family.FamilyTree;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Tie;
import com.cybersicilian.exile_legends.folk.TraitBook;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * Kin beyond the children born in town: a newcomer may be a resident's brother or sister come to join them, and a child
 * left with no parent is taken in by someone who knew them.
 */
public final class Kinships {
    /** How often a newcomer with a family name turns out to be someone's kin. */
    static final double JOINS_KIN = 0.25;

    private Kinships() {}

    /**
     * Makes a newcomer, just drawn and not yet named in the world, the brother or sister of one who lives here, some of
     * the time: they take the family's name, and both know the same dead parent.
     */
    public static void arrive(MinecraftServer server, Settlement s, Townsperson p, Folk f, TraitBook book, long day) {
        Random r = new Random(p.id.getMostSignificantBits() ^ 0x4B_494EL);
        if (p.isSpecialist() || f.family.isEmpty() || r.nextDouble() >= JOINS_KIN) return;
        FolkData data = FolkData.get(server);
        FamilyData family = FamilyData.get(server);
        FamilyTree tree = family.tree;
        Optional<Folk> kin = s.people.stream()
                .filter(o -> !o.id.equals(p.id) && !o.isSpecialist() && !o.isChild(s.day) && o.species.equals(p.species))
                .map(o -> data.folk.get(o.id)).filter(o -> o != null && !o.family.isEmpty() && tree.parents(o.id).isEmpty())
                .min(Comparator.comparing(o -> o.id));
        if (kin.isEmpty()) return;
        Folk k = kin.get();
        Folk parent = FolkRules.create(UUID.randomUUID(), s.id, book, r);
        FamilyTree.Member gone = tree.member(parent.id, renamed(parent, k.family), false);
        gone.died = 0;   // before they came here: nobody in town knew them
        f.name = renamed(f, k.family);
        f.family = k.family;
        for (Folk one : List.of(f, k)) tree.member(one.id, one.name, false).parents.add(parent.id);
        k.remember(new Memory("kin_came", 6, day, 12, f.id, f.name), day);
        family.setDirty();
    }

    /** A name with another family's name in the place of its own, wherever their people put it. */
    static String renamed(Folk f, String family) {
        return f.family.isEmpty() ? f.name : f.name.replace(f.family, family);
    }

    /** The dead's children in town with no parent left are taken in by the closest grown soul who knew the dead. */
    static void orphans(MinecraftServer server, SettlementData.Town town, FolkData data, Folk dead, List<Tie> ties, long day) {
        Settlement s = town.settlement;
        FamilyData family = FamilyData.get(server);
        FamilyTree tree = family.tree;
        for (UUID child : tree.children(dead.id)) {
            boolean young = s.person(child).filter(c -> c.isChild(s.day)).isPresent();
            boolean parent = tree.parents(child).stream()
                    .anyMatch(x -> !x.equals(dead.id) && tree.get(x).map(FamilyTree.Member::alive).orElse(false));
            Folk c = data.folk.get(child);
            if (!young || parent || c == null) continue;
            Optional<Folk> carer = s.people.stream().filter(o -> !o.isChild(s.day) && !o.id.equals(dead.id))
                    .filter(o -> tree.related(o.id, dead.id) || ties.stream().anyMatch(t -> t.other().equals(o.id) && t.kind() != Tie.Kind.RIVAL))
                    .min(Comparator.comparing((Townsperson o) -> !tree.related(o.id, dead.id)).thenComparing(o -> o.id))
                    .map(o -> data.folk.get(o.id));
            if (carer.isEmpty()) continue;
            Folk k = carer.get();
            tree.member(k.id, k.name, false);
            tree.member(child, c.name, false).parents.add(k.id);
            c.remember(new Memory("taken_in", 8, day, 30, k.id, k.name), day);
            k.remember(new Memory("took_in", 4, day, 20, child, c.name), day);
            Towns.chronicle(server, town, "townsfolk_taken_in", Map.of("a", k.name, "b", c.name, "what", dead.name,
                    "town", s.name), List.of(k.id, child), false);
            family.setDirty();
        }
    }
}
