package com.cybersicilian.exile_core.chemistry.atoms;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Whole game units per item. MakeupData supplies the identities, never the exchange rate. */
record AtomRecipe(String id, int grade, Map<String, Integer> atoms) {
    static final int MAX_GRADE = 6;
    static final int FIRST_ACT = 7;

    AtomRecipe {
        if (grade < 1 || grade > MAX_GRADE || atoms.isEmpty() || atoms.values().stream().anyMatch(n -> n <= 0)) {
            throw new IllegalArgumentException(id);
        }
        atoms = Map.copyOf(atoms);
    }

    int samples() { return 1 << (grade + 1); }
    int act() { return actFor(grade); }

    private static int actFor(int grade) {
        return switch (grade) { case 4 -> 8; case 5 -> 9; case 6 -> 10; default -> FIRST_ACT; };
    }

    // The same Act table drives both the hint and the limit saved for automated transfers.
    static int highestGrade(int act) {
        for (int grade = MAX_GRADE; grade > 0; grade--) {
            if (act >= actFor(grade)) return grade;
        }
        return 0;
    }

    long size() { return atoms.values().stream().mapToLong(Integer::longValue).sum(); }
    int power(boolean forming) { return Math.toIntExact(size() / 16 + (forming ? 128L * grade : 64)); }
    String bill() {
        return new TreeMap<>(atoms).entrySet().stream().map(e -> e.getValue() + " " + e.getKey())
                .collect(Collectors.joining(" + "));
    }

    // A changed bill cannot silently reuse an earlier study.
    String key() { return id + "/" + grade + "/" + bill(); }
}
