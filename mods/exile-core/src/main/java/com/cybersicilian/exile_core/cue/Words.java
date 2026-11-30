package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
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
 *   <li>{@link #say}: a speaker's line, in a small parchment bubble over their head that follows them and fades.
 *       Everyone near sees it. Dialogue only; never figures or instructions.</li>
 *   <li>{@link #read}: a document the player is looking at (a town ledger, a board of asks, a census): a parchment
 *       page opens, as if reading the thing itself. Closing it returns to play.</li>
 *   <li>{@link #letter}: news from somewhere else (an outpost's upkeep), delivered as a sealed letter into the
 *       player's pack, to be read when they like.</li>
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

    /** Server to client: {@code speaker} says {@code line}. */
    public record Say(int speaker, Component line) implements CustomPacketPayload {
        public static final Type<Say> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "say"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Say> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Say::speaker, ComponentSerialization.TRUSTED_STREAM_CODEC, Say::line, Say::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: open a parchment with these lines (the client lays them out into pages). */
    public record Read(List<Component> lines) implements CustomPacketPayload {
        public static final Type<Read> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "read"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Read> CODEC = StreamCodec.composite(
                ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_LINES)), Read::lines, Read::new);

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

    /** {@code speaker} says a line: a bubble over their head for everyone in earshot, and a murmur. */
    public static void say(Entity speaker, Component line) {
        if (!(speaker.level() instanceof ServerLevel level)) return;
        Say msg = new Say(speaker.getId(), line);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(speaker) <= EARSHOT * EARSHOT) ToClient.send(p, msg);
        }
        level.playSound(null, speaker.getX(), speaker.getEyeY(), speaker.getZ(), SoundEvents.VILLAGER_AMBIENT,
                SoundSource.NEUTRAL, 0.3f, 1.25f + level.random.nextFloat() * 0.2f);
    }

    /** The player reads a document: a parchment opens with these lines. */
    public static void read(ServerPlayer player, List<? extends Component> lines) {
        if (lines.isEmpty()) return;
        List<Component> out = new ArrayList<>(lines.subList(0, Math.min(lines.size(), MAX_LINES)));
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 1.0f);
        ToClient.send(player, new Read(out));
    }

    public static void read(ServerPlayer player, Component... lines) { read(player, List.of(lines)); }

    /** A sealed letter from {@code from}, into the player's pack (or at their feet), with a rustle. */
    public static void letter(ServerPlayer player, String title, String from, Component body) {
        ItemStack letter = new ItemStack(Items.WRITTEN_BOOK);
        letter.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), from, 0,
                List.of(Filterable.passThrough(body)), true));
        if (!player.getInventory().add(letter)) player.drop(letter, false);
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 0.7f);
    }
}
