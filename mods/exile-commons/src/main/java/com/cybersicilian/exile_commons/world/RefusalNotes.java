package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * A town's refusals as objectives on the Ledger (#26), the pack's only objective surface. Each outstanding
 * {@link SettlementData.Refusal} is a live line of the Diary, dated today and gone once the resident serves you: who
 * refused, in which town, and what they are waiting for. The resident at the counter says the same words.
 */
public final class RefusalNotes {
    private static final String KEY = "exile_commons.ledger.objective.";

    private RefusalNotes() {}

    /** Registers the Ledger source; call once at mod construction. */
    public static void init() { LedgerNotes.source(RefusalNotes::notes); }

    static List<LedgerNotes.Note> notes(ServerPlayer player) {
        SettlementData data = SettlementData.get(player.server);
        long today = WorldCalendar.today(player.server);
        List<LedgerNotes.Note> out = new ArrayList<>();
        for (SettlementData.Refusal r : data.refusals(Characters.id(player))) {
            Component town = Component.literal(data.town(r.town()).map(t -> t.settlement.name).orElse("a town"));
            out.add(new LedgerNotes.Note(KEY + "line", today, List.of(who(player.server, r.person()), town, waitingFor(player.server, r))));
        }
        return out;
    }

    /** What the resident is waiting for, as a clause: "you to be friendly with them", "Iron Age", "grain stocked for 3 days". */
    public static Component waitingFor(MinecraftServer server, SettlementData.Refusal r) {
        return switch (r.reason()) {
            case "relationship" -> Component.translatable(KEY + "relationship", r.detail().toLowerCase(Locale.ROOT));
            case "objective" -> Component.translatable(KEY + "objective", objective(server, r.detail()));
            case "town_need" -> {
                int at = r.detail().lastIndexOf(':');
                String commodity = at < 0 ? r.detail() : r.detail().substring(0, at);
                String days = at < 0 ? "?" : trim(r.detail().substring(at + 1));
                yield Component.translatable(KEY + "town_need", commodity.replace('_', ' '), days);
            }
            default -> Component.translatable(KEY + "other", r.detail());
        };
    }

    /** The objective's advancement title when it names one, else the id as written. */
    static Component objective(MinecraftServer server, String id) {
        ResourceLocation adv = ProgressTabs.INSTANCE.flag(id);
        if (adv == null) adv = ResourceLocation.tryParse(id);
        AdvancementHolder holder = adv == null ? null : server.getAdvancements().get(adv);
        return holder == null ? Component.literal(id)
                : holder.value().display().map(DisplayInfo::getTitle).orElse(Component.literal(id));
    }

    /** The refusing resident's name while they are loaded somewhere, else "A resident". */
    private static Component who(MinecraftServer server, UUID person) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(person);
            if (e != null) return e.getName();
        }
        return Component.translatable(KEY + "someone");
    }

    private static String trim(String number) {
        try {
            double d = Double.parseDouble(number);
            return d == Math.rint(d) ? Long.toString((long) d) : number;
        } catch (NumberFormatException e) {
            return number;
        }
    }
}
