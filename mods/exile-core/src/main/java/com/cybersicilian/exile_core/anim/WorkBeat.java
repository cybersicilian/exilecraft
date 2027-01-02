package com.cybersicilian.exile_core.anim;

import com.cybersicilian.exile_core.work.StepProcess;
import java.util.Locale;

/**
 * The work verbs the body shows (docs/animation.md § Work and crafting, #2884): one beat of hand work at a station, in a
 * field or on an animal. Each verb is a moment {@code exile:work/<verb>} and a clip {@code exile.work.<verb>}, in first
 * person (Punchy!) and third person (the Moves folder, which townsfolk play through {@code anim/client/WorkPose}). The
 * clips are written by {@code tools/anim/work_clips.py}. Verbs are motions, not stations: the anvil, the spalling stone and the vise all
 * {@link #STRIKE}, so a new station picks a verb and needs no clip of its own.
 */
public enum WorkBeat {
    /** An overhead hammer blow: wind-up high, the blow, the rebound (anvil, assembly bench, spalling stone, vise). */
    STRIKE,
    /** Short mallet or chisel taps at bench height (joinery grid, mason's table, grand assembly table). */
    TAP,
    /** Push and draw of a hand saw (sawhorse). */
    SAW,
    /** A turn of a crank handle (grindstone, crank sawmill, stone saw, stamp mill). */
    CRANK,
    /** Both hands close a bellows (blast furnace, bloomery, cauldron bellows). */
    PUMP,
    /** A paddle or spoon round a vessel (pot, cook's table, leaching tub, cauldron). */
    STIR,
    /** Heel-of-hand presses into dough (prep table). */
    KNEAD,
    /** A pestle ground round a mortar, or a stone held to a wheel (handwork, lapidary). */
    GRIND,
    /** A knife drawn through on a board (cutting board, carving). */
    CUT,
    /** A vessel tipped (crucible, keg tap, retort, ladle). */
    POUR,
    /** Tongs plunge a hot piece into the bath and hold it (quench trough). */
    QUENCH,
    /** A file pushed along a clamped piece (bench vise). */
    FILE,
    /** A heave back on a draw handle (drawing bench, bench vise's draw plate). */
    PULL,
    /** Crouch and strike an igniter at a hatch (kiln, pit kiln). */
    LIGHT,
    /** A cradle rocked back and forth (rocker box). */
    ROCK,
    /** Two hands bind fletching to a shaft (fletching table). */
    BIND,
    /** A quill or stylus writes (arcana bench, scribe's desk). */
    INSCRIBE,
    /** A shuttle thrown and the beater pulled (loom). */
    WEAVE,
    /** A piece set down on a station (a load step). */
    LAY,
    /** A finished piece lifted off a station (a take step). */
    TAKE,
    /** A hand to a machine's control plate, a lean in to read it (multiblock panels). */
    PLATE,
    /** A hoe chopped into soil. */
    TILL,
    /** Seed scattered or set from the palm. */
    SOW,
    /** A crouch, two-handed milking. */
    MILK,
    /** Shears worked along a flank. */
    SHEAR,
    /** Brush strokes along an animal or a gilt critter. */
    BRUSH,
    /** A wide sweep of a butterfly net. */
    NET,
    /** A found specimen lifted and turned in the light (rockhounding). */
    EXAMINE,
    /** Close both hands on a piece, reach out and release (tongs or a bracing tool). */
    CLAMP,
    /** Bring a second ingredient over the first, tip it in and withdraw. */
    TIP_IN;

    /** Temporary pause for work clips, held models and custom hand poses. Gameplay still runs. */
    public static boolean animationsEnabled() {
        return false;
    }

    private static final WorkBeat[] ALL = values();

    private final String id = name().toLowerCase(Locale.ROOT);

    /** The moment's path, {@code work/<verb>} (in the exile namespace: {@link Moves}). */
    public String moment() {
        return "work/" + id;
    }

    /** The clip's name, first and third person: {@code exile.work.<verb>} ({@code PunchySink.clipName}). */
    public String clip() {
        return "exile.work." + id;
    }

    public String id() {
        return id;
    }

    static WorkBeat of(int ordinal) {
        return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null;
    }

    /**
     * The verb a step file's action shows (docs/crafting-stations.md § The step file), so a station worked from its
     * step data, by a player or by a townsperson, shows its steps with no table of its own. {@code FIRE} and
     * {@code WAIT} are the station working by itself and show nothing.
     */
    public static WorkBeat of(StepProcess.Action action) {
        return switch (action) {
            case LOAD -> LAY;
            case TAKE -> TAKE;
            case STRIKE -> STRIKE;
            case POUR -> POUR;
            case TURN -> CRANK;
            case STIR -> STIR;
            case CUT -> CUT;
            case KNEAD -> KNEAD;
            case GRIND -> GRIND;
            case QUENCH -> QUENCH;
            case WEAVE -> WEAVE;
            case INSCRIBE -> INSCRIBE;
            case FIRE, WAIT -> null;
        };
    }

    /**
     * The verb a workshop appliance's stroke shows, by its domain (docs/workshops.md): the lab and kitchen stir their
     * tubs and pots, the apothecary grinds, the carpenter's shop and joinery saw, the textile room weaves, the study
     * writes.
     */
    public static WorkBeat forWorkshop(String domain) {
        String d = domain == null ? "" : domain.substring(domain.indexOf(':') + 1);
        return switch (d) {
            case "apothecary" -> GRIND;
            case "carpenter", "joinery" -> SAW;
            case "textile" -> WEAVE;
            case "arcana" -> INSCRIBE;
            default -> STIR;   // lab, kitchen
        };
    }
}
