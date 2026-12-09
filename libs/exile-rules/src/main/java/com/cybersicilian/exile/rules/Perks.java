package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Perk constellations (Skills and perks tab, third draft): the eligibility rules behind the level-up {@link Draft}
 * (Ian, 2026-11-29). The Ledger draws a found skill's branches as rows of icons, a perk not yet dealt as a silhouette
 * over the level it needs (Ian, 2026-12-04); its name stays hidden until it is dealt. Each skill has a root (the skill
 * itself, never dealt) and three branches of five nodes at skill 15, 30, 50, 70 and 90 (the 90s are capstones). A
 * node is eligible once the skill reaches its level and the node before it in its branch is taken; a branch's first
 * node needs only the level. Every perk is a verb: something new you can do. Perks never unlock a recipe or a station's grid ring. One exception (Ian, 2026-11-29): a few nodes grant room,
 * listed as {@code "grants"} in the skills table: Tailoring's pockets open your own inventory rows
 * ({@link Inventory#openRows}) and Construction's carpentry opens rings of your own crafting grid
 * ({@link CraftGrid#handRing}). The node list comes from Exile Core's skills table; these are the rules over it.
 */
public final class Perks {
    /** The perk ladder (Ian, 2026-12-04): the skill level each of a branch's seven nodes needs, in order. */
    public static final int[] LADDER = {5, 10, 15, 25, 40, 65, 90};
    /** A branch still written with five nodes or fewer sits here until its two new perks are written (tools/skills/ladder.py). */
    public static final int[] FIVE = {5, 25, 40, 65, 90};

    /** The level node {@code i} of a branch of {@code size} nodes needs: {@link #LADDER}, or {@link #FIVE} for a short branch. */
    public static int branchLevel(int i, int size) {
        int[] ladder = size <= FIVE.length ? FIVE : LADDER;
        return ladder[Math.min(i, ladder.length - 1)];
    }
    private Perks() {}

    /**
     * One star in a constellation.
     *
     * @param id       globally unique, e.g. "mining.tap_test"; the root is "mining.root"
     * @param requires the node that must be taken first, or null (the root only)
     * @param level    the skill level it needs (0 for the root)
     */
    public record Node(String id, Skill skill, String name, String text, String branch, String requires, int level,
                       boolean capstone) {
        public boolean isRoot() { return branch == null; }

        /** Picks it costs: the root is never dealt, every branch node is one of a draft's picks. */
        public int cost() { return isRoot() ? 0 : 1; }
    }

    /** All of one skill's nodes, root first. */
    public record Constellation(Skill skill, List<Node> nodes) {
        public Constellation {
            nodes = List.copyOf(nodes);
            Map<String, Node> seen = new LinkedHashMap<>();
            for (Node n : nodes) {
                if (n.skill() != skill) throw new IllegalArgumentException(n.id() + " is not a " + skill.id() + " node");
                if (seen.put(n.id(), n) != null) throw new IllegalArgumentException("duplicate node " + n.id());
            }
            for (Node n : nodes) {
                if (n.requires() != null && !seen.containsKey(n.requires())) {
                    throw new IllegalArgumentException(n.id() + " requires missing node " + n.requires());
                }
            }
        }

        public Optional<Node> node(String id) {
            return nodes.stream().filter(n -> n.id().equals(id)).findFirst();
        }

        public Optional<Node> root() { return nodes.stream().filter(Node::isRoot).findFirst(); }

        public List<String> branches() {
            List<String> out = new ArrayList<>();
            for (Node n : nodes) if (n.branch() != null && !out.contains(n.branch())) out.add(n.branch());
            return out;
        }

        /** Picks the whole constellation can absorb (its branch nodes). */
        public int totalCost() { return nodes.stream().mapToInt(Node::cost).sum(); }

        /** The free root node, "<skill>.root". */
        public static Node root(Skill skill, String name, String text) {
            return new Node(rootId(skill), skill, name, text, null, null, 0, false);
        }

        /**
         * A standard constellation: the root and branches of nodes on the ladder ({@link #branchLevel}), each needing the one
         * before it (the first needs the root). {@code branches} maps a branch id to its nodes' {id, name, text}.
         */
        public static Constellation standard(Skill skill, String rootName, String rootText,
                                             Map<String, List<String[]>> branches) {
            List<Node> out = new ArrayList<>();
            Node root = root(skill, rootName, rootText);
            out.add(root);
            branches.forEach((branch, list) -> {
                String previous = root.id();
                for (int i = 0; i < list.size(); i++) {
                    String[] n = list.get(i);
                    int level = branchLevel(i, list.size());
                    String id = skill.id() + "." + n[0];
                    out.add(new Node(id, skill, n[1], n[2], branch, previous, level, level >= 90));
                    previous = id;
                }
            });
            return new Constellation(skill, out);
        }
    }

    public static String rootId(Skill skill) { return skill.id() + ".root"; }

    public static boolean isRootId(String id) { return id.endsWith(".root"); }

    /**
     * Whether {@code node} may be dealt in a draft: a branch node not yet taken, the skill at its level, and the node
     * before it taken (the root counts as taken: it is the skill itself).
     */
    public static boolean eligible(Node node, int skillLevel, Set<String> taken) {
        if (node.isRoot() || taken.contains(node.id()) || skillLevel < node.level()) return false;
        return node.requires() == null || isRootId(node.requires()) || taken.contains(node.requires());
    }
}
