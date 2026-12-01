package com.cybersicilian.exile_core.paint.client;

/**
 * A Flywheel instance that can be painted: every {@code ColoredLitInstance} (Flywheel's transformed and oriented
 * instances, and all of Create's: rotating, scroll, fluid), through {@code mixin/compat/flywheel}. It keeps the colour
 * its visual set, so a repaint or a visual's own recolour (Create's overstress flash) never compounds.
 */
public interface PaintableInstance {
    /** Draw with {@code paint} (0 undoes it); {@code worldLight} is the light to fall back to when Glow comes off. */
    void exile$paint(int paint, int worldLight);
}
