package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** A tab exists only when the host has something to read or operate there. */
final class MachinePage {
    enum PageType { WORK, WALL, PROCESS, METERS, CHECKS, TUNE, PORTS, JOBS, SETUP, UPGRADES, SERVICE }
    static final MachinePage
        WORK=new MachinePage(PageType.WORK,HudGlyph.DIAL),
        WALL=new MachinePage(PageType.WALL,HudGlyph.of("##.##","##.##",".###.","##.##","##.##")),
        PROCESS=new MachinePage(PageType.PROCESS,HudGlyph.TALLY),
        METERS=new MachinePage(PageType.METERS,HudGlyph.of("....#", "..#.#", "#.#.#", "#.#.#", "#####")),
        CHECKS=new MachinePage(PageType.CHECKS,HudGlyph.of("....#", "...#.", "#.#..", ".#...", ".....")),
        TUNE=new MachinePage(PageType.TUNE,HudGlyph.of("..#..", "#####", "....#", "#####", "....#")),
        PORTS=new MachinePage(PageType.PORTS,HudGlyph.of(".#.#.", ".#.#.", "#####", ".###.", "..#..")),
        UPGRADES=new MachinePage(PageType.UPGRADES,HudGlyph.of(".#.#.","#####",".###.","#####",".#.#.")),
        JOBS=new MachinePage(PageType.JOBS,HudGlyph.TALLY),
        SETUP=new MachinePage(PageType.SETUP,HudGlyph.of("..#..", "####.", "..#..", ".####", "..#.."));

    final HudGlyph mark;

    final PageType kind;
    final ServiceTab service;

    private MachinePage(PageType kind,HudGlyph mark) {
        this.kind=kind;
        this.mark=mark;
        this.service=null;
    }
    MachinePage(ServiceTab tab) {
        kind=PageType.SERVICE;
        service=tab;
        mark=tab.icon();
    }

    static MachinePage stock(String id) {
        return switch (id.toLowerCase(Locale.ROOT)) {
            case "work" -> WORK;
            case "wall" -> WALL;
            case "process" -> PROCESS;
            case "meters" -> METERS;
            case "checks" -> CHECKS;
            case "tune" -> TUNE;
            case "ports" -> PORTS;
            case "jobs" -> JOBS;
            case "setup" -> SETUP;
            case "upgrades" -> UPGRADES;
            default -> null;
        };
    }

    String name() { return service!=null?service.id().toUpperCase(Locale.ROOT):kind.name(); }
    @Override public String toString() { return name(); }
    boolean deck() { return this==METERS || this==CHECKS || controls(); }
    boolean controls() { return this==WALL || this==TUNE || service!=null; }
    boolean inventory() { return service!=null && service.inventory(); }

    static List<MachinePage> pages(MachinePanel p) { return pages(p,null); }
    static List<MachinePage> pages(MachinePanel p,InstrumentDeck deck) { return pages(p,deck,false); }
    static List<MachinePage> pages(MachinePanel p,InstrumentDeck deck,boolean directory) {
        var pages = new ArrayList<MachinePage>();
        pages.add(WORK);
        if (p.flow().in().size() > 1 || p.flow().out().size() > 1 || p.gauges().size() > 2
                || p.recipe().orders() != null || p.recipe().selectable() || p.recipe().queue().size() > 1) pages.add(PROCESS);
        if (deck!=null) for (var tab:List.of(METERS,CHECKS,TUNE)) if (deck.has(tab)) pages.add(tab);
        if (!p.ports().isEmpty()) pages.add(PORTS);
        if (!p.jobs().isEmpty()) pages.add(JOBS);
        if (hasSetup(p)) pages.add(SETUP);
        if (directory) pages.add(UPGRADES);
        return deck==null?List.copyOf(pages):deck.order(pages);
    }

    static boolean hasSetup(MachinePanel p) {
        var u = p.upgrades();
        return !p.settings().isEmpty() || u.slots() > 0 || p.worked() || !p.crew().isEmpty() || !u.fitted().isEmpty() || !u.aboveGrade().isEmpty()
                || !u.accepts().isEmpty();
    }

    Component label() { return this==UPGRADES?Component.literal("Upgrades"):service!=null?service.label():tr("tab." + name().toLowerCase(Locale.ROOT)); }

    Component compact() { return service!=null?service.compact():label(); }

    String count(MachinePanel p) {
        return switch (kind) {
            case WORK, WALL, PROCESS, METERS, CHECKS, TUNE, SERVICE -> "";
            case PORTS -> Integer.toString(p.ports().size());
            case JOBS -> Long.toString(p.jobs().stream().filter(MachinePanel.Job::stopped).count()) + "/" + p.jobs().size();
            case UPGRADES -> "";
            case SETUP -> p.upgrades().slots() > 0 ? p.upgrades().fitted().size() + "/" + p.upgrades().slots() : "";
        };
    }

    Component description(MachinePanel p) {
        return switch (kind) {
            case SERVICE -> service.description();
            case WORK -> tr("tab.work.help");
            case WALL, METERS, CHECKS, TUNE -> tr("tab."+name().toLowerCase(Locale.ROOT)+".help");
            case PROCESS -> tr("hardware.inspector");
            case PORTS -> tr("tab.ports.help", p.ports().size(), p.at().toShortString());
            case JOBS -> tr("tab.jobs.help", count(p));
            case UPGRADES -> Component.literal("Inspect and control fitted upgrades");
            case SETUP -> tr("tab.setup.help", p.upgrades().open(), p.crew().stream().filter(h -> h.on()).count());
        };
    }
}
