package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.crime.RealmLaw;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.compat.RegionTowns;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.watch.TownRecords;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The World chapter's town register. Only the reader's selected town sends a full set of pages. */
public final class TownBook {
    private TownBook() {}

    public static final UUID FIRST = new UUID(0, 0);
    public static final int WINDOW = 128;
    private static final String VISITS = "exile_commons:visited_towns";
    public enum Tab { TOWN, RELATIONS, CRIME, CHARTER }
    public static final Component VAULT = Component.literal("◆ The Eternal Hoard");
    public enum Style { HEADING, FACT, WARNING, NOTE }
    public record Line(Tab tab, Style style, Component label, Component value, int percent) {
        public Line(Tab tab, Style style, Component label, Component value) {
            this(tab, style, label, value, -1);
        }
    }
    public record Entry(UUID id, String name, boolean here, int standing, int heat, int pending) {}
    private record Known(Town town, boolean here, int local, int pending) {}

    public static Component tr(String key, Object... args) {
        return Component.translatable("exile_commons.towns." + key, args);
    }

    public static void fact(List<Line> out, Tab tab, String key, Object value) {
        out.add(new Line(tab, Style.FACT, tr(key), value instanceof Component c ? c : Component.literal(value.toString())));
    }

    private static void gauge(List<Line> out, String key, double fraction) {
        int percent = Math.clamp(Math.round(fraction), 0, 100);
        out.add(new Line(Tab.TOWN, Style.FACT, tr(key), Component.literal(percent + "%"), percent));
    }

    public static void heading(List<Line> out, Tab tab, String key) {
        out.add(new Line(tab, Style.HEADING, tr(key), Component.empty()));
    }

    public static void note(List<Line> out, Tab tab, Component words) {
        out.add(new Line(tab, Style.NOTE, words, Component.empty()));
    }

    /** No client-supplied location or character. An unknown id cannot be used to inspect a town. */
    public record Read(UUID town, int window, int ticket) implements CustomPacketPayload {
        static final Type<Read> TYPE = new Type<>(ExileCommons.id("read_towns"));
        static final StreamCodec<RegistryFriendlyByteBuf, Read> CODEC = StreamCodec.of((b, r) -> {
            b.writeUUID(r.town);
            b.writeVarInt(r.window);
            b.writeInt(r.ticket);
        }, b -> new Read(b.readUUID(), b.readVarInt(), b.readInt()));
        @Override public Type<Read> type() { return TYPE; }
    }

    /** Only a server-side physical interaction may set open. Late replies to ordinary reads never open a screen. */
    public record View(boolean open, Tab tab, int ticket, int window, int total, UUID selected,
                       List<Entry> towns, List<Line> lines) implements CustomPacketPayload {
        static final Type<View> TYPE = new Type<>(ExileCommons.id("town_pages"));
        static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of((b, v) -> {
            b.writeBoolean(v.open);
            b.writeEnum(v.tab);
            b.writeInt(v.ticket);
            b.writeVarInt(v.window);
            b.writeVarInt(v.total);
            b.writeUUID(v.selected);
            b.writeCollection(v.towns, (buf, e) -> {
                buf.writeUUID(e.id);
                buf.writeUtf(e.name);
                buf.writeBoolean(e.here);
                buf.writeInt(e.standing);
                buf.writeVarInt(e.heat);
                buf.writeVarInt(e.pending);
            });
            b.writeCollection(v.lines, (buf, row) -> {
                buf.writeEnum(row.tab);
                buf.writeEnum(row.style);
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, row.label);
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, row.value);
                buf.writeByte(row.percent);
            });
        }, b -> new View(b.readBoolean(), b.readEnum(Tab.class), b.readInt(), b.readVarInt(), b.readVarInt(),
                b.readUUID(), b.readList(buf -> new Entry(buf.readUUID(), buf.readUtf(), buf.readBoolean(),
                        buf.readInt(), buf.readVarInt(), buf.readVarInt())),
                b.readList(buf -> new Line(buf.readEnum(Tab.class), buf.readEnum(Style.class),
                        ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b),
                        ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b), buf.readByte()))));
        @Override public Type<View> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(Read.TYPE, Read.CODEC, (r, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) ToClient.send(p, view(p, r, false, Tab.TOWN));
                }))
                .playToClient(View.TYPE, View.CODEC, (v, ctx) -> ctx.enqueueWork(
                        () -> com.cybersicilian.exile_commons.client.TownsPage.accept(v)));
    }

    private static final String MENTIONS = "exile_commons:market_mentions";

    private static CompoundTag visits(ServerPlayer player) {
        return remembered(player, VISITS);
    }

    private static CompoundTag remembered(ServerPlayer player, String record) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(record).getCompound(Characters.id(player).toString());
    }

    /** Remember neutral visits too, including towns without a Wilderness village structure. */
    public static void visit(ServerPlayer player, UUID town) {
        remember(player, VISITS, town);
    }

    /** A destination named to this character grants market news only, never the town's Ledger pages. */
    public static void mention(ServerPlayer player, UUID town) {
        remember(player, MENTIONS, town);
    }

    private static void remember(ServerPlayer player, String record, UUID town) {
        CompoundTag root = player.getPersistentData();
        CompoundTag saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag all = saved.getCompound(record);
        String key = Characters.id(player).toString();
        CompoundTag known = all.getCompound(key);
        if (known.contains(town.toString())) return;
        known.putBoolean(town.toString(), true);
        all.put(key, known);
        saved.put(record, all);
        root.put(Player.PERSISTED_NBT_TAG, saved);
    }

    public static boolean open(ServerPlayer p, Town town, Tab tab) {
        if (!ToClient.canReceive(p, View.TYPE)) return false;
        visit(p, town.settlement.id);
        return ToClient.send(p, view(p, new Read(town.settlement.id, 0, 0), true, tab));
    }

    /** Existing saves: match discovered villages by name, dimension and ground, never by name alone. */
    private static Map<String, List<CompoundTag>> villages(ServerPlayer p, boolean rumours) {
        CompoundTag marks = p.getPersistentData().getCompound(LedgerPlaces.KEY);
        Map<String, List<CompoundTag>> found = new HashMap<>();
        for (String key : marks.getAllKeys()) {
            CompoundTag mark = marks.getCompound(key);
            if ("village".equals(mark.getString("kind")) || rumours && "rumour".equals(mark.getString("kind")))
                found.computeIfAbsent(mark.getString("name"), n -> new ArrayList<>()).add(mark);
        }
        return found;
    }

    /** Physical discoveries for a map. Rumours and market mentions never grant a position. */
    public static java.util.function.Predicate<Town> charted(ServerPlayer p) {
        var visited = visits(p);
        var places = villages(p, false);
        return t -> visited.contains(t.settlement.id.toString())
                || discovered(t, places.getOrDefault(t.settlement.name, List.of()));
    }

    static java.util.function.Predicate<Town> markets(ServerPlayer p) {
        var visited = visits(p);
        var named = remembered(p, MENTIONS);
        var places = villages(p, true);
        var here = SettlementData.get(p.server).townAt(p.serverLevel(), p.blockPosition()).orElse(null);
        return t -> t == here || visited.contains(t.settlement.id.toString()) || named.contains(t.settlement.id.toString())
                || discovered(t, places.getOrDefault(t.settlement.name, List.of()));
    }

    static boolean discovered(Town t, List<CompoundTag> marks) {
        for (CompoundTag mark : marks) {
            String dim = mark.contains("dim") ? mark.getString("dim") : "minecraft:overworld";
            if (!t.dimension.equals(dim)) continue;
            var at = mark.getInt("below") > 0 ? t.gate() : t.center;
            if (TownGround.inColumn(at.getX(), at.getZ(), mark.getInt("x"), mark.getInt("z"), t.radius())) return true;
        }
        return false;
    }

    static View view(ServerPlayer p, Read request, boolean open, Tab tab) {
        var level = p.serverLevel();
        UUID me = Characters.id(p);
        SettlementData data = SettlementData.get(p.server);
        Town here = data.townAt(level, p.blockPosition()).orElse(null);
        var pending = Law.pendingAgainst(level, me);
        Map<UUID, Integer> counts = new HashMap<>();
        for (var report : pending) counts.merge(report.town(), 1, Integer::sum);
        var charted = charted(p);
        List<Known> towns = new ArrayList<>();
        for (Town t : data.towns()) {
            var s = t.settlement;
            int local = Law.ownHeat(level, s.id, me);
            int coming = counts.getOrDefault(s.id, 0);
            if (t == here || local > 0 || coming > 0 || charted.test(t) || t.accounts.containsKey(me)
                    || t.member(p)
                    || s.people.stream().anyMatch(person -> person.relationships.containsKey(me))) {
                towns.add(new Known(t, t == here, local, coming));
            }
        }
        towns.sort(Comparator.comparing(Known::here).reversed()
                .thenComparing(Comparator.comparingInt(Known::local).reversed())
                .thenComparing(Comparator.comparingInt(Known::pending).reversed())
                .thenComparing(k -> k.town.settlement.name).thenComparing(k -> k.town.settlement.id));
        int window = Math.clamp(request.window, 0, Math.max(0, (towns.size() - 1) / WINDOW));
        int selected = window * WINDOW;
        for (int i = 0; i < towns.size(); i++) {
            if (towns.get(i).town.settlement.id.equals(request.town)) {
                selected = i;
                window = i / WINDOW;
                break;
            }
        }
        List<Entry> entries = new ArrayList<>();
        for (int i = window * WINDOW; i < Math.min(towns.size(), (window + 1) * WINDOW); i++) {
            Known k = towns.get(i);
            var s = k.town.settlement;
            var courts = Law.courts(level, s.id);
            int heat = courts.isEmpty() ? k.local : RealmLaw.effective(k.local,
                    courts.stream().map(c -> Law.warrant(level, c.id(), me)).toList());
            entries.add(new Entry(s.id, s.name, k.here, (int) Math.round(s.standing(me)), heat, k.pending));
        }
        List<Line> lines = new ArrayList<>();
        UUID id = FIRST;
        if (!towns.isEmpty()) {
            Town t = towns.get(selected).town;
            id = t.settlement.id;
            overview(p, t, me, lines);
            relations(p, t, me, towns, lines);
            TownRecords.write(p, t, me, pending, lines);
        }
        return new View(open, tab, request.ticket, window, towns.size(), id, List.copyOf(entries), List.copyOf(lines));
    }

    private static void overview(ServerPlayer p, Town t, UUID me, List<Line> out) {
        var s = t.settlement;
        Tab tab = Tab.TOWN;
        fact(out, tab, "tier", tr("tier." + s.tier.name().toLowerCase(Locale.ROOT)));
        var report = com.cybersicilian.exile_commons.town.GrowthReport.of(s, DailyTick.goods);
        TownRoll.growth(out, t, report, DailyTick.level(p.server, t.dimension)
                .filter(level -> TownRooms.loaded(level, t)).isPresent());
        gauge(out, "mood", s.averageMood());
        gauge(out, "safety", s.safetyWithGuards());
        fact(out, tab, "guards", s.guards);
        if (s.population() > 0) fact(out, tab, "food", tr("days", (int) RegionTowns.foodDays(s)));
        fact(out, tab, "treasury", Coins.format(s.market.treasury()));
        fact(out, tab, "account", Coins.format(SettlementData.get(p.server).balance(t, me)));
        out.add(new Line(tab, Style.FACT, VAULT, Component.literal(Coins.format(t.finance.cash("p" + me)))));
        var gate = t.gate();
        fact(out, tab, "dimension", t.dimension);
        fact(out, tab, "gate", gate.toShortString());
        if (t.below() > 0) fact(out, tab, "depth", t.below());
        for (var level : p.server.getAllLevels()) {
            if (!level.dimension().location().toString().equals(t.dimension)) continue;
            for (var extra : TownLedgerBlock.LINES) extra.apply(level, t).ifPresent(line -> note(out, tab, line));
            break;
        }
        TownRoll.residents(p.server, out, s, report);
    }

    private static Component regard(int value) {
        return tr("regard", tr("level." + Relationship.level(value).name().toLowerCase(Locale.ROOT)), signed(value));
    }

    public static String signed(int value) { return value > 0 ? "+" + value : Integer.toString(value); }

    private static void relations(ServerPlayer p, Town t, UUID me, List<Known> towns, List<Line> out) {
        var s = t.settlement;
        Tab tab = Tab.RELATIONS;
        fact(out, tab, "standing", regard((int) Math.round(s.standing(me))));
        note(out, tab, tr("improve"));
        heading(out, tab, "neighbours");
        int ties = 0;
        for (Known k : towns) {
            if (k.town == t || !k.town.dimension.equals(t.dimension)) continue;
            int tie = Migration.ties.standing(s.id, k.town.settlement.id);
            if (tie == 0 && t.center.distSqr(k.town.center) > Migration.ROAD_RANGE * Migration.ROAD_RANGE) continue;
            if (++ties > WINDOW) continue;
            out.add(new Line(tab, tie < 0 ? Style.WARNING : Style.FACT, Component.literal(k.town.settlement.name),
                    tr(tie < 0 ? "strained" : tie > 0 ? "warm" : "neutral", signed(tie))));
        }
        if (ties > WINDOW) note(out, tab, tr("more", ties - WINDOW));
        if (ties == 0) note(out, tab, tr("no_ties"));
        heading(out, tab, "people");
        var contacts = s.people.stream().filter(person -> person.relationships.containsKey(me))
                .sorted(Comparator.comparingInt((Townsperson person) -> person.relationship(me))).toList();
        if (contacts.isEmpty()) note(out, tab, tr("no_people"));
        for (Townsperson person : contacts.subList(0, Math.min(contacts.size(), WINDOW))) {
            int value = person.relationship(me);
            out.add(new Line(tab, value < 0 ? Style.WARNING : Style.FACT,
                    RefusalNotes.who(p.server, person.id, Optional.of(person)), regard(value)));
        }
        if (contacts.size() > WINDOW) note(out, tab, tr("more", contacts.size() - WINDOW));
    }
}
