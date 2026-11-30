package com.cybersicilian.exile.rules.multiblock;

import java.util.List;

/**
 * One way a pattern cell may be filled: an exact block id ({@code minecraft:stone_bricks}), a tag
 * ({@code #minecraft:planks}), {@code air}, or {@code any} (anything, air included).
 */
public record BlockMatcher(Kind kind, String value) {
    public enum Kind { EXACT, TAG, AIR, ANY }

    public static final BlockMatcher ANY = new BlockMatcher(Kind.ANY, "");
    public static final BlockMatcher AIR = new BlockMatcher(Kind.AIR, "");

    /** Reads {@code "any"}, {@code "air"}, {@code "#namespace:tag"} or {@code "namespace:block"}. */
    public static BlockMatcher parse(String text) {
        String s = text.trim();
        if (s.isEmpty()) throw new IllegalArgumentException("empty block matcher");
        if (s.equals("any")) return ANY;
        if (s.equals("air")) return AIR;
        if (s.startsWith("#")) {
            if (s.length() == 1) throw new IllegalArgumentException("empty tag in matcher");
            String tag = s.substring(1);
            return new BlockMatcher(Kind.TAG, tag.contains(":") ? tag : "minecraft:" + tag);
        }
        return new BlockMatcher(Kind.EXACT, s.contains(":") ? s : "minecraft:" + s);
    }

    public boolean matches(BlockInfo b) {
        return switch (kind) {
            case ANY -> true;
            case AIR -> b.isAir();
            case EXACT -> b.id().equals(value);
            case TAG -> b.tags().contains(value);
        };
    }

    /** Whether any of the alternatives matches. */
    public static boolean anyMatches(List<BlockMatcher> alternatives, BlockInfo b) {
        for (BlockMatcher m : alternatives) if (m.matches(b)) return true;
        return false;
    }
}
