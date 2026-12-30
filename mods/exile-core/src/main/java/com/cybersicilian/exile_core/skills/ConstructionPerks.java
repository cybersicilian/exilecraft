package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.RoomScore;
import com.cybersicilian.exile.rules.RoomSummary;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;

/**
 * Construction's perks on the home score (#2421), applied where {@code house.Houses} scores the owner's rooms.
 * <ul>
 *   <li><b>Leaded Lights</b>: each glazed window counts twice when a room's light is read.</li>
 *   <li><b>Skylights</b>: a room with glass under open sky in its shell ({@code RoomClimate.Effects#skyGlass}) reads
 *       as fully lit, lamps or none.</li>
 *   <li><b>Heirloom</b>: the best single piece of furniture in each room counts twice; the furnishing pieces only,
 *       since what decoration counts for is the Realtor's call.</li>
 * </ul>
 * A home is often rescanned while its owner is away; the perks they held when last seen hold for it then.
 */
public final class ConstructionPerks {
    public static final String HEIRLOOM = "construction.heirloom",
            LEADED_LIGHTS = "construction.leaded_lights",
            SKYLIGHTS = "construction.skylights";

    /** What each window adds to a room's light ({@code RoomScore.of}: 0.6 + 0.1 a light or window, to 1). */
    static final double PER_WINDOW = 0.1;

    /** The owner's perks that touch how their rooms score. */
    public record Builder(boolean heirloom, boolean leadedLights, boolean skylights, boolean tapestry) {
        public Builder(boolean heirloom, boolean leadedLights, boolean skylights) {
            this(heirloom, leadedLights, skylights, false);
        }
        public static final Builder NONE = new Builder(false, false, false);
    }

    private static final Map<UUID, Builder> LAST_SEEN = new ConcurrentHashMap<>();

    private ConstructionPerks() {}

    /** The perks of the home's owner ({@code character}): read from {@code owner} when awake, else as last seen. */
    public static Builder of(UUID character, @Nullable ServerPlayer owner) {
        if (owner == null) return LAST_SEEN.getOrDefault(character, Builder.NONE);
        Builder b = new Builder(ExileSkills.has(owner, HEIRLOOM), ExileSkills.has(owner, LEADED_LIGHTS), ExileSkills.has(owner, SKYLIGHTS),
                TailoringPerks.tapestryBonus(owner) > 0);
        LAST_SEEN.put(character, b);
        return b;
    }

    /** The room's score with its light read the builder's way (Leaded Lights, Skylights); unchanged without them. */
    public static RoomScore lit(RoomScore s, RoomSummary summary, Builder b) {
        if (b.tapestry()) s = s.withTapestry();
        double light = s.light();
        if (b.leadedLights()) light = Math.min(1.0, light + PER_WINDOW * summary.windows());
        if (b.skylights() && summary.climate().skyGlass() > 0) light = 1.0;
        if (light == s.light()) return s;
        return new RoomScore(s.quality(), s.aesthetics(), s.size(), light, s.finish(), s.litter(), s.parts());
    }

    /** Heirloom: what the room's best furnishing piece adds once more, on the room's own terms; 0 without the perk. */
    public static double heirloom(RoomScore s, Builder b) {
        if (!b.heirloom()) return 0;
        double best = 0;
        for (RoomScore.Part p : s.parts()) {
            if (!p.aesthetic()) best = Math.max(best, s.share(p, p.best().spec().value()));
        }
        return best;
    }
}
