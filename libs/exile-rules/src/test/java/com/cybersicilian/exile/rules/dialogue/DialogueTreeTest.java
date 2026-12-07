package com.cybersicilian.exile.rules.dialogue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.dialogue.DialogueTree.Choice;
import com.cybersicilian.exile.rules.dialogue.DialogueTree.Gate;
import com.cybersicilian.exile.rules.dialogue.DialogueTree.Line;
import com.cybersicilian.exile.rules.dialogue.DialogueTree.Node;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class DialogueTreeTest {
    private static final Gate AGAIN = new Gate(List.of("returned"), List.of());

    private static DialogueTree tree() {
        return new DialogueTree("hello", Map.of(
                "hello", new Node(
                        List.of(new Line("hello.again", List.of("iteration"), AGAIN), new Line("hello.first")),
                        List.of(new Choice("ask.who", "who", Gate.OPEN, true),
                                new Choice("ask.bell", "bell", new Gate(List.of("seen:who"), List.of()), false),
                                new Choice("listen", "quiet")),
                        List.of("steam")),
                "who", new Node(List.of(new Line("who")), List.of(new Choice("back", "hello")), List.of()),
                "bell", new Node(List.of(new Line("bell")), List.of(new Choice("back", "hello")), List.of()),
                "quiet", new Node(List.of(new Line("quiet")), List.of(), List.of())),
                List.of(new Line("bye.again", List.of(), AGAIN), new Line("bye")));
    }

    private static Predicate<String> facts(String... held) { return Set.of(held)::contains; }

    @Test
    void theFirstLineWhoseGatePassesIsSaid() {
        assertEquals("hello.first", tree().show("hello", facts()).orElseThrow().line().key());
        Line again = tree().show("hello", facts("returned")).orElseThrow().line();
        assertEquals("hello.again", again.key());
        assertEquals(List.of("iteration"), again.args());
    }

    @Test
    void answersFollowTheirGatesAndOnceAnswersGoAfterTheyAreHeard() {
        DialogueTree t = tree();
        assertEquals(List.of("ask.who", "listen"), keys(t, facts()));
        assertEquals(List.of("ask.bell", "listen"), keys(t, facts("seen:who")));
        assertEquals(List.of("steam"), t.show("hello", facts()).orElseThrow().actions());
    }

    @Test
    void onlyAnOfferedAnswerCanBeFollowed() {
        DialogueTree t = tree();
        assertEquals(Optional.of("who"), t.follow("hello", 0, facts()));
        assertEquals(Optional.empty(), t.follow("hello", 1, facts()), "the bell waits until who is heard");
        assertEquals(Optional.of("bell"), t.follow("hello", 1, facts("seen:who")));
        assertEquals(Optional.of("quiet"), t.follow("hello", 2, facts()));
        assertTrue(t.show("quiet", facts()).orElseThrow().offers().isEmpty(), "a last word leaves only Close");
        assertEquals(Optional.empty(), t.follow("hello", 9, facts()));
        assertEquals(Optional.empty(), t.follow("nowhere", 0, facts()));
    }

    @Test
    void closingTheBoxSaysTheFirstPassingFarewell() {
        assertEquals("bye", tree().farewell(facts()).orElseThrow().key());
        assertEquals("bye.again", tree().farewell(facts("returned")).orElseThrow().key());
        assertTrue(new DialogueTree("hello", tree().nodes()).farewell(facts()).isEmpty());
    }

    @Test
    void aSoundTreeHasNoProblems() {
        assertEquals(List.of(), tree().problems());
    }

    @Test
    void problemsNameSilentNodesDanglingAnswersAndOrphans() {
        DialogueTree bad = new DialogueTree("start", Map.of(
                "hello", new Node(List.of(new Line("x", List.of(), AGAIN)), List.of(new Choice("go", "gone")), List.of()),
                "lost", new Node(List.of(new Line("y")), List.of(), List.of())));
        List<String> p = bad.problems();
        assertTrue(p.contains("no start node \"start\""), p::toString);
        assertTrue(p.contains("hello: its last line is gated, so it may say nothing"), p::toString);
        assertTrue(p.contains("hello: \"go\" leads to no node \"gone\""), p::toString);
        assertTrue(p.contains("lost: nothing leads here"), p::toString);
    }

    private static List<String> keys(DialogueTree t, Predicate<String> facts) {
        return t.show("hello", facts).orElseThrow().offers().stream().map(o -> o.choice().key()).toList();
    }
}
