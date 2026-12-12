package com.cybersicilian.exile.rules;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.story.Bond;
import java.util.Locale;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Nemesis killer rules (#3376; docs/inspiration/2026-12-06-mobs-for-scaling.md § P9): when a Hollowed or bandit mob
 * kills a player character, it takes a name from {@link Peoples}, a rank scaled by how many times it has struck, and
 * the item it took; Legends keeps a {@link Bond.Kind#NEMESIS} tie between the killer and the character it hunts.
 * Pure Java with no Minecraft dependencies.
 */
public final class NemesisRules {
    public static final String POPULATION = "raiders";

    /** Known Hollowed and bandit entity ids eligible even before datapack faction maps reload in unit/test contexts. */
    private static final Set<String> ELIGIBLE_IDS = Set.of(
            "minecraft:pillager",
            "minecraft:vindicator",
            "minecraft:evoker",
            "minecraft:ravager",
            "irons_artifice:illificer",
            "irons_spellbooks:magehunter_vindicator",
            "exile_frontier:hollowed_defector"
    );

    public enum Rank {
        TRACKER("Tracker", 1.15),
        REAVER("Reaver", 1.30),
        CAPTAIN("Captain", 1.50),
        WARCHIEF("Warchief", 1.75);

        private final String title;
        private final double healthFactor;

        Rank(String title, double healthFactor) {
            this.title = title;
            this.healthFactor = healthFactor;
        }

        public String title() {
            return title;
        }

        public double healthFactor() {
            return healthFactor;
        }
    }

    /** Result of promoting a killer mob against a character. */
    public record Promotion(Ids.PersonId personId, String name, Rank rank, int kills, Bond bond) {}

    private NemesisRules() {}

    /** True when the entity type id belongs to the Hollowed or a bandit/raider kind. */
    public static boolean isEligible(String entityId) {
        if (entityId == null || entityId.isBlank()) return false;
        String id = entityId.toLowerCase(Locale.ROOT);
        if (ELIGIBLE_IDS.contains(id)) return true;
        return id.contains("hollowed") || id.contains("bandit") || id.contains("pillager")
                || id.contains("vindicator") || id.contains("evoker");
    }

    /** Rank matching {@code kills} (clamped at 1..infinity). */
    public static Rank rankForKills(int kills) {
        if (kills >= 4) return Rank.WARCHIEF;
        if (kills == 3) return Rank.CAPTAIN;
        if (kills == 2) return Rank.REAVER;
        return Rank.TRACKER;
    }

    /** Promotes a killer with a Peoples name, incremented kill rank, and a {@link Bond.Kind#NEMESIS} bond. */
    public static Promotion promote(Peoples peoples, long seed, int previousKills, int nextPersonId,
                                    UUID characterId, String entityId, int turn) {
        Peoples table = peoples == null ? Peoples.EMPTY : peoples;
        String drawn = table.person(POPULATION, Sex.ANY, new SplittableRandom(seed));
        String cleanName = (drawn == null || drawn.isBlank() || Peoples.NAMELESS.equals(drawn))
                ? "Unnamed Raider"
                : drawn;
        int kills = Math.max(1, previousKills + 1);
        Rank rank = rankForKills(kills);
        Ids.PersonId pid = new Ids.PersonId(nextPersonId);
        Bond bond = new Bond(characterId, pid, Bond.Kind.NEMESIS, "nemesis", entityId == null ? "" : entityId, turn);
        return new Promotion(pid, cleanName, rank, kills, bond);
    }

    /** Formats a nemesis display title such as {@code "Tracker Vrakgath"}. */
    public static String displayName(String name, Rank rank) {
        String r = rank == null ? Rank.TRACKER.title() : rank.title();
        String n = (name == null || name.isBlank()) ? "Raider" : name;
        return r + " " + n;
    }
}
