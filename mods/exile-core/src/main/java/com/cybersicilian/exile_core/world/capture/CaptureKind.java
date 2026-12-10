package com.cybersicilian.exile_core.world.capture;

/** The three ways to catch water (#475): each its own block, its own source, its own rate. */
public enum CaptureKind {
    /** Rain on its open top or its room's roof. */
    CISTERN("rain_cistern", true),
    /** Dew at dawn, from the night's chill. */
    DEW_CAIRN("dew_cairn", false),
    /** The aquifer under its region. */
    WELL("well", false);

    public final String id;
    /** Whether a bucket or pipe may pour water into it (a cistern is hand-filled too). */
    public final boolean fillable;

    CaptureKind(String id, boolean fillable) {
        this.id = id;
        this.fillable = fillable;
    }
}
