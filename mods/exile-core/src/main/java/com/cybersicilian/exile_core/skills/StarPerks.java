package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Stargazing's Lunar Calendar (#1821): at each dusk the holder's Ledger Diary updates with the moon's phase for the
 * next seven nights, tonight first, by the overworld's clock (the moon every dimension shares,
 * {@link Sky#vanillaMoonPhase}): a werewolf's full moon, an alchemist's moon-bound working
 * ({@code crafting/SkyWorkings}) can be planned for.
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
        LedgerNotes.source(StarPerks::diaryNote);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || !NicheActs.real(p)) return;
        ServerLevel clock = p.server.overworld();
        long time = clock.getDayTime(), day = Math.floorDiv(time, DAY);
        if (Math.floorMod(time, DAY) < DUSK) return;
        CompoundTag d = p.getPersistentData();
        if (d.getLong(TOLD) == day + 1 || !ExileSkills.has(p, LUNAR_CALENDAR)) return;
        d.putLong(TOLD, day + 1);   // 0 means never, so the day is kept one up
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.4F, 1.5F);
    }

    private static List<LedgerNotes.Note> diaryNote(ServerPlayer p) {
        if (!ExileSkills.has(p, LUNAR_CALENDAR)) return List.of();
        long day = Math.floorDiv(p.server.overworld().getDayTime(), DAY);
        return List.of(new LedgerNotes.Note("exile_core.stargazing.calendar.note",
                WorldCalendar.today(p.server), List.of(phases(day))));
    }

    private static Component phases(long day) {
        MutableComponent line = Component.empty();
        for (int i = 0; i < NIGHTS; i++) {
            int phase = Sky.vanillaMoonPhase((day + i) * DAY);
            line.append(Component.translatableWithFallback("exile_core.stargazing.phase." + phase, PHASES[phase]));
            if (i < NIGHTS - 1) line.append(", ");
        }
        return line;
    }

    /** The next seven nights from the night of {@code day}, tonight first. */
    static Component calendar(long day) {
        return Component.translatableWithFallback("exile_core.stargazing.calendar", "The moon, tonight on:")
                .copy().append(" ").append(phases(day));
    }
}
