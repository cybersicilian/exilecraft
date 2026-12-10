package com.cybersicilian.exile.rules;

import java.util.EnumSet;
import java.util.Set;

/**
 * A crop's climate band (#3006, from #21): the warmth and wetness bands ({@link RoomClimate.Warmth},
 * {@link RoomClimate.Wetness}) it grows at full speed in. Outside them it is a soft gate, never a lock: the crop keeps
 * only a share of its growth chances ({@link #growth}). The bands and which crops belong to them are data
 * ({@code data/<ns>/exile/crop_bands/*.json}); a greenhouse that fits the band, or a formed one, makes up the difference.
 *
 * @param id      the band's name in the data: warm, hot-humid, cold, desert, beach
 * @param warmth  the warmth bands it fits
 * @param wetness the wetness bands it fits
 */
public record CropBand(String id, Set<RoomClimate.Warmth> warmth, Set<RoomClimate.Wetness> wetness) {
    /** The share of growth a crop keeps outside its band when the data names none. */
    public static final double DEFAULT_OUTSIDE = 0.5;

    public CropBand {
        warmth = warmth.isEmpty() ? EnumSet.allOf(RoomClimate.Warmth.class) : EnumSet.copyOf(warmth);
        wetness = wetness.isEmpty() ? EnumSet.allOf(RoomClimate.Wetness.class) : EnumSet.copyOf(wetness);
    }

    /** Whether a climate reading lies in the band. */
    public boolean fits(RoomClimate.Reading r) {
        return warmth.contains(r.warmth()) && wetness.contains(r.wetness());
    }

    /** The share of growth chances kept at {@code here}: all of them in the band, {@code outside} (0-1) out of it. */
    public double growth(RoomClimate.Reading here, double outside) {
        return fits(here) ? 1.0 : Math.max(0.0, Math.min(1.0, outside));
    }
}
