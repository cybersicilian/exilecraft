package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile_commons.town.Relationship;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What a player may say to a townsperson (#674). The options are data ({@code legends/talk.json}); each shows while
 * all of its conditions hold. No Minecraft types.
 */
public final class TalkRules {
    /** One thing to say: the action it runs ({@code TalkActions}), its place in the list, and when it shows. */
    public record Option(String id, int order, List<String> when) {
        public Option {
            when = List.copyOf(when);
        }
    }

    /**
     * What the conditions are asked of: the listener and the player, as the server sees them now. {@code perks} are
     * the skill perks the player has of those the options name ({@code perk:<id>}).
     */
    public record Facts(boolean child, boolean spouse, boolean playerMarried, boolean listenerTaken, boolean shop, int regard,
                        Set<String> perks) {
        public Facts {
            perks = Set.copyOf(perks);
        }

        public Facts(boolean child, boolean spouse, boolean playerMarried, boolean listenerTaken, boolean shop, int regard) {
            this(child, spouse, playerMarried, listenerTaken, shop, regard, Set.of());
        }
    }

    /** A condition naming a skill perk the player must have. */
    public static final String PERK = "perk:";

    private TalkRules() {}

    /** The perks the options name ({@code perk:<id>}), so the glue asks the player for those alone. */
    public static Set<String> perksNamed(List<Option> options) {
        Set<String> out = new java.util.TreeSet<>();
        for (Option o : options) for (String c : o.when()) if (c.startsWith(PERK)) out.add(c.substring(PERK.length()));
        return out;
    }

    /** The options that show, in order. Unknown conditions hide an option rather than show it by mistake. */
    public static List<Option> visible(List<Option> options, Facts f) {
        return options.stream().filter(o -> o.when().stream().allMatch(c -> holds(c, f)))
                .sorted(Comparator.comparingInt(Option::order).thenComparing(Option::id)).toList();
    }

    /**
     * {@code adult}, {@code child}, {@code spouse}, {@code not_spouse}, {@code single} (neither of you is married),
     * {@code shop} (they keep one and are awake), {@code regard:<level>} (at least that Commons relationship level, e.g. {@code regard:trusted}),
     * or {@code perk:<id>} (the player has that skill perk, e.g. {@code perk:gossip.name_drop}).
     */
    public static boolean holds(String condition, Facts f) {
        return switch (condition) {
            case "adult" -> !f.child();
            case "child" -> f.child();
            case "spouse" -> f.spouse();
            case "not_spouse" -> !f.spouse();
            case "single" -> !f.playerMarried() && !f.listenerTaken();
            case "shop" -> f.shop();
            default -> {
                if (condition.startsWith(PERK)) yield f.perks().contains(condition.substring(PERK.length()));
                if (!condition.startsWith("regard:")) yield false;
                try {
                    Relationship.Level at = Relationship.Level.valueOf(condition.substring(7).toUpperCase(Locale.ROOT));
                    yield f.regard() >= at.from;
                } catch (IllegalArgumentException e) {
                    yield false;
                }
            }
        };
    }
}
