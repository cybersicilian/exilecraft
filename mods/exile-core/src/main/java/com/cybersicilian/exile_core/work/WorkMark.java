package com.cybersicilian.exile_core.work;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What a Work Crate's charcoal-marked lid says: what goes into its station, or what comes out of it. */
public enum WorkMark implements StringRepresentable {
    IN, OUT;

    public WorkMark next() {
        return this == IN ? OUT : IN;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
