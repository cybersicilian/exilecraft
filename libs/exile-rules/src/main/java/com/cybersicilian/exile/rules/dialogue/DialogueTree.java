package com.cybersicilian.exile.rules.dialogue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * A dialogue tree: nodes that each say a line and offer answers, every answer leading to another node. A node with no
 * answers is a last word: only the box's Close is left. Closing the box is the goodbye, so no answer has to be "Bye":
 * the speaker says the first passing {@code farewell} line aloud, in the world, as the player goes. Lines and answers are lang keys; what they show depends on {@linkplain Gate facts} the caller knows (an
 * Iteration past the first, a place reached) and on what this player has already heard ({@code seen:<node>}).
 * Pure rules: no Minecraft. Exile Core reads trees from {@code data/<ns>/exile/dialogue/<id>.json} and shows them in its
 * Talk box ({@code cue.Dialogues}).
 *
 * <p>A node says the first of its lines whose gate passes, so variants go most particular first, plain last. Entering
 * a node also asks the speaker to do its {@code actions} (a creak, a puff of steam): names the speaker knows.
 */
public record DialogueTree(String start, Map<String, Node> nodes, List<Line> farewell) {
    /** The fact a node sets once a player has heard it. */
    public static final String SEEN = "seen:";

    public DialogueTree {
        nodes = Map.copyOf(new LinkedHashMap<>(nodes));
        farewell = List.copyOf(farewell);
    }

    public DialogueTree(String start, Map<String, Node> nodes) { this(start, nodes, List.of()); }

    /** Facts that must all hold ({@code all}) and that must all fail ({@code none}). */
    public record Gate(List<String> all, List<String> none) {
        public static final Gate OPEN = new Gate(List.of(), List.of());

        public Gate {
            all = List.copyOf(all);
            none = List.copyOf(none);
        }

        public boolean passes(Predicate<String> facts) {
            return all.stream().allMatch(facts) && none.stream().noneMatch(facts);
        }
    }

    /** A line: a lang key, the names of the values filled into it, and when it is said. */
    public record Line(String key, List<String> args, Gate gate) {
        public Line {
            args = List.copyOf(args);
        }

        public Line(String key) { this(key, List.of(), Gate.OPEN); }
    }

    /**
     * An answer: its label (a lang key), the node it leads to, and when it is offered. A
     * {@code once} answer is offered until its target has been heard.
     */
    public record Choice(String key, String to, Gate gate, boolean once) {
        public Choice(String key, String to) { this(key, to, Gate.OPEN, false); }

        boolean offered(Predicate<String> facts) {
            return gate.passes(facts) && !(once && facts.test(SEEN + to));
        }
    }

    /** A node: its lines (the first passing one is said), its answers, and what the speaker does on entering it. */
    public record Node(List<Line> lines, List<Choice> choices, List<String> actions) {
        public Node {
            lines = List.copyOf(lines);
            choices = List.copyOf(choices);
            actions = List.copyOf(actions);
        }
    }

    /** One step of the talk: the line said, the answers offered (with their index in the node), the actions done. */
    public record Shown(String node, Line line, List<Offer> offers, List<String> actions) {}

    /** An offered answer and its index among the node's choices, which is how a client names it back. */
    public record Offer(int index, Choice choice) {}

    /**
     * What {@code node} shows under {@code facts}; empty if there is no such node or none of its lines may be said.
     * The caller marks {@code seen:<node>} afterwards, so a line can tell a first visit from a return.
     */
    public Optional<Shown> show(String node, Predicate<String> facts) {
        Node n = nodes.get(node);
        if (n == null) return Optional.empty();
        Optional<Line> line = n.lines().stream().filter(l -> l.gate().passes(facts)).findFirst();
        if (line.isEmpty()) return Optional.empty();
        List<Offer> offers = new ArrayList<>();
        for (int i = 0; i < n.choices().size(); i++) {
            if (n.choices().get(i).offered(facts)) offers.add(new Offer(i, n.choices().get(i)));
        }
        return Optional.of(new Shown(node, line.get(), List.copyOf(offers), n.actions()));
    }

    /**
     * Where answer {@code index} of {@code node} leads, if it is really on offer under {@code facts} (a client can only
     * pick what it was shown).
     */
    public Optional<String> follow(String node, int index, Predicate<String> facts) {
        Node n = nodes.get(node);
        if (n == null || index < 0 || index >= n.choices().size()) return Optional.empty();
        Choice c = n.choices().get(index);
        return c.offered(facts) ? Optional.of(c.to()) : Optional.empty();
    }

    /** What the speaker says aloud as the box closes under {@code facts}, if anything. */
    public Optional<Line> farewell(Predicate<String> facts) {
        return farewell.stream().filter(l -> l.gate().passes(facts)).findFirst();
    }

    /**
     * What is wrong with this tree, for the loader to log: a missing start, an answer leading nowhere, a node without a
     * line that is always said, a node nothing leads to.
     */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (!nodes.containsKey(start)) out.add("no start node \"" + start + "\"");
        Set<String> reached = new java.util.HashSet<>();
        reached.add(start);
        nodes.forEach((id, n) -> {
            if (n.lines().isEmpty()) out.add(id + ": no lines");
            else if (!n.lines().getLast().gate().equals(Gate.OPEN)) out.add(id + ": its last line is gated, so it may say nothing");
            for (Choice c : n.choices()) {
                if (!nodes.containsKey(c.to())) out.add(id + ": \"" + c.key() + "\" leads to no node \"" + c.to() + "\"");
                reached.add(c.to());
            }
        });
        nodes.keySet().stream().filter(id -> !reached.contains(id)).sorted().forEach(id -> out.add(id + ": nothing leads here"));
        return out;
    }
}
