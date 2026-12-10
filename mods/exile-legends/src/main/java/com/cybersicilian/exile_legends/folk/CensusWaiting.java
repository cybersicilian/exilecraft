package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.look.FolkFace;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.resident.CoreArrivals;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.reeve.NoticePayloads.Row;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Census Board's last section, Terraria's housing query: who hasn't moved in, and a tick or a cross for each thing
 * they need. Specialists first, then the core trades, which wait only for a bedroom and their work site.
 */
final class CensusWaiting {
    private CensusWaiting() {
    }

    /** The section as lines to read, under its heading. */
    static List<Component> lines(ServerLevel level, SettlementData.Town town) {
        List<Component> out = new ArrayList<>();
        for (SpecialistArrivals.Waiting w : SpecialistArrivals.waiting(level, town)) {
            out.add(line(Component.literal(w.definition().name()), w.ready(), w.needs(), true));
        }
        List<CoreArrivals.Waiting> trades = CoreArrivals.waiting(level, town);
        for (CoreArrivals.Waiting w : trades) out.add(line(w.name(), w.ready(), w.needs(), true));
        if (!out.isEmpty()) out.addFirst(Component.translatable("exile_legends.census.waiting").withStyle(ChatFormatting.GOLD));
        return out;
    }

    /**
     * The section as census board cards (#2146): a specialist shows their own face, a trade a bed; lit when they would
     * move in now, and the line says what they still need.
     */
    static List<Row> rows(ServerLevel level, SettlementData.Town town) {
        List<Row> out = new ArrayList<>();
        for (SpecialistArrivals.Waiting w : SpecialistArrivals.waiting(level, town)) {
            out.add(new Row("", face(w, town).stack(), 0, w.ready(),
                    line(Component.literal(w.definition().name()), w.ready(), w.needs(), false)));
        }
        for (CoreArrivals.Waiting w : CoreArrivals.waiting(level, town)) {
            out.add(new Row("", new ItemStack(w.ready() ? Items.RED_BED : Items.LIGHT_GRAY_BED), 0, w.ready(),
                    line(w.name(), w.ready(), w.needs(), false)));
        }
        return out;
    }

    /** A specialist who has not come yet, as they will look: their named look, seeded by their id. */
    private static FolkFace face(SpecialistArrivals.Waiting w, SettlementData.Town town) {
        ResidentDefinition def = w.definition();
        UUID seed = UUID.nameUUIDFromBytes(w.id().toString().getBytes(StandardCharsets.UTF_8));
        return new FolkFace(seed, def.slim().orElse(Looks.female(seed)), false, def.species().orElse(Looks.HUMAN),
                w.id().toString(), def.profession().orElse(""), town.village);
    }

    /** One waiting line; {@code chat} colours it for chat, a board writes it in its own ink. */
    static Component line(Component who, boolean ready, List<SpecialistArrivals.Need> needs, boolean chat) {
        Component name = chat ? who.copy().withStyle(ChatFormatting.WHITE) : who;
        if (ready) {
            MutableComponent line = Component.translatable("exile_legends.census.ready", name);
            return chat ? line.withStyle(ChatFormatting.GREEN) : line;
        }
        MutableComponent line = Component.translatable("exile_legends.census.waiting_line", name);
        if (chat) line.withStyle(ChatFormatting.GRAY);
        for (int i = 0; i < needs.size(); i++) {
            SpecialistArrivals.Need need = needs.get(i);
            if (i > 0) line.append(Component.translatable("exile_legends.census.need_sep"));
            MutableComponent mark = Component.literal(need.met() ? "✔ " : "✘ ");
            MutableComponent text = need.text().copy();
            if (chat) {
                mark.withStyle(need.met() ? ChatFormatting.GREEN : ChatFormatting.RED);
                text.withStyle(need.met() ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY);
            }
            line.append(mark).append(text);
        }
        return line;
    }
}
