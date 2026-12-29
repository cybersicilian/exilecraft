package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.tongue.Heard;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Words that belong to the world rather than the screen (one-mod rule: no expository on-screen text). Three homes:
 * <ul>
 *   <li>{@link #say}: a speaker's line, in a small dusk bubble over their head that follows them and fades.
 *       Everyone near sees it. Dialogue only; never figures or instructions.</li>
 *   <li>{@link #read}: a document the player is looking at (a town ledger, a board of asks, a census): a parchment
 *       page opens, as if reading the thing itself. Closing it returns to play.</li>
 *   <li>{@link #letter}: news from somewhere else (an outpost's upkeep), delivered as a sealed letter into the
 *       player's pack, to be read when they like. A letter that asks something carries its {@link Reply replies} at
 *       the foot of the page, and picking one is the answer (#1698): no event window.</li>
 * </ul>
 * Talking to someone face to face opens {@link Talk}'s box instead: their line and buttons at the top of the screen,
 * for that player only (Ian, 2026-11-29: townsfolk talk as Terraria's NPCs do).
 * The chat box is for players and commands. Client side: {@code cue.client.SpeechRenderer}.
 */
public final class Words {
    private Words() {}

    /** How far a spoken line carries, in blocks. */
    public static final double EARSHOT = 16;
    static final int MAX_LINES = 64;

    /** Server to client: {@code speaker} says {@code line}, heard so by this listener. */
    public record Say(int speaker, Component line, Heard heard) implements CustomPacketPayload {
        public static final Type<Say> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "say"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Say> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Say::speaker, ComponentSerialization.TRUSTED_STREAM_CODEC, Say::line,
                Heard.CODEC, Say::heard, Say::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client: open a parchment with these lines (the client lays them out into pages). Those from {@code from}
     * on are in {@code heard}'s tongue; a title and its author before them are in ours. Bit {@code n} of {@code plain}
     * keeps line {@code n} in ours too: a page that points to a place (#1725, docs/languages.md).
     */
    public record Read(List<Component> lines, Heard heard, int from, boolean sheet, long plain) implements CustomPacketPayload {
        public static final Type<Read> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "read"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Read> CODEC = StreamCodec.composite(
                ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_LINES)), Read::lines,
                Heard.CODEC, Read::heard, ByteBufCodecs.VAR_INT, Read::from, ByteBufCodecs.BOOL, Read::sheet,
                ByteBufCodecs.VAR_LONG, Read::plain, Read::new);

        public Read(List<Component> lines, Heard heard, int from) { this(lines, heard, from, false, 0L); }

        /** Whether line {@code n} reads in the common tongue whatever the reader knows. */
        public boolean plainAt(int n) { return n < from || n < Long.SIZE && (plain >>> n & 1L) != 0; }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<Say> onSay = s -> {};
    public static volatile Consumer<Read> onRead = r -> {};

    static void register(PayloadRegistrar r) {
        r.playToClient(Say.TYPE, Say.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onSay.accept(msg)));
        r.playToClient(Read.TYPE, Read.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onRead.accept(msg)));
    }

    /**
     * {@code speaker} says a line: a bubble over their head for everyone in earshot, and a murmur. A speaker of another
     * tongue is understood by each listener as far as they know it ({@link Hearing}).
     */
    public static void say(Entity speaker, Component line) { say(speaker, line, SoundEvents.VILLAGER_AMBIENT, 0.3f, 1.25f); }

    /** {@link #say(Entity, Component)} in the speaker's own voice, at the pitch it was recorded. */
    public static void say(Entity speaker, Component line, SoundEvent voice) { say(speaker, line, voice, 0.6f, 0.9f); }

    /**
     * {@code speaker}'s line as only {@code listener} hears it: a bubble over their head for that one player, no murmur
     * for anyone else (a word overheard, #1903). Understood as far as the listener knows the tongue, as any line.
     */
    public static void overheard(ServerPlayer listener, Entity speaker, Component line) {
        ToClient.send(listener, new Say(speaker.getId(), line, Hearing.speech(listener, speaker)));
    }

    /**
     * The same, in a tongue the speaker was born to rather than its type's (a townsperson muttering among their own):
     * understood as far as the listener knows that tongue.
     */
    public static void overheard(ServerPlayer listener, Entity speaker, Component line, com.cybersicilian.exile.rules.names.Tongue tongue) {
        ToClient.send(listener, new Say(speaker.getId(), line, Hearing.speech(listener, tongue)));
    }

    private static void say(Entity speaker, Component line, SoundEvent voice, float volume, float pitch) {
        com.cybersicilian.exile_core.skills.FeatRest.heard(speaker,line);
        if (!(speaker.level() instanceof ServerLevel level)) return;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(speaker) <= EARSHOT * EARSHOT) {
                var language = Hearing.speech(p, speaker);
                com.cybersicilian.exile_core.skills.FeatRest.remember(p, speaker, line, language);
                ToClient.send(p, new Say(speaker.getId(), line, language));
            }
        }
        level.playSound(null, speaker.getX(), speaker.getEyeY(), speaker.getZ(), voice,
                SoundSource.NEUTRAL, volume, pitch + level.random.nextFloat() * 0.2f);
    }

    /** The player reads a document: a parchment opens with these lines. */
    public static void read(ServerPlayer player, List<? extends Component> lines) { read(player, lines, Heard.PLAIN, 0); }

    /** A document whose lines from {@code from} on are in another tongue. */
    public static void read(ServerPlayer player, List<? extends Component> lines, Heard heard, int from) {
        read(player, lines, heard, from, false);
    }

    /**
     * The same; with {@code sheet}, a letter or note: one folded sheet that unfolds in the player's hands, Skyrim's
     * way ({@code cue.client.LetterScreen}, #2272), rather than a book's pages.
     */
    public static void read(ServerPlayer player, List<? extends Component> lines, Heard heard, int from, boolean sheet) {
        read(player, lines, heard, from, sheet, 0L);
    }

    /** The same, with the lines whose bit is set in {@code plain} kept in the common tongue ({@link Read#plainAt}). */
    public static void read(ServerPlayer player, List<? extends Component> lines, Heard heard, int from, boolean sheet, long plain) {
        if (lines.isEmpty()) return;
        List<Component> out = new ArrayList<>(lines.subList(0, Math.min(lines.size(), MAX_LINES)));
        player.playNotifySound(sheet ? SoundEvents.BOOK_PUT : SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, sheet ? 1.3f : 1.0f);
        ToClient.send(player, new Read(out, heard, from, sheet, plain));
    }

    public static void read(ServerPlayer player, Component... lines) { read(player, List.of(lines)); }

    /** A sealed letter from {@code from}, into the player's pack (or at their feet), with a rustle. */
    public static void letter(ServerPlayer player, String title, String from, Component body) {
        letter(player, title, from, body, List.of());
    }

    /**
     * One answer at the foot of a letter: the line the reader sees (with its price beside it, where it has one) and
     * the command clicking it runs as the reader.
     */
    public record Reply(Component line, String command) {
    }

    /**
     * A sealed letter that asks something (#1698): the body, then a last page with two or three replies, each a line
     * the reader clicks to answer. Without replies it is a plain letter.
     */
    public static void letter(ServerPlayer player, String title, String from, Component body, List<Reply> replies) {
        letter(player, title, from, body, replies, "");
    }

    /**
     * A letter from another people, written in their {@code tongue} (#1725): it reads as far as the reader knows it
     * ({@link com.cybersicilian.exile_core.tongue.TongueBooks}); the replies stay in the reader's own words. "" is ours.
     */
    public static void letter(ServerPlayer player, String title, String from, Component body, List<Reply> replies, String tongue) {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(body));
        if (!replies.isEmpty()) {
            MutableComponent foot = Component.empty();
            for (Reply r : replies) {
                if (!foot.getSiblings().isEmpty()) foot.append("\n\n");
                foot.append(r.line().copy().withStyle(s -> s.withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, r.command()))));
            }
            pages.add(Filterable.passThrough(foot));
        }
        ItemStack letter = new ItemStack(Items.WRITTEN_BOOK);
        letter.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), from, 0,
                pages, true));
        if (!tongue.isEmpty()) {   // the replies' page, when there is one, is the reader's own
            com.cybersicilian.exile_core.tongue.TongueBooks.write(letter, tongue, replies.isEmpty() ? new int[0] : new int[] {1});
        }
        if (!player.getInventory().add(letter)) player.drop(letter, false);
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 0.7f);
    }
}
