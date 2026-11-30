package com.cybersicilian.exile_legends.storied;

/**
 * Who gets their name on what they make. A crafted tool, weapon or piece of armour carries its maker's name only
 * when the maker's craft skill is at least {@link #MAKER_LEVEL}: a journeyman's work is worth signing. The skill is
 * Tailoring for leather armour, Engineering for bows and crossbows, and Smithing for everything else. No Minecraft
 * types; the skill ids are Exile Core's {@code Skill} ids.
 */
public final class MakerRule {
    /** The craft skill level a maker needs before their work is signed. One constant, so it is easy to tune. */
    public static final int MAKER_LEVEL = 30;

    public enum Kind { LEATHER_ARMOR, RANGED, OTHER }

    private MakerRule() {}

    public static String skillFor(Kind kind) {
        return switch (kind) {
            case LEATHER_ARMOR -> "tailoring";
            case RANGED -> "engineering";
            case OTHER -> "smithing";
        };
    }

    public static boolean signs(int skillLevel) {
        return skillLevel >= MAKER_LEVEL;
    }
}
