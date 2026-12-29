package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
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
 * {@link SettlementData.Refusal} is a live line of the Diary, dated today and gone once the resident serves you. Every
 * line names who refused (their name and trade), in which town, why, and what the player can do about it
 * (docs/townsfolk-talk.md: every line must be useful). The resident at the counter says the same thing in their own
 * voice ({@link #said}).
 *
 * <p>The refusal's stored reason and detail ({@code relationship}/level, {@code objective}/id,
 * {@code town_need}/commodity:days) are read here and turned into words; a raw level name ("wary") never reaches the
 * player. A {@code relationship} refusal reads the person's live regard, so the line says whether it is prejudice
 * (their people's first impression of the player's kind) or a grudge (the player's own deeds), and how far off they are.
 */
public final class RefusalNotes {
    private static final String KEY = "exile_commons.ledger.objective.";
    private static final String SAY = "exile_commons.refusal.say.";

    /**
     * What Exile Legends knows of a townsperson: their own name, and a gift they like by name. Commons alone knows
     * neither (common folk carry no name of their own here), so both are empty until Legends sets {@link #folk}.
     */
    public interface Folk {
        Optional<String> name(MinecraftServer server, UUID person);

        Optional<String> liked(MinecraftServer server, UUID person);
    }

    public static volatile Folk folk = new Folk() {
        public Optional<String> name(MinecraftServer server, UUID person) { return Optional.empty(); }

        public Optional<String> liked(MinecraftServer server, UUID person) { return Optional.empty(); }
    };

    private RefusalNotes() {}

    /** Registers the Ledger source; call once at mod construction. */
    public static void init() { LedgerNotes.source(RefusalNotes::notes); }

    static List<LedgerNotes.Note> notes(ServerPlayer player) {
        SettlementData data = SettlementData.get(player.server);
        long today = WorldCalendar.today(player.server);
        UUID character = Characters.id(player);
        List<LedgerNotes.Note> out = new ArrayList<>();
        for (SettlementData.Refusal r : data.refusals(character)) {
            out.add(new LedgerNotes.Note(KEY + "line", today, List.of(who(player.server, r), town(data, r),
                    why(player.server, character, r))));
        }
        return out;
    }

    /** The whole Ledger line for one refusal: who, where, why and what to do. The Wayfinder's Help reads it too. */
    public static Component line(MinecraftServer server, UUID character, SettlementData.Refusal r) {
        SettlementData data = SettlementData.get(server);
        return Component.translatable(KEY + "line", who(server, r), town(data, r), why(server, character, r));
    }

    /**
     * Why they refuse and what the player can do, as one or two sentences: "They mistrust your kind on sight. Win them
     * over: ...", "They'll serve you once you have: Iron Age.", "Not while the town is short of grain: ...".
     */
    static Component why(MinecraftServer server, UUID character, SettlementData.Refusal r) {
        return switch (r.reason()) {
            case "relationship" -> regard(server, character, r);
            case "objective" -> Component.translatable(KEY + "objective", objective(server, r.detail()));
            case "town_need" -> Component.translatable(KEY + "town_need", good(commodity(r.detail())), days(r.detail()));
            default -> Component.translatable(KEY + "other");
        };
    }

    /**
     * A relationship refusal: below the trade floor ({@code wary}, the floor every townsperson keeps) is prejudice or a
     * grudge; above it, a specialist who serves only those they count as friends (or closer). Then the ways to win them
     * over, a gift they like first when Legends knows one, and how far there is to go.
     */
    private static Component regard(MinecraftServer server, UUID character, SettlementData.Refusal r) {
        Relationship.Level needed = level(r.detail());
        Optional<Townsperson> person = person(server, r);
        int now = person.map(p -> p.relationship(character)).orElse(Relationship.Level.HOSTILE.from);
        int first = person.map(p -> Relationship.firstImpression.of(p, character)).orElse(0);
        String cause;
        if (needed.ordinal() > Relationship.Level.WARY.ordinal()) cause = "regard." + needed.name().toLowerCase(Locale.ROOT);
        else cause = first < Relationship.Level.WARY.from ? "regard.prejudice" : "regard.grudge";
        Component ways = folk.liked(server, r.person())
                .map(gift -> Component.translatable(KEY + "regard.ways_gift", gift))
                .orElseGet(() -> Component.translatable(KEY + "regard.ways"));
        int gap = needed.from - now;
        String distance = gap <= 10 ? "near" : gap <= 30 ? "some" : "far";
        return Component.translatable(KEY + cause, ways, Component.translatable(KEY + "regard." + distance));
    }

    /** What the resident says at the counter, in their own voice, for the same refusal. */
    public static Component said(MinecraftServer server, UUID character, SettlementData.Refusal r) {
        return switch (r.reason()) {
            case "relationship" -> {
                Relationship.Level needed = level(r.detail());
                if (needed.ordinal() > Relationship.Level.WARY.ordinal()) yield Component.translatable(SAY + "regard.friends");
                int first = person(server, r).map(p -> Relationship.firstImpression.of(p, character)).orElse(0);
                yield Component.translatable(SAY + (first < Relationship.Level.WARY.from ? "regard.prejudice" : "regard.grudge"));
            }
            case "objective" -> Component.translatable(SAY + "objective", objective(server, r.detail()));
            case "town_need" -> Component.translatable(SAY + "town_need", good(commodity(r.detail())));
            default -> Component.translatable(SAY + "other");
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

    private static Component town(SettlementData data, SettlementData.Refusal r) {
        return data.town(r.town()).map(t -> (Component) Component.literal(t.settlement.name))
                .orElseGet(() -> Component.translatable(KEY + "a_town"));
    }

    private static Optional<Townsperson> person(MinecraftServer server, SettlementData.Refusal r) {
        return SettlementData.get(server).town(r.town()).flatMap(t -> t.settlement.person(r.person()));
    }

    /**
     * Who refused: "Wren the Farmer", "Wren", "the Farmer", a specialist by their own name. Their Legends name first,
     * then a loaded body's custom name, then their trade; "A townsperson" only when none of those is known.
     */
    private static Component who(MinecraftServer server, SettlementData.Refusal r) {
        return who(server, r.person(), person(server, r));
    }

    static Component who(MinecraftServer server, UUID id, Optional<Townsperson> person) {
        @Nullable Component trade = person.map(RefusalNotes::trade).orElse(null);
        Optional<String> name = residentName(server, id);
        if (name.isPresent() && trade != null && !(person.isPresent() && person.get().isSpecialist())) {
            return Component.translatable(KEY + "who.named_trade", name.get(), trade);
        }
        if (name.isPresent()) return Component.literal(name.get());
        if (trade != null) return Component.translatable(KEY + "who.trade", trade);
        return Component.translatable(KEY + "someone");
    }

    /** A specialist's own name (their definition's), else the trade's name; null for someone with neither. */
    private static @Nullable Component trade(Townsperson p) {
        if (p.isSpecialist()) {
            ResourceLocation id = ResourceLocation.tryParse(p.specialist);
            @Nullable ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
            return def == null ? null : Component.translatable(def.name());
        }
        return p.profession == null || p.profession.isEmpty() ? null
                : Component.translatable("exile_commons.trade." + p.profession);
    }

    static Optional<String> residentName(MinecraftServer server, UUID id) {
        return folk.name(server, id).filter(s -> !s.isBlank()).or(() -> loadedName(server, id));
    }

    private static Optional<String> loadedName(MinecraftServer server, UUID person) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(person);
            if (e != null && e.hasCustomName()) return Optional.of(e.getCustomName().getString());
        }
        return Optional.empty();
    }

    private static Relationship.Level level(String detail) {
        try {
            return Relationship.Level.valueOf(detail.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Relationship.Level.WARY;
        }
    }

    private static String commodity(String detail) {
        int at = detail.lastIndexOf(':');
        return at < 0 ? detail : detail.substring(0, at);
    }

    private static Component good(String commodity) {
        return Component.translatableWithFallback("exile_commons.good." + commodity, commodity.replace('_', ' '));
    }

    private static String days(String detail) {
        int at = detail.lastIndexOf(':');
        if (at < 0) return "a few";
        String number = detail.substring(at + 1);
        try {
            double d = Double.parseDouble(number);
            return d == Math.rint(d) ? Long.toString((long) d) : number;
        } catch (NumberFormatException e) {
            return number;
        }
    }
}
