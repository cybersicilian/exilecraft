package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** A tab exists only when the host has something to read or operate there. */
enum MachinePage {
    WORK(HudGlyph.DIAL),
    PROCESS(HudGlyph.TALLY),
    METERS(HudGlyph.of("....#", "..#.#", "#.#.#", "#.#.#", "#####")),
    CHECKS(HudGlyph.of("....#", "...#.", "#.#..", ".#...", ".....")),
    TUNE(HudGlyph.of("..#..", "#####", "....#", "#####", "....#")),
    PORTS(HudGlyph.of(".#.#.", ".#.#.", "#####", ".###.", "..#..")),
    JOBS(HudGlyph.TALLY),
    SETUP(HudGlyph.of("..#..", "####.", "..#..", ".####", "..#.."));

    final HudGlyph mark;

    MachinePage(HudGlyph mark) { this.mark = mark; }

    boolean deck() { return this==METERS || this==CHECKS || this==TUNE; }

    static List<MachinePage> pages(MachinePanel p) { return pages(p,null); }
    static List<MachinePage> pages(MachinePanel p,InstrumentDeck deck) {
        var pages = new ArrayList<MachinePage>();
        pages.add(WORK);
        if (p.flow().in().size() > 1 || p.flow().out().size() > 1 || p.gauges().size() > 2
                || p.recipe().selectable() || p.recipe().queue().size() > 1) pages.add(PROCESS);
        if (deck!=null) for (var tab:List.of(METERS,CHECKS,TUNE)) if (deck.has(tab)) pages.add(tab);
        if (!p.ports().isEmpty()) pages.add(PORTS);
        if (!p.jobs().isEmpty()) pages.add(JOBS);
        if (hasSetup(p)) pages.add(SETUP);
        return List.copyOf(pages);
    }

    static boolean hasSetup(MachinePanel p) {
        var u = p.upgrades();
        return !p.settings().isEmpty() || u.slots() > 0 || p.worked() || !p.crew().isEmpty() || !u.fitted().isEmpty() || !u.aboveGrade().isEmpty()
                || !u.accepts().isEmpty();
    }

    Component label() { return tr("tab." + name().toLowerCase(Locale.ROOT)); }

    String count(MachinePanel p) {
        return switch (this) {
            case WORK, PROCESS, METERS, CHECKS, TUNE -> "";
            case PORTS -> Integer.toString(p.ports().size());
            case JOBS -> Long.toString(p.jobs().stream().filter(MachinePanel.Job::stopped).count()) + "/" + p.jobs().size();
            case SETUP -> p.upgrades().slots() > 0 ? p.upgrades().fitted().size() + "/" + p.upgrades().slots() : "";
        };
    }

    Component description(MachinePanel p) {
        return switch (this) {
            case WORK -> tr("tab.work.help");
            case METERS, CHECKS, TUNE -> tr("tab."+name().toLowerCase(Locale.ROOT)+".help");
            case PROCESS -> tr("hardware.inspector");
            case PORTS -> tr("tab.ports.help", p.ports().size(), p.at().toShortString());
            case JOBS -> tr("tab.jobs.help", count(p));
            case SETUP -> tr("tab.setup.help", p.upgrades().open(), p.crew().stream().filter(h -> h.on()).count());
        };
    }
}
