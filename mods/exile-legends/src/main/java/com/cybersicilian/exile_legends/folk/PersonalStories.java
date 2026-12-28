package com.cybersicilian.exile_legends.folk;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Each resident remembers the path actually taken by each character, independently of trade-wide seen flags. */
public final class PersonalStories {
    record Key(UUID listener, String trade, String topic) {}
    record Memory(String path, long day) {
        boolean complete() { return path.length() > 1; }
    }
    private final Map<Key, Memory> memories = new HashMap<>();

    public enum Stage { NEW, WAIT, READY, DONE }

    public boolean confides(UUID listener, String trade) {
        // Keep an existing confidence accessible even if ordinary standing later drifts.
        if (memories.keySet().stream().anyMatch(k -> k.listener.equals(listener)
                && k.trade.equals(trade) && k.topic.startsWith("close_"))) return true;
        return memories.entrySet().stream().filter(e -> e.getKey().listener.equals(listener)
                && e.getValue().complete()).limit(2).count() == 2;
    }

    public boolean hasNews(UUID listener, String trade, long day) {
        return memories.entrySet().stream().anyMatch(e -> e.getKey().listener.equals(listener)
                && e.getKey().trade.equals(trade) && !e.getValue().complete() && e.getValue().day < day);
    }

    public Stage stage(UUID listener, String trade, String topic, long day) {
        Memory m = memories.get(new Key(listener, trade, topic));
        if (m == null) return Stage.NEW;
        if (m.complete()) return Stage.DONE;
        return day > m.day ? Stage.READY : Stage.WAIT;
    }

    public static boolean personal(String node) {
        return node.startsWith("story_") || node.startsWith("close_");
    }

    /** Prepare first, then commit only once the native dialogue has actually supplied a response. */
    public final class Visit {
        private final Key key;
        private final Memory before, after;
        private final long day;
        private Visit(Key key, Memory before, Memory after, long day) {
            this.key = key;
            this.before = before;
            this.after = after;
            this.day = day;
        }
        public String node() { return key.topic + (after == null ? "" : "_" + after.path); }
        public boolean later() { return after != null && !after.complete() && day > after.day; }
        public boolean waiting() { return after != null && !after.complete() && !later(); }
        public boolean rapport() { return after != null && (!after.complete() || after.path.endsWith("_kind")); }
        public boolean commit() {
            if (before == after) return false;
            return before == null ? memories.putIfAbsent(key, after) == null : memories.replace(key, before, after);
        }
    }

    /** story_seed -> story_seed_a -> story_seed_a_kind. Reopening the topic recalls its saved node. */
    public Optional<Visit> visit(UUID listener, String trade, String node, long day, boolean confides) {
        if (!personal(node)) return Optional.empty();
        int split = node.indexOf('_', node.indexOf('_') + 1);
        Key key = new Key(listener, trade, split < 0 ? node : node.substring(0, split));
        Memory m = memories.get(key);
        if (m == null && node.startsWith("close_") && !confides) return Optional.empty();
        if (split < 0) return Optional.of(new Visit(key, m, m, day));
        String path = node.substring(split + 1);
        if (m == null) {
            if (!path.equals("a") && !path.equals("b")) return Optional.empty();
        } else if (m.complete() || day <= m.day ||
                !(path.equals(m.path + "_kind") || path.equals(m.path + "_plain"))) {
            return Optional.empty();
        }
        return Optional.of(new Visit(key, m, new Memory(path, day), day));
    }

    Map<Key, Memory> entries() { return java.util.Collections.unmodifiableMap(memories); }

    void restore(UUID listener, String trade, String topic, String path, long day) {
        if (personal(topic) && path.matches("[ab](_kind|_plain)?"))
            memories.put(new Key(listener, trade, topic), new Memory(path, day));
    }
}
