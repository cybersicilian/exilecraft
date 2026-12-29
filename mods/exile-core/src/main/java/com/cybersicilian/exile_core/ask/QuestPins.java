package com.cybersicilian.exile_core.ask;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Private, transient directions. Never write a quest into a map item another player can pick up. */
public final class QuestPins {
    static final int LIMIT = 3;
    private static final Map<UUID, Page> SENT = new ConcurrentHashMap<>();
    private static final List<Invitations> INVITATIONS = new CopyOnWriteArrayList<>();

    private QuestPins() {}

    /** Earlier ranks win a crowded page. Ties follow the tracker's ready / due order. */
    public enum Rank { CALL, LETTER, STORY, RETURN, TRAVEL }

    public record Target(String dimension, int x, int z, Component label, Rank rank) {}

    /** Letters can point somewhere before an answer has created a tracked quest. */
    public interface Invitations {
        void add(ServerPlayer player, long today, List<Target> out);
    }

    public static void invitations(Invitations source) {
        INVITATIONS.add(source);
    }

    public record Pin(int x, int z, Component label, boolean letter) {
        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(x);
            buf.writeInt(z);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, label);
            buf.writeBoolean(letter);
        }

        private static Pin read(RegistryFriendlyByteBuf buf) {
            return new Pin(buf.readInt(), buf.readInt(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                    buf.readBoolean());
        }
    }

    public record Page(ResourceLocation dimension, List<Pin> pins, boolean bearing) implements CustomPacketPayload {
        static final Type<Page> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "quest_pins"));
        static final StreamCodec<RegistryFriendlyByteBuf, Page> CODEC = StreamCodec.of((buf, page) -> {
            buf.writeResourceLocation(page.dimension);
            buf.writeVarInt(page.pins.size());
            for (Pin pin : page.pins) pin.write(buf);
            buf.writeBoolean(page.bearing);
        }, buf -> {
            ResourceLocation dimension = buf.readResourceLocation();
            int count = buf.readVarInt();
            if (count < 0 || count > LIMIT) throw new IllegalArgumentException("Quest pin count " + count);
            List<Pin> pins = new ArrayList<>(count);
            for (int i = 0; i < count; i++) pins.add(Pin.read(buf));
            return new Page(dimension, List.copyOf(pins), buf.readBoolean());
        });

        @Override
        public Type<Page> type() { return TYPE; }
    }

    private static volatile Page client;

    public static List<Pin> pins(ResourceLocation dimension) {
        Page page = client;
        return page != null && page.dimension.equals(dimension) ? page.pins : List.of();
    }

    /** A letter alone never asks you to travel. */
    public static Pin bearing(ResourceLocation dimension) {
        return bearing(client, dimension);
    }

    static Pin bearing(Page page, ResourceLocation dimension) {
        if (page != null && page.bearing && page.dimension.equals(dimension)) {
            for (Pin pin : page.pins) if (!pin.letter) return pin;
        }
        return null;
    }

    public static void clear() { client = null; }

    static void register(PayloadRegistrar r) {
        r.optional().playToClient(Page.TYPE, Page.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> client = msg));
    }

    static void forget(UUID player) { SENT.remove(player); }

    static void update(ServerPlayer player, long today, List<Asks.Held> held) {
        if (!ToClient.canReceive(player, Page.TYPE)) return;
        List<Target> targets = new ArrayList<>();
        for (Asks.Held h : held) h.destination().ifPresent(targets::add);
        for (Invitations source : INVITATIONS) source.add(player, today, targets);
        UUID id = player.getUUID();
        if (targets.isEmpty() && !SENT.containsKey(id)) return;
        ResourceLocation dimension = player.level().dimension().location();
        List<Pin> pins = select(dimension.toString(), targets);
        Page last = SENT.get(id);
        if (pins.isEmpty() && last == null) return;
        Page next = new Page(dimension, pins, !pins.isEmpty() && ExileSkills.has(player, NavigationPerks.WAYMARK));
        if (next.equals(last) || !ToClient.send(player, next)) return;
        if (pins.isEmpty()) forget(id);
        else SENT.put(id, next);
    }

    static List<Pin> select(String dimension, List<Target> targets) {
        record Point(int x, int z) {}
        Map<Point, List<Target>> places = new LinkedHashMap<>();
        targets.sort(Comparator.comparing(Target::rank));
        for (Target t : targets) {
            if (!dimension.equals(t.dimension)) continue;
            Point at = new Point(t.x, t.z);
            if (places.size() < LIMIT || places.containsKey(at)) {
                places.computeIfAbsent(at, key -> new ArrayList<>()).add(t);
            }
        }
        List<Pin> out = new ArrayList<>(places.size());
        places.forEach((point, group) -> {
            var labels = new LinkedHashSet<Component>();
            boolean letter = true;
            for (Target t : group) {
                labels.add(t.label);
                letter &= t.rank == Rank.LETTER;
            }
            var lines = Component.empty();
            for (Component label : labels) {
                if (!lines.getSiblings().isEmpty()) lines.append("\n");
                lines.append(label);
            }
            out.add(new Pin(point.x, point.z, lines, letter));
        });
        return List.copyOf(out);
    }
}
