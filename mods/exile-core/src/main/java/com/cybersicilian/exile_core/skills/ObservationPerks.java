package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.bestiary.Bestiary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Observation's perks (#2421). Appraiser and Long Look live on the look-at panel ({@code compat/jade/ObservationJade},
 * {@code ObservationClient}); Long Look is known on the client through {@link FightSync}.
 * <ul>
 *   <li><b>Field Notes</b>: the first look at a creature notes the biome you saw it in; its Bestiary page shows that as
 *       its habitat until study reveals the whole range, and the page is there from that first look.</li>
 * </ul>
 * Tells (a creature's coming blow marked on the panel) and Weak Spot (the part that breaks first) wait in
 * perk_status/deferred.json.
 */
public final class ObservationPerks {
    public static final String FIELD_NOTES = "observation.field_notes", APPRAISER = "observation.appraiser",
            LONG_LOOK = "observation.long_look";

    private ObservationPerks() {}

    /** The look-at panel saw this player look at {@code kind} ("mob:<id>", "block:<id>"). */
    public static void looked(ServerPlayer p, String kind) {
        if (!kind.startsWith("mob:") || !ExileSkills.has(p, FIELD_NOTES)) return;
        ResourceLocation entity = ResourceLocation.tryParse(kind.substring("mob:".length()));
        if (entity == null) return;
        p.level().getBiome(p.blockPosition()).unwrapKey()
                .ifPresent(biome -> Bestiary.studies(p).noteSeen(entity, biome.location().toString()));
    }
}
