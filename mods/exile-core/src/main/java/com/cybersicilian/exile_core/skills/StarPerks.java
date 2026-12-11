package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Stargazing's Lunar Calendar (#1821): at each dusk the holder is told the moon's phase for the next seven nights,
 * tonight first, by the overworld's clock (the moon every dimension shares, {@link Sky#vanillaMoonPhase}): a
 * werewolf's full moon, an alchemist's moon-bound working ({@code crafting/SkyWorkings}) can be planned for.
 */
public final class StarPerks {
    public static final String LUNAR_CALENDAR = "stargazing.lunar_calendar";
    static final String[] PHASES = {"full", "waning gibbous", "last quarter", "waning crescent", "new",
            "waxing crescent", "first quarter", "waxing gibbous"};
    static final long DAY = 24000, DUSK = 12000;
    static final int NIGHTS = 7;
    private static final String TOLD = "exile_lunar_told";

    private StarPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(StarPerks::onTick);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || !NicheActs.real(p)) return;
        ServerLevel clock = p.server.overworld();
        long time = clock.getDayTime(), day = Math.floorDiv(time, DAY);
        if (Math.floorMod(time, DAY) < DUSK) return;
        CompoundTag d = p.getPersistentData();
        if (d.getLong(TOLD) == day + 1 || !ExileSkills.has(p, LUNAR_CALENDAR)) return;
        d.putLong(TOLD, day + 1);   // 0 means never, so the day is kept one up
        p.sendSystemMessage(calendar(day));
    }

    /** The next seven nights from the night of {@code day}, tonight first. */
    static Component calendar(long day) {
        MutableComponent line = Component.translatableWithFallback("exile_core.stargazing.calendar", "The moon, tonight on:");
        for (int i = 0; i < NIGHTS; i++) {
            int phase = Sky.vanillaMoonPhase((day + i) * DAY);
            line.append(" ").append(Component.translatableWithFallback("exile_core.stargazing.phase." + phase,
                    PHASES[phase]));
            if (i < NIGHTS - 1) line.append(",");
        }
        return line;
    }
}
