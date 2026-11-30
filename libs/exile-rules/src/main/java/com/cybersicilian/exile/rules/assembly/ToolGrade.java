package com.cybersicilian.exile.rules.assembly;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import java.util.List;

/**
 * A tool's grade: half from its parts, half from how well it was put together (Ian, 2026-11-29: "part of the quality
 * is how well it all lines up and is assembled"). The parts' half is the mean of their grades, a part nobody worked
 * by hand (cast, pressed, from the part builder) counting as {@link ForgeQuality#PLAIN}; the fit is
 * {@link Fitting#grade}. The two are averaged and rounded half down, so a masterwork tool needs masterwork-grade
 * parts and a straight fit, and a sloppy fit spoils good parts.
 */
public final class ToolGrade {
    private ToolGrade() {
    }

    /** The mean grade of the parts, as a fractional ordinal; Plain for no parts. */
    public static double partsMean(List<ForgeQuality> parts) {
        if (parts.isEmpty()) {
            return ForgeQuality.PLAIN.ordinal();
        }
        double sum = 0;
        for (ForgeQuality q : parts) {
            sum += q.ordinal();
        }
        return sum / parts.size();
    }

    /** The grade of a tool built from these parts with this fit. */
    public static ForgeQuality of(List<ForgeQuality> parts, ForgeQuality fit) {
        return round((partsMean(parts) + fit.ordinal()) / 2.0);
    }

    /**
     * The grade of gear that is not fitted by hand (armor, arrows and whatever else the Tinker Station still builds):
     * the parts' mean alone.
     */
    public static ForgeQuality ofParts(List<ForgeQuality> parts) {
        return round(partsMean(parts));
    }

    /** A fractional ordinal rounded half down, clamped to the grades. */
    static ForgeQuality round(double ordinal) {
        int index = (int) Math.ceil(ordinal - 0.5);
        return ForgeQuality.values()[Math.max(0, Math.min(ForgeQuality.MASTERWORK.ordinal(), index))];
    }
}
