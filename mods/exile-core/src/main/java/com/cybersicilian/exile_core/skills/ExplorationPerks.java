package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.server.level.ServerPlayer;

/**
 * Exploration's naturalist perks on the bestiary (#2421), asked by {@code bestiary.Bestiary} and
 * {@code bestiary.SketchingKitItem}:
 * <ul>
 *   <li><b>Field Sketch</b>: the sketching kit reaches {@value #SKETCH_REACH_FACTOR} times as far, so a creature is drawn
 *       from well outside the distance at which it would notice you.</li>
 *   <li><b>Field Notes</b>: a creature's weaknesses show on its page from stage {@value #NOTES_STAGE} of study.</li>
 * </ul>
 */
public final class ExplorationPerks {
    public static final String FIELD_SKETCH = "exploration.field_sketch", FIELD_NOTES = "exploration.field_notes";
    static final double SKETCH_REACH_FACTOR = 2;
    /** The study stage at which Field Notes shows weaknesses. */
    public static final int NOTES_STAGE = 2;

    private ExplorationPerks() {}

    /** The sketching kit's reach for {@code p}, given the configured {@code reach}. */
    public static double sketchReach(ServerPlayer p, double reach) {
        return NicheActs.real(p) && ExileSkills.has(p, FIELD_SKETCH) ? reach * SKETCH_REACH_FACTOR : reach;
    }

    /** Whether {@code p}'s page at study stage {@code stage} shows the creature's weaknesses through Field Notes. */
    public static boolean notesWeakness(ServerPlayer p, int stage) {
        return stage >= NOTES_STAGE && ExileSkills.has(p, FIELD_NOTES);
    }
}
