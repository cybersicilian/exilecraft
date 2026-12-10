package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/exile_core-room_panel.toml} (client): where the room card stands and what it does once folded. Both
 * defaults are the card as it landed (top left, folded card stays); Ian's call on #2454 picks the pack's defaults, and
 * each player can still change their own.
 */
public final class RoomPanelConfig {
    /** Top left of the screen, or centred under the compass bar and any location banner. */
    public enum Placement { TOP_LEFT, UNDER_BANNER }

    /** Once the open card folds: stay as the name and a row of icons, or fade away until the room changes. */
    public enum Folded { STAY, VANISH }

    private static final ModConfigSpec.EnumValue<Placement> PLACEMENT;
    private static final ModConfigSpec.EnumValue<Folded> FOLDED;
    private static final ModConfigSpec.BooleanValue OUTLINE;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        PLACEMENT = b.comment("Where the card of the room you stand in shows: TOP_LEFT, or UNDER_BANNER (top centre, under the compass and the place banner).")
                .defineEnum("placement", Placement.TOP_LEFT);
        FOLDED = b.comment("After the card has shown in full for a few seconds: STAY folded to the room's name and icons, or VANISH until you enter another room.")
                .defineEnum("folded", Folded.STAY);
        OUTLINE = b.comment("Trace the edge of the room's floor for a moment when you walk in, so you see what counts as the room.")
                .define("outline", true);
        SPEC = b.build();
    }

    private RoomPanelConfig() {}

    /** Registers the client file on Core's container; called once from {@link RoomPanel#init}. */
    static void register() {
        ModList.get().getModContainerById(ExileCore.MODID)
                .ifPresent(c -> c.registerConfig(ModConfig.Type.CLIENT, SPEC, "exile_core-room_panel.toml"));
    }

    public static Placement placement() { return get(PLACEMENT); }

    public static Folded folded() { return get(FOLDED); }

    public static boolean outline() { return get(OUTLINE); }

    private static <T> T get(ModConfigSpec.ConfigValue<T> v) {
        try {
            return v.get();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }
}
