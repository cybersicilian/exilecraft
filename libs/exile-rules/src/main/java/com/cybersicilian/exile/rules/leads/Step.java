package com.cybersicilian.exile.rules.leads;

/**
 * One thing a {@link Lead} asks of the player, drawn on its page as a small sketch with a tick or a tally.
 *
 * <p>Two kinds of step: <b>tallies</b> count events ({@link Kind#TRIGGER}, {@link Kind#KILL}) and keep what they
 * counted; <b>states</b> are checked against the world ({@link Kind#HAVE}, {@link Kind#SKILL}, {@link Kind#BIOME},
 * {@link Kind#DIMENSION}, {@link Kind#ADVANCEMENT}) and stay done once they have been true. Every step is sticky:
 * once done it never comes undone, so throwing the item away later doesn't reopen a lead.
 *
 * @param kind    what is watched
 * @param trigger for {@link Kind#TRIGGER}: the hint trigger it listens to ({@code pickup}, {@code place},
 *                {@code craft}, {@code eat}, {@code stockpile}, {@code night}, {@code respawn}, or another mod's
 *                such as {@code exile_frontier:wake}); for {@link Kind#SKILL}: the skill id; otherwise null
 * @param match   what the subject must match: an id, a glob with {@code *}, a {@code #tag} the game side resolves,
 *                alternatives joined with {@code |}; null for any. For {@link Kind#HAVE} the item, for
 *                {@link Kind#KILL} the entity, for {@link Kind#BIOME}/{@link Kind#DIMENSION}/{@link Kind#ADVANCEMENT}
 *                the id
 * @param count   how many: events for a tally, items held for {@code have}, the level for {@code skill}; at least 1
 * @param icon    the item id drawn as the step's sketch, or null to draw the match (when it is a plain item id)
 * @param text    translation key of the step's one-line caption, or null for none
 */
public record Step(Kind kind, String trigger, String match, int count, String icon, String text) {
    public enum Kind {
        TRIGGER, HAVE, KILL, SKILL, BIOME, DIMENSION, ADVANCEMENT;

        /** Whether this kind counts events (and so keeps the count) rather than reading the world. */
        public boolean tally() { return this == TRIGGER || this == KILL; }

        public static Kind of(String s) {
            return switch (s == null ? "" : s.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "trigger", "on" -> TRIGGER;
                case "have", "hold", "obtain" -> HAVE;
                case "kill", "slay" -> KILL;
                case "skill" -> SKILL;
                case "biome" -> BIOME;
                case "dimension", "enter" -> DIMENSION;
                case "advancement" -> ADVANCEMENT;
                default -> throw new IllegalArgumentException("unknown step kind '" + s + "'");
            };
        }
    }

    public Step {
        if (kind == null) throw new IllegalArgumentException("step needs a kind");
        if (count < 1) count = 1;
        if (match != null && match.isBlank()) match = null;
        if (trigger != null && trigger.isBlank()) trigger = null;
        if (kind == Kind.TRIGGER && trigger == null) throw new IllegalArgumentException("a trigger step needs a trigger");
        if (kind == Kind.SKILL && trigger == null) throw new IllegalArgumentException("a skill step needs the skill (trigger)");
        if ((kind == Kind.HAVE || kind == Kind.BIOME || kind == Kind.DIMENSION || kind == Kind.ADVANCEMENT) && match == null) {
            throw new IllegalArgumentException("a " + kind.name().toLowerCase(java.util.Locale.ROOT) + " step needs a match");
        }
        if (icon != null && icon.isBlank()) icon = null;
        if (text != null && text.isBlank()) text = null;
    }

    /** The item to sketch: the icon, else the match when it is one plain item id. Null when there is none. */
    public String sketch() {
        if (icon != null) return icon;
        if (match == null || kind == Kind.KILL || kind == Kind.BIOME || kind == Kind.DIMENSION || kind == Kind.ADVANCEMENT) {
            return null;
        }
        return match.indexOf('*') < 0 && match.indexOf('|') < 0 && !match.startsWith("#") ? match : null;
    }

    /** Whether this step listens to an event of this kind (and, for triggers, this trigger). */
    public boolean listens(Kind k, String trig) {
        if (k != kind) return false;
        return kind != Kind.TRIGGER && kind != Kind.SKILL || trigger.equals(trig);
    }
}
