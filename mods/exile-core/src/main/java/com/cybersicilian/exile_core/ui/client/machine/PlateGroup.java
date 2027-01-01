package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;

import com.cybersicilian.exile_core.hud.client.HudGlyph;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Navigation on a single physical plate. The deck still owns availability, order and drawer state. */
enum PlateGroup {
    WORKING("Work", WORK.mark),
    RESOURCES("Resources", HudGlyph.of(".###.", "#...#", "#####", "#...#", "#####")),
    AUTOMATION("Automation", SETUP.mark),
    DIAGNOSTICS("Diagnostics", METERS.mark);

    final HudGlyph mark;
    private final String title;
    PlateGroup(String title,HudGlyph mark) { this.title=title; this.mark=mark; }
    Component label() {
        return this==WORKING ? WORK.label() : Component.translatableWithFallback(
                "exile_core.machine.group."+name().toLowerCase(Locale.ROOT),title);
    }

    static PlateGroup of(MachinePage page) {
        if (page==WORK) return WORKING;
        if (page==TUNE) return AUTOMATION;
        return page.service==null ? DIAGNOSTICS : page.service.group();
    }

    List<MachinePage> members(List<MachinePage> order) {
        return order.stream().filter(p->of(p)==this).toList();
    }
}
