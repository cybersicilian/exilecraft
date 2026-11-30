package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.resident.CoreArrivals;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;

/**
 * The Census Board's last section, Terraria's housing query: who hasn't moved in, and a tick or a cross for each thing
 * they need. Specialists first, then the core trades, which wait only for a bedroom and their work site.
 */
final class CensusWaiting {
    private CensusWaiting() {
    }

    static List<Component> lines(ServerLevel level, SettlementData.Town town) {
        List<Component> out = new ArrayList<>();
        for (SpecialistArrivals.Waiting w : SpecialistArrivals.waiting(level, town)) {
            out.add(line(Component.literal(w.definition().name()), w.ready(), w.needs()));
        }
        List<CoreArrivals.Waiting> trades = CoreArrivals.waiting(level, town);
        for (CoreArrivals.Waiting w : trades) out.add(line(w.name(), w.ready(), w.needs()));
        if (!out.isEmpty()) out.addFirst(Component.translatable("exile_legends.census.waiting").withStyle(ChatFormatting.GOLD));
        return out;
    }

    static Component line(Component who, boolean ready, List<SpecialistArrivals.Need> needs) {
        Component name = who.copy().withStyle(ChatFormatting.WHITE);
        if (ready) return Component.translatable("exile_legends.census.ready", name).withStyle(ChatFormatting.GREEN);
        MutableComponent line = Component.translatable("exile_legends.census.waiting_line", name).withStyle(ChatFormatting.GRAY);
        for (int i = 0; i < needs.size(); i++) {
            SpecialistArrivals.Need need = needs.get(i);
            if (i > 0) line.append(Component.translatable("exile_legends.census.need_sep"));
            line.append(Component.literal(need.met() ? "✔ " : "✘ ")
                    .withStyle(need.met() ? ChatFormatting.GREEN : ChatFormatting.RED));
            line.append(need.text().copy().withStyle(need.met() ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY));
        }
        return line;
    }
}
