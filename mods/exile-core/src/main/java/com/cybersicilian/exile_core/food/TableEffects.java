package com.cybersicilian.exile_core.food;

import net.minecraft.server.level.ServerPlayer;

/**
 * Table effects (Skills and perks tab, third draft: dishes carry table effects, never skill boosts). A dish's work
 * verb, such as {@code steady_hands} (no wobble in the forging game), {@code green_thumb} (replant as you harvest),
 * {@code taut_line} (a bite never gets away), {@code warm_belly} (no chill from weather), {@code sure_foot}
 * (no slipping on ice or mud) or {@code keen_nose} (smell forage and truffles nearby), is recorded on the diner when
 * eaten. The systems each effect changes read it here: green_thumb in HarvestEvents, warm_belly in WeatherHazards,
 * keen_nose in {@link KeenNose}, taut_line in {@link TautLine}, steady_hands in Exile Tinkers' assembly, sure_foot
 * in {@link SureFoot} (synced to the client for ice friction, #827).
 */
public final class TableEffects {
    public static final String STEADY_HANDS = "steady_hands";
    public static final String GREEN_THUMB = "green_thumb";
    public static final String TAUT_LINE = "taut_line";
    public static final String WARM_BELLY = "warm_belly";
    public static final String SURE_FOOT = "sure_foot";
    public static final String KEEN_NOSE = "keen_nose";

    private TableEffects() {}

    /** Whether a table effect from a dish is active on the player now. */
    public static boolean has(ServerPlayer player, String id) {
        return player.getData(ExileFood.STATE).hasTableEffect(id, player.level().getGameTime());
    }
}
