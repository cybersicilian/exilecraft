package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Perk constellations (Skills and perks tab, third draft). Each skill has one of 16 stars: a free root node, which
 * names the skill as one you're working at and opens its three branches, and three branches of five nodes at skill
 * 15, 30, 50, 70 and 90 (the 90s are capstones, all three takeable). Each branch node costs one point and needs the
 * node before it in its branch; a branch's first node needs the root. Every perk is a verb: something new you can
 * do. Perks never unlock a recipe or a station's grid ring. One exception (Ian, 2026-11-29): a few nodes grant room,
 * listed as {@code "grants"} in the skills table: Tailoring's pockets open your own inventory rows
 * ({@link Inventory#openRows}) and Construction's carpentry opens rings of your own crafting grid
 * ({@link CraftGrid#handRing}). The node list comes from Exile Core's skills table; these are the rules over it.
 */
public final class Perks {
    /** The skill level each of a branch's five nodes needs, in order. */
    public static final int[] BRANCH_LEVELS = {15, 30, 50, 70, 90};
    /** Buying off a background's flaw costs this many perk points. */
    public static final int FLAW_BUYOFF_POINTS = 3;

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

        /** Perk points it costs: the root is free, every branch node costs one. */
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

        /** Perk points the whole constellation can absorb (its branch nodes; the root is free). */
        public int totalCost() { return nodes.stream().mapToInt(Node::cost).sum(); }

        /** The free root node, "<skill>.root". */
        public static Node root(Skill skill, String name, String text) {
            return new Node(rootId(skill), skill, name, text, null, null, 0, false);
        }

        /**
         * A standard constellation: the root and branches of nodes at {@link #BRANCH_LEVELS}, each needing the one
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
                    int level = BRANCH_LEVELS[Math.min(i, BRANCH_LEVELS.length - 1)];
                    String id = skill.id() + "." + n[0];
                    out.add(new Node(id, skill, n[1], n[2], branch, previous, level, level >= 90));
                    previous = id;
                }
            });
            return new Constellation(skill, out);
        }
    }

    public static String rootId(Skill skill) { return skill.id() + ".root"; }

    public enum TakeResult { OK, NO_POINTS, SKILL_TOO_LOW, NEEDS_PREVIOUS, MAXED, UNKNOWN }

    /**
     * Whether {@code node} can be taken now.
     *
     * @param skillLevel the skill's level
     * @param taken      the node ids already taken
     */
    public static TakeResult check(Node node, int skillLevel, Set<String> taken, int freePoints) {
        if (taken.contains(node.id())) return TakeResult.MAXED;
        if (node.requires() != null && !taken.contains(node.requires())) return TakeResult.NEEDS_PREVIOUS;
        if (skillLevel < node.level()) return TakeResult.SKILL_TOO_LOW;
        if (freePoints < node.cost()) return TakeResult.NO_POINTS;
        return TakeResult.OK;
    }
}
