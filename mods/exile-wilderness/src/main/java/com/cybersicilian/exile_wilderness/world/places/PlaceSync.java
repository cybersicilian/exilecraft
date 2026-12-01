package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: where the player is, innermost first (the village or landmark they stand in, if they've found it;
 * the region; the river or lake they stand in, if any: places nest), who discovered the innermost of those first
 * on the server ("" if nobody), and the places
 * the compass bar marks (discovered villages and landmarks nearby, and the Foundry). Sent when any of it changes;
 * empty outside the overworld. The client keeps the latest in {@link #current()} for the HUD.
 */
public record PlaceSync(String place, String region, String water, String by, List<Mark> marks) implements CustomPacketPayload {
    public static final PlaceSync EMPTY = new PlaceSync("", "", "", "", List.of());
    public static final Type<PlaceSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "place_sync"));

    /** A place on the compass: what it is (village, landmark, foundry) and where. */
    public record Mark(String kind, int x, int z) {
        static final StreamCodec<ByteBuf, Mark> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Mark::kind,
                ByteBufCodecs.VAR_INT, Mark::x,
                ByteBufCodecs.VAR_INT, Mark::z,
                Mark::new);
    }

    public static final StreamCodec<ByteBuf, PlaceSync> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, PlaceSync::place,
            ByteBufCodecs.STRING_UTF8, PlaceSync::region,
            ByteBufCodecs.STRING_UTF8, PlaceSync::water,
            ByteBufCodecs.STRING_UTF8, PlaceSync::by,
            Mark.CODEC.apply(ByteBufCodecs.list(64)), PlaceSync::marks,
            PlaceSync::new);

    private static volatile PlaceSync current = EMPTY;
    private static volatile long changedAt;
    private static volatile long arrivedAt;
    /** Client side: when each name last came into view, so walking a riverbank doesn't pop the river's name each step. */
    private static final Map<String, Long> ARRIVED = new HashMap<>();
    /** The same name pops at most this often. */
    private static final long REPEAT_MS = 60_000;

    @Override
    public Type<PlaceSync> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, PlaceSync::handle);
    }

    private static void handle(PlaceSync sync, IPayloadContext context) {
        context.enqueueWork(() -> {
            long now = System.currentTimeMillis();
            if (!sync.place().equals(current.place()) || !sync.region().equals(current.region())
                    || !sync.water().equals(current.water())) {
                changedAt = now;
            }
            if (arrived(current, sync, now)) {
                arrivedAt = now;
            }
            current = sync;
        });
    }

    /**
     * Whether this sync brings a name the last one didn't have (a region, water, village, landmark or landform walked
     * into) that hasn't come into view in the last minute. Leaving a place, back to the one round it, isn't arriving.
     */
    private static boolean arrived(PlaceSync was, PlaceSync now, long t) {
        boolean any = false;
        for (String name : List.of(now.place(), now.region(), now.water())) {
            if (name.isEmpty() || name.equals(was.place()) || name.equals(was.region()) || name.equals(was.water())) {
                continue;
            }
            Long last = ARRIVED.put(name, t);
            any |= last == null || t - last > REPEAT_MS;
        }
        if (ARRIVED.size() > 256) {
            ARRIVED.clear();
        }
        return any;
    }

    /** Client side: the latest sync (EMPTY before the first, or after leaving the overworld). */
    public static PlaceSync current() {
        return current;
    }

    /** Client side: when a place's name last changed, in wall-clock millis, for the tag's fade. */
    public static long changedAt() {
        return changedAt;
    }

    /** Client side: when the player last arrived somewhere new, for the brief tag shown without a compass. */
    public static long arrivedAt() {
        return arrivedAt;
    }

    /** Client side: forget it on leaving a world. */
    public static void clear() {
        current = EMPTY;
        arrivedAt = 0;
        ARRIVED.clear();
    }
}
