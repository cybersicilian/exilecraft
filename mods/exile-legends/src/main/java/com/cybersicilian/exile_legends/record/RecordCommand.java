package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /legends record} (ops): the Founding Record's cast, its sites and where they are bound, and the towns that
 * remember a founder. Brigadier merges this {@code legends} node with the Chronicle's own.
 */
public final class RecordCommand {
    private RecordCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends").then(Commands.literal("record").requires(s -> s.hasPermission(2))
                .executes(c -> show(c.getSource()))));
    }

    private static int show(CommandSourceStack src) {
        RecordData data = RecordData.get(src.getServer());
        if (!data.written) {
            src.sendSuccess(() -> Component.literal("The Founding Record has not been written yet (it waits for the Foundry)."), false);
            return 0;
        }
        List<String> lines = new ArrayList<>();
        lines.add("The Founding Record (seed " + data.seed + "): " + data.figures.size() + " figures, "
                + data.slots.size() + " sites, " + data.books.size() + " books.");
        for (FoundingRecord.Figure f : data.figures) {
            StringBuilder b = new StringBuilder(" ").append(f.name()).append(", ").append(f.role.title)
                    .append(f.faction == FoundingRecord.Faction.ORDER ? " of the order" : ", a survivor");
            if (f.bornYear > 0) b.append("; born ").append(f.bornYear).append(" years before the Wake, ");
            else b.append("; ");
            b.append(f.fate());
            List<String> ties = new ArrayList<>();
            for (FoundingRecord.Relation r : data.relations) {
                if (r.a() != f.id && r.b() != f.id) continue;
                FoundingRecord.Figure o = data.figures.get(r.a() == f.id ? r.b() : r.a());
                String what = switch (r.kind()) {
                    case MENTOR -> r.a() == f.id ? "mentor to " : "apprentice of ";
                    case SIBLING -> "sibling of ";
                    case RIVAL -> "rival of ";
                    case SPOUSE -> "married to ";
                };
                ties.add(what + o.name());
            }
            if (!ties.isEmpty()) b.append(" (").append(String.join(", ", ties)).append(")");
            if (f.site >= 0 && f.site < data.slots.size()) b.append(" at ").append(data.slots.get(f.site).site.name());
            lines.add(b.toString());
        }
        lines.add("Sites:");
        for (RecordData.Slot s : data.slots) {
            lines.add(" " + s.site.name() + " [" + s.key() + "]: "
                    + (s.bound() ? s.dimension + " " + s.pos.toShortString() : "not yet generated"));
        }
        SettlementData towns = SettlementData.get(src.getServer());
        for (SettlementData.Town t : towns.towns()) {
            RecordData.founderOf(src.getServer(), t.settlement.id)
                    .ifPresent(n -> lines.add(" " + t.settlement.name + " was founded by " + n + "."));
        }
        for (String line : lines) src.sendSuccess(() -> Component.literal(line), false);
        return data.figures.size();
    }
}
