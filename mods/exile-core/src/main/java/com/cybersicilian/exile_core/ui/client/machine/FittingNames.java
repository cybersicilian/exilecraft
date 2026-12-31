package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelKnowledge;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Private names supplement a public operation or reading. Never decide a gate
 * by a translated title, or put viewer-specific text in the shared cabinet. */
final class FittingNames {
    private FittingNames() {}

    static String type(MachinePanel.Gauge gauge) {
        return type(gauge.unit(),gauge.kind());
    }

    static String type(String unit,Cue.Gauge kind) {
        return switch (unit.substring(unit.lastIndexOf('.')+1).toLowerCase(Locale.ROOT)) {
            case "fe", "joules" -> "charge";
            case "mb" -> "tank";
            case "mb_tick", "mb_minute" -> "flow";
            case "rpm" -> "speed";
            case "celsius","temperature","kelvin","degrees" -> "heat";
            default -> switch(kind) {
                case WEAR -> "wear";
                case HEAT -> "heat";
                case TIME,PROGRESS -> "cycle";
                case WATER -> "tank";
                case FUEL -> "fuel";
                case LIFE -> "condition";
                case FILL -> "indicator";
            };
        };
    }

    static Component lookup(StudyBook book,String key,MachinePanel.Era era,String plan,PanelKnowledge reader) {
        var title=book.identify(key,era,plan,reader);
        if(title==null && key.startsWith("part_"))title=book.identify("work",era,plan,reader);
        return title==null?null:Component.translatable(title);
    }

    /** Keep the phrase with the most detail, once. For instance, "Stop Button"
     * already includes "Stop", while a rotary selector can govern many settings. */
    static Component join(Component a,Component b) {
        if(a==null) return b;
        if(b==null) return a;
        String l=a.getString().strip().toLowerCase(Locale.ROOT);
        String r=b.getString().strip().toLowerCase(Locale.ROOT);
        if(l.isEmpty() || contains(r,l)) return b;
        if(r.isEmpty() || contains(l,r)) return a;
        return Component.translatable("exile_core.display.identify",a,b);
    }
    private static boolean contains(String phrase,String label) {
        return (" "+phrase+" ").contains(" "+label+" ");
    }
}
