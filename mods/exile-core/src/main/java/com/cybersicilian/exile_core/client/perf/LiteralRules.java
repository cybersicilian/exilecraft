package com.cybersicilian.exile_core.client.perf;

import java.util.function.Predicate;

/** Full-string matching for literal identifiers, with unchanged regular expression semantics elsewhere. */
public final class LiteralRules {
    private LiteralRules() {}

    /** A small subset with no regex metacharacters. A dot must always take the regex path. */
    static boolean literal(String rule) {
        if (rule==null) return false;
        for (int i=0; i<rule.length(); i++) {
            char c=rule.charAt(i);
            if ((c>='a' && c<='z') || (c>='0' && c<='9') || (c>='A' && c<='Z')
                    || c=='_' || c=='/' || c=='-' || c==':') continue;
            return false;
        }
        return true;
    }

    public static Predicate<String> forName(String name, Predicate<String> original) {
        return rule -> literal(rule) ? name.equals(rule) : original.test(rule);
    }

    public static boolean matches(String name, String rule) {
        return literal(rule) ? name.equals(rule) : name.matches(rule);
    }
}
