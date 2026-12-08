package com.hbm.ntm.rbmk.sim;

import java.util.Locale;

/**
 * The column set (plan § 2.1), each a block of its own with the upstream tile entity it comes from. {@link #role} is
 * upstream's {@code RBMKNeutronHandler.RBMKType}: how a neutron stream meets the column.
 */
public enum ColumnType {
    /** {@code TileEntityRBMKRod}: holds one fuel rod; burns on the flux it catches and sends flux four ways. Or a breeder rod, which only catches (#2775). */
    FUEL(Role.ROD),
    /** {@code TileEntityRBMKControlManual}: driven by the console's lever. Inserting from high up surges first. */
    CONTROL(Role.CONTROL),
    /** {@code TileEntityRBMKControlAuto}: follows the column's heat between the keypad's two settings. */
    CONTROL_AUTO(Role.CONTROL),
    /** {@code TileEntityRBMKModerator}: graphite; slows fast neutrons. */
    MODERATOR(Role.MODERATOR),
    /** {@code TileEntityRBMKReflector}: sends a stream back to the rod it came from. */
    REFLECTOR(Role.REFLECTOR),
    /** {@code TileEntityRBMKAbsorber}: stops a stream and turns it into heat. */
    ABSORBER(Role.ABSORBER),
    /** {@code TileEntityRBMKBoiler}: here a Create boiler heater; draws the column's heat into the tank above. */
    BOILER(Role.OTHER),
    /** {@code TileEntityRBMKOutgasser}: irradiates lithium into tritium and bismuth into polonium. */
    OUTGASSER(Role.OUTGASSER),
    /** {@code TileEntityRBMKStorage}: three rod slots that only cool. */
    STORAGE(Role.OTHER),
    /** {@code rbmk_blank}: a plain column that carries heat and nothing else. */
    BLANK(Role.OTHER);

    /** Upstream {@code RBMKType}. */
    public enum Role { ROD, MODERATOR, CONTROL, REFLECTOR, ABSORBER, OUTGASSER, OTHER }

    public final Role role;

    ColumnType(Role role) { this.role = role; }

    /** The column's block id path, {@code rbmk_<type>}. */
    public String id() { return "rbmk_" + name().toLowerCase(Locale.ROOT); }

    /** Rod slots it has: one for fuel, three in storage, none elsewhere. */
    public int rodSlots() { return this == FUEL ? 1 : this == STORAGE ? 3 : 0; }
}
