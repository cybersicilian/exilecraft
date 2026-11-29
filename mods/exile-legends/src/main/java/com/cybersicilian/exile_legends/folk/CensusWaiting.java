package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;

/** The Census Board's last section: specialists who haven't moved in, and a tick or a cross for each thing they need. */
final class CensusWaiting {
    private CensusWaiting() {
    }

    static List<Component> lines(ServerLevel level, SettlementData.Town town) {
        List<SpecialistArrivals.Waiting> waiting = SpecialistArrivals.waiting(level, town);
        List<Component> out = new ArrayList<>();
        if (waiting.isEmpty()) return out;
        out.add(Component.translatable("exile_legends.census.waiting").withStyle(ChatFormatting.GOLD));
        for (SpecialistArrivals.Waiting w : waiting) out.add(line(w));
        return out;
    }

    static Component line(SpecialistArrivals.Waiting w) {
        Component name = Component.literal(w.definition().name()).withStyle(ChatFormatting.WHITE);
        if (w.ready()) return Component.translatable("exile_legends.census.ready", name).withStyle(ChatFormatting.GREEN);
        MutableComponent line = Component.translatable("exile_legends.census.waiting_line", name).withStyle(ChatFormatting.GRAY);
        for (int i = 0; i < w.needs().size(); i++) {
            SpecialistArrivals.Need need = w.needs().get(i);
            if (i > 0) line.append(Component.translatable("exile_legends.census.need_sep"));
            line.append(Component.literal(need.met() ? "✔ " : "✘ ")
                    .withStyle(need.met() ? ChatFormatting.GREEN : ChatFormatting.RED));
            line.append(need.text().copy().withStyle(need.met() ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY));
        }
        return line;
    }
}
