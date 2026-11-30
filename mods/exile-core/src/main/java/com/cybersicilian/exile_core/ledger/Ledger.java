package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.SkillDraft;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Ledger (#51): Exile Core's one book, where every progression surface lives (Design tab: the Ledger holds
 * skills, meals, home score, talents; numbers you plan with are one key away). This first slice is the character,
 * the skills and their constellations, feats, meals and home, the body and the Artificer's Bestiary; Housing and
 * Library pages come later in the same book. Choices made in it (the level-up draft, a background, Legendary, buying off the flaw)
 * are checked here on the server, the same rules {@code /exile draft} and friends use.
 *
 * <p>The HUD is fed from here too: a {@link Gain} for every XP award (the ticker over the hotbar) and a small
 * {@link Hud} state when the multiplier or free picks change.
 */
public final class Ledger {
    private Ledger() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** Client to server: the book was opened; send the pages. */
    public record Open() implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(id("ledger_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.unit(new Open());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The choices the book can make. */
    /** DRAFT's arg is the kept cards' keys joined by commas. */
    public enum Action { DRAFT, BACKGROUND, LEGENDARY, FLAW, PIN, CONTEST_ROOM, READ_BOOK }

    /** Client to server: a choice made in the book. */
    public record Act(Action action, String arg) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(id("ledger_act"));
        public static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of(
                (buf, a) -> { buf.writeVarInt(a.action.ordinal()); buf.writeUtf(a.arg, 256); },
                buf -> new Act(Action.values()[Math.floorMod(buf.readVarInt(), Action.values().length)], buf.readUtf(256)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the book's pages ({@link LedgerView}). */
    public record Pages(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Pages> TYPE = new Type<>(id("ledger_pages"));
        public static final StreamCodec<FriendlyByteBuf, Pages> CODEC =
                ByteBufCodecs.COMPOUND_TAG.map(Pages::new, Pages::data).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: XP just given to a skill, with the multiplier it was given at, for the HUD ticker. */
    /** A skill gain, by skill id and area, so a client learns a data skill (a niche one) from its first gain. */
    public record Gain(String skill, String area, long amount, int level, float fraction, float multiplier, boolean leveled)
            implements CustomPacketPayload {
        public static final Type<Gain> TYPE = new Type<>(id("ledger_gain"));
        public static final StreamCodec<FriendlyByteBuf, Gain> CODEC = StreamCodec.of(
                (buf, g) -> {
                    buf.writeUtf(g.skill);
                    buf.writeUtf(g.area);
                    buf.writeVarLong(g.amount);
                    buf.writeVarInt(g.level);
                    buf.writeFloat(g.fraction);
                    buf.writeFloat(g.multiplier);
                    buf.writeBoolean(g.leveled);
                },
                buf -> new Gain(buf.readUtf(), buf.readUtf(), buf.readVarLong(), buf.readVarInt(), buf.readFloat(),
                        buf.readFloat(), buf.readBoolean()));

        /** The skill gained, registered on this side if it is new here. */
        public Skill skillOf() { return Skill.of(skill, Skill.Area.byId(area)); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client: what the HUD shows without the book (the multiplier, how many level-up offers wait, and the
     * pinned lead's next step, which the inventory ribbon sketches, #263).
     */
    public record Hud(float multiplier, float meals, float home, int drafts, boolean noCalories, Pin pin)
            implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("ledger_hud"));
        public static final StreamCodec<FriendlyByteBuf, Hud> CODEC = StreamCodec.of(
                (buf, h) -> {
                    buf.writeFloat(h.multiplier);
                    buf.writeFloat(h.meals);
                    buf.writeFloat(h.home);
                    buf.writeVarInt(h.drafts);
                    buf.writeBoolean(h.noCalories);
                    buf.writeUtf(h.pin.kind);
                    buf.writeUtf(h.pin.sketch);
                    buf.writeUtf(h.pin.match);
                },
                buf -> new Hud(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readBoolean(),
                        new Pin(buf.readUtf(), buf.readUtf(), buf.readUtf())));

        public static final Hud EMPTY = new Hud(1f, 1f, 1f, 0, false, Pin.NONE);

        public boolean waiting() { return drafts > 0; }

        /** Equal up to rounding the HUD can't show. */
        boolean sameAs(Hud o) {
            return o != null && Math.abs(multiplier - o.multiplier) < 0.005f && Math.abs(meals - o.meals) < 0.005f
                    && Math.abs(home - o.home) < 0.005f && drafts == o.drafts && noCalories == o.noCalories
                    && pin.equals(o.pin);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The pinned lead's next unfinished step, as its page sketches it ("" for a part it lacks); NONE when nothing is pinned. */
    public record Pin(String kind, String sketch, String match) {
        public static final Pin NONE = new Pin("", "", "");

        public boolean none() { return sketch.isEmpty() && match.isEmpty(); }

        /** The step as the Leads page reads it, so the ribbon draws the same sketch. */
        public LedgerView.StepLine line() {
            return new LedgerView.StepLine(kind, sketch.isEmpty() ? null : sketch, match.isEmpty() ? null : match, null, 0, 1, null);
        }

        static Pin of(ServerPlayer player) {
            var lp = com.cybersicilian.exile_core.leads.ExileLeads.of(player);
            String id = lp.pinned();
            var lead = id == null || !lp.isOpen(id) ? null : com.cybersicilian.exile_core.leads.ExileLeads.book().lead(id);
            if (lead == null) return NONE;
            for (int i = 0; i < lead.steps().size(); i++) {
                var st = lead.steps().get(i);
                if (lp.count(id, i) >= st.count()) continue;
                return new Pin(st.kind().name().toLowerCase(Locale.ROOT), st.sketch() == null ? "" : st.sketch(),
                        st.match() == null ? "" : st.match());
            }
            return NONE;
        }
    }

    /**
     * Server to client: a new note was written in the Ledger (a first-steps hint, or with {@code place} a newly
     * discovered place on the Places page); the HUD shows the quill.
     */
    public record Noted(boolean place) implements CustomPacketPayload {
        public static final Type<Noted> TYPE = new Type<>(id("ledger_noted"));
        public static final StreamCodec<FriendlyByteBuf, Noted> CODEC = StreamCodec.of(
                (buf, n) -> buf.writeBoolean(n.place), buf -> new Noted(buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client: the Leads changed (a lead written in or a step ticked: {@code small}; a lead or chapter
     * closed: not). The HUD shows the quill mark and the Leads ribbon keeps a dot until read.
     */
    public record Led(boolean small) implements CustomPacketPayload {
        public static final Type<Led> TYPE = new Type<>(id("ledger_led"));
        public static final StreamCodec<FriendlyByteBuf, Led> CODEC = StreamCodec.of(
                (buf, l) -> buf.writeBoolean(l.small), buf -> new Led(buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client-side handlers, set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<Pages> onPages = p -> {};
    public static volatile Consumer<Gain> onGain = g -> {};
    public static volatile Consumer<Hud> onHud = h -> {};
    public static volatile Consumer<Noted> onNoted = n -> {};
    public static volatile Consumer<Led> onLed = l -> {};

    private static final Map<UUID, Hud> SENT = new HashMap<>();

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Open.TYPE, Open.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) sendPages(p);
                }))
                .playToServer(Act.TYPE, Act.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) act(p, msg);
                }))
                .playToClient(Pages.TYPE, Pages.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onPages.accept(msg)))
                .playToClient(Gain.TYPE, Gain.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onGain.accept(msg)))
                .playToClient(Hud.TYPE, Hud.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onHud.accept(msg)))
                .playToClient(Noted.TYPE, Noted.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onNoted.accept(msg)))
                .playToClient(Led.TYPE, Led.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onLed.accept(msg))));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0) return;
            syncHud(p, false);
            LedgerPlaces.watch(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) syncHud(p, true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    /** A note was written in the book: a quiet scratch of the quill, and the HUD's quill mark. */
    public static void noted(ServerPlayer player) {
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.35f, 1.4f);
        ToClient.send(player, new Noted(false));
    }

    /** A place was discovered and written on the Places page (#348); its own bell already rang, so only the quill. */
    public static void placed(ServerPlayer player) {
        ToClient.send(player, new Noted(true));
    }

    /** The Leads changed: a quill scratch for a small change (closing has its own sound), and the HUD's quill. */
    public static void led(ServerPlayer player, boolean small) {
        if (small) player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.3f, 1.6f);
        ToClient.send(player, new Led(small));
    }

    public static void sendPages(ServerPlayer player) {
        ToClient.send(player, new Pages(LedgerView.write(player)));
    }

    static Hud hud(ServerPlayer player) {
        PlayerData d = ExileXp.of(player);
        Progress p = d.progress();
        return new Hud((float) d.multiplier(), (float) d.mealsMultiplier(), (float) d.homeMultiplier(),
                p.draftsPending(), d.starvedOfXp(), Pin.of(player));
    }

    public static void syncHud(ServerPlayer player, boolean force) {
        Hud now = hud(player);
        if (!force && now.sameAs(SENT.get(player.getUUID()))) return;
        SENT.put(player.getUUID(), now);
        ToClient.send(player, now);
    }

    /** Called by {@link ExileXp} after every award that gave something. */
    public static void gained(ServerPlayer player, Skill skill, long amount, boolean leveled) {
        PlayerData d = ExileXp.of(player);
        long xp = d.xp(skill);
        int level = com.cybersicilian.exile.rules.XpCurve.levelForXp(xp);
        long from = com.cybersicilian.exile.rules.XpCurve.xpForLevel(level);
        long to = level >= com.cybersicilian.exile.rules.XpCurve.MAX_LEVEL ? from : com.cybersicilian.exile.rules.XpCurve.xpForLevel(level + 1);
        float fraction = to == from ? 1f : (float) (xp - from) / (to - from);
        ToClient.send(player, new Gain(skill.id(), skill.area().id(), amount, level, fraction, (float) d.multiplier(), leveled));
        if (leveled) syncHud(player, false);
    }

    // ---- Choices ----------------------------------------------------------------------------------------------

    static void act(ServerPlayer player, Act act) {
        if (act.action() == Action.READ_BOOK) {
            com.cybersicilian.exile_core.lore.LoreBooks.open(player, act.arg());
            return;
        }
        Progress p = ExileXp.of(player).progress();
        String arg = act.arg();
        boolean ok = false;
        Component said;
        switch (act.action()) {
            case DRAFT -> {
                Draft.ChooseResult r = SkillDraft.choose(player, arg.isEmpty() ? List.of() : List.of(arg.split(",")));
                ok = r == Draft.ChooseResult.OK;
                said = Component.translatable("exile_core.draft." + r.name().toLowerCase(Locale.ROOT));
            }
            case BACKGROUND -> {
                Background b = SkillTable.backgrounds().get(arg);
                ok = b != null && p.chooseBackground(b);
                said = ok ? Component.translatable("exile_core.cmd.background_chosen", b.name())
                        : Component.translatable("exile_core.cmd.background_taken");
            }
            case LEGENDARY -> {
                Skill s = Skill.byId(arg).orElse(null);
                ok = s != null && SkillTable.constellation(s).map(con -> p.makeLegendary(s, con)).orElse(false);
                said = Component.translatable(ok ? "exile_core.cmd.legendary" : "exile_core.cmd.not_legendary",
                        SkillTable.name(arg));
            }
            case PIN -> {
                var lp = com.cybersicilian.exile_core.leads.ExileLeads.of(player);
                ok = lp.pin(arg.isEmpty() || arg.equals(lp.pinned()) ? null : arg);
                said = Component.empty();
            }
            case CONTEST_ROOM -> {
                int i;
                try { i = Integer.parseInt(arg); } catch (NumberFormatException ex) { i = -1; }
                ok = com.cybersicilian.exile_core.house.Houses.contest(player, i);
                said = Component.empty(); // the page answers: the room's name fades to "being weighed"
            }
            case FLAW -> {
                ok = p.buyOffFlaw();
                said = Component.translatable(ok ? "exile_core.cmd.flaw_off" : "exile_core.cmd.flaw_kept");
            }
            default -> said = Component.empty();
        }
        // the book answers by itself: the page refreshes with the choice inked in, or a dull tap when it can't be had
        if (!ok) player.playNotifySound(SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 0.6f, 0.7f);
        if (ok) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.2f);
            syncHud(player, true);
        }
        sendPages(player);
    }
}
