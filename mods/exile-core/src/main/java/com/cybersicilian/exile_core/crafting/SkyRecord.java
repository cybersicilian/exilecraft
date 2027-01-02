package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.sky.CelestialEvents;
import com.cybersicilian.exile.rules.sky.SkyCalibration;
import com.cybersicilian.exile.rules.sky.SkyForecast;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** A field note on paper. It grants no research, item unlock or crafting bypass. */
final class SkyRecord {
    private SkyRecord() {}
    private static Component line(String key, Object... args) {
        return Component.translatable("exile_core.survey.sight." + key, args);
    }

    static ItemStack create(ServerLevel level, BlockPos eye, SkyPlate.Reading r, SkyPlate.Mode mode, JsonObject rules) {
        var sheet = new ItemStack(Items.PAPER);
        sheet.set(DataComponents.ITEM_NAME, line("title." + mode.id()));
        var notes = new ArrayList<Component>();
        long local = LocalSky.solarTickOfDayAt(level, eye);
        int minute = (int) ((local * 1440 / SkyCalibration.DAY_TICKS + 360) % 1440);
        notes.add(line("when", LocalSky.localDayAt(level, eye) + 1,
                String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60), line("moon." + r.phase())));
        double angle = SkyForecast.compass(r.ray());
        Component bearing = Double.isNaN(angle) ? line("zenith") : line("bearing", Math.round(angle) % 360);
        notes.add(line("direction", line("target." + r.target()), bearing, Math.round(r.ray().altitude())));
        switch (mode) {
            case NAVIGATION -> notes.add(line("navigate", line("target." + r.target())));
            case CALENDAR -> {
                int days = Math.floorMod(-r.phase(), SkyCalibration.MOON_PHASES);
                notes.add(days == 0 ? line("full") : line("to_full", days));
                double tide = CelestialEvents.tide(local, r.phase());
                notes.add(line("tide", Math.round(tide * 100),
                        line("current." + CelestialEvents.current(local, r.phase()).name().toLowerCase(Locale.ROOT))));
            }
            case SIGHT -> {
                notes.add(line("solar", Math.round(r.view().sunAltitude()), Math.round(r.view().moon().altitude())));
                notes.add(line("covered", percent(CelestialEvents.obscured(r.view().sun(), r.view().moon()))));
            }
            case ALIGNMENT -> {
                double cosine = Math.clamp(r.view().sun().dot(r.view().moon()), -1., 1.);
                notes.add(line("separation", Math.round(Math.toDegrees(Math.acos(cosine)))));
                addForecast(level, eye, notes);
                for (String key : List.of("book", "crystal", "chart")) {
                    var entry = rules.get(key);
                    if (entry == null || !entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) continue;
                    var id = ResourceLocation.tryParse(entry.getAsString());
                    if (id == null) continue;
                    var rule = SkyWorkings.INSTANCE.rule(id);
                    if (rule != null) notes.add(line(rule.holds(level, eye) ? "aligned" : "closed", line(key)));
                }
            }
        }
        sheet.set(DataComponents.LORE, new ItemLore(notes));
        return sheet;
    }

    private static void addForecast(ServerLevel level, BlockPos eye, List<Component> notes) {
        var frame = LocalSky.frame(level);
        if (frame == null) return;
        var site = Geo.at(frame, (eye.getX() & ~15) + 8, 0, (eye.getZ() & ~15) + 8);
        SkyForecast.next(LocalSky.moment(level, level.getDayTime()), LocalSky.dayOfYear(level),
                        site.latitude(), site.longitude())
                .ifPresentOrElse(p -> notes.add(line("eclipse", percent(p.cover()), p.ticksAhead())),
                        () -> notes.add(line("no_forecast")));
    }

    private static long percent(double fraction) { return Math.round(fraction * 100); }
}
