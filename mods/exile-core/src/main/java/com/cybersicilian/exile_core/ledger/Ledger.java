package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.food.ReserveView;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.SkillDraft;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.levelgen.Heightmap;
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
    public record Open(int revision, boolean researchOnly) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(id("ledger_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Open::revision, ByteBufCodecs.BOOL, Open::researchOnly, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The choices the book can make. */
    /** DRAFT's arg is the kept cards' keys joined by commas. */
    /** HISTORY_YEARS's arg is "from,to" (the chosen years of the History page) or "" for every year (#1726). */
    /** BREW_*'s arg is a remembered brew's key (#1220, the Alchemy page). */
    /** RESEARCH_*'s arg is a technology id (e.g. {@code exile:act1/create_core}, #3256). */
    public enum Action { DRAFT, BACKGROUND, LEGENDARY, FLAW, CONTEST_ROOM, READ_BOOK, BREW_BOOKMARK, BREW_REPEAT, BREW_CARD, HISTORY_YEARS, RESEARCH_QUEUE, RESEARCH_DEQUEUE, DESIGNATOR_MARK }

    private static final ResourceLocation HBM_DESIGNATOR = ResourceLocation.fromNamespaceAndPath("hbm", "designator");
    public static final String DESIGNATOR_TARGET = "hbm_target";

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
    public record Pages(int base, int revision, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Pages> TYPE = new Type<>(id("ledger_pages"));
        public static final StreamCodec<FriendlyByteBuf, Pages> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Pages::base, ByteBufCodecs.VAR_INT, Pages::revision,
                        ByteBufCodecs.COMPOUND_TAG, Pages::data, Pages::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client: XP just given to a skill, with the multiplier it was given at, for the HUD ticker; by skill id
     * and area, so a client learns a data skill (a niche one) from its first gain. {@code held}: the XP went to the
     * party rubber band's cache instead (docs/companies.md), and the ticker shows it muted.
     */
    public record Gain(String skill, String area, long amount, int level, float fraction, float multiplier, boolean leveled,
            boolean held) implements CustomPacketPayload {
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
                    buf.writeBoolean(g.held);
                },
                buf -> new Gain(buf.readUtf(), buf.readUtf(), buf.readVarLong(), buf.readVarInt(), buf.readFloat(),
                        buf.readFloat(), buf.readBoolean(), buf.readBoolean()));

        /** The skill gained, registered on this side if it is new here. */
        public Skill skillOf() { return Skill.of(skill, Skill.Area.byId(area)); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client: what the HUD shows without the book (the multiplier, your level and how far it is to the next,
     * how many level-up offers wait and the calorie fraction, or ReserveView.OFF for a body without needs).
     */
    public record Hud(float multiplier, float meals, float home, int level, float progress, int drafts, double reserve)
            implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("ledger_hud"));
        public static final StreamCodec<FriendlyByteBuf, Hud> CODEC = StreamCodec.of(
                (buf, h) -> {
                    buf.writeFloat(h.multiplier);
                    buf.writeFloat(h.meals);
                    buf.writeFloat(h.home);
                    buf.writeVarInt(h.level);
                    buf.writeFloat(h.progress);
                    buf.writeVarInt(h.drafts);
                    buf.writeDouble(h.reserve);
                },
                buf -> new Hud(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readFloat(), buf.readVarInt(),
                        buf.readDouble()));

        public static final Hud EMPTY = new Hud(1f, 1f, 1f, 0, 0f, 0, 1);

        public boolean noCalories() { return reserve == 0; }

        public boolean waiting() { return drafts > 0; }

        /** Equal up to rounding the HUD can't show. */
        boolean sameAs(Hud o) {
            return o != null && Math.abs(multiplier - o.multiplier) < 0.005f && Math.abs(meals - o.meals) < 0.005f
                    && Math.abs(home - o.home) < 0.005f && Math.abs(progress - o.progress) < 0.002f && level == o.level && drafts == o.drafts
                    && ReserveView.same(reserve, o.reserve);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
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

    /** Client-side handlers, set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<Pages> onPages = p -> {};
    public static volatile Consumer<Gain> onGain = g -> {};
    public static volatile Consumer<Hud> onHud = h -> {};
    public static volatile Consumer<Noted> onNoted = n -> {};

    private static final Map<ServerPlayer, GainBatch> GAINS = new java.util.IdentityHashMap<>();
    private static final Map<UUID, Hud> SENT = new HashMap<>();

    public static void init(IEventBus modBus) {
        OffhandUse.register("exile_core.ledger.offhand.designator", Ledger::isDesignator);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> DiarySync.register(e.registrar("1")));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2")
                .playToServer(Open.TYPE, Open.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) sendPages(p, msg.revision(), msg.researchOnly());
                }))
                .playToClient(Pages.TYPE, Pages.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onPages.accept(msg))));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Act.TYPE, Act.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) act(p, msg);
                }))
                .playToClient(Gain.TYPE, Gain.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onGain.accept(msg)))
                .playToClient(Noted.TYPE, Noted.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onNoted.accept(msg))));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2")
                .playToClient(Hud.TYPE, Hud.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onHud.accept(msg))));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> {
            if (GAINS.isEmpty()) return;
            var pending = new java.util.IdentityHashMap<>(GAINS);
            GAINS.clear();
            pending.forEach((p, batch) -> {
                if (p.isRemoved() || !batch.character.equals(com.cybersicilian.exile_core.character.Characters.id(p))) return;
                batch.flush(gain -> ToClient.send(p, gain));
                syncHud(p, false);
            });
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0) return;
            if (!GAINS.containsKey(p)) syncHud(p, false);
            LedgerPlaces.watch(p);
            Book last = BOOKS.get(p);
            if (last != null && p.tickCount - last.tick() >= 20 * 120) BOOKS.remove(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) syncHud(p, true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> {
            GAINS.clear();
            BOOKS.clear();
            LedgerView.clearUnlocks();
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            SENT.remove(e.getEntity().getUUID());
            GAINS.remove(e.getEntity());
            BOOKS.remove(e.getEntity());
        });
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

    private record Book(UUID character, LedgerSections pages, int tick) {}
    private static final Map<ServerPlayer, Book> BOOKS = new java.util.WeakHashMap<>();

    public static void sendPages(ServerPlayer player) {
        var last = BOOKS.get(player);
        sendPages(player, last == null ? 0 : last.pages().revision(), false);
    }

    private static void sendPages(ServerPlayer player, int requested, boolean researchOnly) {
        UUID character = com.cybersicilian.exile_core.character.Characters.id(player);
        Book book = BOOKS.get(player);
        var pages = book != null && character.equals(book.character()) ? book.pages() : new LedgerSections();
        // The two-second lab poll needs only one page. A cold or mismatched reader gets a complete book.
        boolean poll = researchOnly && requested != 0 && requested == pages.revision();
        CompoundTag current;
        if (poll) {
            current = new CompoundTag();
            current.put(ResearchPage.KEY, ResearchPage.write(player));
        } else {
            current = LedgerView.write(player);
        }
        int base = poll || pages.canPatch(requested, current) ? requested : 0;
        int next = pages.revision() == Integer.MAX_VALUE ? 1 : pages.revision() + 1;
        CompoundTag data = base == 0 ? current : pages.changes(current);
        if (ToClient.send(player, new Pages(base, next, data))) {
            pages.apply(base, next, data);
            BOOKS.put(player, new Book(character, pages, player.tickCount));
        }
    }

    static Hud hud(ServerPlayer player) {
        PlayerData d = ExileXp.of(player);
        Progress p = d.progress();
        int level = p.characterLevel();
        return new Hud((float) d.multiplier(), (float) d.mealsMultiplier(), (float) d.homeMultiplier(),
                level, progress(p, level), p.draftsPending(), d.needsOff() ? ReserveView.OFF : d.calories().fraction());
    }

    /** How far the character is from {@code level} to the next, 0..1; full at the cap (the HUD's level spine). */
    static float progress(Progress p, int level) {
        if (com.cybersicilian.exile.rules.CharacterLevel.isMax(level)) return 1f;
        double total = p.characterTotal();
        double from = com.cybersicilian.exile.rules.CharacterLevel.xpForLevel(level, total);
        double to = com.cybersicilian.exile.rules.CharacterLevel.xpForLevel(level + 1, total);
        return to <= from ? 0f : (float) Math.max(0, Math.min(1, (p.characterXp() - from) / (to - from)));
    }

    public static void syncHud(ServerPlayer player, boolean force) {
        Hud now = hud(player);
        if (!force && now.sameAs(SENT.get(player.getUUID()))) return;
        SENT.put(player.getUUID(), now);
        ToClient.send(player, now);
    }

    /** Called by {@link ExileXp} after every award that gave something. */
    public static void gained(ServerPlayer player, Skill skill, long amount, boolean leveled) {
        gain(player, skill, amount, leveled, false);
    }

    /** Called by {@link ExileXp} when the party's rubber band held an award: the ticker shows it muted. */
    public static void held(ServerPlayer player, Skill skill, long amount) {
        if (amount > 0) gain(player, skill, amount, false, true);
    }

    private static void gain(ServerPlayer player, Skill skill, long amount, boolean leveled, boolean held) {
        PlayerData d = ExileXp.of(player);
        long xp = d.xp(skill);
        int level = com.cybersicilian.exile.rules.XpCurve.levelForXp(xp);
        long from = com.cybersicilian.exile.rules.XpCurve.xpForLevel(level);
        long to = level >= com.cybersicilian.exile.rules.XpCurve.MAX_LEVEL ? from : com.cybersicilian.exile.rules.XpCurve.xpForLevel(level + 1);
        float fraction = to == from ? 1f : (float) (xp - from) / (to - from);
        var gain = new Gain(skill.id(), skill.area().id(), amount, level, fraction, (float) d.multiplier(), leveled, held);
        UUID character = com.cybersicilian.exile_core.character.Characters.id(player);
        GainBatch batch = GAINS.get(player);
        if (batch == null || !batch.character.equals(character)) {
            batch = new GainBatch(character);
            GAINS.put(player, batch);
        }
        batch.add(gain, row -> ToClient.send(player, row));
        if (leveled) {
            GAINS.remove(player);
            syncHud(player, false);   // keep the character banner immediately after its skill banner
        }
    }

    // ---- Choices ----------------------------------------------------------------------------------------------

    static void act(ServerPlayer player, Act act) {
        if (act.action() == Action.READ_BOOK) {
            if (!LibraryPage.watch(player, act.arg())) com.cybersicilian.exile_core.lore.LoreBooks.open(player, act.arg());
            return;
        }
        if (act.action() == Action.HISTORY_YEARS) {
            HistoryPage.choose(player, act.arg());
            sendPages(player);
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
                ok = b != null && com.cybersicilian.exile_core.character.BackgroundPick.take(player, b);
                said = ok ? Component.translatable("exile_core.cmd.background_chosen", b.name())
                        : Component.translatable("exile_core.cmd.background_taken");
            }
            case LEGENDARY -> {
                Skill s = Skill.byId(arg).orElse(null);
                ok = s != null && com.cybersicilian.exile_core.skills.Overachiever.makeLegendary(player, s);   // Teacher's Pet, Encore
                said = Component.translatable(ok ? "exile_core.cmd.legendary" : "exile_core.cmd.not_legendary",
                        SkillTable.name(arg));
            }
            case CONTEST_ROOM -> {
                int i;
                try { i = Integer.parseInt(arg); } catch (NumberFormatException ex) { i = -1; }
                ok = com.cybersicilian.exile_core.house.Houses.contest(player, i);
                said = Component.empty(); // the page answers: the room's name fades to "being weighed"
            }
            case BREW_BOOKMARK, BREW_REPEAT, BREW_CARD -> {
                ok = com.cybersicilian.exile_core.alchemy.RememberedBrews.act(player,
                        com.cybersicilian.exile_core.alchemy.RememberedBrews.Act.valueOf(act.action().name().substring("BREW_".length())), arg);
                said = Component.empty();   // the page answers: the ribbon, the card in hand, the cauldron's own cue
            }
            case FLAW -> {
                ok = p.buyOffFlaw();
                said = Component.translatable(ok ? "exile_core.cmd.flaw_off" : "exile_core.cmd.flaw_kept");
            }
            case RESEARCH_QUEUE -> {
                ResourceLocation tech = ResourceLocation.tryParse(arg);
                ok = tech != null && ResearchPage.service.enqueue(player.server, tech);
                said = Component.empty();   // the page answers: the row lights up in the queue
            }
            case RESEARCH_DEQUEUE -> {
                ResourceLocation tech = ResourceLocation.tryParse(arg);
                ok = tech != null && ResearchPage.service.dequeue(player.server, tech);
                said = Component.empty();
            }
            case DESIGNATOR_MARK -> {
                ok = markDesignator(player, arg);
                said = Component.empty();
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

    /** Whether {@code stack} is HBM's missile target designator ({@code hbm:designator}). */
    public static boolean isDesignator(ItemStack stack) {
        return !stack.isEmpty() && HBM_DESIGNATOR.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** The block packed under {@code hbm_target} on {@code stack}, or null if unmarked. */
    public static BlockPos designatorTarget(ItemStack stack) {
        if (stack.isEmpty()) return null;
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = data.copyTag();
        return tag.contains(DESIGNATOR_TARGET) ? BlockPos.of(tag.getLong(DESIGNATOR_TARGET)) : null;
    }

    /** Writes {@code hbm_target} onto the player's held designator at coordinates {@code "x,z"} (#3413). */
    public static boolean markDesignator(ServerPlayer player, String arg) {
        ItemStack stack = isDesignator(player.getMainHandItem()) ? player.getMainHandItem()
                : isDesignator(player.getOffhandItem()) ? player.getOffhandItem() : ItemStack.EMPTY;
        if (stack.isEmpty() || arg == null) return false;
        String[] parts = arg.split(",", 2);
        if (parts.length != 2) return false;
        final int tx, tz;
        try {
            tx = Integer.parseInt(parts[0].trim());
            tz = Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException e) {
            return false;
        }
        int y = player.level().hasChunk(tx >> 4, tz >> 4)
                ? Math.max(player.level().getMinBuildHeight(), player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, tx, tz) - 1)
                : 0;
        BlockPos pos = new BlockPos(tx, y, tz);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(DESIGNATOR_TARGET, pos.asLong()));
        player.inventoryMenu.broadcastChanges();
        return true;
    }
}
