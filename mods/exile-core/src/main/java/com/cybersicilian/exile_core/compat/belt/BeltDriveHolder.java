package com.cybersicilian.exile_core.compat.belt;

import org.jetbrains.annotations.Nullable;

/**
 * A Create belt segment's drive (#2383), kept by {@code mixin/compat/create/BeltDriveMixin}: the drive pulley fitted at
 * this segment, if any, and on every segment of a driven belt the speed the pulley runs it at, saved and sent to
 * clients with the belt's own data so both sides move items, riders and the texture alike.
 */
public interface BeltDriveHolder {
    /** The drive pulley fitted at this segment, or null. */
    @Nullable DrivePulley exile$pulley();

    void exile$setPulley(@Nullable DrivePulley pulley);

    /** Whether a drive pulley runs the belt this segment is part of. */
    boolean exile$driven();

    /** The speed the drive runs this segment at, RPM, signed; meaningful only while {@link #exile$driven()}. */
    float exile$driveRpm();

    void exile$setDrive(boolean driven, float rpm);
}
