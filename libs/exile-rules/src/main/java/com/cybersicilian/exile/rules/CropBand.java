package com.cybersicilian.exile.rules;

import java.util.EnumSet;
import java.util.Set;

/**
 * A crop's climate band (#3006, from #21): the warmth and wetness bands ({@link RoomClimate.Warmth},
 * {@link RoomClimate.Wetness}) it grows at full speed in. Outside them it is a soft gate, never a lock: the crop keeps
 * only a share of its growth chances ({@link #growth}). The bands and which crops belong to them are data
 * ({@code data/<ns>/exile/crop_bands/*.json}); a greenhouse that fits the band, or a formed one, makes up the difference.
 * The ground under a crop stretches the wetness it reads ({@link Ground}, #475): water and heavy soil one band wetter,
 * sandy soil one drier. A band that takes dry air but not damp is {@link #droughtHardy}: in a dry place its crops need
 * no watering.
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

    /**
     * How far the ground under a crop stretches the wetness band it reads (#475): {@code drier} and {@code wetter}
     * bands either side of the air's. The crop fits if any wetness in that span is in its band, so water and soil only
     * ever help: watering a desert crop never slows it.
     */
    public record Ground(int drier, int wetter) {
        /** Open ground that changes nothing. */
        public static final Ground NONE = new Ground(0, 0);
        /** Drainage at or above this is sandy (reads one drier); at or below {@link #HEAVY} it holds water (one wetter). */
        public static final double SANDY = 2.0, HEAVY = 0.5;

        public Ground {
            drier = Math.max(0, drier);
            wetter = Math.max(0, wetter);
        }

        /**
         * The ground of a crop that is {@code watered} (moist farmland, or standing in water like paddy rice) on a soil
         * that drains at {@code drainage} times the usual (the soil table's; 1 when the soil has none).
         */
        public static Ground of(boolean watered, double drainage) {
            return new Ground(drainage >= SANDY ? 1 : 0, (watered ? 1 : 0) + (drainage <= HEAVY ? 1 : 0));
        }
    }

    /** Whether a climate reading lies in the band. */
    public boolean fits(RoomClimate.Reading r) { return fits(r, Ground.NONE); }

    /** Whether a climate reading lies in the band on {@code ground}: its warmth, and any wetness the ground stretches to. */
    public boolean fits(RoomClimate.Reading r, Ground ground) {
        if (!warmth.contains(r.warmth())) return false;
        RoomClimate.Wetness[] all = RoomClimate.Wetness.values();
        int at = r.wetness().ordinal();
        for (int i = Math.max(0, at - ground.drier()); i <= Math.min(all.length - 1, at + ground.wetter()); i++)
            if (wetness.contains(all[i])) return true;
        return false;
    }

    /** The share of growth chances kept at {@code here}: all of them in the band, {@code outside} (0-1) out of it. */
    public double growth(RoomClimate.Reading here, double outside) { return growth(here, Ground.NONE, outside); }

    /** As {@link #growth(RoomClimate.Reading, double)} on {@code ground}. */
    public double growth(RoomClimate.Reading here, Ground ground, double outside) {
        return fits(here, ground) ? 1.0 : Math.max(0.0, Math.min(1.0, outside));
    }

    /** A band of the dry places (it takes dry air, not damp): its crops need no watering where the air is dry (#475). */
    public boolean droughtHardy() {
        return wetness.contains(RoomClimate.Wetness.DRY) && !wetness.contains(RoomClimate.Wetness.DAMP);
    }
}
