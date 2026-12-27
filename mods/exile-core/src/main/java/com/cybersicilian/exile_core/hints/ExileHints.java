package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile.rules.hints.HintQueue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * First steps: one-line hints, each written into the Ledger's Diary the first time its trigger happens to a
 * player and never again (Design: Style guide, UI; skeuomorphic, so no popups, quest book or HUD text). The
 * HUD shows a small quill mark for a moment when a note is written, and the last few stand in the hint journal at the
 * screen's left edge ({@link HintLog}; Ian, 2026-12-16). The lines are data
 * ({@link HintTable}, {@code exile/hints/*.json}); the seen-set is saved on the player ({@link HintsSeen}); the
 * {@code enabled} switch in {@code config/exile_core-hints.toml} turns them all off.
 *
 * <p>A hint about a diegetic process ({@code "tooltip": true}; Ian, 2026-12-02: "For diegetic processes, you should
 * show in game tooltips for the first time the player encounters them", "I'd like them to appear in space") also
 * stands in the world that once, as a card by the thing it tells of ({@link HintTip}; drawn by
 * {@code hints/client/HintCards}). A trigger fired with a {@link HintTip.Where} says which thing that is. The How-to
 * key (H) stands a looked-at block's cards again, or else the last card shown ({@link HowTo}).
 *
 * <p>Core fires these triggers ({@link HintEvents}): {@code pickup} and {@code craft} and {@code eat} (subject: the
 * item), {@code place} and {@code look} (subject: the block; {@code look} when the crosshair first rests on it within
 * reach), {@code look_entity} (subject: the creature or vehicle the crosshair first rests on), {@code stockpile} (a stockpile formed; subject {@code exile_core:stockpile}), {@code night}, {@code hungry}
 * and {@code respawn} (no subject). Other mods fire their own with {@link #fire(ServerPlayer, String, String)}, such as
 * Frontier's {@code exile_frontier:wake} (subject: the Iteration). The Ledger's Diary lists every hint seen, newest
 * first.
 */
public final class ExileHints {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** The hints a player has seen; kept through death. */
    public static final Supplier<AttachmentType<HintsSeen>> SEEN =
            ATTACHMENTS.register("hints_seen", () -> AttachmentType.serializable(HintsSeen::new).copyOnDeath().build());

    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue GAP_SECONDS;
    private static final ModConfigSpec.DoubleValue HUNGRY_BELOW;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("First steps: one-line hints written into the Ledger's Notes, each once per player.").push("hints");
        ENABLED = b.comment("Show first-steps hints at all.").define("enabled", true);
        GAP_SECONDS = b.comment("Least time between two hints, in seconds.").defineInRange("gap_seconds", 4, 1, 60);
        HUNGRY_BELOW = b.comment("The 'hungry' trigger fires when calories fall below this share of the reserve.")
                .defineInRange("hungry_below", 0.3, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    /** One player's waiting hints. Only spatial cards belong to the dimension where they were offered. */
    private static final class Waiting {
        private final HintQueue queue = new HintQueue();
        private final Map<String, HintTip.Where> where = new HashMap<>();
        private ResourceLocation dimension;

        /** Check before both offer and poll. A fresh encounter can reuse an old id before the first tick here. */
        void syncLevel(ResourceLocation current) {
            if (current.equals(dimension)) return;
            dimension = current;
            if (where.isEmpty()) return;
            queue.discardIf(id -> {
                HintTip.Where card = where.get(id);
                if (card == null || card.at().kind() == HintTip.Kind.FREE) return false;
                where.remove(id);
                return true;
            });
        }
    }

    /** Hints fired and waiting to be written, per online player. Not saved: a hint is seen when shown. */
    private static final Map<UUID, Waiting> QUEUES = new ConcurrentHashMap<>();

    /** Client-side: a card to stand in the world. Set by the client init so this class never loads client code. */
    public static volatile Consumer<HintTip> onTip = t -> {};

    private ExileHints() {}

    public static void init(IEventBus modBus, ModContainer container) {
        ATTACHMENTS.register(modBus);
        LoadingTopics.init(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(HintTip.TYPE, HintTip.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onTip.accept(msg)))
                .playToClient(HintLog.TYPE, HintLog.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> HintLog.onLog.accept(msg)))
                .playToServer(HintClear.TYPE, HintClear.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) msg.apply(p);
                }))
                .playToServer(HowTo.TYPE, HowTo.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) HowTo.recall(p);
                })));
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_core-hints.toml");
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(HintTable.INSTANCE));
        NeoForge.EVENT_BUS.register(new HintEvents());
        com.cybersicilian.exile_core.cue.Stuck.onStuck = HowTo::stuck;   // stuck at a block: its card again (docs/diegetic-tells.md)
    }

    public static boolean enabled() {
        try {
            return ENABLED.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    static int gapTicks() {
        try {
            return GAP_SECONDS.get() * 20;
        } catch (IllegalStateException notLoaded) {
            return 80;
        }
    }

    static double hungryBelow() {
        try {
            return HUNGRY_BELOW.get();
        } catch (IllegalStateException notLoaded) {
            return 0.3;
        }
    }

    /** Fires a trigger whose subject is a plain string (an id, a number); hint matches are ids or globs. */
    public static void fire(ServerPlayer player, String trigger, @Nullable String subject) {
        fire(player, trigger, subject, HintTip.Where.NOWHERE);
    }

    /** The same, for a trigger that happened at a thing: a tooltip hint it fires stands there ({@link HintTip.Where}). */
    public static void fire(ServerPlayer player, String trigger, @Nullable String subject, HintTip.Where where) {
        fire(player, trigger, m -> !m.startsWith("#") && HintBook.glob(m, subject), 1, where);
    }

    /** Fires a trigger for an item: matches are item ids, globs or {@code #item_tags}. */
    public static void fire(ServerPlayer player, String trigger, ItemStack stack) {
        fire(player, trigger, itemMatcher(stack),
                trigger.equals("pickup") || trigger.equals("craft") ? Math.max(1, stack.getCount()) : 1,
                HintTip.Where.of(stack));
    }

    /** Show pickup guidance for an item received directly, without counting it as a ground pickup. */
    public static void acquiredHint(ServerPlayer player, ItemStack stack) {
        offerHints(player, "pickup", itemMatcher(stack), HintTip.Where.of(stack));
    }

    private static Predicate<String> itemMatcher(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return m -> {
            if (!m.startsWith("#")) return HintBook.glob(m, id);
            ResourceLocation tag = ResourceLocation.tryParse(m.substring(1));
            return tag != null && stack.is(TagKey.create(Registries.ITEM, tag));
        };
    }

    /** Fires a trigger for a block: matches are block ids, globs or {@code #block_tags}. */
    public static void fire(ServerPlayer player, String trigger, BlockState state) {
        fire(player, trigger, blockMatcher(state), 1, HintTip.Where.titled(state.getBlock().getName()));
    }

    /**
     * The same, for a block at {@code pos}: a tooltip hint it fires stands over that block. A block of a formed machine
     * also answers {@code formed:<definition>} (#2457), so a hint can name one machine rather than every formed part.
     */
    public static void fire(ServerPlayer player, String trigger, BlockState state, BlockPos pos) {
        Predicate<String> matches = blockMatcher(state);
        String formed = com.cybersicilian.exile_core.multiblock.form.FormedParts.master(player.level(), pos)
                .map(m -> "formed:" + m.definition()).orElse(null);
        if (formed != null) matches = matches.or(m -> m.startsWith("formed:") && HintBook.glob(m, formed));
        fire(player, trigger, matches, 1, HintTip.Where.of(state, pos));
        for (HintPlaces.Place place : HintPlaces.at(player.serverLevel(), pos, state)) {   // place:<name> (#2780)
            fire(player, trigger, HintPlaces.matcher(place), 1, placeWhere(player, place));
        }
    }

    /** A place's card stands by its anchor, under the anchor block's name. */
    static HintTip.Where placeWhere(ServerPlayer player, HintPlaces.Place place) {
        return HintTip.Where.of(player.level().getBlockState(place.anchor()), place.anchor());
    }

    static Predicate<String> blockMatcher(BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return m -> {
            if (!m.startsWith("#")) return HintBook.glob(m, id);
            ResourceLocation tag = ResourceLocation.tryParse(m.substring(1));
            return tag != null && state.is(TagKey.create(Registries.BLOCK, tag));
        };
    }

    /** Fires a trigger for a creature or vehicle: matches are entity type ids, globs or {@code #entity_type} tags; a card stands by it. */
    public static void fire(ServerPlayer player, String trigger, net.minecraft.world.entity.Entity entity) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        fire(player, trigger, m -> {
            if (!m.startsWith("#")) return HintBook.glob(m, id);
            ResourceLocation tag = ResourceLocation.tryParse(m.substring(1));
            return tag != null && entity.getType().is(TagKey.create(Registries.ENTITY_TYPE, tag));
        }, 1, HintTip.Where.of(entity));
    }

    /** Fires a trigger; {@code matches} answers each hint's match pattern. */
    public static void fire(ServerPlayer player, String trigger, Predicate<String> matches) {
        fire(player, trigger, matches, 1);
    }

    /**
     * Fires a trigger that happened {@code amount} times (a stack of 4 picked up). Progression counts every
     * trigger ({@code exile_core:hint} advancement criteria), whether or not hints are switched on; the hint itself is one line, once.
     */
    public static void fire(ServerPlayer player, String trigger, Predicate<String> matches, int amount) {
        fire(player, trigger, matches, amount, HintTip.Where.NOWHERE);
    }

    /** The same, at a thing: a tooltip hint it fires stands by {@code where}. */
    public static void fire(ServerPlayer player, String trigger, Predicate<String> matches, int amount, HintTip.Where where) {
        com.cybersicilian.exile_core.progress.ProgressTriggers.hint(player, trigger, matches, amount);
        offerHints(player, trigger, matches, where);
    }

    private static void offerHints(ServerPlayer player, String trigger, Predicate<String> matches, HintTip.Where where) {
        if (!enabled() || player.isSpectator()) return;
        HintBook book = HintTable.INSTANCE.book();
        if (!book.listens(trigger)) return;
        List<Hint> fired = book.fired(trigger, player.getData(SEEN).ids(), matches);
        if (fired.isEmpty()) return;
        Waiting waiting = QUEUES.computeIfAbsent(player.getUUID(), k -> new Waiting());
        waiting.syncLevel(player.serverLevel().dimension().location());
        long now = player.serverLevel().getGameTime();
        for (Hint h : fired) {
            waiting.queue.offer(h, now);
            if (h.tooltip()) waiting.where.put(h.id(), where);   // the latest place it happened
        }
    }

    /** Whether a trigger could still show this player anything (cheap check before polling the world). */
    static boolean wants(ServerPlayer player, String trigger) {
        if (!enabled()) return false;
        HintBook book = HintTable.INSTANCE.book();
        return book.listens(trigger) && !book.fired(trigger, player.getData(SEEN).ids(), m -> true).isEmpty();
    }

    /** Shows the next due hint, if any. Called every player tick. */
    static void tick(ServerPlayer player) {
        HintLog.tick(player);
        Waiting waiting = QUEUES.get(player.getUUID());
        if (waiting == null || waiting.queue.isEmpty()) return;
        waiting.syncLevel(player.serverLevel().dimension().location());
        Hint next = waiting.queue.poll(player.serverLevel().getGameTime(), gapTicks());
        if (next == null) return;
        HintTip.Where where = waiting.where.remove(next.id());
        if (!enabled() || !markSeen(player, next)) return;
        if (next.tooltip()) showCard(player, new HintTip(next.text(), where != null ? where : HintTip.Where.NOWHERE));
    }

    /**
     * Records a hint as seen today and writes it into the Ledger's Diary (never HUD text, one-mod rule; a process's card
     * stands in the world besides). False when it was seen already.
     */
    static boolean markSeen(ServerPlayer player, Hint hint) {
        HintsSeen seen = player.getData(SEEN);
        if (seen.has(hint.id())) return false;
        seen.add(hint.id(), WorldCalendar.today(player.server));
        seen.showLine(hint.text());
        player.setData(SEEN, seen);
        com.cybersicilian.exile_core.ledger.Ledger.noted(player);
        return true;
    }

    /** How near another player must be to see someone's card, in blocks. */
    static final double SEEN_WITHIN = 24;

    /**
     * Stands a process's card in the world for the learner and for everyone near (Ian, 2026-12-02: "such spatial popups
     * should be visible to everyone"). A card with no thing of its own stands by the learner.
     */
    static void showCard(ServerPlayer learner, HintTip tip) {
        HintTip card = tip.where().at().kind() == HintTip.Kind.FREE
                ? new HintTip(tip.text(), new HintTip.Where(tip.where().title(), HintTip.Anchor.entity(learner))) : tip;
        HowTo.shown(learner, tip);
        ToClient.send(learner, card);
        for (ServerPlayer other : learner.serverLevel().players()) {
            if (other != learner && other.distanceToSqr(learner) <= SEEN_WITHIN * SEEN_WITHIN) ToClient.send(other, card);
        }
    }

    static void forget(UUID player) {
        QUEUES.remove(player);
        HowTo.forget(player);
        HintLog.forget(player);
    }
}
