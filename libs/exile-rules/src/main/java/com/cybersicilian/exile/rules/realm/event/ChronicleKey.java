package com.cybersicilian.exile.rules.realm.event;

/** The key the Chronicle and rumours use for an event's wording, e.g. {@code realm.heir_succeeded}. */
public record ChronicleKey(String value) {
    public static ChronicleKey of(RealmEvent e) {
        String n = e.getClass().getSimpleName();
        StringBuilder b = new StringBuilder("realm.");
        for (int i = 0; i < n.length(); i++) {
            char ch = n.charAt(i);
            if (Character.isUpperCase(ch) && i > 0) b.append('_');
            b.append(Character.toLowerCase(ch));
        }
        return new ChronicleKey(b.toString());
    }
}
