package com.cybersicilian.exile_core.credits;

import com.cybersicilian.exile.rules.annals.Event;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The credits (#1257; {@code docs/score-and-scenes.md}, "Credits"): a scrolling parchment page, the group's own story
 * before the makers'. The server writes the group's part, a heading per player and what each mod knows of them
 * ({@link #about}: Frontier their Iteration, Wilderness the places they found first, Exile Core the bosses they landed
 * the last blow on, from the Chronicle), then the makers; each client adds every mod it runs and its authors
 * ({@code credits/client/CreditsScreen}). Nothing here knows the story: a caller rolls the credits for a group
 * ({@link #roll}), the end of the Hollow Star's fall in this pack, and {@code /exile credits} rolls them for an
 * operator to read.
 */
public final class Credits {
    /** How a line is set: the page's title, a section's heading, a person's name, or a plain line under it. */
    public enum Style { TITLE, HEADING, NAME, LINE }

    /** One line of the page. An empty {@link Style#LINE} is a gap. */
    public record Line(Style style, Component text) {
        static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.of(
                (buf, l) -> {
                    buf.writeEnum(l.style);
                    ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, l.text);
                },
                buf -> new Line(buf.readEnum(Style.class), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf)));

        static Line gap() { return new Line(Style.LINE, Component.empty()); }
    }

    /** Server to client: roll the credits with the group's part and the makers' already written. */
    public record Roll(List<Line> lines) implements CustomPacketPayload {
        public static final Type<Roll> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "credits"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Roll> CODEC =
                Line.CODEC.apply(ByteBufCodecs.list()).map(Roll::new, Roll::lines);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** What one mod has to say about a player in the credits: lines under their name, none to say nothing. */
    @FunctionalInterface
    public interface About {
        List<Component> about(ServerPlayer player);
    }

    private static final List<About> ABOUT = new CopyOnWriteArrayList<>();
    /** The pack's makers, one lang key a line ({@code exile_core.credits.maker.<n>}). */
    private static final int MAKERS = 2;
    /** Set by the client at setup; does nothing on a dedicated server. */
    private static Consumer<Roll> onClient = r -> {};

    private Credits() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToClient(Roll.TYPE, Roll.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onClient.accept(msg))));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("credits").requires(src -> src.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    roll(p.server.getPlayerList().getPlayers());
                    return 1;
                }))));
        about(Credits::lastBlows);
    }

    /** Adds what a mod says about each player in the credits, in the order mods register. */
    public static void about(About about) { ABOUT.add(about); }

    /** The client's handler for the roll. */
    public static void onClient(Consumer<Roll> handler) { onClient = handler; }

    /** Rolls the credits for {@code group}: each of them sees the whole group's part, then the makers. */
    public static void roll(Collection<ServerPlayer> group) {
        if (group.isEmpty()) return;
        Roll roll = new Roll(lines(group));
        for (ServerPlayer p : group) ToClient.send(p, roll);
    }

    static List<Line> lines(Collection<ServerPlayer> group) {
        List<Line> out = new ArrayList<>();
        out.add(new Line(Style.TITLE, Component.translatable("exile_core.credits.title")));
        out.add(Line.gap());
        out.add(new Line(Style.HEADING, Component.translatable("exile_core.credits.group")));
        for (ServerPlayer p : group) {
            out.add(Line.gap());
            out.add(new Line(Style.NAME, p.getDisplayName()));
            for (About a : ABOUT) {
                for (Component c : a.about(p)) out.add(new Line(Style.LINE, c));
            }
        }
        out.add(Line.gap());
        out.add(Line.gap());
        out.add(new Line(Style.HEADING, Component.translatable("exile_core.credits.makers")));
        for (int i = 0; i < MAKERS; i++) out.add(new Line(Style.NAME, Component.translatable("exile_core.credits.maker." + i)));
        return out;
    }

    /** The bosses this player landed the last blow on, from the Chronicle (none without Exile Legends). */
    private static List<Component> lastBlows(ServerPlayer player) {
        MinecraftServer server = player.server;
        List<Component> out = new ArrayList<>();
        for (Event e : ExileServices.chronicle().events(server)) {
            if (!"boss_slain".equals(e.kind()) || e.people().isEmpty() || !e.people().get(0).equals(player.getUUID())) continue;
            String line = ExileServices.chronicle().line(server, e);
            if (!line.isEmpty()) out.add(Component.literal(line));
        }
        return out;
    }
}
