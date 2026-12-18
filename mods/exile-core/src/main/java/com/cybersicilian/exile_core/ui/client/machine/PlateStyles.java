package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Per-era plate style overrides (#705). Empty by default, so Core's looks draw. Client thread only. */
public final class PlateStyles {
    private static final Map<Era, PlateStyle> STYLES = new EnumMap<>(Era.class);

    private PlateStyles() {}

    /** Replaces the style for {@code era}; a later registration wins. Call from client setup. */
    public static void register(Era era, PlateStyle style) { STYLES.put(era, style); }

    public static Optional<PlateStyle> of(Era era) { return Optional.ofNullable(STYLES.get(era)); }
}
