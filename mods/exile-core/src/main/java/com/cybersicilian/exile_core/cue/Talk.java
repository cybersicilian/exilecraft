package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Talking to someone, Terraria style: a box at the top of the screen holds what they say, with a row of buttons
 * under it (Shop, Happiness, Heal, Quest, Close). Pressing one asks the speaker ({@link Talker}), who answers with a
 * new line in the same box, opens something else (a shop), or ends the talk. The world keeps going behind it. Words
 * for the one player talking; {@link Words#say} is still how a speaker is heard by everyone around.
 *
 * <p>Close is always the last button and is drawn by the client. Number keys pick buttons.
 */
public final class Talk {
    /** How far the player may stand from the speaker and still press a button. */
    public static final double REACH = 6;
    static final int MAX_OPTIONS = 18, MAX_ICONS = 4;
    /** The option id a client sends when the box closes. */
    public static final String CLOSE = "close";

    /** A button: what the speaker is asked for, its label, and items drawn after the label (a fee's coins). */
    public record Option(String id, Component label, List<ItemStack> icons) {
        public Option(String id, Component label) { this(id, label, List.of()); }

        static final StreamCodec<RegistryFriendlyByteBuf, Option> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Option::id, ComponentSerialization.TRUSTED_STREAM_CODEC, Option::label,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ICONS)), Option::icons, Option::new);
    }

    /** Server to client: open the box for {@code speaker}, or replace what it shows. */
    public record Open(int speaker, Component name, Component line, List<Option> options) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "talk"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Open::speaker, ComponentSerialization.TRUSTED_STREAM_CODEC, Open::name,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Open::line,
                Option.CODEC.apply(ByteBufCodecs.list(MAX_OPTIONS)), Open::options, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: the player pressed {@code option} (or {@link #CLOSE}) in the box for {@code speaker}. */
    public record Choose(int speaker, String option) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "talk_choose"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Choose::speaker, ByteBufCodecs.STRING_UTF8, Choose::option, Choose::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<Open> onOpen = o -> {};

    private Talk() {}

    // The label is context for the reply, never authority to execute it. Only remember visible options.
    private record Page(java.util.UUID speaker, java.util.UUID reader, List<Option> choices) {}
    private static final java.util.Map<ServerPlayer, Page> pages = new java.util.WeakHashMap<>();
    private static final java.util.Map<ServerPlayer, Entity> answering = new java.util.WeakHashMap<>();
    private static final java.util.Map<ServerPlayer, Component> questions = new java.util.WeakHashMap<>();

    public static boolean replying(ServerPlayer player, Entity speaker) {
        return answering.get(player) == speaker;
    }

    static void register(PayloadRegistrar r) {
        r.playToClient(Open.TYPE, Open.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onOpen.accept(msg)));
        r.playToServer(Choose.TYPE, Choose.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            dispatch(player, msg);
        }));
    }

    static void dispatch(ServerPlayer player, Choose msg) {
        if (!TalkOffers.selected(player, msg.option())) return;
        try {
            Entity speaker = player.level().getEntity(msg.speaker());
            if (!(speaker instanceof Talker talker) || !speaker.isAlive()) return;
            if (!msg.option().equals(CLOSE) && player.distanceToSqr(speaker) > REACH * REACH) return;
            Page page = pages.remove(player);
            if (page != null && page.speaker.equals(speaker.getUUID())
                    && page.reader.equals(com.cybersicilian.exile_core.character.Characters.id(player))) {
                for (Option choice : page.choices) {
                    if (!choice.id.equals(msg.option())) continue;
                    answering.put(player, speaker);
                    questions.put(player, choice.label);
                    break;
                }
            }
            talker.choose(player, msg.option());
        } finally {
            answering.remove(player);
            questions.remove(player);
            TalkOffers.finished(player, msg.option());
        }
    }

    /** Opens (or refreshes) the box: {@code speaker} says {@code line}, with these buttons and then Close. */
    public static void open(ServerPlayer player, Entity speaker, Component line, List<Option> options) {
        open(player, speaker, line, options, null);
    }

    /** The same in the speaker's own voice (a machine's creak), played to the talker alone; null murmurs. */
    public static void open(ServerPlayer player, Entity speaker, Component line, List<Option> options,
            @org.jetbrains.annotations.Nullable net.minecraft.sounds.SoundEvent voice) {
        List<Option> shown = options.subList(0, Math.min(options.size(), MAX_OPTIONS));
        TalkOffers.shown(player, shown);
        // Gossip: the first chat of the day with each person (not another player)
        if (!(speaker instanceof net.minecraft.world.entity.player.Player)
                && com.cybersicilian.exile_core.event.NicheActs.oncePerDay(speaker, "chat:" + player.getUUID())) {
            com.cybersicilian.exile_core.event.NicheActs.credit(player, com.cybersicilian.exile_core.event.NicheActs.GOSSIP, null, 0);
        }
        if (voice == null) {
            player.playNotifySound(SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.3f,
                    1.25f + player.getRandom().nextFloat() * 0.2f);
        } else {
            player.playNotifySound(voice, SoundSource.NEUTRAL, 0.5f, 0.6f + player.getRandom().nextFloat() * 0.15f);
        }
        Component heard = TalkStages.compose(player, speaker, line);   // situation, voice, register, tongue (#2490 M5)
        var open = new Open(speaker.getId(), speaker.getDisplayName(), heard, List.copyOf(shown));
        if (ToClient.send(player, open)) {
            pages.put(player, new Page(speaker.getUUID(), com.cybersicilian.exile_core.character.Characters.id(player), open.options()));
            Component asked = replying(player, speaker) ? questions.get(player) : Component.empty();
            com.cybersicilian.exile_core.ledger.Diary.heard(player, speaker, asked, heard);
        }
    }
}
