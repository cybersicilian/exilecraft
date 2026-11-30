package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_core.pollution.PollutionService;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * The Herbalist's verb ({@code exile_commons:read_air}), her Status button as Terraria's Dryad has: reads the
 * town's air, from the pollution around its centre, in one of four lines (clean, hazy, souring, choked). Their seed
 * wares that grow wild around the town are not sold there ({@code native} on a ware), so they deal in other
 * climates' seeds.
 */
final class ReadAir implements Verb {
    /** The air read: this many chunks around the town's centre. */
    private static final int CHUNKS = 4;

    @Override
    public Component press(Context c) {
        double pressure = PollutionService.INSTANCE.pressure(c.level(), c.town().center, CHUNKS);
        return Component.translatable("exile_commons.verb.read_air." + VerbRules.air(pressure).name().toLowerCase(Locale.ROOT));
    }
}
