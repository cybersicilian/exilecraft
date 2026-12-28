package com.cybersicilian.exile_core.compat.weathering;

import com.cybersicilian.exile_core.house.RoomWeathering;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Immersive Weathering in the pack (docs/progression/families/weathering.md); the mixins are in mixin.compat.weathering. */
public final class WeatheringCompat {
    public static final String MODID = "immersive_weathering";

    private WeatheringCompat() {}

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(DampTwins.INSTANCE));
        RoomWeathering.installWeathering(DampTwins.INSTANCE::next);
        WovenMends.init(game);                                                       // #648
        game.addListener((AddReloadListenerEvent e) -> e.addListener(LeafPileTwins.INSTANCE));   // #651
    }
}
