package com.cybersicilian.exile_core.food;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/**
 * Table effects (Skills and perks tab, third draft: dishes carry table effects, never skill boosts). A dish's work
 * verb, such as {@code steady_hands} (no wobble in the forging game), {@code green_thumb} (replant as you harvest),
 * {@code taut_line} (a bite never gets away), {@code warm_belly} (no chill from weather), {@code sure_foot}
 * (no slipping on ice or mud) or {@code keen_nose} (smell forage and truffles nearby), is recorded on the diner when
 * eaten. The systems each effect changes read it here: green_thumb in HarvestEvents, warm_belly in WeatherHazards,
 * keen_nose in {@link KeenNose}, taut_line in {@link TautLine}, steady_hands in Exile Tinkers' assembly, sure_foot
 * in {@link SureFoot} (synced to the client for ice friction, #827). Those six follow what a dish is called; the six
 * cuisine verbs (#2191: stone_brow, grave_blood, sea_legs, bee_friend, thorn_walk, strong_gut) follow its kitchen and
 * act in {@link TableVerbs}. docs/kitchen-by-hand.md § Table effects lists all twelve.
 *
 * <p>The late tables (docs/late-tables.md) add verbs that only their own dishes carry: {@code jaw_walk} (the Deep
 * Table, Act 6) and {@code light_bones} (the Void Table, Act 8). They are verbs of their own, given by nothing else
 * (Ian, 2026-12-14: not a knack's verb on loan). They are in {@link #LATE}, not {@link #ALL}, so a cook's
 * signature can't put them on an early dish.
 */
public final class TableEffects {
    public static final String STEADY_HANDS = "steady_hands";
    public static final String GREEN_THUMB = "green_thumb";
    public static final String TAUT_LINE = "taut_line";
    public static final String WARM_BELLY = "warm_belly";
    public static final String SURE_FOOT = "sure_foot";
    public static final String KEEN_NOSE = "keen_nose";
    public static final String STONE_BROW = "stone_brow";
    public static final String GRAVE_BLOOD = "grave_blood";
    public static final String SEA_LEGS = "sea_legs";
    public static final String BEE_FRIEND = "bee_friend";
    public static final String THORN_WALK = "thorn_walk";
    public static final String STRONG_GUT = "strong_gut";
    /** The Deep Table (Act 6): the Otherside's sculk jaws don't close on you. */
    public static final String JAW_WALK = "jaw_walk";
    /** The Void Table (Act 8): when a shulker's lift lets go of you, you drift down. */
    public static final String LIGHT_BONES = "light_bones";

    /** Every table effect, in the order the kitchen panel's signature settings list them (#1822). */
    public static final List<String> ALL = List.of(STEADY_HANDS, GREEN_THUMB, TAUT_LINE, WARM_BELLY, SURE_FOOT, KEEN_NOSE,
            STONE_BROW, GRAVE_BLOOD, SEA_LEGS, BEE_FRIEND, THORN_WALK, STRONG_GUT);

    /** The late tables' verbs, carried only by their own dishes (never a signature's choice). */
    public static final List<String> LATE = List.of(JAW_WALK, LIGHT_BONES);

    private TableEffects() {}

    /** Whether a table effect from a dish is active on the player now. */
    public static boolean has(ServerPlayer player, String id) {
        return player.getData(ExileFood.STATE).hasTableEffect(id, player.level().getGameTime());
    }
}
