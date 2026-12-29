package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/** Parties' and houses' messages (docs/companies.md). Client hooks are set by {@code company.client.CompanyClient}. */
public final class CompanyNet {
    private CompanyNet() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name));
    }

    /** Client to server: the Ledger key, sneaking, at another player (entity id): offer, or accept their offer. */
    public record Reach(int target) implements CustomPacketPayload {
        public static final Type<Reach> TYPE = payloadType("company_reach");
        public static final StreamCodec<FriendlyByteBuf, Reach> CODEC = ByteBufCodecs.VAR_INT.<FriendlyByteBuf>cast()
                .map(Reach::new, Reach::target);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The party page's explicit invitation or acceptance, independent of held banners. */
    public record ReachParty(int target) implements CustomPacketPayload {
        public static final Type<ReachParty> TYPE = payloadType("company_reach_party");
        public static final StreamCodec<FriendlyByteBuf, ReachParty> CODEC = ByteBufCodecs.VAR_INT.<FriendlyByteBuf>cast()
                .map(ReachParty::new, ReachParty::target);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** What a member does from the Ledger's Company page. */
    public enum Verb { LEAVE, EXPEL, PROMOTE, DEMOTE, DISBAND, FOUND, RESTYLE, LAW, HEIR }

    /** Client to server: {@code verb} on the viewer's company of {@code kind}, about {@code target} or with {@code text}. */
    public record Act(Kind kind, Verb verb, @Nullable UUID target, String text) implements CustomPacketPayload {
        public static final Type<Act> TYPE = payloadType("company_act");
        public static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of(
                (b, a) -> {
                    b.writeEnum(a.kind);
                    b.writeEnum(a.verb);
                    b.writeBoolean(a.target != null);
                    if (a.target != null) b.writeUUID(a.target);
                    b.writeUtf(a.text, 128);
                },
                b -> new Act(b.readEnum(Kind.class), b.readEnum(Verb.class), b.readBoolean() ? b.readUUID() : null, b.readUtf(128)));

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the viewer's companies ({@link CompanyView}). */
    public record View(CompoundTag data) implements CustomPacketPayload {
        public static final Type<View> TYPE = payloadType("company_view");
        public static final StreamCodec<FriendlyByteBuf, View> CODEC = ByteBufCodecs.COMPOUND_TAG.<FriendlyByteBuf>cast()
                .map(View::new, View::data);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * A party member awake in the same dimension, where they stand, and their health as a share of its most (0..1), or
     * {@link #NO_HEALTH} unless the viewer has Social's Headcount (#2104).
     */
    public record Mark(String name, double x, double z, float health) {
        public static final float NO_HEALTH = -1;
        public static final String FLARE = "\u2726 ";
        public boolean flare() { return name.startsWith(FLARE); }
    }

    /** Zero mask replaces the list. Otherwise bit i replaces row i of the last full list.
     * The reliable play channel preserves ordering. Party and dimension changes always rebase. */
    public record Marks(List<Mark> marks, long changed) implements CustomPacketPayload {
        public Marks(List<Mark> marks) { this(marks, 0); }
        public static final int LIMIT = 64;

        public Marks {
            marks = List.copyOf(marks.subList(0, Math.min(LIMIT, marks.size())));
            if (changed != 0 && Long.bitCount(changed) != marks.size())
                throw new io.netty.handler.codec.DecoderException("Invalid party mark mask");
        }

        public List<Mark> apply(List<Mark> previous) {
            if (changed == 0) return marks;
            if (Long.SIZE - Long.numberOfLeadingZeros(changed) > previous.size()) return List.of();
            var result = new ArrayList<>(previous);
            int at = 0;
            for (long bits = changed; bits != 0; bits &= bits - 1)
                result.set(Long.numberOfTrailingZeros(bits), marks.get(at++));
            return List.copyOf(result);
        }

        public static final Type<Marks> TYPE = payloadType("company_marks");
        public static final StreamCodec<FriendlyByteBuf, Marks> CODEC = StreamCodec.of(
                (b, m) -> {
                    b.writeVarInt(m.marks.size());
                    b.writeVarLong(m.changed);
                    for (Mark k : m.marks) {
                        b.writeUtf(k.name(), 64);
                        b.writeDouble(k.x());
                        b.writeDouble(k.z());
                        b.writeFloat(k.health());
                    }
                },
                b -> {
                    int n = b.readVarInt();
                    if (n < 0 || n > LIMIT) throw new io.netty.handler.codec.DecoderException("Invalid company mark count");
                    long changed = b.readVarLong();
                    List<Mark> out = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) out.add(new Mark(b.readUtf(64), b.readDouble(), b.readDouble(), b.readFloat()));
                    return new Marks(out, changed);
                });

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: a banner to show, by its line key under {@code exile_core.company.note.} and the names in it. */
    public record Note(String key, List<String> names) implements CustomPacketPayload {
        public static final Type<Note> TYPE = payloadType("company_note");
        public static final StreamCodec<FriendlyByteBuf, Note> CODEC = StreamCodec.of(
                (b, n) -> {
                    b.writeUtf(n.key, 64);
                    b.writeVarInt(n.names.size());
                    for (String s : n.names) b.writeUtf(s, 64);
                },
                b -> {
                    String key = b.readUtf(64);
                    int n = Math.min(b.readVarInt(), 4);
                    List<String> names = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) names.add(b.readUtf(64));
                    return new Note(key, names);
                });

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to every client, when anyone's house changes and at each login or wake (#1848): each online player's house
     * by entity UUID. A full list replaces the baseline. Later rows replace one name and banner or remove the id.
     */
    public record Houses(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Houses> TYPE = payloadType("company_houses");
        public static final StreamCodec<FriendlyByteBuf, Houses> CODEC = ByteBufCodecs.COMPOUND_TAG.<FriendlyByteBuf>cast()
                .map(Houses::new, Houses::data);

        public <T> Map<UUID, T> apply(Map<UUID, T> before, Function<CompoundTag, T> read) {
            Map<UUID, T> rows = data.getBoolean("full") ? new HashMap<>() : new HashMap<>(before);
            for (var value : data.getList("houses", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) value;
                if (!t.hasUUID("id")) continue;
                var id = t.getUUID("id");
                if (t.contains("name", Tag.TAG_STRING)) rows.put(id, read.apply(t));
                else rows.remove(id);
            }
            return Map.copyOf(rows);
        }

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static volatile Consumer<View> onView = v -> {};
    public static volatile Consumer<Houses> onHouses = h -> {};
    public static volatile Consumer<Marks> onMarks = m -> {};
    public static volatile Consumer<Note> onNote = n -> {};

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2")
                .playToClient(Marks.TYPE, Marks.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onMarks.accept(msg))));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Reach.TYPE, Reach.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p
                            && p.level().getEntity(msg.target()) instanceof ServerPlayer to) Fellows.reach(p, to);
                }))
                .playToServer(ReachParty.TYPE, ReachParty.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p
                            && p.level().getEntity(msg.target()) instanceof ServerPlayer to) Fellows.reachParty(p, to);
                }))
                .playToServer(Act.TYPE, Act.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) Fellows.act(p, msg);
                }))
                .playToClient(View.TYPE, View.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onView.accept(msg)))
                .playToClient(Note.TYPE, Note.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onNote.accept(msg)))
                .versioned("2").playToClient(Houses.TYPE, Houses.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onHouses.accept(msg))));
    }

    static void note(ServerPlayer to, String key, String... names) { ToClient.send(to, new Note(key, List.of(names))); }
}
