package com.cybersicilian.exile_wilderness.world.border;

import net.minecraft.world.level.border.WorldBorder;

/**
 * A world border that is a disc: the circle inscribed in vanilla's square (radius half the size, same centre). With
 * the disc on, everything vanilla asks the border (may a block go here, how far to the edge, where does a portal exit
 * land) answers for the circle; the square stays as the outer backstop and the wall a client draws. Implemented on
 * {@link WorldBorder} by DiscBorderMixin; set per level by {@link DimensionBorders}.
 */
public interface DiscBorder {
    void exile$setDisc(boolean disc);

    boolean exile$disc();

    /** The border as a disc, or null when this border has the disc off. */
    static DiscBorder of(WorldBorder border) {
        return border instanceof DiscBorder d && d.exile$disc() ? d : null;
    }

    /** How far (x, z) lies inside the disc: the radius less the distance from the centre (negative outside). */
    static double inside(WorldBorder border, double x, double z) {
        double dx = x - border.getCenterX();
        double dz = z - border.getCenterZ();
        return border.getSize() / 2 - Math.sqrt(dx * dx + dz * dz);
    }
}
