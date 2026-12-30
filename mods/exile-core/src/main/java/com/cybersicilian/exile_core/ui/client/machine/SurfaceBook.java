package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Physical properties are cosmetic. No pack may enlarge reach, select a command or alter a reading. */
record SurfaceBook(double detail, double mechanisms, double zoom, Map<Era, Finish> finishes) {
    record Finish(double relief, double polish, double glass, double glow, double heat, double projection, int light) {}

    static SurfaceBook parse(JsonObject root) {
        var data = root.has("world") ? object(root,"world") : new JsonObject();
        fields(data,"detail","mechanisms","zoom","hearth","mill","foundry","star");
        var values = new EnumMap<Era, Finish>(Era.class);
        for (var era : Era.values()) {
            String key = era.name().toLowerCase(Locale.ROOT);
            var f = data.has(key) ? object(data,key) : new JsonObject();
            fields(f,"relief","polish","glass","glow","heat","projection","light");
            var tint = text(f,"light",switch(era) {
                case HEARTH -> "ffc163";
                case MILL -> "ffe4aa";
                case FOUNDRY -> "ff872e";
                case STAR -> "87f4fa";
            });
            check(tint.matches("[a-fA-F0-9]{6}"),"Bad lamp colour");
            values.put(era,new Finish(number(f,"relief",.35,1.7,1),number(f,"polish",0,1,.43),
                    number(f,"glass",0,1,.75),number(f,"glow",0,1,.48),
                    number(f,"heat",0,1,era==Era.FOUNDRY?.6:0),number(f,"projection",0,1,era==Era.STAR?.8:0),
                    Integer.parseInt(tint,16)));
        }
        double detail = number(data,"detail",2,8,5.5);
        return new SurfaceBook(detail,number(data,"mechanisms",detail,16,10),
                number(data,"zoom",.3,1,.46),Map.copyOf(values));
    }

    Finish finish(Era era) { return finishes.get(era); }
}
