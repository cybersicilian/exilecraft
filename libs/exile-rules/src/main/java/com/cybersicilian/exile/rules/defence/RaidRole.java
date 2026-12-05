package com.cybersicilian.exile.rules.defence;

import java.util.Locale;

/**
 * What a raider does besides fighting, one list for the nightly bands and the invasions (docs/invasions-and-defense.md,
 * "Roles, shared with the bands"; #555). Each role asks one thing of a town's defence, answered by something built:
 *
 * <ul>
 *   <li>{@link #FIGHTER}: marches on the target and fights what it meets; walls and guns answer it.</li>
 *   <li>{@link #RANGED}: shoots from outside reach; guns that outrange it answer it.</li>
 *   <li>{@link #SHIELD}: raises a shield against the turrets' shots; it is brought where the guns are thick.</li>
 *   <li>{@link #BREACHER}: breaks soft blocks (doors, planks, glass) in its way; stone holds.</li>
 *   <li>{@link #CLIMBER}: climbs any wall face; a lip at the top stops it.</li>
 *   <li>{@link #SAPPER}: digs under the wall through blocks softer than stone bricks; a deep footing, water or lava stops it.</li>
 *   <li>{@link #FLIER}: flies over walls; roofs and guns that pick fliers answer it.</li>
 *   <li>{@link #THIEF}: takes a stack from the stores and runs; strongboxes answer it.</li>
 *   <li>{@link #ARSONIST}: throws fire at what burns; stone roofs and water answer it.</li>
 *   <li>{@link #LANDER}: comes ashore at its own landing point; a sea wall or a harbour boom answers it.</li>
 *   <li>{@link #ERUPTER}: bursts up out of the earth inside a smoky town; a built floor answers it.</li>
 *   <li>{@link #BOMBARD}: shells the walls from beyond the guns' reach; a sortie or counter-fire answers it.</li>
 * </ul>
 *
 * The first three are the line, the body of a force: every muster keeps a share of them ({@link Muster#CORE}), so a
 * town that has answered every specialist still has a fight. No Minecraft types.
 */
public enum RaidRole {
    FIGHTER(true), RANGED(true), SHIELD(true),
    BREACHER(false), CLIMBER(false), SAPPER(false), FLIER(false), THIEF(false), ARSONIST(false),
    LANDER(false), ERUPTER(false), BOMBARD(false);

    private final boolean line;

    RaidRole(boolean line) {
        this.line = line;
    }

    /** A line role (fighter, archer, shield bearer): the body of a force, not a specialist. */
    public boolean line() {
        return line;
    }

    /** Its id in data files: {@code "climber"}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Parses a data file's id ({@code "climber"}); throws {@link IllegalArgumentException} naming anything else. */
    public static RaidRole parse(String id) {
        try {
            return valueOf(id.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("unknown raid role: " + id);
        }
    }
}
