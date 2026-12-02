package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile.rules.hints.HintQueue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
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
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * First steps: one-line hints, each written into the Ledger's Diary the first time its trigger happens to a
 * player and never again (Design: Style guide, UI; skeuomorphic, so no popups, quest book or on-screen text). The
 * HUD shows only a small quill mark for a moment when a note is written. The lines are data
 * ({@link HintTable}, {@code exile/hints/*.json}); the seen-set is saved on the player ({@link HintsSeen}); the
 * {@code enabled} switch in {@code config/exile_core-hints.toml} turns them all off.
 *
 * <p>Core fires these triggers ({@link HintEvents}): {@code pickup} and {@code craft} and {@code eat} (subject: the
 * item), {@code place} (subject: the block), {@code stockpile} (a stockpile formed; subject {@code exile_core:stockpile}),
 * {@code night}, {@code hungry} and {@code respawn} (no subject). Other
 * mods fire their own with {@link #fire(ServerPlayer, String, String)}, such as Frontier's {@code
 * exile_frontier:wake} (subject: the Iteration). The Ledger's Diary lists every hint seen, newest first.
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

    /** Hints fired and waiting to be written, per online player. Not saved: a hint is seen when shown. */
    private static final Map<UUID, HintQueue> QUEUES = new ConcurrentHashMap<>();

    private ExileHints() {}

    public static void init(IEventBus modBus, ModContainer container) {
        ATTACHMENTS.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_core-hints.toml");
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(HintTable.INSTANCE));
        NeoForge.EVENT_BUS.register(new HintEvents());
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
        fire(player, trigger, m -> !m.startsWith("#") && HintBook.glob(m, subject));
    }

    /** Fires a trigger for an item: matches are item ids, globs or {@code #item_tags}. */
    public static void fire(ServerPlayer player, String trigger, ItemStack stack) {
        fire(player, trigger, itemMatcher(stack),
                trigger.equals("pickup") || trigger.equals("craft") ? Math.max(1, stack.getCount()) : 1);
    }

    /** Show pickup guidance for an item received directly, without counting it as a ground pickup. */
    public static void acquiredHint(ServerPlayer player, ItemStack stack) {
        offerHints(player, "pickup", itemMatcher(stack));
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
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        fire(player, trigger, m -> {
            if (!m.startsWith("#")) return HintBook.glob(m, id);
            ResourceLocation tag = ResourceLocation.tryParse(m.substring(1));
            return tag != null && state.is(TagKey.create(Registries.BLOCK, tag));
        });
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
        com.cybersicilian.exile_core.progress.ProgressTriggers.hint(player, trigger, matches, amount);
        offerHints(player, trigger, matches);
    }

    private static void offerHints(ServerPlayer player, String trigger, Predicate<String> matches) {
        if (!enabled() || player.isSpectator()) return;
        HintBook book = HintTable.INSTANCE.book();
        if (!book.listens(trigger)) return;
        List<Hint> fired = book.fired(trigger, player.getData(SEEN).ids(), matches);
        if (fired.isEmpty()) return;
        HintQueue queue = QUEUES.computeIfAbsent(player.getUUID(), k -> new HintQueue());
        long now = player.serverLevel().getGameTime();
        for (Hint h : fired) queue.offer(h, now);
    }

    /** Whether a trigger could still show this player anything (cheap check before polling the world). */
    static boolean wants(ServerPlayer player, String trigger) {
        if (!enabled()) return false;
        HintBook book = HintTable.INSTANCE.book();
        return book.listens(trigger) && !book.fired(trigger, player.getData(SEEN).ids(), m -> true).isEmpty();
    }

    /** Shows the next due hint, if any. Called every player tick. */
    static void tick(ServerPlayer player) {
        HintQueue queue = QUEUES.get(player.getUUID());
        if (queue == null || queue.isEmpty()) return;
        Hint next = queue.poll(player.serverLevel().getGameTime(), gapTicks());
        if (next == null) return;
        HintsSeen seen = player.getData(SEEN);
        if (seen.has(next.id()) || !enabled()) return;
        seen.add(next.id(), WorldCalendar.today(player.server));
        player.setData(SEEN, seen);
        // written into the Ledger's Diary, never onto the screen (one-mod rule: no expository on-screen text)
        com.cybersicilian.exile_core.ledger.Ledger.noted(player);
    }

    static void forget(UUID player) {
        QUEUES.remove(player);
    }
}
