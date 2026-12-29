package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_core.defense.FortAlarm;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Guard sightings muster the town but never redirect the next wave like a player lure. */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class WatchtowerAlarm {
    private WatchtowerAlarm() {}

    @SubscribeEvent
    public static void spotted(FortAlarm event) {
        if (event.level.getBlockEntity(event.bell) instanceof AlarmBellBlockEntity)
            Alarms.ring(event.level,event.bell);
    }
}
