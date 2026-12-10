package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.survey.MapSheets;
import java.util.Objects;

/**
 * How a map pixel is inked, from heights and regions alone (no Minecraft types; the map hook feeds it). Land is
 * hill-shaded as if lit from the north-west, a contour is drawn every so many blocks of height, and borders are inked
 * where one region meets the next (dotted) or one ring meets the next (solid). Contours and borders use the darkest
 * shade, which vanilla's own map drawing never does, so they read as ink rather than ground.
 */
public final class MapInk {
    /** The four shades a map colour comes in, as vanilla's MapColor.Brightness names them. */
    public enum Shade {
        LOW, NORMAL, HIGH, LOWEST
    }

    private MapInk() {
    }

    /** Blocks of height between contours: 16 up close, wider on zoomed-out maps so mountains don't go solid. */
    public static int interval(int blocksPerPixel) {
        return 16 * Math.max(1, blocksPerPixel / 4);
    }

    /**
     * Whether a contour runs through this pixel: a contour height lies between it and the pixel west or north of it.
     * It is drawn on the upper side only, so each contour is one pixel wide.
     */
    public static boolean contour(double here, double west, double north, int interval) {
        int band = Math.floorDiv((int) Math.floor(here), interval);
        return band > Math.floorDiv((int) Math.floor(west), interval) || band > Math.floorDiv((int) Math.floor(north), interval);
    }

    /**
     * Hill-shading lit from the north-west: ground rising toward the light is bright, falling away is dark. As vanilla,
     * the slope is scaled down on zoomed-out maps and dithered (parity is (px + pz) & 1) so the steps don't band.
     */
    public static Shade relief(double here, double west, double north, int blocksPerPixel, int parity) {
        double slope = (here - west + (here - north)) / 2;
        double d = slope * 4.0 / (blocksPerPixel + 4) + (parity - 0.5) * 0.4;
        return d > 0.6 ? Shade.HIGH : d < -0.6 ? Shade.LOW : Shade.NORMAL;
    }

    /** A border: solid where the ring changes, dotted (every other pixel) where only the region does. */
    public static boolean border(Object regionHere, Object regionWest, Object regionNorth, int ringHere, int ringWest,
                                 int ringNorth, int parity) {
        if (ringHere != ringWest || ringHere != ringNorth) {
            return true;
        }
        return parity == 0 && (!Objects.equals(regionHere, regionWest) || !Objects.equals(regionHere, regionNorth));
    }

    /**
     * Whether a pixel already on the map is finer work than an outline-only drawer can do, so that drawer leaves it
     * (#520: a less skilled drawer never overwrites better work; a more skilled one redraws the outline). Finer is any
     * land pixel the outline's own two inks ({@code outlineColour} at NORMAL or LOWEST) can't have made: blank and water
     * pixels are not finer, since the outline draws over blank and vanilla keeps water.
     */
    public static boolean finerThanOutline(int colour, Shade shade, int outlineColour, int waterColour) {
        return MapSheets.finerThanOutline(colour, shade.ordinal(), outlineColour, waterColour);  // shared with the desk's merge (#2973)
    }

    /** The shade for a land pixel: ink on a contour or border, else the relief. */
    public static Shade land(double here, double west, double north, int blocksPerPixel, int parity, boolean onBorder) {
        if (onBorder || contour(here, west, north, interval(blocksPerPixel))) {
            return Shade.LOWEST;
        }
        return relief(here, west, north, blocksPerPixel, parity);
    }
}
