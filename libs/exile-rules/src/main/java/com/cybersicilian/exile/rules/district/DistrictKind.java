package com.cybersicilian.exile.rules.district;

import java.util.Locale;
import java.util.Optional;

/**
 * What a district is for (docs/plans/districts.md § 6): one verb each, done in the world by the trade named here with
 * the tool its data names. A road is drawn as a line and may cross other districts; every other kind owns its cells
 * alone. {@code rgb} tints its ground in the Command Post's view. No Minecraft types.
 */
public enum DistrictKind {
    WOODLOT("fell", "woodcutter", 0x4E8A3A),
    FIELD("sow", "farmer", 0xD8B848),
    MINE("dig", "miner", 0x8A7A6A),
    ROAD("pave", "builder", 0xB0A890),
    RESIDENTIAL("house", "builder", 0xC86848),
    COMMERCIAL("trade", "merchant", 0x4878C8),
    PASTURE("raise", "herder", 0x88C858),
    STOCKPILE("store", "hauler", 0xA07040),
    WORKSHOP("make", "builder", 0x9058B0),
    /** A shore and its water, where fishers stand and cast (docs/townsfolk-jobs.md § Fishery). */
    FISHERY("fish", "fisher", 0x3A8AC8),
    /** Beds, bushes, gourds and cane a player planted, which gardeners pick and keep (§ Garden). */
    GARDEN("pick", "gardener", 0xC85A9A),
    /** Wild land, never fenced, where hunters take game past a breeding pair (§ Hunting ground, #3614). */
    HUNTING_GROUND("hunt", "hunter", 0x7A5A32);

    /** The kind's one verb. */
    public final String verb;
    /** The trade whose people work it. */
    public final String trade;
    /** Its tint in the view, 0xRRGGBB. */
    public final int rgb;

    DistrictKind(String verb, String trade, int rgb) {
        this.verb = verb;
        this.trade = trade;
        this.rgb = rgb;
    }

    /** A road is a drawn line laid over other districts; every other kind owns its cells alone. */
    public boolean crosses() {
        return this == ROAD;
    }

    /** Its save and packet name: {@code woodlot}, {@code field}, ... */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<DistrictKind> of(String id) {
        for (DistrictKind k : values()) if (k.id().equals(id)) return Optional.of(k);
        return Optional.empty();
    }
}
